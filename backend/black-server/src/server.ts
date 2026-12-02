import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import path from "node:path";
import express, { NextFunction, Request, Response } from "express";
import jwt from "jsonwebtoken";
import { Pool } from "pg";
import { WebSocket, WebSocketServer } from "ws";
import { z } from "zod";
import { CallPersistenceAdapter, CallSessionRecord, CallSignalingEngine } from "./calls/callSignaling.js";
import { buildIceServersPayload } from "./calls/iceConfig.js";

const PORT = Number(process.env.PORT ?? 8443);
const JWT_SECRET = process.env.JWT_SECRET || crypto.randomBytes(32).toString("hex");
const JWT_REFRESH_SECRET = process.env.JWT_REFRESH_SECRET || crypto.randomBytes(32).toString("hex");
const UPLOAD_ROOT = path.resolve(process.env.UPLOAD_STORAGE_DIR ?? "./storage/uploads");
fs.mkdirSync(UPLOAD_ROOT, { recursive: true });

if (!process.env.JWT_SECRET) {
  console.warn("[BLACK-SERVER] JWT_SECRET not set in env; using ephemeral in-memory dev key.");
}

const pool = new Pool({
  connectionString: process.env.DATABASE_URL
});

const ALLOWED_MIME_TYPES = new Set([
  "image/jpeg",
  "image/png",
  "image/webp",
  "video/mp4",
  "audio/mpeg",
  "audio/mp4",
  "application/pdf",
  "application/octet-stream"
]);
const MAX_UPLOAD_BYTES = 250 * 1024 * 1024; // 250 MB cap

interface AuthPayload {
  sub: string;
  username: string;
}

interface AuthedRequest extends Request {
  auth?: AuthPayload;
}

function hashPassword(password: string): string {
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(password, salt, 64).toString("hex");
  return `${salt}:${derived}`;
}

function verifyPassword(password: string, stored: string): boolean {
  const [salt, keyHex] = stored.split(":");
  if (!salt || !keyHex) return false;
  const derived = crypto.scryptSync(password, salt, 64);
  const keyBuf = Buffer.from(keyHex, "hex");
  return derived.length === keyBuf.length && crypto.timingSafeEqual(derived, keyBuf);
}

function requireAuth(req: AuthedRequest, res: Response, next: NextFunction): void {
  const authHeader = req.headers.authorization;
  if (!authHeader?.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Bearer token" });
    return;
  }
  try {
    const token = authHeader.slice(7);
    const decoded = jwt.verify(token, JWT_SECRET) as AuthPayload;
    req.auth = decoded;
    next();
  } catch {
    res.status(401).json({ error: "Invalid or expired token" });
  }
}

const app = express();
app.use(express.json({ limit: "1mb" }));

const registerSchema = z.object({
  username: z.string().min(3).max(32).regex(/^[a-zA-Z0-9_]+$/),
  email: z.string().email().max(255),
  displayName: z.string().min(1).max(80),
  password: z.string().min(8).max(128)
});

const loginSchema = z.object({
  identifier: z.string().min(3).max(255),
  password: z.string().min(8).max(128)
});

app.get("/health", (_req, res) => {
  res.json({ service: "black-messenger-server", stage: 4, status: "ok" });
});

app.post("/api/v1/auth/register", async (req, res) => {
  const parsed = registerSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid registration input" });
    return;
  }
  const { username, email, displayName, password } = parsed.data;
  const passwordHash = hashPassword(password);

  try {
    const result = await pool.query(
      `INSERT INTO users (username, email, display_name, password_hash)
       VALUES ($1, $2, $3, $4)
       RETURNING id, username, display_name, avatar_url`,
      [username.toLowerCase(), email.toLowerCase(), displayName, passwordHash]
    );
    const user = result.rows[0];
    const accessToken = jwt.sign({ sub: user.id, username: user.username }, JWT_SECRET, { expiresIn: "15m" });
    const refreshToken = jwt.sign({ sub: user.id, username: user.username }, JWT_REFRESH_SECRET, { expiresIn: "30d" });

    res.status(201).json({
      accessToken,
      refreshToken,
      user: {
        id: user.id,
        username: user.username,
        displayName: user.display_name,
        avatarUrl: user.avatar_url
      }
    });
  } catch {
    res.status(409).json({ error: "Username or email already exists" });
  }
});

