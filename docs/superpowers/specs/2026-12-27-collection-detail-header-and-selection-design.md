# Collection detail header redesign and selection — design

Date: 2026-12-27

## Intent and why

Album, Artist, Genre, and Playlist views still use the old `CollectionHero`: the shuffle and play buttons sit diagonally over the artwork/text, there is no library-style action row, and scrolling simply translates or removes the header. That leaves no stable place for Sort or for the library's `All` / `Deselect` / count / menu selection bar.

This work has two ordered phases:

1. **Plan 1 — redesign every detail top section** with a centered Play, library-style actions, local sorting, and a scroll-driven collapsing header that becomes the Library curved header.
2. **Plan 2 — add multi-select inside every detail view** (Album, Artist Songs, Artist Albums, Genre, Playlist), including playlist song removal in the single-song menu, the selected-songs menu, and the playlist selection action row.

Phase 1 is implemented, built, and device-tested before Phase 2 starts.

## Goals

- One consistent detail-header layout across Album, Artist, Genre, Playlist:
  - larger centered Play in the existing wavy cookie shape,
  - Shuffle on the left and Sort on the right, in Library positions,
  - Playlist keeps `+ Add songs` centered between Shuffle and Sort.
- Album info line shows `artist • N songs`.
- Header collapses only when the detail list is scrollable:
  - artwork fades out,
  - one persistent title/info pair moves to beside Back and stays there (same text objects, no hide/show or duplicate replacement string), using rect + text-style interpolation like the PlayerOverlay mini-player → full-player title/artist,
  - the same Play button travels from the expanded title row to the collapsed header top-right with a 360° rotation while moving, remaining visible and tappable,
  - collapsed header uses the Library `surfaceContainer` curved background and Library action-row placement, with 64dp reserved after Back's 12dp padding so text sits naturally,
  - Artist tabs sit inside the collapsed header below the title/info.
- Sorting in detail views uses the existing Sort sheet and is **not** persisted to Room.
- Long-press selection works in all detail lists with the existing animated border/tint/number visuals and the `All` / `Deselect` / count / menu selection bar; the mini-player hides with its existing slide animation.
- Playlist detail adds `Remove from playlist` without deleting device songs, and replaces `+ Add songs` with `- Remove songs` during selection.

## Non-goals

- No backend/database persistence for detail-view sort fields.
- No removal/reordering inside playlists beyond removing selected songs from an app playlist.
- No editing of device MediaStore playlists; they remain read-only.
- No redesign of the main Library tabs or Search screen.
- No new playlist reorder feature.

## Constraints and repo rules

- Material 3 Expressive only; colors/typography/shapes come from `MaterialTheme` tokens.
- Every appearance/disappearance/expansion/collapse/action swap animates with `MaterialTheme.motionScheme`; nothing snaps.
- Roundness changes animate (`rememberAnimatedShape`); selected rows reuse the shared `selectionHighlight` modifier.
- Edge-to-edge screens consume `WindowInsets`/status-bar padding.
- UI text goes in `res/values/strings.xml`.
- Work stays on `feat/list-selection`; one logical conventional commit per change; never merge to `main`.
- Every Gradle run uses `--max-workers` capped at half the cores (max 4) and `nice -n 10`, one build at a time.
- Reuse existing `SongRow` / `AlbumRow` / `SelectionActionMenuSheet` / `SortMenuButton` behaviors instead of adding a second visual convention.

## Approaches considered

### Header collapse

1. **Keep each screen as a `LazyColumn` with a translated overlay header** (current `ArtistDetail` approach). Rejected: header scrolls away instead of sticking; action row cannot stay in Library position; title cannot stay pinned after the image scrolls off.
2. **Compose `sharedElement` / `AnimatedContent` between expanded and collapsed layouts.** Rejected: shared-element transitions animate discrete state changes, not continuous scroll progress, and do not match the PlayerOverlay rect-morph behavior the user requested.
3. **Pinned detail scaffold with scroll-driven collapse (picked).** Extract a reusable `CollectionDetailScaffold` that owns the header + action row above the `LazyColumn`. A `nestedScroll` connection consumes vertical drag into a `0..1` collapse progress only when the list can scroll; otherwise the header stays expanded. Image/Play fade and collapse height, title/info are drawn at interpolated rects between measured expanded and collapsed targets (same `lerpRect` + `animatedBounds` approach as `PlayerOverlay`), and the curved `surfaceContainer` header fades in. Action row stays pinned below the header. This gives continuous, reversible motion in both directions.

### Selection state and actions

