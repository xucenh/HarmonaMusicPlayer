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
- **Playlist storage and view.** Playlists are Room data (`playlists` + `playlist_songs`); device MediaStore playlists are not read or shown. Creating a playlist asks only for a name, then opens the playlist view; the playlist view is the genre-style header (no image) with shuffle/play buttons plus an "Add songs" pill that opens a multi-select song picker with a search field. Playlist song rows show album art; the add-songs picker uses a custom circular indicator instead of stock `Checkbox` (28 dp circle: `outline` ring when unchecked, filled `primary` with `Check` icon when selected, muted `surfaceContainerHighest`/`onSurfaceVariant` with `Check` when already added and disabled), and the whole row uses `selectable(role = Role.Checkbox)`. Playlist detail sorts by Playlist order (default, the saved order), Title, Artist, Album, or Newly added. In Playlist order, long-pressing a song starts a drag reorder; releasing a long-press without moving toggles selection. Other sorts keep long-press selection and disable dragging. App playlists support creating, adding songs, removing songs, deleting, and reordering within the playlist.
- **Dialogs use the app surface pattern.** Do not use stock `AlertDialog` layouts. A custom `Dialog` with `usePlatformDefaultWidth = false` wraps a `Surface(shape = MaterialTheme.shapes.extraLargeIncreased, color = surfaceContainerHigh, tonalElevation = 6.dp)` with 24 dp padding; title uses `headlineSmallEmphasized`; text fields are pill-shaped (`MaterialTheme.shapes.extraLarge`, `surfaceContainerHighest` so it sits lighter than the dialog surface in dark theme, transparent indicators, auto-focus + keyboard, IME Done); actions are a full-width row of equal-weight pill buttons (`FilledTonalButton` cancel + filled `Button` confirm) with `labelLargeEmphasized` text. Example: `NewPlaylistDialog`.
- **Library structure.** The Library title header is fixed; view tabs are fully rounded pill toggles; each tab renders its own list (Tracks, Albums, Artists, Genre, Playlists, Favorite). Rows without a destination stay non-clickable; album/artist/genre/playlist rows open their detail views. On the Playlists tab the header's Shuffle pill is replaced by a "+ New" pill for creating a playlist.
- **Queue drawer and header.** The player opens the queue with the top-right queue icon or by swiping up; there is no bottom peek handle. The queue drawer uses the Library header treatment: `surfaceContainer` header with the same 32 dp curved bottom (`HeaderCurveRadius`), `surface` list background, and an 8 dp top gap (`QueueTopGap`) under the header. The header title is `Queue` with the upcoming-track count ("N tracks up next"). Close via the header chevron, Back, pulling down on the header/empty state, or pulling down on the list from the top; a fling that merely reaches the top stops there, and closing requires a fresh drag starting at the top.
- **Queue timeline and rows.** The queue shows the complete player timeline in order, not just upcoming tracks, and scrolls as one list (no pinned now-playing row); opening positions the list with about two passed tracks above the current track. Tracks before the current media index are passed/disabled rows at 42% opacity, the current track is highlighted with `secondaryContainer` and the primary `Equalizer` icon and morphs to a fully rounded pill shape on both ends (`rememberAnimatedShape` from `largeIncreased` to `CircleShape`, colors lerping in lockstep with the theme motion spec; no snapping when a row becomes or stops being current), and upcoming tracks are normal. Every row — passed, current, and upcoming — has the 6-dot reorder handle on the right side and no remove button; the right-side handle column is the single drag surface for reordering the player timeline, including moving the current track. Row taps seek to and play that track (queue stays open). The shared queue components live in `ui/player/QueueComponents.kt` (`QueueList`, `QueueRow`, `QueueEmptyState`, `QueuePullState`) and are used unchanged by both the player queue drawer and the room queue tab, so the design stays unified.
- **Queue swipe-to-delete.** Delete only on a leftward push (rightward swipe is ignored). As the track slides left, a separate rounded deletion capsule in `errorContainer` grows from the right edge with a 6 dp gap and shrinks back if the track returns; it is not a full-row background. The `Delete` icon stays pinned to the right end of the red capsule (20 dp inset, `onErrorContainer` tint), not centered. Releasing past the delete threshold (96 dp) or a left fling slides the row out and removes it; removing the current track starts the next track. Reorderable `LazyColumn` rows use positional item keys (wrapping each row in `key(row.key)` for per-row state) so the list does not re-anchor scroll while dragging the first visible row.
- **Room view and drawer.** The live room screen shows Now Playing at the top under the room header (the header subtitle is only "Room <id>", no listener count), then the Up Next track (the queue item after `index`), then up to three listener chips (with You/Owner badges) followed by an "N more listeners" chip when there are more than three; tapping it opens the drawer on the Listeners tab. At the bottom is the drawer head: two rounded pill tabs, Queue and Listeners. Tapping a tab or dragging the head up opens the shared full-screen drawer, whose curved header repeats the same two pills plus the close chevron and, on the Queue tab, an add-from-YouTube-Music action. The Queue tab uses `QueueList` (room tracks show placeholder art, `snapshot.index` is the current row): tap jumps (`queue_jump`), swipe-left removes (`queue_remove`), drag reorder sends `queue_move`, and add opens the YouTube Music sheet (`queue_add`). The Listeners tab lists the room members with the same chips. Room actions (owner rename/password/delete and Leave room) live in the room header menu. Room queue tracks are display-only from the server; there is no local title/artist edit.

