# Player Bottom Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the fullscreen player bottom controls into pastel pill transport buttons and a dark three-segment capsule with shuffle, repeat, and a visual-only like toggle.

**Architecture:** Keep `PlaybackUiState` and ExoPlayer actions unchanged. Rebuild the bottom of `PlayerContent` with theme-token Compose controls and hold the visual like state in `PlayerOverlay` with `rememberSaveable` keyed by the current song.

**Tech Stack:** Kotlin 2.2, Jetpack Compose Material 3 Expressive, Media3 controller.

**Spec:** `docs/superpowers/specs/2026-12-25-player-bottom-redesign-design.md`

## Global Constraints

- No new dependencies; no persistence/backend for like.
- Use `MaterialTheme` color and shape tokens.
- Do not change shuffle/repeat behavior, mini player, or player background.
- UI copy lives in `app/src/main/res/values/strings.xml`.

## Review Focus

- Next must stay disabled at the queue end (repeat off/track) and enabled under repeat list.
- Like must toggle its icon/active segment, survive collapse/reopen and rotation for the same song, and reset when the current song changes.
- Shuffle/repeat icons and content descriptions must remain accurate across all modes.
- Narrow screens (360 dp) must keep the three transport pills and three segments tappable without clipping.
- Disabled Next must remain visually disabled inside the new `tertiaryContainer`/`secondaryContainer` palette.

## Task 1: Redesign player bottom controls

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: `PlaybackUiState.shuffleEnabled`, `PlaybackUiState.repeatMode`, `PlaybackUiState.hasNext`, `RepeatMode`, and existing `PlayerOverlay` callbacks.
- Produces: pill transport row, segmented capsule with shuffle/repeat/like, strings `action_like` and `action_unlike`.

- [ ] **Step 1: Add strings**

```xml
<string name="action_like">Like</string>
<string name="action_unlike">Unlike</string>
```

- [ ] **Step 2: Add the visual-only like state in `PlayerOverlay`**

Declare `var liked by rememberSaveable(song?.id) { mutableStateOf(false) }` at the top of `PlayerOverlay` (before the collapse early return). Pass `liked` and `onToggleLike = { liked = !liked }` into `PlayerContent`.

- [ ] **Step 3: Replace the bottom controls in `PlayerContent`**

- Remove the mode row above transport and `ModeButton`.
- Render the transport row at 90% width, centered, with `Arrangement.spacedBy(10.dp)`: three `FilledTonalIconButton`s with `Modifier.weight(1f).aspectRatio(99f / 78f)` and `IconButtonDefaults.shapes(shape = CircleShape, pressedShape = MaterialTheme.shapes.large)`.
  - Previous: default tonal colors, 28 dp icon, `action_previous`.
  - Play/pause: `containerColor = tertiaryContainer`, `contentColor = onTertiaryContainer`, 32 dp icon, existing play/pause description.
  - Next: default tonal colors, 28 dp icon, `enabled = playback.hasNext`.
- After a 20 dp gap, render the utility capsule at 82% width, centered, 64 dp tall, `CircleShape`, `surfaceContainerLowest`, with 4 dp padding and 4 dp gaps. Each segment is 56 dp tall and clipped to its rounded shape (`28.dp` outer corners, `4.dp` inner corners), uses `surfaceContainerHigh` + `tertiary` when inactive and `tertiaryContainer` + `onTertiaryContainer` when active, and has a 22 dp icon:
  - Shuffle: active from `playback.shuffleEnabled`.
  - Repeat: `RepeatOne` when `Track`, else `Repeat`; active when not `Off`.
  - Like: `FavoriteBorder` when off, `Favorite` when on; descriptions `action_like`/`action_unlike`.
- Use 16 dp after the time row and a 20 dp bottom spacer.

- [ ] **Step 4: Run tests, lint, and debug build**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`

Expected: `BUILD SUCCESSFUL` with no new lint errors.

- [ ] **Step 5: Build and install the signed release on the attached device**

Run: `./gradlew :app:assembleRelease` then `adb install -r app/build/outputs/apk/release/app-release.apk`.

Verify with screenshots and the accessibility tree:
- Three pill buttons match the reference proportions/colors; the segmented bar sits beneath them.
- Shuffle/repeat cycle and fill the active segment; repeat-track uses the repeat-one icon.
- Like toggles the heart fill/description, survives collapse/reopen, and resets after changing songs.
- Next is disabled at the last queue item with repeat off/track and enabled with repeat list.
- Play/pause, previous/next, seek, and player collapse still work.

- [ ] **Step 6: Commit**

Commit as `feat(player): restyle bottom controls with pill buttons and like toggle`.