1. **Separate selection logic per detail view.** Rejected: duplicates ordered selection resolution, delete rules, row keys, menu sheet, Back handling, and mini-player wiring.
2. **Generalize existing selection helpers and menu sheet for detail contexts (picked).** Reuse `SelectionState`, `selectionHighlight`, `SelectionActionMenuSheet`, and the existing `SelectionDeleteAvailability` rules. Detail views resolve selected keys to ordered, deduplicated `Song` lists and feed the existing bulk callbacks. Only playlist removal adds a new action and repository method.

## Plan 1 design — detail header redesign

### Layout at rest (Option B)

The Play button sits at the right end of the title/info row, vertically centered in that row (user clarification), and is the existing `FilledTonalIconButton` cookie shape:

- shape: `MaterialShapes.Cookie9Sided.toShape()`,
- pressed shape: `MaterialShapes.Cookie12Sided.toShape()`,
- colors: `tertiary` container / `onTertiary` content,
- size: **66.7 dp** (15% larger than the current 58 dp), icon scaled to 32 dp.

Per view, top to bottom:

- **AlbumDetail**
  - Square full-width artwork with top status-bar scrim and the original bottom gradient fading into `surface` (Back floats top-left).
  - Title (`headlineSmallEmphasized`, marquee if needed) and info `Artist • N songs` (single artist; `Various artists` fallback for multi-artist albums), dot separator, overlaid at the bottom of the artwork using the original hero gradient.
  - Play button at the right end of that overlaid title/info row, vertically centered.
  - Action row: `ShufflePill` left, `SortMenuButton` right.
  - Song list (`SongRow(showArtwork = false)` as today).
- **ArtistDetail**
  - Square full-width artwork with top status-bar scrim and the original bottom gradient fading into `surface`.
  - Title and info (`N songs · N albums` summary) in the title/info column overlaid at the bottom of the artwork.
  - Play button at the right end of that overlaid row, vertically centered.
  - Artist `Songs` / `Albums` pill tabs.
  - Action row: Shuffle left, Sort right.
  - Tabs content below: songs or album rows.
- **GenreDetail**
  - No artwork. Top padding/status bar, title and `N songs` in the title/info column with Play at the right end vertically centered.
  - Action row: Shuffle left, Sort right.
- **PlaylistDetail**
  - No artwork. Top padding/status bar, title and playlist song-count label (device subtitle preserved) in the title/info column with Play at the right end vertically centered.
  - Action row: Shuffle left with `+ Add songs` existing pill directly beside it at normal 8 dp spacing (omitted for device playlists), Sort right.
  - Empty/device message and song list as today.

Back remains the same `FilledTonalIconButton` style at `TopStart` with status-bar + 12 dp padding in both expanded and collapsed states.

### Collapsed header

When collapse progress reaches 1:

- Header is pinned at the top and never scrolls away.
- Background is the Library curved panel: `surfaceContainer`, bottom corners curved with the existing `HeaderCurveRadius = 32.dp` cubic path; same shape helper as `LibraryHeader`.
- Inside: Back button on the left, title and info beside it starting at 76dp from the edge (title `titleLargeEmphasized`, info `bodyMedium` onSurfaceVariant), and the Play button at the top-right, vertically centered with that title/info row. Artist tabs are below the title/info inside the header.
- Image is completely gone; title/info and Play are the persisted moving elements, not separate replacements.
  - Below the curved header is the same `RowTopGap = 8.dp` gap and action row on `surface`, with left/right positions matching Library (`RowSidePadding = 12.dp`, `ShufflePill` style, `SortMenuButton`/`SortPill` style, `FilledTonalButton` style for `+ Add songs` directly beside Shuffle at 8 dp gap).
- The list begins below the pinned header + action row; it never paints underneath the opaque collapsed header.

### Collapse behavior

- Collapse is enabled only when the list has scroll range in the expanded state; if the list fits without scrolling, the header stays fully expanded and no drag is consumed.
- Dragging up/collapsing consumes scroll into header collapse until progress = 1, then the `LazyColumn` scrolls normally. Dragging down at the top of the list reverses the same path back to the expanded header.
- Progress is continuous and reversible; no snap or jump.
- Artwork (Album/Artist): height collapses to 0, artwork and bottom/top gradients fade with progress, Back stays fixed.
- Play (part of the overlaid/expanded title/info row): the same button is placed at `lerpRect(expandedPlay, collapsedPlay, progress)` with `rotationZ = 360f * progress`; it never fades or disappears and lands top-right in the collapsed header.
- Title + info: measured expanded rects and collapsed rects; the single persistent text pair is drawn at `lerpRect(expanded, collapsed, progress)` with `ui.text.lerp` style interpolation at every progress 0..1. The title uses `MarqueeText` so long album/artist/genre/playlist names scroll in the available area before the Play button (matching player title/artist behavior); placeholders only reserve layout/measurement and are invisible once the persistent overlay is ready; there is no swap at the end. This reuses the PlayerOverlay technique; `lerpRect` and `animatedBounds` are extracted from `PlayerOverlay.kt` into a shared `ui/components/MorphingLayout.kt`.
- Curved `surfaceContainer` header background fades in with progress; at progress 1 it matches LibraryHeader.
- Tabs in ArtistDetail stay in the header and move smoothly to their collapsed position below the title/info. Switching Artist tabs keeps the current collapse state (if the collapsed scaffold is visible it stays pinned instead of resetting/re-expanding); pulling down still expands it.
- Non-scrollable details remain static; no collapsed header appears.

