package com.example.call.model

import com.squareup.moshi.JsonClass

enum class CallType(val wireValue: String, val label: String) {
    VOICE("VOICE", "Voice Call"),
    VIDEO("VIDEO", "Video Call");

    companion object {
        fun fromWire(value: String?): CallType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: VOICE
    }
}

enum class CallDirection(val wireValue: String, val label: String) {
    OUTGOING("OUTGOING", "Outgoing"),
    INCOMING("INCOMING", "Incoming");

    companion object {
        fun fromWire(value: String?): CallDirection =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: OUTGOING
    }
}

enum class CallOutcomeStatus(val label: String) {
    COMPLETED("Completed"),
    MISSED("Missed"),
    REJECTED("Declined"),
    BUSY("Busy"),
    TIMEOUT("No Answer"),
    CANCELLED("Cancelled"),
    UNAVAILABLE("Peer Offline"),
    PERMISSION_DENIED("Permission Denied"),
    DISCONNECTED("Disconnected"),
    FAILED("Failed");

    companion object {
        fun fromServerReason(reason: String?, durationSeconds: Int): CallOutcomeStatus {
            return when (reason?.uppercase()) {
                "REJECTED" -> REJECTED
                "BUSY" -> BUSY
                "TIMEOUT" -> TIMEOUT
                "CANCELLED" -> CANCELLED
                "UNAVAILABLE" -> UNAVAILABLE
                "DISCONNECTED" -> DISCONNECTED
                "PERMISSION_DENIED" -> PERMISSION_DENIED
                "COMPLETED", "ENDED_BY_USER" -> if (durationSeconds > 0) COMPLETED else CANCELLED
                else -> if (durationSeconds > 0) COMPLETED else FAILED
            }
        }
    }
}

sealed interface CallState {
    val activeCallId: String?
        get() = when (this) {
            is OutgoingRinging -> callId
            is IncomingRinging -> callId
            is Connecting -> callId
            is Active -> callId
            is Reconnecting -> callId
            is Ended -> callId
            Idle -> null
        }

    data object Idle : CallState

    data class OutgoingRinging(
        val callId: String,
        val peerUserId: String,
        val peerUsername: String,
        val peerDisplayName: String,
        val callType: CallType,
        val startedAtMs: Long = System.currentTimeMillis()
    ) : CallState

    data class IncomingRinging(
        val callId: String,
        val peerUserId: String,
        val peerUsername: String,
        val peerDisplayName: String,
        val callType: CallType,
        val receivedAtMs: Long = System.currentTimeMillis()
    ) : CallState

    data class Connecting(
        val callId: String,
        val peerUserId: String,
        val peerUsername: String,
        val peerDisplayName: String,
        val callType: CallType,
        val direction: CallDirection
    ) : CallState

    data class Active(
        val callId: String,
        val peerUserId: String,
        val peerUsername: String,
        val peerDisplayName: String,
        val callType: CallType,
        val direction: CallDirection,
        val connectedAtEpochMs: Long = System.currentTimeMillis(),
        val durationSeconds: Int = 0
    ) : CallState

    data class Reconnecting(
        val callId: String,
        val peerUserId: String,
        val peerUsername: String,
        val peerDisplayName: String,
        val callType: CallType,
        val direction: CallDirection,
        val reason: String,
        val durationSeconds: Int = 0
    ) : CallState

    data class Ended(
        val callId: String,
        val peerDisplayName: String,
        val callType: CallType,
        val direction: CallDirection,
        val outcome: CallOutcomeStatus,
        val durationSeconds: Int = 0,
        val detailMessage: String? = null
    ) : CallState
}

data class CallControlState(
    val isMuted: Boolean = false,
    val isSpeakerEnabled: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isFrontCamera: Boolean = true,
    val hasRemoteVideo: Boolean = false,
    val hasLocalVideo: Boolean = false,
    val hasTurnServer: Boolean = false,
    val iceStatusLabel: String = "Standby"
)

data class CallHistoryItem(
    val callId: String,
    val peerUserId: String,
    val peerUsername: String,
    val peerDisplayName: String,
    val callType: CallType,
    val direction: CallDirection,
    val outcome: CallOutcomeStatus,
    val durationSeconds: Int,
    val startedAtEpochMs: Long
)

@JsonClass(generateAdapter = true)
data class IceServerDto(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

@JsonClass(generateAdapter = true)
data class IceServersResponse(
    val iceServers: List<IceServerDto> = emptyList(),
    val hasTurn: Boolean = false,
    val ttlSeconds: Int = 3600,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class BlackPeerUserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class BlackCallHistoryDto(
    val callId: String,
    val callType: String,
    val state: String,
    val endReason: String? = null,
    val durationSeconds: Int = 0,
    val startedAtIso: String,
    val direction: String,
    val peerUserId: String,
    val peerUsername: String,
    val peerDisplayName: String
)

@JsonClass(generateAdapter = true)
data class EndCallRestRequest(
    val reason: String = "COMPLETED"
)

@JsonClass(generateAdapter = true)
data class EndCallRestResponse(
    val callId: String,
    val ended: Boolean
)

sealed interface BlackCallSignal {
    data class Invite(
        val callId: String,
        val callerId: String,
        val callerUsername: String,
        val callerDisplayName: String,
        val conversationId: String?,
        val callType: CallType
    ) : BlackCallSignal

    data class InviteAck(
        val callId: String,
        val calleeId: String,
        val calleeUsername: String,
        val calleeDisplayName: String,
        val callType: CallType
    ) : BlackCallSignal

    data class Ringing(
        val callId: String,
        val calleeId: String
    ) : BlackCallSignal

    data class Accept(
        val callId: String,
        val calleeId: String,
        val calleeUsername: String?,
        val calleeDisplayName: String?
    ) : BlackCallSignal

    data class Reject(
        val callId: String,
        val reason: String
    ) : BlackCallSignal

    data class Offer(
        val callId: String,
        val fromUserId: String,
        val sdp: String
    ) : BlackCallSignal

    data class Answer(
        val callId: String,
        val fromUserId: String,
        val sdp: String
    ) : BlackCallSignal

    data class IceCandidate(
        val callId: String,
        val fromUserId: String,
        val candidate: String,
        val sdpMid: String?,
        val sdpMLineIndex: Int
    ) : BlackCallSignal

    data class End(
        val callId: String,
        val reason: String,
        val durationSeconds: Int
    ) : BlackCallSignal

    data class Busy(
        val callId: String,
        val calleeId: String,
        val calleeUsername: String?,
        val calleeDisplayName: String?
    ) : BlackCallSignal

    data class Timeout(
        val callId: String,
        val reason: String
    ) : BlackCallSignal

    data class Error(
        val callId: String?,
        val code: String,
        val message: String
    ) : BlackCallSignal
}

fun formatCallDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
