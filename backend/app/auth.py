from fastapi import Depends, HTTPException, Request, status

from app.config import Settings, get_settings


def require_api_token(
    request: Request,
    settings: Settings = Depends(get_settings),
) -> None:
    expected = f"Bearer {settings.api_token}"
    received = request.headers.get("authorization")

    if received != expected:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail={
                "error": {
                    "code": "unauthorized",
                    "message": "Missing or invalid API token.",
                    "details": {},
                }
            },
        )

