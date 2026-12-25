# Liked Songs Backend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Persist the player's like toggle in a lightweight Room database and restore it across app restarts.

**Architecture:** A single `liked_songs` Room table is observed as a `Flow<Set<Long>>` by `LikedSongsRepository`. `HarmonaViewModel` collects it into `HarmonaUiState` and exposes `toggleLike(songId)`. `HarmonaApp` passes the derived current-song like state into `PlayerOverlay`.

**Tech Stack:** Kotlin 2.2, Room 2.8.5, KSP 2.2.10-2.0.2, Coroutines Flow.

**Spec:** `docs/superpowers/specs/2026-12-25-liked-songs-design.md`

## Global Constraints

- Room `2.8.5`, KSP `2.2.10-2.0.2`.
- Database name `harmona-likes.db`, schema version 1.
- No new permissions and no network.
- `Song.id` is the liked-song key.

## Review Focus

- Like → force-stop → restart shows the heart still filled for the same song.
- Unlike persists the same way.
- Rapid double-taps settle on the final toggle state rather than racing.
- Like state follows the current song when Next/Previous changes tracks.
- Release/R8 build still opens the Room database.

## Task 1: Room persistence layer

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/xucenh/harmona/data/LikedSongsDatabase.kt`
- Create: `app/src/main/java/com/xucenh/harmona/data/LikedSongsRepository.kt`
- Test: `app/src/test/java/com/xucenh/harmona/data/LikedSongsRepositoryTest.kt`

**Interfaces:**
- Produces: `LikedSongsDatabase.getInstance(context)`, `LikedSongsDatabase.likedSongsDao()`, `LikedSongsRepository(dao)`, `likedSongIds: Flow<Set<Long>>`, `suspend fun toggle(songId: Long): Boolean`.

- [ ] **Step 1: Add Room runtime/compiler and KSP plugin**

Add version catalog entries and apply `alias(libs.plugins.ksp)`, `implementation(libs.androidx.room.runtime)`, `ksp(libs.androidx.room.compiler)` in the app module.

- [ ] **Step 2: Write failing repository tests**

`LikedSongsRepositoryTest` uses an in-memory fake `LikedSongsDao`:
- `togglingUnlikedSongLikesIt`: `toggle(7L)` returns `true`; `likedSongIds.first()` is `setOf(7L)`.
- `togglingLikedSongUnlikesIt`: after liking, `toggle(7L)` returns `false`; `likedSongIds.first()` is empty.
- `likedSongsAccumulateIndependently`: toggling 7 and 9 yields `setOf(7L, 9L)`.

Run: `./gradlew :app:testDebugUnitTest --tests '*LikedSongsRepositoryTest'`
Expected: compile failure because `LikedSongsRepository`/`LikedSongsDao`/`LikedSongEntity` do not exist.

- [ ] **Step 3: Implement Room entity, DAO, database, and repository**

`LikedSongEntity` maps to `liked_songs` (`song_id`, `liked_at`). `LikedSongsDao` has `observeLikedSongIds(): Flow<List<Long>>`, `isLiked(songId): Boolean`, `like(entity)`, and `unlike(songId)`. `LikedSongsRepository` maps the flow to a set and serializes `toggle` with a `Mutex`.

- [ ] **Step 4: Run repository tests**

Run: `./gradlew :app:testDebugUnitTest --tests '*LikedSongsRepositoryTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

Commit as `feat(data): add Room-backed liked songs repository`.

## Task 2: ViewModel and player wiring

**Files:**
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaViewModel.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/HarmonaApp.kt`
- Modify: `app/src/main/java/com/xucenh/harmona/ui/player/PlayerOverlay.kt`
- Modify: `README.md`

**Interfaces:**
- Consumes: `LikedSongsRepository.likedSongIds`, `LikedSongsRepository.toggle(songId)`.
- Produces: `HarmonaUiState.likedSongIds: Set<Long>`, `HarmonaViewModel.toggleLike(songId: Long)`, `PlayerOverlay(liked, onToggleLike)`.

- [ ] **Step 1: Add liked IDs and toggle to the ViewModel**

Add `likedSongIds: Set<Long> = emptySet()` to `HarmonaUiState`. Construct `LikedSongsRepository` from `LikedSongsDatabase.getInstance(application)`, collect its flow into UI state in `viewModelScope`, and add `toggleLike(songId)` launching `repository.toggle(songId)`.

- [ ] **Step 2: Pass state through the app and player**

In `HarmonaApp`, compute `liked = currentSong?.id?.let { it in uiState.likedSongIds } == true` and pass `liked` plus `onToggleLike = { currentSong?.id?.let(viewModel::toggleLike) }` to `PlayerOverlay`. Remove the local `rememberSaveable` liked state and toggle from `PlayerOverlay`; keep `liked`/`onToggleLike` as parameters.

- [ ] **Step 3: Update README**

Add the liked-songs feature and replace the visual-only limitation with a note that a liked-songs view/filter is not built yet.

- [ ] **Step 4: Run checks**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Verify persistence on device**

Install the signed release APK and verify:
- Like the current song; force-stop the app; relaunch and play the same song — heart is still filled (`Unlike`).
- Tap unlike; force-stop and relaunch — heart is empty (`Like`).
- Like survives switching to another song and back, and Next changes the displayed state to match the new current song.

- [ ] **Step 6: Commit**

Commit as `feat(player): persist like state with liked songs database`.
