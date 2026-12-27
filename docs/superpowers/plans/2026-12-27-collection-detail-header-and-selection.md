# Collection Detail Header Redesign and Selection Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign Album, Artist, Genre, and Playlist detail headers with centered wavy Play, Library-style actions, local sort, and a scroll-driven collapsing curved header; then add multi-select and playlist song removal throughout those detail views.

**Architecture:** A reusable `CollectionDetailScaffold` owns a pinned header/action row above list content, a nested-scroll collapse controller (`0..1`), and the PlayerOverlay-style rect-morph title/info overlay. The four detail screens move into one focused file and reuse existing `SongRow`/`AlbumRow` selection visuals, shared `SelectionState`, shared selection menu sheet, and existing bulk callbacks. Playlist removal adds one DAO query + repository + ViewModel method and optional menu actions.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 Expressive, Room, LazyListState/nestedScroll, MotionScheme animations, JUnit 4 unit tests.

**Spec:** `docs/superpowers/specs/2026-12-27-collection-detail-header-and-selection-design.md`

## Global Constraints

- Only `feat/list-selection`; never commit directly to `main`; never merge/rebase into `main`; conventional commits, one logical change each.
- Use Material 3 Expressive/tokens only; no literal colors outside theme components; UI text in `app/src/main/res/values/strings.xml`.
- Nothing snaps/jumps; use `MaterialTheme.motionScheme` effects/spatial specs for animation and `rememberAnimatedShape` where shapes morph. Reuse `selectionHighlight`.
- Capped Gradle prefix for every build/check:
  `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" <tasks>`
- Phone testing: use connected physical phone `e3824904` if present; do not start an emulator while it is attached.
- Phase 1 (Tasks 1–4) must be built and device-tested completely before starting Phase 2 (Task 5+).

## Review Focus

1. **Non-scrollable details:** short Album/Genre/Playlist/Artist tabs and empty playlists must stay expanded; nested scroll must not consume drag or show the collapsed header when the list cannot scroll.
2. **Collapse reversibility/morph:** scroll up and down repeatedly and mid-fling; title/info morph must have no duplicate text, jump, or clipped target; Back and Artist tabs remain usable during transition; Artist tab switch does not leave a non-scrollable tab collapsed.
3. **Mini-player and selection lifecycle:** detail selection must hide/show the mini-player through `onSelectionActiveChange` without main-tab selection overriding it; Back clears selection before navigation; tab/detail change clears selection; sort/retain keys do not orphan selected rows.
4. **Playlist remove isolation:** removing songs from one app playlist must not delete device songs or change other playlists; device playlists and empty playlists show no remove action; single-song and bulk remove both close/clear correctly.
5. **Selection action rules:** Artist Albums selection uses album rules (Delete only exactly one album); song detail Delete always enabled; play next/queue/playlist/share use ordered, deduplicated selected songs; selected rows animate border/tint/number and hide their menus.

---

### Task 1: Extract shared morph layout and header curve helpers

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/components/MorphingLayout.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/components/HeaderCurve.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`

**Interfaces:**
- Produces: `internal fun lerpRect(start: Rect, stop: Rect, fraction: Float): Rect`
- Produces: `internal fun Modifier.animatedBounds(rootWidth: Int, rootHeight: Int, rect: () -> Rect): Modifier`
- Produces: `internal fun headerCurvePath(size: Size, radius: Float): Path`
- Produces: `internal fun Modifier.headerCurveBackground(color: Color, alpha: () -> Float = { 1f }): Modifier`

- [ ] **Step 1: Move morph helpers**

Move `lerpRect` and `animatedBounds` from `PlayerOverlay.kt` verbatim into `ui/components/MorphingLayout.kt` as `internal`; import them in `PlayerOverlay.kt` and delete the private copies.

- [ ] **Step 2: Extract header curve path**

Move the `HeaderCurveRadius` cubic path from `LibraryHeader`'s `drawBehind` into `headerCurvePath(size, radius)` in `HeaderCurve.kt` (`radius` is passed in px), and add `headerCurveBackground(color, alpha)` using `drawBehind { drawPath(headerCurvePath(size, radius), color.copy(alpha = alpha().coerceIn(0f, 1f))) }`. Replace the inline path in `LibraryHeader` with `headerCurveBackground(headerColor)`.

- [ ] **Step 3: Compile**

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/components/MorphingLayout.kt app/src/main/java/com/xucenh/harmona/ui/components/HeaderCurve.kt app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt
git commit -m "refactor(ui): share morph layout and header curve helpers"
```