### Detail sorting

- Each detail view keeps a local `LibrarySort` state (saveable in composition, **not** sent to `HarmonaViewModel.selectSort` or Room).
- Default: `LibrarySort(SortField.Title, ascending = true)`, same as Library.
- `SortMenuButton` / `SortSheet` are reused as-is; tapping the active field flips direction; label and arrow update.
- Album/Artist Songs/Genre/Playlist songs: sort the displayed song list with existing `List<Song>.sortFor(sort)`; playlist display order is therefore title-sorted by default like other views.
- Artist Albums tab: sort the artist's albums with the existing `sortedFor` mapping (Title/Album → album name, Artist → artists list, NewlyAdded → newest song date).
- Sort changes preserve any active selection keys; select-all uses the current displayed order.

### Structural architecture

- **New `ui/components/MorphingLayout.kt`**: shared `lerpRect` and `Modifier.animatedBounds` moved from `PlayerOverlay.kt`; PlayerOverlay imports them.
- **New `ui/library/CollectionDetailHeader.kt`**:
  - `CollectionDetailScaffold` owns the pinned header/action-row/list layout, `LazyListState`, nested scroll collapse state, curved header background, persistent moving title/info + rotating Play overlay, moving title marquee, tabs slot, and header background. Progress is read in composition so all fades/moves update smoothly with the scroll; Artist tab changes preserve collapse progress.
  - `DetailActionRow` renders normal or selection action bar in the pinned Library-positioned slot (selection slot filled in Plan 2).
  - Header accepts `imageSong`, `title`, `subtitle`, `onPlay`, `tabs` slot, `actions` slot, `back` button, and list content.
- **New `ui/library/CollectionDetailScreens.kt`**: the four moved detail composables (`AlbumDetail`, `ArtistDetail`, `GenreDetail`, `PlaylistDetail`) built on `CollectionDetailScaffold`, each owning its local sort and list items. `AddSongsScreen`, dialogs, tabs, and main Library remain in `LibraryScreen.kt`.
- **`LibraryScreen.kt`**: keeps navigation/wiring; existing detail callbacks unchanged in Plan 1; private helpers needed by the new file become internal (`AlbumRow`, `collectionSongCount`, etc.). In Plan 2 selection state/menu helpers move to `LibrarySelection.kt` and `SelectionMenuActions.kt`.
- Strings added for album info separator / remove action / selection labels as needed.

## Plan 2 design — selection inside detail views

### Selection behavior

- Long-press a song or album row in any detail view enters selection; tap toggles while active; tap is normal action otherwise.
- Selected rows use the existing `SongRow` / `AlbumRow` selection visuals: animated primary border + translucent tint, trailing menu button replaced by selection-order number, hidden trailing menu in selection mode, hidden equalizer visualizer in selection mode.
- Back clears selection before navigating back. Switching Artist tabs, opening another detail, or leaving the detail clears selection.
- Header action row swaps with the existing `AnimatedContent` fade:
  - Album, Artist (either tab), Genre: `SelectionActionBar` (`All`, `Deselect`, count, menu button).
  - Playlist app: compact playlist selection row `[All] [Deselect] [- Remove songs] ... [count] [menu]`, using compact pill padding so it fits on the 360 dp phone width; the `+ Add songs` pill is replaced by `- Remove songs`.
  - Playlist device: standard `SelectionActionBar` (no Remove songs; read-only).
- Selecting while collapsed keeps the selection bar in the pinned header; selecting while expanded shows it in the action-row slot. Play remains visible; pressing Play while selecting clears selection and plays the collection normally.
- Detail selection reports active state up to `LibraryContent`, which combines it with main-tab selection before calling `onSelectionActiveChange` so the existing `PlayerHost` mini-player slide-down/up works consistently and `BackHandler` clears detail selection first.
- Detail selection clears when the detail composable disposes or the destination changes.

### Selection menus and songs

