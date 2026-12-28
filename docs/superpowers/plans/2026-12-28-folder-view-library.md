# Folder View Library Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Folders tab at the end of the Library that groups songs by their MediaStore directory and opens a folder detail screen.

**Architecture:** `Song` gains a normalized `folderPath` populated by version-gated MediaStore reads. `FolderCollection` groups songs by path, and the Library uses the existing collection row, selection, sort, detail scaffold, and pager patterns.

**Tech Stack:** Kotlin 2.2, Jetpack Compose Material 3 Expressive, MediaStore, JUnit 4; no new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-28-folder-view-library-design.md`

## Global Constraints

- Material 3 Expressive components and `MaterialTheme` tokens; existing motion scheme only, no snapping or custom durations.
- Android API 24 minimum: `RELATIVE_PATH` only on API 29+, legacy `DATA` parent below API 29; never project an unsupported column.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Work on `feat/folder-view-library`; one conventional commit per task; never merge to `main`.
- Do not spawn subagents.
- All Gradle runs use one capped command template, one invocation at a time:

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
systemd-run --user --scope \
  -p CPUQuota=300% -p CPUWeight=20 -p IOWeight=20 \
  -p MemoryHigh=3500M -p MemoryMax=4G \
  -- nice -n 15 ./gradlew --no-daemon --max-workers="$JOBS" <tasks>
```

Below, “Run Gradle: `<tasks>`” means this exact template with `<tasks>` substituted.

## Review Focus

- A library containing root songs, known folders, and unavailable paths must keep `""`, `"Music"`, and `null` as three distinct folders; covered by Task 1 normalization and Task 2 key tests.
- Legacy API data outside the external storage root or malformed `DATA` must still group under a stable path or fall back to unknown without crashing; covered by Task 1 legacy helper tests.
- Folder key collisions between `"unknown"`, `"root"`, and a real folder named `"root"` must not select the wrong row; covered by Task 2 key tests.
- The Folders tab must remain last after all enum mappings are added; covered by Task 3 `foldersTabIsLast`.
- Folder-level Delete must stay hidden while folder selection still resolves songs; covered by Task 2 menu/delete tests and Task 3 menu wiring test.

---

### Task 1: Folder path model and MediaStore extraction

**Files:**
- Create: `app/src/test/java/com/xucenh/harmona/data/FolderCollectionTest.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/Song.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/LibraryCollections.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/MusicLibrary.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SongMenuDrawer.kt` (preview `Song` constructor only)

**Interfaces:**
- Produces:
  - `Song.folderPath: String?` (`""` root, `null` unavailable)
  - `data class FolderCollection(val path: String?, val songs: List<Song>)` with `songCount: Int`, `newestAddedSeconds: Long`, `sortKey: String`
  - `fun List<Song>.toFolders(): List<FolderCollection>`
  - `internal fun normalizeFolderPath(relativePath: String?): String?`
  - `internal fun folderPathFromLegacyData(data: String?, storageRoot: String?): String?`

- [ ] **Step 1: Write failing `FolderCollectionTest`**