---

### Task 2: Build detail scaffold with Album and Genre layouts

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailHeader.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Produces:
```kotlin
@Composable
internal fun CollectionDetailScaffold(
    title: String,
    subtitle: String,
    imageSong: Song?,
    onPlay: () -> Unit,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
    activeListState: () -> LazyListState,
    modifier: Modifier = Modifier,
    tabs: (@Composable () -> Unit)? = null,
    resetCollapseKey: Any? = null,
    content: @Composable () -> Unit,
)
```
- Produces:
```kotlin
@Composable
internal fun DetailActionRow(
    onShuffle: () -> Unit,
    sort: LibrarySort,
    onSortSelected: (SortField) -> Unit,
    modifier: Modifier = Modifier,
    center: (@Composable () -> Unit)? = null,
)
```
- Produces: `@Composable internal fun rememberDetailSort(): MutableState<LibrarySort>`
- Produces: `@Composable internal fun DetailAddSongsPill(onClick: () -> Unit, modifier: Modifier = Modifier)`
- Constants: `DetailPlayButtonSize = 66.7.dp`, `DetailPlayIconSize = 32.dp`; Play uses Cookie9Sided/Cookie12Sided, tertiary/onTertiary.
- `AlbumDetail`/`GenreDetail` keep their current parameters and local sort state (Title ascending default, not persisted).

- [ ] **Step 1: Implement `CollectionDetailHeader.kt`**

Build the pinned scaffold described in the spec:
- `Column` inside root `Box` with header `Layout`, `Spacer(RowTopGap)`, `actions()`, then `Box(Modifier.weight(1f)) { content() }`.
- Header `Layout` measures expanded block (top image height = full width when `imageSong != null`, title/info, centered Play), collapsed block (status-bar padding + toolbar row reserving Back width + title/info), and optional tabs slot placed at `headerHeight - tabsHeight` so tabs stay visible and move up.
- Header height = `lerp(expandedHeight, collapsedHeight, progress)`; expanded layers fade with `1-progress`, collapsed header background fades in with `progress` using `headerCurveBackground(surfaceContainer, { progress })` and `HeaderCurveRadius = 32.dp`.
- Apply `nestedScroll` on root: consume upward drag to increase progress before list scroll only when `activeListState().layoutInfo.maxScrollOffset > 0 || progress > 0f`; consume downward drag only when `!activeListState().canScrollBackward` and `progress > 0f`; never consume when the active list cannot scroll. Update collapse range from measured expanded/collapsed heights; no snap.
- On `resetCollapseKey` changes, animate progress back to `0f` using `motionScheme.defaultSpatialSpec()`.
- Track expanded/collapsed title + subtitle bounds with `onGloballyPositioned` in root coordinates; while `0 < progress < 1` draw overlay `Text`s with `Modifier.animatedBounds(rootWidth, rootHeight) { lerpRect(expanded, collapsed, progress) }` and `ui.text.lerp` styles; hide real expanded text at progress > 0 and real collapsed text at progress < 1 so no duplicate. Endpoint styles: expanded title `headlineSmallEmphasized`, expanded subtitle `bodyMedium` onSurfaceVariant, collapsed title `titleLargeEmphasized`, collapsed subtitle `bodyMedium` onSurfaceVariant.
- Back button is a fixed `FilledTonalIconButton` at `TopStart` with `statusBarsPadding().padding(12.dp)`, `onClick = onBack`.
- Expanded Play: `FilledTonalIconButton` size `DetailPlayButtonSize`, icon `DetailPlayIconSize`, Cookie9Sided/Cookie12Sided, tertiary colors, centered below title/info; fades/collapses with progress.
- `DetailActionRow`: `Box(fillMaxWidth().padding(horizontal = RowSidePadding))` with `ShufflePill` at `CenterStart`, optional `center` at `Center`, `SortMenuButton` at `CenterEnd`. Make `ShufflePill`, `SortPill`, `SortMenuButton`, `RowSidePadding`, `RowTopGap`, `HeaderCurveRadius` `internal` in `LibraryScreen.kt` for reuse. `DetailAddSongsPill` uses `FilledTonalButton` with `+` icon 18dp, 6dp gap, `playlist_add_songs`, `PaddingValues(horizontal = 14.dp, vertical = 8.dp)`.
- `rememberDetailSort` uses `rememberSaveable` with a `listSaver` saving field ordinal + ascending to keep local, non-DB sort state.

