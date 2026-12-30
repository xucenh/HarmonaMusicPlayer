package com.xucenh.harmona.rooms

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomJsonTest {
    @Test
    fun parsesAuthAndMeResponses() {
        val auth = RoomJson.parseAuthResponse(
            """{"token":"raw-token","user":{"id":7,"username":"alice"}}""",
        )
        assertEquals("raw-token", auth.token)
        assertEquals(User(7, "alice"), auth.user)

        val user = RoomJson.parseMeResponse("""{"user":{"id":7,"username":"alice"}}""")
        assertEquals(User(7, "alice"), user)
    }

    @Test
    fun parsesRoomSummaryAndList() {
        val room = RoomJson.parseRoomResponse(
            """
            {"room":{
              "id":"ABC123","name":"Chill","owner_id":1,"owner_username":"alice",
              "has_password":true,"queue_count":3,
              "created_at":"2026-12-30T10:00:00Z","updated_at":"2026-12-30T10:00:00Z",
              "is_live":true,"live_members":2
            }}
            """.trimIndent(),
        )
        assertEquals(
            RoomSummary(
                id = "ABC123",
                name = "Chill",
                ownerId = 1L,
                ownerUsername = "alice",
                hasPassword = true,
                queueCount = 3,
                createdAt = "2026-12-30T10:00:00Z",
                updatedAt = "2026-12-30T10:00:00Z",
                isLive = true,
                liveMembers = 2,
            ),
            room,
        )

        val rooms = RoomJson.parseRoomsResponse(
            """
            {"rooms":[
              {"id":"A","name":"One","owner_id":1,"owner_username":"alice",
               "has_password":false,"queue_count":0,"created_at":"t1","updated_at":"t1",
               "is_live":false,"live_members":0},
              {"id":"B","name":"Two","owner_id":1,"owner_username":"alice",
               "has_password":false,"queue_count":1,"created_at":"t2","updated_at":"t2",
               "is_live":true,"live_members":4}
            ]}
            """.trimIndent(),
        )
        assertEquals(listOf("A", "B"), rooms.map { it.id })
        assertEquals(4, rooms[1].liveMembers)
    }

    @Test
    fun parsesRemoteSearchAndImport() {
        val results = RoomJson.parseRemoteSearchResponse(
            """
            {"results":[{
              "video_id":"abc","title":"Song","artist":"Artist","album":"Album",
              "duration_seconds":181,"thumbnail_url":"https://img/thumb.jpg"
            }]}
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                RemoteSearchResult(
                    videoId = "abc",
                    title = "Song",
                    artist = "Artist",
                    album = "Album",
                    durationSeconds = 181L,
                    thumbnailUrl = "https://img/thumb.jpg",
                ),
            ),
            results,
        )

        val imported = RoomJson.parseRemoteImportResponse(
            """
            {"id":42,"title":"Song","artist":"Artist","album":"Album",
             "duration_seconds":181,"ytm_id":"abc","source":"youtube_music",
             "expires_at":"2027-01-01T00:00:00Z"}
            """.trimIndent(),
        )
        assertEquals(
            RemoteTrackResult(
                id = 42L,
                title = "Song",
                artist = "Artist",
                album = "Album",
                durationSeconds = 181L,
                ytmId = "abc",
                source = "youtube_music",
                expiresAt = "2027-01-01T00:00:00Z",
            ),
            imported,
        )
    }

    @Test
    fun parsesSyncSnapshotWithPlaybackAndMembers() {
        val snapshot = RoomJson.parseSyncSnapshot(
            """
            {"type":"sync","server_time":1700000000000,
             "playback":{"track":{"id":1,"title":"T","artist":"A","duration_ms":180000},
                         "position_ms":12345,"playing":true},
             "queue":[{"id":1,"title":"T","artist":"A","duration_ms":180000}],
             "index":0,"members":[{"id":"1","name":"alice"}],"count":1,"self":"1","owner":"1"}
            """.trimIndent(),
        )!!
        assertEquals("sync", snapshot.type)
        assertEquals(1700000000000L, snapshot.serverTime)
        assertEquals(1L, snapshot.playback!!.track!!.id)
        assertEquals(12345L, snapshot.playback!!.positionMs)
        assertTrue(snapshot.playback!!.playing)
        assertEquals(1, snapshot.queue.size)
        assertEquals(1, snapshot.members.size)
        assertEquals("alice", snapshot.members.first().name)
        assertEquals("1", snapshot.self)
        assertEquals("1", snapshot.owner)
        assertFalse(snapshot.closed)
    }

    @Test
    fun parsesNullPlaybackClosedAndIgnoresUnknownTypes() {
        val snapshot = RoomJson.parseSyncSnapshot(
            """{"type":"sync","server_time":100,"playback":null,"queue":[],"index":-1,
                "members":[],"count":0,"closed":true}""",
        )!!
        assertNull(snapshot.playback)
        assertTrue(snapshot.closed)
        assertNull(snapshot.self)
        assertNull(snapshot.owner)
        assertNull(RoomJson.parseSyncSnapshot("""{"type":"pong"}"""))
    }

    @Test
    fun parsesErrorBodyWithRetryAfter() {
        val error = RoomJson.parseError("""{"error":"too many attempts","retry_after_seconds":15}""")
        assertEquals("too many attempts", error.error)
        assertEquals(15, error.retryAfterSeconds)

        val plain = RoomJson.parseError("room not found")
        assertEquals("room not found", plain.error)
        assertNull(plain.retryAfterSeconds)
    }

    @Test
    fun buildsEventAndRequestBodies() {
        assertEvent(RoomJson.eventBody(RoomEvent.Play), "play")
        assertEvent(RoomJson.eventBody(RoomEvent.Pause), "pause")
        val seek = parseObject(RoomJson.eventBody(RoomEvent.Seek(4200L)))
        assertEquals("seek", seek["type"]!!.jsonPrimitive.content)
        assertEquals(4200L, seek["position_ms"]!!.jsonPrimitive.long)
        assertEvent(RoomJson.eventBody(RoomEvent.Next), "next")
        assertEvent(RoomJson.eventBody(RoomEvent.Prev), "prev")
        val jump = parseObject(RoomJson.eventBody(RoomEvent.QueueJump(2)))
        assertEquals("queue_jump", jump["type"]!!.jsonPrimitive.content)
        assertEquals(2, jump["index"]!!.jsonPrimitive.int)
        val remove = parseObject(RoomJson.eventBody(RoomEvent.QueueRemove(1)))
        assertEquals("queue_remove", remove["type"]!!.jsonPrimitive.content)
        assertEquals(1, remove["index"]!!.jsonPrimitive.int)
        val add = parseObject(RoomJson.eventBody(RoomEvent.QueueAdd(99L)))
        assertEquals("queue_add", add["type"]!!.jsonPrimitive.content)
        assertEquals(99L, add["track_id"]!!.jsonPrimitive.long)
        assertEvent(RoomJson.eventBody(RoomEvent.Leave), "leave")

        val create = parseObject(RoomJson.createRoomBody("Chill", "secret1"))
        assertEquals("Chill", create["name"]!!.jsonPrimitive.content)
        assertEquals("secret1", create["password"]!!.jsonPrimitive.content)
        val auth = parseObject(RoomJson.authBody("alice", "password1"))
        assertEquals("alice", auth["username"]!!.jsonPrimitive.content)
        assertEquals("password1", auth["password"]!!.jsonPrimitive.content)
        val rename = parseObject(RoomJson.renameRoomBody("New"))
        assertEquals("New", rename["name"]!!.jsonPrimitive.content)
        val import = parseObject(RoomJson.remoteImportBody("vid"))
        assertEquals("vid", import["video_id"]!!.jsonPrimitive.content)
    }

    @Test
    fun serializesQueueMoveWithFromAndTo() {
        val move = parseObject(RoomJson.eventBody(RoomEvent.QueueMove(from = 3, to = 1)))
        assertEquals("queue_move", move["type"]!!.jsonPrimitive.content)
        assertEquals(3, move["from"]!!.jsonPrimitive.int)
        assertEquals(1, move["to"]!!.jsonPrimitive.int)
    }

    private fun assertEvent(json: String, type: String) {
        val obj = parseObject(json)
        assertEquals(type, obj["type"]!!.jsonPrimitive.content)
    }

    private fun parseObject(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject
}