app.post("/api/v1/auth/login", async (req, res) => {
  const parsed = loginSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid credentials format" });
    return;
  }
  const { identifier, password } = parsed.data;
  const result = await pool.query(
    `SELECT id, username, display_name, avatar_url, password_hash
     FROM users
     WHERE username = $1 OR email = $1
     LIMIT 1`,
    [identifier.toLowerCase()]
  );
  const user = result.rows[0];
  if (!user || !verifyPassword(password, user.password_hash)) {
    res.status(401).json({ error: "Invalid username or password" });
    return;
  }

  const accessToken = jwt.sign({ sub: user.id, username: user.username }, JWT_SECRET, { expiresIn: "15m" });
  const refreshToken = jwt.sign({ sub: user.id, username: user.username }, JWT_REFRESH_SECRET, { expiresIn: "30d" });
  res.json({
    accessToken,
    refreshToken,
    user: {
      id: user.id,
      username: user.username,
      displayName: user.display_name,
      avatarUrl: user.avatar_url
    }
  });
});

app.get("/api/v1/conversations", requireAuth, async (req: AuthedRequest, res) => {
  const userId = req.auth!.sub;
  const result = await pool.query(
    `SELECT c.id, c.type, c.title, c.handle AS subtitle, c.updated_at AS "updatedAtIso"
     FROM conversations c
     INNER JOIN conversation_members cm ON cm.conversation_id = c.id
     WHERE cm.user_id = $1
     ORDER BY c.updated_at DESC`,
    [userId]
  );
  res.json(result.rows);
});

const sendMessageSchema = z.object({
  conversationId: z.string().uuid(),
  body: z.string().min(1).max(4000),
  attachmentId: z.string().uuid().nullable().optional(),
  clientMessageId: z.string().uuid()
});

app.post("/api/v1/messages", requireAuth, async (req: AuthedRequest, res) => {
  const parsed = sendMessageSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid message payload" });
    return;
  }
  const userId = req.auth!.sub;
  const { conversationId, body, attachmentId, clientMessageId } = parsed.data;

  const memberCheck = await pool.query(
    `SELECT 1 FROM conversation_members WHERE conversation_id = $1 AND user_id = $2`,
    [conversationId, userId]
  );
  if (memberCheck.rowCount === 0) {
    res.status(403).json({ error: "Not a member of this conversation" });
    return;
  }

  const inserted = await pool.query(
    `INSERT INTO messages (conversation_id, sender_id, client_msg_id, body, attachment_id)
     VALUES ($1, $2, $3, $4, $5)
     ON CONFLICT (sender_id, client_msg_id) DO UPDATE SET body = EXCLUDED.body
     RETURNING id, conversation_id AS "conversationId", sender_id AS "senderId", body, attachment_id AS "attachmentId", created_at AS "createdAtIso"`,
    [conversationId, userId, clientMessageId, body, attachmentId ?? null]
  );

  const row = inserted.rows[0];
  broadcastToConversation(conversationId, {
    type: "message.created",
    payload: {
      id: row.id,
      conversationId: row.conversationId,
      senderName: req.auth!.username,
      body: row.body
    }
  });

  res.status(201).json({
    ...row,
    senderName: req.auth!.username,
    deliveryStatus: "SENT"
  });
});

const uploadInitSchema = z.object({
  fileName: z.string().min(1).max(255),
  mimeType: z.string().min(3).max(128),
  totalBytes: z.number().int().positive().max(MAX_UPLOAD_BYTES),
  chunkSizeBytes: z.number().int().min(65536).max(5 * 1024 * 1024)
});

app.post("/api/v1/uploads/init", requireAuth, async (req: AuthedRequest, res) => {
  const parsed = uploadInitSchema.safeParse(req.body);
  if (!parsed.success || !ALLOWED_MIME_TYPES.has(parsed.data.mimeType)) {
    res.status(400).json({ error: "Unsupported file type or invalid upload metadata" });
    return;
  }
  const uploadId = crypto.randomUUID();
  const safeStorageKey = `${uploadId}.part`;
  await pool.query(
    `INSERT INTO upload_sessions (id, user_id, file_name, mime_type, total_bytes, chunk_size, storage_key)
     VALUES ($1, $2, $3, $4, $5, $6, $7)`,
    [uploadId, req.auth!.sub, parsed.data.fileName, parsed.data.mimeType, parsed.data.totalBytes, parsed.data.chunkSizeBytes, safeStorageKey]
  );
  res.status(201).json({ uploadId, chunkSizeBytes: parsed.data.chunkSizeBytes, uploadedChunks: [] });
});

