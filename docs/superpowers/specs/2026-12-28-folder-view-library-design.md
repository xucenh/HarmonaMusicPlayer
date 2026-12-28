# Harmona — folder view in Library

Date: 2026-12-28

## Intent

Some users think about their music in terms of the device's system folders rather than tags. Add a Folders tab at the end of the Library tabs that groups songs by the MediaStore directory they live in, and lets the user open a folder to see and play its songs.

## Goals

- Add **Folders** as the last Library tab, after Playlists, with a folder icon. It uses the existing pill tabs, horizontal pager, centered active tab, pull-to-refresh, and per-tab sort persistence.
- Give every loaded song a folder path: `MediaStore.Audio.Media.RELATIVE_PATH` on Android 10+ (API 29+), or the parent directory of `MediaStore.Audio.Media.DATA` relative to external storage on Android 7–9 (API 24–28). Never project a column unsupported by the running API level.
- Normalize folder paths so `/Music/Rock/` and `Music/Rock` group together. The storage root is `""`; an unavailable path is `null` and stays distinct from the root.
- Show a flat list of folders that contain at least one song: folder name (leaf segment) as title, path as subtitle, song count as trailing text. The root is labeled "Internal storage" (`/`), and the unavailable path is labeled "Unknown folder".
- Sort folders by path (case-insensitive, root first, unknown last) or by newest added song. The folder sort sheet offers only Title and Newly added; Title means folder path.
- Tapping a folder opens a genre-style detail screen: no artwork hero, marquee folder name, path plus song count, wavy Play and Shuffle, local sort, and song rows with album art. Back returns to the Folders tab.
- Multi-select folder rows with the same header controls, selection visuals, mini-player hiding, and bulk song actions as other collection tabs. Selected folders resolve to deduplicated songs in selection order. Delete is hidden at folder level (same policy as Genre); inside folder detail, song selection keeps its normal Delete action.
- The Folders tab header subtitle shows the folder count.
- Update the README feature list for the new tab.

## Non-goals

- Nested folder browsing, breadcrumbs, or folder trees; the list is flat by directory path.
- Folder results in Search; Search tabs and `LibrarySearchResults` stay unchanged.
- Moving, renaming, or deleting files/folders; folder-level Delete; custom folder pickers.
- Changing existing tabs, MediaStore playlists, Room schema, permissions, or dependencies.

## Constraints

- Material 3 Expressive components and `MaterialTheme` tokens; existing motion scheme for all state transitions. No new custom animations.
- Minimum Android 7.0 (API 24): version-gate MediaStore columns and keep the existing MediaStore genre/legacy paths intact.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Work on `feat/folder-view-library`; one logical conventional commit per change; never merge to `main`.
- Every Gradle run uses a transient user systemd scope with the limits from `AGENTS.md` (`CPUQuota=300%`, `CPUWeight=20`, `IOWeight=20`, `MemoryHigh=3500M`, `MemoryMax=4G`), `--no-daemon`, and `--max-workers` capped at half the cores (max 4), one invocation at a time.
- Do not spawn subagents (workspace rule).

## Approaches considered

1. **Flat folder list + folder detail screen (picked).** One row per directory containing songs; tapping opens a genre-style detail screen. Simple, scannable, and matches the existing collection tabs and selection flow.
2. **Nested folder browser.** Descend through directories with breadcrumbs/back state. More file-manager-like, but extra navigation and empty-folder handling for little benefit on typical shallow music libraries.
3. **Expandable folders in the tab.** Show songs in place. Avoids a detail screen but conflicts with LazyColumn/pager scrolling, selection numbering, and detail sort patterns.

## Design

### Data model and MediaStore loading

- `Song` gains a required `folderPath: String?`: normalized relative directory path, `""` for storage root, `null` when unavailable. Update the one preview constructor and `MusicLibrary` construction site.
- `LibraryCollections.kt` adds:
  - `FolderCollection(path: String?, songs: List<Song>)` with `songCount` and `newestAddedSeconds`.
  - `List<Song>.toFolders()` grouping by `folderPath` while preserving song order.
  - Pure helpers `normalizeFolderPath(relativePath: String?): String?` (null stays null; replace backslashes, trim/collapse slashes; empty/root becomes `""`) and `folderPathFromLegacyData(data: String?, storageRoot: String?): String?` (parent directory; strip the external storage root prefix when present; normalize; null for missing/malformed data).
