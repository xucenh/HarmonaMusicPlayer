# Harmona — settings options expansion

Date: 2026-12-29

## Intent

Settings currently only gathers two actions: Share logs and Open Android app settings. The previous top-level-views spec explicitly deferred preferences. Add the user-selected preferences — appearance, playback, library filtering, About links, diagnostics prompt, and reset — so Settings becomes a real settings page while keeping favorites, playlists, the queue, and local-only behavior untouched.

Selected scope (items from the settings analysis):

1. Appearance → Theme (Follow system / Light / Dark)
2. Appearance → Wallpaper colors (dynamic color) toggle, Android 12+ only
3. Appearance → Album art colors toggle for the full player
4. Playback → Skip silence toggle
5. Playback → Pause when headphones disconnect toggle
7. Library → Hide short clips toggle (under 30 s)
8. Library → Excluded folders multi-select picker
10. About → App version, GitHub (`https://github.com/xucenh/HarmonaMusicPlayer`), Creator website (`https://xucenhh.cv`)
11. Data → Reset settings (restores defaults and clears per-tab library sorting)
12. Diagnostics → Ask to share logs after errors toggle

## Goals

- One persistent app-settings store with live updates (no app restart, no library rescan) for every preference above.
- A sectioned Settings screen using Material 3 Expressive rows consistent with the existing action-row surface: action rows, switch rows, a three-option theme choice row, a non-clickable info row, a modal bottom-sheet folder picker, and an app-surface confirmation dialog.
- Appearance preferences apply immediately at the theme root (including system bar icon contrast) and to the player's album-art color scheme.
- Playback preferences apply immediately to the running ExoPlayer in `PlaybackService`.
- Library preferences filter the visible library at the ViewModel layer, consistently across every tab, detail view, search, favorites, playlists, and pickers, while the full library stays available to playback/queue restore.
- About rows show the app version and open the project's GitHub page and the creator's website through `Intent.ACTION_VIEW`.
- Reset restores all settings defaults and per-tab library sorting after an app-surface confirmation dialog.
- Static checks, JVM unit tests for the pure filter logic, updated instrumented settings tests, and tinydroid runtime verification.

## Non-goals

