# Swipe Navigation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Horizontal swipes move between library tabs, artist tabs, queue tracks, and mini-player tracks with slide transitions.

**Architecture:** `HorizontalPager` drives tab lists; a shared swipe classifier drives player/mini-player track changes; `PlaybackUiState` carries queue bounds and the pending transition direction.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Media3 MediaController, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-26-swipe-navigation-design.md`

## Global Constraints

- No emulator. Install and verify on the connected phone with `adb`.
- No new dependencies.
- Use Material motion scheme specs, not ad-hoc durations/easing.
- Keep UI text in `strings.xml`.

## Review Focus

- Swipe direction is consistent across all four surfaces: left = next tab/track, right = previous.
- A short slow drag or mostly-vertical drag does not trigger navigation.
- Swipe at queue start/end does not restart or fake-transition a track.
- Artist hero scrolls away while tab-swiping moves only the list rows.
- Mini-player swipe never opens the player accidentally; tap still expands.

---

### Task 1: Shared swipe direction classifier

**Files:**
- Create: `app/src/main/java/com/xucenh/harmona/ui/components/SwipeNavigation.kt`
- Test: `app/src/test/java/com/xucenh/harmona/ui/components/SwipeNavigationTest.kt`

**Interfaces:**
- Produces: `internal enum class SwipeDirection { Left, Right }` and `internal fun swipeDirection(dragAmount: Float, velocity: Float, distanceThreshold: Float, velocityThreshold: Float): SwipeDirection?`

- [ ] **Step 1: Write the failing tests**

Tests cover: slow short drag returns `null`; drag past distance returns `Left`/`Right`; fast flick returns `Left`/`Right`; fling velocity wins over an opposite drag.

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests 'com.xucenh.harmona.ui.components.SwipeNavigationTest'`
Expected: FAIL with unresolved `swipeDirection` / `SwipeDirection`.

- [ ] **Step 3: Implement `SwipeNavigation.kt`**

Implement the classifier and a `Modifier.horizontalSwipe(...)` composable helper using `draggable(Orientation.Horizontal)` and density-scaled thresholds.

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests 'com.xucenh.harmona.ui.components.SwipeNavigationTest'`
Expected: PASS.

### Task 2: Playback transition state and previous-track swipe action

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`

**Interfaces:**
- Produces: `TrackChangeDirection { Next, Previous }`; `PlaybackUiState.hasPrevious`, `PlaybackUiState.trackDirection`; `HarmonaViewModel.previousTrack()`.
- Preserves: `HarmonaViewModel.previous()` restart-at-3s behavior; `next()` continues to do nothing at queue end.

- [ ] **Step 1: Add pending direction tracking in `updatePlaybackState`**

Only consume pending direction when the song id actually changes; otherwise preserve the last direction. Set `hasPrevious = player.hasPreviousMediaItem()`.
- [ ] **Step 2: Set pending direction in `next()`, `previousTrack()`, `previous()`, `play()`, `shufflePlay()`**

Only set pending direction when the target media item exists.
- [ ] **Step 3: Compile**

Run: `./gradlew :app:compileDebugKotlin`
Expected: PASS.

### Task 3: Library tab pager

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`

**Interfaces:**
- Consumes: `SwipeDirection` not required; uses Foundation `HorizontalPager`/`rememberPagerState`.
- Produces: library list area pages through all six `LibraryView` entries; tab row follows current page.

- [ ] **Step 1: Replace `selectedView`/single `listState` with pager state + per-page list states**

Keep header fixed. Each page handles its empty state or renders its `LazyColumn`. Reset all list states on `sort` change.
- [ ] **Step 2: Make `ViewTabs` a `LazyRow` and animate the selected pill into view**

On tab click call `pagerState.animateScrollToPage`.
- [ ] **Step 3: Compile**

Run: `./gradlew :app:compileDebugKotlin`
Expected: PASS.

### Task 4: Artist tab pager with fixed sliding content

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/library/LibraryScreen.kt`

**Interfaces:**
- Consumes: `HorizontalPager`, `rememberPagerState`, `ArtistTab`.

- [ ] **Step 1: Replace `ArtistDetail` LazyColumn with header overlay + two-page pager**

Each page starts with a spacer equal to measured header height. The hero + tabs Column translates by the current page's vertical scroll offset. Tab clicks animate to the page. Back button remains fixed.
- [ ] **Step 2: Ensure artwork loading pauses while either the page list or pager scrolls**
- [ ] **Step 3: Compile**

Run: `./gradlew :app:compileDebugKotlin`
Expected: PASS.

### Task 5: Player art and mini player swipe slides

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/MiniPlayerBar.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`

**Interfaces:**
- Consumes: `Modifier.horizontalSwipe`, `PlaybackUiState.trackDirection`, `previousTrack`, `next`.

- [ ] **Step 1: Player art area swipe + direction-aware `AnimatedContent`**

Only the album art slides; title/artist and controls remain outside. Swipe left = `next()`, swipe right = `previousTrack()`.
- [ ] **Step 2: Mini player swipe + direction-aware `AnimatedContent` for art and strings**

Play/pause stays fixed. Tap still expands; horizontal drag changes tracks.
- [ ] **Step 3: Wire `HarmonaApp` callbacks and `trackDirection`**

Pass `onSwipeNext`, `onSwipePrevious`, and `trackDirection` to both surfaces.
- [ ] **Step 4: Build**

Run: `./gradlew :app:assembleDebug`
Expected: PASS.

### Task 6: Verification on phone

- [ ] **Step 1: Run unit tests, lint, and debug build**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.
- [ ] **Step 2: Install on the connected phone**

Run: `adb -s e3824904 install -r app/build/outputs/apk/debug/app-debug.apk`
Expected: Success.
- [ ] **Step 3: Exercise swipes and capture evidence**

Launch the app, swipe each surface left/right, check tab/track changes and slide transitions, and verify the mini player tap and player vertical collapse still work. Record logcat for crashes.
