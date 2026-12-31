# Harmona

A local Android music player built with Jetpack Compose in **Material 3 Expressive**.

> **0.3.0-beta** — early beta. Expect rough edges.

<p>
  <img src="docs/screenshots/library.png" alt="Library screen with view tabs, sort controls, and mini player" width="240">
  <img src="docs/screenshots/player.png" alt="Fullscreen player" width="240">
</p>

## Features

- **Local library** — reads audio indexed by Android MediaStore (no folder picker, no cloud).
- **System language** — follows the Android system language; no in-app language setting.
- **App icon** — Material 3 blue pinwheel adaptive icon with a monochrome themed layer on Android 13+ and legacy launcher rasters on older devices.
- **Top-level views and Settings** — a menu icon on the leading side of the Library header opens a popup for switching between Library, Rooms, and Settings (the current view is marked). Settings is grouped into **Appearance** (theme: System/Light/Dark, wallpaper colors on Android 12+, album-art player colors), **Playback** (skip silence, pause when headphones disconnect), **Library** (hide short clips under 30 s, excluded folders picker), **Diagnostics** (Share logs, ask to share logs after errors), **System** (Open Android app settings), **About** (app version, GitHub, creator website), and **Data** (reset settings and library sorting). Preferences persist locally and apply live; excluded folders and short-clip hiding only filter the views, leaving files, playlists, favorites, and the queue untouched.
- **Rooms** — a top-level Rooms view between Library and Settings connects to the Harmona service with bearer-token auth. Signed-in users see their own rooms, create rooms (name and optional password), join a room by ID with a password prompt when locked, copy room IDs, and rename/set-or-remove a password/delete their rooms. Opening a room shows Now Playing at the top under the header (`Room <id>` subtitle) with progress/seek and transport controls, the Up Next track, up to three listener chips plus an "N more listeners" chip that opens the drawer on the Listeners tab, and a bottom drawer head with Queue and Listeners pill tabs. Tapping a tab or dragging the head up opens the shared room drawer: its Queue tab reuses the library queue components (tap to jump, drag the 6-dot handle to reorder via `queue_move`, swipe left to remove via `queue_remove`, and the header add button opens the YouTube Music search sheet that imports and adds via `queue_add`), while the Listeners tab lists the room members with the same chips. Owner actions and Leave room live in the room header menu. The room WebSocket and server-clock sync live in `PlaybackService`, so room playback keeps running with the Activity gone and the media notification/lock-screen transport maps to room events; the local mini/full player is hidden while a room owns playback and the local queue/position is restored paused on Leave. A locked room shows an unlock retry. Session tokens are stored locally and validated with `GET /api/me` on launch; any `401` clears them.
- **Library views** — fixed Library header with pill tabs for Favorite, Songs, Albums, Artists, Genre, Playlists, and Folders (Songs selected by default); each tab shows its own list. Swipe horizontally between tabs and songs, and the active pill follows tab changes and scrolling.
- **Pull to refresh** — pull down from the top of any Library tab to reload songs, albums, artists, and genres from MediaStore. The curved header stays fixed while the loader starts at the action row.
- **Album, artist, genre, and playlist views** — artwork hero with bottom fade and overlaid marquee title/count (or a title/count header with no artwork), wavy Play at the title-row end, and Shuffle/Sort actions. Scrollable views collapse the artwork to a pinned curved Library-style header with a rotating Play at the top-right; Artist tabs stay in the header. Artists have Songs/Albums tabs; albums open album view from the artist's list. Detail sort is local (not saved) and long titles scroll like player titles.
- **Folders** — the last Library tab groups songs by their MediaStore directory in a flat list showing each folder's leaf name, relative path, and song count. Tapping a folder opens a folder view with path and song count, shuffle/play, local sort, and song rows; folder rows support the same multi-select bulk song actions as other collection tabs, with Delete hidden at folder level and still available for selected songs inside the folder. Folder sorting offers Title (folder path) and Newly added.
- **Playlists** — create a playlist with **New** (name only), then add songs from a multi-select picker with search. Playlists support **+ Add**, removing selected songs with **- Remove**, **Remove from playlist** in song menus, and reordering by long-pressing a song in the **Playlist order** sort. Playlists are stored locally and play/shuffle in their saved order.
- **Favorites** — tap the heart in the player to save liked songs; they appear in the Favorite tab.
- **Song menu** — tap the three-dot button on a song row to open an action drawer with Play, Like, Share, Add to queue, Play next, Delete, and Playlist. Playlist opens a multi-select playlist picker with inline creation.
- **Multi-select** — long-press songs or rows in Library tabs, Search results, and in Album, Artist (Songs/Albums), Genre, Folder, and Playlist detail views to select. The action row switches to All/Deselect/count/menu; bulk actions include Play, Shuffle, Add to queue, Play next, Playlist, Share, and Delete where supported (songs, a single album or artist, and playlists), plus Remove from playlist inside a playlist. Search's All tab allows mixing result types, with Delete shown only when every selected item is a song or a single non-genre item is selected (genres cannot be deleted). The mini player slides away during selection.
- **Sorting** — by Title, Artist, Album, or Newly added; sort opens a bottom sheet and selecting the active field flips the direction. Folders offers Title (folder path) and Newly added; playlist song lists also offer Playlist order (the saved order, default). Each tab remembers its own sort field and direction across launches.
- **Search** — search button below the Library header opens a dedicated search screen with scrollable All, Songs, Albums, Artists, Genre, and Playlists tabs. All combines songs, albums, artists, genres, and playlists in one list; collection results show their album art or type icon. Playlist results carry the same options button as Library playlists.
- **Mini player → fullscreen player** — a persistent bar at the bottom; tap or drag it up to expand into the full player, with artwork, title, and artist moving and scaling between the two views. Drag down, press Back, or tap the chevron to collapse. Tap the title or artist in the full player to open the track's album or artist view.
- **Queue drawer** — open from the player's top-right queue icon or by swiping up. Passed tracks appear dimmed above the current track, and upcoming tracks below; tap any track to play it, drag the 6-dot handle on the right to reorder the timeline, and swipe a track left to remove it (removing the current track starts the next one). The current (now-playing) row is a fully rounded pill whose corner rounding and colors animate when it becomes or stops being current; the room queue tab shares these exact components and styling.
- **Playback persistence** — the last queue (including its shuffle order), current track, position, shuffle and repeat modes are restored paused in the mini player after the app closes.
- **Playback controls** — play/pause, next/previous, seek bar with elapsed/total time, shuffle, repeat list, and repeat track.
- **Background playback** — Media3 `MediaSessionService` with a media notification and lock-screen controls. In an active room, play/pause/next/previous/seek from the notification and lock screen are sent to the room as WebSocket events and the player applies the server's next sync snapshot.
- **Album art** — thumbnails in the list, large artwork on the player, decoded off the main thread and deferred while scrolling.