- [ ] **Step 2: Add Album/Genre screens and strings**

In `CollectionDetailScreens.kt` define `AlbumDetail` and `GenreDetail`:
- `AlbumDetail` uses `CollectionDetailScaffold` with `imageSong = album.songs.first()`, `title = album.name`, subtitle `stringResource(R.string.collection_artist_and_songs, artistLabel, collectionSongCount(album.songCount))` (new string `%1$s • %2$s`), `artistLabel = album.artists.singleOrNull() ?: stringResource(R.string.various_artists)`. Local sort applied via `album.songs.sortFor(sort)`; queue/click/menu callbacks use sorted list. `SongRow(showArtwork = false)` for album songs.
- `GenreDetail` uses no artwork, `subtitle = collectionSongCount(genre.songCount)`, local sort via `sortFor`, `SongRow` with artwork.
- Remove old `AlbumDetail`/`GenreDetail` from `LibraryScreen.kt`; update calls. Make `AlbumRow`, `collectionSongCount` `internal` in `LibraryScreen.kt`.

- [ ] **Step 3: Compile**

Run the capped `:app:assembleDebug` command.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailHeader.kt app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt app/src/main/res/values/strings.xml
git commit -m "feat(library): add collapsing detail scaffold for album and genre"
```

---

### Task 3: Move Artist and Playlist detail onto the scaffold

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`

**Interfaces:**
- `ArtistDetail` keeps its current parameters and uses `CollectionDetailScaffold(tabs = { ArtistTabs(pagerState) }, activeListState = { listStates[pagerState.currentPage] }, resetCollapseKey = pagerState.currentPage, content = { HorizontalPager(...) })`.
- `PlaylistDetail` keeps its current parameters and uses `CollectionDetailScaffold(imageSong = null, actions = { DetailActionRow(onShuffle, sort, onSortSelected, center = onAddSongs?.let { add -> { DetailAddSongsPill(add) } }) })`.
- Local sort: Artist songs `sortFor`; Artist albums `sortedFor` mapping Title/Album→album name, Artist→artists joined, NewlyAdded→newestAddedSeconds. Playlist songs filtered from `songs` then `sortFor`.

- [ ] **Step 1: Move ArtistDetail and ArtistTabs**

Move `ArtistTab`, `ArtistDetail`, `ArtistTabs`, and their pager/list logic into `CollectionDetailScreens.kt`; delete the old translated overlay header (`headerOffset`, `headerHeightPx`, Column/graphicsLayer/background wrapper). Keep local `pagerState` and list states. Apply local sort to both tabs; `ArtistTabs` is passed once through `tabs`.

- [ ] **Step 2: Move PlaylistDetail**

Move `PlaylistDetail` into `CollectionDetailScreens.kt`; preserve playlist song filtering, empty/device message, and device behavior. Remove the old `playlist-add-songs` list item; put `+ Add songs` in the pinned action row center (null for device). Sort playlist songs with `sortFor` and pass sorted list to rows/callbacks.

- [ ] **Step 3: Delete obsolete hero code**

Delete `CollectionHero` and `HeroTextRow` from `LibraryScreen.kt` and any now-unused imports/constants; verify with `rg "CollectionHero|HeroTextRow|playlist-add-songs" app/src/main` returns no matches.

- [ ] **Step 4: Compile and run unit tests**

