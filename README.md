# Harmona

A local Android music player built with Jetpack Compose in **Material 3 Expressive**.

> **0.1.1-beta** — early beta. Expect rough edges.

<p>
  <img src="docs/screenshots/library.png" alt="Library screen with sort tabs and mini player" width="240">
  <img src="docs/screenshots/player.png" alt="Fullscreen player" width="240">
</p>

## Features

- **Local library** — reads audio indexed by Android MediaStore (no folder picker, no cloud).
- **Sorting** — by Title, Artist, Album, or Newly added; tap the active tab to flip the direction.
- **Search** — search button below the Library header opens a dedicated search screen; filters songs by title, artist, or album.
- **Mini player → fullscreen player** — a persistent bar at the bottom; tap it and it expands into the full player. Drag down, press Back, or tap the chevron to collapse.
- **Playback controls** — play/pause, next/previous, seek bar with elapsed/total time, shuffle, repeat list, and repeat track.
- **Liked songs** — tap the heart in the player to like or unlike a song; likes are saved locally and restored on restart.
- **Background playback** — Media3 `MediaSessionService` with a media notification and lock-screen controls.
- **Album art** — thumbnails in the list, large artwork on the player, decoded off the main thread and deferred while scrolling.

## Install

Download `Harmona-0.1.1-beta.apk` from [Releases](../../releases), open it on your phone, and allow installing from this source when prompted.

- Requires **Android 7.0 (API 24)** or newer.
- On first launch, tap **Allow access** so Harmona can read the audio files on your device. Harmona has no internet permission.

## Build

```sh
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:assembleRelease      # signed release APK (debug-signed if no keystore.properties)
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Release signing reads `keystore.properties` from the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword` — details in `AGENTS.md`); without it, release builds fall back to the debug key so the project still builds anywhere.

## Stack

- Kotlin 2.2, Jetpack Compose (BOM 2026.12.00), Material 3 Expressive
- Media3 ExoPlayer + Media Session
- minSdk 24 · target/compile SDK 37

## Known beta limitations

- Flat song list only (no albums/artists/playlists yet).
- No liked-songs list or filter yet.
- Playback state is not persisted across process death.
