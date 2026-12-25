# Shuffle and Repeat Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add shuffle, repeat list, and repeat track to Harmona's fullscreen player using ExoPlayer's native modes.

**Architecture:** `RepeatMode` owns mode cycling and mapping to/from Media3 repeat constants. `HarmonaViewModel` toggles modes on the `MediaController` and mirrors `shuffleModeEnabled` and `repeatMode` into `PlaybackUiState`. `PlayerOverlay` adds two tonal mode buttons above the transport row.

**Tech Stack:** Kotlin 2.2, Jetpack Compose Material 3 Expressive, Media3 ExoPlayer + `MediaController`.

**Spec:** `docs/superpowers/specs/2026-12-25-shuffle-repeat-design.md`

## Global Constraints

- Media3 ExoPlayer inside `PlaybackService` stays the source of truth; never reorder `MediaItem`s manually.
- No new dependencies.
- Package `com.xucenh.harmona`, single `:app` module, minSdk 24.
- UI copy lives in `app/src/main/res/values/strings.xml`.
- Full player uses Material 3 Expressive components and `MaterialTheme` tokens.

## Review Focus

- Repeat-track on the last queue item: manual Next stays disabled (no wrap), while natural track end repeats the current item.
- Repeat-list on the last queue item: Next wraps to the first item and `hasNext` stays true.
- Shuffle on a one-song queue: toggling cannot crash or leave the queue empty; Next/Previous stay safe.
- Toggling shuffle or repeat while paused or at queue end updates `PlaybackUiState` immediately.
- Collapsing and reopening the player shows the current shuffle/repeat modes without resetting them.

---

### Task 1: Repeat mode model and playback state

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/playback/RepeatMode.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`
- Create: `app/src/test/java/com/xucenh/harmona/playback/RepeatModeTest.kt`

**Interfaces:**
- Consumes: Media3 `Player.REPEAT_MODE_OFF`, `REPEAT_MODE_ALL`, `REPEAT_MODE_ONE`; `Player.setShuffleModeEnabled(Boolean)`, `Player.setRepeatMode(Int)`, `Player.shuffleModeEnabled`, `Player.repeatMode`.
- Produces:
  - `enum class RepeatMode { Off, List, Track }`
  - `RepeatMode.next(): RepeatMode` cycling `Off -> List -> Track -> Off`
  - `RepeatMode.toPlayerMode(): Int`
  - `RepeatMode.Companion.fromPlayerMode(mode: Int): RepeatMode`
  - `PlaybackUiState.shuffleEnabled: Boolean = false`
  - `PlaybackUiState.repeatMode: RepeatMode = RepeatMode.Off`
  - `HarmonaViewModel.toggleShuffle()`
  - `HarmonaViewModel.cycleRepeatMode()`

- [ ] **Step 1: Write the failing unit test**

```kotlin
package com.xucenh.harmona.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatModeTest {
    @Test
    fun next_cyclesOffListTrackOff() {
        assertEquals(RepeatMode.List, RepeatMode.Off.next())
        assertEquals(RepeatMode.Track, RepeatMode.List.next())
        assertEquals(RepeatMode.Off, RepeatMode.Track.next())
    }

    @Test
    fun playerModeMapping_roundTripsAllModes() {
        assertEquals(Player.REPEAT_MODE_OFF, RepeatMode.Off.toPlayerMode())
        assertEquals(Player.REPEAT_MODE_ALL, RepeatMode.List.toPlayerMode())
        assertEquals(Player.REPEAT_MODE_ONE, RepeatMode.Track.toPlayerMode())
        assertEquals(RepeatMode.Off, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_OFF))
        assertEquals(RepeatMode.List, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_ALL))
        assertEquals(RepeatMode.Track, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_ONE))
    }

    @Test
    fun unknownPlayerMode_mapsToOff() {
        assertEquals(RepeatMode.Off, RepeatMode.fromPlayerMode(Int.MAX_VALUE))
    }
}
```

- [ ] **Step 2: Run the test and verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests 'com.xucenh.harmona.playback.RepeatModeTest'`

Expected: compilation failure because `RepeatMode` does not exist.

- [ ] **Step 3: Implement `RepeatMode`**

In `playback/RepeatMode.kt`, declare the enum with `Off`, `List`, `Track`; `next()` follows the cycle above. `toPlayerMode()` maps Off to `Player.REPEAT_MODE_OFF`, List to `Player.REPEAT_MODE_ALL`, Track to `Player.REPEAT_MODE_ONE`. `fromPlayerMode(mode)` maps those constants back and returns `Off` for any other value.

- [ ] **Step 4: Wire state and actions in `HarmonaViewModel`**