Run capped `:app:assembleDebug :app:testDebugUnitTest`.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt
git commit -m "feat(library): redesign artist and playlist detail headers"
```

---

### Task 4: Phase 1 complete checks and device verification gate

**Files:** none (verification only; no Phase 2 edits until this passes).

- [ ] **Step 1: Static checks**

Run capped `:app:assembleRelease :app:lintDebug`.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 2: Install and verify on connected phone**

Run `adb devices`; if `e3824904` is in `device` state:
`adb -s e3824904 install -r app/build/outputs/apk/release/app-release.apk`, launch `com.xucenh.harmona/.MainActivity`, and verify via screenshots/UI dump:
- Album/Artist/Genre/Playlist top sections match Option B; Play centered cookie/tinted, 15% larger; album `artist • count`; artist info; Playlist `+ Add songs` centered between Shuffle and Sort; device playlist omits `+ Add songs`.
- Sort sheet changes order/direction in all detail views; reopening detail resets sort and does not write DB.
- Scrollable Album/Artist/Genre/Playlist collapse: image fades, title/info morph to beside Back, Artist tabs move into header, curved `surfaceContainer` header appears with Library-positioned action row; scrolling back expands; no duplicate text.
- Short/non-scrollable detail (e.g. 1-song album/playlist) stays expanded, does not consume drag, no collapsed header.
- Back works in expanded/collapsed states; no crashes/logcat errors.
If no phone is attached, report that device verification is blocked and do not start Phase 2 until it is available or the human says to continue.

- [ ] **Step 3: Commit any Phase 1 fixes (if found) before Phase 2**

Each fix gets its own conventional commit; do not batch fixes with Phase 2 code.

---

### Task 5: Add playlist song removal persistence

**Files:**
- Modify: `app/src/test/java/com/xucenh/harmona/data/PlaylistRepositoryTest.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/LikedSongsDatabase.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/PlaylistRepository.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`

**Interfaces:**
- Produces DAO: `@Query("DELETE FROM playlist_songs WHERE playlist_id = :playlistId AND song_id IN (:songIds)") suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>)`
- Produces repository: `suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>)`
- Produces ViewModel: `fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>)`

- [ ] **Step 1: Write failing repository test**

In `PlaylistRepositoryTest.kt` add fake DAO `removeSongsFromPlaylist` implementing filtered delete on `playlistSongs` for that playlist and id set. Add:
`@Test fun removingSongsFromPlaylistOnlyRemovesFromThatPlaylist()` — create two playlists, add `42L, 7L` to first and `42L` to second; call `repository.removeSongsFromPlaylist(first, listOf(42L, 7L, 99L, 42L))`; assert first has no songs and second still has `42L`.

- [ ] **Step 2: Run test to verify it fails**

Run capped `:app:testDebugUnitTest --tests '*PlaylistRepositoryTest'`.
Expected: FAIL with unresolved `removeSongsFromPlaylist`.

- [ ] **Step 3: Implement DAO/repository/ViewModel**

Add DAO query; repository deduplicates ids and no-ops when empty, then delegates to DAO; ViewModel launches `viewModelScope.launch { playlistRepository.removeSongsFromPlaylist(playlistId, songIds) }`.

- [ ] **Step 4: Run test to verify pass**

Run capped `:app:testDebugUnitTest --tests '*PlaylistRepositoryTest'`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/test/java/com/xucenh/harmona/data/PlaylistRepositoryTest.kt app/src/main/java/com/xucenh/harmona/data/LikedSongsDatabase.kt app/src/main/java/com/xucenh/harmona/data/PlaylistRepository.kt app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt
git commit -m "feat(playlists): remove selected songs from app playlists"
```

---

### Task 6: Share selection state/menu actions and add menu remove action

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibrarySelection.kt`
- Modify: `app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/library/SelectionMenuActions.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Move `private class SelectionState` to `internal class SelectionState` in `LibrarySelection.kt`.
- Add `internal fun resolveSelectedSongs(keys: List<String>, songsByKey: Map<String, Song>): List<Song>` preserving key order and deduping by song id.
- Add:
  - `internal data class SelectionDelete` (existing `Songs`/`Playlists` variants)
  - `internal data class SelectionMenuData(...)` (existing fields)
  - `internal fun buildSongSelectionMenuData(songs: List<Song>): SelectionMenuData`
  - `internal fun buildAlbumSelectionMenuData(albums: List<AlbumCollection>): SelectionMenuData`
  - `internal fun selectionMenuTitle(kind: SelectionKind, count: Int): String`
  - `internal fun buildSelectionMenuData(...)` moved from LibraryScreen (uses the new song/album builders where applicable)
  - `internal fun SelectionActionMenuSheet(..., onRemoveFromPlaylist: (() -> Unit)? = null)`
