# Harmona — liked songs backend

Date: 2026-12-25

## Intent

Make the player's like button persistent: tapping the heart stores the song locally, survives app restarts/process death, and restores its state when the song plays again.

## Goals

- Persist liked song IDs in a small local SQLite database.
- Keep like state in `HarmonaViewModel`, driven by the database's change flow.
- Toggle like/unlike from the existing player heart button; remove the composable-local `rememberSaveable` toggle.
- Keep rapid repeated taps serialized so the final state matches the user's last tap.

## Non-goals

- Liked-songs list, filter, or library UI changes.
- Syncing likes across devices or to the network.
- Preserving likes when a song is removed from MediaStore and re-imported with a new ID.

## Approaches considered

1. **Room (chosen).** One `liked_songs` table, compile-time checked queries, `Flow` observation, and the standard Android SQLite abstraction. Adds Room runtime/compiler and KSP.
2. **`SQLiteOpenHelper` directly.** Fewer dependencies, but manual SQL/cursor code and no compile-time query checking for a single table. Rejected.

## Constraints

- Room `2.8.5`, KSP `2.3.16` (AGP 9 built-in Kotlin compatible).
- Database file `harmona-likes.db`, version 1, app-private storage.
- `Song.id` (MediaStore `_ID`) is the primary key.
- No new runtime permissions; no network.

## Design

- **Schema:** `liked_songs(song_id INTEGER PRIMARY KEY NOT NULL, liked_at INTEGER NOT NULL)`.
- **DAO/Repository:** `LikedSongsRepository` wraps a Room DAO exposing `likedSongIds: Flow<Set<Long>>` and `suspend fun toggle(songId: Long): Boolean`. A `Mutex` serializes read-then-write so concurrent taps cannot race; like inserts/replaces the row with the current timestamp, unlike deletes it.
- **ViewModel:** `HarmonaUiState` gains `likedSongIds: Set<Long>`. The ViewModel collects `likedSongIds` and updates UI state; `toggleLike(songId)` launches `repository.toggle(songId)`.
- **UI:** `PlayerOverlay` takes `liked: Boolean` and `onToggleLike: () -> Unit` from `HarmonaApp`, computed from the current song ID and `uiState.likedSongIds`. This removes the per-composable remembered state.
- **Verification:** unit tests for repository toggle/flow mapping; compile-time Room query validation; on-device like → force-stop → reopen persistence check.
