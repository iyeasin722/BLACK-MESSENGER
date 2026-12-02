import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  CallPeerUser,
  CallPersistenceAdapter,
  CallSessionRecord,
  CallSignalingEngine
} from "../src/calls/callSignaling.js";
import { buildIceServersPayload } from "../src/calls/iceConfig.js";

function createTestHarness(options?: {
  ringTimeoutMs?: number;
  disconnectGraceMs?: number;
}) {
  const alice: CallPeerUser = {
    id: "11111111-1111-4111-8111-111111111111",
    username: "alice",
    displayName: "Alice"
  };
  const bob: CallPeerUser = {
    id: "22222222-2222-4222-8222-222222222222",
    username: "bob",
    displayName: "Bob"
  };
  const eve: CallPeerUser = {
    id: "33333333-3333-4333-8333-333333333333",
    username: "eve",
    displayName: "Eve"
  };
  const users = [alice, bob, eve];
  const blockedPairs = new Set<string>();
  const connected = new Set<string>([alice.id, bob.id, eve.id]);
  const storedSessions = new Map<string, CallSessionRecord>();
  const sentEvents: Array<{ to: string; event: Record<string, unknown> }> = [];

  const store: CallPersistenceAdapter = {
    async findUserByIdOrUsername(userId, username) {
      return (
        users.find((u) => (userId && u.id === userId) || (username && u.username === username)) ??
        null
      );
    },
    async isBlockedBetween(a, b) {
      return blockedPairs.has(`${a}:${b}`) || blockedPairs.has(`${b}:${a}`);
    },
    async createCallSession(session) {
      storedSessions.set(session.id, { ...session });
    },
    async updateCallSession(session) {
      storedSessions.set(session.id, { ...session });
    }
  };

  const engine = new CallSignalingEngine(
    store,
    {
      isUserConnected: (id) => connected.has(id),
      sendToUser: (to, event) => {
        sentEvents.push({ to, event });
      }
    },
    options?.ringTimeoutMs ?? 45_000,
    options?.disconnectGraceMs ?? 12_000
  );

  return {
    alice,
    bob,
    eve,
    blockedPairs,
    connected,
    storedSessions,
    sentEvents,
    engine
  };
}

