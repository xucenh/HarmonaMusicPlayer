package com.xucenh.harmona.rooms

import com.xucenh.harmona.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class HarmonaApi(
    baseUrl: String = BuildConfig.BASE_URL,
    val okHttpClient: OkHttpClient = defaultClient(),
) {
    private val baseHttpUrl: HttpUrl = baseUrl.trim().removeSuffix("/").toHttpUrl()

    suspend fun register(username: String, password: String): ApiResult<AuthSession> =
        postJson(
            url("api", "auth", "register"),
            RoomJson.authBody(username, password),
            token = null,
            parse = RoomJson::parseAuthResponse,
        )

    suspend fun login(username: String, password: String): ApiResult<AuthSession> =
        postJson(
            url("api", "auth", "login"),
            RoomJson.authBody(username, password),
            token = null,
            parse = RoomJson::parseAuthResponse,
        )

    suspend fun me(token: String): ApiResult<User> =
        getJson(
            url("api", "me"),
            token = token,
            parse = RoomJson::parseMeResponse,
        )

    suspend fun logout(token: String): ApiResult<Unit> =
        execute(
            Request.Builder()
                .url(url("api", "auth", "logout"))
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody(jsonMediaType))
                .build(),
        ) { }

    suspend fun listRooms(token: String): ApiResult<List<RoomSummary>> =
        getJson(
            url("api", "rooms"),
            token = token,
            parse = RoomJson::parseRoomsResponse,
        )

    suspend fun createRoom(token: String, name: String, password: String): ApiResult<RoomSummary> =
        postJson(
            url("api", "rooms"),
            RoomJson.createRoomBody(name, password),
            token = token,
            parse = RoomJson::parseRoomResponse,
        )

    suspend fun getRoom(token: String, roomId: String): ApiResult<RoomSummary> =
        getJson(
            url("api", "rooms", roomId),
            token = token,
            parse = RoomJson::parseRoomResponse,
        )

    suspend fun renameRoom(token: String, roomId: String, name: String): ApiResult<RoomSummary> =
        postJson(
            url("api", "rooms", roomId, "rename"),
            RoomJson.renameRoomBody(name),
            token = token,
            parse = RoomJson::parseRoomResponse,
        )

    suspend fun setRoomPassword(
        token: String,
        roomId: String,
        password: String,
    ): ApiResult<RoomSummary> =
        postJson(
            url("api", "rooms", roomId, "password"),
            RoomJson.roomPasswordBody(password),
            token = token,
            parse = RoomJson::parseRoomResponse,
        )

    suspend fun unlockRoom(token: String, roomId: String, password: String): ApiResult<Unit> =
        postJson(
            url("api", "rooms", roomId, "unlock"),
            RoomJson.unlockBody(password),
            token = token,
            parse = { },
        )

    suspend fun deleteRoom(token: String, roomId: String): ApiResult<Unit> =
        execute(
            Request.Builder()
                .url(url("api", "rooms", roomId))
                .header("Authorization", "Bearer $token")
                .delete()
                .build(),
        ) { }

    suspend fun searchRemote(
        token: String,
        query: String,
        limit: Int = 10,
    ): ApiResult<List<RemoteSearchResult>> {
        val endpoint = url("api", "remote", "search").newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("limit", limit.toString())
            .build()
        return getJson(endpoint, token, RoomJson::parseRemoteSearchResponse)
    }

    suspend fun importRemote(token: String, videoId: String): ApiResult<RemoteTrackResult> =
        postJson(
            url("api", "remote", "import"),
            RoomJson.remoteImportBody(videoId),
            token = token,
            parse = RoomJson::parseRemoteImportResponse,
        )

    fun roomWebSocketRequest(roomId: String, token: String): Request =
        Request.Builder()
            .url(
                baseHttpUrl.newBuilder()
                    .addPathSegment("room")
                    .addPathSegment(roomId)
                    .addPathSegment("ws")
                    .build(),
            )
            .header("Authorization", "Bearer $token")
            .build()

    fun audioUrl(trackId: Long): String =
        baseHttpUrl.newBuilder()
            .addPathSegment("audio")
            .addPathSegment(trackId.toString())
            .build()
            .toString()

    private fun url(vararg segments: String): HttpUrl {
        val builder = baseHttpUrl.newBuilder()
        segments.forEach(builder::addPathSegment)
        return builder.build()
    }

    private suspend fun <T> getJson(
        url: HttpUrl,
        token: String,
        parse: (String) -> T,
    ): ApiResult<T> = execute(
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build(),
        parse,
    )

    private suspend fun <T> postJson(
        url: HttpUrl,
        body: String,
        token: String?,
        parse: (String) -> T,
    ): ApiResult<T> {
        val builder = Request.Builder()
            .url(url)
            .post(body.toRequestBody(jsonMediaType))
        if (token != null) builder.header("Authorization", "Bearer $token")
        return execute(builder.build(), parse)
    }

    private suspend fun <T> execute(
        request: Request,
        parse: (String) -> T,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        try {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val value = try {
                        parse(body)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        return@withContext ApiResult.Failure(
                            ApiError(
                                message = e.message,
                                status = response.code,
                            ),
                        )
                    }
                    ApiResult.Success(value)
                } else {
                    val parsed = RoomJson.parseError(body)
                    val retryAfter = parsed.retryAfterSeconds
                        ?: response.header("Retry-After")?.trim()?.toIntOrNull()
                    ApiResult.Failure(
                        ApiError(
                            message = parsed.error,
                            status = response.code,
                            retryAfterSeconds = retryAfter,
                        ),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            ApiResult.Failure(
                ApiError(
                    message = e.message,
                    isNetworkError = true,
                ),
            )
        } catch (e: Exception) {
            ApiResult.Failure(ApiError(message = e.message))
        }
    }

    companion object {
        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
