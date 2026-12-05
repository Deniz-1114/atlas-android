# Atlas (`app.atlas.tv`)

**Atlas** is an open-source, native Android & Android TV (**Chromecast with Google TV**) streaming application built with **Kotlin**, **Jetpack Compose**, and **Media3 ExoPlayer**, powered by an embedded/remote Go media engine (`anthology-dav`).

Watch **Movies, Series, Anime**, and **Live Turkish TV** with a native Electronic Program Guide (EPG) — completely standalone on your device or connected to your home server.

---

## Features

- **Universal Phone & Google TV UI**
  - Adaptive dark cinematic interface: touch-optimized bottom navigation on Android phones/tablets and a D-pad-friendly side navigation rail with focus highlights on **Chromecast with Google TV** / Android TV.
  - Built-in **Voice Search** on both TV remotes and phones.
- **Hybrid Server Architecture (Settings)**
  - **On-Device Mode (Default):** Runs the Go media engine directly inside the app via a background Foreground Service (`127.0.0.1:8085`) — zero external server required.
  - **LAN Sharing (`0.0.0.0:8085`):** Optionally expose your phone's embedded server on your local Wi-Fi so TVs or other players (like Kodi/VLC) can connect.
  - **External Server Mode:** Point Atlas to a dedicated home server (e.g. `http://debian:8085`, a LAN IP, or a Tailscale address) with a built-in connection tester.
- **Movies, Series & Anime Discovery**
  - Curated TMDB Home carousels (Trending, Popular Movies/Series/Anime, Top Rated) and unified TMDB Search.
  - Extended detail pages with season/episode browsing, background provider pre-warming, **Library / Watchlist** management, and **TMDB Recommendations**.
- **Live TV + Native Turkish EPG**
  - 380+ channels organized by category with real-time **Now / Next** program progress and instant one-click playback.
- **Media3 ExoPlayer**
  - Hardware-accelerated HLS & MP4/MKV playback.
  - In-player **Source / Mirror & Audio Track Switcher** (switch between providers or multi-audio streams like Turkish Dub & Original Audio on the fly).
  - Embedded & external **Turkish / English Subtitle** support.
  - Automatic **Resume Watching** progress tracking and **Next Episode** button.

---

## Installation

### 1. Download the APK
Go to the **[Releases](../../releases)** page and download:
- **`Atlas-v1.1.1-universal-release.apk`** (supports both 64-bit phones `arm64-v8a` and 32-bit streaming sticks `armeabi-v7a` like Chromecast with Google TV).

### 2. Install on Android Phone / Tablet
1. Open the downloaded `.apk` file from your browser or **Files** app.
2. Allow **"Install unknown apps"** if prompted, then tap **Install**.

### 3. Install on Chromecast with Google TV / Android TV
1. Enable **Developer Options** on your TV (*Settings -> System -> About -> click Android TV OS build 7 times*).
2. Install a file transfer / downloader app (such as **Downloader** or **Send Files to TV**) from Google Play, or use ADB from a computer:
   ```bash
   adb connect <TV_IP>:5555
   adb install -r Atlas-v1.1.1-universal-release.apk
   ```
3. Launch **Atlas** from your TV Apps row.

---

## Quick Setup Guide

### Using On-Device Mode (Recommended for Standalone Use)
1. Open **Atlas** — **On-Device Mode** is enabled by default.
2. Wait 1–2 seconds on first launch for the embedded engine to start and load TMDB carousels.
3. Optional: In **Settings (Ayarlar)**, toggle **Yerel Ağda Paylaş (LAN 0.0.0.0)** if you want other devices on your Wi-Fi to access the server.

### Using an External Server (Home Server / NAS / Tailscale)
1. Run `anthology-dav` on your server (port `8085`).
2. In **Atlas -> Ayarlar (Settings)**, select **Harici Sunucuya Bağlan**.
3. Enter your server URL (for example `http://debian:8085` or `http://192.168.1.100:8085`).
4. Tap **Bağlantıyı Test Et** to verify provider & Live TV status, then tap **Kaydet ve Kullan**.

---

## Player & TV Remote Controls

- **Tap / D-Pad Center (`Enter`)**: Toggle playback controls overlay.
- **D-Pad Left / Right** *(when controls are hidden or seekbar is focused)*: Seek `-15s` / `+15s` on VOD titles.
- **Tune Icon (Kaynak & Ses)**: Switch audio tracks (e.g., Turkish / Original) or pick another provider mirror.
- **CC Icon (Altyazı)**: Switch embedded or external Turkish/English subtitles, or turn subtitles off.

---

## Building from Source

This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that compiles the Go `gomobile` core (`anthologycore.aar`) and builds universal Debug & Release APKs automatically.

- **Push to `main`**: Builds APKs and uploads them as GitHub Actions artifacts (`atlas-android-apks`).
- **Push a version tag** (e.g. `git tag v1.1.1 && git push origin v1.1.1`): Builds APKs and automatically publishes them to **GitHub Releases**.

### Local Build Requirements
- JDK 17
- Go 1.26+ with `gomobile` & `gobind`
- Android SDK (API 35) & Android NDK (r27+)
- Gradle 8.11+

```bash
cd core
gomobile bind -v -androidapi 24 -target=android/arm64,android/arm -ldflags="-s -w" -o ../app/libs/anthologycore.aar ./mobile
cd ..
gradle assembleRelease
```

---

## Project Structure

```text
atlas-android/
├── app/                          # Kotlin + Jetpack Compose + Media3 Android app
│   └── src/main/java/app/atlas/tv/
│       ├── data/                 # Models, OkHttp repository, DataStore settings
│       ├── service/              # Android ForegroundService hosting the Go engine
│       └── ui/                   # Home, Search, Detail, Live TV, Library, Settings, Player
├── core/                         # Embedded anthology-dav Go engine + mobile bindings
│   ├── live/                     # Live TV catalog, resolvers, and native Turkish EPG
│   ├── mobile/                   # gomobile-compatible StartServer / StopServer API
│   ├── providers/                # TMDB discovery/details & streaming providers
│   ├── server/                   # Shared HTTP / WebDAV server bootstrap
│   ├── stream/                   # Multi-provider stream & subtitle proxy/resolver
│   └── web/                      # REST APIs & Web UI handlers
└── .github/workflows/
    └── build-apk.yml             # CI workflow to build .aar, .apk, and GitHub Releases
```