- Selected songs are resolved in selection-order (tap order; Select All follows displayed order) and deduplicated by song id, matching existing Library selection semantics.
- **Album, Genre, Artist Songs, Playlist songs** use the existing `SelectionActionMenuSheet`: Play, Shuffle, Add to queue, Play next, Playlist, Share, and Delete (songs: always enabled).
- **Artist Albums tab** uses the existing album selection rules/menu: Play, Shuffle, Add to queue, Play next, Playlist, Share, and Delete only when exactly one album is selected (its songs), hidden for multi-album selection.
- Playlist detail adds `Remove from playlist` for app playlists only:
  - Single-song menu: an extra full-width `Remove from playlist` button in `SongMenuDrawer`/`SongMenuSheetContent` when `onRemoveFromPlaylist != null`; sheet content becomes scrollable if needed so it never clips.
  - Selected-songs menu: `Remove from playlist` appears alongside `Delete` on the final action row (full-width row remains when Delete is absent); device playlists never show it.
  - Playlist selection `- Remove songs` button removes all selected song ids from that app playlist immediately and clears selection; it never deletes files from the device.
- `SongMenuTarget` gains optional playlist context so `HarmonaApp` knows when a single song menu was opened inside an app playlist and wires removal; device playlist passes no remove callback.

### Playlist removal data path

- `LikedSongsDatabase.PlaylistDao`: `@Query("DELETE FROM playlist_songs WHERE playlist_id = :playlistId AND song_id IN (:songIds)") suspend fun removeSongsFromPlaylist(playlistId: Long, songIds: List<Long>)`.
- `PlaylistRepository.removeSongsFromPlaylist(playlistId, songIds)` deduplicates ids, no-ops on empty/app-device guard is at call site, delegates to DAO.
- `HarmonaViewModel.removeSongsFromPlaylist(playlistId, songIds)` launches in repository scope; playlist flow updates UI reactively.
- Device playlists never call this method.

### Selection helper and menu refactor

- Extend `LibrarySelection.kt` with pure helpers for detail key building/selection resolution as needed and unit-test ordered dedupe + delete availability for detail contexts.
- Move `SelectionState` from `LibraryScreen.kt` into `LibrarySelection.kt` as internal so both the Library tabs and the new detail screens share the same ordered key state.
- Extract `SelectionMenuData`, `SelectionDelete`, `buildSelectionMenuData`, `selectionMenuTitle`, and `SelectionActionMenuSheet` out of the large `LibraryScreen.kt` into an internal `SelectionMenuActions.kt`; add optional `onRemoveFromPlaylist` to the sheet with a corresponding final-row button. This lets both Library and detail screens share one implementation.
- `PlaylistRepositoryTest` fake DAO gains `removeSongsFromPlaylist`; add repository tests proving removed ids disappear only from that playlist and other playlists keep theirs.
- `LibrarySelectionTest` adds cases for selection-order dedupe and detail delete rules as needed.

## Verification plan

### After Plan 1 (before Plan 2)

- Static checks: `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleRelease` with capped workers + `nice -n 10`.
- Install release APK on connected phone (`e3824904`), verify:
  - Album/Artist/Genre/Playlist top sections match Option B, Play is centered/cookie-shaped/15% larger, Shuffle-left/Sort-right (Playlist has `+ Add songs` centered), album `artist • count`, artist info/tabs.
  - Sort sheet opens, re-sorts, flips direction; no persistence across reopening.
  - Scrollable lists collapse header: image fades, title/info morph to top beside Back, Artist tabs move into header, curved `surfaceContainer` header + Library-positioned action row; scrolling up expands.
  - Non-scrollable details do not collapse.
- Commit Plan 1 separately before starting Plan 2.

### After Plan 2

- Unit tests listed above pass; full static checks pass with capped workers.
- Device verification on phone:
  - Long-press/tap selection in Album, Artist Songs, Artist Albums, Genre, Playlist; selected border/tint/number, hidden menus/menu button, All/Deselect/count/menu bar, Back exits selection, tab switch clears, mini-player slides down/up.
  - Selection menus show Play, Shuffle, Add to queue, Play next, Playlist, Share, Delete per rules; album delete only for single album in Artist Albums; Play next uses selected songs.
  - Playlist detail: `+ Add songs` → `- Remove songs` in selection mode with All/Deselect/count/menu; removing songs updates playlist and clears selection; single-song menu and selection menu expose `Remove from playlist`; device playlist has no remove and stays read-only.
  - Empty playlist has no selection remove action; queue/playlist/share/delete flows still work.

## Calls made without user input

- Play remains visible during selection and clears selection + plays the full collection when pressed.
- Detail sort defaults to Title ascending uniformly, including playlist detail; sorting is local composition state.
- Playlist selection removes immediately without a confirmation dialog (non-destructive, songs remain on device) and exits selection.
- Playlist detail selection menu keeps Delete in addition to Remove from playlist.
- Artist Albums selection reuses Album delete rules (single selected album only).

These are recorded here for review; adjust before approval if any should differ.
