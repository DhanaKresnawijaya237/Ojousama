package com.ojousama.ittgtb.network

import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    LIVE,
    RECONNECTING,
}

/**
 * Foreground-only WebSocket client (spec §7.2):
 * - Opened ONLY while the user views the Friend Dashboard; closed immediately in onStop().
 * - Authenticates via `Authorization: Bearer <firebase_id_token>` header.
 * - Calibrates local `clockOffsetMs` from the server `handshake` timestamp.
 * - Auto-reconnects with exponential backoff and emits reconnect signals so the ViewModel
 *   fetches a fresh `GET /v1/friends/live` snapshot.
 */
class LivePresenceWebSocket(
    private val apiClient: OjousamaApiClient,
    private val prefs: TrackerPreferences,
    private val authManager: AuthManager,
    private val scope: CoroutineScope,
) {
    private val _connectionState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WsConnectionState> = _connectionState.asStateFlow()

    private val _clockOffsetMs = MutableStateFlow(0L)
    val clockOffsetMs: StateFlow<Long> = _clockOffsetMs.asStateFlow()

    private val _events = MutableSharedFlow<WsIncomingMessage>(extraBufferCapacity = 64)
    val events: SharedFlow<WsIncomingMessage> = _events.asSharedFlow()

    private val _reconnected = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val reconnected: SharedFlow<Unit> = _reconnected.asSharedFlow()

    @Volatile
    private var shouldStayConnected = false

    @Volatile
    private var socket: WebSocket? = null

    private var connectJob: Job? = null
    private var backoffMs = 2_000L

    fun connect() {
        if (shouldStayConnected && socket != null) return
        shouldStayConnected = true
        backoffMs = 2_000L
        launchConnect(isReconnect = false)
    }

    fun disconnect() {
        shouldStayConnected = false
        connectJob?.cancel()
        connectJob = null
        socket?.close(1000, "App backgrounded")
        socket = null
        _connectionState.value = WsConnectionState.DISCONNECTED
    }

    private fun launchConnect(isReconnect: Boolean) {
        connectJob?.cancel()
        connectJob = scope.launch(Dispatchers.IO) {
            if (!shouldStayConnected) return@launch
            _connectionState.value =
                if (isReconnect) WsConnectionState.RECONNECTING else WsConnectionState.CONNECTING

            val token = authManager.getIdToken(false)
            if (token == null) {
                _connectionState.value = WsConnectionState.DISCONNECTED
                return@launch
            }

            val wsUrl = toWsUrl(prefs.apiBaseUrl) + "/v1/ws"
            val req = Request.Builder()
                .url(wsUrl)
                .header("Authorization", "Bearer $token")
                .build()

            socket?.cancel()
            socket = apiClient.httpClient.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        backoffMs = 2_000L
                        _connectionState.value = WsConnectionState.LIVE
                        if (isReconnect) {
                            _reconnected.tryEmit(Unit)
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        try {
                            val msg = apiClient.json.decodeFromString(
                                WsIncomingMessage.serializer(),
                                text,
                            )
                            if (msg.type == "handshake" && msg.serverNow != null) {
                                val serverMs = Instant.parse(msg.serverNow).toEpochMilli()
                                _clockOffsetMs.value = serverMs - System.currentTimeMillis()
                            } else {
                                _events.tryEmit(msg)
                            }
                        } catch (_: Exception) {
                            // Ignore malformed frames
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        socket = null
                        if (shouldStayConnected) scheduleReconnect()
                        else _connectionState.value = WsConnectionState.DISCONNECTED
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        socket = null
                        if (shouldStayConnected) scheduleReconnect()
                        else _connectionState.value = WsConnectionState.DISCONNECTED
                    }
                },
            )
        }
    }

    private fun scheduleReconnect() {
        connectJob?.cancel()
        connectJob = scope.launch(Dispatchers.IO) {
            _connectionState.value = WsConnectionState.RECONNECTING
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            if (isActive && shouldStayConnected) {
                launchConnect(isReconnect = true)
            }
        }
    }

    private fun toWsUrl(httpUrl: String): String {
        val clean = httpUrl.trimEnd('/')
        return when {
            clean.startsWith("https://") -> "wss://" + clean.removePrefix("https://")
            clean.startsWith("http://") -> "ws://" + clean.removePrefix("http://")
            else -> "wss://$clean"
        }
    }
}
