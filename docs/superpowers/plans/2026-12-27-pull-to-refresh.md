# Library Pull-to-Refresh Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add one global pull-to-refresh gesture to the Library root that reloads MediaStore songs (picking up added and deleted songs) plus device playlists, animated with the Material 3 Expressive pull-to-refresh loader.

**Architecture:** `LibraryUiState.Ready` carries a single `isRefreshing` flag owned by `HarmonaViewModel.refreshLibrary()`. The root Library destination keeps its curved title/tabs header fixed and wraps the shared action row plus `HorizontalPager` in one `PullToRefreshBox` with `PullToRefreshDefaults.LoadingIndicator`, so all six tabs share one gesture, one indicator, and one global reload. The indicator originates at the top of the action row (between the curved header and the Shuffle/Sort row).

**Tech Stack:** Kotlin, Jetpack Compose, Material3 1.5.0 (`PullToRefreshBox`, `PullToRefreshDefaults.LoadingIndicator`, `ContainedLoadingIndicator`), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-27-pull-to-refresh-design.md`

## Global Constraints

- Material 3 Expressive only; use `PullToRefreshDefaults.LoadingIndicator` and `MaterialTheme` tokens, no custom loader animation or hardcoded durations/colors.
- One global refresh state and one refresh callback shared by all six Library tabs; never per-tab refresh state.
- Pull starts only from the top of the current tab; list scrolling and horizontal pager swiping must keep working.
- Work stays on `feat/pull-to-refresh`; one logical conventional commit per task; never merge to `main`.
- Every Gradle run uses `--max-workers="$JOBS"` (half cores, clamped 1..4) and `nice -n 10`, one build at a time.
- Device tests run on the connected phone `e3824904`; whole-library empty/error screens, collection details, and Search keep existing behavior.

## Review Focus

1. **Added/deleted songs:** pulling to refresh must replace the displayed song snapshot with the latest MediaStore query (added songs present, deleted songs gone). Pinned by Task 1 state test and Task 3 device add/remove check.
2. **Refreshing keeps content:** a refresh started while `Ready` must keep the current songs visible and mark `isRefreshing = true`, not fall back to the full-screen `Loading` state. Pinned by Task 1 unit tests.
3. **Cancelled refresh:** a superseded refresh job must not overwrite newer `Ready` data, publish `Error`, or clear the newer refresh flag. Pinned by Task 1 implementation review and Task 3 rapid double-pull check.
4. **Scroll containment:** pulling down mid-list must only scroll the list; pull-to-refresh must trigger only at the top, and horizontal tab swipes must remain independent. Pinned by Task 3 device checks.
5. **Empty tabs and indicator placement:** empty Favorite/Playlists tabs must still accept the pull, and the loader must start at the top of the action row (between the fixed curved title/tabs header and the Shuffle/Sort row), stay clipped when idle, and never overlap the curved header. Pinned by Task 3 device checks.

---

### Task 1: Global refresh state and ViewModel lifecycle

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt:51-55,230-264`
- Create: `app/src/test/java/com/xucenh/harmona/ui/LibraryRefreshStateTest.kt`

**Interfaces:**
- Consumes: existing `LibraryUiState`, `Song`, `HarmonaViewModel.refreshLibrary()`.
- Produces:
  - `LibraryUiState.Ready(val songs: List<Song>, val isRefreshing: Boolean = false)`
  - `internal fun LibraryUiState.beginRefresh(): LibraryUiState` — `Ready` returns `copy(isRefreshing = true)`; every other state returns `LibraryUiState.Loading`.
  - `refreshLibrary()` keeps its signature and remains the only global MediaStore + device-playlist reload path.

- [ ] **Step 1: Write the failing unit test**

Create `app/src/test/java/com/xucenh/harmona/ui/LibraryRefreshStateTest.kt`:

```kotlin
package com.xucenh.harmona.ui

import com.xucenh.harmona.data.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRefreshStateTest {
    @Test
    fun readyDefaultsToNotRefreshing() {
        assertFalse(LibraryUiState.Ready(emptyList<Song>()).isRefreshing)
    }

    @Test
    fun beginRefreshFromReadyKeepsSongsAndMarksRefreshing() {
        val songs = emptyList<Song>()
        val started = LibraryUiState.Ready(songs).beginRefresh()

        assertTrue(started is LibraryUiState.Ready)
        assertSame(songs, (started as LibraryUiState.Ready).songs)
        assertTrue(started.isRefreshing)
    }

    @Test
    fun beginRefreshFromNonReadyShowsFullScreenLoading() {
        assertEquals(LibraryUiState.Loading, LibraryUiState.Loading.beginRefresh())
        assertEquals(LibraryUiState.Loading, LibraryUiState.Error.beginRefresh())
        assertEquals(
            LibraryUiState.Loading,
            LibraryUiState.PermissionRequired.beginRefresh(),
        )
    }
}
```

