package com.example.data.black

import com.example.call.signaling.BlackCallSignalingCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

@Singleton
class BlackWebSocketClient @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _events = MutableSharedFlow<BlackWsEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<BlackWsEvent> = _events.asSharedFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var manualDisconnect = false

    @Volatile
    private var lastWssUrl: String? = null

    @Volatile
    private var lastAccessToken: String? = null

    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null

    fun connect(wssUrl: String, accessToken: String) {
        if (!wssUrl.startsWith("wss://")) {
            _events.tryEmit(BlackWsEvent.Error("Only secure wss:// WebSocket endpoints are allowed."))
            return
        }
        manualDisconnect = false
        lastWssUrl = wssUrl
        lastAccessToken = accessToken
        reconnectAttempt = 0
        reconnectJob?.cancel()
        openSocket(wssUrl, accessToken)
    }

    private fun openSocket(wssUrl: String, accessToken: String) {
        activeSocket?.cancel()
        val request = Request.Builder()
            .url(wssUrl)
            .addHeader("Authorization", "Bearer $accessToken")
            .build()

        activeSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== activeSocket) return
                reconnectAttempt = 0
                _isConnected.value = true
                _events.tryEmit(BlackWsEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseAndEmit(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== activeSocket) return
                _isConnected.value = false
                _events.tryEmit(BlackWsEvent.Disconnected(reason.ifBlank { "Closed ($code)" }))
                scheduleReconnectIfNeeded()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== activeSocket) return
                _isConnected.value = false
                scheduleReconnectIfNeeded()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== activeSocket) return
                _isConnected.value = false
                _events.tryEmit(BlackWsEvent.Error(t.message ?: "WebSocket connection failed"))
                scheduleReconnectIfNeeded()
            }
        })
    }

    fun sendRawFrame(jsonText: String): Boolean {
        val socket = activeSocket ?: return false
        return runCatching { socket.send(jsonText) }.getOrDefault(false)
    }

    fun disconnect() {
        manualDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        lastWssUrl = null
        lastAccessToken = null
        activeSocket?.close(1000, "Client disconnected")
        activeSocket = null
        _isConnected.value = false
    }

    private fun scheduleReconnectIfNeeded() {
        val url = lastWssUrl ?: return
        val token = lastAccessToken ?: return
        if (manualDisconnect) return
        if (reconnectJob?.isActive == true) return

        reconnectJob = scope.launch {
            val attempt = reconnectAttempt++
            val backoffMs = min(15_000L, 1_000L shl min(attempt, 4))
            delay(backoffMs)
            if (!manualDisconnect && !_isConnected.value && lastWssUrl == url) {
                openSocket(url, token)
            }
        }
    }

    private fun parseAndEmit(rawJson: String) {
        runCatching {
            val json = JSONObject(rawJson)
            val type = json.optString("type")
            when {
                type == "message.created" -> {
                    val data = json.getJSONObject("payload")
                    _events.tryEmit(
                        BlackWsEvent.MessageCreated(
                            conversationId = data.optString("conversationId"),
                            messageId = data.optString("id"),
                            senderName = data.optString("senderName"),
                            body = data.optString("body")
                        )
                    )
                }
                type == "message.receipt" -> {
                    val data = json.getJSONObject("payload")
                    _events.tryEmit(
                        BlackWsEvent.ReceiptUpdated(
                            messageId = data.optString("messageId"),
                            status = data.optString("status")
                        )
                    )
                }
                type.startsWith("call.") -> {
                    val signal = BlackCallSignalingCodec.decode(rawJson)
                    if (signal != null) {
                        _events.tryEmit(BlackWsEvent.CallSignal(signal))
                    }
                }
            }
        }
    }
}
