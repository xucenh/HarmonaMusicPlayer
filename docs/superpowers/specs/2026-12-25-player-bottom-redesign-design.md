# Harmona — player bottom redesign

Date: 2026-12-25

## Intent

Restyle the bottom of the fullscreen player to match the provided reference: three pastel pill-shaped transport buttons, with a dark three-segment capsule below for shuffle, repeat, and a visual-only like toggle.

## Goals

- Replace the round prev/play/next buttons with wide pill-shaped tonal buttons (prev/next in `secondaryContainer`, play in `tertiaryContainer`).
- Move shuffle and repeat below the transport row and add a heart/like segment in a three-part capsule.
- Like is a visual-only per-song toggle for now: no storage, backend, or library filter.
- Keep Material 3 Expressive shapes, theme tokens, localized strings, and accessibility descriptions.

## Non-goals

- Like persistence, favorites database/backend, liked filter or list.
- Changing the mini player, notification, album art, title, slider, seek behavior, or player background.
- Changing shuffle/repeat semantics.

## Constraints

- Jetpack Compose Material 3 Expressive; no new dependencies.
- Colors come from `MaterialTheme` tokens so dynamic color keeps working; no literal colors outside `ui/theme/`.
- Package `com.xucenh.harmona`, single `:app` module.

## Approaches considered

1. **Compose primitives with theme tokens (chosen).** Use `FilledTonalIconButton` with `CircleShape` on a wide aspect ratio for the pill transport buttons, and a `surfaceContainerLowest` capsule containing three clipped segments. Preserves dynamic color, shape morph, and existing state handling.
2. **Hard-code the reference colors and draw custom shapes.** Closer to the mockup's exact palette, but bypasses `HarmonaTheme` and dynamic color, and adds custom drawing for no interaction benefit. Rejected.

## Design

- Transport row: centered, 90% of content width, three equal-weight buttons with a 99:78 aspect ratio. Shape is `CircleShape` (capsule on the wide rect) with the existing expressive pressed shape. Prev/next use default `FilledTonalIconButton` (`secondaryContainer`/`onSecondaryContainer`); play uses `tertiaryContainer`/`onTertiaryContainer`. Icons are 28 dp (prev/next) and 32 dp (play); Next keeps `enabled = playback.hasNext`.
- Utility capsule: centered, 82% of content width, 64 dp tall, `CircleShape`, `surfaceContainerLowest`; 4 dp inner padding and 4 dp gaps. Three 56 dp segments: outer segments have 28 dp outer corners and 4 dp inner corners; middle has 4 dp corners. Inactive segments: `surfaceContainerHigh` with `tertiary` icon. Active segments: `tertiaryContainer` with `onTertiaryContainer` icon. Icons are 22 dp.
  - Shuffle: `Icons.Rounded.Shuffle`, active when `playback.shuffleEnabled`, existing `action_shuffle_on/off` descriptions, calls `onToggleShuffle`.
  - Repeat: `Icons.Rounded.RepeatOne` for `RepeatMode.Track`, otherwise `Icons.Rounded.Repeat`; active when mode is not `Off`; existing repeat descriptions; calls `onCycleRepeat`.
  - Like: `Icons.Rounded.FavoriteBorder` when off, `Icons.Rounded.Favorite` when on; descriptions `action_like`/`action_unlike`.
- Like state lives in `PlayerOverlay` as `rememberSaveable(song?.id) { mutableStateOf(false) }` above the collapse early return: it toggles locally, survives collapse/reopen and rotation for the same song, and resets when the current song changes.
- Remove the current shuffle/repeat row above the transport controls. Replace the old 8/4 dp spacers and 20 dp spacer with: 16 dp after the time row, transport row, 20 dp, capsule, 20 dp bottom.
- Add `action_like` ("Like") and `action_unlike` ("Unlike") to `strings.xml`.

## Verification

- Existing unit tests, lint, and debug build.
- Install on the attached device and verify pill geometry/colors, segmented bar, shuffle/repeat states, like toggle and reset on song change, collapse persistence, and that Next remains disabled at the queue end when appropriate.
