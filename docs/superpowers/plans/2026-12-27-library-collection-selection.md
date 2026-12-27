# Library Collection Selection Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Extend multi-select from Songs/Favorite to Albums, Artists, Genre, and Playlists with shared visuals, full bulk actions including Play next, and rule-based deletion.

**Architecture:** Pure helpers in `LibrarySelection.kt` own row keys, ordered flattening, and delete-availability rules. `LibraryScreen` keeps one ordered `SelectionState` per view, resolves selected keys to songs, and renders collection rows through a shared animated shell. `HarmonaViewModel` gains ordered bulk queue/play-next operations and playlist deletion; `HarmonaApp` wires callbacks and a confirmation dialog.

**Tech Stack:** Kotlin 2.2, Jetpack Compose Material 3 Expressive, Coroutines, Room; no new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-27-library-collection-selection-design.md`

## Global Constraints

- Use Material 3 components and `MaterialTheme` tokens; no literal colors/shapes.
- All show/hide, selection, border/tint, trailing-slot, header-action, and mini-player transitions animate in both directions with the theme motion scheme; no snapping or layout jumps.
- UI strings live in `app/src/main/res/values/strings.xml`.
- Device MediaStore playlists stay read-only; only app playlists can be deleted.
- Cap every Gradle invocation at half the cores (max 4 workers) and run with `nice -n 10`; one Gradle invocation at a time:
  `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4`
- No new dependencies, permissions, or Room schema version bump.

## Review Focus

- Empty or missing-song playlists: song actions must be disabled, Delete remains available for app playlists, and selected device playlists never delete anything.
- Single vs multi album/artist Delete: Delete disappears as soon as a second item is selected and returns when reduced back to one; menu snapshots reflect the selection at open time.
- Selection order: play-next and add-to-queue follow tap order, and overlapping selected playlists do not duplicate a song.
- Collection row width: song-count slot and selection-number slot share a fixed width so entering selection mode or selecting rows never shifts text.
- Device playlist key collision: local and device playlist with the same numeric id must select independently and delete only the local row.

## File Map

- Create `app/src/main/java/com/xucenh/harmona/ui/library/LibrarySelection.kt` — pure keys, flattening, delete rules.
- Create `app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt` — helper unit tests.
- Create `app/src/main/java/com/xucenh/harmona/ui/library/DeletePlaylistsDialog.kt` — app-playlist delete confirmation.
- Modify `app/src/main/java/com/xucenh/harmona/data/LikedSongsDatabase.kt` — playlist/member delete queries.
- Modify `app/src/main/java/com/xucenh/harmona/data/PlaylistRepository.kt` — delete playlists transactionally.
- Modify `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt` — ordered bulk queue/play-next, delete playlists.
- Modify `app/src/main/java/com/xucenh/harmona/ui/library/SongRow.kt` — shared `selectionHighlight`.
- Modify `app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt` — configurable selection action sheet.
- Modify `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt` — generic selection, collection row shell, menu data, callbacks.
- Modify `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt` — action/dialog wiring.
- Modify `app/src/main/res/values/strings.xml` — selection and delete-playlist text.
- Modify `app/src/test/java/com/xucenh/harmona/data/PlaylistRepositoryTest.kt` — deletion test + fake DAO methods.
- Modify `README.md` — multi-select feature and playlist delete limitation.

---

### Task 1: Pure selection helpers

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/library/LibrarySelection.kt`
- Create: `app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt` (remove moved `detailKey` extensions; use the new internal ones)

**Interfaces:**
- Produces:
  - `internal enum class SelectionKind { Songs, Albums, Artists, Genres, Playlists }`
  - `internal enum class SelectionDeleteAvailability { Hidden, Enabled, Disabled }`
  - `internal fun selectionDeleteAvailability(kind: SelectionKind, itemCount: Int, editablePlaylistCount: Int): SelectionDeleteAvailability`
  - `internal fun songSelectionKey(songId: Long): String`
  - `internal fun AlbumCollection.detailKey(): String`, `internal fun ArtistCollection.detailKey(): String`, `internal fun GenreCollection.detailKey(): String`
  - `internal fun albumSelectionKey(album: AlbumCollection): String`, `artistSelectionKey`, `genreSelectionKey`, `playlistSelectionKey`
  - `internal fun <T> List<T>.distinctByKey(key: (T) -> Any?): List<T>`
  - `internal fun <T> playlistItemsForSelection(playlists: List<Playlist>, itemsById: Map<Long, T>): List<T>`

- [ ] **Step 1: Write failing `LibrarySelectionTest`**