## Install

Download from [Releases](../../releases), open it on your phone, and allow installing from this source when prompted:

- `Harmona-0.3.0-beta-arm64-v8a.apk` — 64-bit ARM phones (most devices from the last several years).
- `Harmona-0.3.0-beta-armeabi-v7a.apk` — 32-bit ARM phones (older devices).

Pick the APK that matches your phone's CPU architecture; installing the wrong one fails with `INSTALL_FAILED_NO_MATCHING_ABIS`.

- Requires **Android 7.0 (API 24)** or newer.
- On first launch, tap **Allow access** so Harmona can read the audio files on your device. The local library stays offline; the **Rooms** view uses the internet permission for the Harmona account API and room audio streaming.

## Build

[just](https://github.com/casey/just) recipes live in `justfile`:

```sh
just build             # debug APK (unrestricted Gradle)
just release           # signed release APKs, arm64-v8a + armeabi-v7a (debug-signed if no keystore.properties)
just test              # unit tests
just lint              # Android lint
just check             # debug build + unit tests + lint
just gradle ...        # any Gradle task(s), e.g. just gradle clean

just build-limited     # same builds inside a CPU/memory/IO-limited systemd scope
just release-limited
just test-limited
just lint-limited
just check-limited
just gradle-limited ...
```

The plain recipes run Gradle directly without limits; the `*-limited` recipes apply the systemd limits from `AGENTS.md` (agents use them by default).

Device recipes target tinydroid (`localhost:5555`) unless `ANDROID_SERIAL` or a serial argument is given (`just install <serial>`):

```sh
just emulator          # start tinydroid (screen: http://localhost:8080)
just connect           # adb connect localhost:5555
just install           # install debug APK
just install-release   # install the release APK matching the device ABI
just uninstall         # uninstall app
just launch            # launch MainActivity
just stop              # force-stop
just restart           # force-stop then launch
just clear-data        # pm clear app data
just logs              # stream Harmona + AndroidRuntime logcat
just screenshot        # save screen to /tmp/harmona.png
just pull-log          # pull saved harmona.log to /tmp/harmona.log
just ui-dump           # dump UI hierarchy (debug builds only)
just adb ...           # arbitrary adb command, e.g. just adb shell input tap 100 200
just shell ...         # arbitrary adb shell command
```

Without `just`:

```sh
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:assembleRelease      # signed release APKs, arm64-v8a + armeabi-v7a (debug-signed if no keystore.properties)
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Release signing reads `keystore.properties` from the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword` — details in `AGENTS.md`); without it, release builds fall back to the debug key so the project still builds anywhere.

