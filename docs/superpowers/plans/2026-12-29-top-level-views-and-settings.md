# Top-Level Views and Settings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. This workspace forbids spawning subagents, so execute natively. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a general top-level view host with a Library header popup and a Settings view collecting Share logs and Open Android app settings.

**Architecture:** Extend the existing state-based `HarmonaApp` host with an `AppDestination` enum and a top-level `AnimatedContent`. A reusable `AppDestinationMenu` popup drives switching from the Library and Settings headers. `SettingsScreen` is a thin presentational screen over the existing log-share and app-settings callbacks.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 Expressive, Android `BackHandler`, existing `LogSharing`/`AppLog` and Android settings intent.

**Spec:** `docs/superpowers/specs/2026-12-29-top-level-views-and-settings-design.md`

## Global Constraints

- Material 3 / Material 3 Expressive components and `MaterialTheme` tokens only; no new dependencies.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Work stays on `feat/top-level-views-settings`; one logical conventional commit per change; never merge to `main`.
- One screen = one composable plus a stateless content composable and a `@Preview`; hoist state out of content.
- Every Gradle run uses the transient user systemd scope, `--no-daemon`, and `--max-workers` limits from `AGENTS.md`.
- Do not spawn subagents.
- Do not wait for tests between code edits; finish edits, then run the checks once.

## Review Focus

1. Selecting the already-current destination in the popup must dismiss the menu without firing navigation or resetting Library state.
2. Back from Settings must return to Library when the player is collapsed, but the expanded player must consume Back first.
3. Tapping the player title/artist while Settings is visible must switch to Library and open the requested detail, not leave Settings visible.
4. Leaving Library must not leave Search or multi-select state active; the mini player must not hide permanently.
5. Share logs must keep the existing success-dependent pending-marker clear and must remain reachable from the Library Error state; Open Android app settings must remain reachable from the permission-denied recovery link and from Settings.

## File Structure

- Create `app/src/main/java/com/xucenh/harmona/ui/AppDestination.kt` — top-level destinations, labels, icons; single list consumed by the popup and host.
- Create `app/src/main/java/com/xucenh/harmona/ui/AppDestinationMenu.kt` — menu icon and Material 3 Expressive destination popup.
- Create `app/src/main/java/com/xucenh/harmona/ui/settings/SettingsScreen.kt` — stateful Back wrapper, Settings header/content, action rows, preview.
- Modify `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt` — leading header menu slot; remove header Share logs icon and its content-only parameter.
- Modify `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt` — destination state, top-level animated switch, Settings wiring, player-to-Library detail routing.
- Modify `app/src/main/res/values/strings.xml` — destination/menu/Settings strings.
- Modify `README.md` — feature bullet and Diagnostics instructions.
- Create `app/src/androidTest/java/com/xucenh/harmona/ui/AppDestinationMenuTest.kt` — popup open/select/current-item behavior.
- Create `app/src/androidTest/java/com/xucenh/harmona/ui/settings/SettingsScreenTest.kt` — Settings rows and callbacks.

---