- [ ] **Step 2: Run the test and confirm it fails to compile**

Run:

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest \
  --tests com.xucenh.harmona.ui.LibraryRefreshStateTest
```

Expected: FAIL with unresolved `isRefreshing` / `beginRefresh`.

- [ ] **Step 3: Add the global refresh state transition in `HarmonaViewModel.kt`**

Add `isRefreshing` to `Ready` and add the helper directly under the sealed interface:

```kotlin
data class Ready(
    val songs: List<Song>,
    val isRefreshing: Boolean = false,
) : LibraryUiState

internal fun LibraryUiState.beginRefresh(): LibraryUiState = when (this) {
    is LibraryUiState.Ready -> copy(isRefreshing = true)
    else -> LibraryUiState.Loading
}
```

In `refreshLibrary()`, after the permission check: cancel `libraryJob`, synchronously update the library with `state.library.beginRefresh()` (so a `Ready` state keeps its songs and marks refreshing before the coroutine starts), then launch the existing reload. Remove the old `if (_uiState.value.library !is LibraryUiState.Ready)` Loading block. Keep the existing `CancellationException` rethrow and `Result.fold`: success publishes `LibraryUiState.Ready(songs)` (defaults `isRefreshing = false` and replaces added/deleted songs) and failure publishes `LibraryUiState.Error`. Do not add a `finally` that clears `isRefreshing`; a cancelled job must not overwrite the newer job's state.

- [ ] **Step 4: Run the test and confirm it passes**

Run the same command as Step 2. Expected: PASS.

- [ ] **Step 5: Commit Task 1**

Commit only `HarmonaViewModel.kt` and `LibraryRefreshStateTest.kt` with subject `feat(library): add global library refresh state`.

---

### Task 2: Wrap the shared Library action row and pager in one Expressive pull-to-refresh container

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt` (imports; `Ready` branch ~236; `LibraryContent` signature ~452 and root destination ~785; pager empty branches ~820; add private helper near `LibraryEmptyMessage`)

**Interfaces:**
- Consumes: `LibraryUiState.Ready.isRefreshing`, existing `onRefresh: () -> Unit` parameter on `LibraryScreen`.
- Produces:
  - `private fun LibraryHeader(pagerState: PagerState, subtitle: String, onSearchClick: () -> Unit, searchBarModifier: Modifier = Modifier, searchIconModifier: Modifier = Modifier)`
  - `private fun LibraryActionRow(view: LibraryView, sort: LibrarySort, onSortSelected: (SortField) -> Unit, onShufflePlay: () -> Unit, selectionActive: Boolean, selectionCount: Int, onSelectAll: () -> Unit, onDeselectAll: () -> Unit, onSelectionMenuClick: () -> Unit, onCreatePlaylist: () -> Unit)`
  - `private fun LibraryContent(..., isRefreshing: Boolean, onRefresh: () -> Unit, ...)`
  - `private fun PullableEmptyTab(listState: LazyListState, icon: ImageVector, title: String, body: String)`
  - One `PullToRefreshBox` around the shared action row + `HorizontalPager`; no per-tab refresh state.

- [ ] **Step 1: Wire the flag and callback from `Ready` into `LibraryContent`**