- Remember playback toggle (#6 not selected — snapshot restore stays always on).
- Notification permission row (#9 not selected; Android app settings remains the shortcut).
- In-app language (README: follows system language).
- Equalizer, crossfade, gapless, playback speed, streaming/network, disk cache clearing.
- Backup/export/import of playlists or preferences.
- New Gradle dependencies, navigation-compose, DataStore, or Room schema changes.
- Changing playback snapshot restore behavior, media notification, queue drawer, or Library internal navigation.

## Anti-goals

- A filter must never look like an empty device ("No music yet / Copy audio files"), never delete or modify MediaStore rows, playlists, likes, the current queue, or the playback snapshot. Excluded folders are a view filter only.
- Changing a setting must never require rescanning MediaStore or restarting playback; only library derivation reacts, and playback settings use ExoPlayer runtime setters.
- Never add network permission; opening web links only uses the browser via `ACTION_VIEW`.
- Switching settings must never leave stale pending-share prompts once the prompt preference is off.

## Constraints

- Material 3 / Material 3 Expressive components and `MaterialTheme` tokens only; `HarmonaTheme` for theming; dialogs use the app surface pattern (`extraLargeIncreased`, `surfaceContainerHigh`, tonal elevation 6 dp, equal-weight pill actions); animations use `MaterialTheme.motionScheme` tokens, no hardcoded durations.
- UI text lives in `app/src/main/res/values/strings.xml`.
- One screen = stateful composable + stateless content composable + `@Preview`; hoist state out of content.
- No new dependencies. SharedPreferences is the store.
- Work stays on `feat/settings-options`; one logical conventional commit per change; never merge to `main`. Builds use the capped `systemd-run` Gradle scope from `AGENTS.md`. Workspace rule: do not spawn subagents.

## Approaches considered

1. **App settings storage — SharedPreferences repository (picked).** A small `AppSettingsRepository` wraps one SharedPreferences file and exposes `StateFlow<AppSettings>`, read synchronously at startup and observed by MainActivity, the ViewModel, and `PlaybackService`. Avoids a Room migration, a new DataStore dependency, and any async first-read theme flash. Rejected: Room table (async first read can flash the wrong theme; schema migration for UI prefs) and DataStore (new dependency + coroutine first read).
2. **Library filtering — ViewModel visible projection (picked).** `HarmonaViewModel` keeps the full loaded library and derives the visible `Ready.songs` and filtered playlist `songIds` from `AppSettings`. Every screen already derives albums/artists/genres/folders/favorites/search/playlist details from `Ready.songs`, so filtering once is consistent and applies live without rescanning. Rejected: filtering inside each composable (scattered, counts diverge) and filtering in the MediaStore query (cannot toggle live; breaks queue restore and the excluded-folder picker).
3. **Playback preferences — shared settings flow collected in `PlaybackService` (picked).** The service collects the same `StateFlow` on the main dispatcher and applies `ExoPlayer.setSkipSilenceEnabled` and `ExoPlayer.setHandleAudioBecomingNoisy` (both verified present as runtime setters in Media3 1.11.2) on every emission. Rejected: new custom MediaSession commands from the controller (more IPC plumbing for state the service can read directly).
4. **Theme at the root — MainActivity collects settings and re-applies edge-to-edge (picked).** `MainActivity` collects `settingsRepository.settings`, passes `darkTheme`/`dynamicColor` to `HarmonaTheme`, and re-runs `enableEdgeToEdge` with `SystemBarStyle.auto(..., detectDarkMode = { darkTheme })` keyed on `darkTheme` so system bar icon contrast follows the app theme. Rejected: theme-only override without edge-to-edge update (status/nav icons stay system-mode colored under a forced theme).

## Design

### Settings model and store

`data/AppSettings.kt`:

```kotlin
enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val albumArtColors: Boolean = true,
    val skipSilence: Boolean = false,
    val pauseWhenHeadphonesDisconnect: Boolean = true,
    val hideShortClips: Boolean = false,
    val excludedFolders: Set<String> = emptySet(),
    val promptLogShare: Boolean = true,
)
```

Defaults preserve today's behavior: dynamic color on, album-art player colors on, headphones-disconnect pause on, everything else off/empty/system.

`data/AppSettingsRepository.kt`:

- SharedPreferences file `harmona_settings`, `MODE_PRIVATE`; keys `theme_mode` (`system`/`light`/`dark`, unknown → `System`), `dynamic_color`, `album_art_colors`, `skip_silence`, `pause_on_headphones_disconnect`, `hide_short_clips`, `excluded_folders` (StringSet, copied on write), `prompt_log_share`.
- `val settings: StateFlow<AppSettings>` initialized synchronously from prefs; registers one `OnSharedPreferenceChangeListener` kept in a strong field (SharedPreferences holds listeners weakly) and emits on relevant key changes.
- `fun set(settings: AppSettings)` writes only changed keys using `apply()`; `fun reset()` clears the prefs file and emits `AppSettings()`.
- `HarmonaApplication` owns the single instance: `val settingsRepository: AppSettingsRepository by lazy { AppSettingsRepository(this) }`.

### Wiring at the roots

- `MainActivity` obtains the repository from the application; `onCreate` keeps the initial `enableEdgeToEdge()` for the first frame, then inside `setContent` collects `settings` with `collectAsStateWithLifecycle`. Computes `darkTheme = when (themeMode) { System -> isSystemInDarkTheme(); Light -> false; Dark -> true }` and calls `HarmonaTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor)`. A `LaunchedEffect(darkTheme)` calls `enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }, navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkTheme })` using the Activity default scrim values (`0xE6FFFFFF`, `0x801B1B1B`) so icon contrast matches the chosen theme. Creates the ViewModel via `viewModel()` and calls `HarmonaApp(viewModel = viewModel, settings = settings, onSettingsChange = repository::set, onResetSettings = { repository.reset(); viewModel.resetLibrarySorts() })`.
- `HarmonaApp(viewModel: HarmonaViewModel = viewModel(), settings: AppSettings, onSettingsChange: (AppSettings) -> Unit, onResetSettings: () -> Unit)` uses `settings.albumArtColors` to gate `AlbumColorTheme` around `PlayerOverlay` (off → base `HarmonaTheme` scheme) and `settings.promptLogShare` to gate `LogSharePromptDialog`.
- `HarmonaViewModel` reads `(application as HarmonaApplication).settingsRepository` in init and collects `settings` for library filtering (below).

### Settings screen

Rewrite `ui/settings/SettingsScreen.kt` around a sectioned list; split the bottom sheet and reset dialog into their own files (`ui/settings/ExcludedFoldersSheet.kt`, `ui/settings/ResetSettingsDialog.kt`).

`SettingsScreen` (stateful) owns sheet/dialog visibility (`rememberSaveable` booleans) and wraps stateless `SettingsContent`. Proposed signatures:

```kotlin
@Composable
fun SettingsScreen(
    settings: AppSettings,
    folders: List<FolderCollection>,
    appVersion: String,
    dynamicColorAvailable: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
    onShareLogs: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit,
    headerMenu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
)
```

`SettingsContent` takes the same data/callbacks plus `onExcludedFoldersClick` and `onResetClick` callbacks (all UI state hoisted), keeps the existing curved header and scrolling body, and renders sections in this order:

```
Appearance
  Theme card: [Palette] Theme / Choose the app's light or dark look. / [System][Light][Dark]
  [Wallpaper colors]  Use colors from your wallpaper (Android 12 and newer).   [Switch]
  [Album art colors]  Tint the player to match the current album's artwork.    [Switch]
Playback
  [Skip silence]  Skip silent passages while a track plays.                    [Switch]
  [Pause when headphones disconnect]  Pause when a wired or Bluetooth
                                      audio device disconnects.              [Switch]
Library
  [Hide short clips]  Hide tracks shorter than 30 seconds from your library.  [Switch]
  [Excluded folders]  No folders hidden from your library / N folders hidden  [Action row]
Diagnostics
  [Share logs]                                                                 [Action row]
  [Ask to share logs after errors]  Prompt to share the saved log when
                                    something goes wrong.                      [Switch]
System
  [Open Android app settings]                                                   [Action row]
About
  [App version]  0.2.5-beta                                                     [Info row]
  [GitHub]  Source code and releases on GitHub.                                 [Action row]
  [Creator website]  xucenhh.cv                                                 [Action row]
Data
  [Reset settings]  Restore default settings and library sorting.               [Action row]
```

Header subtitle updates to describe the wider scope (e.g. "Appearance, playback, library, and more").

Row components (new, in `SettingsScreen.kt`, matching the existing `SettingsActionRow` card: `Surface` shape `extraLargeIncreased`, `surfaceContainerLow`, 12 dp gutter, 48 dp circular `primaryContainer` leading icon, `titleMediumEmphasized` title, `bodyMedium` onSurfaceVariant description):

- `SettingsSwitchRow`: whole row `toggleable(value, role = Role.Switch)`; trailing `Switch(checked, onCheckedChange = null)` visual; callback sends `onSettingsChange(settings.copy(field = value))`.
- `SettingsThemeRow`: same card layout plus a full-width `SingleChoiceSegmentedButtonRow` of three `SegmentedButton`s ("System", "Light", "Dark", text labels only to fit narrow screens, `SegmentedButtonDefaults.itemShape(index, count)`, Material defaults for shapes/motion) beneath the title; selecting sends `settings.copy(themeMode = …)`.
- `SettingsInfoRow`: same card without click or trailing control; description shows the version string.
- Wallpaper colors row is rendered only when `dynamicColorAvailable` (`Build.VERSION.SDK_INT >= S`) so API < 31 devices do not show a dead toggle.
- Icons: Theme `Palette`, Wallpaper colors `Wallpaper`, Album art colors `ColorLens`, Skip silence `SkipNext`, Headphones disconnect `Headphones`, Hide short clips `Timer`, Excluded folders `FolderOff`, Share logs `BugReport`, Ask to share logs after errors `Feedback`, App version `Info`, GitHub `Code`, Creator website `Public`, Reset settings `RestartAlt`. Existing Open Android app settings keeps `Settings`. All named glyphs exist in `material-icons-extended` (verified except `Info`, which is in core `material-icons`).

`ExcludedFoldersSheet.kt`: `ModalBottomSheet` (same sheet pattern/state API as `AddToPlaylistDrawer`), header title "Excluded folders" and subtitle "Folders hidden from Library, search, and playlists", a `LazyColumn` of selectable rows, and a bottom `FilledTonalButton` "Done". Rows list the union of full-library folders and currently excluded paths (stale excluded paths still appear with zero songs so they can be unchecked), sorted by path with the "Unknown folder" (`null`) path omitted/non-excludable; each row shows leaf name (`path.substringAfterLast('/')`, empty path → "Internal storage"), path label (existing folder labels: `""` → "/"), library song count (existing plurals), and the 28 dp circular indicator from the add-songs picker pattern (outline ring unchecked; filled `primary` with `Check` when excluded); whole row is `toggleable(role = Role.Checkbox)` and each tap immediately updates `excludedFolders` via `onSettingsChange`. Empty state text if no folders exist. Sheet visibility state lives in `SettingsScreen`.

`ResetSettingsDialog.kt`: custom app-surface `Dialog` matching `DeleteSongsDialog` (title "Reset settings?", message listing appearance/playback/library/diagnostics settings and library sorting as reset while playlists, favorites, and the playback queue stay; equal-weight `FilledTonalButton` Cancel + error-colored `Button` Reset). Confirm invokes `onResetSettings` and dismisses.

### About and links

- `appVersion`: `HarmonaApp` computes the version string once via `PackageManager.getPackageInfo(packageName, 0).versionName` (empty fallback), no BuildConfig.
- URLs as non-translatable strings: `url_github` = `https://github.com/xucenh/HarmonaMusicPlayer` (from `git remote`), `url_creator` = `https://xucenhh.cv`.
- `onOpenUrl` in `HarmonaApp` starts `Intent(Intent.ACTION_VIEW, Uri.parse(url))`; failures (e.g. no browser) are caught and logged with `AppLog.warn("Settings", …)` without crashing. No internet permission added.

### Library filtering

`data/LibraryFilter.kt` (pure, JVM-testable):

```kotlin
internal const val SHORT_CLIP_THRESHOLD_MS = 30_000L

internal fun Song.isVisibleInLibrary(settings: AppSettings): Boolean =
    !(settings.hideShortClips && durationMs in 1 until SHORT_CLIP_THRESHOLD_MS) &&
        !(folderPath != null && folderPath in settings.excludedFolders)
```

- Duration `0` (unknown) and `>= 30 s` stay visible; null `folderPath` ("Unknown folder") is never excluded.
- `HarmonaViewModel` holds `allSongs: List<Song>` (full loaded library), `fullPlaylists: List<Playlist>` (latest combine of local + device), and the latest `AppSettings`. `songsById` keeps mapping the full library so the current song, queue, track window, and snapshot restore continue to resolve songs that filters hide.
- On library load success, on delete, and on each settings emission: recompute `Ready.songs = allSongs.filter { it.isVisibleInLibrary(settings) }` preserving order, `hasHiddenSongs = visible.size < allSongs.size`, and `uiState.playlists = fullPlaylists.map { it.copy(songIds = it.songIds.filter { id -> id in visibleIds }) }`. Room/MediaStore data is untouched; turning filters off restores it. `folders: List<FolderCollection>` in `HarmonaUiState` comes from `allSongs.toFolders()` sorted by path (null last) for the excluded-folder picker.
- Device playlists still load with full songs so stored playlist membership stays stable. Local playlist counts and details resolve only visible songs because both the playlist row counts and `PlaylistDetail` use the filtered `playlists` + visible `songs`. `AddSongsScreen` receives visible songs and existing IDs from the filtered playlist; IDs of visible songs are unchanged.
- Search, favorites, albums/artists/genres/folders, and tab counts automatically use the visible `Ready.songs`; selection retention already prunes removed keys.
- `LibraryUiState.Ready` gains `hasHiddenSongs: Boolean = false`. In `LibraryScreen`, when `state.songs.isEmpty()`:
  - `hasHiddenSongs` false → existing empty state ("No music yet" + Refresh).
  - `hasHiddenSongs` true → new filtered-empty `StateMessage` (icon `FilterAltOff`): title "All songs are hidden", body explaining library settings hide every song, primary tonal button "Open settings" that navigates to `AppDestination.Settings` (new `onOpenLibrarySettings` callback from `HarmonaApp` via `navigateTo`).
- A detail view whose collection disappears while open resolves to null and falls back as today; open requests for hidden songs are handled without crashing.

### Playback preferences

- `PlaybackService.onCreate` obtains `(application as HarmonaApplication).settingsRepository`, builds ExoPlayer with `.setHandleAudioBecomingNoisy(initial.pauseWhenHeadphonesDisconnect)`, and after session creation launches a service-owned `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` collecting `settingsRepository.settings`; each emission applies `exoPlayer.skipSilenceEnabled = settings.skipSilence` and `exoPlayer.setHandleAudioBecomingNoisy(settings.pauseWhenHeadphonesDisconnect)` (compiler property setter syntax may vary; both runtime methods exist in Media3 1.11.2). Scope is cancelled in `onDestroy`. Initial emission applies current prefs; no controller/custom-command changes.
- Toggles apply to the current track immediately (skip silence) and future headset/Bluetooth disconnects (becoming-noisy handling).

### Diagnostics log prompt

- `HarmonaApp` shows `LogSharePromptDialog` only when `pendingLogShare && settings.promptLogShare`.
- When the preference is off and a pending share marker exists, a `LaunchedEffect(pendingLogShare, settings.promptLogShare)` calls `AppLog.clearPendingShare(context)` so a stale prompt does not resurface if the preference is re-enabled. Log recording/rotation unchanged; Share logs action remains available.

### Reset settings

- `LibraryPreferencesDao` gets `@Query("DELETE FROM library_sort_prefs") suspend fun clearSortPrefs()`; `LibraryPreferencesRepository` gets `suspend fun clearSorts()`. `HarmonaViewModel.resetLibrarySorts()` launches it guarded and sets `uiState.sorts = emptyMap()` (tab defaults).
- `HarmonaApp`'s `onResetSettings` calls `settingsRepository.reset()` + `viewModel.resetLibrarySorts()`. Dialog copy states what stays. Reset does not touch likes, playlists, playback snapshot, logs, or MediaStore.

### Strings

Add settings strings for section labels (Appearance, Playback, Library, About, Data), row titles/descriptions above, dynamic excluded-folder plurals ("%1$d folder hidden…" / "%1$d folders hidden…"), theme option labels, sheet title/subtitle/empty state, reset dialog copy, `action_done`, `action_reset`, filtered-empty title/body/button, updated Settings subtitle, and non-translatable `url_github`/`url_creator`. Reuse existing `action_cancel`, `action_share_logs`, `settings_open_system_settings`, folder labels/plurals, `action_open_settings` (keep for permission-denied Android settings link).

## Calls made without user input

- Theme choice is an inline three-option segmented control in its card (System / Light / Dark), no dialog.
- Wallpaper colors row is hidden on API < 31 rather than shown disabled.
- Short-clip threshold is fixed at 30 s; unknown duration (0) stays visible; the "Unknown folder" (null path) cannot be excluded.
- Excluded folders picker is a `ModalBottomSheet` with immediate persistence and a Done button; stale excluded paths remain listed so they can be removed.
- Filtering applies to Library, detail views, search, favorites, and playlist counts; underlying playlist membership, likes, queue, and snapshot stay untouched, and the current song/queue may keep a hidden track playing.
- Filters hiding every song show a dedicated "All songs are hidden" state with an "Open settings" action instead of the device-empty state.
- Reset also clears per-tab library sorting; it does not clear the playback snapshot.
- About: App version uses `PackageManager` versionName (BuildConfig stays disabled); GitHub opens the repo URL from `git remote`; Creator website opens `https://xucenhh.cv`; both through the browser.
- Ask-to-share-logs-off clears a pending share marker.
- Settings section order: Appearance, Playback, Library, Diagnostics, System, About, Data.
- New UI glyphs were checked against the bundled `material-icons-extended` jar; `Info` comes from core `material-icons`.

## Verification

- Static (capped Gradle scope): `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`.
- JVM unit tests: pure filter logic — short clip below/at/above threshold, duration 0 kept, excluded folder match, null path kept, combined filters; `ThemeMode`/settings defaults.
- Instrumented tests (updated `SettingsScreenTest` + new tests): sections/rows display; switch toggle emits expected `AppSettings.copy`; theme segmented selection emits expected mode; excluded-folder row opens sheet, toggling a folder emits updated set, Done closes; reset row opens dialog and confirm invokes callback; wallpaper colors row hidden when `dynamicColorAvailable = false`; About actions invoke `onOpenUrl` with expected URLs; existing Share logs / Open Android app settings callbacks still fire.
- Runtime on tinydroid (`./emulator.sh`, `adb -s localhost:5555`; check `adb devices` first): Settings rows render and scroll without clipping; Theme Light/Dark applies immediately incl. system bar icons; wallpaper colors row absent on API 30; album-art colors off/on switches player tint; skip silence and headphones pause toggles persist across app restart; hide short clips hides a short sample track from all tabs (or verify excluded folders live: exclude a folder → songs and counts disappear across Tabs/search/playlists, filtered-empty state appears when all hidden with working "Open settings" button; reset restores songs/sorts/defaults); About GitHub/website rows open browser or fail gracefully when no browser exists; reset dialog restores defaults; prompt-log-share toggle gates the pending prompt; logcat has no `AndroidRuntime` crash.
- Release build not required for behavior; scroll smoothness not affected (Settings is not a hot list).
