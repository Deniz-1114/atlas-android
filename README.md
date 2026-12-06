# Atlas (`app.atlas.tv`)

**Atlas** is an open-source, native Android & Android TV (**Chromecast with Google TV**) streaming application built with **Kotlin**, **Jetpack Compose**, and **Media3 ExoPlayer**, powered by an embedded/remote Go media engine (`anthology-dav`).

Watch **Movies, Series, Anime**, and **Live Turkish TV** with a native Electronic Program Guide (EPG) — completely standalone on your device or connected to your home server.

---

## Features (`v1.2.3`)

- **Soft Sunrise Design & Universal Phone / Google TV UI**
  - Midnight-navy & Soft Sunrise palette with touch-optimized bottom navigation on Android phones/tablets and a D-pad-friendly side navigation rail with focus highlights on **Chromecast with Google TV** / Android TV.
  - Built-in **Voice Search**, **Recent Searches**, and **Trending** discovery on both TV remotes and phones.
  - **Local User Profiles**: Create and switch profiles with separate *Continue Watching*, *Favorite Live Channels*, watchlists, history, collections, and playback preferences. Optional 4–12 digit PIN protection guards profile switching; protected profiles can select a maximum age rating and choose whether unrated titles are allowed. TMDB US certifications are checked on title detail pages; catalog entries without certification metadata cannot be guaranteed to be filtered. Profiles remain local: export a JSON backup on one device and use **Cihazlar Arası Birleştir** on another for a manual merge (favorites/history are unioned and the furthest resume position wins), not automatic cloud sync.
  - **Home Personalization**: Reorder or hide discovery carousels and browse by genre. Search can optionally verify that results have playable sources.
  - **Cleaner Navigation**: Settings are grouped into Profile, Playback, Data, and Server sections. Search and Library filters use compact horizontal rows; Library sorting is in a menu.
- **Hybrid Server Architecture (Settings)**
  - **On-Device Mode (Default):** Runs the Go media engine directly inside the app via a background Foreground Service (`127.0.0.1:8085`) — zero external server required.
  - **LAN Sharing (`0.0.0.0:8085`):** Optionally expose your phone's embedded server on your local Wi-Fi. Set your own username and password in Settings before enabling LAN sharing; loopback access used by Atlas itself remains available without credentials. Basic Auth over HTTP is not encrypted, so use this only on a trusted network.
  - **Profile Data:** Per-profile VOD watchlist, viewing history, named VOD collections, playback preferences, and EPG reminders. Create collections in **Library** and add titles from their detail pages. Settings can export/import a JSON backup; LAN credentials, parental-control settings, offline-download records, and local subtitle document URIs are intentionally excluded. Restored profiles must reselect any local subtitle files and set PIN protection again if desired.
  - **External Server Mode:** Point Atlas to a dedicated home server (e.g. `http://debian:8085`, a LAN IP, or a Tailscale address) with automatic LAN/Tailscale server discovery and a built-in connection tester.
  - **Update Checker:** Check for the latest GitHub Release directly from **Settings**.
- **Movies, Series & Anime Discovery**
  - Curated TMDB Home carousels (Trending, Popular Movies/Series/Anime, Top Rated) with paginated **See All (`Tümünü Gör`)** and server-side **Genre Discovery**.
  - Extended detail pages with **Cast & Crew** (tap any actor to browse their filmography), **Trailers**, **External Player** handoff, season/episode browsing, background provider pre-warming, and **TMDB Recommendations**. Share title or episode links with other Atlas installations using `atlas://` links.
  - **Library (`Kitaplık`)**: Filter by type, watchlist, history, or collection; sort by added order / title / year; quick-remove in edit mode; and manage **Offline Downloads** on phones/tablets.
  - **Google TV "Watch Next"**: Syncs your *Continue Watching* progress directly to the Android TV / Google TV home screen.
- **Live TV + Native Turkish EPG**
  - 380+ channels organized by category with **Favorite Channels**, real-time **Now / Next** program progress, a full-screen six-hour EPG timeline synchronized across channels, programme/channel/category search and filters, tap-to-toggle programme reminders (notification about five minutes before; Android notification permission and usable guide data are required), and D-pad channel zapping (`▲/▼` or `CH+ / CH-`). Selecting a channel name in the guide returns to and focuses that channel in the channel list.
  - Automatic Live TV reconnect and source fallback on stream errors.
- **Media3 ExoPlayer**
  - Hardware-accelerated HLS & MP4/MKV playback, plus offline local playback on phones/tablets.
  - **Skip Intro (`+85s`)** on series & anime episodes, configurable **Auto-Next Episode** with season-boundary progression, **Aspect Ratio / Zoom** (`Sığdır` / `Doldur` / `16:9`), and profile-saved **Playback Speed** (`0.75x`–`2.0x`) and subtitle language.
  - Per-profile subtitle appearance controls for text scale, background treatment, vertical position, foreground color, and edge treatment (none, drop shadow, or outline).
  - Source reliability is updated from playback successes/failures as well as optional manual feedback, stored per profile, and used to rank source choices (live sources still prefer currently available streams). The player displays retry/fallback status and the selected fallback source.
  - **Picture-in-Picture (PiP)** support on Android phones and tablets.
  - In-player **Source / Mirror & Audio Track Switcher**, embedded/external **Turkish / English Subtitle** support, and per-profile local `.srt` / `.vtt` subtitle file selection. You can replace or remove a selected local subtitle from the player.