- `SongMenuDrawer`, `SongMenuSheetContent`, `SongMenuContent` gain `onRemoveFromPlaylist: (() -> Unit)? = null`; when non-null show a new full-width `SongMenuActionButton` with `Icons.Rounded.PlaylistRemove`, label `action_remove_from_playlist`, `tertiaryContainer`/`onTertiaryContainer`. `SongMenuSheetContent` adds vertical scroll so the extra row is reachable.
- `SelectionMenuSheet`/`SelectionMenuContent` gain `onRemoveFromPlaylist: (() -> Unit)? = null`; final action row renders Delete and/or Remove from playlist side by side (Remove uses PlaylistRemove icon + `action_remove_from_playlist`, enabled = `songActionsEnabled`). `SelectionActionMenuSheet` wraps `onRemoveFromPlaylist` to call `onDone()` before the callback.
- Strings: `action_remove_songs` = `Remove songs`, `action_remove_from_playlist` = `Remove from playlist`.

- [ ] **Step 1: Write failing helper tests**

In `LibrarySelectionTest` add:
- `resolveSelectedSongsPreservesKeyOrderAndDedupes` with duplicate song keys/map order;
- `albumSelectionMenuDeleteOnlyForSingleAlbum` using `buildAlbumSelectionMenuData`: one album → delete present; two albums → delete null, songs deduped in album selection order.
Run capped `:app:testDebugUnitTest --tests '*LibrarySelectionTest'`; expected FAIL unresolved.

- [ ] **Step 2: Implement move/extract and menu params**

Move code out of `LibraryScreen.kt` into `SelectionMenuActions.kt`; keep all existing Library behavior/tests green. Make `SelectionActionBar`, `SelectionPillPadding`, `SelectionActionMenuSheet` call sites still compile. Update `LibraryScreen.kt` imports/references.

- [ ] **Step 3: Run tests**

Run capped `:app:testDebugUnitTest --tests '*LibrarySelectionTest' --tests '*PlaylistRepositoryTest'`.
Expected: PASS.

- [ ] **Step 4: Compile with menu changes**