```kotlin
package com.xucenh.harmona.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderCollectionTest {
    @Test
    fun normalizeFolderPathTrimsCollapsesAndKeepsRootDistinctFromUnknown() {
        assertEquals("Music/Rock", normalizeFolderPath("/Music//Rock/"))
        assertEquals("Music/Rock", normalizeFolderPath("\\Music\\Rock\\"))
        assertEquals("", normalizeFolderPath("/"))
        assertEquals("", normalizeFolderPath(""))
        assertNull(normalizeFolderPath(null))
    }

    @Test
    fun legacyFolderPathUsesParentDirectoryRelativeToExternalStorage() {
        assertEquals(
            "Music/Rock",
            folderPathFromLegacyData("/storage/emulated/0/Music/Rock/song.mp3", "/storage/emulated/0/"),
        )
        assertEquals(
            "",
            folderPathFromLegacyData("/storage/emulated/0/song.mp3", "/storage/emulated/0"),
        )
        assertEquals(
            "mnt/media_rw/ABC/Music",
            folderPathFromLegacyData("/mnt/media_rw/ABC/Music/song.mp3", "/storage/emulated/0"),
        )
    }

    @Test
    fun legacyFolderPathRejectsMissingOrMalformedData() {
        assertNull(folderPathFromLegacyData(null, "/storage/emulated/0"))
        assertNull(folderPathFromLegacyData("song.mp3", "/storage/emulated/0"))
        assertNull(folderPathFromLegacyData("   ", "/storage/emulated/0"))
    }

    @Test
    fun folderSortKeyOrdersRootBeforeKnownPathsAndUnknownLast() {
        val root = FolderCollection("", emptyList())
        val known = FolderCollection("Music", emptyList())
        val unknown = FolderCollection(null, emptyList())
        assertTrue(root.sortKey < known.sortKey)
        assertTrue(known.sortKey < unknown.sortKey)
        assertEquals(0, root.songCount)
        assertEquals(0L, root.newestAddedSeconds)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run Gradle: `:app:testDebugUnitTest --tests '*FolderCollectionTest'`
Expected: FAIL to compile (`FolderCollection`, helpers, and `Song.folderPath` do not exist).

- [ ] **Step 3: Implement model, pure helpers, and MediaStore loading**

- `Song.kt`: add `val folderPath: String?` as the last constructor property.
- `LibraryCollections.kt`:
  - Add `FolderCollection` with `songCount`, `newestAddedSeconds`, and `sortKey = path ?: "\uFFFF"`.
  - Add `toFolders()` via `groupBy(Song::folderPath).map { (path, songs) -> FolderCollection(path, songs) }`.
  - `normalizeFolderPath`: return `null` for `null`; replace `'\\'` with `'/'`, split on `'/'`, drop empty segments, join with `'/'`.
  - `folderPathFromLegacyData`: return `null` for null/blank data or data with no `'/'`; take parent directory before the last `'/'`; trim trailing slashes; return `""` when parent is empty; strip a matching normalized `storageRoot` prefix (root or `"$root/"`) from the parent; normalize the resulting path.
- `MusicLibrary.kt`:
  - In `loadSongs`, `useRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q`; legacy root from `Environment.getExternalStorageDirectory().absolutePath` otherwise (suppress deprecation on the function).
  - Projection: add `MediaStore.Audio.Media.RELATIVE_PATH` when `useRelativePath`, otherwise `MediaStore.Audio.Media.DATA`.
  - Read the projected column with `getColumnIndex`; if absent or null, leave `folderPath = null`. Use `normalizeFolderPath` on Q+ and `folderPathFromLegacyData(raw, legacyRoot)` below Q.
  - Set `folderPath` on the constructed `Song`; keep genre logic unchanged.
- `SongMenuDrawer.kt` preview: add `folderPath = null` to its `Song(...)`.

- [ ] **Step 4: Run test to verify it passes**

Run Gradle: `:app:testDebugUnitTest --tests '*FolderCollectionTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

Commit message: `feat(library): add folder path model and MediaStore extraction`.

---

### Task 2: Folder selection model and tab identity

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/data/LibrarySort.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibrarySelection.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SelectionMenuActions.kt`
- Modify: `app/src/main/res/values/strings.xml` (`selection_folders_selected` only)
- Modify: `app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt`
- Modify: `app/src/test/java/com/xucenh/harmona/data/LibraryPreferencesRepositoryTest.kt`

**Interfaces:**
- Consumes: `FolderCollection` from Task 1.
- Produces:
  - `LibraryTab.Folders` as the last entry.
  - `FolderCollection.detailKey(): String` (`unknown`, `root`, `path:<path>`)
  - `folderSelectionKey(folder: FolderCollection): String` (`folder:<detailKey>`)
  - `SelectionKind.Folders`
  - `buildFolderSelectionMenuData(folders: List<FolderCollection>): SelectionMenuData`

- [ ] **Step 1: Write failing tests**

Add to `LibrarySelectionTest.kt`:

```kotlin
@Test
fun folderKeysSeparateUnknownRootAndPathPrefixes() {
    assertEquals("folder:unknown", folderSelectionKey(FolderCollection(null, emptyList())))
    assertEquals("folder:root", folderSelectionKey(FolderCollection("", emptyList())))
    assertEquals(
        "folder:path:Music/Rock",
        folderSelectionKey(FolderCollection("Music/Rock", emptyList())),
    )
    assertNotEquals(
        folderSelectionKey(FolderCollection("", emptyList())),
        folderSelectionKey(FolderCollection("root", emptyList())),
    )
}

