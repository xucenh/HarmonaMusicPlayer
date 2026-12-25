# Harmona — shuffle and repeat design

Date: 2026-12-25

## Intent

Add shuffle, repeat list, and repeat track to the fullscreen player now that the local library, background playback, and basic transport controls are in place.

## Goals

- Toggle shuffle for the active queue.
- Cycle repeat mode through off → repeat list → repeat track → off.
- Show current shuffle and repeat state in the fullscreen player and update it from the player.
- Keep next/previous, track-end behavior, and media-session state consistent with the active modes.

## Non-goals

- Queue management UI, custom shuffle order, or persisted playback settings across process death.
- Shuffle or repeat controls in the mini player or system notification.
- Changing how the queue is chosen when a song is tapped.

## Constraints

- Media3 ExoPlayer inside `PlaybackService` stays the source of truth for playback state.
- `MediaController` drives the player; no new dependencies.
- Full player uses Material 3 Expressive components and `HarmonaTheme` tokens.
- UI copy lives in `app/src/main/res/values/strings.xml`.

## Approaches considered

1. **ExoPlayer native shuffle and repeat modes (chosen).** Call `setShuffleModeEnabled` and `setRepeatMode` on the controller and map the player's state back into `PlaybackUiState`. ExoPlayer owns shuffle ordering, wrapping at the end of the queue, repeat-one auto-advance, and manual next/previous semantics. Minimal state, and lock-screen/session behavior stays aligned.
2. **Reordering `MediaItem`s in the ViewModel and implementing repeat in the player listener.** Gives explicit control over shuffle order and mode state, but duplicates ExoPlayer behavior, conflicts with controller commands, and risks next/previous disagreement with the media session. Rejected.

## Design

- `PlaybackUiState` gains `shuffleEnabled: Boolean` and `repeatMode: RepeatMode` (off/list/track). `updatePlaybackState` reads `player.shuffleModeEnabled` and `player.repeatMode`; player events already emit when either changes.
- `HarmonaViewModel` adds `toggleShuffle()` and `cycleRepeatMode()`. Repeat cycles off → list (`REPEAT_MODE_ALL`) → track (`REPEAT_MODE_ONE`) → off. Shuffle toggles `shuffleModeEnabled`.
- Tapping a song still sets the queue to the displayed library list. Enabling shuffle randomizes traversal of the active queue while keeping the current song playing; disabling it restores list order. Tapping a song while a mode is active keeps that mode.
- Repeat list wraps playback at the end of the queue. Repeat track repeats the current song when it ends. Manual next/previous still move through tracks; ExoPlayer treats repeat-one as off for manual navigation.
- `PlaybackUiState.hasNext` stays `player.hasNextMediaItem()`, which respects repeat list and shuffle.
- Full player: shuffle and repeat are 48 dp tonal icon buttons in a row above the existing prev/play/next row, aligned to opposite ends. Inactive buttons use a neutral surface container; active buttons use `secondaryContainer` with `onSecondaryContainer` content. Repeat uses `Icons.Rounded.Repeat` for list and `Icons.Rounded.RepeatOne` for track. Content descriptions name the control and state ("Shuffle on/off", "Repeat off/list/track").
- Mini player, notification, and session activity are unchanged. Mode state resets when the playback service is destroyed, consistent with existing playback state.

## Verification

- Unit tests for repeat-mode cycling and mapping.
- `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`, `./gradlew :app:assembleDebug`.
- On an attached device: toggle shuffle and confirm queue order changes; cycle repeat through list, track, and off; confirm track end follows mode and manual next/previous still work.
