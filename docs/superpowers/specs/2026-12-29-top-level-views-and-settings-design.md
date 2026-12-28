# Harmona — top-level views and Settings

Date: 2026-12-29

## Intent

Harmona currently treats Library as the only app view; Search is a transient overlay inside it. Introduce a small top-level view host so the app can hold Library and future destinations such as Settings, and add a Settings view that gathers the two settings-related actions already in the app.

## Goals

- Add a top-level destination state with **Library** and **Settings**, persisted across configuration changes. Library remains the initial destination; Library pill tabs, search, and album/artist/genre/folder/playlist detail views remain internal to Library.
- Put a menu icon at the leading edge of the Library header title. Tapping it opens a Material 3 popup menu listing every top-level destination; the current destination is marked selected. The Settings header uses the same header/menu treatment, and choosing Library returns to it.
- Add a Settings view using the existing curved `surfaceContainer` header style, title "Settings", and two action rows only:
  - **Share logs** — runs the existing log-sharing action (and clears the pending-share marker on success, as the Library header did).
  - **Open Android app settings** — runs the existing `ACTION_APPLICATION_DETAILS_SETTINGS` intent for Harmona's package.
- Move the bug-icon Share logs action out of the Library header; the Library header keeps the menu icon, title, and search icon. The permission-denied recovery link to Android settings stays contextual in Library.
- Keep the persistent mini player and fullscreen player overlay working from Settings. Player title/artist navigation switches back to Library before opening album/artist detail. System Back from Settings returns to Library; when the player is expanded, the player consumes Back first as today.
- Switch top-level views with the theme's `MaterialTheme.motionScheme` (`defaultEffectsSpec()` fade/crossfade) and no hardcoded timings. The popup uses Material 3 `DropdownMenu` behavior.

## Non-goals

- New preferences (theme, playback, library behavior), persisted Settings selections, or Settings search.
- Settings access from Library's Loading, Permission required, Error, or Empty states; the header only exists in the Ready state, and those states keep their existing contextual actions.
- Navigation-compose routes, deep links, or changing Library's internal navigation.
- Moving or redesigning Search, LogSharePromptDialog, or the Android app-settings deep link behavior.

## Constraints

- Material 3 / Material 3 Expressive components and `MaterialTheme` tokens only; no new dependencies.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Work stays on `feat/top-level-views-settings`; one logical conventional commit per change; never merge to `main`.
- One screen = one composable plus a stateless content composable and a `@Preview`; hoist state out of content.
- Every Gradle run uses the transient user systemd scope, `--no-daemon`, and `--max-workers` limits from `AGENTS.md`.

## Approaches considered

1. **State-based destination host in `HarmonaApp` (picked).** Add an `AppDestination` enum (`Library`, `Settings`) with label/icon metadata, a saveable destination state, one top-level `AnimatedContent`, and a reusable popup menu component driven by the enum. This fits the existing `HarmonaApp` host and keeps Search's `AnimatedContent` and shared transitions intact.
2. **Navigation Compose `NavHost` with routes.** Adds a dependency and route/back-stack machinery for two local destinations, forces reworking the existing shared search-bar transition, and complicates the persistent player overlay. Not worth it until real deep links/many back-stack entries exist.
3. **Extend the existing Library-only `AnimatedContent` with ad hoc booleans.** Quick initially, but does not provide the requested general place to add other top-level views and makes future destinations fight Search's overlay state.

## Design

### Top-level destination model

- Add `AppDestination` in the `ui` package with `Library` and `Settings`, stable labels from string resources, and distinct Material icons. Enum entries are the single list used by the popup; future views add an entry plus a branch in the host.
- Add a reusable `AppDestinationMenu` popup component: a menu `IconButton` with `DropdownMenu` items showing destination icon, label, and a selected check/state for the current destination. Selecting the current destination dismisses the menu; selecting another invokes the change callback.
- `HarmonaApp` owns `var destination by rememberSaveable`. A top-level `AnimatedContent` switches between the Library host (including Search's existing `AnimatedContent`) and `SettingsScreen` using fade in/out with `motionScheme.defaultEffectsSpec()`.
- When leaving Library, clear transient Library UI state: close Search, clear active selection state, and reset pending detail open requests as appropriate. When a player title/artist action fires, set destination to Library before setting `libraryOpenRequest`. A `BackHandler` in Settings returns to Library.

### Library header

- `LibraryHeader` gets an `onMenuClick` callback and renders the menu-affordance icon button before the "Library" title on the left. The Share logs bug icon is removed; Search remains trailing. Existing header curve, subtitle, and tabs stay unchanged.
- `LibraryScreen` forwards the menu callback; it no longer owns Share logs except through the action row/dialogs that still require it.

### Settings view

- Add `ui/settings/SettingsScreen.kt` with a stateless `SettingsContent` and preview. The header mirrors Library's rounded `surfaceContainer` top header (status bar padding, menu icon leading, "Settings" title) and a subtitle describing diagnostics and Android app settings.
- Body on `surface` shows two action rows grouped under section labels:
  - Diagnostics → **Share logs** (`BugReport` icon), invoking `onShareLogs`.
  - System → **Open Android app settings** (`Settings`/`OpenInNew` style icon), invoking `onOpenSystemSettings`.
- Rows use Material 3 list/tonal surface treatment with clear 48 dp touch targets and bottom content padding that clears the mini player. No preference toggles or disabled placeholder rows.
- `HarmonaApp` wires `onShareLogs` to the existing `LogSharing.share`/`clearPendingShare` logic and `onOpenSystemSettings` to the existing `openAppSettings(context)` helper.

### Strings and docs

- Add strings for top-level destination labels, menu content description/menu items, Settings title/subtitle, section labels, and action descriptions. Reuse `action_share_logs` and `action_open_settings` where wording already fits.
- Update README's feature list with the top-level menu and Settings actions once implemented.

## Calls made without user input

- Share logs moves from the Library header into Settings rather than appearing in both places.
- The Settings header also carries the menu icon so Library can be reached from Settings beyond Back.
- "Open Android app settings" remains available in the permission-denied state as a contextual recovery action, while Settings offers it unconditionally.
- Settings shows version/about text only if it comes from existing version metadata without new build configuration; not required for this pass.

## Verification

- Static checks through the capped Gradle scope: `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`.
- Runtime: check `adb devices` first. With a phone attached, install and verify: menu opens from Library header; Settings opens via popup; Settings shows Share logs and Open Android app settings; each invokes the existing behavior; Back returns to Library; popup marks the current destination; mini/full player persist over Settings; title/artist navigation returns to Library detail; no clipping/animation regressions in Library header/tabs. Only if no phone is connected, ask before using `./emulator.sh`; otherwise report runtime testing as skipped.
