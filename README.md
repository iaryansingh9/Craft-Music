<div align="center">
  <img src="docs/assets/craft-logo.png" alt="Craft Music Logo" width="156" height="156" />
  <h1>Craft Music (<code>com.craftmusic.app</code>)</h1>
  <p><strong>v1.0.2 &bull; Ad-Free Music &amp; HD Video Streaming &bull; Offline Downloader &bull; Local Media Player</strong></p>
  <p>Kotlin + Compose Multiplatform for <strong>Android</strong>, <strong>Windows 10/11</strong>, and <strong>Linux</strong> (Clean Architecture MVVM)</p>
</div>

- **Website (GitHub Pages):** [https://iaryansingh9.github.io/Craft-Music/](https://iaryansingh9.github.io/Craft-Music/)
- **Interactive UI Preview:** [https://iaryansingh9.github.io/Craft-Music/preview.html](https://iaryansingh9.github.io/Craft-Music/preview.html)
- **Download Latest Release (`v1.0.2` — Single Android APK, Windows MSI/EXE, Linux DEB):** [GitHub Releases](https://github.com/iaryansingh9/Craft-Music/releases/latest)

---

## Screenshots (`v1.0.2`)

### Desktop Home (Single-Row 3-Button Bar • Liquid Blur 65%)
![Desktop Home](docs/screenshots/desktop-home.png)

### Mobile Home (`Desk Dock | Local | Source` Switcher — Pure Native Black)
![Mobile Home](docs/screenshots/mobile-home.png)

### Ambient Glass Dock (`#000000` OLED • Clock • Synced Lyrics • Visualizer)
![Ambient Glass Dock](docs/screenshots/desktop-desk-dock.png)

### Modern Video Player (Auto-Hiding Controls • Fit/Fill/Zoom • `0.5x–2x` • PiP)
![Video Fullscreen Player](docs/screenshots/video-fullscreen.png)

### Desktop Now Playing & Mobile Portrait View
| Desktop Now Playing | Mobile Portrait Now Playing |
| --- | --- |
| ![Desktop Now Playing](docs/screenshots/desktop-now-playing.png) | ![Mobile Now Playing](docs/screenshots/mobile-now-playing.png) |

### Pure Native Black Settings, About & Deployment Website
| Settings (`Source` + Glowing Cards) | About (`v1.0.2 • @iaryansingh9`) |
| --- | --- |
| ![Settings Pure Black](docs/screenshots/desktop-settings-black.png) | ![About Craft Music](docs/screenshots/desktop-about.png) |

![Website Landing](docs/screenshots/website-landing.png)

---

## Key Features (`v1.0.2`)

- **Zero Login, Zero Ads, Zero Tracking:** No paid API keys, no telemetry, and no account sign-in required.
- **Dual Streaming Engine (`InnerTube` + `Mystify`):**
  - **InnerTube (default):** Uses `WEB_REMIX`, `ANDROID_VR`, and `ANDROID_MUSIC` endpoints (with optional desktop `yt-dlp`, `NewPipeExtractor`, and lossless/320k fallbacks) for home feed, search, lyrics, and deduplicated **`RDAMVM` Radio Up Next** queues (preventing duplicate uploads from repeating).
  - **Mystify:** Keyless 320k audio mix engine switchable cleanly from the top **Source** dropdown on Home or **Settings -> Playback / Music Source**.
  - **Fast Start & Caching:** Proactive next-2-track URL prefetching and **150 MB Media3 `SimpleCache`** on Android (`LeastRecentlyUsedCacheEvictor`).
- **Compact 3-Button Home Bar:** Single non-wrapping horizontal row featuring **`Desk Dock`**, **`Local`**, and **`Source`** (`InnerTube` / `Mystify`) synced seamlessly with Settings.
- **Ambient Glass Dock (`#000000` OLED Spatial Mode):** Replaced the older dock style with a pure OLED black ambient layout featuring radial artwork lighting, rounded cover/video preview, live clock, synced lyrics toggle, 24-bar visualizer, and `WAKE_LOCK` keep-awake toggle.
- **Modern Video Player Overhaul & Android PiP:**
  - Fit / Fill / Zoom aspect-ratio cycling and Portrait <-> Landscape rotation.
  - Double-tap left/right for `-10s` / `+10s` seek badges and vertical left/right swipes for Brightness & Volume HUDs.
  - Auto-hiding frosted controls (3.2s idle timeout), Screen Lock button, `0.5x–2.0x` playback speed menu, quality selector, and smooth **Android Picture-in-Picture (PiP)** on background/minimized video playback.
- **Complete 6-Theme Engine:** `Aurora Dark`, `Aurora Light`, `Pure Native Black` (`#000000` AMOLED pitch black everywhere), `Minimal Gray`, `Soft Forest Green`, and `Warm Paper`, paired with `0–100%` **Liquid Blur** vs **Solid Matte** surfaces and thumbnail-matched Ambient Lighting.
- **Gesture-Driven Player & 5 Progress Waves:** Swipe Up to maximize, Swipe Down anywhere to minimize, Swipe Left/Right on artwork or mini-player to skip, toggle inline **LYRICS**, and pick from 5 waves (*Material 3 Wave*, *Dual Silk Helix*, *Apple Glass Pill Glow*, *Elastic Sonic Beam*, *Aurora Comet Ribbon*).
- **Offline Downloader & Local Media Player:**
  - Audio prioritizes space-saving **Opus** (plus **M4A**); Video prioritizes **AV1 / VP9** muxed streams (plus **H.264 MP4** fallback) saved either privately or in **`Music/CraftMusic/` & `Movies/CraftMusic/`**.
  - Scans local audio (`MP3`, `OPUS`, `FLAC`, `M4A`, `WAV`) and video (`MP4`, `MKV`, `WEBM`) files under **Local**.
- **Playlist Link & Google Takeout CSV Import:** Import public/unlisted playlist URLs or private `.csv` exports locally without signing in.
- **Settings -> About Page:** Dedicated About page displaying Developer (`AryanCraft` / `@iaryansingh9`), Author profile, official GitHub Pages Website URL (`https://iaryansingh9.github.io/Craft-Music/`), and GitHub repository link.

---

## Project Modules (Clean Architecture)

```text
Craft-Music/
├── core/model/       # Domain models, StreamingSource, PlayerLayout, VideoAspectMode & settings
├── core/database/    # SQLDelight local persistence (tracks, playlists, search history, downloads, settings)
├── data/extractor/   # Isolated StreamExtractorRepository (InnerTubeMusicClient + Mystify + NewPipe + CSV)
├── composeApp/       # Compose Multiplatform UI + Android (Media3 150MB Cache + PiP) & Desktop (vlcj)
├── docs/             # Responsive GitHub Pages landing site (docs/index.html) & interactive preview
└── .github/workflows/# Cross-platform CI build & Release packaging (Android APK, Linux DEB, Windows MSI/EXE)
```

All stream extraction logic is isolated behind [`StreamExtractorRepository`](data/extractor/src/commonMain/kotlin/com/craftmusic/data/extractor/StreamExtractorRepository.kt); updating `NewPipeExtractor` only requires bumping `newpipe-extractor` in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

---

## Google Takeout Private Playlist / Liked Songs Import Guide

1. Go to [takeout.google.com](https://takeout.google.com) -> **Deselect all** -> enable **YouTube and YouTube Music**.
2. Click **All YouTube data included** -> select **playlists** and export.
3. Unzip the archive and locate files such as `Liked videos.csv` or custom playlist `.csv` files under `playlists/`.
4. In **Craft Music**, open **Settings -> Import Playlist Link / CSV** (or **Library -> Import**) -> **Pick Liked videos.csv File**.
5. Craft Music parses every `Video ID` locally without login and hydrates metadata lazily via `:data:extractor`.

---

## Build & Run Commands

### Run Unit Tests
```bash
./gradlew :data:extractor:desktopTest :composeApp:desktopTest
```

### Build Android Release APK
```bash
./gradlew :composeApp:assembleRelease
```

### Run & Package Desktop (Linux & Windows)
```bash
# Run Desktop app (or pass --smoke-test in headless mode)
./gradlew :composeApp:run

# Package native Linux DEB / AppImage (on Linux)
./gradlew :composeApp:packageDeb :composeApp:packageAppImage

# Package Windows MSI / EXE (on Windows)
./gradlew.bat :composeApp:packageMsi :composeApp:packageExe
```

---

## Android Permissions

Configured in [`composeApp/src/androidMain/AndroidManifest.xml`](composeApp/src/androidMain/AndroidManifest.xml):
- `INTERNET` — Ad-free stream resolution and artwork loading
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` — Lock-screen & background audio via Media3 `MediaSessionService` (`android:supportsPictureInPicture="true"` enabled on `MainActivity`)
- `POST_NOTIFICATIONS` — Media notification controls and download progress
- `WAKE_LOCK` — Keep screen awake during Ambient Glass Dock Mode
- `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) — Local media scanner
