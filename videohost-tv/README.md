# VideoHost TV

Native Android TV application for [VideoHost](https://github.com/sakurka-cmd/videohost) — viewing only (no upload or playlist-create features). Built with Kotlin + Jetpack Compose + Media3 ExoPlayer.

Current version: **2.8.1** (versionCode 37). Playback is implemented entirely in Compose (`PlayerScreen`) — there is no `PlayerActivity` or XML layout.

## Features

- **Home screen (D-pad-first, safe-area aware):**
  - *Continue watching* — videos with saved playback position, progress bar and `mm:ss / mm:ss`
  - *Recently added* — last 20 uploads across all videos
  - One row per playlist (sorted by `PlaylistItem.order`), grouped by `PlaylistGroup` (color + icon)
  - Full-screen **search overlay** (title match, optional favorites filter, D-pad results)
  - Filters: sort new/old, hide watched, favorites only
  - Personal marks (`myWatched` / `myFavorite`) loaded via `/api/videos/all-marks`; watched cards are dimmed with a check, favorites show a ribbon
  - Skeleton loading, error state with Retry / Server settings / Change account, empty states
  - Long-press `OK` or `Menu` on a card opens a context menu: play, toggle watched/favorite, delete (if `canDeleteVideos`)
  - Confirmation dialogs for video deletion, mark-all-watched, logout, URL change and log clearing
  - Background refresh every 30 s; progress loaded in bulk via `/api/me/progress` with per-video fallback
- **Player (Media3 ExoPlayer):**
  - `OK` / `Enter` — play / pause; hold 550 ms or press `Menu` — action menu (pause, speed, subtitles, marks, prev/next)
  - `←` / `→` — seek ±10 s; hold for continuous seek with acceleration (10 s → 20 s → 30 s)
  - `↑` / `↓` — previous / next video in the current list
  - `Back` — save progress and close
  - Subtitles language selection (RU / EN / off, only available tracks)
  - Playback speed 0.5x–2x, now a global preference across playlists
  - "Next: …" hint before autoplay advance; video end marks watched and clears progress
  - Buffering spinner, buffered-error screen with Retry / Exit, saved progress every 5 s
- **Login / Settings / Splash:**
  - Login: server URL with connection check, IME Next/Done, password visibility toggle, pending-approval message
  - Settings: check server, autoplay toggle, hide-watched toggle, URL change with confirmation, logout, version, collect/copy/save logs and clear logs with confirmation
  - Splash screen while restoring the saved session
- **Thumbnails** — `/api/videos/{id}/thumbnail` (local file or ffmpeg-generated; YouTube URLs cleared by backend).
- **CLI provisioning via adb** — configure server URL and login credentials in one command without touching the UI:
  ```bash
  adb shell am start -n com.videohost.tv/.MainActivity \
    -e server_url "http://192.168.0.3:3002" \
    -e username "x4" \
    -e password "x4"
  ```
  The app persists the URL to DataStore, auto-logs in, and navigates straight to the home screen. Useful for automated deployment to multiple TV boxes.
- **Unified APK signing** — debug and release use the same signing config. The keystore and `keystore.properties` are machine-local and gitignored; CI supplies them via secrets. This prevents `INSTALL_FAILED_UPDATE_INCOMPATIBLE` when updating across build machines.

## Installation

### Option 1: ADB (recommended)

1. Enable USB debugging on the Android TV: Settings → System → About → tap *Build* 7 times → Developer options → USB debugging = ON.
2. Connect the Android TV and your computer to the same network.
3. From the computer:
   ```bash
   adb connect <TV_IP>:5555
   adb install -r VideoHostTV-debug-v1.0.apk
   ```
4. Open "VideoHost TV" from the Android TV launcher.

### Option 2: USB flash drive

1. Copy the APK to a USB flash drive.
2. On Android TV, allow installation from unknown sources for your file manager (Settings → Apps → Special access → Install unknown apps).
3. Insert the flash drive, open the file manager, tap the APK → install.

### Option 3: Send Files To TV (from Play Store)

Install "Send Files To TV" on both the Android TV and your phone/PC. Send the APK from the phone, accept on the TV, install.

## First launch

1. The settings screen opens — enter the VideoHost URL (e.g. `http://158.46.44.74:3002`).
2. The login screen opens — enter the username/password of an existing VideoHost user.
3. The home screen opens with rows of videos.

## Build

Requirements:
- JDK 17+ (tested with Java 21)
- Android SDK (platform 34, build-tools 34.0.0)

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

For a release build, place the keystore at `app/videohost-release.keystore` (or set `storeFile` in `../keystore.properties`) and provide `KEYSTORE_PASSWORD` / `KEY_PASSWORD` (or `storePassword` / `keyPassword` in `keystore.properties`), then run `./gradlew assembleRelease`.

A debug-signed local APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Tech stack

| Library | Version | Purpose |
|---------|---------|---------|
| Kotlin | 2.0.21 | Language |
| Compose BOM | 2024.09.03 | UI toolkit |
| Material3 | (BOM-managed) | Components |
| Media3 ExoPlayer | 1.3.1 | Video player |
| Retrofit | 2.11.0 | HTTP client |
| OkHttp | 4.12.0 | HTTP transport + cookie jar |
| kotlinx-serialization | 1.6.3 | JSON (de)serialization |
| Coil | 2.6.0 | Image loading |
| DataStore Preferences | 1.1.1 | Persisted server URL + session cookie |
| Navigation Compose | 2.7.7 | Screen navigation |

## Minimum requirements

- Android 5.0 (API 21) or later
- Leanback-compatible device (Android TV / Google TV) — also works on tablets/phones with D-pad navigation
- Network access to a VideoHost instance (HTTP or HTTPS)

## Supported ABIs

- `arm64-v8a` — modern TV boxes (NVIDIA Shield, Chromecast with Google TV, Xiaomi Mi Box)
- `armeabi-v7a` — older TV boxes
- `x86`, `x86_64` — emulators and rare Intel-based TV boxes

## Architecture

```
app/src/main/java/com/videohost/tv/
├── MainActivity.kt                  # Entry point, UTubeTheme
├── data/
│   ├── api/
│   │   ├── VideoHostApi.kt          # Retrofit interface
│   │   └── VideoHostRepository.kt   # DataStore, OkHttp cookie jar, global speed
│   └── model/Models.kt              # DTOs (VideoItem, PlaylistGroup, marks, progress)
├── logging/AppLogger.kt             # In-memory + file logs, share/clear
└── ui/
    ├── NavGraph.kt                  # Routes: splash → settings/login/home/player
    ├── theme/UTubeTheme.kt          # Brand colors, dark theme, typography
    ├── components/
    │   ├── ConfirmDialog.kt
    │   ├── VideoContextMenu.kt
    │   └── PlayerActionMenu.kt
    └── screens/
        ├── login/LoginScreen.kt
        ├── settings/SettingsScreen.kt
        ├── splash/SplashScreen.kt
        ├── home/
        │   ├── HomeScreen.kt        # Rows, filters, search, marks, confirmations
        │   └── SearchOverlay.kt
        └── player/
            ├── PlayerScreen.kt      # ExoPlayer + D-pad + menus + subtitles
            └── PlaybackTarget.kt    # Serialized playback target
```

## API endpoints used

| Method | Endpoint | Purpose |
|--------|----------|---------|
| `POST` | `/api/auth/login` | Login (returns Set-Cookie `vh_session`) |
| `GET` | `/api/auth/me` | Verify session is still valid |
| `GET` | `/api/playlists` | List all playlists with items |
| `GET` | `/api/playlist-groups` | List playlist groups (color + icon) for grouping rows |
| `GET` | `/api/videos` | List all videos |
| `GET` | `/api/me/progress` | Bulk playback progress for current user (home screen) |
| `GET` | `/api/videos/:id/progress` | Get saved playback position |
| `PUT` | `/api/videos/:id/progress` | Save current playback position |
| `DELETE` | `/api/videos/:id/progress` | Clear progress when video ends |
| `GET` | `/api/videos/:id/stream` | Video stream URL (passed to ExoPlayer) |
| `GET` | `/api/videos/:id/thumbnail` | Thumbnail (local file or ffmpeg-generated; YouTube URLs cleared by backend) |
| `GET` | `/api/videos/:id/marks` | Get current user's marks (watched, favorite) for a video |
| `PUT` | `/api/videos/:id/marks` | Partial update of marks (watched and/or favorite) |
| `DELETE` | `/api/videos/:id/marks` | Clear all marks for a video |
| `GET` | `/api/videos/all-marks` | Aggregated marks across users (watched/favorite badges) |
| `GET` | `/api/videos/:id/subtitles?lang=ru\|en` | WebVTT subtitle track |
| `DELETE` | `/api/videos/:id` | Delete video (permission `canDeleteVideos`) |
| `POST` | `/api/playlists/:id/mark-all-watched` | Mark every video in a playlist as watched |

## Known limitations

- No upload / playlist creation (intentional — use the VideoHost web UI or the [yt2tg-bot](https://github.com/sakurka-cmd/yt2tg-bot) for that)
- QR-code TV login is not implemented yet (requires new server-side endpoints)
- Bulk progress endpoint `/api/me/progress` requires an updated backend; the app falls back to per-video requests

## Changelog

### v2.8.1 (2026-12-31)
- **fix(player):** initialize ExoPlayer when the player screen opens; fixes missing initial playback after navigation.

### v2.8.0 (2026-12-31)
- **UX/UI review pass:** dark UTube theme, typography scale (>=12 sp), safe-area padding, skeleton/error/empty states, splash screen.
- **Home:** search overlay, favorites/hide-watched/sort filters, personal marks, progress bars, 30 s refresh, confirmations for delete/mark-all, context menu on long-press OK/Menu, mark-all counter.
- **Player:** hold-OK/Menu action menu, RU/EN/off subtitles, global playback speed, "Next" hint, focusable error/retry, mark watched on end.
- **Login/Settings:** server URL check, password toggle, pending-approval feedback, confirmations for URL change/logout/clear logs, log file fallback.
- **Fixes:** old intent bug (`setSessionCookie(session.id)` in `processIntentExtras`), single safe-area layout, bulk progress endpoint with fallback, Back handling.

### v2.7.3 (2026-11-17)
- **brand:** UTube logo — new launcher icons, adaptive icon (safe zone) and Android TV banner.

### v2.0.2 (2026-07-07)
- **feat(player): continuous seek (YouTube-style)** — long-press D-pad LEFT/RIGHT starts accelerated seek after 400ms hold. Delta ramps 10s → 20s → 30s every 5 ticks (tick = 200ms). Visual indicator overlay (`◀◀ 10s` / `▶▶ 30s`) with pulse animation. Single tap ±10s preserved.
- **feat(provisioning): CLI via adb intent extras** — `adb shell am start -e server_url ... -e username ... -e password ...` configures the app without UI interaction. Useful for automated deployment.
- **fix(signing): unified keystore** — stable release keystore (`app/videohost-release.keystore`) used for both debug and release builds. Eliminates `INSTALL_FAILED_UPDATE_INCOMPATIBLE` when updating APK built on different machines.
- **fix(player): auto-mark 100% watched on STATE_ENDED** — ensures watched flag is set even if the user doesn't press ChannelUp.

### v1.8 (2026-07-02)
- Video title displayed in the controls overlay (updates on next/prev/auto-advance)

### v1.7 (2026-06-30)
- Playlist groups + marks + thumbnail fix

### v1.5 (2026-06-26)
- Custom icon + UTube rename + D-pad + speed + autoplay + no-uninstall update

### v1.0 (2026-06-20)
- Initial release

## License

MIT