Tests:
- `keysUseStablePrefixesAndDistinguishLocalFromDevicePlaylists` — `songSelectionKey(7) == "song:7"`; `albumSelectionKey(AlbumCollection(5, "A", emptyList(), emptyList())) == "album:id:5"`; name-fallback album key uses lowercase name; `playlistSelectionKey(Playlist(7, "L", 0)) != playlistSelectionKey(Playlist(7, "D", 0, isDevice = true))`.
- `distinctByKeyKeepsFirstOccurrenceOrder` — `listOf("a", "b", "c", "a").distinctByKey { it } == listOf("a", "b", "c")`.
- `playlistItemsPreserveSelectedThenSavedOrderAndSkipMissing` — two playlists song ids `[11, 12]` and `[12, 13, 99]`, map `{11: "a", 12: "b", 13: "c"}` → `listOf("a", "b", "c")`.
- `deleteRulesMatchSelectionKind` — assert:
  - `Songs, 3, 0` → `Enabled`
  - `Albums, 1, 0` → `Enabled`; `Albums, 2, 0` → `Hidden`
  - `Artists, 1, 0` → `Enabled`; `Artists, 2, 0` → `Hidden`
  - `Genres, 1, 0` → `Hidden`
  - `Playlists, 1, 0` → `Disabled`; `Playlists, 2, 1` → `Enabled`

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest --tests '*LibrarySelectionTest'`
Expected: FAIL to compile because `LibrarySelection.kt` helpers do not exist.

- [ ] **Step 2: Implement `LibrarySelection.kt` and update `detailKey` references**

Move the three current private `detailKey()` extensions out of `LibraryScreen.kt` into `LibrarySelection.kt` as `internal`. Add the key builders, `selectionDeleteAvailability` (`Songs` → Enabled; `Albums`/`Artists` → Enabled only at `itemCount == 1`, else Hidden; `Genres` → Hidden; `Playlists` → Enabled when `editablePlaylistCount > 0`, else Disabled), `distinctByKey` (LinkedHashSet of keys), and `playlistItemsForSelection` (order-preserving seen-id filter over playlist song ids, then map lookup).

- [ ] **Step 3: Run helper tests**

Run the same filtered `:app:testDebugUnitTest --tests '*LibrarySelectionTest'` command.
Expected: PASS.

- [ ] **Step 4: Commit**

Commit as `feat(library): add selection helper model`.

---

### Task 2: App playlist deletion persistence

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/data/LikedSongsDatabase.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/PlaylistRepository.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`
- Test: `app/src/test/java/com/xucenh/harmona/data/PlaylistRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `PlaylistDao.deletePlaylistSongs(playlistIds: List<Long>)`
  - `PlaylistDao.deletePlaylists(playlistIds: List<Long>)`
  - `PlaylistRepository.deletePlaylists(playlistIds: List<Long>)`
  - `HarmonaViewModel.deletePlaylists(playlists: List<Playlist>)`

- [ ] **Step 1: Write failing repository test**

Add `deletingPlaylistsRemovesPlaylistAndItsSongs` to `PlaylistRepositoryTest`: create "Road Trip" and "Chill", add `[42, 7]` to Road Trip and `[42]` to Chill, call `repository.deletePlaylists(listOf(roadTrip))`, then assert remaining playlists are `[Chill]` with songIds `[42]` and total member rows exclude Road Trip's ids.

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest --tests '*PlaylistRepositoryTest'`
Expected: FAIL to compile (`deletePlaylists` and fake DAO overrides missing).

- [ ] **Step 2: Add DAO queries and repository method**

In `PlaylistDao` add `@Query("DELETE FROM playlist_songs WHERE playlist_id IN (:playlistIds)") suspend fun deletePlaylistSongs(playlistIds: List<Long>)` and `@Query("DELETE FROM playlists WHERE id IN (:playlistIds)") suspend fun deletePlaylists(playlistIds: List<Long>)`. In `PlaylistRepository.deletePlaylists`, distinct ids, guard empty, delete member rows first then playlist rows. In `HarmonaViewModel.deletePlaylists`, filter `!it.isDevice`, distinct ids, guard empty, launch `playlistRepository.deletePlaylists(ids)`. Add both overrides to `FakePlaylistDao` filtering its flow lists.

- [ ] **Step 3: Run repository tests**

Run the same filtered `:app:testDebugUnitTest --tests '*PlaylistRepositoryTest'` command.
Expected: PASS.

- [ ] **Step 4: Commit**

Commit as `feat(playlists): support deleting app playlists`.

---

