# Harmona

Android music player built with Jetpack Compose in the newest Google Material Design: **Material 3 Expressive**.

## Project facts

- Single module `:app`, package `com.xucenh.harmona`.
- Kotlin 2.2.10, Jetpack Compose (BOM `2026.02.01`), AGP 9.5.3, compileSdk/targetSdk 37, minSdk 24.
- Entry point: `app/src/main/java/com/xucenh/harmona/MainActivity.kt`.
- Theme: `app/src/main/java/com/xucenh/harmona/ui/theme/` (`HarmonaTheme`).
- R8 keep rules: `app/src/main/keepRules/rules.keep`.
- Version catalog: `gradle/libs.versions.toml`.

## Design rules: Material 3 Expressive

- Use Material 3 components from `androidx.compose.material3`. Material 2 and platform `android.widget` widgets are out.
- Prefer the Expressive surface: `MaterialExpressiveTheme` with an expressive `MotionScheme`, expressive shapes, typography, and token sets, and M3 Expressive components where they fit (button groups, loading indicators, floating toolbars, split buttons, expressive FABs, etc.). Opt in with `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` when an API is still experimental.
- Theme everything through `HarmonaTheme` (dynamic color on Android 12+, fallback schemes otherwise). Colors, typography, and shapes come from `MaterialTheme` tokens; literals stay in `ui/theme/`.
- Every screen is edge-to-edge (`enableEdgeToEdge`) and consumes `Scaffold` / `WindowInsets` padding.
- Motion follows Material motion tokens, not ad-hoc durations or easing.
- **Roundness changes animate; never snap.** Whenever an element changes its border radius or shape between states (e.g., a song row becoming the active track's fully rounded shape), transition it with a transform animation using the theme's motion scheme (`rememberAnimatedShape`). This applies to every roundness change across the app. See [Animation rules](#animation-rules) for show/hide and movement rules.

## Animation rules

- **Nothing pops, snaps, or jumps.** Every appearance, disappearance, show/hide, enter/exit, expand/collapse, selection-mode change, header action swap, or trailing control change must animate smoothly in both directions using `MaterialTheme.motionScheme` tokens (`defaultEffectsSpec()` for fades/crossfades, `defaultSpatialSpec()` for slides, bounds, and shape). Never remove content at the start of an exit or snap visibility with an `if`.
- Keep exiting content composed until its exit animation finishes, and make hidden layers stop accepting touch input.
- Hiding a surface mirrors how it appears: for example, the mini player slides/fades up when shown and slides/fades back down when hidden with the same motion specs.
- Selection visuals (border, tint, number/menu swaps) and the top action-bar swap animate with those same motion tokens; no hardcoded durations or easing.

## UI patterns

- **Action buttons match the player controls.** Buttons in album/detail headers use the same filled tonal icon button style as the player transport controls: each button has its own filled shape (`FilledTonalIconButton`), primary container for secondary actions (shuffle) and tertiary container for the main action (play). Never wrap a row of icon buttons in a shared background/pill container — the background belongs to each button.
- **Album action buttons use the M3 Expressive wavy cookie shape.** Both buttons use `MaterialShapes.Cookie9Sided.toShape()` (morphing to `Cookie12Sided` while pressed via `IconButtonDefaults.shapes`). The play button is larger and sits upper-right; the shuffle button is smaller and sits lower-left with a small gap between them in a diagonal arrangement (a fixed-size `Box` with `TopEnd`/`BottomStart` alignment, not a `Row`).
- **Long single-line titles scroll, they do not truncate.** Titles and artist strings that must stay on one line use `MarqueeText` (`ui/components/MarqueeText.kt`), which pauses, then scrolls the full text in a loop. Used by the player title/artist and the album view title.
- **Album view layout.** Album art fills the top; its bottom fades into `colorScheme.surface`; the album name (single-line, marquee) and song count sit on the fade, with shuffle-play and play buttons beside them on the right. The album's song list starts right below the art and hides per-row artwork (`SongRow(showArtwork = false)`).
- **Artist view layout.** Same hero/fade/action buttons as the album view (using the artist's first song artwork as the image, the artist name as the marquee title, and songs/albums counts as the subtitle). Between the fade and the list are two pill tabs, Songs and Albums. Songs shows `SongRow`s with album art; Albums shows `AlbumRow`s and tapping one opens the album view (back returns to the artist view).
- **Genre view layout.** Genres have no artwork, so the genre hero shows no image or fade: just the genre name (marquee), song count and the shuffle/play buttons as a plain header below the back button, followed by the genre's song list with album art. Tapping a genre row opens the genre view.
- **Concentric rounding.** When a rounded element sits inside a rounded container with a uniform inset, inner radius = outer radius − inset (e.g., mini player bar uses `extraLargeIncreased` 32 dp corners with a 10 dp inset, so the album art uses 22 dp corners for an even gap).
- **Effect fixes apply everywhere.** When fixing or polishing a visual effect (ripple/pressed-state clipping, rounded shapes, animation clipping/overflow, etc.), apply the same fix to every component that uses that effect across the app, not only the component where it was reported (e.g., not only the mini player).
- **Playlist storage and view.** App playlists are Room data (`playlists` + `playlist_songs`). Device playlists from MediaStore (`Audio.Playlists`) are also shown alongside them, read-only and marked "On device" (no "Add songs" pill); use `Playlist.isDevice` and `Playlist.key` so device and app ids never collide. Creating a playlist asks only for a name, then opens the playlist view; the playlist view is the genre-style header (no image) with shuffle/play buttons plus, for app playlists, an "Add songs" pill that opens a multi-select song picker. Playlist song rows show album art; the add-songs picker uses a custom circular indicator instead of stock `Checkbox` (28 dp circle: `outline` ring when unchecked, filled `primary` with `Check` icon when selected, muted `surfaceContainerHighest`/`onSurfaceVariant` with `Check` when already added and disabled), and the whole row uses `selectable(role = Role.Checkbox)`.
- **Dialogs use the app surface pattern.** Do not use stock `AlertDialog` layouts. A custom `Dialog` with `usePlatformDefaultWidth = false` wraps a `Surface(shape = MaterialTheme.shapes.extraLargeIncreased, color = surfaceContainerHigh, tonalElevation = 6.dp)` with 24 dp padding; title uses `headlineSmallEmphasized`; text fields are pill-shaped (`MaterialTheme.shapes.extraLarge`, `surfaceContainerHighest` so it sits lighter than the dialog surface in dark theme, transparent indicators, auto-focus + keyboard, IME Done); actions are a full-width row of equal-weight pill buttons (`FilledTonalButton` cancel + filled `Button` confirm) with `labelLargeEmphasized` text. Example: `NewPlaylistDialog`.
- **Library structure.** The Library title header is fixed; view tabs are fully rounded pill toggles; each tab renders its own list (Tracks, Albums, Artists, Genre, Playlists, Favorite). Rows without a destination stay non-clickable; album/artist/genre/playlist rows open their detail views. On the Playlists tab the header's Shuffle pill is replaced by a "+ New" pill for creating a playlist.
- **Queue drawer and header.** The player opens the queue with the top-right queue icon or by swiping up; there is no bottom peek handle. The queue drawer uses the Library header treatment: `surfaceContainer` header with the same 32 dp curved bottom (`HeaderCurveRadius`), `surface` list background, and an 8 dp top gap (`QueueTopGap`) under the header. The header title is `Queue` with the upcoming-track count ("N tracks up next"). Close via the header chevron, Back, pulling down on the header/empty state, or pulling down on the list from the top; a fling that merely reaches the top stops there, and closing requires a fresh drag starting at the top.
- **Queue timeline and rows.** The queue shows the complete player timeline in order, not just upcoming tracks, and scrolls as one list (no pinned now-playing row); opening positions the list with about two passed tracks above the current track. Tracks before the current media index are passed/disabled rows at 42% opacity, the current track is highlighted with `secondaryContainer` and the primary `Equalizer` icon, and upcoming tracks are normal. Every row — passed, current, and upcoming — has the 6-dot reorder handle on the right side and no remove button; the right-side handle column is the single drag surface for reordering the player timeline, including moving the current track. Row taps seek to and play that track (queue stays open).
- **Queue swipe-to-delete.** Delete only on a leftward push (rightward swipe is ignored). As the track slides left, a separate rounded deletion capsule in `errorContainer` grows from the right edge with a 6 dp gap and shrinks back if the track returns; it is not a full-row background. The `Delete` icon stays pinned to the right end of the red capsule (20 dp inset, `onErrorContainer` tint), not centered. Releasing past the delete threshold (96 dp) or a left fling slides the row out and removes it; removing the current track starts the next track. Reorderable `LazyColumn` rows use positional item keys (wrapping each row in `key(row.key)` for per-row state) so the list does not re-anchor scroll while dragging the first visible row.

## Library data (MediaStore)

- **Version-gate MediaStore APIs.** New Android versions use the newer query path; old phones use the compatible fallback. Never ship one path that only works on new devices.
- **Android 11+ (API 30+)** queries the audio table directly, including the `genre` column (`MediaStore.Audio.AudioColumns.GENRE`). If an OEM provider still rejects it with `IllegalArgumentException`, fall back to the legacy path.
- **Android 10 and older (API < 30)** omit `genre` from the audio projection — MediaProvider throws `Invalid column genre` and the whole library fails to load. Build the song id → genre map from `MediaStore.Audio.Genres` plus `MediaStore.Audio.Genres.Members` (`audio_id`) instead, defaulting missing genres to `R.string.unknown_genre`. Genre enrichment is best-effort and must never fail the song query.
- **Device playlists** query `MediaStore.Audio.Playlists` with `_ID`, `NAME`, `DATE_ADDED`, then each playlist's `Members` URI with `AUDIO_ID` ordered by `PLAY_ORDER`. API 29+ uses the volume-aware `getContentUri(MediaStore.VOLUME_EXTERNAL)` paths; API < 29 uses `EXTERNAL_CONTENT_URI` and `Members.getContentUri("external", id)`. Playlist loading is best-effort and must never fail the song query.

## Conventions

- One screen = one composable plus a stateless content composable and a `@Preview`; hoist state out of content composables.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Add dependencies in `gradle/libs.versions.toml`, reference via `libs.*`.

## Performance

- Judge scroll smoothness on a release build; debug Compose is several times slower on device (no R8, no AOT profile, debug checks).
- Baseline profile `app/src/main/baselineProfiles/baseline-prof.txt` covers `com.xucenh.harmona/**`. Without it ART JIT-compiles app composables during the first scroll (20–70 ms main-thread stalls).
- Artwork is size-bucketed: 192 px `Thumbnail` for list/mini bar, 768 px `Large` for the player. Decoding is capped at 3 concurrent loads and deferred while the library list scrolls (`canLoad`).
- R8 `packageScope` includes app + `androidx.**` + `kotlinx.**`. `kotlin.**` stays out: R8 vertical merging of Kotlin stdlib facades produces an `IllegalAccessError` in release.

## Version control

- `main` is always releasable. Do work on short-lived branches (`feat/…`, `fix/…`, `perf/…`).
- **Every feature gets a new branch, even small ones.** Never work directly on `main`; create a `feat/…`, `fix/…`, or `perf/…` branch for each feature or fix and do all edits there.
- **Commit every change to the branch.** Each logical change is its own commit on the feature branch; do not leave work uncommitted or batch unrelated changes into one commit.
- **Never merge to `main` without the human's say-so.** Do not merge, rebase, or fast-forward the feature branch into `main` (nor push/land it there) until the human explicitly asks you to; leave the branch for the human to review and merge. (Merging to `main` before a release still requires the human's instruction.)
- Conventional Commits: `type(scope): summary` — `feat`, `fix`, `perf`, `refactor`, `docs`, `test`, `chore`. One logical change per commit; body says what and why.
- Never commit `keystore.properties`, keystores, `local.properties`, build output, or IDE user files; they stay in `.gitignore`.
- Cutting a release is a single commit on `main` (version bump + changelog/docs), annotated tag `v<versionName>` on that commit, then push `main` and the tag per [Release](#release).
- Beta versions carry a `-beta` suffix in `versionName` and tag (e.g. `v0.1.0-beta`); release them as GitHub pre-releases.

## Release

- Version lives in `app/build.gradle.kts` (`versionName`, e.g. `0.1.0-beta`; bump `versionCode` each release). Git tags use `v<versionName>`.
- Release APK is signed with `keystore.properties` (repo root, gitignored): `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. The keystore itself lives outside the repo (`~/.android/harmona-release.keystore`). Without the file, release builds fall back to debug signing.
- GitHub release asset name: `Harmona-<versionName>.apk`.

## Device testing (agents)

- **Check for a connected phone first.** Run `adb devices`; a physical phone appears as a non-`emulator-*` serial in `device` state. When one is attached, install and test on it (`adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk`, then `am start`, `logcat`). Do not start an emulator while a phone is connected.
- **No phone connected: ask the user whether an emulator may be used.** Launch `./emulator.sh` only after the user says yes. If the user says no, skip runtime testing; run only the static checks (`assembleDebug`, `testDebugUnitTest`, `lintDebug`) and report that on-device testing was skipped.

## Emulator (agents)

- **When the user approves the emulator, launch it only via `./emulator.sh` from the repo root.** Do not call `$ANDROID_HOME/emulator/emulator`, `avdmanager`, or Android Studio's Device Manager directly, and do not create or hand-edit AVDs.
- The script creates/reuses the low-resource AVD `harmona` (720×1280, 2 cores, SwiftShader GPU, 2048 MB requested guest RAM — the API 37 image raises it to its 4096 MB minimum) and runs it inside a systemd user scope capped at `MemoryHigh=5G` / `MemoryMax=6G`. This machine has ~15 GiB RAM; launching the emulator any other way has frozen the desktop or aborted QEMU in its hang detector.
- Typical emulator flow (use the phone's serial instead of `emulator-5554` when testing on a connected phone):

```sh
./emulator.sh --headless &                    # omit --headless for a visible window
adb wait-for-device
until [ "$(adb -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
./gradlew --max-workers="$JOBS" :app:assembleDebug
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n com.xucenh.harmona/.MainActivity
adb -s emulator-5554 logcat -d | grep -E 'com.xucenh.harmona|AndroidRuntime'
adb -s emulator-5554 emu kill                 # always stop the emulator when done
```

- Flags: `--headless` (no window, for scripted checks), `--recreate` (rebuild AVD config + wipe data), `--gpu host` (hardware GPU fallback; higher host RSS here), `--avd NAME` (launch another AVD with the same low-memory flags), `--no-limit` (disable the systemd memory cap), `--wipe-data` (reset guest data). `--help` lists all options.
- Cold boot takes ~20–35 s (`-no-snapshot`). Close the window, press Ctrl+C, or `adb emu kill` to stop; never leave an emulator running between tasks.

## Build limits

- **Never let a build pin the laptop.** Wrap every Gradle invocation in a transient user systemd scope with CPU, memory, and I/O limits, and run Gradle without a persistent daemon. This applies to every build, test, lint, release, and emulator build:

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
systemd-run --user --scope \
    -p CPUQuota=300% \
    -p CPUWeight=20 \
    -p IOWeight=20 \
    -p MemoryHigh=3500M \
    -p MemoryMax=4G \
    -- nice -n 15 ./gradlew --no-daemon --max-workers="$JOBS" :app:assembleDebug
```

- Include the `CPUQuota=300%`, `CPUWeight=20`, `IOWeight=20`, `MemoryHigh=3500M`, and `MemoryMax=4G` properties; do not run Gradle directly outside the limited scope.
- Keep `--no-daemon` so the build processes exit with the scope, and apply `--max-workers="$JOBS"` to every `./gradlew` invocation.
- Run only one Gradle invocation at a time; never leave builds running in parallel.
- If the laptop still feels taxed, lower `JOBS` to 2 or stop any daemons (`./gradlew --stop`). Do not raise the limits, use `--parallel`, or add higher concurrency/heap settings to `gradle.properties`.

## Checks

```sh
JOBS=$(( $(nproc) / 2 )); [ "$JOBS" -lt 1 ] && JOBS=1; [ "$JOBS" -gt 4 ] && JOBS=4
run_gradle() {
    systemd-run --user --scope \
        -p CPUQuota=300% \
        -p CPUWeight=20 \
        -p IOWeight=20 \
        -p MemoryHigh=3500M \
        -p MemoryMax=4G \
        -- nice -n 15 ./gradlew --no-daemon --max-workers="$JOBS" "$@"
}
run_gradle :app:assembleDebug
run_gradle :app:testDebugUnitTest
run_gradle :app:lintDebug
run_gradle :app:assembleRelease   # for performance checks
```