- Add `shuffleEnabled: Boolean = false` and `repeatMode: RepeatMode = RepeatMode.Off` to `PlaybackUiState`.
- In `updatePlaybackState(player)`, set `shuffleEnabled = player.shuffleModeEnabled` and `repeatMode = RepeatMode.fromPlayerMode(player.repeatMode)`.
- Add:
  - `fun toggleShuffle()`: `val player = controller ?: return; player.shuffleModeEnabled = !player.shuffleModeEnabled`.
  - `fun cycleRepeatMode()`: `val player = controller ?: return; player.repeatMode = RepeatMode.fromPlayerMode(player.repeatMode).next().toPlayerMode()`.

- [ ] **Step 5: Run the unit tests and verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests 'com.xucenh.harmona.playback.RepeatModeTest'`

Expected: PASS (3 tests).

- [ ] **Step 6: Commit**

Commit the enum, ViewModel changes, and test as `feat(playback): add shuffle and repeat state`.

---

### Task 2: Full player controls, copy, and docs

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `README.md`

**Interfaces:**
- Consumes: Task 1's `PlaybackUiState.shuffleEnabled`, `PlaybackUiState.repeatMode`, `RepeatMode`, `HarmonaViewModel.toggleShuffle()`, `HarmonaViewModel.cycleRepeatMode()`.
- Produces:
  - `PlayerOverlay(..., onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit, ...)`
  - `PlayerContent(..., onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit, ...)`
  - Strings `action_shuffle_on`, `action_shuffle_off`, `action_repeat_off`, `action_repeat_list`, `action_repeat_track`.

- [ ] **Step 1: Add strings**

Add to `res/values/strings.xml`:

```xml
<string name="action_shuffle_on">Shuffle on</string>
<string name="action_shuffle_off">Shuffle off</string>
<string name="action_repeat_off">Repeat off</string>
<string name="action_repeat_list">Repeat list</string>
<string name="action_repeat_track">Repeat track</string>
```

- [ ] **Step 2: Add the mode controls to `PlayerOverlay`**

- Add `onToggleShuffle` and `onCycleRepeat` parameters to `PlayerOverlay` and `PlayerContent` and pass them through.
- Between the elapsed/total time row and the prev/play/next row, insert a `Row(fillMaxWidth, Arrangement.SpaceBetween)` containing two `ModeButton`s:
  - Shuffle: `Icons.Rounded.Shuffle`, active when `playback.shuffleEnabled`, description `action_shuffle_on`/`action_shuffle_off`, callback `onToggleShuffle`.
  - Repeat: `Icons.Rounded.RepeatOne` when `playback.repeatMode == RepeatMode.Track`, otherwise `Icons.Rounded.Repeat`; active when mode is not `Off`; description by mode (`action_repeat_off`/`action_repeat_list`/`action_repeat_track`); callback `onCycleRepeat`.
- Implement `@Composable private fun ModeButton(icon: ImageVector, contentDescription: String, active: Boolean, onClick: () -> Unit)` as a 48 dp `FilledTonalIconButton` using the existing expressive `IconButtonDefaults.shapes(shape = CircleShape, pressedShape = MaterialTheme.shapes.large)`. Container: `secondaryContainer` when active, `surfaceContainerHigh` when inactive; content: `onSecondaryContainer` when active, `onSurfaceVariant` when inactive.
- Replace the `Spacer(modifier = Modifier.height(20.dp))` before the transport row with an 8 dp spacer, the mode row, and a 4 dp spacer. Keep the bottom 20 dp spacer and the transport button sizes unchanged.

- [ ] **Step 3: Wire callbacks in `HarmonaApp`**

Pass `onToggleShuffle = viewModel::toggleShuffle` and `onCycleRepeat = viewModel::cycleRepeatMode` to `PlayerOverlay`.

- [ ] **Step 4: Update README**

- Features: change playback controls line to include shuffle, repeat list, and repeat track.
- Known beta limitations: remove "No queue management UI or shuffle/repeat." Keep the other limitations.

- [ ] **Step 5: Compile and lint**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`

Expected: all tasks succeed with no new warnings or lint errors.

- [ ] **Step 6: Verify on the attached device**

Install `app/build/outputs/apk/debug/app-debug.apk` on the attached device (`adb install -r`). Start playback from the library, open the full player, and verify:
- Shuffle off shows a low-emphasis circle; tapping fills it and Next follows a shuffled order; tapping again restores list order.
- Repeat starts Off; taps cycle to Repeat list (Repeat icon filled), Repeat track (RepeatOne icon filled), then Off.
- With Repeat track active on the last song, Next is disabled and the track repeats at end; with Repeat list active, Next wraps to the first song.
- Collapsing and reopening the player keeps both modes; play/pause and seek still work.

- [ ] **Step 7: Commit**

Commit the UI, strings, and README changes as `feat(player): add shuffle and repeat controls`.