- **Accessibility & Clear States**: Icon-only controls and media cards expose descriptive labels, while Home, Search, Library, and Live TV use consistent empty/error messaging with relevant actions where available.

---

## Installation

### 1. Download the APK
Go to the **[Releases](../../releases)** page and download:
- **`Atlas-v1.2.3-universal-release.apk`** (supports both 64-bit phones `arm64-v8a` and 32-bit streaming sticks `armeabi-v7a` like Chromecast with Google TV).

### 2. Install on Android Phone / Tablet
1. Open the downloaded `.apk` file from your browser or **Files** app.
2. Allow **"Install unknown apps"** if prompted, then tap **Install**.

### 3. Install on Chromecast with Google TV / Android TV
1. Enable **Developer Options** on your TV (*Settings -> System -> About -> click Android TV OS build 7 times*).
2. Install a file transfer / downloader app (such as **Downloader** or **Send Files to TV**) from Google Play, or use ADB from a computer:
   ```bash
   adb connect <TV_IP>:5555
   adb install -r Atlas-v1.2.3-universal-release.apk
   ```
3. Launch **Atlas** from your TV Apps row.

---

## Quick Setup Guide

### Using On-Device Mode (Recommended for Standalone Use)
1. Open **Atlas** — **On-Device Mode** is enabled by default.
2. Wait 1–2 seconds on first launch for the embedded engine to start and load TMDB carousels.
3. Optional: In **Settings (Ayarlar)**, enter a LAN username and password (at least 8 characters), save them, then enable **Yerel Ağda Paylaş (LAN 0.0.0.0)**. Use those credentials in Kodi/VLC or other clients. Saving new credentials immediately applies them and disconnects clients using the previous credentials. Because LAN sharing uses HTTP Basic Auth without TLS, do not use it on untrusted Wi-Fi.

### Using an External Server (Home Server / NAS / Tailscale)
1. Run `anthology-dav` on your server (port `8085`).
2. In **Atlas -> Ayarlar (Settings)**, select **Harici Sunucuya Bağlan** (automatically scans LAN & Tailscale).
3. Or enter your server URL (for example `http://debian:8085` or `http://192.168.1.100:8085`).
4. Tap **Bağlantıyı Test Et** to verify provider & Live TV status, then tap **Kaydet ve Kullan**.

---

## Player & TV Remote Controls

- **Tap / D-Pad Center (`Enter`)**: Toggle playback controls overlay.
- **D-Pad Left / Right** *(when controls are hidden or seekbar is focused)*: Seek `-15s` / `+15s` on VOD titles.
- **D-Pad Up / Down or `CH+ / CH-`** *(on Live TV when controls are hidden)*: Zap to the previous/next channel.
- **Aspect / Speed / Skip Intro**: Toggle `Sığdır` / `Doldur` / `16:9`, adjust speed (`0.75x`–`2.0x`), or skip `+85s` on episodes.
- **Tune Icon (Kaynak & Ses)**: Switch audio tracks (e.g., Turkish / Original) or pick another provider mirror.
- **CC Icon (Altyazı)**: Switch embedded or external Turkish/English subtitles, or turn subtitles off.

---

## Building from Source

This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that compiles the Go `gomobile` core (`anthologycore.aar`) and builds universal Debug & Release APKs automatically.

- **Push to `main`**: Builds APKs and uploads them as GitHub Actions artifacts (`atlas-android-apks`).
- **Push a version tag** (e.g. `git tag v1.2.3 && git push origin v1.2.3`): Builds APKs and automatically publishes them to **GitHub Releases**.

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
│       ├── data/                 # Models, OkHttp repository, DataStore settings, TV Watch Next
│       ├── service/              # Android ForegroundService hosting the Go engine
│       └── ui/                   # Home, Search, Catalog, Detail, Live TV, Library, Settings, Player
├── core/                         # Embedded anthology-dav Go engine + mobile bindings
│   ├── live/                     # Live TV catalog, resolvers, and native Turkish EPG
│   ├── mobile/                   # gomobile-compatible StartServer / StopServer API
│   ├── providers/                # TMDB discovery/details/person & streaming providers
│   ├── server/                   # Shared HTTP / WebDAV server bootstrap
│   ├── stream/                   # Multi-provider stream & subtitle proxy/resolver
│   └── web/                      # REST APIs & Web UI handlers
└── .github/workflows/
    └── build-apk.yml             # CI workflow to build .aar, .apk, and GitHub Releases
```
