# Ufuk (`app.ufuk.tv`)

Native Kotlin + Jetpack Compose + Media3 ExoPlayer Android TV (Chromecast with Google TV) and Phone media app powered by the embedded/remote `anthology-dav` Go engine.

## Features
- **Hybrid Server Mode (Settings)**:
  - **On-Device (`127.0.0.1:8085`)**: Runs `anthology-dav` directly inside an Android Foreground Service via `gomobile` (`anthologycore.aar`), with optional LAN sharing (`0.0.0.0:8085`).
  - **External Server**: Connect to Debian (`http://debian:8085`), LAN (`http://192.168.0.237:8085`), Tailscale (`http://100.87.104.11:8085`), or any custom URL.
- **Movies, Series, Anime**: TMDB Home carousels, unified Search (with Voice Search on TV/Phone), full Metadata & Seasons/Episodes, Watchlist/Library sync, and TMDB Recommendations.
- **Live TV + Native Turkish EPG**: 388+ channels with Now/Next program guide and instant 1-click playback (no manual Live TV source switcher).
- **Media3 ExoPlayer**: Hardware-accelerated HLS/MP4 playback, VOD source/mirror & audio switcher (`HDFilmCehennemi` prioritized first), Turkish/English external subtitle loader, resume position memory, and D-pad TV remote navigation.

## Build APK Automatically via GitHub Actions
1. Create a new GitHub repository (public or private) and push the contents of this folder to `main`:
   ```bash
   git init
   git add .
   git commit -m "Initial Ufuk Android + Go core"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USER>/ufuk-android.git
   git push -u origin main
   ```
2. Open the **Actions** tab on GitHub -> **Build Ufuk APK**.
3. Once complete (~4–6 minutes), download the **`ufuk-android-apks`** artifact zip containing:
   - `Ufuk-v1.0.0-universal-release.apk` (recommended for Phone & Chromecast with Google TV)
   - `Ufuk-v1.0.0-universal-debug.apk`