app.patch(
  "/api/v1/uploads/:uploadId/chunk",
  requireAuth,
  express.raw({ type: "*/*", limit: "6mb" }),
  async (req: AuthedRequest, res) => {
    const uploadId = req.params.uploadId;
    const chunkIndex = Number(req.headers["x-chunk-index"]);
    if (!Number.isInteger(chunkIndex) || chunkIndex < 0 || !Buffer.isBuffer(req.body)) {
      res.status(400).json({ error: "Invalid chunk index or binary body" });
      return;
    }

    const sessionRes = await pool.query(
      `SELECT storage_key, total_bytes, received_bytes FROM upload_sessions WHERE id = $1 AND user_id = $2`,
      [uploadId, req.auth!.sub]
    );
    const session = sessionRes.rows[0];
    if (!session) {
      res.status(404).json({ error: "Upload session not found" });
      return;
    }

    const targetPath = path.resolve(UPLOAD_ROOT, path.basename(session.storage_key));
    if (!targetPath.startsWith(UPLOAD_ROOT + path.sep)) {
      res.status(400).json({ error: "Invalid storage path" });
      return;
    }

    fs.appendFileSync(targetPath, req.body);
    await pool.query(
      `INSERT INTO upload_chunks (upload_id, chunk_index, byte_length) VALUES ($1, $2, $3)
       ON CONFLICT DO NOTHING`,
      [uploadId, chunkIndex, req.body.length]
    );
    const updated = await pool.query(
      `UPDATE upload_sessions SET received_bytes = received_bytes + $1, updated_at = NOW()
       WHERE id = $2 RETURNING received_bytes`,
      [req.body.length, uploadId]
    );

    res.json({
      uploadId,
      chunkIndex,
      receivedBytes: Number(updated.rows[0].received_bytes)
    });
  }
);

app.post("/api/v1/uploads/:uploadId/complete", requireAuth, async (req: AuthedRequest, res) => {
  const uploadId = req.params.uploadId;
  const completed = await pool.query(
    `UPDATE upload_sessions SET status = 'COMPLETED', updated_at = NOW()
     WHERE id = $1 AND user_id = $2
     RETURNING id, total_bytes`,
    [uploadId, req.auth!.sub]
  );
  if (completed.rowCount === 0) {
    res.status(404).json({ error: "Upload session not found" });
    return;
  }
  res.json({
    attachmentId: completed.rows[0].id,
    url: `/api/v1/uploads/${completed.rows[0].id}/download`,
    sizeBytes: Number(completed.rows[0].total_bytes)
  });
});

app.post("/api/v1/moderation/block", requireAuth, async (req: AuthedRequest, res) => {
  const targetUserId = String(req.body?.targetUserId ?? "");
  const reason = String(req.body?.reason ?? "").slice(0, 250);
  if (!targetUserId) {
    res.status(400).json({ error: "targetUserId required" });
    return;
  }
  await pool.query(
    `INSERT INTO user_blocks (blocker_id, blocked_id, reason) VALUES ($1, $2, $3)
     ON CONFLICT (blocker_id, blocked_id) DO UPDATE SET reason = EXCLUDED.reason`,
    [req.auth!.sub, targetUserId, reason]
  );
  res.status(204).send();
});

app.post("/api/v1/moderation/report", requireAuth, async (req: AuthedRequest, res) => {
  const category = String(req.body?.category ?? "GENERAL").slice(0, 64);
  const details = String(req.body?.details ?? "").slice(0, 1000);
  await pool.query(
    `INSERT INTO abuse_reports (reporter_id, target_user_id, conversation_id, category, details)
     VALUES ($1, $2, $3, $4, $5)`,
    [req.auth!.sub, req.body?.targetUserId ?? null, req.body?.conversationId ?? null, category, details]
  );
  res.status(201).json({ status: "recorded" });
});