### Task 1: Top-level destination model and popup menu

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/AppDestination.kt`
- Create: `app/src/main/java/com/xucenh/harmona/ui/AppDestinationMenu.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/com/xucenh/harmona/ui/AppDestinationMenuTest.kt`

**Interfaces:**
- Consumes: existing `R.string.library_title`; existing Material icons extended dependency.
- Produces:
  - `enum class AppDestination(@StringRes val labelRes: Int, val icon: ImageVector) { Library(R.string.library_title, Icons.Rounded.LibraryMusic), Settings(R.string.settings_title, Icons.Rounded.Settings) }`
  - `@Composable fun AppDestinationMenu(currentDestination: AppDestination, onDestinationSelected: (AppDestination) -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Add destination and menu strings**

In `strings.xml` add `action_open_views` = `Switch view`, `settings_title` = `Settings` (the rest of the Settings copy lands in Task 2).

- [ ] **Step 2: Write the failing menu test**

Create `AppDestinationMenuTest.kt` using `createComposeRule()` and `HarmonaTheme`. Use context strings from `InstrumentationRegistry.getInstrumentation().targetContext.getString(...)`, not hardcoded English. Cover:
- Opening `AppDestinationMenu(currentDestination = AppDestination.Library, ...)` by content description `R.string.action_open_views` shows both `library_title` and `settings_title`; Library is the selected node.
- Clicking `settings_title` invokes `onDestinationSelected(AppDestination.Settings)`, then the popup no longer contains `settings_title`.
- Reopening with Library current and clicking `library_title` leaves the callback at `null` and closes the popup.

Run the class with the capped Gradle scope (`:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.xucenh.harmona.ui.AppDestinationMenuTest`) and expect compilation failure because `AppDestination`/`AppDestinationMenu` do not exist.

- [ ] **Step 3: Implement `AppDestination`**

Create the enum in `ui/AppDestination.kt` with `@StringRes labelRes` and `ImageVector icon`, in order `Library`, `Settings`. Do not add a saver; enums are saveable.

- [ ] **Step 4: Implement `AppDestinationMenu`**

Create `ui/AppDestinationMenu.kt`:
- Hold `expanded` with `remember { mutableStateOf(false) }`; render `IconButton` using `Icons.Rounded.Menu` and content description `R.string.action_open_views`, wrapped with the popup in the caller's `modifier` container `Box`.
- Render `DropdownMenuPopup(expanded, onDismissRequest = { expanded = false })` containing one `DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1))` and `AppDestination.entries.forEachIndexed`.
- Each item is `SelectableDropdownMenuItem` with:
  - `selected = destination == currentDestination`
  - `shapes = MenuDefaults.itemShape(index, AppDestination.entries.size)`
  - `text = { Text(stringResource(destination.labelRes)) }`
  - `leadingIcon = { Icon(destination.icon, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize)) }`
  - `selectedLeadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize)) }`
  - `onClick = { expanded = false; if (destination != currentDestination) onDestinationSelected(destination) }`

Do not add custom animation durations; the Material menu supplies its own open/close transition.

- [ ] **Step 5: Run the menu test**

Run the same targeted `connectedDebugAndroidTest` command on the attached phone and expect PASS.

- [ ] **Step 6: Commit Task 1**

Commit the four files with `feat(navigation): add top-level destination menu`.

---

### Task 2: Settings screen

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/androidTest/java/com/xucenh/harmona/ui/settings/SettingsScreenTest.kt`

**Interfaces:**
- Consumes: `R.string.action_share_logs`; `AppDestinationMenu` is supplied later through `headerMenu`.
- Produces:
  - `@Composable fun SettingsScreen(onShareLogs: () -> Unit, onOpenSystemSettings: () -> Unit, onBack: () -> Unit, headerMenu: @Composable () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun SettingsContent(onShareLogs: () -> Unit, onOpenSystemSettings: () -> Unit, headerMenu: @Composable () -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Add Settings strings**

Add:
- `settings_subtitle` = `Diagnostics and Android app settings`
- `settings_section_diagnostics` = `Diagnostics`
- `settings_share_logs_description` = `Send the saved error log through Android\'s share sheet.`
- `settings_section_system` = `System`
- `settings_open_system_settings` = `Open Android app settings`
- `settings_open_system_settings_description` = `Permissions, notifications, and storage for Harmona.`

Keep existing `action_open_settings` for the permission-denied link.

- [ ] **Step 2: Write the failing Settings content test**

Create `SettingsScreenTest.kt` using `createComposeRule()` and `HarmonaTheme`. Set `SettingsContent(onShareLogs = { shareCount++ }, onOpenSystemSettings = { settingsCount++ }, headerMenu = {})`. Assert `R.string.settings_title`, `R.string.action_share_logs`, and `R.string.settings_open_system_settings` are displayed; click Share logs and Open Android app settings; assert each callback count is `1`. Use target-context strings for text lookup.

Run the class with the capped Gradle scope and expect compilation failure because `SettingsScreen.kt` does not exist.

- [ ] **Step 3: Implement `SettingsScreen.kt`**

Implement:
- `SettingsScreen` wraps `SettingsContent` and installs `BackHandler(onBack = onBack)`.
- `SettingsContent` is a `Column(Modifier.fillMaxSize().background(material.colorScheme.surface))` with:
  - `SettingsHeader`: `Box` using `headerCurveBackground(MaterialTheme.colorScheme.surfaceContainer)`, `statusBarsPadding()`, top padding 16 dp and bottom padding 16 dp; a `Row` with `headerMenu()` then title `R.string.settings_title` using `displaySmallEmphasized` and `weight(1f)`; a subtitle below using `bodyMedium`/`onSurfaceVariant` with 12 dp horizontal padding.
  - A vertically scrolling body with 12 dp horizontal row gutter, bottom content padding 128 dp (clears the mini player), section labels styled `labelLargeEmphasized`/`onSurfaceVariant` under `Diagnostics` and `System`, and one `SettingsActionRow` per section.
- `SettingsActionRow(icon: ImageVector, title: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier)` uses a clickable Material 3 `Surface(onClick = ...)` with `shape = MaterialTheme.shapes.extraLargeIncreased`, `color = surfaceContainerLow`, a 48 dp circular `primaryContainer` icon container, `titleMediumEmphasized` title, and `bodyMedium` description. No toggles, chevrons, or placeholder rows.
- Rows call `onShareLogs` for Share logs (`Icons.Rounded.BugReport`) and `onOpenSystemSettings` for system settings (`Icons.Rounded.Settings`). Pass `icon` content description `null` because the text labels the action.
- `@Preview(widthDp = 390, heightDp = 680, showBackground = true)` renders `HarmonaTheme { SettingsContent(..., headerMenu = { AppDestinationMenu(AppDestination.Settings, {}) }) }`.

- [ ] **Step 4: Run the Settings test**

Run the targeted `SettingsScreenTest` with the capped Gradle scope and expect PASS.

- [ ] **Step 5: Commit Task 2**

Commit the Settings source, strings, and test with `feat(settings): add settings view with existing actions`.

---

### Task 3: Wire top-level host, Library header menu, and docs

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`
- Modify: `README.md`

**Interfaces:**
- Consumes: `AppDestination`, `AppDestinationMenu`, `SettingsScreen`, existing `openAppSettings(context)` and `LogSharing.share`/`AppLog.clearPendingShare`.
- Produces:
  - `LibraryScreen` and `LibraryContent` gain required `headerMenu: @Composable () -> Unit`; `LibraryHeader` gains the same slot before its title.
  - `HarmonaApp` owns saveable `destination: AppDestination`, an `AnimatedContent` between Library and Settings, and routes player detail actions to Library first.

- [ ] **Step 1: Add the Library header menu slot and remove its Share logs icon**

In `LibraryScreen.kt`:
- Add `headerMenu: @Composable () -> Unit` after `onSelectionActiveChange` in `LibraryScreen` and `LibraryContent` (before defaulted parameters); pass it through to `LibraryHeader`.
- In `LibraryHeader`, replace the `onShareLogs` parameter with `headerMenu` and replace the leading title row slot: call `headerMenu()` before the "Library" title, add `Modifier.padding(start = 4.dp)` to the title, keep title `weight(1f)` and the trailing Search `IconButton`.
- Remove the `BugReport` header `IconButton` and the unused `BugReport` import only if no remaining error-state usage needs it. Keep the Error-state `onShareLogs` button and all permission/empty recovery actions unchanged.
- Remove `onShareLogs` from `LibraryContent`'s parameters and call site; retain it on `LibraryScreen` for the Error state.

- [ ] **Step 2: Add the top-level destination host in `HarmonaApp.kt`**

- Add `var destination by rememberSaveable { mutableStateOf(AppDestination.Library) }`.
- Add a `navigateTo` callback: if target differs, clear `searchOpen`/`selectionActive` when leaving Library and assign `destination`; if target is current, do nothing.
- Wrap the existing Library/Search composition inside the existing `SharedTransitionLayout` with an outer `AnimatedContent(targetState = destination, transitionSpec = fadeIn(defaultEffectsSpec()) togetherWith fadeOut(defaultEffectsSpec()), label = "appDestination")`.
  - The Library branch keeps the current search `AnimatedContent` and passes `headerMenu = { AppDestinationMenu(currentDestination, navigateTo) }` to `LibraryScreen` (use `currentDestination` from the animation block for the selected marker). Where the nested content previously used `this@AnimatedContent`, capture the innermost `AnimatedContentScope` in a local value so shared bounds/element scopes stay attached to the search animation.
  - The Settings branch renders `SettingsScreen(onShareLogs = { if (LogSharing.share(context)) AppLog.clearPendingShare(context) }, onOpenSystemSettings = { openAppSettings(context) }, onBack = { navigateTo(AppDestination.Library) }, headerMenu = { AppDestinationMenu(currentDestination, navigateTo) })`.
- Keep `PlayerHost`, drawers, dialogs, and `LogSharePromptDialog` outside the destination `AnimatedContent` unchanged, so the persistent player overlays both destinations.
- In `PlayerHost` callbacks for `onOpenAlbum` and `onOpenArtist`, set `destination = AppDestination.Library`, clear `searchOpen` and `selectionActive`, then set `libraryOpenRequest` as existing code does; keep `playerExpanded = false`.
- Keep `LibraryScreen`'s existing `onShareLogs` wiring for the Error state.

- [ ] **Step 3: Update README**

- Add a feature bullet: top-level views menu on the leading side of the Library header with a popup for Library and Settings, and Settings collecting Share logs and Open Android app settings.
- Update the Diagnostics section instruction from the Library bug icon to **Settings → Share logs**; keep live-log and saved-log details unchanged.

- [ ] **Step 4: Compile and lint**

Run with the capped Gradle scope:
- `:app:assembleDebug` → PASS.
- `:app:testDebugUnitTest` → PASS (no new JVM unit tests; existing coverage must stay green).
- `:app:lintDebug` → PASS with no new errors.

- [ ] **Step 5: Runtime verification on the attached phone**

Build/install debug APK with the capped scope, launch `com.xucenh.harmona/.MainActivity`, and verify through UI inspection/logcat:
- Library header shows menu icon left of title, title, and Search on the right; no bug icon.
- Popup lists Library and Settings, marks current selected, selecting current only dismisses, selecting Settings opens Settings with a fade.
- Settings header shows the menu icon and title; both action rows show section labels and callbacks work (Share logs opens Android share sheet; Open Android app settings opens Harmona's system app-info/settings screen).
- Settings → menu → Library and system Back both return to Library; popup selected marker updates.
- With a song playing, mini player remains over Settings; expanding then Back collapses player without leaving Settings until a second Back returns to Library; tapping title/artist in the player while on Settings lands on the matching Library detail.
- Library tabs, Search, selection mode, and header Share logs in the Error state still behave as before; no stale search/selection overlay remains after switching back.
- `adb logcat -d` shows no `AndroidRuntime` crash for `com.xucenh.harmona`.

- [ ] **Step 6: Commit Task 3**

Commit the host, Library header, and README changes with `feat(navigation): host library and settings views`.

---

### Task 4: Final verification

- [ ] Run the full relevant checks once after the last edit, with the capped Gradle scope:
  - `:app:assembleDebug`
  - `:app:testDebugUnitTest`
  - `:app:lintDebug`
  - `:app:connectedDebugAndroidTest` on the attached phone (all three instrumented tests pass; this covers the new menu and Settings tests plus the existing smoke test).
- [ ] Verify `git status` shows no unintended files; confirm the new commits are on `feat/top-level-views-settings` and nothing merged to `main`.
