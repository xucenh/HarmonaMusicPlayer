# Harmona — search

Date: 2026-12-25

## Intent

Let people find songs quickly by title, artist, or album. A search entry sits on the Library screen under the Library title and song count, above the sort controls; tapping it opens a dedicated search screen with an editable field and matching results.

## Goals

- Add a search entry button to the Library header: below the Library title/song count and above the sort tabs.
- Add a full search screen with a focused search field, back navigation, clear action, result count, and matching song rows.
- Match title, artist, and album case-insensitively on trimmed substrings.
- Play a result as part of the filtered result queue.

## Non-goals

- Searching by lyrics, genre, or file path.
- Search history, suggestions, voice input, or remote/network search.
- Changing the Library's sort system.

## Approaches considered

1. **Dedicated search screen (chosen).** Library header gets a button that opens `SearchScreen`; the screen owns the query and filtered result list. Gives the editable field room, keeps the Library header clean, and makes back/clear behavior obvious.
2. **Inline field in the Library header.** Filters the `LazyColumn` in place. Fewer screens, but crowds the header with sort tabs and makes the "search screen" the same as the library. Rejected.

## Design

- **Search logic:** `List<Song>.search(query)` trims the query, returns no results for a blank query, and keeps songs whose title, artist, or album contains the query case-insensitively, preserving the current library sort order.
- **Library entry:** a full-width `Surface` button with a search icon and "Search songs" label, placed in the header between the song count and `SortTabs`.
- **Search screen:** `SearchScreen` receives the current sorted songs, current song ID, `onSongClick(songs, index)`, and `onBack`. It keeps `query` in `rememberSaveable`, auto-focuses the field, uses a `LazyColumn` of shared `SongRow`s, shows a prompt for an empty query and a no-results message when nothing matches, and handles system back via `BackHandler`.
- **Navigation:** `HarmonaApp` toggles `searchOpen` (saved across config changes). `SearchScreen` replaces `LibraryScreen` while open; the mini player and full-player overlay remain.
- **Playback:** tapping a result calls `viewModel.play(filteredResults, index)`, so next/previous move through the search results.
- **Shared row:** `SongRow` moves from `LibraryScreen.kt` to its own file in the same package so both screens use it.

## Verification

- Unit tests for the search matcher: title/artist/album matches, case-insensitivity, trimming, blank query, non-match.
- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` succeeds.
- On-device release check: search button placement, open/close search, typing and clearing, result count, no-results state, result playback and filtered queue next/previous, and keyboard/back behavior.