app.get("/api/v1/users/search", requireAuth, async (req: AuthedRequest, res) => {
  const q = String(req.query.q ?? "").trim().replace(/^@/, "").toLowerCase();
  const requesterId = req.auth!.sub;
  const result = q.length === 0
    ? await pool.query(
        `SELECT u.id, u.username, u.display_name AS "displayName", u.avatar_url AS "avatarUrl"
         FROM users u
         WHERE u.id <> $1
           AND u.is_suspended = FALSE
           AND NOT EXISTS (
             SELECT 1 FROM user_blocks b
             WHERE (b.blocker_id = $1 AND b.blocked_id = u.id)
                OR (b.blocker_id = u.id AND b.blocked_id = $1)
           )
         ORDER BY u.username ASC
         LIMIT 25`,
        [requesterId]
      )
    : await pool.query(
        `SELECT u.id, u.username, u.display_name AS "displayName", u.avatar_url AS "avatarUrl"
         FROM users u
         WHERE u.id <> $1
           AND u.is_suspended = FALSE
           AND (u.username ILIKE $2 OR u.display_name ILIKE $2)
           AND NOT EXISTS (
             SELECT 1 FROM user_blocks b
             WHERE (b.blocker_id = $1 AND b.blocked_id = u.id)
                OR (b.blocker_id = u.id AND b.blocked_id = $1)
           )
         ORDER BY u.username ASC
         LIMIT 25`,
        [requesterId, `%${q}%`]
      );
  res.json(result.rows);
});

app.get("/api/v1/calls/ice-servers", requireAuth, (req: AuthedRequest, res) => {
  const payload = buildIceServersPayload(req.auth!.sub);
  res.json(payload);
});

app.get("/api/v1/calls/history", requireAuth, async (req: AuthedRequest, res) => {
  const userId = req.auth!.sub;
  const result = await pool.query(
    `SELECT
       cs.id AS "callId",
       cs.call_type AS "callType",
       cs.state,
       cs.end_reason AS "endReason",
       cs.duration_seconds AS "durationSeconds",
       cs.started_at AS "startedAtIso",
       CASE WHEN cs.caller_id = $1 THEN 'OUTGOING' ELSE 'INCOMING' END AS "direction",
       peer.id AS "peerUserId",
       peer.username AS "peerUsername",
       peer.display_name AS "peerDisplayName"
     FROM call_sessions cs
     INNER JOIN users peer
       ON peer.id = CASE WHEN cs.caller_id = $1 THEN cs.callee_id ELSE cs.caller_id END
     WHERE cs.caller_id = $1 OR cs.callee_id = $1
     ORDER BY cs.started_at DESC
     LIMIT 50`,
    [userId]
  );
  res.json(result.rows);
});

app.post("/api/v1/calls/:callId/end", requireAuth, async (req: AuthedRequest, res) => {
  const callId = String(req.params.callId ?? "");
  try {
    const ended = await callSignalingEngine.endCallFromRest(
      callId,
      req.auth!.sub,
      String(req.body?.reason ?? "COMPLETED").slice(0, 32)
    );
    res.json({ callId, ended });
  } catch (err) {
    if (err instanceof Error && err.message === "FORBIDDEN") {
      res.status(403).json({ error: "Not a participant in this call" });
      return;
    }
    res.status(400).json({ error: "Unable to end call" });
  }
});

const server = http.createServer(app);
const wss = new WebSocketServer({ server, path: "/ws" });
const connectedUsers = new Map<string, Set<WebSocket>>();

