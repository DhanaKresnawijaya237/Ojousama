package com.ojousama.ittgtb.network

import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ApiException(val code: Int, message: String) : Exception(message)

class OjousamaApiClient(
    private val prefs: TrackerPreferences,
    private val authManager: AuthManager,
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    // Generous 65s timeout absorbs Render Free Tier cold starts (~30-60s, spec §4.2 & §5.2)
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(65, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(65, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = prefs.apiBaseUrl.trimEnd('/')

    suspend fun syncSession(req: AuthSessionRequest): AuthSessionResponse =
        requestJson("POST", "/v1/auth/session", json.encodeToString(AuthSessionRequest.serializer(), req))

    suspend fun updateSettings(req: UpdateSettingsRequest): UserProfileDto =
        requestJson("PATCH", "/v1/users/me/settings", json.encodeToString(UpdateSettingsRequest.serializer(), req))

    suspend fun searchUsers(query: String): List<UserSearchItem> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return requestJson("GET", "/v1/users/search?q=$encoded", null)
    }

    suspend fun listFriends(): FriendsListResponse =
        requestJson("GET", "/v1/friends", null)

    suspend fun sendFriendRequest(username: String) {
        val body = json.encodeToString(FriendRequestPayload.serializer(), FriendRequestPayload(username))
        requestRaw("POST", "/v1/friends/request", body)
    }

    suspend fun acceptFriendRequest(friendshipId: String) {
        requestRaw("POST", "/v1/friends/$friendshipId/accept", "{}")
    }

    suspend fun declineFriendRequest(friendshipId: String) {
        requestRaw("POST", "/v1/friends/$friendshipId/decline", "{}")
    }

    suspend fun removeFriend(friendshipId: String) {
        requestRaw("DELETE", "/v1/friends/$friendshipId", null)
    }

    suspend fun blockUser(userId: String) {
        requestRaw("POST", "/v1/friends/$userId/block", "{}")
    }

    suspend fun getFriendsLive(): FriendsLiveResponse =
        requestJson("GET", "/v1/friends/live", null)

    suspend fun sendTelemetryState(req: TelemetryStateRequest): TelemetryStateResponse =
        withRetry {
            requestJson(
                "POST",
                "/v1/telemetry/state",
                json.encodeToString(TelemetryStateRequest.serializer(), req),
            )
        }

    suspend fun sendHeartbeat(req: TelemetryHeartbeatRequest) {
        withRetry(maxAttempts = 2) {
            requestRaw(
                "POST",
                "/v1/telemetry/heartbeat",
                json.encodeToString(TelemetryHeartbeatRequest.serializer(), req),
            )
        }
    }

    suspend fun uploadSessionsBatch(req: TelemetrySessionsBatchRequest): TelemetrySessionsBatchResponse =
        withRetry {
            requestJson(
                "POST",
                "/v1/telemetry/sessions",
                json.encodeToString(TelemetrySessionsBatchRequest.serializer(), req),
            )
        }

    suspend fun sendNudge(req: SendNudgeRequest): SendNudgeResponse =
        requestJson(
            "POST",
            "/v1/nudges",
            json.encodeToString(SendNudgeRequest.serializer(), req),
        )

    suspend fun getAnalyticsSummary(days: Int = 30): AnalyticsSummaryResponse =
        requestJson("GET", "/v1/analytics/summary?days=$days", null)

    suspend fun getNightDetail(nightDate: String): NightDetailResponse =
        requestJson("GET", "/v1/analytics/night/$nightDate", null)

    suspend fun clearAnalyticsRange(fromDate: String, toDate: String): ClearAnalyticsResponse =
        requestJson("DELETE", "/v1/analytics/nights?from=$fromDate&to=$toDate", null)

    suspend fun getFriendAnalyticsSummary(friendUserId: String, days: Int = 30): AnalyticsSummaryResponse =
        requestJson("GET", "/v1/friends/$friendUserId/analytics/summary?days=$days", null)

    suspend fun getFriendNightDetail(friendUserId: String, nightDate: String): NightDetailResponse =
        requestJson("GET", "/v1/friends/$friendUserId/analytics/night/$nightDate", null)

    private suspend inline fun <reified T> requestJson(
        method: String,
        path: String,
        bodyJson: String?,
    ): T {
        val responseBody = requestRaw(method, path, bodyJson)
        return json.decodeFromString(responseBody)
    }

    private suspend fun requestRaw(
        method: String,
        path: String,
        bodyJson: String?,
    ): String = withContext(Dispatchers.IO) {
        val token = authManager.getIdToken(false)
            ?: throw ApiException(401, "Not signed in")

        val builder = Request.Builder()
            .url("${baseUrl()}$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")

        val body = bodyJson?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> if (body != null) builder.delete(body) else builder.delete()
            "POST" -> builder.post(body ?: "{}".toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch(body ?: "{}".toRequestBody(jsonMediaType))
            else -> builder.method(method, body)
        }

        httpClient.newCall(builder.build()).execute().use { resp ->
            val respText = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val parsedMsg = try {
                    json.decodeFromString(ApiErrorResponse.serializer(), respText).error
                } catch (_: Exception) {
                    null
                }
                throw ApiException(resp.code, parsedMsg ?: "HTTP ${resp.code}")
            }
            respText
        }
    }

    /** Jittered exponential backoff for cold-start and transient network resilience (spec §4.2). */
    private suspend fun <T> withRetry(
        maxAttempts: Int = 3,
        initialDelayMs: Long = 1_500L,
        block: suspend () -> T,
    ): T {
        var attempt = 0
        var delayMs = initialDelayMs
        while (true) {
            try {
                return block()
            } catch (e: Exception) {
                attempt++
                val retryable = e is IOException || (e is ApiException && e.code >= 500)
                if (!retryable || attempt >= maxAttempts) throw e
                val jitter = Random.nextLong(0L, 500L)
                delay(delayMs + jitter)
                delayMs = (delayMs * 2).coerceAtMost(15_000L)
            }
        }
    }
}
