from collections.abc import AsyncGenerator
from pathlib import Path

import pytest
import pytest_asyncio
from httpx import ASGITransport, AsyncClient
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine

from app.core.config import settings
from app.db.base import Base
from app.db.session import get_db
from app.main import app


@pytest_asyncio.fixture
async def client(tmp_path: Path) -> AsyncGenerator[AsyncClient, None]:
    db_file = tmp_path / "test_companion.db"
    sub_dir = tmp_path / "subtitles"
    sub_dir.mkdir(parents=True, exist_ok=True)
    settings.subtitle_storage_dir = str(sub_dir)
    settings.seed_demo_catalog = False

    engine = create_async_engine(f"sqlite+aiosqlite:///{db_file.as_posix()}")
    session_factory = async_sessionmaker(engine, class_=AsyncSession, expire_on_commit=False)

    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)

    async def override_get_db() -> AsyncGenerator[AsyncSession, None]:
        async with session_factory() as session:
            yield session

    app.dependency_overrides[get_db] = override_get_db
    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as ac:
        yield ac

    app.dependency_overrides.clear()
    await engine.dispose()


@pytest.mark.asyncio
async def test_auth_subtitles_metadata_and_watchlist_end_to_end(client: AsyncClient):
    # 1. Register user
    reg = await client.post(
        "/api/v1/auth/register",
        json={
            "email": "alex@example.com",
            "password": "StrongPassword123",
            "display_name": "Alex",
        },
    )
    assert reg.status_code == 201
    tokens = reg.json()
    access = tokens["access_token"]
    refresh = tokens["refresh_token"]
    headers = {"Authorization": f"Bearer {access}"}

    # 2. Check /me
    me = await client.get("/api/v1/auth/me", headers=headers)
    assert me.status_code == 200
    assert me.json()["email"] == "alex@example.com"

    # 3. Create series metadata
    series_resp = await client.post(
        "/api/v1/metadata/series",
        headers=headers,
        json={
            "title": "Severance",
            "year": 2022,
            "overview": "Mark leads a team of office workers whose memories have been surgically divided.",
            "episodes": [
                {"season_number": 1, "episode_number": 1, "title": "Good News About Hell"},
            ],
        },
    )
    assert series_resp.status_code == 201
    series_id = series_resp.json()["id"]

    # 4. Upload valid SRT subtitle
    srt_bytes = b"1\n00:00:01,000 --> 00:00:04,000\nWho are you?\n"
    upload_resp = await client.post(
        "/api/v1/subtitles",
        headers=headers,
        data={
            "title": "Severance",
            "media_type": "episode",
            "language_code": "en",
            "language_label": "English",
            "license_type": "CC-BY-4.0",
            "attribution": "Community contributor",
            "series_id": str(series_id),
            "season_number": "1",
            "episode_number": "1",
        },
        files={"file": ("severance_s01e01.srt", srt_bytes, "application/x-subrip")},
    )
    assert upload_resp.status_code == 201
    sub_id = upload_resp.json()["id"]

    # 5. Reject invalid subtitle upload
    bad_upload = await client.post(
        "/api/v1/subtitles",
        headers=headers,
        data={
            "title": "Severance",
            "media_type": "episode",
            "language_code": "en",
            "language_label": "English",
            "license_type": "CC-BY-4.0",
        },
        files={"file": ("bad.exe", b"MZ\x90\x00not a subtitle", "application/octet-stream")},
    )
    assert bad_upload.status_code == 400

    # 6. Search & Download subtitle (offline-friendly unauthenticated search)
    search_resp = await client.get(
        "/api/v1/subtitles/search",
        params={"q": "Severance", "season": 1, "episode": 1},
    )
    assert search_resp.status_code == 200
    assert search_resp.json()["total"] == 1
    assert search_resp.json()["items"][0]["id"] == sub_id

    dl_resp = await client.get(f"/api/v1/subtitles/{sub_id}/download")
    assert dl_resp.status_code == 200
    assert b"Who are you?" in dl_resp.content
    assert "X-Subtitle-Sha256" in dl_resp.headers

    # 7. Watchlist upsert, list, delete
    wl_post = await client.post(
        "/api/v1/watchlist",
        headers=headers,
        json={"title": "Severance", "media_type": "series", "status": "watching", "series_id": series_id},
    )
    assert wl_post.status_code == 200
    item_id = wl_post.json()["id"]

    wl_list = await client.get("/api/v1/watchlist", headers=headers)
    assert wl_list.status_code == 200
    assert len(wl_list.json()) == 1

    wl_del = await client.delete(f"/api/v1/watchlist/{item_id}", headers=headers)
    assert wl_del.status_code == 204

    # 8. Refresh rotation & logout
    ref_resp = await client.post("/api/v1/auth/refresh", json={"refresh_token": refresh})
    assert ref_resp.status_code == 200
    new_refresh = ref_resp.json()["refresh_token"]

    # Old refresh token must fail after rotation
    reused_resp = await client.post("/api/v1/auth/refresh", json={"refresh_token": refresh})
    assert reused_resp.status_code == 401

    logout_resp = await client.post("/api/v1/auth/logout", json={"refresh_token": new_refresh})
    assert logout_resp.status_code == 204