const pgCallPersistence: CallPersistenceAdapter = {
  async findUserByIdOrUsername(userId?: string, username?: string) {
    if (userId) {
      const r = await pool.query(
        `SELECT id, username, display_name AS "displayName" FROM users WHERE id = $1 AND is_suspended = FALSE LIMIT 1`,
        [userId]
      );
      return r.rows[0] ?? null;
    }
    if (username) {
      const r = await pool.query(
        `SELECT id, username, display_name AS "displayName" FROM users WHERE username = $1 AND is_suspended = FALSE LIMIT 1`,
        [username.toLowerCase()]
      );
      return r.rows[0] ?? null;
    }
    return null;
  },
  async findPeerInPrivateConversation(conversationId: string, requesterId: string) {
    const r = await pool.query(
      `SELECT u.id, u.username, u.display_name AS "displayName"
       FROM conversations c
       INNER JOIN conversation_members self_cm
         ON self_cm.conversation_id = c.id AND self_cm.user_id = $2
       INNER JOIN conversation_members peer_cm
         ON peer_cm.conversation_id = c.id AND peer_cm.user_id <> $2
       INNER JOIN users u
         ON u.id = peer_cm.user_id AND u.is_suspended = FALSE
       WHERE c.id = $1 AND c.type = 'PRIVATE'
       LIMIT 1`,
      [conversationId, requesterId]
    );
    return r.rows[0] ?? null;
  },
  async isBlockedBetween(userA: string, userB: string) {
    const r = await pool.query(
      `SELECT 1 FROM user_blocks WHERE (blocker_id = $1 AND blocked_id = $2) OR (blocker_id = $2 AND blocked_id = $1) LIMIT 1`,
      [userA, userB]
    );
    return (r.rowCount ?? 0) > 0;
  },
  async createCallSession(session: CallSessionRecord) {
    await pool.query(
      `INSERT INTO call_sessions (id, caller_id, callee_id, conversation_id, call_type, state, end_reason, started_at, answered_at, ended_at, duration_seconds)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11)`,
      [
        session.id,
        session.callerId,
        session.calleeId,
        session.conversationId,
        session.callType,
        session.state,
        session.endReason,
        session.startedAt,
        session.answeredAt,
        session.endedAt,
        session.durationSeconds
      ]
    );
  },
  async updateCallSession(session: CallSessionRecord) {
    await pool.query(
      `UPDATE call_sessions
       SET state = $2, end_reason = $3, answered_at = $4, ended_at = $5, duration_seconds = $6
       WHERE id = $1`,
      [
        session.id,
        session.state,
        session.endReason,
        session.answeredAt,
        session.endedAt,
        session.durationSeconds
      ]
    );
  }
};

const callSignalingEngine = new CallSignalingEngine(
  pgCallPersistence,
  {
    isUserConnected(userId: string) {
      const sockets = connectedUsers.get(userId);
      if (!sockets) return false;
      for (const ws of sockets) {
        if (ws.readyState === WebSocket.OPEN) return true;
      }
      return false;
    },
    sendToUser(userId: string, event: Record<string, unknown>) {
      const sockets = connectedUsers.get(userId);
      if (!sockets) return;
      const encoded = JSON.stringify(event);
      sockets.forEach((ws) => {
        if (ws.readyState === WebSocket.OPEN) {
          ws.send(encoded);
        }
      });
    }
  },
  Number(process.env.CALL_RING_TIMEOUT_MS ?? 45_000)
);

wss.on("connection", (ws, req) => {
  const authHeader = req.headers.authorization;
  if (!authHeader?.startsWith("Bearer ")) {
    ws.close(4001, "Unauthorized");
    return;
  }
  try {
    const payload = jwt.verify(authHeader.slice(7), JWT_SECRET) as AuthPayload;
    const sockets = connectedUsers.get(payload.sub) ?? new Set<WebSocket>();
    sockets.add(ws);
    connectedUsers.set(payload.sub, sockets);
    callSignalingEngine.handleUserConnected(payload.sub);

    ws.on("message", (data) => {
      const text = typeof data === "string" ? data : data.toString("utf8");
      void callSignalingEngine.handleMessage(payload.sub, text);
    });

    ws.on("close", () => {
      sockets.delete(ws);
      if (sockets.size === 0) {
        connectedUsers.delete(payload.sub);
      }
      void callSignalingEngine.handleUserDisconnected(payload.sub);
    });
  } catch {
    ws.close(4001, "Invalid token");
  }
});

async function broadcastToConversation(conversationId: string, event: unknown): Promise<void> {
  const members = await pool.query(
    `SELECT user_id FROM conversation_members WHERE conversation_id = $1`,
    [conversationId]
  );
  const encoded = JSON.stringify(event);
  for (const row of members.rows) {
    const sockets = connectedUsers.get(row.user_id);
    sockets?.forEach((ws) => {
      if (ws.readyState === WebSocket.OPEN) ws.send(encoded);
    });
  }
}

server.listen(PORT, () => {
  console.log(`[BLACK-SERVER] Listening on port ${PORT}`);
});
