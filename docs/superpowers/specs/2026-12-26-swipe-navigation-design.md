# Harmona — swipe navigation

Date: 2026-12-26

## Intent

Let the user move horizontally through library tabs, artist tabs, queue tracks, and the mini player without reaching for buttons. Tab changes and track changes use a horizontal slide so the outgoing and incoming content move together.

## Goals

- Library: horizontal swipe over the list changes the selected library tab. The tab pills follow the pager and scroll the selected pill into view.
- Artist detail: horizontal swipe switches between Songs and Albums. The hero and tab pills stay put; only the list content slides out and the new tab's list slides in.
- Player: horizontal swipe on the album art area moves to the previous/next track. The album art slides in the swipe direction.
- Mini player: horizontal swipe moves to the previous/next track. Album art and the title/artist strings slide; the play/pause button stays fixed.
- Tap-to-expand on the mini player and vertical collapse on the player keep working.

## Non-goals

- Changing track order, shuffle semantics, or repeat modes.
- Adding queue browsing UI, drag-to-reveal preview cards, or a new player screen.
- Changing the player's slider seek behavior or the existing previous-button restart rule.
- New dependencies.

## Constraints

- Jetpack Compose, Material 3 Expressive, existing `HarmonaTheme` motion scheme tokens and `MaterialTheme` colors.
- No emulator use: verification runs on the connected phone through `adb`.
- All user-facing text stays in `strings.xml`; no new copy is required for gestures.

## Approaches considered

1. **Foundation `HorizontalPager` for tab lists, `AnimatedContent` slide for track art/strings (chosen).** Pager gives finger-following horizontal movement and edge clamping for library and artist tabs. Player and mini bar have changing data from Media3, so a swipe detector plus direction-aware `AnimatedContent` keeps the change simple and predictable.
2. **Swipe detector + `AnimatedContent` for every surface.** Less restructuring in the artist screen, but lists would have to leave `LazyColumn` or lose drag-following, and large artists would compose every row. Rejected.
3. **Interactive queue pager for player and mini bar.** Requires exposing the Media3 queue and shuffle order to Compose and mapping adjacent media items; more state and edge cases for no requested benefit (the request asks for slide transitions, not finger-following art peeks). Rejected.

## Design

- **Shared swipe decision:** a small pure `swipeDirection(dragAmount, velocity, distanceThreshold, velocityThreshold)` helper decides left/right. Fling velocity wins; otherwise drag distance must pass the threshold.
- **Library:** `LibraryContent` uses a `HorizontalPager` with one page per `LibraryView` below the fixed header. Each page owns a `LazyListState`; sort changes reset all pages to the top. `ViewTabs` becomes a `LazyRow` that scrolls the selected pill into view. Empty Favorites/Playlists states live inside their pages.
- **Artist:** `ArtistDetail` uses a two-page `HorizontalPager` for Songs/Albums. The hero + `ArtistTabs` render in a static overlay that translates up as the current page's list scrolls; each page's `LazyColumn` starts with a spacer matching the measured header height. Horizontal swipes slide only the list rows; the header stays fixed. Tabs call `animateScrollToPage`.
- **Playback state:** `PlaybackUiState` adds `hasPrevious` and `trackDirection` (`Next`/`Previous`). `next()` and a new `previousTrack()` set the pending direction only when a queue item exists; `previous()` keeps its restart-if-past-3s behavior. Auto-advance and unknown changes default to `Next`.
- **Player:** the album art region accepts horizontal swipes. Swipe left calls `next()`, swipe right calls `previousTrack()`; album art is wrapped in direction-aware `AnimatedContent` keyed by song id.
- **Mini player:** the bar accepts horizontal swipes (tap still expands). Inside, the art + text group is wrapped in direction-aware `AnimatedContent` keyed by song id; slide left for next, right for previous; the play/pause button stays outside the animation.
- **Direction mapping:** swipe left = next (outgoing moves left, incoming enters from the right); swipe right = previous (outgoing moves right, incoming enters from the left). Motion uses `MaterialTheme.motionScheme` spatial/effects specs.
