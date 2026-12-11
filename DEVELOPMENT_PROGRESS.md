# Development Progress — Personal Offline Media Player

## Current Phase
**Phase 1 — Android Application Foundation** (source & unit tests written; awaiting Android SDK/Gradle download completion to build & run tests)

## Completed
- Architecture & Implementation Plan documented in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- Root [`.gitignore`](.gitignore) configured for Android, Python/FastAPI, Next.js, and Docker
- Android Gradle configuration (`android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `android/gradle/libs.versions.toml`, `android/app/build.gradle.kts`, `android/app/proguard-rules.pro`)
- Manifest & resources (`AndroidManifest.xml`, `strings.xml`, `themes.xml`)
- Core models & enums (`core/model/Enums.kt`, `core/model/LibraryModels.kt`)
- Room Database foundation (`AppDatabase.kt`, `Converters.kt`, 12 entities, 7 DAOs)
- DataStore settings repository (`core/datastore/UserPreferencesRepository.kt`)
- Offline-first repository (`core/data/MediaLibraryRepository.kt`) & Hilt DI (`core/di/DatabaseModule.kt`)
- MX-inspired Material 3 dark/light theme & shared Compose components (`core/ui/theme/*`, `core/ui/components/MediaComponents.kt`)
- Navigation shell & 5-tab bottom navigation (`navigation/AppDestination.kt`, `navigation/AppNavHost.kt`)
- Functional MVVM screens & ViewModels:
  - `HomeScreen` / `HomeViewModel`
  - `MoviesScreen` / `MoviesViewModel`
  - `SeriesScreen` / `SeriesDetailScreen` / `SeriesViewModel` / `SeriesDetailViewModel`
  - `LibraryScreen` / `LibraryViewModel` (with SAF folder picker & custom playlist creation)
  - `SettingsScreen` / `SettingsViewModel`
- Entry points (`MxOfflineApp.kt`, `MainActivity.kt`)
- Unit tests written (`AppDatabaseTest.kt`, `UserPreferencesRepositoryTest.kt`, `MediaLibraryRepositoryTest.kt`)

## Currently Being Developed
- Downloading Android SDK `cmdline-tools` and `gradle-8.10.2` via IPv4 (`task-71`)
- Installing Android `platforms;android-35`, `build-tools;35.0.0`, and `platform-tools` via `sdkmanager`
- Running `./gradlew testDebugUnitTest assembleDebug`

## Pending Features
- **Phase 2**: Local Media Management (SAF tree scanner, `WorkManager` background sync, `MediaMetadataRetriever` metadata/thumbnail extractor, filename parser for Series/Season/Episode vs Movie, metadata editor)
- **Phase 3**: Video Playback Engine (Media3 ExoPlayer + FFmpeg extension, gestures, speed, aspect ratio, audio/subtitle tracks, watch history resume, next/prev episode, PiP)
- **Phase 4**: Subtitle Management (SRT/WebVTT validation, local picker, live `±ms` offset sync, size/color/position styling, website subtitle discovery)
- **Phase 5**: Backend & Website (FastAPI, PostgreSQL, SQLAlchemy, Alembic, JWT auth, subtitle API, watchlist sync, Next.js web app)
- **Phase 6**: Integration, offline/large-library/format testing, and performance optimization

## Build & Test Results
- Not yet compiled (waiting for Android SDK & Gradle download)

## Known Bugs / Environment Notes
- Network on this machine times out on IPv6 (`curl` default), while IPv4 (`curl -4` and `-Djava.net.preferIPv4Stack=true`) succeeds. Configured `gradle.properties` with `-Djava.net.preferIPv4Stack=true`.

## Next Development Tasks
1. Install Android SDK Platform 35 + Build Tools 35.0.0 once `task-71` completes.
2. Generate Gradle wrapper (`gradle wrapper`) and run `gradlew.bat testDebugUnitTest assembleDebug`.
3. Fix any compilation or test issues before starting Phase 2.
