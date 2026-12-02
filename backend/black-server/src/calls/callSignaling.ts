import crypto from "node:crypto";
import { z } from "zod";

export type CallType = "VOICE" | "VIDEO";
export type CallSessionState = "INVITING" | "RINGING" | "CONNECTING" | "ACTIVE" | "ENDED";

export interface CallSessionRecord {
  id: string;
  callerId: string;
  calleeId: string;
  conversationId: string | null;
  callType: CallType;
  state: CallSessionState;
  endReason: string | null;
  startedAt: Date;
  answeredAt: Date | null;
  endedAt: Date | null;
  durationSeconds: number;
}

export interface CallPeerUser {
  id: string;
  username: string;
  displayName: string;
}

export interface CallPersistenceAdapter {
  findUserByIdOrUsername(userId?: string, username?: string): Promise<CallPeerUser | null>;
  findPeerInPrivateConversation?(conversationId: string, requesterId: string): Promise<CallPeerUser | null>;
  isBlockedBetween(userA: string, userB: string): Promise<boolean>;
  createCallSession(session: CallSessionRecord): Promise<void>;
  updateCallSession(session: CallSessionRecord): Promise<void>;
}

export interface SignalDispatcher {
  isUserConnected(userId: string): boolean;
  sendToUser(userId: string, event: Record<string, unknown>): void;
}

const invitePayloadSchema = z.object({
  calleeId: z.string().uuid().optional(),
  calleeUsername: z.string().min(2).max(64).optional(),
  conversationId: z.string().uuid().nullable().optional(),
  callType: z.enum(["VOICE", "VIDEO"])
});

const callIdPayloadSchema = z.object({
  callId: z.string().uuid(),
  reason: z.string().max(64).optional()
});

const sdpPayloadSchema = z.object({
  callId: z.string().uuid(),
  sdp: z.string().min(10).max(65536)
});

const icePayloadSchema = z.object({
  callId: z.string().uuid(),
  candidate: z.string().min(1).max(4096),
  sdpMid: z.string().max(128).nullable().optional(),
  sdpMLineIndex: z.number().int().min(0).max(64)
});

export class CallSignalingEngine {
  private readonly activeCalls = new Map<string, CallSessionRecord>();
  private readonly userToActiveCallId = new Map<string, string>();
  private readonly ringTimers = new Map<string, NodeJS.Timeout>();
  private readonly disconnectTimers = new Map<string, NodeJS.Timeout>();
  private readonly peerProfiles = new Map<string, { caller: CallPeerUser; callee: CallPeerUser }>();

  constructor(
    private readonly store: CallPersistenceAdapter,
    private readonly dispatcher: SignalDispatcher,
    private readonly ringTimeoutMs: number = 45_000,
    private readonly disconnectGraceMs: number = 12_000
  ) {}

  handleUserConnected(userId: string): void {
    const existingTimer = this.disconnectTimers.get(userId);
    if (existingTimer) {
      clearTimeout(existingTimer);
      this.disconnectTimers.delete(userId);
    }
  }

  async handleUserDisconnected(userId: string): Promise<void> {
    if (this.dispatcher.isUserConnected(userId)) {
      return;
    }
    const callId = this.userToActiveCallId.get(userId);
    if (!callId) return;
    const session = this.activeCalls.get(callId);
    if (!session || session.state === "ENDED") return;

    if (session.state === "INVITING" || session.state === "RINGING") {
      await this.terminateCall(session, "DISCONNECTED", userId);
      return;
    }

    // Give active/connecting WebRTC calls a short grace window to reconnect WSS & restart ICE
    const existing = this.disconnectTimers.get(userId);
    if (existing) clearTimeout(existing);
    const timer = setTimeout(() => {
      this.disconnectTimers.delete(userId);
      if (!this.dispatcher.isUserConnected(userId)) {
        const current = this.activeCalls.get(callId);
        if (current && current.state !== "ENDED") {
          void this.terminateCall(current, "DISCONNECTED", userId);
        }
      }
    }, this.disconnectGraceMs);
    this.disconnectTimers.set(userId, timer);
  }

  async endCallFromRest(callId: string, requesterUserId: string, reason = "ENDED_BY_USER"): Promise<boolean> {
    const session = this.activeCalls.get(callId);
    if (!session || session.state === "ENDED") return false;
    if (session.callerId !== requesterUserId && session.calleeId !== requesterUserId) {
      throw new Error("FORBIDDEN");
    }
    await this.terminateCall(session, reason, requesterUserId);
    return true;
  }

