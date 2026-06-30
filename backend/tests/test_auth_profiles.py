"""Tests for auth profile CRUD, feed binding, and cookie-aware sync."""

from contextlib import closing
import json

import httpx
from fastapi.testclient import TestClient

from app.auth_profiles import (
    AuthProfileCreate,
    create_auth_profile,
    delete_auth_profile,
    get_auth_profile,
    list_auth_profiles,
    update_feed_auth,
)
from app.config import get_settings
from app.db import connect
from app.feeds import FeedCreate, create_feed
from app.main import app
from app.sync import SyncRequest, run_sync


class TestCreateAuthProfile:
    def test_creates_profile_and_returns_without_cookies(self) -> None:
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="My Substack Session",
                domain="substack.com",
                cookie_json={"substack.sid": "secret-session-123"},
                expires_at="2026-12-01T00:00:00Z",
            )
        )
        assert profile["id"].startswith("auth_")
        assert profile["source_type"] == "substack"
        assert profile["label"] == "My Substack Session"
        assert profile["domain"] == "substack.com"
        assert profile["expires_at"] == "2026-12-01T00:00:00Z"
        assert "cookie_json" not in profile
        assert "encrypted_cookie_json" not in profile

    def test_stores_cookies_in_database(self) -> None:
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="Test",
                domain="substack.com",
                cookie_json={"substack.sid": "abc123"},
            )
        )
        with closing(connect(get_settings())) as conn:
            row = conn.execute(
                "SELECT encrypted_cookie_json FROM auth_profiles WHERE id = ?",
                (profile["id"],),
            ).fetchone()
        assert row is not None
        stored = json.loads(row["encrypted_cookie_json"])
        assert stored["substack.sid"] == "abc123"

    def test_optional_expires_at_defaults_to_none(self) -> None:
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="No Expiry",
                domain="substack.com",
                cookie_json={"k": "v"},
            )
        )
        assert profile["expires_at"] is None


class TestListAuthProfiles:
    def test_list_never_includes_cookie_values(self) -> None:
        create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="A",
                domain="substack.com",
                cookie_json={"substack.sid": "secret"},
            )
        )
        profiles = list_auth_profiles()
        assert len(profiles) >= 1
        for p in profiles:
            assert "cookie_json" not in p
            assert "encrypted_cookie_json" not in p


class TestGetAuthProfile:
    def test_get_returns_profile_without_cookies(self) -> None:
        created = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="Test",
                domain="substack.com",
                cookie_json={"k": "v"},
            )
        )
        profile = get_auth_profile(created["id"])
        assert profile is not None
        assert profile["label"] == "Test"
        assert "cookie_json" not in profile

    def test_get_returns_none_for_missing(self) -> None:
        assert get_auth_profile("auth_doesnotexist") is None


class TestDeleteAuthProfile:
    def test_hard_deletes_profile(self) -> None:
        created = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="To Delete",
                domain="substack.com",
                cookie_json={"k": "v"},
            )
        )
        result = delete_auth_profile(created["id"])
        assert result is not None
        assert result["status"] == "deleted"
        assert result["auth_id"] == created["id"]
        assert get_auth_profile(created["id"]) is None

    def test_returns_none_for_missing(self) -> None:
        assert delete_auth_profile("auth_nope") is None


class TestUpdateFeedAuth:
    def test_binds_auth_profile_to_feed(self) -> None:
        feed = create_feed(FeedCreate(url="https://example.com/feed.xml"))
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="Test",
                domain="substack.com",
                cookie_json={"k": "v"},
            )
        )
        update_feed_auth(feed["id"], profile["id"])
        with closing(connect(get_settings())) as conn:
            row = conn.execute(
                "SELECT auth_profile_id FROM feeds WHERE id = ?",
                (feed["id"],),
            ).fetchone()
        assert row["auth_profile_id"] == profile["id"]

    def test_unbinds_auth_profile(self) -> None:
        feed = create_feed(FeedCreate(url="https://example.com/feed2.xml"))
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="Test",
                domain="substack.com",
                cookie_json={"k": "v"},
            )
        )
        update_feed_auth(feed["id"], profile["id"])
        update_feed_auth(feed["id"], None)
        with closing(connect(get_settings())) as conn:
            row = conn.execute(
                "SELECT auth_profile_id FROM feeds WHERE id = ?",
                (feed["id"],),
            ).fetchone()
        assert row["auth_profile_id"] is None


