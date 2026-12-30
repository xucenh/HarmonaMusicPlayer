# Harmona — Rooms: synced listening with the Harmona service

Date: 2026-12-30

## Intent

Make the Android app the second client of the Harmona web service API. The local MediaStore
Library stays an offline local player. A new top-level **Rooms** view sits between **Library**
and **Settings**: sign in, manage own rooms, join a room by ID (and password when locked), and
control a live room whose playback is driven by the server's authoritative clock. Room audio runs
inside the existing `PlaybackService` (`MediaSessionService` + ExoPlayer) so playback continues
when the Activity is gone, and notification/lock-screen transport controls keep working in room
mode.

## Contract (shared with the web worker)

- Production base URL: `https://harmona.xucenhh.cv`. Release builds always use it and allow HTTPS
  only. Debug builds default to the same URL but accept a Gradle property/env override
  (`harmona.baseUrl` / `HARMONA_BASE_URL`) and a debug-only network security config allows
  cleartext for `localhost`, `127.0.0.1`, and `10.0.2.2` for local testing.
- Auth: opaque bearer token (server stores `sha256(token)`, 30-day TTL). `Authorization: Bearer`
  on JSON API and the room WebSocket; tokens never go in query strings. `POST /api/auth/register`,
  `POST /api/auth/login`, `GET /api/me`, `POST /api/auth/logout`. Any API `401` clears the stored
  session.
- Rooms: `GET /api/rooms`, `POST /api/rooms`, `GET /api/rooms/:id`,
  `POST /api/rooms/:id/rename`, `POST /api/rooms/:id/password`, `POST /api/rooms/:id/unlock`,
  `DELETE /api/rooms/:id` using the `RoomSummary` JSON and validation/error rules from the shared
  contract (usernames 1–32 chars without `\r\n\t` and not `admin`/`administrator`; account
  password 8+ chars and ≤72 UTF-8 bytes; room name 1–60 chars without control chars; non-empty
  room password 6–72 bytes and not only spaces; 409 room cap).
- Room WebSocket: `GET /room/:id/ws` with the bearer header. Pre-upgrade errors: 401, 403 locked,
  404 missing, 409 closed. Server frames are full `sync` snapshots; client events are `play`,
  `pause`, `seek`, `next`, `prev`, `queue_jump`, `queue_remove`, `queue_add` (track id from
  `/api/remote/import`), and `leave`.
- Audio: public `GET /audio/:id` (`audio/mpeg`). Remote search/import:
  `GET /api/remote/search?q=&limit=`, `POST /api/remote/import`.
- JSON errors are `{"error":"..."}`; statuses follow the contract, including `429` with
  `retry_after_seconds` and `Retry-After`.

## Goals

- Add `AppDestination.Rooms` between Library and Settings with a rounded icon and a header that
  matches Library/Settings: fixed curved `surfaceContainer` header, `AppDestinationMenu`, edge-to-
  edge insets, title from `strings.xml`.
- Persist the session (`token`, user id, username) in SharedPreferences; validate it with
  `GET /api/me` on launch and clear it on `401`. Signed-out Rooms shows Sign in / Create account
  dialogs plus Sign out when signed in.
- Signed-in Rooms lists own rooms with name, queue count, lock indicator, live members, pull-to-
  refresh/refresh action, loading/empty/error states, Create room, Join room (ID lookup then
  password when locked via `/api/rooms/:id/unlock` and all 400/403/404/429 errors surfaced), copy
  room ID, and owner rename/set-or-remove password/delete with confirmation.
- Live room screen: connection status, room name, members list/count, now playing with marquee
  title/artist and progress/seek, pill transport controls, queue with tap-to-jump and remove,
  YouTube Music search sheet (`search` → `import` → WS `queue_add`), owner actions, Leave, unlock
  flow, and empty/loading/error states. Material 3 Expressive tokens, animated selection shapes,
  pill buttons, curved header, custom dialogs.
- Room playback lives in `PlaybackService`: the WebSocket connection, snapshot application,
  server-clock normalization/skew, periodic drift correction (0.4 s threshold as on the web),
  and transport interception all run there. UI, notification and lock-screen play/pause/seek/
  next/prev map to WS events; ExoPlayer is driven only by snapshots.

## Non-goals

- No web UI work in this repo; no deploy/push/merge.
- No local-library behavior changes while no room is active.
- No in-app server selection UI in release (debug override is a build property).
- No persistence of a room connection across service/process death; the room remains server-side
  and can be reopened from Rooms.
- No new Room database tables (session lives in SharedPreferences).

## Approaches considered

1. **Service-owned room session + process `RoomPlaybackStore` (chosen).** `PlaybackService`
   owns the OkHttp WebSocket and `RoomPlaybackController`; ExoPlayer stays the MediaSession player
   behind a `ForwardingPlayer` that intercepts transport commands while room mode is active.
   A process-level `RoomPlaybackUiState` flow exposes snapshots/status to the UI. This satisfies
   background playback and lets notification/lock-screen commands translate to WS events instead
   of mutating the player.