  async handleMessage(senderUserId: string, rawText: string): Promise<void> {
    let parsed: { type?: unknown; payload?: unknown };
    try {
      parsed = JSON.parse(rawText) as { type?: unknown; payload?: unknown };
    } catch {
      this.emitError(senderUserId, undefined, "INVALID_JSON", "Malformed JSON signaling frame.");
      return;
    }

    const eventType = typeof parsed.type === "string" ? parsed.type : "";
    const payload = (parsed.payload && typeof parsed.payload === "object" ? parsed.payload : {}) as Record<string, unknown>;

    switch (eventType) {
      case "call.invite":
        await this.onInvite(senderUserId, payload);
        break;
      case "call.ringing":
        await this.onRinging(senderUserId, payload);
        break;
      case "call.accept":
        await this.onAccept(senderUserId, payload);
        break;
      case "call.reject":
        await this.onReject(senderUserId, payload);
        break;
      case "call.offer":
        await this.onOffer(senderUserId, payload);
        break;
      case "call.answer":
        await this.onAnswer(senderUserId, payload);
        break;
      case "call.ice_candidate":
        await this.onIceCandidate(senderUserId, payload);
        break;
      case "call.end":
        await this.onEnd(senderUserId, payload);
        break;
      case "call.busy":
        await this.onBusySignal(senderUserId, payload);
        break;
      default:
        this.emitError(senderUserId, undefined, "UNKNOWN_EVENT", `Unsupported signaling event: ${eventType}`);
    }
  }

  private async onInvite(callerId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = invitePayloadSchema.safeParse(payload);
    if (!valid.success || (!valid.data.calleeId && !valid.data.calleeUsername && !valid.data.conversationId)) {
      this.emitError(callerId, undefined, "INVALID_INVITE", "Provide calleeId, calleeUsername, or private conversationId and callType (VOICE|VIDEO).");
      return;
    }

    if (this.userToActiveCallId.has(callerId)) {
      this.emitError(callerId, undefined, "CALL_ALREADY_ACTIVE", "Finish your current call before starting a new call.");
      return;
    }

    const caller = await this.store.findUserByIdOrUsername(callerId, undefined);
    const normalizedUsername = valid.data.calleeUsername?.trim().replace(/^@/, "").toLowerCase();
    let callee = (valid.data.calleeId || normalizedUsername)
      ? await this.store.findUserByIdOrUsername(valid.data.calleeId, normalizedUsername)
      : null;

    if (!callee && valid.data.conversationId && this.store.findPeerInPrivateConversation) {
      callee = await this.store.findPeerInPrivateConversation(valid.data.conversationId, callerId);
    }

    if (!caller || !callee) {
      this.emitError(callerId, undefined, "USER_NOT_FOUND", "Target BLACK user could not be found.");
      return;
    }

    if (callee.id === caller.id) {
      this.emitError(callerId, undefined, "SELF_CALL_NOT_ALLOWED", "You cannot call your own account.");
      return;
    }

    const blocked = await this.store.isBlockedBetween(caller.id, callee.id);
    if (blocked) {
      this.emitError(callerId, undefined, "CALL_BLOCKED", "Call rejected due to account block settings.");
      return;
    }

    const callId = crypto.randomUUID();
    const now = new Date();

    if (this.userToActiveCallId.has(callee.id)) {
      const busySession: CallSessionRecord = {
        id: callId,
        callerId: caller.id,
        calleeId: callee.id,
        conversationId: valid.data.conversationId ?? null,
        callType: valid.data.callType,
        state: "ENDED",
        endReason: "BUSY",
        startedAt: now,
        answeredAt: null,
        endedAt: now,
        durationSeconds: 0
      };
      await this.store.createCallSession(busySession);
      this.dispatcher.sendToUser(caller.id, {
        type: "call.busy",
        payload: {
          callId,
          calleeId: callee.id,
          calleeUsername: callee.username,
          calleeDisplayName: callee.displayName,
          callType: valid.data.callType
        }
      });
      return;
    }

    if (!this.dispatcher.isUserConnected(callee.id)) {
      const offlineSession: CallSessionRecord = {
        id: callId,
        callerId: caller.id,
        calleeId: callee.id,
        conversationId: valid.data.conversationId ?? null,
        callType: valid.data.callType,
        state: "ENDED",
        endReason: "UNAVAILABLE",
        startedAt: now,
        answeredAt: null,
        endedAt: now,
        durationSeconds: 0
      };
      await this.store.createCallSession(offlineSession);
      this.dispatcher.sendToUser(caller.id, {
        type: "call.end",
        payload: {
          callId,
          reason: "UNAVAILABLE",
          durationSeconds: 0
        }
      });
      return;
    }

    const session: CallSessionRecord = {
      id: callId,
      callerId: caller.id,
      calleeId: callee.id,
      conversationId: valid.data.conversationId ?? null,
      callType: valid.data.callType,
      state: "INVITING",
      endReason: null,
      startedAt: now,
      answeredAt: null,
      endedAt: null,
      durationSeconds: 0
    };

    await this.store.createCallSession(session);
    this.activeCalls.set(callId, session);
    this.userToActiveCallId.set(caller.id, callId);
    this.userToActiveCallId.set(callee.id, callId);
    this.peerProfiles.set(callId, { caller, callee });

    const ringTimer = setTimeout(() => {
      const current = this.activeCalls.get(callId);
      if (current && (current.state === "INVITING" || current.state === "RINGING")) {
        void this.expireRingTimeout(current);
      }
    }, this.ringTimeoutMs);
    this.ringTimers.set(callId, ringTimer);

    this.dispatcher.sendToUser(caller.id, {
      type: "call.invite.ack",
      payload: {
        callId,
        calleeId: callee.id,
        calleeUsername: callee.username,
        calleeDisplayName: callee.displayName,
        callType: session.callType
      }
    });

    this.dispatcher.sendToUser(callee.id, {
      type: "call.invite",
      payload: {
        callId,
        callerId: caller.id,
        callerUsername: caller.username,
        callerDisplayName: caller.displayName,
        conversationId: session.conversationId,
        callType: session.callType
      }
    });
  }

