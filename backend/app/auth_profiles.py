"""CRUD operations for auth profiles (cookie sessions for paywalled feeds)."""

from contextlib import closing
from dataclasses import dataclass
import json
from typing import Any
from uuid import uuid4

from app.config import Settings, get_settings
from app.db import connect


@dataclass(frozen=True, kw_only=True)
class AuthProfileCreate:
    source_type: str = "substack"
    label: str
    domain: str
    cookie_json: dict[str, str]
    expires_at: str | None = None


# TODO: Encrypt cookie_json before storing. For now we store as plain JSON in
# the encrypted_cookie_json column to avoid scope creep in this phase.
def create_auth_profile(
    profile: AuthProfileCreate,
    settings: Settings | None = None,
) -> dict[str, Any]:
    auth_id = f"auth_{uuid4().hex}"
    cookie_json_str = json.dumps(profile.cookie_json)

    with closing(connect(settings or get_settings())) as conn:
        row = conn.execute(
            """
            INSERT INTO auth_profiles (id, source_type, label, domain, encrypted_cookie_json, expires_at)
            VALUES (?, ?, ?, ?, ?, ?)
            RETURNING
                id,
                source_type,
                label,
                domain,
                expires_at,
                created_at,
                updated_at
            """,
            (
                auth_id,
                profile.source_type,
                profile.label,
                profile.domain,
                cookie_json_str,
                profile.expires_at,
            ),
        ).fetchone()
        conn.commit()
        return serialize_auth_profile(row)


def list_auth_profiles(settings: Settings | None = None) -> list[dict[str, Any]]:
    with closing(connect(settings or get_settings())) as conn:
        rows = conn.execute(
            """
            SELECT
                id,
                source_type,
                label,
                domain,
                expires_at,
                created_at,
                updated_at
            FROM auth_profiles
            ORDER BY created_at ASC
            """
        ).fetchall()
        return [serialize_auth_profile(row) for row in rows]


def get_auth_profile(
    auth_id: str,
    settings: Settings | None = None,
) -> dict[str, Any] | None:
    with closing(connect(settings or get_settings())) as conn:
        row = conn.execute(
            """
            SELECT
                id,
                source_type,
                label,
                domain,
                expires_at,
                created_at,
                updated_at
            FROM auth_profiles
            WHERE id = ?
            """,
            (auth_id,),
        ).fetchone()
        if row is None:
            return None
        return serialize_auth_profile(row)


def delete_auth_profile(
    auth_id: str,
    settings: Settings | None = None,
) -> dict[str, Any] | None:
    with closing(connect(settings or get_settings())) as conn:
        row = conn.execute(
            "SELECT id FROM auth_profiles WHERE id = ?",
            (auth_id,),
        ).fetchone()
        if row is None:
            return None
        conn.execute("DELETE FROM auth_profiles WHERE id = ?", (auth_id,))
        conn.commit()
        return {"status": "deleted", "auth_id": auth_id}


def update_feed_auth(
    feed_id: str,
    auth_profile_id: str | None,
    settings: Settings | None = None,
) -> None:
    with closing(connect(settings or get_settings())) as conn:
        conn.execute(
            "UPDATE feeds SET auth_profile_id = ? WHERE id = ?",
            (auth_profile_id, feed_id),
        )
        conn.commit()


def get_feed_cookies(
    feed_id: str,
    settings: Settings | None = None,
) -> dict[str, str] | None:
    with closing(connect(settings or get_settings())) as conn:
        row = conn.execute(
            """
            SELECT ap.encrypted_cookie_json
            FROM feeds f
            LEFT JOIN auth_profiles ap ON ap.id = f.auth_profile_id
            WHERE f.id = ?
            """,
            (feed_id,),
        ).fetchone()
    if row is None or row["encrypted_cookie_json"] is None:
        return None
    return json.loads(row["encrypted_cookie_json"])


def serialize_auth_profile(row: Any) -> dict[str, Any]:
    # NEVER include encrypted_cookie_json or cookie_json in serialized output.
    return {
        "id": row["id"],
        "source_type": row["source_type"],
        "label": row["label"],
        "domain": row["domain"],
        "expires_at": row["expires_at"],
        "created_at": row["created_at"],
        "updated_at": row["updated_at"],
    }
