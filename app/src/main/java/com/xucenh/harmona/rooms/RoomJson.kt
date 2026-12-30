package com.xucenh.harmona.rooms

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

class RoomJsonException(message: String) : Exception(message)

data class RoomErrorBody(
    val error: String?,
    val retryAfterSeconds: Int?,
)

object RoomJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseAuthResponse(text: String): AuthSession {
        val root = parseObject(text, "auth")
        val token = root.string("token")
        if (token.isEmpty()) throw RoomJsonException("Missing auth token")
        val user = root.objectOrNull("user")?.let(::parseUser)
            ?: throw RoomJsonException("Missing auth user")
        return AuthSession(token, user)
    }

    fun parseMeResponse(text: String): User {
        val root = parseObject(text, "me")
        return root.objectOrNull("user")?.let(::parseUser)
            ?: throw RoomJsonException("Missing user")
    }

    fun parseRoomsResponse(text: String): List<RoomSummary> {
        val root = parseObject(text, "rooms")
        val rooms = root["rooms"] as? JsonArray ?: return emptyList()
        return rooms.mapNotNull { element ->
            (element as? JsonObject)?.let(::parseRoomSummary)
        }
    }

    fun parseRoomResponse(text: String): RoomSummary {
        val root = parseObject(text, "room")
        return root.objectOrNull("room")?.let(::parseRoomSummary)
            ?: throw RoomJsonException("Missing room")
    }

    fun parseRoomSummary(element: JsonObject): RoomSummary = RoomSummary(
        id = element.string("id"),
        name = element.string("name"),
        ownerId = element.long("owner_id"),
        ownerUsername = element.string("owner_username"),
        hasPassword = element.bool("has_password"),
        queueCount = element.int("queue_count"),
        createdAt = element.string("created_at"),
        updatedAt = element.string("updated_at"),
        isLive = element.bool("is_live"),
        liveMembers = element.int("live_members"),
    )

    fun parseRemoteSearchResponse(text: String): List<RemoteSearchResult> {
        val root = parseObject(text, "remote search")
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapNotNull { element ->
            (element as? JsonObject)?.let { item ->
                RemoteSearchResult(
                    videoId = item.string("video_id"),
                    title = item.string("title"),
                    artist = item.string("artist"),
                    album = item.string("album"),
                    durationSeconds = item.seconds("duration_seconds"),
                    thumbnailUrl = item.string("thumbnail_url"),
                )
            }
        }
    }

    fun parseRemoteImportResponse(text: String): RemoteTrackResult {
        val root = parseObject(text, "remote import")
        return RemoteTrackResult(
            id = root.longFlexible("id"),
            title = root.string("title"),
            artist = root.string("artist"),
            album = root.string("album"),
            durationSeconds = root.seconds("duration_seconds"),
            ytmId = root.string("ytm_id"),
            source = root.string("source"),
            expiresAt = root.string("expires_at"),
        )
    }

    fun parseSyncSnapshot(text: String): RoomStateSnapshot? {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return null
        if (root.string("type") != "sync") return null
        val playback = when (val playbackElement = root["playback"]) {
            null, JsonNull -> null
            is JsonObject -> RoomPlayback(
                track = playbackElement.objectOrNull("track")?.let(::parseTrack),
                positionMs = playbackElement.long("position_ms"),
                playing = playbackElement.bool("playing"),
            )
            else -> null
        }
        val queue = (root["queue"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.let(::parseTrack) }
        val members = (root["members"] as? JsonArray).orEmpty()
            .mapNotNull { element ->
                (element as? JsonObject)?.let { member ->
                    RoomMember(
                        id = member.string("id"),
                        name = member.string("name"),
                    )
                }
            }
        return RoomStateSnapshot(
            type = "sync",
            serverTime = root.long("server_time"),
            playback = playback,
            queue = queue,
            index = root.int("index", -1),
            members = members,
            count = root.int("count", members.size),
            self = root.stringOrNull("self"),
            owner = root.stringOrNull("owner"),
            closed = root.bool("closed"),
        )
    }

    fun parseError(text: String): RoomErrorBody {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return RoomErrorBody(null, null)
        val root = try {
            json.parseToJsonElement(trimmed) as? JsonObject
        } catch (_: Exception) {
            null
        }
        if (root != null) {
            val error = root.stringOrNull("error")
            val retry = root.intOrNull("retry_after_seconds")
            if (error != null || retry != null) return RoomErrorBody(error, retry)
        }
        return RoomErrorBody(trimmed.take(240), null)
    }

    fun authBody(username: String, password: String): String = buildJsonObject {
        put("username", JsonPrimitive(username))
        put("password", JsonPrimitive(password))
    }.toString()

    fun createRoomBody(name: String, password: String): String = buildJsonObject {
        put("name", JsonPrimitive(name))
        put("password", JsonPrimitive(password))
    }.toString()

    fun renameRoomBody(name: String): String = buildJsonObject {
        put("name", JsonPrimitive(name))
    }.toString()

    fun roomPasswordBody(password: String): String = buildJsonObject {
        put("password", JsonPrimitive(password))
    }.toString()

    fun unlockBody(password: String): String = buildJsonObject {
        put("password", JsonPrimitive(password))
    }.toString()

    fun remoteImportBody(videoId: String): String = buildJsonObject {
        put("video_id", JsonPrimitive(videoId))
    }.toString()

    fun eventBody(event: RoomEvent): String = buildJsonObject {
        when (event) {
            RoomEvent.Play -> put("type", JsonPrimitive("play"))
            RoomEvent.Pause -> put("type", JsonPrimitive("pause"))
            is RoomEvent.Seek -> {
                put("type", JsonPrimitive("seek"))
                put("position_ms", JsonPrimitive(event.positionMs.coerceAtLeast(0L)))
            }
            RoomEvent.Next -> put("type", JsonPrimitive("next"))
            RoomEvent.Prev -> put("type", JsonPrimitive("prev"))
            is RoomEvent.QueueJump -> {
                put("type", JsonPrimitive("queue_jump"))
                put("index", JsonPrimitive(event.index))
            }
            is RoomEvent.QueueRemove -> {
                put("type", JsonPrimitive("queue_remove"))
                put("index", JsonPrimitive(event.index))
            }
            is RoomEvent.QueueMove -> {
                put("type", JsonPrimitive("queue_move"))
                put("from", JsonPrimitive(event.from))
                put("to", JsonPrimitive(event.to))
            }
            is RoomEvent.QueueAdd -> {
                put("type", JsonPrimitive("queue_add"))
                put("track_id", JsonPrimitive(event.trackId))
            }
            RoomEvent.Leave -> put("type", JsonPrimitive("leave"))
        }
    }.toString()

    private fun parseObject(text: String, label: String): JsonObject {
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw RoomJsonException("Invalid $label response JSON")
        }
        return element as? JsonObject
            ?: throw RoomJsonException("Invalid $label response payload")
    }

    private fun parseUser(user: JsonObject): User = User(
        id = user.long("id"),
        username = user.string("username"),
    )

    private fun parseTrack(track: JsonObject): RoomTrack = RoomTrack(
        id = track.longFlexible("id"),
        title = track.string("title"),
        artist = track.string("artist"),
        durationMs = track.long("duration_ms"),
    )

    private fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.string(key: String, default: String = ""): String =
        stringOrNull(key) ?: default

    private fun JsonObject.stringOrNull(key: String): String? {
        val element = this[key] ?: return null
        if (element is JsonNull) return null
        return (element as? JsonPrimitive)?.contentOrNull
    }

    private fun JsonObject.long(key: String, default: Long = 0L): Long {
        val primitive = this[key] as? JsonPrimitive ?: return default
        return primitive.longOrNull ?: primitive.doubleOrNull?.toLong() ?: default
    }

    private fun JsonObject.longFlexible(key: String): Long {
        val primitive = this[key] as? JsonPrimitive
            ?: throw RoomJsonException("Missing $key")
        return primitive.longOrNull
            ?: primitive.contentOrNull?.trim()?.toLongOrNull()
            ?: throw RoomJsonException("Invalid $key")
    }

    private fun JsonObject.int(key: String, default: Int = 0): Int {
        val primitive = this[key] as? JsonPrimitive ?: return default
        return primitive.intOrNull ?: primitive.longOrNull?.toInt() ?: default
    }

    private fun JsonObject.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: default

    private fun JsonObject.seconds(key: String): Long = long(key)

    private fun JsonObject.intOrNull(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.longOrNull?.toInt()
    }
}

private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