Run capped `:app:assembleDebug`.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/library/LibrarySelection.kt app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt app/src/main/java/com/xucenh/harmona/ui/library/SelectionMenuActions.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt app/src/main/res/values/strings.xml
git commit -m "refactor(library): share selection menus and add playlist removal actions"
```

---

### Task 7: Add detail selection for Album, Genre, and Artist

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailHeader.kt` (only if shared action-bar helpers needed)
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongRow.kt`? (no; existing selection API already supports this)
- Modify: `app/src/main/res/values/strings.xml` only if a new label is needed (no new strings expected).

**Interfaces:**
- Detail screens change to consume one shared callback bundle:
```kotlin
internal data class CollectionDetailActions(
    val onSongClick: (List<Song>, Int) -> Unit,
    val onSongMenuClick: (List<Song>, Int, Playlist?) -> Unit,
    val onShufflePlay: (List<Song>) -> Unit,
    val onAddToQueue: (List<Song>) -> Unit,
    val onPlayNext: (List<Song>) -> Unit,
    val onAddToPlaylist: (List<Song>) -> Unit,
    val onShareSongs: (List<Song>) -> Unit,
    val onDeleteSongs: (List<Song>) -> Unit,
    val onRemoveSongsFromPlaylist: (Long, List<Long>) -> Unit,
    val onSelectionActiveChange: (Boolean) -> Unit,
)
```
- `LibraryScreen` gains `onRemoveSongsFromPlaylist: (Long, List<Long>) -> Unit`; `LibraryScreen.onSongMenuClick` signature becomes `(List<Song>, Int, Playlist?) -> Unit`; `LibraryContent` adapts main-tab callbacks with `playlist = null`.
- `HarmonaApp` passes `onRemoveSongsFromPlaylist = viewModel::removeSongsFromPlaylist`, updates its `onSongMenuClick` lambda to accept the playlist context, and adds `val playlist: Playlist? = null` to `SongMenuTarget` (recording the context now; single-menu removal wiring remains Task 8).
- Interface: `SelectionActionBar` becomes `internal` so detail screens can reuse it.

- [ ] **Step 1: Refactor detail signatures/wiring**

Move the shared callback bundle into `CollectionDetailScreens.kt`; update `LibraryScreen` detail call sites using a local `detailActions` object. Change `LibraryScreen`/`LibraryContent` menu callback to carry optional playlist; update `HarmonaApp` call site only enough to compile (full remove wiring is Task 8).

- [ ] **Step 2: Add selection to Album and Genre songs**

Each screen owns `val selection = remember { SelectionState() }`, `var selectionMenu by remember { mutableStateOf<SelectionMenuData?>(null) }`; `clearSelection` clears both. `LaunchedEffect(selection.isActive) { actions.onSelectionActiveChange(selection.isActive) }` and `DisposableEffect(Unit) { onDispose { actions.onSelectionActiveChange(false) } }`. Add detail `BackHandler(enabled = selection.isActive) { clearSelection() }`. Pass `SongRow` `selectionNumber`, `selectionMode`, `onLongClick`; row click toggles if active else calls `actions.onSongClick(sortedSongs, index)`. Header `actions` slot renders `AnimatedContent(selection.isActive)` between `DetailActionRow(...)` and `SelectionActionBar(selectedCount = selection.count, onSelectAll = { selection.selectAll(displayedSongKeys) }, onDeselectAll = clearSelection, onMenuClick = { selectionMenu = buildSongSelectionMenuData(resolveSelectedSongs(selection.selectedKeys(), songsByKey)) })`. Play click when selecting clears selection then plays collection.
Show `SelectionActionMenuSheet` when `selectionMenu != null` with `selectionMenuTitle`, existing bulk callbacks, `onDone = clearSelection`.

- [ ] **Step 3: Add selection to Artist Songs and Albums tabs**

Share one `SelectionState` in `ArtistDetail`; clear it and the menu when `pagerState.currentPage` changes (after initial? use `LaunchedEffect(pagerState.currentPage) { clearSelection() }`). `Songs` tab: same `SongRow` selection and `buildSongSelectionMenuData(resolveSelectedSongs(keys, songsByKey))`, keys from sorted songs. `Albums` tab: `AlbumRow` selection state; keys `albums.map(::albumSelectionKey)`; selected albums resolved via `keys.mapNotNull(albumsBySelectionKey::get)`; menu `buildAlbumSelectionMenuData(selectedAlbums)`. Select All selects current tab's displayed keys; sort retains selection keys; header uses `SelectionActionBar` for either tab. Row click toggles if active else normal album/song action. `onSelectionActiveChange` reporting same as other detail screens.

- [ ] **Step 4: Combine selection state and Back/mini-player in LibraryContent**

In `LibraryContent` add `var detailSelectionActive by remember { mutableStateOf(false) }`; reset false when destination changes (`LaunchedEffect(destination)`); `val anySelectionActive = selection.isActive || detailSelectionActive`; `LaunchedEffect(anySelectionActive) { onSelectionActiveChange(anySelectionActive) }`; main detail-clear remains. Outer destination `BackHandler(enabled = destination != null && !detailSelectionActive)` navigates; detail screens' own `BackHandler` clears first. Ensure detail screens' `onSelectionActiveChange` sets the local flag rather than calling the outer callback directly.

- [ ] **Step 5: Compile/tests**

Run capped `:app:assembleDebug :app:testDebugUnitTest`.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailHeader.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt
git commit -m "feat(library): add selection to album, artist, and genre details"
```
(Add only files actually touched; do not include unstaged Task 8 edits.)

---

