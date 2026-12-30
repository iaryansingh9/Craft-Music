<p align="left"><img src="docs/assets/craft-logo.png" alt="Craft Music N2 Optical Play Shard Logo" width="76" height="76" align="right" /></p>

# Craft Music (`com.craftmusic.app`)

**Craft Music** is an ad-free, zero-login, privacy-first **music & video streaming, local media player, and offline downloader** built with **Kotlin & Compose Multiplatform** across **Android**, **Windows 10/11**, and **Linux** using Clean Architecture (MVVM).

- **Website (GitHub Pages):** [https://iaryansingh9.github.io/Craft-Music/](https://iaryansingh9.github.io/Craft-Music/)
- **Interactive UI Preview:** [https://iaryansingh9.github.io/Craft-Music/preview.html](https://iaryansingh9.github.io/Craft-Music/preview.html)
- **Download Release v1.0.1 (Android APK, Windows MSI/EXE, Linux DEB):** [GitHub Releases](https://github.com/iaryansingh9/Craft-Music/releases/tag/v1.0.1)

---

## Screenshots

### Desktop Home (Aurora Dark • Liquid Blur 65%)
![Desktop Home](docs/screenshots/desktop-home.png)

### Desktop Now Playing (Ambient Lighting • Synced Lyrics Above Wave)
![Desktop Now Playing](docs/screenshots/desktop-now-playing.png)

### StandBy Desk Dock Mode (Clock • Lyrics Spotlight • Visualizer)
![Desktop Desk Dock](docs/screenshots/desktop-desk-dock.png)

### Pure Native Black (`#000000` AMOLED) Settings & About Page
| Settings (`Pure Native Black`) | About (`AryanCraft • @iaryansingh9`) |
| --- | --- |
| ![Settings Pure Black](docs/screenshots/desktop-settings-black.png) | ![About Craft Music](docs/screenshots/desktop-about.png) |

### Mobile Now Playing (Android Portrait) & Landing Website
| Mobile Now Playing (Lyrics Swap) | Deployment Website (`docs/index.html`) |
| --- | --- |
| ![Mobile Now Playing](docs/screenshots/mobile-now-playing.png) | ![Website Landing](docs/screenshots/website-landing.png) |

---

## Key Features

- **Zero Login, Zero Ads, Zero Tracking:** No paid API keys, no telemetry, no Google account sign-in required.
- **Audio & Video Streaming (`:data:extractor`):** Isolated `NewPipeExtractor` module resolves YouTube audio (`Opus` / `M4A`) and high-efficiency video (`AV1` / `VP9` / `H.264 MP4`) streams with instant **Audio / Video** switching inside the player.
- **Complete 6-Theme Engine:**
  - `Aurora Dark` (default)
  - `Aurora Light`
  - `Pure Native Black` (`#000000` AMOLED pitch black across every surface)
  - `Minimal Gray`
  - `Soft Forest Green`
  - `Warm Paper`
- **Liquid Blur vs. Solid Matte Surfaces:** Live Glass Blur Intensity slider (`0–100%`, default `65%`) + dynamic **thumbnail-matched Ambient Lighting**.
- **Gesture-Driven Player UX:**
  - Swipe **Up** on the persistent Mini-Player / Player Bar to maximize.
  - Swipe **Down** anywhere on Now Playing or Desk Dock to minimize.
  - Swipe **Left / Right** on album art or Mini-Player to skip tracks.
  - Portrait **LYRICS** toggle swaps artwork in place cleanly; Landscape displays synced lyrics directly above the progress wave alongside cover art.
  - **5 Custom Progress Waves:** *Material 3 Wave*, *Dual Silk Helix*, *Apple Glass Pill Glow*, *Elastic Sonic Beam*, and *Aurora Comet Ribbon* (independently configurable for Normal Mode and Desk Dock).
  - **Selectable Layouts:** *YT Music Clean* (default Normal), *StandBy Classic* (default Desk Dock), plus optional *Edge-Fade Split* and *Nebula Fullscreen Hero*.
- **StandBy Desk Dock Mode:** Large digital clock, live date, synced lyrics spotlight, 24-bar animated visualizer, and screen-awake (`WAKE_LOCK`) toggle.
- **Offline Downloader & Offline-Only Mode:**
  - Audio prioritizes space-saving **Opus** (plus **M4A**); Video prioritizes **AV1 / VP9** HD muxed streams (plus **H.264 MP4** fallback).
  - Save privately inside **App Internal Storage** or publicly in **`Music/CraftMusic/` & `Movies/CraftMusic/`** (`MediaStore` on Android; home folders on Desktop).
  - Pause, resume, cancel, single-tap delete, and **Offline Only Mode**.
- **Local Device Media Player:** Scans local audio (`MP3`, `OPUS`, `FLAC`, `M4A`, `WAV`) and video (`MP4`, `MKV`, `WEBM`) files with instant search and sorting.
- **YouTube Import Without Login:** Import any public/unlisted YouTube playlist URL or private **Google Takeout `.csv`** exports.
- **Settings -> About Page:** Dedicated About page showing Developer (`AryanCraft` / `@iaryansingh9`), Author profile, official GitHub Pages Website link (`https://iaryansingh9.github.io/Craft-Music/`), and separate GitHub repository link.

---

## Project Modules (Clean Architecture)

```text
Craft-Music/
├── core/model/       # Shared domain models, enums, player layouts, settings & stream bundles
├── core/database/    # SQLDelight local persistence (tracks, playlists, search history, downloads, settings)
├── data/extractor/   # Isolated StreamExtractorRepository (NewPipeExtractor + OkHttp + Takeout CSV parser)
├── composeApp/       # Compose Multiplatform UI + Android (Media3 ExoPlayer) & Desktop (vlcj) engines
├── docs/             # Responsive GitHub Pages landing website (docs/index.html) & interactive UI preview
└── .github/workflows/# Cross-platform CI build & packaging for Android APK, Linux DEB/tarball, Windows MSI/EXE
```

Updating `NewPipeExtractor` only requires bumping `newpipe-extractor` in `gradle/libs.versions.toml`; all extraction lives cleanly behind [`StreamExtractorRepository`](data/extractor/src/commonMain/kotlin/com/craftmusic/data/extractor/StreamExtractorRepository.kt).

---

## Google Takeout Private Playlist / Liked Songs Import Guide

1. Go to [takeout.google.com](https://takeout.google.com) -> **Deselect all** -> enable **YouTube and YouTube Music**.
2. Click **All YouTube data included** -> select **playlists** and export.
3. Unzip the archive and locate files such as `Liked videos.csv` or custom playlist `.csv` files under `YouTube and YouTube Music/playlists/`.
4. In **Craft Music**, open **Library -> Import YT / CSV -> Pick Liked videos.csv File** (or paste CSV rows).
5. Craft Music parses every `Video ID` locally without login and hydrates metadata lazily via `:data:extractor`.

---

## Build & Run Commands

### Run Unit Tests
```bash
./gradlew :core:model:test :data:extractor:desktopTest :composeApp:desktopTest
```

### Build Android APK
```bash
./gradlew :composeApp:assembleDebug
# Release APK (signed for verification)
./gradlew :composeApp:assembleRelease
```

### Run & Package Desktop (Linux & Windows)
```bash
# Run Desktop app directly
./gradlew :composeApp:run

# Package native Linux DEB / AppImage (on Linux)
./gradlew :composeApp:packageDeb :composeApp:packageAppImage

# Package Windows MSI / EXE (on Windows)
./gradlew :composeApp:packageMsi :composeApp:packageExe
```

---

## Android Permissions

Configured in `composeApp/src/androidMain/AndroidManifest.xml`:
- `INTERNET` — Ad-free stream resolution and artwork loading
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` — Lock-screen & background audio via Media3 `MediaSessionService`
- `POST_NOTIFICATIONS` — Media notification controls and download progress
- `WAKE_LOCK` — Keep screen awake during StandBy Desk Dock Mode
- `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) — Local media scanner
