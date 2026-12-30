package com.xucenh.harmona.rooms

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HarmonaApiTest {
    private lateinit var server: MockWebServer
    private lateinit var baseUrl: String
    private lateinit var api: HarmonaApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        baseUrl = server.url("/").toString().trimEnd('/')
        api = HarmonaApi(baseUrl, OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun registerPostsCredentialsAndParsesSession() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody("""{"token":"raw-token","user":{"id":1,"username":"alice"}}"""),
        )
        val session = api.register("alice", "password1").success()
        assertEquals("raw-token", session.token)
        assertEquals(User(1L, "alice"), session.user)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/auth/register", request.path)
        assertNull(request.getHeader("Authorization"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("alice", body["username"]!!.jsonPrimitive.content)
        assertEquals("password1", body["password"]!!.jsonPrimitive.content)
    }

    @Test
    fun loginFailureMapsStatusAndErrorMessage() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":"wrong username or password"}"""),
        )
        val error = api.login("alice", "wrong").failure()
        assertEquals(401, error.status)
        assertEquals("wrong username or password", error.message)
        assertEquals("/api/auth/login", server.takeRequest().path)
    }

    @Test
    fun meAndRoomRequestsSendBearerHeader() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"user":{"id":2,"username":"bob"}}"""))
        val me = api.me("tok").success()
        assertEquals(User(2L, "bob"), me)
        assertEquals("Bearer tok", server.takeRequest().getHeader("Authorization"))

        server.enqueue(MockResponse().setBody("""{"rooms":[]}"""))
        val rooms = api.listRooms("tok").success()
        assertEquals(emptyList<RoomSummary>(), rooms)
        val roomsRequest = server.takeRequest()
        assertEquals("/api/rooms", roomsRequest.path)
        assertEquals("Bearer tok", roomsRequest.getHeader("Authorization"))
    }

    @Test
    fun createRoomMapsConflictError() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setBody("""{"error":"You can own at most 100 rooms"}"""),
        )
        val error = api.createRoom("tok", "Chill", "").failure()
        assertEquals("You can own at most 100 rooms", error.message)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/rooms", request.path)
        assertEquals("Bearer tok", request.getHeader("Authorization"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("Chill", body["name"]!!.jsonPrimitive.content)
        assertEquals("", body["password"]!!.jsonPrimitive.content)
    }

    @Test
    fun roomManagementEndpointsUseExpectedMethodsAndPaths() = runBlocking {
        val roomJson = """{"room":{"id":"ABC123","name":"Renamed","owner_id":1,
            "owner_username":"alice","has_password":false,"queue_count":0,
            "created_at":"t","updated_at":"t","is_live":false,"live_members":0}}"""

        server.enqueue(MockResponse().setBody(roomJson))
        val room = api.getRoom("tok", "ABC123").success()
        assertEquals("ABC123", room.id)
        val get = server.takeRequest()
        assertEquals("GET", get.method)
        assertEquals("/api/rooms/ABC123", get.path)

        server.enqueue(MockResponse().setBody(roomJson))
        val rename = api.renameRoom("tok", "ABC123", "Renamed").success()
        assertEquals("Renamed", rename.name)
        val renameRequest = server.takeRequest()
        assertEquals("POST", renameRequest.method)
        assertEquals("/api/rooms/ABC123/rename", renameRequest.path)
        val renameBody = Json.parseToJsonElement(renameRequest.body.readUtf8()).jsonObject
        assertEquals("Renamed", renameBody["name"]!!.jsonPrimitive.content)

        server.enqueue(MockResponse().setBody(roomJson))
        api.setRoomPassword("tok", "ABC123", "").success()
        val passwordRequest = server.takeRequest()
        assertEquals("/api/rooms/ABC123/password", passwordRequest.path)
        val passwordBody = Json.parseToJsonElement(passwordRequest.body.readUtf8()).jsonObject
        assertEquals("", passwordBody["password"]!!.jsonPrimitive.content)

        server.enqueue(MockResponse().setResponseCode(204))
        api.deleteRoom("tok", "ABC123").success()
        val deleteRequest = server.takeRequest()
        assertEquals("DELETE", deleteRequest.method)
        assertEquals("/api/rooms/ABC123", deleteRequest.path)

        server.enqueue(MockResponse().setResponseCode(204))
        api.logout("tok").success()
        val logoutRequest = server.takeRequest()
        assertEquals("POST", logoutRequest.method)
        assertEquals("/api/auth/logout", logoutRequest.path)
    }

    @Test
    fun unlockMapsRateLimitRetryAfter() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Retry-After", "17")
                .setBody("""{"error":"too many attempts","retry_after_seconds":42}"""),
        )
        val firstError = api.unlockRoom("tok", "ABC123", "secret").failure()
        assertEquals(429, firstError.status)
        assertEquals("too many attempts", firstError.message)
        assertEquals(42, firstError.retryAfterSeconds)
        val unlockRequest = server.takeRequest()
        assertEquals("/api/rooms/ABC123/unlock", unlockRequest.path)
        val body = Json.parseToJsonElement(unlockRequest.body.readUtf8()).jsonObject
        assertEquals("secret", body["password"]!!.jsonPrimitive.content)

        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Retry-After", "9")
                .setBody("""{"error":"too many attempts"}"""),
        )
        val secondError = api.unlockRoom("tok", "ABC123", "secret").failure()
        assertEquals(9, secondError.retryAfterSeconds)
        server.takeRequest()
        Unit
    }

    @Test
    fun remoteSearchEncodesQueryAndImportPostsVideoId() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"results":[{"video_id":"v1","title":"T","artist":"A","album":"Al",
                   "duration_seconds":10,"thumbnail_url":"https://x/t.jpg"}]}""",
            ),
        )
        val results = api.searchRemote("tok", "rock roll", limit = 5).success()
        assertEquals("v1", results.single().videoId)
        val searchRequest = server.takeRequest()
        assertEquals(
            "/api/remote/search?q=rock%20roll&limit=5",
            searchRequest.path,
        )
        assertEquals("GET", searchRequest.method)

        server.enqueue(
            MockResponse().setBody(
                """{"id":9,"title":"T","artist":"A","album":"Al","duration_seconds":10,
                   "ytm_id":"v1","source":"youtube_music","expires_at":"t"}""",
            ),
        )
        val imported = api.importRemote("tok", "v1").success()
        assertEquals(9L, imported.id)
        val importRequest = server.takeRequest()
        assertEquals("POST", importRequest.method)
        assertEquals("/api/remote/import", importRequest.path)
        val body = Json.parseToJsonElement(importRequest.body.readUtf8()).jsonObject
        assertEquals("v1", body["video_id"]!!.jsonPrimitive.content)
    }

    @Test
    fun networkFailureIsReportedAsNetworkError() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val error = api.me("tok").failure()
        assertTrue(error.isNetworkError)
    }

    @Test
    fun websocketRequestAndAudioUrlUseBaseUrlWithBearer() {
        val request = api.roomWebSocketRequest("ABC123", "tok")
        assertEquals("GET", request.method)
        assertEquals("/room/ABC123/ws", request.url.encodedPath)
        assertEquals("Bearer tok", request.header("Authorization"))
        assertFalse(request.url.isHttps)

        assertEquals("$baseUrl/audio/42", api.audioUrl(42L))
    }

    private fun <T> ApiResult<T>.success(): T = when (this) {
        is ApiResult.Success -> value
        is ApiResult.Failure -> throw AssertionError("Expected success, got $error")
    }

    private fun ApiResult<*>.failure(): ApiError = when (this) {
        is ApiResult.Failure -> error
        is ApiResult.Success -> throw AssertionError("Expected failure, got $value")
    }
}
