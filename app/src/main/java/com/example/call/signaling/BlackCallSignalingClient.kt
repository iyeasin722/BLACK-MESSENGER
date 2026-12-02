package com.example.call.signaling

import com.example.call.model.BlackCallSignal
import com.example.call.model.CallType
import com.example.data.black.BlackWebSocketClient
import com.example.data.black.BlackWsEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin JSON codec for BLACK Mode WebSocket call signaling frames.
 * Uses kotlinx.serialization.json so both Android runtime and JVM unit tests execute identically.
 */
object BlackCallSignalingCodec {

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun encodeInvite(
        calleeId: String?,
        calleeUsername: String?,
        conversationId: String?,
        callType: CallType
    ): String {
        val payload = buildJsonObject {
            if (!calleeId.isNullOrBlank()) put("calleeId", calleeId)
            if (!calleeUsername.isNullOrBlank()) put("calleeUsername", calleeUsername.trim().removePrefix("@"))
            if (!conversationId.isNullOrBlank()) put("conversationId", conversationId)
            put("callType", callType.wireValue)
        }
        return buildJsonObject {
            put("type", "call.invite")
            put("payload", payload)
        }.toString()
    }

    fun encodeCallIdEvent(type: String, callId: String, reason: String? = null): String {
        val payload = buildJsonObject {
            put("callId", callId)
            if (!reason.isNullOrBlank()) put("reason", reason)
        }
        return buildJsonObject {
            put("type", type)
            put("payload", payload)
        }.toString()
    }

    fun encodeSdpEvent(type: String, callId: String, sdp: String): String {
        val payload = buildJsonObject {
            put("callId", callId)
            put("sdp", sdp)
        }
        return buildJsonObject {
            put("type", type)
            put("payload", payload)
        }.toString()
    }

    fun encodeIceCandidate(
        callId: String,
        candidate: String,
        sdpMid: String?,
        sdpMLineIndex: Int
    ): String {
        val payload = buildJsonObject {
            put("callId", callId)
            put("candidate", candidate)
            if (sdpMid != null) put("sdpMid", sdpMid) else put("sdpMid", JsonNull)
            put("sdpMLineIndex", sdpMLineIndex)
        }
        return buildJsonObject {
            put("type", "call.ice_candidate")
            put("payload", payload)
        }.toString()
    }

    fun decode(rawJson: String): BlackCallSignal? {
        return runCatching {
            val root = jsonParser.parseToJsonElement(rawJson).jsonObject
            decode(root)
        }.getOrNull()
    }

    private fun JsonObject.str(key: String, default: String = ""): String {
        val el = this[key] ?: return default
        if (el is JsonNull) return default
        return runCatching { el.jsonPrimitive.content }.getOrDefault(default)
    }