2. **Screen/ViewModel-owned WebSocket and ExoPlayer.** Simpler UI wiring but playback dies with
   the Activity and notification/lock-screen controls would fight the server clock. Rejected.
3. **Persist room playback into the local PlaybackSnapshot.** Would overwrite the user's local
   queue/position. Rejected.

## Design

### Networking, JSON and storage

- Add OkHttp (HTTP + WebSocket) and kotlinx.serialization JSON runtime (JsonElement parsing, no
  compiler plugin required). Dependencies live in `gradle/libs.versions.toml`.
- `rooms/RoomJson.kt` parses `RoomSummary`, auth payloads, remote search/import payloads, error
  bodies (`error`, `retry_after_seconds`), and WebSocket `sync` snapshots, and builds request and
  WebSocket event JSON. Parsing is tolerant of omitted optional fields (`playback`, `closed`,
  `self`, `owner`).
- `rooms/HarmonaApi.kt` wraps OkHttp with suspend calls, bearer headers, status mapping to
  `ApiError` (message/status/retryAfter/network), and WebSocket/audio URL builders derived from
  the base URL. No Android `Uri` in the API layer so JVM tests can use MockWebServer.
- `rooms/AuthStore.kt`: `AuthSessionStore` over an `AuthStorage` interface
  (`SharedPreferencesAuthStorage` in production, in-memory fake in tests) exposing
  `StateFlow<AuthSession?>` and `clearIfToken(token)`.
- `rooms/RoomValidation.kt` holds the contract validation rules as pure functions returning
  typed errors so dialogs map them to `strings.xml`.
- `rooms/RoomSync.kt` holds pure clock helpers: skew sample (`localNow - server_time`), running
  minimum skew, server-now projection, target position (playing elapsed / paused frozen, clamped
  to track duration), drift threshold 0.4 s, and the per-snapshot apply plan (track changed, seek
  required, play state).
- `HarmonaApplication` owns the process-wide `AuthSessionStore` and `RoomPlaybackStore`;
  `PlaybackService` and `RoomsViewModel` share them.

### PlaybackService room mode

- `PlaybackService` keeps its existing `ExoPlayer` as the engine but passes a `RoomAwarePlayer`
  (`ForwardingPlayer`) to `MediaSession`. When room mode is active it intercepts play/pause,
  seek, next/prev and default-position commands, forwarding them as WS events, and advertises
  the transport commands so notification/lock-screen controls remain enabled. It ignores local
  shuffle/repeat edits in room mode. Outside room mode it delegates everything unchanged.
- `RoomPlaybackController` (owned by the service, main-thread coroutines) holds:
  - the saved local playback state captured on first joining a room (media items, index,
    position, repeat mode, shuffle mode) — never overwritten while a room is active;
  - the OkHttp WebSocket with the bearer header, bounded exponential reconnect (1 s → 15 s cap)
    for transient failures, and terminal handling for 401 (clear token, leave, restore local),
    403 (locked), 404 (gone), 409/closed snapshot/“room closed” (closed). Terminal room errors
    restore local playback paused and are exposed to the live screen (unlock retry for locked);
  - a 1 s drift-correction tick using the pure sync helpers. Snapshots update the running skew,
    set the current track's `MediaItem` (`/audio/:id`) when the track changes, and align position
    only when the track changed, play/pause flipped, or drift exceeds 0.4 s. Audio always streams
    from the server URL; the local player never invents transport state;
  - periodic snapshot reapplication; snapshots with `playback == null` clear the player audio
    while keeping the room UI state.
- Custom MediaSession commands (`ROOM_JOIN`, `ROOM_LEAVE`, `ROOM_EVENT`) are sent by
  `HarmonaViewModel` through its existing `MediaController` connection. `ROOM_EVENT` carries the
  WS event fields (`type`, `position_ms`, `index`, `track_id`).
- Room mode stops/clears local ExoPlayer media immediately, captures local state once, and on
  leave/closed/401 restores that state paused at its saved position (or clears the player when
  there was no local queue). Leaving sends the `leave` frame and closes the WS.
- Notification: existing foreground media notification and custom actions remain; in room mode
  their play/pause/next/previous commands reach the intercepted `RoomAwarePlayer` and become WS
  events. Room snapshot metadata drives title/artist. `onTaskRemoved` keeps the service alive
  while a room session is active.
- Local surfaces behavior while a room owns the player: the mini player/fullscreen player are
  hidden (mini bar slides away via its existing reveal animation; an expanded player is
  collapsed), and Library local transport is untouched but PlayerHost is not shown. Local
  playback state is restored paused on leave, with its `PlaybackSnapshot` left untouched while
  in the room. Rooms shows an active-room card to return to the live screen until Leave/closed.