- `MusicLibrary.loadSongs` adds `RELATIVE_PATH` to the projection on API 29+ and `DATA` below API 29. Android 10+ reads `RELATIVE_PATH` through `normalizeFolderPath`; older devices derive the relative parent with `folderPathFromLegacyData` using `Environment.getExternalStorageDirectory()`. Exceptions/nulls yield `folderPath = null` without failing the library query. Existing genre-column fallback stays untouched.

### Library tab and folder list

- Add `Folders` at the end of both `LibraryTab` and `LibraryView`. `LibraryView` mappings add the Folder icon, `library_view_folders` label, sort tab mapping, and selection keys.
- `LibraryContent` computes `folders = remember(songs, foldersSort) { songs.toFolders().sortedFor(...) }`. Sort key is the path, with unknown (`null`) pushed after known paths; `Newly added` uses `newestAddedSeconds`.
- `SortMenuButton`/`SortSheet` accept an optional list of allowed fields; the Folders tab passes `Title` and `Newly added`, other tabs keep all four.
- Folder rows use `CollectionRowShell` with a 56 dp rounded folder icon tile, title = `folderDisplayName`, subtitle = `folderPathLabel`, trailing song count at 64 dp width, and the same selection number/border/tint/hold behavior as other collection rows.
- Clicking a row outside selection opens `LibraryDestination.Folder(detailKey())`; clicking in selection toggles selection; long-press toggles selection. The header subtitle uses a new folder-count plural. Shuffle continues to shuffle all library songs, matching the other collection tabs.
- Add `openedFolderKey` saveable state, destination lookup against the current folders, Back handling (detail -> tab, selection -> clear), and clear it when opening album/artist details.

### Folder detail

- Extract the common body of `GenreDetail` into a shared `SongCollectionDetail` composable (title, subtitle, songs, song key prefix, actions, back) so Genre and Folder share the no-artwork header, local sort, multi-select, song rows with album art, and selection action sheet. `GenreDetail` delegates to it unchanged in behavior; `FolderDetail` delegates with the folder title and a path-plus-count subtitle.
- Folder display helpers resolve `folderDisplayName` (leaf name, "Internal storage" for root, "Unknown folder" for null) and `folderPathLabel` (`/` for root, "Unknown path" for null, otherwise the relative path).

### Selection

- `FolderCollection.detailKey()` returns `unknown`, `root`, or `path:<path>` so null, root, and real path prefixes cannot collide. `folderSelectionKey(folder) = "folder:${detailKey()}"`.
- Add `SelectionKind.Folders`; folder-level delete availability is `Hidden`, and the Search All delete-availability switch treats it as hidden (Search never produces folder items).
- `buildFolderSelectionMenuData(folders)` flattens selected folders to distinct songs by id, sets kind `Folders`, and has no delete target. Extend `buildSelectionMenuData` with the folders list/branch and add the folder-selected plural title.
- Existing `LibraryTab.Folders` sort prefs work automatically through the name-keyed Room table.

### Strings and docs

- Add `library_view_folders`, `library_folder_count`, `folder_internal_storage`, `folder_root_path`, `folder_unknown_name`, `folder_unknown_path`, `folder_detail_summary`, and `selection_folders_selected` to `strings.xml`.
- README: add Folders to the Library views description, mention folder rows/detail, and include Folders in the multi-select support list.

## Calls made without user input

- Folder-level Delete is hidden like Genre; deleting selected songs remains available inside folder detail.
- The folder sort sheet shows only Title and Newly added.
- Folder rows show the leaf name as title and the full relative path as subtitle; folder detail shows path and song count together.
- Root uses "Internal storage" with `/`; unavailable paths group under "Unknown folder".
- Folder identity is the exact normalized path (case-sensitive), while display sorting is case-insensitive.

## Verification

- Unit tests: new `FolderCollectionTest` covers grouping by path, root vs unknown separation, normalized paths, legacy `DATA` parent extraction under/outside the storage root and malformed/null input, and newest-added calculation. Extend `LibrarySelectionTest` for folder keys, folder-level Delete hidden, and folder selection menu song resolution.
- Static checks with capped Gradle scope: `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleRelease`.
- Runtime: check `adb devices` first. With a connected phone install and verify on device: Folders is last, header count matches rows, each folder opens detail with the right songs, sort/shuffle/play work, folder multi-select actions and animations work, Back returns correctly, and the existing tabs are unchanged. Only if no phone is connected, ask before using `./emulator.sh`; otherwise report that runtime testing was skipped.
