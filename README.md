# Atlas (`app.atlas.tv`)

**Atlas** is an open-source, native Android & Android TV (**Chromecast with Google TV**) streaming client built with **Kotlin**, **Jetpack Compose**, and **Media3 ExoPlayer**, connecting to a standalone Atlas Server (`atlas-server-android`).

Watch **Movies, Series, Anime**, and **Live Turkish TV** with a native Electronic Program Guide (EPG) — completely standalone on your device or connected to your home server.

---

## Features (`v1.2.3`)

- **Soft Sunrise Design & Universal Phone / Google TV UI**
  - Midnight-navy & Soft Sunrise palette with touch-optimized bottom navigation on Android phones/tablets and a D-pad-friendly side navigation rail with focus highlights on **Chromecast with Google TV** / Android TV.
  - Built-in **Voice Search**, **Recent Searches**, and **Trending** discovery on both TV remotes and phones.
  - **Local User Profiles**: Create and switch profiles with separate *Continue Watching*, *Favorite Live Channels*, watchlists, history, collections, and playback preferences. Optional 4–12 digit PIN protection guards profile switching; protected profiles can select a maximum age rating and choose whether unrated titles are allowed. TMDB US certifications are checked on title detail pages; catalog entries without certification metadata cannot be guaranteed to be filtered. Profiles remain local: export a JSON backup on one device and use **Cihazlar Arası Birleştir** on another for a manual merge (favorites/history are unioned and the furthest resume position wins), not automatic cloud sync.
  - **Home Personalization**: Reorder or hide discovery carousels and browse by genre. Search can optionally verify that results have playable sources.
  - **Cleaner Navigation**: Settings are grouped into Profile, Playback, Data, and Server sections. Search and Library filters use compact horizontal rows; Library sorting is in a menu.
- **Standalone Server Client (Settings)**
  - Connect to the separate [Atlas Server for Android](https://github.com/Deniz-1114/atlas-server-android) over Wi-Fi, Ethernet, or Tailscale. Configure the server URL and optional Basic Auth credentials, test connectivity, or discover servers on the network.
  - **Native Server Tools** expose the connected server APIs for health, live-stream checks/reload, EPG refresh/status, custom M3U URLs, radio station CRUD, managed media upload/delete, and server backup/restore. A separate embedded server console remains available for advanced controls not represented natively. Supports saved Basic Auth/admin-token credentials and TV remote navigation.
  - The client no longer embeds or starts a local Go server. Existing installations migrate to their saved external server URL.
  - Optional server **Admin API Token** is saved with the server connection, sent only to that server as `X-Atlas-Token`, and synchronized into the in-app server console so admin-only operations work there too. Basic Auth remains independently supported.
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

### Connecting to Atlas Server
1. Install and start [Atlas Server](https://github.com/Deniz-1114/atlas-server-android) on another device.
2. Put both devices on the same Wi-Fi/Ethernet network or Tailscale.
3. In **Atlas -> Ayarlar (Settings)**, discover the server or enter its URL (for example `http://192.168.1.100:8085`).
4. If the server requires Basic Auth, enter its credentials, tap **Bağlantıyı Test Et**, then **Kaydet ve Kullan**.

Atlas is a client only; server lifecycle, LAN sharing, media management, playlists, radio, and server security are configured in Atlas Server.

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

This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that builds universal Debug & Release client APKs automatically. No Go toolchain or embedded server artifact is needed for the Android client.

- **Push to `main`**: Builds APKs and uploads them as GitHub Actions artifacts (`atlas-android-apks`).
- **Push a version tag** (e.g. `git tag v1.2.3 && git push origin v1.2.3`): Builds APKs and automatically publishes them to **GitHub Releases**.

### Local Build Requirements
- JDK 17
- Android SDK (API 35) & Android NDK (r27+)
- Gradle 8.11+

```bash
gradle assembleDebug assembleRelease
```

---

## Project Structure

```text
atlas-android/
├── app/                          # Kotlin + Jetpack Compose + Media3 Android app
│   └── src/main/java/app/atlas/tv/
│       ├── data/                 # Models, OkHttp repository, DataStore settings, TV Watch Next
│       └── ui/                   # Home, Search, Catalog, Detail, Live TV, Library, Settings, Player
├── core/                         # Server-side Go engine source (built and run by Atlas Server; not packaged in this client)
│   ├── live/                     # Live TV catalog, resolvers, and native Turkish EPG
│   ├── mobile/                   # gomobile-compatible StartServer / StopServer API
│   ├── providers/                # TMDB discovery/details/person & streaming providers
│   ├── server/                   # Shared HTTP / WebDAV server bootstrap
│   ├── stream/                   # Multi-provider stream & subtitle proxy/resolver
│   └── web/                      # REST APIs & Web UI handlers
└── .github/workflows/
    └── build-apk.yml             # CI workflow to build .aar, .apk, and GitHub Releases
```
