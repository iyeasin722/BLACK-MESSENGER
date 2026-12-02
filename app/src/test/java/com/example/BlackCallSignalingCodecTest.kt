package com.example

import com.example.call.model.BlackCallSignal
import com.example.call.model.CallType
import com.example.call.signaling.BlackCallSignalingCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackCallSignalingCodecTest {

    @Test
    fun `encodes outgoing invite, sdp, ice, and lifecycle frames accurately`() {
        val invite = BlackCallSignalingCodec.encodeInvite(
            calleeId = null,
            calleeUsername = "@yeasin_ali",
            conversationId = "conv-1",
            callType = CallType.VIDEO
        )
        assertTrue(invite.contains("\"type\":\"call.invite\""))
        assertTrue(invite.contains("\"calleeUsername\":\"yeasin_ali\""))
        assertTrue(invite.contains("\"callType\":\"VIDEO\""))

        val offer = BlackCallSignalingCodec.encodeSdpEvent("call.offer", "call-99", "v=0\r\ns=black")
        assertTrue(offer.contains("\"type\":\"call.offer\""))
        assertTrue(offer.contains("\"callId\":\"call-99\""))

        val ice = BlackCallSignalingCodec.encodeIceCandidate(
            callId = "call-99",
            candidate = "candidate:1 1 UDP 2122 192.0.2.1 5000 typ host",
            sdpMid = "0",
            sdpMLineIndex = 0
        )
        assertTrue(ice.contains("\"type\":\"call.ice_candidate\""))
        assertTrue(ice.contains("\"sdpMLineIndex\":0"))

        val end = BlackCallSignalingCodec.encodeCallIdEvent("call.end", "call-99", "COMPLETED")
        assertTrue(end.contains("\"type\":\"call.end\""))
        assertTrue(end.contains("\"reason\":\"COMPLETED\""))
    }

    @Test
    fun `decodes all server call signaling event types cleanly`() {
        val invite = BlackCallSignalingCodec.decode(
            """{"type":"call.invite","payload":{"callId":"c1","callerId":"u1","callerUsername":"alice","callerDisplayName":"Alice","conversationId":null,"callType":"VOICE"}}"""
        ) as BlackCallSignal.Invite
        assertEquals("c1", invite.callId)
        assertEquals("alice", invite.callerUsername)
        assertEquals(CallType.VOICE, invite.callType)

        val ack = BlackCallSignalingCodec.decode(
            """{"type":"call.invite.ack","payload":{"callId":"c1","calleeId":"u2","calleeUsername":"bob","calleeDisplayName":"Bob","callType":"VIDEO"}}"""
        ) as BlackCallSignal.InviteAck
        assertEquals(CallType.VIDEO, ack.callType)
        assertEquals("Bob", ack.calleeDisplayName)

        val accept = BlackCallSignalingCodec.decode(
            """{"type":"call.accept","payload":{"callId":"c1","calleeId":"u2","calleeUsername":"bob","calleeDisplayName":"Bob"}}"""
        ) as BlackCallSignal.Accept
        assertEquals("u2", accept.calleeId)

        val offer = BlackCallSignalingCodec.decode(
            """{"type":"call.offer","payload":{"callId":"c1","fromUserId":"u1","sdp":"v=0"}}"""
        ) as BlackCallSignal.Offer
        assertEquals("v=0", offer.sdp)

        val answer = BlackCallSignalingCodec.decode(
            """{"type":"call.answer","payload":{"callId":"c1","fromUserId":"u2","sdp":"v=0\r\na=sendrecv"}}"""
        ) as BlackCallSignal.Answer
        assertEquals("u2", answer.fromUserId)

        val ice = BlackCallSignalingCodec.decode(
            """{"type":"call.ice_candidate","payload":{"callId":"c1","fromUserId":"u2","candidate":"cand","sdpMid":"audio","sdpMLineIndex":1}}"""
        ) as BlackCallSignal.IceCandidate
        assertEquals("audio", ice.sdpMid)
        assertEquals(1, ice.sdpMLineIndex)

        val busy = BlackCallSignalingCodec.decode(
            """{"type":"call.busy","payload":{"callId":"c1","calleeId":"u2"}}"""
        ) as BlackCallSignal.Busy
        assertEquals("u2", busy.calleeId)

        val timeout = BlackCallSignalingCodec.decode(
            """{"type":"call.timeout","payload":{"callId":"c1","reason":"TIMEOUT"}}"""
        ) as BlackCallSignal.Timeout
        assertEquals("TIMEOUT", timeout.reason)

        val err = BlackCallSignalingCodec.decode(
            """{"type":"call.error","payload":{"callId":null,"code":"CALL_BLOCKED","message":"Blocked"}}"""
        ) as BlackCallSignal.Error
        assertNull(err.callId)
        assertEquals("CALL_BLOCKED", err.code)

        assertNull(BlackCallSignalingCodec.decode("""{"type":"message.created","payload":{}}"""))
    }
}
