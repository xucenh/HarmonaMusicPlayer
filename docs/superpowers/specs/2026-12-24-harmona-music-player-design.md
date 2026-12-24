# Harmona — local library & player drawer

Date: 2026-12-24

## Intent

Build the first working version of Harmona: an Android music player for audio stored on the device, styled in Google's newest Material Design (Material 3 Expressive). The app lists the local library and plays songs through a persistent mini player that expands into a fullscreen player.

## Goals

- List local audio from MediaStore, sorted by title.
- Play audio in the background with a media notification and lock-screen controls.
- Bottom mini player bar showing now-playing info with play/pause.
- Tapping the bar expands the player; the player collapses back to the bar.
- Player screen with play/pause, next, previous, seek bar, and elapsed/total time.
- Material 3 Expressive theme: `MaterialExpressiveTheme`, expressive motion, shapes, emphasis typography, expressive loading indicator, dynamic color.

## Non-goals (for now)

- Albums, artists, playlists, search, queue management, shuffle/repeat.
- Streaming, equalizer, gapless/crossfade settings.
- Saving UI state across process death beyond player collapse state.

## Constraints

- Single module `:app`, package `com.xucenh.harmona`, Kotlin + Jetpack Compose.
- minSdk 24, compileSdk/targetSdk 37 (device under test: Android 15 / API 35).
- Local source is MediaStore only; `READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` below.
- No new UI navigation dependency; two screens are a content screen plus an overlay.

## Approaches considered

1. **Single activity + Media3 `MediaSessionService` + Compose overlay (chosen).** Playback lives in a service bound through `MediaController`, so background playback and the media notification come for free; UI state is a single `HarmonaViewModel`. The player is a fullscreen overlay driven by translation, not a nav route, so the library stays mounted under it.
2. **In-app ExoPlayer owned by the ViewModel.** Simpler, but playback dies on backgrounding/process death and would have to be rewritten for a real music player.
3. **Activity-to-Activity navigation for the player.** Gives each screen its own back stack entry, but breaks the "bar expands into a player" continuity and loses a shared playback surface. Rejected.

## Design

### Layers

- `data/Song.kt` — immutable song record (id, title, artist, album, albumId, durationMs, contentUri, artworkUri).
- `data/MusicLibrary.kt` — reads `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` (`IS_MUSIC != 0`, title A–Z) on `Dispatchers.IO`, mapping rows to `Song`.
- `playback/PlaybackService.kt` — `MediaSessionService` owning one `ExoPlayer` (audio attributes + audio focus + becoming-noisy) and one `MediaSession`; notification and session activity handled by Media3.
- `ui/HarmonaViewModel.kt` — connects a `MediaController` to the service, exposes one `StateFlow<HarmonaUiState>` (`LibraryUiState` + `PlaybackUiState`), owns library loading, play/pause/next/previous/seek, and a 250 ms position ticker while playing.
- `ui/HarmonaApp.kt` — composes library, mini bar, and player overlay; owns permission launcher and `playerExpanded` state.
- `ui/library/LibraryScreen.kt` — header, song rows, permission/loading/empty/error states.
- `ui/player/MiniPlayerBar.kt` — collapsed bar (artwork, title, artist, play/pause).
- `ui/player/PlayerOverlay.kt` — fullscreen drawer with artwork, title/artist, slider, controls; slides up from bottom on open, drag-down or back collapses, top corners interpolate from 32 dp to 0.
- `ui/components/AlbumArt.kt` — loads album artwork (`ContentResolver.loadThumbnail`, MediaMetadataRetriever fallback) on IO with an in-memory cache; tonal placeholder otherwise.
- `ui/theme/Theme.kt` — `HarmonaTheme` using `MaterialExpressiveTheme` + `MotionScheme.expressive()`; dynamic color on S+, expressive baseline schemes otherwise.

### Playback model

- Tapping a song calls `setMediaItems(allSongs, index, 0)`, `prepare()`, `play()`.
- Play/pause toggles; pressing play at queue end seeks to 0 first.
- Previous restarts the current track if position > 3 s, otherwise goes to the previous item.
- Next goes to the next item.
- `MediaItem` metadata carries title, artist, album, and album-art URI; `mediaId` is the MediaStore id so the controller state maps back to the library item.
- A play request made before the controller finishes connecting is stored and executed on connect.

### Permission & states

- Missing audio permission → dedicated state with rationale and "Allow access"; if denied, "Open settings".
- Loading → expressive `LoadingIndicator`.
- Empty → message + refresh.
- Query failure → error message + retry.

### Sorting

- Sort tabs above the song list: Title, Artist, Album, Newly added (M3 Expressive `ToggleButton`s in a scrollable row).
- Selecting a tab sorts ascending (Newly added defaults to newest first). Tapping the active tab flips the direction; the active tab shows an arrow and announces the direction.
- Sorting happens in `HarmonaViewModel` over the cached song list (`LibrarySort` / `List<Song>.sortFor`); case-insensitive, deterministic tie-breaker on title then id.
- MediaStore supplies `DATE_ADDED` (seconds) for "Newly added".

### Performance

- Artwork thumbnails: 192 px for list/mini bar, 768 px for the player; separate LRU caches; decode concurrency capped at 3; loads pause while the list scrolls; solid tonal placeholder.
- Row uses `clip` + `background` + `clickable` instead of `Surface` to cut per-item composition cost.
- Baseline profile `app/src/main/baselineProfiles/baseline-prof.txt` AOT-compiles `com.xucenh.harmona.**` at install time.
- R8 `packageScope` covers app, `androidx.**`, `kotlinx.**`; `kotlin.**` excluded because Kotlin facade merging caused an `IllegalAccessError` in release.

### Verification

- `./gradlew :app:assembleDebug` and `:app:lintDebug`.
- Install on the attached device, confirm library lists device audio, play/pause, next/prev, seek, bar → player expansion and collapse, and notification/background behavior.
