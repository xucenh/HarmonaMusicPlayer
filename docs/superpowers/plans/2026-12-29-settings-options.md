# Settings Options Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. Workspace rules forbid spawning subagents; execute inline in this session.

**Goal:** Add the approved settings options — appearance, playback, library filters, About links, diagnostics prompt, and reset — backed by a SharedPreferences store and wired live through MainActivity, HarmonaApp, HarmonaViewModel, and PlaybackService.

**Architecture:** `AppSettingsRepository` wraps one SharedPreferences file and exposes `StateFlow<AppSettings>`. `MainActivity` collects it for the theme root + edge-to-edge; `HarmonaApp` gates album-art player colors and the log-share prompt and passes data/callbacks to `SettingsScreen`; `HarmonaViewModel` keeps the full library and projects visible songs/playlists/folders from settings; `PlaybackService` collects the same flow and applies ExoPlayer runtime setters. Pure filter helpers in `data/LibraryFilter.kt` are JVM-unit-tested.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose (BOM 2026.12.00), Material 3 Expressive, Media3 ExoPlayer 1.11.2, SharedPreferences, JUnit 4, Compose UI test (`createComposeRule`), AndroidX Activity 1.13 (`enableEdgeToEdge`/`SystemBarStyle`).

**Spec:** `docs/superpowers/specs/2026-12-29-settings-options-design.md`

## Global Constraints

- Material 3 / Material 3 Expressive components and `MaterialTheme` tokens only; `HarmonaTheme` for theming; dialogs use the app surface pattern (custom `Dialog(usePlatformDefaultWidth = false)` with `Surface(extraLargeIncreased, surfaceContainerHigh, tonalElevation 6.dp)`, 24 dp padding, `headlineSmallEmphasized` title, equal-weight pill actions); animation via `MaterialTheme.motionScheme` tokens, no hardcoded durations.
- UI text lives in `app/src/main/res/values/strings.xml`.
- One screen = stateful composable + stateless content composable + `@Preview`; hoist state out of content.
- No new Gradle dependencies. No Room schema change. No network permission.
- Never run Gradle outside the capped scope, one invocation at a time, no daemon:
  ```sh
  run_gradle() {
      JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
      systemd-run --user --scope \
          -p CPUQuota=300% -p CPUWeight=20 -p IOWeight=20 \
          -p MemoryHigh=3500M -p MemoryMax=4G \
          -- nice -n 15 ./gradlew --no-daemon --max-workers="$JOBS" "$@"
  }
  ```
- Work stays on `feat/settings-options` (current branch); one logical conventional commit per task; never merge to `main`. Do not commit `TODO.md`.
- Runtime testing only on tinydroid (`./emulator.sh`, `adb -s localhost:5555`) per `AGENTS.md`; stop it before finishing.
- Commits use the eval `commit` helper (`d = await commit.draft()`, `d.only(...)`, `d.commit(...)`), never `git add`.
- No subagent dispatch.

## Review Focus

1. Duration boundary: clips of 1 s–29 999 ms hide when `hideShortClips` is on; 0 ms (unknown) and exactly 30 000 ms stay visible — pinned by `LibraryFilterTest` (Task 1).
2. Folder exclusion edges: null path ("Unknown folder") is never excludable; root `""` is; a stale excluded path missing from the library still appears in the picker with 0 songs — pinned by `LibraryFilterTest` (Task 1) + `ExcludedFoldersSheetTest` (Task 5).
3. Filtering must not touch stored data or playback: visible projection applies to Library/search/favorites/playlists only; `songsById`, queue, snapshot, Room playlists, and MediaStore stay untouched; hiding every song shows "All songs are hidden" with **Open settings**, not "No music yet" — checks in Task 2 and runtime checklist in Task 6.
4. Theme and system-bar contrast follow the app theme (Light/Dark override), not the system theme, and dynamic color row is absent below API 31 — checks in Task 4 (unit `ThemeMode.isDark`) and Task 6 runtime.
5. Log prompt off must clear a pending share marker so re-enabling does not resurrect a stale prompt — check in Task 6 runtime.

---

