# Companion REST API Specification

Base URL: `https://<your-host>` (default local emulator development: `http://10.0.2.2:8000`)

Interactive OpenAPI / Swagger UI is served by FastAPI at `/docs`.

## Privacy Contract
- Personal video files stored on the Android device are **never** uploaded to this API.
- All endpoints are optional; local library scanning, thumbnails, watch history, subtitles, and playback work 100% offline.

## Authentication (`/api/v1/auth`)
- `POST /api/v1/auth/register` — `{ email, password, display_name }` → `201` `{ access_token, refresh_token, token_type, user }`
- `POST /api/v1/auth/login` — `{ email, password }` → `200` `{ access_token, refresh_token, token_type, user }`
- `POST /api/v1/auth/refresh` — `{ refresh_token }` → `200` rotated token pair (`401` if reused or revoked)
- `POST /api/v1/auth/logout` — `{ refresh_token }` → `204`
- `GET /api/v1/auth/me` — Bearer JWT → `200` user profile

## Subtitle Discovery & Download (`/api/v1/subtitles`)
- `GET /api/v1/subtitles/search`
  - Query parameters: `q`, `media_type` (`movie` | `episode`), `season`, `episode`, `language_code`, `limit`, `offset`
  - Response: `{ total, items: [{ id, media_type, title, series_id, season_number, episode_number, language_code, language_label, format, sha256, license_type, attribution, download_count, created_at }] }`
- `POST /api/v1/subtitles` (Bearer JWT, `multipart/form-data`)
  - Fields: `title`, `media_type`, `language_code`, `language_label`, `license_type`, optional `attribution`, `series_id`, `season_number`, `episode_number`, and `file` (`.srt` or `.vtt`, max 5 MB, UTF-8/CP1252 validated)
- `GET /api/v1/subtitles/{subtitle_id}/download`
  - Streams validated UTF-8 `.srt` or `.vtt` file with headers `Content-Disposition`, `X-Content-Type-Options: nosniff`, and `X-Subtitle-Sha256`.

## Series & Episode Metadata (`/api/v1/metadata`)
- `GET /api/v1/metadata/series?q=...` — List/search series metadata
- `GET /api/v1/metadata/series/{series_id}` — Series details + ordered episodes
- `POST /api/v1/metadata/series` (Bearer JWT) — Create series + episode metadata

## Personal Watchlist Sync (`/api/v1/watchlist`, Bearer JWT)
- `GET /api/v1/watchlist` — List synced items
- `POST /api/v1/watchlist` — Upsert `{ title, media_type, status, series_id? }`
- `DELETE /api/v1/watchlist/{item_id}` — Remove item