## Library data (MediaStore)

- **Version-gate MediaStore APIs.** New Android versions use the newer query path; old phones use the compatible fallback. Never ship one path that only works on new devices.
- **Android 11+ (API 30+)** queries the audio table directly, including the `genre` column (`MediaStore.Audio.AudioColumns.GENRE`). If an OEM provider still rejects it with `IllegalArgumentException`, fall back to the legacy path.
- **Android 10 and older (API < 30)** omit `genre` from the audio projection — MediaProvider throws `Invalid column genre` and the whole library fails to load. Build the song id → genre map from `MediaStore.Audio.Genres` plus `MediaStore.Audio.Genres.Members` (`audio_id`) instead, defaulting missing genres to `R.string.unknown_genre`. Genre enrichment is best-effort and must never fail the song query.

## Conventions

- One screen = one composable plus a stateless content composable and a `@Preview`; hoist state out of content composables.
- UI text lives in `app/src/main/res/values/strings.xml`.
- Add dependencies in `gradle/libs.versions.toml`, reference via `libs.*`.

## Performance

- Judge scroll smoothness on a release build; debug Compose is several times slower on device (no R8, no AOT profile, debug checks).
- Baseline profile `app/src/main/baselineProfiles/baseline-prof.txt` covers `com.xucenh.harmona/**`. Without it ART JIT-compiles app composables during the first scroll (20–70 ms main-thread stalls).
- Artwork is size-bucketed: 192 px `Thumbnail` for list/mini bar, 768 px `Large` for the player. Decoding is capped at 3 concurrent loads and deferred while the library list scrolls (`canLoad`).
- R8 `packageScope` includes app + `androidx.**` + `kotlinx.**`. `kotlin.**` stays out: R8 vertical merging of Kotlin stdlib facades produces an `IllegalAccessError` in release.

## Development with ovnfs

The project root is the user's folder; **all development happens in an ovnfs checkout** so the root stays untouched. Do not edit files, build, or run git-mutating commands in the project root.

- **Open a checkout from the project root:** `ovnfs new --name harmona-<task>` prints its path under `~/Workspace/Projects/checkouts/`; `cd` into it and do all edits, builds, tests, and commits there. Names are lowercase and unique (`ovnfs ls` lists checkouts).
- **Branch in the checkout:** `git switch -c feat/<topic>` (or `fix/…`, `perf/…`), then commit there as usual. The checkout has a private git directory; commits stay in it until you bring them back.
- **Bring commits back without touching the root files:** from the project root, `ovnfs apply <name> --branch <branch>` creates or updates `<branch>` in the root repository; the root stays on `main` with its files unchanged, for the human to review and merge.
- **Never `ovnfs land`** unless the human asks for the merge: it fast-forwards the root's checked-out branch and writes its files into the root — that is merging to `main`. `ovnfs apply <name>` without `--branch` merges uncommitted edits into the root; use it only when the human wants uncommitted changes.
- `ovnfs diff <name> -p` shows the checkout's changes. If the root's `main` moved since the checkout opened, run `git fetch <project-root> main && git rebase FETCH_HEAD` inside the checkout before applying. On conflict markers from `ovnfs apply`, `ovnfs pull <name>` merges the root's newer files into the checkout: resolve there, then apply again.
- Once `ovnfs apply <name> --branch <branch>` succeeded, remove the checkout: `ovnfs rm <name>`.
- `local.properties` and `keystore.properties` are local-class paths, read through from the root until the checkout writes them, so builds work unchanged; build output and `.gradle/` stay in the checkout. Commands "from the repo root" in this file run from the checkout root.
- Never `git worktree add`, `git clone`, or `cp -r` the project for a second copy — use an ovnfs checkout.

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
- **Every release ships two ABI-split APKs** — one for 32-bit ARM (`armeabi-v7a`, "ARMv7") and one for 64-bit ARM (`arm64-v8a`, "ARM64"). `splits.abi` in `app/build.gradle.kts` enables the split, includes only those two ABIs, and sets `isUniversalApk = false`; never ship a universal APK. `just release-limited` builds both:
  - `app/build/outputs/apk/release/app-armeabi-v7a-release.apk`
  - `app/build/outputs/apk/release/app-arm64-v8a-release.apk`