PRIVATE_SUBSTACK_FEED = b"""<?xml version="1.0" encoding="UTF-8" ?>
<rss version="2.0">
  <channel>
    <title>Private Newsletter</title>
    <link>https://private.substack.com</link>
    <description>Private posts</description>
    <item>
      <guid>https://private.substack.com/p/secret-post</guid>
      <title>Secret Post</title>
      <link>https://private.substack.com/p/secret-post</link>
      <pubDate>Sun, 29 Jun 2026 12:00:00 GMT</pubDate>
      <description>Summary for paid subscribers only.</description>
    </item>
  </channel>
</rss>
"""


class TestSyncUsesAuthCookies:
    def test_sync_injects_cookies_into_feed_fetch(self) -> None:
        captured_headers: dict[str, str] = {}

        def cookie_fetcher(url: str, headers: dict[str, str], timeout: float) -> httpx.Response:
            captured_headers.update(headers)
            if "feed" in url or "rss" in url:
                return httpx.Response(status_code=200, content=PRIVATE_SUBSTACK_FEED)
            return httpx.Response(status_code=200, content=b"<html><body><article><p>Article text.</p></article></body></html>")

        settings = get_settings()
        feed = create_feed(FeedCreate(url="https://private.substack.com/feed"))
        profile = create_auth_profile(
            AuthProfileCreate(
                source_type="substack",
                label="Session",
                domain="substack.com",
                cookie_json={"substack.sid": "session-abc-123"},
            )
        )
        update_feed_auth(feed["id"], profile["id"])

        run_sync(SyncRequest(), settings=settings, fetcher=cookie_fetcher)

        assert "Cookie" in captured_headers
        assert "substack.sid=session-abc-123" in captured_headers["Cookie"]


class TestAuthProfileAPI:
    def test_api_create_auth_profile(self, auth_headers: dict[str, str]) -> None:
        client = TestClient(app)
        response = client.post(
            "/auth/substack",
            json={
                "label": "API Test Session",
                "domain": "substack.com",
                "cookie_json": {"substack.sid": "test-api-123"},
                "expires_at": "2026-12-01T00:00:00Z",
            },
            headers=auth_headers,
        )
        assert response.status_code == 201
        profile = response.json()["auth_profile"]
        assert profile["source_type"] == "substack"
        assert profile["label"] == "API Test Session"
        assert "cookie_json" not in profile
        assert "encrypted_cookie_json" not in profile

    def test_api_delete_auth_profile(self, auth_headers: dict[str, str]) -> None:
        from app.main import app
        client = TestClient(app)
        create_resp = client.post(
            "/auth/substack",
            json={
                "label": "To Delete",
                "domain": "substack.com",
                "cookie_json": {"substack.sid": "x"},
            },
            headers=auth_headers,
        )
        auth_id = create_resp.json()["auth_profile"]["id"]
        delete_resp = client.delete(f"/auth/substack/{auth_id}", headers=auth_headers)
        assert delete_resp.status_code == 200
        assert delete_resp.json()["status"] == "deleted"

    def test_api_list_never_returns_cookies(self, auth_headers: dict[str, str]) -> None:
        from app.main import app
        client = TestClient(app)
        client.post(
            "/auth/substack",
            json={
                "label": "Test",
                "domain": "substack.com",
                "cookie_json": {"substack.sid": "super-secret"},
            },
            headers=auth_headers,
        )
        resp = client.get("/auth/substack", headers=auth_headers)
        assert resp.status_code == 200
        body = resp.text
        assert "super-secret" not in body
        assert "cookie_json" not in body