### Local Rooms server (debug builds)

Both build types default to the production base URL, `https://harmona.xucenhh.cv`. Release builds always use it and only allow HTTPS. Debug builds can point at a local stub for testing (cleartext is allowed only for `localhost`, `127.0.0.1`, and `10.0.2.2` through a debug-only network security config):

```sh
HARMONA_BASE_URL=http://10.0.2.2:5050 just build-limited
# or pass a Gradle property:
just gradle-limited ":app:assembleDebug" "-Pharmona.baseUrl=http://127.0.0.1:5050"
```

Use `http://127.0.0.1:PORT` when the app shares the host network (tinydroid `--net`) or `http://10.0.2.2:PORT` when the device reaches the host through the emulator gateway. A leading/trailing slash is normalized; release ignores the override.

## Diagnostics

Harmona records playback failures, library/load errors, and uncaught crashes with stack traces. Entries are mirrored to logcat under the `Harmona` tag and kept in a size-capped file on the device (rotated when it reaches 512 KiB).

- **Share from the app** — when an error occurs while running, or after a crash on the next launch, Harmona asks whether to share the log through Android's share sheet. Open **Settings → Share logs** to share logs at any time.
- Live log: `adb logcat -s Harmona`
- Saved log: `adb shell cat /sdcard/Android/data/com.xucenh.harmona/files/logs/harmona.log`
- Pull saved log: `adb pull /sdcard/Android/data/com.xucenh.harmona/files/logs/harmona.log`

Shared log content is copied to an app-private cache snapshot exposed read-only through a `FileProvider` URI; diagnostic data only leaves the device when the user completes the Android share action. Sharing logs is user-initiated; the Rooms feature's network permission is not used by diagnostics or the local library.

## Stack

- Kotlin 2.2, Jetpack Compose (BOM 2026.12.00), Material 3 Expressive
- Media3 ExoPlayer + Media Session, Room for likes and playlists
- OkHttp (HTTP + WebSocket), kotlinx.serialization JSON for the Rooms API
- minSdk 24 · target/compile SDK 37

## Known beta limitations

- Device MediaStore playlists are not shown; only app playlists are supported.
- Rooms require the Harmona service (the production URL by default, or a debug-only local stub override). Room playback sync lives in memory in `PlaybackService`; leaving a room restores the local queue paused. Background/lock-screen behavior cannot be verified on tinydroid (no background execution/lock screen) and needs the manual physical-phone check in `docs/superpowers/specs/2026-12-30-rooms-design.md`.