- GitHub release asset names: `Harmona-<versionName>-armeabi-v7a.apk` and `Harmona-<versionName>-arm64-v8a.apk` (copy/rename the Gradle outputs when attaching). Attach both assets to every GitHub release and list both SHA-256 hashes in the release notes.
- Verify each APK carries only its own ABI's native libs (`unzip -l <apk> | grep lib/`): `armeabi-v7a` has `lib/armeabi-v7a/` only, `arm64-v8a` has `lib/arm64-v8a/` only.
- Install a release build on a device with `just install-release <serial>`; it reads `ro.product.cpu.abi` and installs the matching APK (`arm64-v8a` or `armeabi-v7a`).

## Device testing (agents)

- **Runtime testing runs on tinydroid** (Android 11 / API 30; see [Tinydroid (agents)](#tinydroid-agents)). Start it with `just emulator` (or `./emulator.sh`), install the debug APK with `just install` on `localhost:5555`, and test there.
- **Automated interaction needs the debug build.** Tinydroid only allows `input`, `uiautomator dump`, `monkey`, and similar tools in debuggable apps. A release build can be installed, launched, screenshotted (`screencap`), and read via `logcat`, but not tapped or dumped; test release builds manually on the http://localhost:8080 page.
- **Target tinydroid explicitly.** `just` adb recipes default to `localhost:5555` (after `just connect`); use `just adb ...` / `just shell ...` for arbitrary commands (raw adb equivalent: `adb -s localhost:5555 ...`). A physical phone may also be attached (`just devices`, non-tinydroid serial); leave it untouched unless the user asks for phone testing.
- **If tinydroid cannot run** (e.g. another instance is running and must not be stopped, or the user says to skip runtime testing), run only the static checks (`just check-limited`) and report that runtime testing was skipped.

## Tinydroid (agents)

- **Launch it only via `just emulator` or `./emulator.sh` from the repo root.** Do not call the Android SDK emulator, `avdmanager`, or Android Studio's Device Manager; the old AVD setup is no longer used. The script wraps the `tinydroid` binary installed at `~/.local/opt/tinydroid/tinydroid` (on PATH as `~/.local/bin/tinydroid`, v0.11.4).
- What it is: Android 11 (API 30) in one process, ~200 MB memory budget (set by `emulator.sh` via `--budget 200`), no VM/KVM, arm64-v8a native libraries only, no Google Play/services, no camera/microphone/location/Bluetooth/NFC/sensors, no JDWP debugger. One app at a time: leaving an app via Home/Back stops it (returning cold-starts it). Only one tinydroid runs per computer.
- Data and storage live next to the binary: apps and their data in `~/.local/opt/tinydroid/storage/data`, shared storage in `~/.local/opt/tinydroid/storage/storage/emulated/0` (`/sdcard` in the device).
- Typical flow (`just devices` may also list the same device as `emulator-5554`; always target `localhost:5555`):

```sh
just emulator &                               # default: http://localhost:8080, --net, --no-stats, --adb
until curl -fsS -o /dev/null http://localhost:8080/; do sleep 1; done
just connect
just build-limited                            # limited build (agents' default)
just uninstall 2>/dev/null || true            # release and debug keys differ
just install
just launch
just logs                                     # live logcat: Harmona + AndroidRuntime
just screenshot                               # saves /tmp/harmona.png
just ui-dump                                  # debug build only
just adb shell input tap X Y                  # debug build only
# stop tinydroid with Ctrl+C or by killing `just emulator`
```

Other adb helpers: `just install <serial>` / `just install-release`, `just stop`, `just restart`, `just clear-data`, `just pull-log`, `just adb ...`, `just shell ...`. Every recipe takes the serial from `ANDROID_SERIAL` when set; without it they target `localhost:5555` (tinydroid).

Stop tinydroid when done; never leave it running between tasks (it holds the single-instance lock).

- Flags: `./emulator.sh` (or `just emulator`) runs `tinydroid --serve 8080 --net --no-stats --adb --budget 200`; `--port PORT` (or `--serve PORT`) changes the screen port, `--offline` blocks the network, `--no-adb` disables adb. All other arguments pass through to tinydroid (`--app FILE`, `--share DIR`, `--size WxH`, `--dpi N`, `--locale CC`, `--fps N`, `--gl gpu|cpu`, `--budget MB` to override the 200 MB default, `--no-jit`, `--safe-writes`, `--data DIR`); `./emulator.sh --help` and `tinydroid --help` list them (`just emulator -- --share /path/to/music`).
- **Music library testing.** Tinydroid's MediaStore indexes `/sdcard`, reads tags (title, artist, album, genre, duration, album art) from MP3, AAC/M4A, FLAC, and Opus files, and indexes `.m3u` files as MediaStore playlists (Harmona does not read device playlists). Use either `./emulator.sh --share /path/to/music` (the host folder appears as `/sdcard/Computer`) or copy tracks into `~/.local/opt/tinydroid/storage/storage/emulated/0/Music/`. Keep the test set small (a handful of tracks) so the first library load stays quick. `READ_EXTERNAL_STORAGE` is granted to apps that declare it, so the permission screen is skipped. Sample tracks are installed in `~/.local/opt/tinydroid/storage/storage/emulated/0/Music/HarmonaTest/`; inspect the store with `adb -s localhost:5555 shell content query --uri content://media/external/audio/media --projection _id:title:artist:album`.
- **Sound goes to the browser page.** Tinydroid decodes and mixes audio but streams PCM over the `--serve` page's WebSocket; the browser plays it only after the first click on the page. With no page open/clicked, ExoPlayer still plays and the position advances (logcat shows `Codec: decoder for OMX.tinydroid.<codec>.decoder`), but nothing is audible on the host.
- **Verified working** (Harmona 0.2.5-beta debug + release): MediaStore songs/albums/artists/genres/folders and album art; MP3, AAC (.m4a), FLAC, Opus playback; play/pause, next/previous, seek, shuffle, repeat, favorites; queue (tap-to-play, swipe-left remove, drag reorder); app playlists (create, add, remove, delete, reorder); search, sorting, multi-select, song menu; Settings → Share logs (tinydroid Share sheet → Save to Files writes `harmona.log` to `/sdcard/Download`) and Open Android app settings (tinydroid per-app dialog); deleting a song (`RecoverableSecurityException` → tinydroid `Allow` dialog); media notification with prev/pause/next in the status-bar shade; favorites, playlists, sort, and queue/position restored across `am force-stop`.
- **Limitations that affect Harmona:**
  - **No background execution — background playback cannot be tested.** Sending Harmona to Home/Back stops playback and the next launch cold-starts the app (saved queue/position restore paused). The media notification works while Harmona is on screen, but tinydroid has no lock screen. The "Always run in the background" switch in tinydroid's app-settings dialog only answers `PowerManager.isIgnoringBatteryOptimizations`; it does not keep apps alive. Use a physical phone for background/lock-screen playback.
  - No `dumpsys notification` service (check the status-bar shade visually) and no `media` shell binary (query MediaStore with `content query`).
  - Release builds are not automatable (see [Device testing (agents)](#device-testing-agents)).

## Build limits

- **Agents use the limited `just` recipes by default.** Run every build, test, lint, and release through `just build-limited`, `just test-limited`, `just lint-limited`, `just check-limited`, `just release-limited`, or `just gradle-limited <tasks>`. They wrap `./gradlew --no-daemon --max-workers=…` in a transient user systemd scope with CPU, memory, and I/O limits.
- **Never let a build pin the laptop.** Do not run the plain recipes (`just build`, `just release`, `just test`, `just lint`, `just check`, `just gradle`) or raw `./gradlew` unless the user explicitly asks for an unrestricted build — the plain recipes intentionally apply no limits and are for human use.
- The limited recipe applies `CPUQuota=300%`, `CPUWeight=20`, `IOWeight=20`, `MemoryHigh=3500M`, `MemoryMax=4G`, and `nice -n 15`; `--max-workers` is half of `nproc`, clamped to 1–4 (the wrapper lives in `justfile`'s `gradle-limited` recipe). Do not weaken these properties, drop `--no-daemon`, or add `--parallel`/higher concurrency/heap settings to `gradle.properties`.
- Run only one Gradle invocation at a time; never leave builds running in parallel.
- If the laptop still feels taxed, stop any daemons (`./gradlew --stop`); do not raise the limits.

## Checks

```sh
just build-limited            # :app:assembleDebug
just test-limited             # :app:testDebugUnitTest
just lint-limited             # :app:lintDebug
just check-limited            # all three in one Gradle invocation
just release-limited          # :app:assembleRelease (for performance checks)
```