@Test
fun folderSelectionMenuResolvesFoldersWithoutDelete() {
    val data = buildFolderSelectionMenuData(listOf(FolderCollection("Music", emptyList())))
    assertEquals(SelectionKind.Folders, data.kind)
    assertEquals(1, data.itemCount)
    assertNull(data.delete)
    assertFalse(data.deleteEnabled)
    assertEquals(
        SelectionDeleteAvailability.Hidden,
        selectionDeleteAvailability(SelectionKind.Folders, itemCount = 1, editablePlaylistCount = 0),
    )
    assertEquals(
        SelectionDeleteAvailability.Hidden,
        searchAllSelectionDeleteAvailability(
            listOf(SelectionKind.Folders),
            singlePlaylistEditable = false,
        ),
    )
}
```

Add to `LibraryPreferencesRepositoryTest.kt`:

```kotlin
@Test
fun sortPrefs_roundTripFoldersTab() = runBlocking {
    val sort = LibrarySort(SortField.NewlyAdded, ascending = false)
    repository.saveSort(LibraryTab.Folders, sort)
    assertEquals(mapOf(LibraryTab.Folders to sort), repository.loadSorts())
}
```

- [ ] **Step 2: Run test to verify it fails**

Run Gradle: `:app:testDebugUnitTest --tests '*LibrarySelectionTest' --tests '*LibraryPreferencesRepositoryTest'`
Expected: FAIL to compile (`Folders` and folder keys/menu do not exist).

- [ ] **Step 3: Implement folder selection**

- `LibrarySort.kt`: add `Folders` after `Playlists` in `LibraryTab`.
- `LibrarySelection.kt`:
  - Add `Folders` to `SelectionKind` before `Mixed`.
  - Treat `SelectionKind.Folders` as hidden in both `selectionDeleteAvailability` and the single-kind branch of `searchAllSelectionDeleteAvailability`.
  - Add `FolderCollection.detailKey()` and `folderSelectionKey(folder)` with the exact keys above.
- `SelectionMenuActions.kt`: add `buildFolderSelectionMenuData` returning kind `Folders`, item count, distinct songs by id, `delete = null`, `deleteEnabled = false`; add `SelectionKind.Folders` to `selectionMenuTitle` using `R.plurals.selection_folders_selected`.
- `strings.xml`: add:

```xml
<plurals name="selection_folders_selected">
    <item quantity="one">%1$d folder selected</item>
    <item quantity="other">%1$d folders selected</item>
</plurals>
```

- [ ] **Step 4: Run tests to verify they pass**

Run Gradle: `:app:testDebugUnitTest --tests '*LibrarySelectionTest' --tests '*LibraryPreferencesRepositoryTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

Commit message: `feat(library): add folder selection keys and tab`.

---

### Task 3: Folders tab, folder rows, and folder detail

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/CollectionDetailScreens.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/SelectionMenuActions.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/test/java/com/xucenh/harmona/ui/library/LibrarySelectionTest.kt`

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces:
  - `LibraryView.Folders` last.
  - `internal fun folderDisplayName(folder: FolderCollection): String` and `internal fun folderPathLabel(folder: FolderCollection): String` (both composable).
  - `internal fun FolderDetail(folder: FolderCollection, currentSongId: () -> Long?, actions: CollectionDetailActions, onBack: () -> Unit, modifier: Modifier = Modifier)`
  - `buildSelectionMenuData(..., folders: List<FolderCollection>, ...)`

- [ ] **Step 1: Write failing tests for tab order and folder menu wiring**

Add to `LibrarySelectionTest.kt`:

```kotlin
@Test
fun foldersTabIsLast() {
    assertEquals(LibraryView.Folders, LibraryView.entries.last())
}

