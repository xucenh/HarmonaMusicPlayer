# Library pull-to-refresh — design

Date: 2026-12-27

## Intent and why

The main purpose is to pick up songs added to or deleted from the device's MediaStore without restarting the app, and to refresh device playlists at the same time. The Library root only offers Refresh/Retry buttons in the whole-library empty and error states, so once songs are loaded there is no way to trigger that re-scan. Add a single pull-to-refresh gesture on the Library root that reloads the whole library from MediaStore, replacing the displayed library snapshot so newly added songs appear and deleted songs disappear, with Material 3 Expressive loading feedback while the reload runs.

## Goals

- One global refresh state and gesture shared by all six Library tabs. Pulling down from the top of any tab triggers the same full reload from MediaStore: added songs appear, deleted songs disappear, and device playlists refresh alongside them.
- Show the Material 3 Expressive pull-to-refresh loader (`PullToRefreshDefaults.LoadingIndicator`, backed by `ContainedLoadingIndicator`) starting at the top of the Library action row (between the curved title/tabs header and the Shuffle/Sort row). It follows the pull distance and morphs continuously while refreshing.
- Keep the curved title/tabs header fixed. The action row and tab pager share the pull container, so the indicator originates at the action-row top and overlays the action row and list as it drops; it never overlaps the title/tabs header.
- Only start the pull when the current tab's list is at its top. Normal list scrolling, horizontal tab swiping, selection, and detail navigation keep working.
- Make empty Favorite and Playlists tabs pullable by giving their empty message a scrollable container for the gesture.
- Keep the existing full-screen `LoadingIndicator` for the initial load. A refresh while `Ready` keeps the current songs visible until new data arrives.

## Non-goals

- No per-tab refresh state, per-tab indicator, or per-tab reload.
- No pull-to-refresh on collection detail views, Add songs, Search, or the whole-library empty/error states; those keep their existing buttons.
- No new error snackbar or retained-data error state; a failed refresh uses the existing `Error` screen with Retry.
- No new dependencies; the loader ships in the current Material3 version.

## Constraints and repo rules

- Material 3 Expressive components and `MaterialTheme` tokens only; use the official pull-to-refresh indicator rather than custom loader animation.
- Work stays on `feat/pull-to-refresh`; one logical conventional commit per change; never merge to `main`.
- Every Gradle run uses `--max-workers` capped at half the cores (max 4) and `nice -n 10`, one build at a time.
- Keep the existing `HarmonaViewModel.refreshLibrary()` as the single reload entry point.

## Approaches considered

1. **Wrap the entire Library screen (header included)** — rejected: the indicator would overlap the title/status bar area, and the non-scrollable header cannot originate the nested-scroll gesture anyway.
2. **One `PullToRefreshBox` per pager page** — rejected: it introduces per-tab pull states and indicators that reset when swiping tabs, and splits one global refresh across six containers.
3. **One `PullToRefreshBox` around the shared action row and pager below the fixed curved title/tabs header (picked)** — one pull state, one indicator, one callback for all tabs; naturally places the indicator at the top of the action row and keeps the title/tabs header stationary.

## Design

- **State:** `LibraryUiState.Ready` gains `isRefreshing: Boolean = false`. The six tabs still share the single `LibraryUiState`.
- **ViewModel:** `refreshLibrary()` remains the single global reload from MediaStore (`MusicLibrary.load` + `MediaStorePlaylists.load`). When the current state is `Ready`, it preserves the visible songs and sets `isRefreshing = true` instead of showing the full-screen loading state; success publishes `Ready(newSongs)` replacement data (added songs present, deleted songs gone) and failure publishes `Error`. Existing permission checks and job cancellation stay in place so a newer refresh supersedes an older one without the cancelled job clearing the newer refresh flag.
- **UI:** Split the curved title/tabs top section (`LibraryHeader`) from the action row (`LibraryActionRow`). In `LibraryContent`'s root destination, keep `LibraryHeader` + `RowTopGap` fixed, then wrap a `Column` containing `LibraryActionRow`, a 2 dp spacer, and the shared `HorizontalPager(weight(1f))` in one `PullToRefreshBox` with its own `rememberPullToRefreshState()`, `isRefreshing = state.isRefreshing`, `onRefresh`, and indicator `PullToRefreshDefaults.LoadingIndicator(...)` aligned `TopCenter`. All tabs share that box because they are pages of the same pager. The pull box top edge is the top of the action row, so the indicator starts there and overlays the action row/list while the curved header stays fixed.
- **Empty tabs:** Empty Favorite and Playlists tab bodies become fill-size vertically scrollable containers around `LibraryEmptyMessage`, so the nested-scroll pull reaches the shared `PullToRefreshBox` even with no rows.
- **Callbacks:** `LibraryScreen` passes `onRefresh = viewModel::refreshLibrary` and the `isRefreshing` flag through `LibraryContent`; no new reload path is added.
- **Strings:** No new UI text is needed for the gesture; any accessibility label added for the loader goes in `strings.xml`.

## Calls made without user input

- A failed pull-to-refresh falls back to the existing full-screen `Error` state rather than adding a snackbar; this matches current `refreshLibrary()` behavior.
- Whole-library empty and error states keep their current buttons; the gesture is scoped to the six Library tabs.
- The loader uses Material3's default Expressive colors, shape, elevation, and motion tokens; no custom shape or duration is hardcoded.

## Verification

- Static: `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleRelease` with capped workers and `nice -n 10`.
- Device: pull from the top of multiple tabs (including after scrolling down to ensure it only starts at the top), confirm one loader starts at the top of the Shuffle/Sort action row (between the curved header and the list), overlays the action row/list as it drops, remains while reloading MediaStore songs and device playlists, and settles after completion. Add and remove audio files externally (or via adb) and confirm the refreshed library contains added songs and no longer lists deleted ones. Confirm pull works on empty Favorite/Playlists, horizontal swiping still works, opening details still works, and the whole-library empty/error buttons still work.
