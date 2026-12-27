# Harmona — multi-select across library collections

Date: 2026-12-27

## Intent

Extend the existing song multi-select flow to every Library tab — Albums, Artists, Genre, and Playlists — with the same selection visuals, header controls, mini-player behavior, and bulk song actions. Add Play next to song selection, and conditionally expose deletion for the collections where it makes sense.

## Goals

- Long-press selects a row in Albums, Artists, Genre, and Playlists; tap toggles while selection is active.
- Selected collection rows show the same animated primary border and translucent primary tint as selected songs, with their trailing song count or blank slot crossfading to the selection-order number.
- Header swaps Shuffle/Sort (or New/Sort) for All, Deselect, selected count, and selection menu in every tab.
- The mini player slides down while any tab is in selection mode and slides back up when selection ends, using the existing animated visibility path.
- Selection actions for every tab: Play, Shuffle, Add to queue, Play next, Playlist, Share, plus Delete where specified.
- Action songs are resolved from selected rows in selection order and deduplicated by song id.
- Delete visibility:
  - Songs/Favorite: always available; deletes the selected songs.
  - Albums/Artists: available only when exactly one row is selected; deletes that collection's songs.
  - Genre: never shown.
  - Playlists: always shown; deletes app playlists only. Device playlists remain read-only, so Delete is disabled when only device playlists are selected; mixed selections delete the app playlists and leave device playlists untouched.
- Play next preserves the selected songs' order when inserted after the current track, both immediately and when queued before the player connects.

## Non-goals

- Selecting rows inside album, artist, genre, or playlist detail screens.
- Removing or reordering songs inside a playlist.
- Deleting MediaStore device playlists.
- Changing single-song row menus or player queue behavior.

## Approaches considered

1. **One generic keyed selection and shared row shell (chosen).** One `SelectionState` keyed by stable row keys per tab, one pure selection helper module, and one collection-row shell for border/tint/trailing-number animation. Keeps header, menu, Back, and mini-player wiring single-sourced.
2. **Per-tab selection states and bespoke row code.** Less abstraction up front, but duplicates selection clearing, header state, menu construction, number animation, and delete rules across four tabs, inviting drift from the existing SongRow behavior. Rejected.

## Design

- **Pure helpers (`ui/library/LibrarySelection.kt`):** selection kinds, key builders, `distinctByKey`, playlist flattening that skips missing library songs and deduplicates across playlists in selected-playlist then saved-playlist order, and `selectionDeleteAvailability(kind, itemCount, editablePlaylistCount)` returning Hidden/Enabled/Disabled. Collection `detailKey()` extensions move here so navigation and selection keys share one identity.
- **Selection state:** `SelectionState` stores ordered string keys and supports `toggle`, `selectAll`, `retain`, `clear`, `numberFor`, and `selectedKeys()`. It is remembered per selected view, so changing tabs clears selection immediately. Selected keys resolve back to current list items in selection order.
- **Collection rows:** `CollectionRowShell` wraps Album/Artist/Genre/Playlist rows with combined clickable behavior (long-press toggles selection), `Modifier.selectionHighlight` (shared with `SongRow`) and a fixed trailing box (64dp for album song count, 48dp elsewhere). `AnimatedContent` crossfades between normal trailing content and number/empty during selection, so rows never shift width.
- **Menu data:** Opening the selection menu captures a snapshot containing the item kind/count, resolved deduplicated songs, and delete target. The sheet title uses item-specific plurals. `SelectionMenuSheet` accepts a title, all song actions, optional delete callback/visibility, and a song-actions-enabled flag (false when selected empty playlists yield no songs, leaving Delete usable).
- **Menu layout:** row 1 Play + Shuffle; row 2 Add to queue + Play next; row 3 Playlist + Share; optional full-width Delete row. Play next uses `Icons.Rounded.SkipNext`; Delete is hidden for null callback.
- **Playback:** `HarmonaViewModel` gains `addToQueue(songs)` and `playNext(songs)` overloads alongside the single-song methods. `playNextNow` inserts the list at `currentIndex + 1` in list order using increasing insertion indices; pending calls append the whole list in order and flush once when the controller connects. Playlist deletion adds `PlaylistDao` delete methods for playlist rows and members, `PlaylistRepository.deletePlaylists(ids)`, and `HarmonaViewModel.deletePlaylists(playlists)` filtering out device playlists.
- **Playlist deletion UI:** new `DeletePlaylistsDialog` matching the existing app dialog pattern; strings clarify songs themselves are not deleted.
- **Wiring:** `HarmonaApp` passes `onPlayNext` and `onDeletePlaylists`, routes bulk queueing/play-next to ViewModel list overloads, holds pending playlist deletion state for the dialog, and keeps `selectionActive` driving mini-player visibility.

## Verification

- Unit tests for key stability/local-vs-device collisions, ordered deduplication, playlist flattening with missing songs and overlaps, and every Delete availability rule.
- Repository test proving playlist deletion removes the playlist and its members while leaving other playlists intact.
- `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` with workers capped per `AGENTS.md`.
- On-device release check on the connected phone across all five tabs: long-press/tap selection, border/tint/number animation, fixed row widths, header controls, mini-player slide both directions, every action including Play next order, album/artist single-vs-multi Delete visibility, genre no Delete, playlist Delete always/disabled for device-only/mixed behavior, Back/tab-change clearing, and empty-playlist disabled song actions.
