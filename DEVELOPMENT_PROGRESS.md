# Development Progress — Personal Offline Media Player

## Current Status
**All Core Phases Implemented (Phases 1–6 + Release Build Prep)** — Android app, FastAPI companion backend, Next.js companion website, and Docker setup are implemented and verified via automated unit/integration tests and production/release builds.

## Completed
- **Architecture & Docs**: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/API_SPEC.md`](docs/API_SPEC.md), [`.gitignore`](.gitignore)
- **Phase 1 — Android Application Foundation**:
  - Gradle Kotlin DSL (`android/settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`), ProGuard/R8 rules (`app/proguard-rules.pro`)
  - Hilt DI (`MxOfflineApp`, `DatabaseModule`, `MediaModule`), Material 3 dark/light theme (`Theme.kt`, `Color.kt`, `Type.kt`), 5-tab navigation (`Home`, `Movies`, `Series`, `Library`, `Settings`), Room DB (12 entities, 7 DAOs), DataStore settings
- **Phase 2 — Local Media Management**:
  - SAF directory tree enumerator & single-video importer (`SafMediaScanner.kt`), `WorkManager` background scanning (`LibraryScanWorker.kt`)
  - `MediaFilenameParser.kt` (Series/Season/Episode vs Movie detection, release tag cleanup)
  - `VideoMetadataExtractor.kt` (`MediaMetadataRetriever` duration/resolution/thumbnail JPEG caching + `MediaExtractor` real video/audio codec inspection)
  - Manual metadata editing & Movie↔Episode reclassification (`MoviesScreen.kt`, `SeriesScreen.kt`), format/type filters & playlist assignment (`LibraryScreen.kt`)
- **Phase 3 — Video Playback Engine**:
  - Media3 ExoPlayer 1.7.1 + NextLib FFmpeg extension (`nextlib-media3ext:1.7.1-0.9.0`, `NextRenderersFactory` with `EXTENSION_RENDERER_MODE_ON`)
  - `PlayerScreen.kt` & `PlayerViewModel.kt`: Play/Pause, scrubbing + double-tap ±10s, left brightness gesture, right volume gesture, playback speed (`0.25x–3.0x`), aspect ratio (`Fit`, `Fill`, `Zoom`, `16:9`, `4:3`), orientation toggle, PiP mode (`MainActivity.kt`), control lock, audio/subtitle tracks, watch history resume & periodic save, previous/next episode navigation
- **Phase 4 — Local Subtitle Management**:
  - `SubtitleParserAndValidator.kt` (5 MB limit, UTF-8 / UTF-16 BOM / Windows-1252 normalization, `.srt`/`.vtt` cue validation)
  - `LocalSubtitleRepository.kt` (SAF import, private UTF-8 storage, per-subtitle `±ms` offset persistence)
  - Live `±100ms`/`±500ms` timing sync, font size, bottom position, text color, and background opacity customization
- **Phase 5 — Companion Backend & Website**:
  - FastAPI (`backend/app/`) + async SQLAlchemy 2.0 + Alembic (`0001_initial_schema.py`) + JWT auth (`auth.py`) + subtitle search/upload/download (`subtitles.py`) + series/episode metadata (`metadata.py`) + watchlist sync (`watchlist.py`) + open-licensed demo catalog seeder (`seed.py`)
  - Next.js 15 + TypeScript + Tailwind CSS (`web/src/app/`) pages: Home, Subtitles (search/download/upload), Series Metadata, Account & Watchlist, Docs & Support + `manifest.webmanifest`
  - Docker infrastructure: `docker-compose.yml`, `infra/backend.Dockerfile`, `infra/web.Dockerfile`
- **Phase 6 — Android ↔ Website Integration & Release Prep**:
  - Keystore AES-256-GCM token storage (`CompanionAuthStore.kt`), Retrofit/OkHttp client (`CompanionApiClient.kt`), `OnlineSubtitleRepository.kt` (SHA-256 verified downloads), `CompanionAccountRepository.kt`
  - Player *Search Subtitles on Website* sheet (`PlayerScreen.kt`), Settings *Companion Website & Watchlist Sync* (`SettingsScreen.kt`)
  - `network_security_config.xml` (HTTPS globally, localhost/`10.0.2.2` for local dev), adaptive launcher icon

## Build & Test Results
- **Android (`./gradlew testDebugUnitTest assembleDebug assembleRelease`)**:
  - `BUILD SUCCESSFUL`
  - `22` unit/integration tests across `11` suites (`MediaLibraryRepositoryTest`: 1, `AppDatabaseTest`: 3, `UserPreferencesRepositoryTest`: 1, `MediaFilenameParserTest`: 5, `MediaLibraryScannerTest`: 1, `CompanionAccountRepositoryTest`: 1, `PlaybackProgressCalculatorTest`: 3, `SeriesEpisodeNavigationTest`: 1, `LocalSubtitleRepositoryTest`: 1, `OnlineSubtitleRepositoryTest`: 2, `SubtitleParserAndValidatorTest`: 3) — **0 failures, 0 errors, 0 skipped**
  - Debug APK: `android/app/build/outputs/apk/debug/app-debug.apk` (48,192,536 bytes)
  - Release APK (R8 minified + resource-shrunk): `android/app/build/outputs/apk/release/app-release-unsigned.apk` (27,433,626 bytes)
- **Backend (`pytest -v`)**:
  - `4 passed` (`test_api_integration.py` end-to-end auth/subtitles/metadata/watchlist + `test_subtitle_validator.py`)
- **Website (`npm run typecheck && npm run build`)**:
  - `tsc --noEmit` passed; `next build` generated all 8 static pages cleanly

## Remaining Manual / Hardware Verification
- Run instrumented playback & gesture tests on an Android emulator or physical device with real MKV (AC-3/DTS/HEVC), MP4, AVI, MOV, and WebM sample files (no emulator/device connected in this environment).
- Configure a release signing keystore when ready to publish a signed APK/AAB.
- Optionally upgrade `next` in `web/package.json` to a newer patched 15.x release (`CVE-2025-66478` warning emitted during `npm install`).