@Test
fun buildSelectionMenuDataForFoldersUsesFolderSelection() {
    val folder = FolderCollection("Music", emptyList())
    val data = buildSelectionMenuData(
        view = LibraryView.Folders,
        keys = listOf(folderSelectionKey(folder)),
        tracks = emptyList(),
        favorites = emptyList(),
        albums = emptyList(),
        artists = emptyList(),
        genres = emptyList(),
        folders = listOf(folder),
        playlists = emptyList(),
        allSongs = emptyList(),
    )
    assertEquals(SelectionKind.Folders, data.kind)
    assertEquals(1, data.itemCount)
    assertNull(data.delete)
}
```

- [ ] **Step 2: Run test to verify it fails**

Run Gradle: `:app:testDebugUnitTest --tests '*LibrarySelectionTest'`
Expected: FAIL to compile (`LibraryView.Folders` and `folders` parameter do not exist).

- [ ] **Step 3: Implement the UI and strings**

- `strings.xml`: add:

```xml
<plurals name="library_folder_count">
    <item quantity="one">%1$d folder</item>
    <item quantity="other">%1$d folders</item>
</plurals>
<string name="library_view_folders">Folders</string>
<string name="folder_internal_storage">Internal storage</string>
<string name="folder_root_path" translatable="false">/</string>
<string name="folder_unknown_name">Unknown folder</string>
<string name="folder_unknown_path">Unknown path</string>
<string name="folder_detail_summary">%1$s • %2$s</string>
```

- `LibraryScreen.kt`:
  - Add `Folders` after `Playlists` in `LibraryView`; add `Icons.Rounded.Folder`, `R.string.library_view_folders`, and `LibraryTab.Folders` mappings.
  - Add `folderDisplayName`/`folderPathLabel` helpers using the new strings.
  - In `LibraryContent`: get `foldersSort`, compute `folders` with `songs.toFolders().sortedFor(sort = foldersSort, name = { it.sortKey }, newest = { it.newestAddedSeconds })`; add Folders header count, selection keys, selection menu `folders` argument, `openedFolderKey` saveable state, destination lookup, Back handling, clear on open-request navigation, and pager branch.
  - Add `FolderRow` using `CollectionRowShell` (56 dp rounded folder icon tile, `collectionSongCount` trailing at 64 dp, selection number/mode/long-press), and `LibraryDestination.Folder(key)` calling `FolderDetail`.
  - Extend `SortMenuButton`/`SortSheet` with `fields: List<SortField> = SortField.entries`; pass `listOf(SortField.Title, SortField.NewlyAdded)` for Folders.
- `SelectionMenuActions.kt`: add `folders: List<FolderCollection>` to `buildSelectionMenuData` and branch `LibraryView.Folders -> buildFolderSelectionMenuData(folders)`.
- `CollectionDetailScreens.kt`: extract `SongCollectionDetail(title, subtitle, songs, songKeyPrefix, currentSongId, actions, onBack, modifier)` from `GenreDetail`; make `GenreDetail` delegate with `"genre-song"`; add `FolderDetail` delegating with title `folderDisplayName`, subtitle `stringResource(R.string.folder_detail_summary, folderPathLabel(folder), collectionSongCount(folder.songCount))`, and `"folder-song"`.

- [ ] **Step 4: Run test and compile check**

Run Gradle: `:app:testDebugUnitTest --tests '*LibrarySelectionTest' :app:assembleDebug`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

Commit message: `feat(library): add Folders tab and folder detail`.

---

### Task 4: Documentation and full verification

**Files:**
- Modify: `README.md`

- [ ] **Step 1: Update README**

- Add Folders to the Library views tab list.
- Add a Folders bullet describing the flat folder list, leaf name + relative path, folder detail, and folder-level multi-select.
- Mention Folders in the multi-select detail list and note the folder sort sheet offers Title/Newly added.

- [ ] **Step 2: Run full static checks**

Run Gradle: `:app:testDebugUnitTest`
Run Gradle: `:app:lintDebug`
Run Gradle: `:app:assembleDebug`
Run Gradle: `:app:assembleRelease`
Expected: all BUILD SUCCESSFUL.

- [ ] **Step 3: Device check**

Run `adb devices`. If a physical phone is attached, install `app/build/outputs/apk/debug/app-debug.apk`, launch the app, and verify: Folders is last, header count matches rows, folder detail lists exactly that folder's songs, sort/shuffle/play work, folder multi-select actions animate and work, Back returns to the tab, and existing tabs are unchanged. If no phone is attached, do not launch an emulator without asking the user; report the skipped runtime check.

- [ ] **Step 4: Commit README**

Commit message: `docs: document folder view in library`.