describe("BLACK CallSignalingEngine", () => {
  it("completes full invite -> ringing -> accept -> offer -> answer -> ice -> end lifecycle privately", async () => {
    const h = createTestHarness();

    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({ type: "call.invite", payload: { calleeUsername: "bob", callType: "VIDEO" } })
    );

    const ack = h.sentEvents.find((e) => e.to === h.alice.id && e.event.type === "call.invite.ack");
    const invite = h.sentEvents.find((e) => e.to === h.bob.id && e.event.type === "call.invite");
    assert.ok(ack, "Caller should receive call.invite.ack");
    assert.ok(invite, "Callee should receive call.invite");
    assert.equal(h.sentEvents.some((e) => e.to === h.eve.id), false, "Third user must never receive call signals");

    const callId = (ack.event.payload as { callId: string }).callId;

    await h.engine.handleMessage(h.bob.id, JSON.stringify({ type: "call.ringing", payload: { callId } }));
    await h.engine.handleMessage(h.bob.id, JSON.stringify({ type: "call.accept", payload: { callId } }));
    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({ type: "call.offer", payload: { callId, sdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n" } })
    );
    await h.engine.handleMessage(
      h.bob.id,
      JSON.stringify({ type: "call.answer", payload: { callId, sdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n" } })
    );
    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({
        type: "call.ice_candidate",
        payload: { callId, candidate: "candidate:1 1 UDP 2122260223 192.0.2.1 54400 typ host", sdpMid: "0", sdpMLineIndex: 0 }
      })
    );
    await h.engine.handleMessage(h.alice.id, JSON.stringify({ type: "call.end", payload: { callId } }));

    const session = h.storedSessions.get(callId);
    assert.equal(session?.state, "ENDED");
    assert.equal(session?.endReason, "COMPLETED");
    assert.equal(h.sentEvents.some((e) => e.to === h.bob.id && e.event.type === "call.end"), true);
    assert.equal(h.sentEvents.some((e) => e.to === h.eve.id), false);
    h.engine.dispose();
  });

  it("rejects unauthorized non-participant signals and returns busy when callee is already in a call", async () => {
    const h = createTestHarness();
    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({ type: "call.invite", payload: { calleeId: h.bob.id, callType: "VOICE" } })
    );
    const callId = (h.sentEvents.find((e) => e.event.type === "call.invite.ack")!.event.payload as { callId: string }).callId;

    // Eve attempts to hijack/accept Alice<->Bob call
    await h.engine.handleMessage(h.eve.id, JSON.stringify({ type: "call.accept", payload: { callId } }));
    const eveError = h.sentEvents.find((e) => e.to === h.eve.id && e.event.type === "call.error");
    assert.ok(eveError);

    // Eve invites Bob while Bob is already in ringing call with Alice -> receives call.busy
    await h.engine.handleMessage(
      h.eve.id,
      JSON.stringify({ type: "call.invite", payload: { calleeId: h.bob.id, callType: "VOICE" } })
    );
    const busy = h.sentEvents.find((e) => e.to === h.eve.id && e.event.type === "call.busy");
    assert.ok(busy);
    h.engine.dispose();
  });

  it("emits call.timeout when unanswered and cleans up on caller disconnect", async () => {
    const h = createTestHarness({ ringTimeoutMs: 40 });
    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({ type: "call.invite", payload: { calleeId: h.bob.id, callType: "VOICE" } })
    );
    const callId = (h.sentEvents.find((e) => e.event.type === "call.invite.ack")!.event.payload as { callId: string }).callId;

    await new Promise((r) => setTimeout(r, 90));
    const timeouts = h.sentEvents.filter((e) => e.event.type === "call.timeout");
    assert.equal(timeouts.length, 2, "Both caller and callee should receive call.timeout");
    assert.equal(h.storedSessions.get(callId)?.endReason, "TIMEOUT");

    // Start new call and disconnect caller immediately while ringing
    await h.engine.handleMessage(
      h.alice.id,
      JSON.stringify({ type: "call.invite", payload: { calleeId: h.bob.id, callType: "VOICE" } })
    );
    h.connected.delete(h.alice.id);
    await h.engine.handleUserDisconnected(h.alice.id);
    const endAfterDrop = h.sentEvents.find((e) => e.to === h.bob.id && e.event.type === "call.end");
    assert.ok(endAfterDrop);
    h.engine.dispose();
  });

  it("generates ephemeral HMAC TURN credentials only when TURN_SECRET is provided", () => {
    const stunOnly = buildIceServersPayload("user-1", {});
    assert.equal(stunOnly.hasTurn, false);
    assert.equal(stunOnly.iceServers.length, 1);

    const withTurn = buildIceServersPayload(
      "user-1",
      {
        turnUrlsRaw: "turn:turn.example.com:3478?transport=udp",
        turnSecret: "super-secret-coturn-key",
        turnTtlSeconds: 600
      },
      1_700_000_000
    );
    assert.equal(withTurn.hasTurn, true);
    assert.equal(withTurn.iceServers[1]?.username, "1700000600:user-1");
    assert.ok(withTurn.iceServers[1]?.credential);
  });

  it("resolves callee from private conversationId when calleeId and calleeUsername are omitted", async () => {
    const convId = "99999999-9999-4999-8999-999999999999";
    const alice: CallPeerUser = { id: "11111111-1111-4111-8111-111111111111", username: "alice", displayName: "Alice" };
    const bob: CallPeerUser = { id: "22222222-2222-4222-8222-222222222222", username: "bob", displayName: "Bob" };
    const sent: Array<{ to: string; event: Record<string, unknown> }> = [];
    const engine = new CallSignalingEngine(
      {
        async findUserByIdOrUsername(id) {
          return id === alice.id ? alice : null;
        },
        async findPeerInPrivateConversation(cid, reqId) {
          return cid === convId && reqId === alice.id ? bob : null;
        },
        async isBlockedBetween() {
          return false;
        },
        async createCallSession() {},
        async updateCallSession() {}
      },
      {
        isUserConnected: () => true,
        sendToUser: (to, event) => sent.push({ to, event })
      }
    );

    await engine.handleMessage(
      alice.id,
      JSON.stringify({ type: "call.invite", payload: { conversationId: convId, callType: "VOICE" } })
    );
    assert.equal(sent.some((e) => e.to === bob.id && e.event.type === "call.invite"), true);
    engine.dispose();
  });
});