  private async onRinging(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = callIdPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_PAYLOAD", "Valid callId required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session || senderId !== session.calleeId) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Only callee can confirm ringing.");
      return;
    }
    if (session.state !== "INVITING" && session.state !== "RINGING") return;

    session.state = "RINGING";
    await this.store.updateCallSession(session);
    this.dispatcher.sendToUser(session.callerId, {
      type: "call.ringing",
      payload: { callId: session.id, calleeId: session.calleeId }
    });
  }

  private async onAccept(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = callIdPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_PAYLOAD", "Valid callId required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session || senderId !== session.calleeId) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Only the callee can accept this call.");
      return;
    }
    if (session.state !== "INVITING" && session.state !== "RINGING") {
      this.emitError(senderId, session.id, "INVALID_STATE", `Cannot accept call in state ${session.state}.`);
      return;
    }

    this.clearRingTimer(session.id);
    session.state = "CONNECTING";
    await this.store.updateCallSession(session);

    const profiles = this.peerProfiles.get(session.id);
    this.dispatcher.sendToUser(session.callerId, {
      type: "call.accept",
      payload: {
        callId: session.id,
        calleeId: session.calleeId,
        calleeUsername: profiles?.callee.username,
        calleeDisplayName: profiles?.callee.displayName
      }
    });
  }

  private async onReject(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = callIdPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_PAYLOAD", "Valid callId required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Call not found or unauthorized.");
      return;
    }
    if (session.state === "ENDED") return;

    const reason = valid.data.reason ?? (senderId === session.calleeId ? "REJECTED" : "CANCELLED");
    this.clearRingTimer(session.id);
    session.state = "ENDED";
    session.endReason = reason;
    session.endedAt = new Date();
    session.durationSeconds = 0;
    await this.store.updateCallSession(session);
    this.cleanupSessionMaps(session);

    const peerId = senderId === session.callerId ? session.calleeId : session.callerId;
    this.dispatcher.sendToUser(peerId, {
      type: "call.reject",
      payload: { callId: session.id, reason }
    });
  }

  private async onOffer(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = sdpPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_SDP", "Valid callId and SDP offer required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Unauthorized SDP offer.");
      return;
    }
    if (session.state !== "CONNECTING" && session.state !== "ACTIVE") {
      this.emitError(senderId, session.id, "INVALID_STATE", `Cannot send SDP offer while call is ${session.state}.`);
      return;
    }

    const peerId = senderId === session.callerId ? session.calleeId : session.callerId;
    this.dispatcher.sendToUser(peerId, {
      type: "call.offer",
      payload: {
        callId: session.id,
        fromUserId: senderId,
        sdp: valid.data.sdp
      }
    });
  }

  private async onAnswer(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = sdpPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_SDP", "Valid callId and SDP answer required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Unauthorized SDP answer.");
      return;
    }
    if (session.state !== "CONNECTING" && session.state !== "ACTIVE") {
      this.emitError(senderId, session.id, "INVALID_STATE", `Cannot send SDP answer while call is ${session.state}.`);
      return;
    }

    if (session.state === "CONNECTING") {
      session.state = "ACTIVE";
      session.answeredAt = session.answeredAt ?? new Date();
      await this.store.updateCallSession(session);
    }

    const peerId = senderId === session.callerId ? session.calleeId : session.callerId;
    this.dispatcher.sendToUser(peerId, {
      type: "call.answer",
      payload: {
        callId: session.id,
        fromUserId: senderId,
        sdp: valid.data.sdp
      }
    });
  }

  private async onIceCandidate(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = icePayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_ICE", "Valid ICE candidate payload required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session || session.state === "ENDED") {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Unauthorized or ended call ICE candidate.");
      return;
    }

    const peerId = senderId === session.callerId ? session.calleeId : session.callerId;
    this.dispatcher.sendToUser(peerId, {
      type: "call.ice_candidate",
      payload: {
        callId: session.id,
        fromUserId: senderId,
        candidate: valid.data.candidate,
        sdpMid: valid.data.sdpMid ?? null,
        sdpMLineIndex: valid.data.sdpMLineIndex
      }
    });
  }

  private async onEnd(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = callIdPayloadSchema.safeParse(payload);
    if (!valid.success) {
      this.emitError(senderId, undefined, "INVALID_PAYLOAD", "Valid callId required.");
      return;
    }
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session) {
      this.emitError(senderId, valid.data.callId, "UNAUTHORIZED_SIGNAL", "Unauthorized call.end signal.");
      return;
    }
    if (session.state === "ENDED") return;

    await this.terminateCall(session, valid.data.reason ?? "COMPLETED", senderId);
  }

  private async onBusySignal(senderId: string, payload: Record<string, unknown>): Promise<void> {
    const valid = callIdPayloadSchema.safeParse(payload);
    if (!valid.success) return;
    const session = this.getAuthorizedSession(valid.data.callId, senderId);
    if (!session || senderId !== session.calleeId || session.state === "ENDED") return;

    this.clearRingTimer(session.id);
    session.state = "ENDED";
    session.endReason = "BUSY";
    session.endedAt = new Date();
    session.durationSeconds = 0;
    await this.store.updateCallSession(session);
    this.cleanupSessionMaps(session);

    this.dispatcher.sendToUser(session.callerId, {
      type: "call.busy",
      payload: { callId: session.id, calleeId: session.calleeId }
    });
  }

  private async expireRingTimeout(session: CallSessionRecord): Promise<void> {
    this.clearRingTimer(session.id);
    session.state = "ENDED";
    session.endReason = "TIMEOUT";
    session.endedAt = new Date();
    session.durationSeconds = 0;
    await this.store.updateCallSession(session);
    this.cleanupSessionMaps(session);

    const event = {
      type: "call.timeout",
      payload: { callId: session.id, reason: "TIMEOUT" }
    };
    this.dispatcher.sendToUser(session.callerId, event);
    this.dispatcher.sendToUser(session.calleeId, event);
  }

  private async terminateCall(session: CallSessionRecord, reason: string, initiatorId: string): Promise<void> {
    this.clearRingTimer(session.id);
    const endedAt = new Date();
    const durationSeconds = session.answeredAt
      ? Math.max(0, Math.round((endedAt.getTime() - session.answeredAt.getTime()) / 1000))
      : 0;

    session.state = "ENDED";
    session.endReason = reason;
    session.endedAt = endedAt;
    session.durationSeconds = durationSeconds;
    await this.store.updateCallSession(session);
    this.cleanupSessionMaps(session);

    const peerId = initiatorId === session.callerId ? session.calleeId : session.callerId;
    this.dispatcher.sendToUser(peerId, {
      type: "call.end",
      payload: {
        callId: session.id,
        reason,
        durationSeconds
      }
    });
  }

  private getAuthorizedSession(callId: string, userId: string): CallSessionRecord | null {
    const session = this.activeCalls.get(callId);
    if (!session) return null;
    if (session.callerId !== userId && session.calleeId !== userId) return null;
    return session;
  }

  private cleanupSessionMaps(session: CallSessionRecord): void {
    this.activeCalls.delete(session.id);
    this.peerProfiles.delete(session.id);
    if (this.userToActiveCallId.get(session.callerId) === session.id) {
      this.userToActiveCallId.delete(session.callerId);
    }
    if (this.userToActiveCallId.get(session.calleeId) === session.id) {
      this.userToActiveCallId.delete(session.calleeId);
    }
  }

  private clearRingTimer(callId: string): void {
    const timer = this.ringTimers.get(callId);
    if (timer) {
      clearTimeout(timer);
      this.ringTimers.delete(callId);
    }
  }

  private emitError(userId: string, callId: string | undefined, code: string, message: string): void {
    this.dispatcher.sendToUser(userId, {
      type: "call.error",
      payload: {
        callId: callId ?? null,
        code,
        message
      }
    });
  }

  dispose(): void {
    for (const t of this.ringTimers.values()) clearTimeout(t);
    for (const t of this.disconnectTimers.values()) clearTimeout(t);
    this.ringTimers.clear();
    this.disconnectTimers.clear();
    this.activeCalls.clear();
    this.userToActiveCallId.clear();
    this.peerProfiles.clear();
  }
}