In the `is LibraryUiState.Ready` non-empty branch of `LibraryScreen`, pass `isRefreshing = state.isRefreshing` and `onRefresh = onRefresh` into `LibraryContent`. Add those parameters to `LibraryContent` and annotate it with `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.

- [ ] **Step 2: Add one `PullToRefreshBox` around the shared action row and pager**

Create `val pullToRefreshState = rememberPullToRefreshState()` in `LibraryContent`. Split the curved title/tabs top section (`LibraryHeader`) from the action row (`LibraryActionRow`) while preserving their resting positions. Keep `LibraryHeader` + `RowTopGap` fixed, then wrap a `Column` containing `LibraryActionRow`, a 2 dp spacer, and the `HorizontalPager(weight(1f))` in the box so the box top edge is the top of the action row:

```kotlin
PullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = onRefresh,
    state = pullToRefreshState,
    modifier = Modifier.fillMaxWidth().weight(1f),
    indicator = {
        PullToRefreshDefaults.LoadingIndicator(
            state = pullToRefreshState,
            isRefreshing = isRefreshing,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    },
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LibraryActionRow(/* selection and action callbacks */)
        Spacer(Modifier.height(2.dp))
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            key = { LibraryView.entries[it].name },
        ) { page ->
            // existing page content, with the two empty branches replaced in Step 3
        }
    }
}
```

Add imports for `PullToRefreshBox`, `PullToRefreshDefaults`, and `rememberPullToRefreshState` from `androidx.compose.material3.pulltorefresh`. Keep default indicator colors, shape, elevation, threshold, and motion. The indicator starts at the top of the action row and overlays the action row/list as it drops while the curved title/tabs header stays fixed.

- [ ] **Step 3: Make the empty Favorite and Playlists tabs pullable**

Add the helper below:

```kotlin
@Composable
private fun PullableEmptyTab(
    listState: LazyListState,
    icon: ImageVector,
    title: String,
    body: String,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "empty") {
            LibraryEmptyMessage(
                icon = icon,
                title = title,
                body = body,
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}
```

Replace the `favorites.isEmpty()` and `sortedPlaylists.isEmpty()` `LibraryEmptyMessage` calls in the pager with `PullableEmptyTab(listState, icon, title, body)` using the same icon/string resources. The single full-viewport item keeps the message centered while providing the nested-scroll child the pull gesture needs.

- [ ] **Step 4: Run static checks for the changed code**

Run:

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
nice -n 10 ./gradlew --max-workers="$JOBS" :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit Task 2**

Commit only `LibraryScreen.kt` with subject `feat(library): add pull-to-refresh loader to library tabs`.

---

### Task 3: Final verification on the connected phone

**Files:**
- Verify only; no source changes expected.

- [ ] **Step 1: Run all capped static checks**

Run:

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
nice -n 10 ./gradlew --max-workers="$JOBS" :app:assembleDebug
nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest
nice -n 10 ./gradlew --max-workers="$JOBS" :app:lintDebug
nice -n 10 ./gradlew --max-workers="$JOBS" :app:assembleRelease
```

Expected: every command reports BUILD SUCCESSFUL. Run these one at a time.

- [ ] **Step 2: Install and launch the debug APK on phone `e3824904`**

Run:

```sh
adb -s e3824904 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s e3824904 shell am force-stop com.xucenh.harmona
adb -s e3824904 shell am start -n com.xucenh.harmona/.MainActivity
```

Expected: app launches to the Library screen.

- [ ] **Step 3: Verify the global pull gesture and loader**

On the phone, with the Tracks tab at the top, perform a slow downward drag from the first list row and capture a screenshot while pulling and immediately after release. Expected: the contained morphing loader drops from the top of the Shuffle/Sort action row (between the fixed curved title/tabs header and the list, never over the curved header), overlays the action row/list, stays animating during the MediaStore reload, disappears after completion, and the title/tabs header stays stationary. Pull from a second tab (e.g. Albums) and confirm the same single loader and global refresh behavior. Scroll a long tab down, drag downward: the list scrolls up to the top and no refresh starts; drag downward again from the top to trigger it. Swipe horizontally between tabs and confirm pager swiping still works.

- [ ] **Step 4: Verify added and deleted songs are fetched**

Copy an existing on-device audio file in `/sdcard/Music` to a new filename, trigger a media scan, and confirm the library does not yet show the new track. Pull down to refresh and confirm the new track appears in Tracks/Albums/Artists as expected. Then delete the temporary file, trigger a media scan, pull down to refresh, and confirm the track disappears from all library tabs. Remove any temporary test file afterward.

- [ ] **Step 5: Verify empty tabs and unchanged button paths**

Confirm an empty Favorite and an empty Playlists tab (if present) accept a downward pull and show the same loader below the header. Confirm opening a collection detail and Search still works, and the whole-library empty/error Refresh/Retry buttons still invoke the reload as before. Confirm a rapid second pull while already refreshing does not clear the loader or corrupt the song list.

- [ ] **Step 6: Report results**

Report changed files, commit hashes, all command results, and the device checks that passed. Do not merge to `main`.