### Task 8: Add playlist detail selection/removal, app wiring, docs, and final verification

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt` (verify Task 6 params already present)
- Modify: `README.md`

**Interfaces:**
- New `PlaylistSelectionActionBar` in `CollectionDetailScreens.kt`:
```kotlin
@Composable
internal fun PlaylistSelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onRemoveSongs: (() -> Unit)?,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
)
```
Left cluster `[All] [Deselect] [- Remove songs]` using compact `PaddingValues(horizontal = 10.dp, vertical = 8.dp)`, `spacedBy(6.dp)`, icon 16dp/label `labelLargeEmphasized`; right cluster count + pill menu button. `onRemoveSongs = null` omits the remove button (device playlist uses standard `SelectionActionBar`, so this is fallback).
- `SongMenuTarget.playlist` (added in Task 7) drives `SongMenuDrawer` `onRemoveFromPlaylist` only when `target.playlist?.isDevice == false`.
- `HarmonaApp` already passes `onRemoveSongsFromPlaylist` (from Task 7).

- [ ] **Step 1: Add playlist detail selection**

In `PlaylistDetail`: own `SelectionState` + `selectionMenu`; displayed list is sorted `playlistSongs`; keys `songSelectionKey`; `SongRow` selection params; click toggle vs normal. Header `actions` uses `AnimatedContent` between normal `DetailActionRow` (`Shuffle`, centered `+ Add songs` if app, `Sort`) and selection action bar:
  - app playlist: `PlaylistSelectionActionBar(..., onRemoveSongs = { actions.onRemoveSongsFromPlaylist(playlist.id, selectedIds); clearSelection() })`
  - device playlist: `SelectionActionBar(...)` (no remove)
`onSelectAll` selects displayed song keys. Selection menu built with `buildSongSelectionMenuData(selectedSongs)`; pass `onRemoveFromPlaylist = if (!playlist.isDevice) { { actions.onRemoveSongsFromPlaylist(playlist.id, selectedSongs.map { it.id }) } } else null` to `SelectionActionMenuSheet`. Pass `playlist` as third arg to `actions.onSongMenuClick(sortedSongs, index, playlist)` for single song menu context (both device and app; device gets no remove callback).

- [ ] **Step 2: Wire single menu and app callbacks**

- In `HarmonaApp`, ensure the detail menu callback stores the playlist context from Task 7 (main/search uses null). In `SongMenuDrawer` pass `onRemoveFromPlaylist = target.playlist?.takeIf { !it.isDevice }?.let { playlist -> { menuTarget = null; viewModel.removeSongsFromPlaylist(playlist.id, listOf(song.id)) } }`. Ensure deleting songs/playlists etc unchanged.

- [ ] **Step 3: README update**

Update README feature list/beta limitations to mention multi-select in Album/Artist/Genre/Playlist details, header collapse/sort, and Remove from playlist / Remove songs for app playlists (device playlists read-only). Keep existing library multi-select text intact/accurate.

- [ ] **Step 4: Unit tests and full static checks**

Run capped `:app:testDebugUnitTest` (all unit tests) and `:app:assembleDebug :app:lintDebug :app:assembleRelease`.
Expected: all `BUILD SUCCESSFUL`; targeted tests pass.

- [ ] **Step 5: Install release build and verify on phone `e3824904`**

Verify:
- Plan 1 checks from Task 4 still pass in the final build.
- Long-press selection works in Album, Artist Songs, Artist Albums, Genre, Playlist; selected row border/tint/number, hidden row menu, hidden visualizer; action row swaps to All/Deselect/count/menu (playlist app shows `- Remove songs`; device playlist read-only without remove); Back clears selection first; switching Artist tab/detail clears; mini-player slides down on entering selection and back up on exit.
- Selection menu shows Play, Shuffle, Add to queue, Play next, Playlist, Share, Delete; Album rules in Artist Albums (Delete only with one album); Play next/queue/playlist/share work from detail selection.
- Playlist app: single song menu shows Remove from playlist; selection menu shows Delete + Remove from playlist; `- Remove songs` removes selected songs, updates playlist count, clears selection, does not delete songs from device; removing from one playlist leaves same song in another; device playlist has no remove action; empty playlist has no selection remove.
- No crashes/logcat errors.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailHeader.kt app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt
git commit -m "feat(library): add playlist detail selection and removal"
git add README.md
git commit -m "docs: document detail selection and playlist removal"
```

---

## Phase ordering

Execute Tasks 1–4, confirm the Phase 1 device verification gate, then execute Tasks 5–8. Task 4 is the explicit boundary: do not start Task 5 while Phase 1 has unverified failures.