### Rooms UI

- `ui/rooms/RoomsScreen.kt` hosts signed-out auth landing, signed-in room list, active-room card,
  and routes to `LiveRoomScreen`. Header uses `headerCurveBackground`, status bar padding, menu
  icon slot, `displaySmallEmphasized` title, trailing refresh action when signed in, and a
  `BackHandler` returning to Library when not inside a live room.
- `ui/rooms/RoomsDialogs.kt` provides custom `Dialog` surfaces (`extraLargeIncreased`, 24 dp
  padding, `headlineSmallEmphasized`, pill fields with transparent indicators, equal-weight
  pill cancel/confirm buttons using `labelLargeEmphasized`): Sign in, Create account (confirm
  password), Create room (name + optional password + confirm), Join room (ID, then password
  step when locked), Rename room, Set/remove room password, Delete room confirmation, and
  locked-room unlock. Errors are animated in/out with `motionScheme.defaultEffectsSpec()`.
- `ui/rooms/LiveRoomScreen.kt` is a stateless/content + preview screen with fixed curved header
  (back, room name, owner overflow menu), connection banner, members chips with count, now
  playing card (marquee title/artist, slider + time, pill transport controls), queue list
  (animated shape/colour selection using `rememberAnimatedShape` + `lerp`, tap = `queue_jump`,
  trailing remove = `queue_remove`), owner actions, Leave pill, and a Material 3
  `ModalBottomSheet` YouTube Music search/import flow. Empty/loading/error/locked/closed states
  are explicit; 401 signs out via the shared session store.
- `rooms/RoomsViewModel.kt` owns auth validation/login/register/logout, rooms list and refresh,
  join lookup/unlock, CRUD callbacks, remote search/import callbacks, live-room target and
  active-room return. All API work runs in `viewModelScope`; callbacks are delivered on main and
  surface `ApiError`. `401` from authenticated calls clears the session.
- `HarmonaViewModel` gains `enterRoom`, `leaveRoom`, `sendRoomEvent` (custom session commands),
  and suppresses local playback state updates/persistence while the service owns room playback.
- All UI text lives in `app/src/main/res/values/strings.xml`; `AppDestination.Rooms` uses
  `R.string.rooms_title` and `Icons.Rounded.Groups`.

## Calls made without user input

- A room session begins when the live room screen opens and ends only on Leave, sign-out, room
  deletion/closed/terminal error, or 401. Back from the live screen returns to Rooms with the
  session still running and an active-room card to return; this keeps background sync alive.
- Delete sends `leave`/closes the WS and restores local playback on the client after the delete
  API succeeds (the server also closes the room).
- Locked rooms owned by the caller open without prompting; non-owners prompted for the password
  call `/api/rooms/:id/unlock` before connecting. A WS 403 while live shows an unlock retry.
- Drift correction threshold is 400 ms (matching the web client). Reconnect backoff is bounded at
  15 s. Position ticker refreshes UI progress every 250 ms; transport state stays server-owned.
- Debug base URL override is a build-time property/env, not an in-app setting; release ignores
  it and uses production HTTPS only.
- `GET /api/me` validation failure due to network (not 401) keeps the stored token and surfaces
  a retryable rooms error instead of signing out.

## Verification

- JVM unit tests: JSON contract parsing/event building; skew/target/drift/apply planner; room
  validation; auth storage; `HarmonaApi` against MockWebServer (headers, bodies, error/429
  mapping, WebSocket/audio URL builders).
- `just check-limited` green.
- Tinydroid runtime against a local stub server only: Rooms destination/menu, signed-out dialogs
  and validation, register/sign-in, room create/list/join/copy/rename/password/delete, live room
  connection, remote search/import → queue add, snapshot playback/seek/controls, queue jump/
  remove, Leave, and local-library regression smoke. Never point at production.
- Background/lock-screen playback cannot be verified on tinydroid (no background execution/lock
  screen); manual physical-phone steps are documented in the plan and final report:
  1. Install a debug build pointed at a local stub/LAN HTTPS or loopback-via-adb-reverse server,
     sign in, create/join a room, add a track, confirm playback.
  2. Press Home / turn screen off; confirm audio continues and the status-bar media notification
     and lock-screen controls show the current room track.
  3. From the lock screen press Pause/Play, Next, Previous (and seek on the lock-screen scrubber
     if shown); confirm the server (stub logs/other client) receives `pause`/`play`/`next`/`prev`/
     `seek` WS events and the state follows the broadcast snapshot, not local state.
  4. Kill the Activity (recents swipe away) while playing; reopen and confirm Rooms shows the
     active room and returning shows the live snapshot; Leave restores the local queue paused.
  5. Rotate/background the app while a room is live; confirm the WS stays connected and member
     count stays 1.
