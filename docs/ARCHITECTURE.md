# Personal Offline Media Player — Architecture & Implementation Plan

## 1. Overview & Goals

An offline-first Personal Offline Media Player for Android (inspired by MX Player) with a companion FastAPI backend and Next.js web application for optional subtitle discovery, metadata, user accounts, and watchlist synchronization.

**Non-negotiable principles:**
- **Offline-first playback**: Browsing, importing, organizing, subtitle loading, and video playback work 100% offline.
- **User privacy**: Personal video files are never uploaded automatically to any server.
- **SAF-first storage**: Access user-selected folders/files via Android Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE` / `ACTION_OPEN_DOCUMENT`) with persisted URI permissions.
- **Codec-aware playback**: Media3 ExoPlayer paired with an FFmpeg software decoder extension (`NextLib` / `media3-ffmpeg-decoder`) so MKV/AVI/AC-3/E-AC-3/DTS streams play reliably.

---

## 2. Monorepo Structure

```text
d:\MX player\
├── android\          # Kotlin + Jetpack Compose + Media3 + Room + Hilt (single :app module)
├── backend\          # Python FastAPI + SQLAlchemy 2.0 + Alembic + PostgreSQL
├── web\              # Next.js (App Router) + TypeScript + Tailwind CSS
├── infra\            # Dockerfiles, Nginx/TLS config, env templates
├── docs\             # Architecture, API spec, user documentation
└── docker-compose.yml
```

### Android Package Layout (`com.mxoffline.player`)
Single `:app` module organized by clean `core/` and `feature/` packages:
- `core/model`: Domain models & enums (`MediaType`, `ThemeMode`, `AspectRatioMode`, `SubtitleFormat`).
- `core/database`: Room `AppDatabase`, entities, DAOs, type converters.
- `core/datastore`: Preferences DataStore (`UserSettingsRepository`) + encrypted auth token storage.
- `core/media`: SAF tree scanner, filename parser (`MediaFilenameParser`), `MediaMetadataRetriever` metadata/thumbnail extractor, `WorkManager` library sync worker.
- `core/player`: Media3 `ExoPlayer` controller, `DefaultRenderersFactory` + FFmpeg extension, live `OffsettingSubtitleParser` (`±ms`), `MediaSession` & PiP support.
- `core/network`: Retrofit/OkHttp REST client for optional website subtitle discovery & account sync.
- `core/ui`: Material 3 dark-default theme, shared media cards, thumbnails, navigation shell.
- `feature/home`: Continue Watching, Recently Added, Recently Played, Movies, TV Series, Favorites, Collections, Search.
- `feature/movies`: Movie grid/list, sorting/filtering, metadata editor.
- `feature/series`: TV Series list → Series Detail (Seasons → Episodes) + manual editor.
- `feature/library`: SAF folder import, rescan/refresh, clean unavailable files, custom playlists/collections.
- `feature/player`: Immersive MX-inspired player with touch gestures (brightness/volume/seek), lock, speed, aspect ratio, orientation, PiP, audio/subtitle track selection, subtitle sync & styling, online subtitle search sheet.
- `feature/settings`: Theme, playback defaults, subtitle defaults, website account sync, cache/storage tools.

---

## 3. Local Room Database Schema

Entities:
1. **`MediaFile`** (`media_files`): `id`, `contentUri` (UNIQUE), `treeUri`, `fileName`, `displayTitle`, `mimeType`, `containerFormat`, `videoCodec`, `audioCodec`, `width`, `height`, `durationMs`, `fileSizeBytes`, `thumbnailPath`, `mediaType` (`MOVIE | EPISODE | OTHER`), `dateAdded`, `lastModified`, `isAvailable`.
2. **`Movie`** (`movies`): `id`, `mediaFileId` (FK -> `MediaFile`, UNIQUE, CASCADE), `title`, `year`, `description`, `posterPath`, `customThumbnailPath`.
3. **`TVSeries`** (`tv_series`): `id`, `title`, `normalizedTitle` (INDEX), `description`, `posterPath`, `dateAdded`.
4. **`Season`** (`seasons`): `id`, `seriesId` (FK -> `TVSeries`, CASCADE), `seasonNumber`, `title` (`UNIQUE(seriesId, seasonNumber)`).
5. **`Episode`** (`episodes`): `id`, `mediaFileId` (FK -> `MediaFile`, UNIQUE, CASCADE), `seasonId` (FK -> `Season`, CASCADE), `episodeNumber`, `title`, `description`, `customThumbnailPath`.
6. **`Subtitle`** (`subtitles`): `id`, `mediaFileId` (FK -> `MediaFile`, CASCADE), `localFilePath`, `languageCode`, `languageLabel`, `format` (`SRT | VTT`), `source` (`LOCAL | WEBSITE`), `remoteSubtitleId`, `syncOffsetMs`, `isDefault`.
7. **`Playlist`** (`playlists`): `id`, `name`, `description`, `createdAt`, `isSmartCollection`.
8. **`PlaylistMediaCrossRef`** (`playlist_media_cross_ref`): `playlistId`, `mediaFileId`, `sortOrder` (composite PK).
9. **`WatchHistory`** (`watch_history`): `mediaFileId` (PK/FK -> `MediaFile`, CASCADE), `lastPositionMs`, `durationMs`, `progressPercent`, `isCompleted`, `lastPlayedAt`.
10. **`Favorite`** (`favorites`): `mediaFileId` (PK/FK -> `MediaFile`, CASCADE), `addedAt`.
11. **`UserSettings`** (`user_settings`): Room entity (synced/backed alongside Jetpack DataStore preferences) storing theme mode, default speed, orientation preference, default subtitle language, font size, bottom margin, text color, background opacity, auto-play next episode, resume behavior.
12. **`WatchedFolder`** (`watched_folders`): `treeUri` (PK), `displayName`, `lastScannedAt`, `autoScanEnabled`.

---

## 4. Remote PostgreSQL Schema (Optional Companion)

- `users`: `id`, `email`, `password_hash`, `display_name`, `is_active`, `created_at`
- `refresh_tokens`: `id`, `user_id`, `token_hash`, `expires_at`, `revoked`
- `series_metadata`: `id`, `title`, `normalized_title`, `year`, `overview`, `poster_url`, `imdb_id`
- `episodes_metadata`: `id`, `series_id`, `season_number`, `episode_number`, `title`, `overview`
- `subtitles`: `id`, `media_type`, `title`, `series_id`, `season_number`, `episode_number`, `language_code`, `language_label`, `format`, `file_storage_key`, `sha256`, `license_type`, `attribution`, `download_count`, `created_at`
- `user_watchlist`: `id`, `user_id`, `series_id`, `title`, `media_type`, `status`, `updated_at`

---

## 5. Implementation Roadmap

1. **Phase 2 — Android Foundation**: SDK/CLI setup, Gradle Kotlin DSL + Compose + Hilt + Room DB + DataStore + SAF persistence + DAO/DataStore unit tests.
2. **Phase 3 — Media Management & Smart Detection**: Filename parser, WorkManager folder scanner, metadata/duration/resolution & thumbnail extraction, manual editing UI, Library/Movies/TV Series screens + unit tests.
3. **Phase 4 — Video Player & Local Subtitles**: Media3 ExoPlayer + FFmpeg extension, MX gestures (brightness/volume/seek), lock/speed/aspect/orientation/PiP, WatchHistory resume, audio/subtitle tracks, SRT/VTT validator, live `±ms` offset & styling + tests.
4. **Phase 5 — Backend & Next.js Website**: FastAPI + PostgreSQL + Alembic + JWT auth + subtitle discovery/upload/download API + watchlist sync + Next.js web app + pytest/build checks.
5. **Phase 6 — Integration & Performance**: Connect Android app to companion REST API for subtitle search/download & watchlist sync, test offline resilience, profile large collections.
6. **Phase 7 — Release Prep**: App icon, splash screen, ProGuard/R8, docs, release build & Docker deployment setup.