    private fun JsonObject.nullableStr(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return runCatching { el.jsonPrimitive.content }.getOrNull()
            ?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.intVal(key: String, default: Int = 0): Int {
        val el = this[key] ?: return default
        if (el is JsonNull) return default
        return runCatching { el.jsonPrimitive.intOrNull }.getOrNull() ?: default
    }

    fun decode(root: JsonObject): BlackCallSignal? {
        val type = root.str("type")
        val data = root["payload"] as? JsonObject ?: return null
        return when (type) {
            "call.invite" -> BlackCallSignal.Invite(
                callId = data.str("callId"),
                callerId = data.str("callerId"),
                callerUsername = data.str("callerUsername"),
                callerDisplayName = data.str("callerDisplayName").ifBlank { data.str("callerUsername") },
                conversationId = data.nullableStr("conversationId"),
                callType = CallType.fromWire(data.str("callType"))
            )
            "call.invite.ack" -> BlackCallSignal.InviteAck(
                callId = data.str("callId"),
                calleeId = data.str("calleeId"),
                calleeUsername = data.str("calleeUsername"),
                calleeDisplayName = data.str("calleeDisplayName").ifBlank { data.str("calleeUsername") },
                callType = CallType.fromWire(data.str("callType"))
            )
            "call.ringing" -> BlackCallSignal.Ringing(
                callId = data.str("callId"),
                calleeId = data.str("calleeId")
            )
            "call.accept" -> BlackCallSignal.Accept(
                callId = data.str("callId"),
                calleeId = data.str("calleeId"),
                calleeUsername = data.nullableStr("calleeUsername"),
                calleeDisplayName = data.nullableStr("calleeDisplayName")
            )
            "call.reject" -> BlackCallSignal.Reject(
                callId = data.str("callId"),
                reason = data.str("reason", "REJECTED")
            )
            "call.offer" -> BlackCallSignal.Offer(
                callId = data.str("callId"),
                fromUserId = data.str("fromUserId"),
                sdp = data.str("sdp")
            )
            "call.answer" -> BlackCallSignal.Answer(
                callId = data.str("callId"),
                fromUserId = data.str("fromUserId"),
                sdp = data.str("sdp")
            )
            "call.ice_candidate" -> BlackCallSignal.IceCandidate(
                callId = data.str("callId"),
                fromUserId = data.str("fromUserId"),
                candidate = data.str("candidate"),
                sdpMid = data.nullableStr("sdpMid"),
                sdpMLineIndex = data.intVal("sdpMLineIndex", 0)
            )
            "call.end" -> BlackCallSignal.End(
                callId = data.str("callId"),
                reason = data.str("reason", "COMPLETED"),
                durationSeconds = data.intVal("durationSeconds", 0)
            )
            "call.busy" -> BlackCallSignal.Busy(
                callId = data.str("callId"),
                calleeId = data.str("calleeId"),
                calleeUsername = data.nullableStr("calleeUsername"),
                calleeDisplayName = data.nullableStr("calleeDisplayName")
            )
            "call.timeout" -> BlackCallSignal.Timeout(
                callId = data.str("callId"),
                reason = data.str("reason", "TIMEOUT")
            )
            "call.error" -> BlackCallSignal.Error(
                callId = data.nullableStr("callId"),
                code = data.str("code", "SIGNAL_ERROR"),
                message = data.str("message", "Call signaling error")
            )
            else -> null
        }
    }
}

interface CallSignalingGateway {
    val signals: Flow<BlackCallSignal>
    val socketEvents: Flow<BlackWsEvent>

    fun sendInvite(calleeId: String?, calleeUsername: String?, conversationId: String?, callType: CallType): Boolean
    fun sendRinging(callId: String): Boolean
    fun sendAccept(callId: String): Boolean
    fun sendReject(callId: String, reason: String = "REJECTED"): Boolean
    fun sendBusy(callId: String): Boolean
    fun sendOffer(callId: String, sdp: String): Boolean
    fun sendAnswer(callId: String, sdp: String): Boolean
    fun sendIceCandidate(callId: String, candidate: String, sdpMid: String?, sdpMLineIndex: Int): Boolean
    fun sendEnd(callId: String, reason: String = "COMPLETED"): Boolean
}

@Singleton
class BlackCallSignalingClient @Inject constructor(
    private val webSocketClient: BlackWebSocketClient
) : CallSignalingGateway {

    override val signals: Flow<BlackCallSignal> = webSocketClient.events
        .filterIsInstance<BlackWsEvent.CallSignal>()
        .map { it.signal }

    override val socketEvents: Flow<BlackWsEvent> = webSocketClient.events

    override fun sendInvite(
        calleeId: String?,
        calleeUsername: String?,
        conversationId: String?,
        callType: CallType
    ): Boolean = webSocketClient.sendRawFrame(
        BlackCallSignalingCodec.encodeInvite(calleeId, calleeUsername, conversationId, callType)
    )

    override fun sendRinging(callId: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeCallIdEvent("call.ringing", callId))

    override fun sendAccept(callId: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeCallIdEvent("call.accept", callId))

    override fun sendReject(callId: String, reason: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeCallIdEvent("call.reject", callId, reason))

    override fun sendBusy(callId: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeCallIdEvent("call.busy", callId))

    override fun sendOffer(callId: String, sdp: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeSdpEvent("call.offer", callId, sdp))

    override fun sendAnswer(callId: String, sdp: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeSdpEvent("call.answer", callId, sdp))

    override fun sendIceCandidate(callId: String, candidate: String, sdpMid: String?, sdpMLineIndex: Int): Boolean =
        webSocketClient.sendRawFrame(
            BlackCallSignalingCodec.encodeIceCandidate(callId, candidate, sdpMid, sdpMLineIndex)
        )

    override fun sendEnd(callId: String, reason: String): Boolean =
        webSocketClient.sendRawFrame(BlackCallSignalingCodec.encodeCallIdEvent("call.end", callId, reason))
}