### Task 3: Ordered bulk queue and play-next

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`

**Interfaces:**
- Produces: `HarmonaViewModel.addToQueue(songs: List<Song>)` and `HarmonaViewModel.playNext(songs: List<Song>)`, retaining single-song overloads `addToQueue(song: Song)` / `playNext(song: Song)`.

- [ ] **Step 1: Generalize queue/play-next methods**

Replace single-song implementations with list versions: empty list returns; controller null appends the ordered list to `pendingAddedSongs` / `pendingPlayNextSongs`; otherwise call list `*Now` helpers. `addToQueueNow` appends each item in order and prepares once if the queue was empty. `playNextNow` starts at `currentIndex + 1` (or 0 when empty), inserts each song at incrementing indices so list order is preserved, and prepares once if empty. Keep single-song methods as `= addToQueue(listOf(song))` / `= playNext(listOf(song))`. In `attachController`, flush `pendingAddedSongs` and `pendingPlayNextSongs` by calling the list helpers once each (not per-item loops).

- [ ] **Step 2: Run unit tests/compile**

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL (bulk ordering is device-verified in Task 6).

- [ ] **Step 3: Commit**

Commit as `feat(playback): preserve order for bulk queue and play next`.

---

### Task 4: Shared selection highlight and selection action sheet

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongRow.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Produces:
  - `@Composable internal fun Modifier.selectionHighlight(isSelected: Boolean, shape: Shape): Modifier`
  - `SelectionMenuSheet(title: String, onDismissRequest, onPlay, onShuffle, onAddToQueue, onPlayNext, onAddToPlaylist, onShare, onDelete: (() -> Unit)?, deleteEnabled: Boolean, songActionsEnabled: Boolean, modifier)`
  - `LibraryScreen(..., onPlayNext: (List<Song>) -> Unit)` and matching `LibraryContent` parameter.
- Consumes: `HarmonaViewModel.playNext(songs)` / `addToQueue(songs)` from Task 3.

- [ ] **Step 1: Extract shared animated highlight**

Move `animateFloatAsState` selection tint/border into `SongRow.kt` as `Modifier.selectionHighlight` with constants `SelectionBorderWidth = 2.dp`, `SelectionTintAlpha = 0.16f`; update `SongRow` to call it with `rowAnimation.shape`.

- [ ] **Step 2: Update selection menu sheet**

Change `SelectionMenuSheet`/`SelectionMenuContent` to accept `title` and the callbacks above. Layout: row 1 Play + Shuffle; row 2 Add to queue (weight 1.4) + Play next (SkipNext); row 3 Playlist + Share; optional full-width Delete row when `onDelete != null`. Add `enabled: Boolean = true` to `SongMenuActionButton` and wire `songActionsEnabled` to all non-delete buttons and `deleteEnabled` to Delete.

- [ ] **Step 3: Wire existing song selection to new sheet**

Add `onPlayNext` to `LibraryScreen`/`LibraryContent`; in the current song selection sheet pass title `pluralStringResource(R.plurals.selection_songs_selected, songs.size, songs.size)`, `songActionsEnabled = songs.isNotEmpty()`, `onPlayNext = { clearSelection(); onPlayNext(songs) }`, and always-present Delete. In `HarmonaApp`, pass `onPlayNext = { songs -> viewModel.playNext(songs) }` and change add-to-queue to `{ songs -> viewModel.addToQueue(songs) }`.

- [ ] **Step 4: Add selection strings**

Add `action_select_item` ("Select") and plurals `selection_albums_selected`, `selection_artists_selected`, `selection_genres_selected`, `selection_playlists_selected` alongside existing songs plural.

- [ ] **Step 5: Build/test/lint**

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest :app:lintDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

Commit as `feat(library): add play next and configurable selection sheet`.

---

### Task 5: Multi-select for Albums, Artists, Genre, and Playlists

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/library/DeletePlaylistsDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Produces:
  - `LibraryScreen(..., onDeletePlaylists: (List<Playlist>) -> Unit)`
  - `DeletePlaylistsDialog(playlists: List<Playlist>, onDismiss: () -> Unit, onConfirm: () -> Unit)`
- Consumes: Task 1 helpers, Task 2 `deletePlaylists`, Task 4 sheet/highlight.

- [ ] **Step 1: Generalize selection state and keys**

Replace `SongSelectionState` with private `SelectionState` storing `mutableStateListOf<String>()` with `toggle`, `selectAll(keys)`, `retain(validKeys)`, `clear`, `numberFor(key)`, `count`, `isActive`, `selectedKeys()`. Remember selection and menu state with `remember(selectedView)` so tab changes clear immediately. Compute `selectionKeys` per view from `songSelectionKey`, `albumSelectionKey`, `artistSelectionKey`, `genreSelectionKey`, `playlistSelectionKey`; retain valid keys when lists change; keep `selectionActive = selection.isActive` for every tab. Pass `selection.selectAll(selectionKeys)` to `LibraryHeader.onSelectAll`.

- [ ] **Step 2: Add shared collection row shell and selection visuals**

Create private `CollectionRowShell` with combined clickable (long-press toggles, long-click label `action_select_item`), base `surfaceContainerLow`, `Modifier.selectionHighlight`, and a fixed trailing box (64dp album, 48dp artist/genre/playlist) containing `AnimatedContent` with fade in/out between normal trailing content and number/empty. Refactor `AlbumRow` to pass its song count as normal trailing; `ArtistRow`/`GenreRow`/`PlaylistRow` pass no trailing. Add `selectionNumber`, `selectionMode`, `onLongClick` params with defaults so detail screens remain unchanged.

- [ ] **Step 3: Wire collection lists and selection menu data**

For Albums/Artists/Genre/Playlists top-level rows: long-press toggles the row key; click toggles when selection is active, otherwise opens detail. Define private `SelectionMenuData(kind: SelectionKind, itemCount: Int, songs: List<Song>, delete: SelectionDelete?, deleteEnabled: Boolean)` and `private sealed interface SelectionDelete { data class Songs(val songs: List<Song>); data class Playlists(val playlists: List<Playlist>) }`. On menu click build the snapshot:
- resolve selected keys in tap order; flatten albums/artists/genres' songs and playlists via `playlistItemsForSelection(selectedPlaylists, songsById)`; dedupe with `distinctByKey { it.id }`;
- for Songs/Favorite resolve selected keys in tap order and dedupe with `distinctByKey { it.id }`;
- delete availability from `selectionDeleteAvailability(kind, itemCount, editablePlaylistCount)`;
- delete payload: `SelectionDelete.Songs` of selected songs for Songs/Favorite, `SelectionDelete.Songs` of the single album/artist's songs when count is 1, null for Genre, and `SelectionDelete.Playlists` of non-device selected playlists for Playlists (non-null even when Disabled so Delete stays visible).
Render sheet title via new plurals per `SelectionKind`; disable song actions when resolved songs are empty; route Play/Shuffle/Add to queue/Play next/Playlist/Share to existing callbacks and Delete to `onDeleteSongs` or `onDeletePlaylists`. Clear selection before invoking each action.

- [ ] **Step 4: Add playlist delete dialog and wiring**

Add `delete_playlist_title`, `delete_playlist_message` (single name; songs won't be deleted), `delete_playlists_title`, `delete_playlists_message` strings. Create `DeletePlaylistsDialog` following `DeleteSongsDialog` styling (cancel + error Delete, app surface dialog pattern). In `HarmonaApp`, add `var deletePlaylists by remember { mutableStateOf<List<Playlist>?>(null) }`, pass `onDeletePlaylists = { deletePlaylists = it }`, and show dialog whose confirm calls `viewModel.deletePlaylists(playlists)`.

- [ ] **Step 5: Build/test/lint**

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest :app:lintDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

Commit as `feat(library): add multi-select for collection lists`.

---

### Task 6: Docs and device verification

**Files:**
- Modify: `README.md`

- [ ] **Step 1: Update README**

Add multi-select across all Library tabs and selection actions (including Play next and conditional Delete) to Features; update Known beta limitations to remove playlist delete from unsupported and keep device playlists read-only.

- [ ] **Step 2: Run full capped checks**

Run: `JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4; nice -n 10 ./gradlew --max-workers="$JOBS" :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Device verification**

Check `adb devices`; use connected physical phone (do not launch emulator while phone connected; ask before emulator if none). Install release APK and verify:
- Long-press in Albums, Artists, Genre, Playlists enters selection; border/tint animate, trailing slot crossfades to order number without row shift; header shows All/Deselect/count/menu; mini player slides down and back up on exit.
- Every tab menu shows Play beside Shuffle, Add to queue, Play next, Playlist, Share; Play next inserts selected songs in selection order after current track; Add to queue preserves order; Playlist picker receives flattened songs.
- Albums/Artists show Delete only with exactly one selected; two selected hides it; one selected again shows it. Genre never shows Delete.
- Playlists always show Delete; app playlist delete removes playlist without deleting songs; device-only selection shows Delete disabled; mixed deletes app playlist only.
- Empty playlist selection disables song actions but keeps Delete available; overriding playlists deduplicates songs.
- Songs/Favorite still work and now include Play next; Back/tab change/detail open clears selection; mini player animates both directions.

- [ ] **Step 4: Commit**

Commit as `docs: document library multi-select and playlist deletion`.