### Task 1: Settings model, repository, and pure library filter helpers

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/data/AppSettings.kt`
- Create: `app/src/main/java/com/xucenh/harmona/data/AppSettingsRepository.kt`
- Create: `app/src/main/java/com/xucenh/harmona/data/LibraryFilter.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/HarmonaApplication.kt`
- Test: `app/src/test/java/com/xucenh/harmona/data/AppSettingsTest.kt`
- Test: `app/src/test/java/com/xucenh/harmona/data/LibraryFilterTest.kt`

**Interfaces:**
- Produces:
  - `enum class ThemeMode { System, Light, Dark }` with `val storageValue: String`, `ThemeMode.fromStorage(value: String?): ThemeMode`, `fun ThemeMode.isDark(systemDark: Boolean): Boolean`.
  - `data class AppSettings(themeMode: ThemeMode = ThemeMode.System, dynamicColor: Boolean = true, albumArtColors: Boolean = true, skipSilence: Boolean = false, pauseWhenHeadphonesDisconnect: Boolean = true, hideShortClips: Boolean = false, excludedFolders: Set<String> = emptySet(), promptLogShare: Boolean = true)`.
  - `class AppSettingsRepository(context: Context)` with `val settings: StateFlow<AppSettings>`, `fun set(settings: AppSettings)`, `fun reset()`; `companion object { const val PREFS_NAME = "harmona_settings" }`.
  - `internal const val SHORT_CLIP_THRESHOLD_MS = 30_000L`
  - `internal fun Song.isVisibleInLibrary(settings: AppSettings): Boolean`
  - `internal data class FolderChoice(val path: String, val songCount: Int)`
  - `internal fun excludedFolderChoices(folders: List<FolderCollection>, excludedFolders: Set<String>): List<FolderChoice>`
  - `HarmonaApplication.settingsRepository: AppSettingsRepository`

- [ ] **Step 1: Write the failing JVM unit tests**

`AppSettingsTest.kt`:
```kotlin
package com.xucenh.harmona.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun defaultsPreserveCurrentBehavior() {
        val settings = AppSettings()
        assertEquals(ThemeMode.System, settings.themeMode)
        assertTrue(settings.dynamicColor)
        assertTrue(settings.albumArtColors)
        assertFalse(settings.skipSilence)
        assertTrue(settings.pauseWhenHeadphonesDisconnect)
        assertFalse(settings.hideShortClips)
        assertTrue(settings.excludedFolders.isEmpty())
        assertTrue(settings.promptLogShare)
    }

    @Test
    fun themeModeStorageRoundTripsAndFallsBackToSystem() {
        assertEquals(ThemeMode.System, ThemeMode.fromStorage("system"))
        assertEquals(ThemeMode.Light, ThemeMode.fromStorage("light"))
        assertEquals(ThemeMode.Dark, ThemeMode.fromStorage("dark"))
        assertEquals(ThemeMode.System, ThemeMode.fromStorage("bogus"))
        assertEquals(ThemeMode.System, ThemeMode.fromStorage(null))
    }

    @Test
    fun themeModeDarkResolvesWithSystemDefault() {
        assertTrue(ThemeMode.System.isDark(systemDark = true))
        assertFalse(ThemeMode.System.isDark(systemDark = false))
        assertFalse(ThemeMode.Light.isDark(systemDark = true))
        assertTrue(ThemeMode.Dark.isDark(systemDark = false))
    }
}
```

`LibraryFilterTest.kt` (use `android.net.TestUri` like `FolderCollectionTest`; Song helper copies its remaining fields):
```kotlin
package com.xucenh.harmona.data

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {
    private fun song(id: Long, durationMs: Long, folderPath: String?) = Song(
        id = id, title = "Song $id", artist = "Artist", album = "Album", genre = "Genre",
        albumId = 1L, durationMs = durationMs, dateAddedSeconds = 100L,
        contentUri = TestUri, artworkUri = null, folderPath = folderPath,
    )

    @Test
    fun shortClipThresholdHidesOnlyStrictlyBetweenZeroAndThirtySeconds() {
        val settings = AppSettings(hideShortClips = true)
        assertFalse(song(1, 1_000L, "Music").isVisibleInLibrary(settings))
        assertFalse(song(2, 29_999L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(3, 30_000L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(4, 180_000L, "Music").isVisibleInLibrary(settings))
        assertTrue(song(5, 0L, "Music").isVisibleInLibrary(settings))
    }

    @Test
    fun shortClipsStayVisibleWhenToggleIsOff() {
        assertTrue(song(1, 5_000L, "Music").isVisibleInLibrary(AppSettings()))
    }

    @Test
    fun excludedFolderHidesOnlyMatchingNonNullPaths() {
        val settings = AppSettings(excludedFolders = setOf("Music/Junk", ""))
        assertFalse(song(1, 60_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertFalse(song(2, 60_000L, "").isVisibleInLibrary(settings))
        assertTrue(song(3, 60_000L, "Music/Rock").isVisibleInLibrary(settings))
        assertTrue(song(4, 60_000L, null).isVisibleInLibrary(settings))
    }

    @Test
    fun combinedFiltersHideEachMatchAndKeepOthers() {
        val settings = AppSettings(hideShortClips = true, excludedFolders = setOf("Music/Junk"))
        assertFalse(song(1, 10_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertFalse(song(2, 10_000L, "Music/Rock").isVisibleInLibrary(settings))
        assertFalse(song(3, 60_000L, "Music/Junk").isVisibleInLibrary(settings))
        assertTrue(song(4, 60_000L, "Music/Rock").isVisibleInLibrary(settings))
    }

    @Test
    fun allSongsCanBeHiddenAndNothingIsLeftVisible() {
        val songs = listOf(song(1, 10_000L, "Music/A"), song(2, 60_000L, "Music/B"))
        val settings = AppSettings(hideShortClips = true, excludedFolders = setOf("Music/B"))
        assertEquals(emptyList<Song>(), songs.filter { it.isVisibleInLibrary(settings) })
    }

    @Test
    fun excludedFolderChoicesUnionStalePathsSortsAndOmitsUnknown() {
        val folders = listOf(
            FolderCollection("Music/B", listOf(song(1, 60_000L, "Music/B"), song(2, 60_000L, "Music/B"))),
            FolderCollection("", listOf(song(3, 60_000L, ""))),
            FolderCollection(null, listOf(song(4, 60_000L, null))),
        )
        val choices = excludedFolderChoices(folders, excludedFolders = setOf("Music/Gone"))
        assertEquals(
            listOf(
                FolderChoice("", 1),
                FolderChoice("Music/B", 2),
                FolderChoice("Music/Gone", 0),
            ),
            choices,
        )
    }
}
```

- [ ] **Step 2: Run the JVM tests and watch them fail**

Run: `run_gradle :app:testDebugUnitTest --tests "com.xucenh.harmona.data.AppSettingsTest" --tests "com.xucenh.harmona.data.LibraryFilterTest"`
Expected: FAIL — compilation errors for unresolved `AppSettings`, `ThemeMode`, `isVisibleInLibrary`, `excludedFolderChoices`.

- [ ] **Step 3: Implement the data layer**

`AppSettings.kt`:
```kotlin
enum class ThemeMode(val storageValue: String) {
    System("system"), Light("light"), Dark("dark");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: System
    }
}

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

`LibraryFilter.kt`: implement `SHORT_CLIP_THRESHOLD_MS`, `Song.isVisibleInLibrary` (hidden iff `hideShortClips && durationMs in 1 until SHORT_CLIP_THRESHOLD_MS`, or `folderPath != null && folderPath in excludedFolders`), `FolderChoice`, and `excludedFolderChoices` (map non-null folder paths to counts via `folders.mapNotNull { it.path }`; union with `excludedFolders`; distinct; sorted by path string; missing paths get count 0; null folder path omitted).

`AppSettingsRepository.kt`: SharedPreferences `PREFS_NAME = "harmona_settings"`; read synchronously into `MutableStateFlow(read())`; keys `theme_mode`, `dynamic_color`, `album_art_colors`, `skip_silence`, `pause_on_headphones_disconnect`, `hide_short_clips`, `excluded_folders`, `prompt_log_share`. `set(settings)` returns early if equal to current value, otherwise writes only changed keys with `edit().apply()` (copy `excludedFolders` to a new set when using `putStringSet`) and updates the flow. `reset()` clears prefs, updates the flow to `AppSettings()`. Keep a registered `OnSharedPreferenceChangeListener` in a strong field that re-reads and updates the flow; `read()` maps stored values with `ThemeMode.fromStorage`, boolean defaults matching `AppSettings()`, and copies `getStringSet` via `.orEmpty().toSet()`.

`HarmonaApplication.kt`: add `val settingsRepository: AppSettingsRepository by lazy { AppSettingsRepository(this) }`.

- [ ] **Step 4: Run the JVM tests and watch them pass**

Run: `run_gradle :app:testDebugUnitTest`
Expected: PASS (all existing unit tests + the two new classes).

- [ ] **Step 5: Commit**

Only the five files above: `feat(settings): add app settings store and library filter`.

---

### Task 2: Library projection in ViewModel + filtered-empty Library state + sort reset

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/data/LibraryPreferencesDao.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/data/LibraryPreferencesRepository.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt` (LibraryScreen call only)
- Test: Create `app/src/test/java/com/xucenh/harmona/ui/SettingsProjectionTest.kt`

**Interfaces:**
- Consumes: `AppSettings`, `AppSettingsRepository`, `isVisibleInLibrary`, `HarmonaApplication.settingsRepository` (Task 1).
- Produces:
  - `LibraryUiState.Ready(songs: List<Song>, isRefreshing: Boolean = false, hasHiddenSongs: Boolean = false)`
  - `HarmonaUiState.folders: List<FolderCollection> = emptyList()`
  - `HarmonaViewModel.resetLibrarySorts()`
  - `LibraryScreen` / `LibraryContent` new required parameter `onOpenLibrarySettings: () -> Unit` (placed before `headerMenu` or beside `onOpenSettings`; update the single HarmonaApp call site and any previews/tests).
  - `LibraryPreferencesDao.clearSortPrefs(): Unit` (suspend) and `LibraryPreferencesRepository.clearSorts()`.

- [ ] **Step 1: Write the failing test for the new state fields**

Create `app/src/test/java/com/xucenh/harmona/ui/SettingsProjectionTest.kt`: a JVM test that `LibraryUiState.Ready(listOf(), hasHiddenSongs = true).copy(isRefreshing = true)` keeps `hasHiddenSongs == true`, default `Ready` has `hasHiddenSongs == false`, and `HarmonaUiState().folders` is empty. This pins the new fields' defaults without Android.

- [ ] **Step 2: Run it and watch it fail**

Run: `run_gradle :app:testDebugUnitTest --tests "com.xucenh.harmona.ui.SettingsProjectionTest"`
Expected: FAIL — unresolved `hasHiddenSongs` / `folders`.

- [ ] **Step 3: Implement the ViewModel projection and sort reset**

`LibraryPreferencesDao`: add `@Query("DELETE FROM library_sort_prefs") suspend fun clearSortPrefs()`. `LibraryPreferencesRepository`: add `suspend fun clearSorts() = dao.clearSortPrefs()`. `HarmonaViewModel.resetLibrarySorts()` sets `uiState.sorts = emptyMap()` and launches `libraryPreferencesRepository.clearSorts()` via `launchGuarded`.

`HarmonaViewModel`:
- Add fields `private var allSongs: List<Song> = emptyList()`, `private var fullPlaylists: List<Playlist> = emptyList()`, `private var currentSettings: AppSettings = AppSettings()`, `private val settingsRepository = (application as HarmonaApplication).settingsRepository` (init to `settingsRepository.settings.value`).
- In `init`, add `launchGuarded("observe settings") { settingsRepository.settings.collect { settings -> currentSettings = settings; rebuildLibraryState() } }`.
- Add helper `rebuildLibraryState(becomeReady: Boolean = false)`: compute `visible = allSongs.filter { it.isVisibleInLibrary(currentSettings) }`, `visibleIds` set, `folders = allSongs.toFolders().sortedBy { it.sortKey }`, `playlists = fullPlaylists.map { it.copy(songIds = it.songIds.filter { id -> id in visibleIds }) }`; `_uiState.update` sets `folders`, `playlists`, and `library`: if `becomeReady` → `Ready(songs = visible, hasHiddenSongs = visible.size < allSongs.size)`; else if current is `Ready` → `copy(songs = visible, hasHiddenSongs = visible.size < allSongs.size)`; otherwise keep it. `songsById` continues to map the full library (unchanged).
- Refresh success: assign `allSongs = songs` and call `rebuildLibraryState(becomeReady = true)` instead of `_uiState.update { ... Ready(songs) }`. Keep `devicePlaylists` load using full `songs`.
- Playlists combine collector: store `fullPlaylists = local + device` and call `rebuildLibraryState()` instead of writing raw playlists to `uiState`.
- Settings deletion (`onSongsDeleted`): replace the direct library update with `allSongs = allSongs.filterNot { it.id in deletedIds }` then `rebuildLibraryState()`.
- Permission-missing path in `refreshLibrary`: clear `allSongs = emptyList()` before setting `PermissionRequired` (folders/playlist projection stays consistent; `devicePlaylists` already cleared).

`HarmonaUiState`: add `val folders: List<FolderCollection> = emptyList()`. `LibraryUiState.Ready`: add `val hasHiddenSongs: Boolean = false`.

`LibraryScreen`:
- Add `onOpenLibrarySettings: () -> Unit` to `LibraryScreen` (near `onOpenSettings`) and forward into the Ready empty branch (LibraryContent unchanged).
- In `is LibraryUiState.Ready -> if (state.songs.isEmpty())`: if `state.hasHiddenSongs` render `StateMessage(icon = Icons.Rounded.FilterAltOff, title = stringResource(R.string.library_filtered_empty_title), body = stringResource(R.string.library_filtered_empty_body))` with `FilledTonalButton(onClick = onOpenLibrarySettings) { Text(stringResource(R.string.library_filtered_empty_action)) }`; otherwise existing empty state.
- Add the three strings to `strings.xml`: `library_filtered_empty_title` = `All songs are hidden`; `library_filtered_empty_body` = `Your library settings hide every song. Change or reset the filters in Settings.`; `library_filtered_empty_action` = `Open settings`.

`HarmonaApp`: pass `onOpenLibrarySettings = { navigateTo(AppDestination.Settings) }` to `LibraryScreen`.

- [ ] **Step 4: Compile + run unit tests**

Run: `run_gradle :app:assembleDebug :app:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

`feat(library): filter library by settings and reset sorting`.

---

### Task 3: PlaybackService applies playback settings live

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/playback/PlaybackService.kt`

**Interfaces:**
- Consumes: `HarmonaApplication.settingsRepository`, `AppSettings` (Task 1); ExoPlayer runtime setters verified in Media3 1.11.2: `setSkipSilenceEnabled(boolean)` and `setHandleAudioBecomingNoisy(boolean)`.

- [ ] **Step 1: Apply settings in the service**

In `PlaybackService`:
- Add `private val settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` and obtain `private val settingsRepository: AppSettingsRepository by lazy { (application as HarmonaApplication).settingsRepository }` (imports: `com.xucenh.harmona.HarmonaApplication`, `com.xucenh.harmona.data.AppSettingsRepository`, `kotlinx.coroutines.*`).
- In `onCreate`, before building the player read `val initialSettings = settingsRepository.settings.value` and change `.setHandleAudioBecomingNoisy(true)` to `.setHandleAudioBecomingNoisy(initialSettings.pauseWhenHeadphonesDisconnect)`.
- After `mediaSession` is assigned, launch:
  ```kotlin
  settingsScope.launch {
      settingsRepository.settings.collect { settings ->
          val exoPlayer = mediaSession?.player as? ExoPlayer ?: return@collect
          exoPlayer.skipSilenceEnabled = settings.skipSilence
          exoPlayer.setHandleAudioBecomingNoisy(settings.pauseWhenHeadphonesDisconnect)
      }
  }
  ```
- In `onDestroy`, call `settingsScope.cancel()` before releasing the session.

- [ ] **Step 2: Compile**

Run: `run_gradle :app:assembleDebug`
Expected: PASS (service has no JVM unit test; behavior is exercised in the Task 6 runtime checklist).

- [ ] **Step 3: Commit**

`feat(playback): apply skip silence and headphone pause settings`.

---

### Task 4: Settings-driven theme, edge-to-edge, album-art colors, and log prompt

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/MainActivity.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`

**Interfaces:**
- Consumes: `HarmonaApplication.settingsRepository`, `ThemeMode.isDark` (Task 1), `AppSettings`.
- Produces:
  - `MainActivity` collects settings, calls `HarmonaTheme(darkTheme = settings.themeMode.isDark(isSystemInDarkTheme()), dynamicColor = settings.dynamicColor)`, re-applies `enableEdgeToEdge` with `SystemBarStyle.auto(...) { darkTheme }`, and calls `HarmonaApp(viewModel = viewModel, settings = settings)`.
  - `HarmonaApp(viewModel: HarmonaViewModel = viewModel(), settings: AppSettings)` (Task 5 adds `onSettingsChange` / `onResetSettings`).
  - `PlayerHost(..., albumArtColors: Boolean, ...)`: wraps `PlayerOverlay` in `AlbumColorTheme(song = currentSong)` only when `albumArtColors`, else uses the base theme scheme.

- [ ] **Step 1: MainActivity theme + system bars**

`MainActivity.onCreate` keeps the initial `enableEdgeToEdge()`. Inside `setContent`:
```kotlin
val settingsRepository = (application as HarmonaApplication).settingsRepository
val viewModel: HarmonaViewModel = viewModel()
val settings by settingsRepository.settings.collectAsStateWithLifecycle()
val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
LaunchedEffect(darkTheme) {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
        navigationBarStyle = SystemBarStyle.auto(NavLightScrim, NavDarkScrim) { darkTheme },
    )
}
HarmonaTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
    HarmonaApp(viewModel = viewModel, settings = settings)
}
```
with `android.graphics.Color.TRANSPARENT`, private companion constants `NavLightScrim = 0xE6FFFFFF.toInt()`, `NavDarkScrim = 0x801B1B1B.toInt()`.

- [ ] **Step 2: HarmonaApp gates album-art colors and the log prompt**

- Add `settings: AppSettings` parameter; pass `albumArtColors = settings.albumArtColors` to `PlayerHost`. In `PlayerHost`, hold the overlay in a local `@Composable` lambda and run it inside `AlbumColorTheme(song = currentSong) { ... }` only when `albumArtColors`, otherwise directly.
- Show `LogSharePromptDialog` only when `pendingLogShare && settings.promptLogShare`. Add `LaunchedEffect(pendingLogShare, settings.promptLogShare) { if (pendingLogShare && !settings.promptLogShare) AppLog.clearPendingShare(context) }`.

- [ ] **Step 3: Compile + unit tests**

Run: `run_gradle :app:assembleDebug :app:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 4: Commit**

`feat(theme): apply appearance and diagnostics settings at app root`.

---

### Task 5: Settings UI, remaining wiring, About links, reset, tests, README

**Files:**
- Rewrite: `app/src/main/java/com/xucenh/harmona/ui/settings/SettingsScreen.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/settings/ExcludedFoldersSheet.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/settings/ResetSettingsDialog.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/MainActivity.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `README.md`
- Test: update `app/src/androidTest/java/com/xucenh/harmona/ui/settings/SettingsScreenTest.kt`
- Test: create `app/src/androidTest/java/com/xucenh/harmona/ui/settings/ExcludedFoldersSheetTest.kt`
- Test: create `app/src/androidTest/java/com/xucenh/harmona/ui/settings/ResetSettingsDialogTest.kt`

**Interfaces:**
- Consumes: Task 1-4 APIs (`AppSettings`, `ThemeMode`, `excludedFolderChoices`, `FolderChoice`, `HarmonaUiState.folders`, `resetLibrarySorts`, settings repository, `settings` param in `HarmonaApp`).
- Produces:
  - `SettingsScreen(settings: AppSettings, folders: List<FolderCollection>, appVersion: String, dynamicColorAvailable: Boolean, onSettingsChange: (AppSettings) -> Unit, onShareLogs: () -> Unit, onOpenSystemSettings: () -> Unit, onOpenUrl: (String) -> Unit, onResetSettings: () -> Unit, onBack: () -> Unit, headerMenu: @Composable () -> Unit, modifier: Modifier = Modifier)`; owns `excludedFoldersOpen` and `resetDialogOpen` saveable state and renders `ExcludedFoldersSheet` / `ResetSettingsDialog`.
  - `internal fun SettingsContent(settings, folders, appVersion, dynamicColorAvailable, onSettingsChange, onShareLogs, onOpenSystemSettings, onOpenUrl, onExcludedFoldersClick, onResetClick, headerMenu, modifier = Modifier)` (stateless; row components are private in `SettingsScreen.kt`).
  - `internal fun ExcludedFoldersSheet(folders: List<FolderCollection>, excludedFolders: Set<String>, onToggleFolder: (String) -> Unit, onDismissRequest: () -> Unit, modifier: Modifier = Modifier)` and stateless `internal fun ExcludedFoldersContent(folders: List<FolderCollection>, excludedFolders: Set<String>, onToggleFolder: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier)`.
  - `internal fun ResetSettingsDialog(onDismiss: () -> Unit, onConfirm: () -> Unit)`.
  - `HarmonaApp(viewModel = viewModel(), settings: AppSettings, onSettingsChange: (AppSettings) -> Unit, onResetSettings: () -> Unit)`; MainActivity passes `onSettingsChange = settingsRepository::set`, `onResetSettings = { settingsRepository.reset(); viewModel.resetLibrarySorts() }`.
  - `HarmonaApp` computes `appVersion` (PackageManager `versionName`, empty fallback, `@Suppress("DEPRECATION")`) once via `remember(context)`, and `openUrl(context, url)` via `Intent(Intent.ACTION_VIEW, Uri.parse(url))` catching/logging `AppLog.warn("Settings", ...)`.
  - New string resources (exact names/copy below).

**New/changed strings (`strings.xml`):**
- `settings_subtitle` → `Appearance, playback, library, and more`
- `settings_section_appearance` `Appearance`; `settings_section_playback` `Playback`; `settings_section_library` `Library`; `settings_section_about` `About`; `settings_section_data` `Data`
- `settings_theme_title` `Theme`; `settings_theme_description` `Choose the app's light or dark look.`; `theme_option_system` `System`; `theme_option_light` `Light`; `theme_option_dark` `Dark`
- `settings_wallpaper_colors_title` `Wallpaper colors`; `settings_wallpaper_colors_description` `Use colors from your wallpaper (Android 12 and newer).`
- `settings_album_colors_title` `Album art colors`; `settings_album_colors_description` `Tint the player to match the current album's artwork.`
- `settings_skip_silence_title` `Skip silence`; `settings_skip_silence_description` `Skip silent passages while a track plays.`
- `settings_pause_on_disconnect_title` `Pause when headphones disconnect`; `settings_pause_on_disconnect_description` `Pause playback when a wired or Bluetooth audio device disconnects.`
- `settings_hide_short_clips_title` `Hide short clips`; `settings_hide_short_clips_description` `Hide tracks shorter than 30 seconds from your library.`
- `settings_excluded_folders_title` `Excluded folders`; `settings_excluded_folders_none` `No folders hidden from your library.`; plurals `settings_excluded_folders_count` one `%1$d folder hidden from your library` / other `%1$d folders hidden from your library`
- `settings_prompt_log_share_title` `Ask to share logs after errors`; `settings_prompt_log_share_description` `Show a prompt to share the saved log when something goes wrong.`
- `settings_app_version_title` `App version`
- `settings_github_title` `GitHub`; `settings_github_description` `Source code and releases on GitHub.`
- `settings_creator_website_title` `Creator website`; `settings_creator_website_description` `xucenhh.cv`
- `settings_reset_title` `Reset settings`; `settings_reset_description` `Restore default settings and library sorting.`
- `reset_settings_dialog_title` `Reset settings?`; `reset_settings_dialog_message` `Restore default appearance, playback, library, and diagnostics settings, and reset library sorting? Playlists, favorites, and the playback queue are kept.`
- `action_reset` `Reset`; `action_done` `Done`
- `excluded_folders_sheet_subtitle` `Folders hidden from Library, search, and playlists.`; `excluded_folders_row_subtitle` `%1$s · %2$s`; `excluded_folders_empty_title` `No folders in your library`; `excluded_folders_empty_body` `Refresh your library or add music to see folders here.`
- `url_github` (translatable="false") `https://github.com/xucenh/HarmonaMusicPlayer`; `url_creator` (translatable="false") `https://xucenhh.cv`

- [ ] **Step 1: Write the failing instrumented tests**

Start tinydroid (`./emulator.sh &`, wait for `http://localhost:8080/`, `adb connect localhost:5555`) before running instrumented tests. Write:
- `SettingsScreenTest.kt`: render `SettingsContent` with defaults; assert sections (`settings_section_appearance`, `playback`, `library`, `diagnostics`, `system`, `about`, `data`) and rows (`settings_theme_title`, `settings_skip_silence_title`, `settings_pause_on_disconnect_title`, `settings_hide_short_clips_title`, `settings_excluded_folders_title`, `action_share_logs`, `settings_prompt_log_share_title`, `settings_open_system_settings`, `settings_app_version_title` + `appVersion` text, `settings_github_title`, `settings_creator_website_title`, `settings_reset_title`) exist. Assert callbacks:
  - click Share logs / Open Android app settings → each callback count 1.
  - click `settings_skip_silence_title` / `settings_hide_short_clips_title` / `settings_album_colors_title` → captured `AppSettings.copy` has `skipSilence = true`, `hideShortClips = true`, `albumArtColors = false`.
  - `theme_option_dark` click → `themeMode == ThemeMode.Dark`; `theme_option_light` click → `Light`; initial `theme_option_system` `assertIsSelected()`.
  - `dynamicColorAvailable = false` → `onNodeWithText(settings_wallpaper_colors_title)` does not exist; with true it is displayed and clicking toggles `dynamicColor == false`.
  - `settings.excludedFolders = setOf("Music/A","Music/B")` → text from `settings_excluded_folders_count` with 2 displayed; default → `settings_excluded_folders_none` displayed; clicking row invokes `onExcludedFoldersClick`.
  - click GitHub → `onOpenUrl` receives `context.getString(R.string.url_github)`; Creator website → `url_creator`.
  - click Reset settings → `onResetClick` count 1.
- `SettingsScreenTest` full `SettingsScreen` test: clicking `settings_excluded_folders_title` shows sheet (unique subtitle `excluded_folders_sheet_subtitle` displayed), clicking folder row "A" calls `onSettingsChange` with `excludedFolders == setOf("Music/A")`, clicking `action_done` closes it (subtitle gone); clicking `settings_reset_title` shows `reset_settings_dialog_title`, clicking `action_reset` calls `onResetSettings` once and closes dialog.
- `ExcludedFoldersSheetTest.kt`: render `ExcludedFoldersContent` directly with folders `Music/A` (2 songs), `Music/B` (1 song) and excluded `setOf("Music/A", "Music/Gone")`: assert rows for A/B/Gone display (`folderDisplayName` texts "A", "B", "Gone" and paths, row subtitle includes 0 songs for Gone), A row `assertIsOn()`, B row `assertIsOff()`; click B → `onToggleFolder("Music/B")`; click Done → `onDone` once. Empty render (`folders = emptyList()`, excluded empty) shows `excluded_folders_empty_title`.
- `ResetSettingsDialogTest.kt`: render `ResetSettingsDialog`, assert `reset_settings_dialog_title` and `reset_settings_dialog_message`, click Cancel → `onDismiss`, click Reset → `onConfirm`.

Run: `run_gradle :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.xucenh.harmona.ui.settings.SettingsScreenTest -Pandroid.testInstrumentationRunnerArguments.class=com.xucenh.harmona.ui.settings.ExcludedFoldersSheetTest -Pandroid.testInstrumentationRunnerArguments.class=com.xucenh.harmona.ui.settings.ResetSettingsDialogTest`
Expected: FAIL — compile errors for missing new `SettingsContent` signature / composables. (If the runner only honors one `class` argument, run each class separately.)

- [ ] **Step 2: Implement the Settings UI**

`SettingsScreen.kt`:
- Keep the existing curved `SettingsHeader` (menu slot + `settings_title` + updated subtitle) and section label style. Body: scrollable Column (`top = 8.dp`, `bottom = 128.dp`) where each section is `SettingsSectionLabel` + a Column of rows (`horizontal` padding 12 dp, `Arrangement.spacedBy(12.dp)`), sections separated by 24 dp.
- Sections/rows in order:
  1. Appearance: `SettingsThemeRow` (Palette icon; title/description; `SingleChoiceSegmentedButtonRow` with `ThemeMode.entries` using `SegmentedButton(selected, onClick = { if (mode != selected) onSelect(mode) }, shape = SegmentedButtonDefaults.itemShape(index, count), icon = {})` and `labelLargeEmphasized` text); if `dynamicColorAvailable` → `SettingsSwitchRow(Wallpaper, wallpaper strings, settings.dynamicColor)`; `SettingsSwitchRow(ColorLens, album colors, settings.albumArtColors)`.
  2. Playback: `SettingsSwitchRow(SkipNext, skip silence, settings.skipSilence)`; `SettingsSwitchRow(Headphones, pause on disconnect, settings.pauseWhenHeadphonesDisconnect)`.
  3. Library: `SettingsSwitchRow(Timer, hide short clips, settings.hideShortClips)`; `SettingsActionRow(FolderOff, excluded folders, description = none/plural by `settings.excludedFolders.size`, onClick = onExcludedFoldersClick)`.
  4. Diagnostics: existing Share logs row (`BugReport`, `action_share_logs`, existing description); `SettingsSwitchRow(Feedback, prompt log share, settings.promptLogShare)`.
  5. System: existing Open Android app settings row (`Settings`).
  6. About: `SettingsInfoRow(Info, app version, appVersion)`; `SettingsActionRow(Code, GitHub, description, onClick = { onOpenUrl(githubUrl) })`; `SettingsActionRow(Public, creator website, description, onClick = { onOpenUrl(creatorUrl) })` (read URLs via `stringResource(R.string.url_github/url_creator)`).
  7. Data: `SettingsActionRow(RestartAlt, reset title, reset description, onClick = onResetClick)`.
- Row components reuse the existing card surface (Surface `extraLargeIncreased`, `surfaceContainerLow`, 12 dp gutter via wrapper): `SettingsActionRow` (existing), `SettingsSwitchRow` (`Modifier.clip(shape).toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)` on the Surface modifier; trailing `Switch(checked = checked, onCheckedChange = null)`), `SettingsThemeRow` (card with title row + full-width segmented row), `SettingsInfoRow` (non-clickable card), shared `SettingsIcon` circle container (48 dp, `primaryContainer`).
- Every toggle/theme/segment sends `onSettingsChange(settings.copy(...))`.
- Stateful `SettingsScreen` installs `BackHandler(onBack)`, owns `rememberSaveable` sheet/dialog booleans, renders `ExcludedFoldersSheet` and `ResetSettingsDialog`; `@Preview(widthDp = 390, heightDp = 900)` calls `SettingsContent` with sample `AppSettings()`, sample folder, `appVersion = "0.2.5-beta"`, `dynamicColorAvailable = true`, `AppDestinationMenu(AppDestination.Settings, {})`.

`ExcludedFoldersSheet.kt`:
- `ExcludedFoldersSheet` uses the same `ModalBottomSheet` chrome as `AddToPlaylistDrawer` (sheet state hidden/expanded, `extraLargeIncreased` with square bottom corners, `surfaceContainerHigh`, `tonalElevation = 6.dp`, `dragHandle = null`, zero content insets, `BoxWithConstraints` height 0.82f) and delegates to `ExcludedFoldersContent`.
- `ExcludedFoldersContent`: `navigationBarsPadding()`, `DrawerHandle`, title `settings_excluded_folders_title` (`headlineSmallEmphasized`), subtitle `excluded_folders_sheet_subtitle` (`bodyMedium`, `onSurfaceVariant`), then `LazyColumn` weight 1f using `excludedFolderChoices(folders, excludedFolders)` (Task 1) and bottom `FilledTonalButton` `action_done` full width with 20 dp horizontal padding.
- Row: `Surface(shape = largeIncreased, color = surfaceContainerLow)` with `Modifier.clip(shape).toggleable(selected = excluded, role = Role.Checkbox, onValueChange = { onToggleFolder(choice.path) })`; leading 56 dp `secondaryContainer` rounded-medium box with `Folder` icon; title leaf name (`path.isEmpty()` → `folder_internal_storage`, else `path.substringAfterLast('/')`); subtitle `stringResource(R.string.excluded_folders_row_subtitle, pathLabel, countText)` where `pathLabel` is `folder_root_path` for `""` else path and `countText` is `pluralStringResource(R.plurals.library_collection_song_count, count, count)`; trailing 28 dp circular indicator (outline ring 2 dp when not excluded; filled `primary` with 18 dp `Check` when excluded). Empty choices → centered column with `excluded_folders_empty_title`/`excluded_folders_empty_body` text.
- Icons/columns sorted per `excludedFolderChoices`.

`ResetSettingsDialog.kt`: copy `DeleteSongsDialog` layout (custom `Dialog` `usePlatformDefaultWidth = false`, `Surface` with 24 dp horizontal padding, `extraLargeIncreased`, `surfaceContainerHigh`, `tonalElevation = 6.dp`, 24 dp inner padding): title `reset_settings_dialog_title` (`headlineSmallEmphasized`), message `reset_settings_dialog_message` (`bodyLarge`, `onSurfaceVariant`), actions row with `FilledTonalButton` Cancel (`action_cancel`) and error-colored `Button` (`action_reset`, `labelLargeEmphasized`), both `weight(1f)`.

- [ ] **Step 3: Wire HarmonaApp, MainActivity, README**

- `HarmonaApp` signature becomes `HarmonaApp(viewModel: HarmonaViewModel = viewModel(), settings: AppSettings, onSettingsChange: (AppSettings) -> Unit, onResetSettings: () -> Unit)`. In the Settings destination call `SettingsScreen(settings, folders = uiState.folders, appVersion = remember(context) { appVersionName(context) }, dynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S, onSettingsChange, onShareLogs, onOpenSystemSettings, onOpenUrl = { openUrl(context, it) }, onResetSettings, onBack = { navigateTo(AppDestination.Library) }, headerMenu = { AppDestinationMenu(currentDestination, navigateTo) })`.
- Add private `appVersionName(context)` and `openUrl(context, url)` helpers as in Interfaces.
- `MainActivity`: pass `onSettingsChange = settingsRepository::set`, `onResetSettings = { settingsRepository.reset(); viewModel.resetLibrarySorts() }` to `HarmonaApp`.
- `README.md`: update the "Top-level views and Settings" bullet (Appearance: Theme/Wallpaper colors/Album art colors; Playback: Skip silence/Pause when headphones disconnect; Library: Hide short clips/Excluded folders; Diagnostics: Share logs/Ask to share logs after errors; System: Open Android app settings; About: App version/GitHub/Creator website; Data: Reset settings). Leave Diagnostics instructions unchanged.

- [ ] **Step 4: Run targeted instrumented tests + static checks**

Run: `run_gradle :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.xucenh.harmona.ui.settings.SettingsScreenTest` (repeat for the other two classes if needed), then `run_gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`
Expected: PASS.

- [ ] **Step 5: Commit**

`feat(settings): add preference controls, About links, and reset` (code, strings, tests, README).

---

### Task 6: Full verification, runtime checks, review, and finish

**Files:** no planned source edits; fixes only if checks or review find issues.

- [ ] **Step 1: Static checks after the last edit**

Run with capped scope: `run_gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (one invocation or sequential; never parallel). Expected: all PASS, no new lint errors.

- [ ] **Step 2: Full instrumented test suite on tinydroid**

Ensure tinydroid is running (`./emulator.sh`, `adb connect localhost:5555`), run: `run_gradle :app:connectedDebugAndroidTest`. Expected: all classes PASS (AppDestinationMenuTest, SettingsScreenTest, ExcludedFoldersSheetTest, ResetSettingsDialogTest, ExampleInstrumentedTest).

- [ ] **Step 3: Runtime verification on tinydroid**

Install `app/build/outputs/apk/debug/app-debug.apk`, launch `com.xucenh.harmona/.MainActivity`, verify via UI dump/screenshots/logcat:
- Settings shows all seven sections/rows without clipping; rows scroll above the mini player.
- Theme: Light and Dark apply immediately and persist across relaunch; system bar icon contrast follows chosen theme; System returns to system mode.
- Wallpaper colors row absent on API 30 (tinydroid); Album art colors off/on changes full player tint.
- Skip silence, Pause when headphones disconnect, Hide short clips, Ask to share logs after errors toggles persist across relaunch.
- Library → Hide short clips and Excluded folders: create/locate a short track or exclude the test folder → songs/counts disappear from Songs/Albums/Artists/Genre/Folders/Favorite/Playlists/Search; existing playback queue keeps playing; excluding all folders shows "All songs are hidden" with **Open settings** that opens Settings; Reset settings (dialog confirm) restores songs, defaults, and per-tab sorting; playlists/favorites/queue remain.
- Excluded folders sheet lists full-library folders even after excluding; stale excluded path still listed; Done closes; sheet toggles persist.
- About rows: App version shows versionName; GitHub/Creator website open browser or log warning without crash.
- Log prompt: with preference off, pending share marker is cleared (trigger or preseed `pending_share`, confirm no prompt; re-enable and confirm no stale prompt).
- `adb -s localhost:5555 logcat -d | grep -E 'Harmona|AndroidRuntime'` shows no crashes.

- [ ] **Step 4: Whole-branch self-review**

Review the branch diff from `main` (`git diff main...HEAD` / eval review package) against spec and plan, following `superpowers:requesting-code-review`'s code-reviewer checklist. Fix Critical/Important findings with failing tests first, re-run targeted tests, commit. Record decisions.

- [ ] **Step 5: Finish**

Stop tinydroid (`pkill`/Ctrl+C). Run `git status --short` to confirm only intended files are committed (never commit `TODO.md`). Leave branch `feat/settings-options` for HUMAN to review/merge; never merge to `main`. Invoke `superpowers:finishing-a-development-branch` for the handoff and report checks + rulings.
