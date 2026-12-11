# BLACK SERVER — Real-Time WebSocket Protocol (`/ws`)

## 1. Connection & Authentication

Connect over `ws://host:8080/ws` (development) or `wss://your-domain/ws` (production via Nginx).

Provide a valid JWT access token using one of:
1. Header: `Authorization: Bearer <accessToken>`
2. Query string: `/ws?token=<accessToken>`
3. Subprotocol: `Sec-WebSocket-Protocol: bearer,<accessToken>`

Connections with missing, expired, or revoked sessions are immediately rejected with an `error` frame and WebSocket close code `4001`.

On success, the server emits:

```json
{
  "type": "connection.ready",
  "data": {
    "userId": "uuid",
    "sessionId": "uuid",
    "deviceId": "uuid",
    "heartbeatIntervalMs": 25000
  },
  "timestamp": "2026-12-11T09:00:00.000Z"
}
```

## 2. Heartbeat & Reconnection

- Server sends WebSocket protocol-level `ping` frames every `WS_HEARTBEAT_INTERVAL_MS`.
- Clients that fail to reply with `pong` within the next interval are terminated so presence flips cleanly to `offline`.
- Application-level keepalive (`{ "type": "ping", "ackId": "..." }`) receives `{ "type": "pong", "ackId": "..." }`.
- For automatic reconnection, pass the same `clientMessageId` UUID on `message.send` retries so PostgreSQL deduplicates safely.

## 3. Client -> Server Events

Every frame supports an optional `"ackId": "<client-correlation-id>"`.

| `type` | Payload Fields | Description |
| :--- | :--- | :--- |
| `message.send` | `conversationId`, `clientMessageId?`, `messageType?`, `body`, `replyToMessageId?`, `forwardedFromMessageId?`, `metadata?` | Persists message in PostgreSQL + outbox and fans out `message.new` via Redis Pub/Sub. |
| `message.edit` | `messageId`, `body` | Edits caller's message and fans out `message.updated`. |
| `message.delete` | `messageId` | Soft-deletes authorized message and fans out `message.deleted`. |
| `message.read` | `messageId` | Records read receipt and fans out `message.read`. |
| `typing.start` | `conversationId` | Verifies conversation membership and broadcasts `typing.start`. |
| `typing.stop` | `conversationId` | Verifies conversation membership and broadcasts `typing.stop`. |
| `user.online` | `{}` | Marks user online in Redis presence set and notifies peers (`user.status`). |
| `user.offline` | `{}` | Marks user offline, updates `last_seen_at`, and notifies peers (`user.status`). |
| `call.signal` | `conversationId`, `signalType` (`offer`\|`answer`\|`ice`\|`hangup`\|`ringing`), `callId`, `data` | Relays WebRTC signaling payloads among authorized conversation participants. |
| `ping` | `{}` | Application ping returning `pong`. |

## 4. Server -> Client Events

| `type` | Description |
| :--- | :--- |
| `connection.ready` | Sent immediately after JWT + active session verification succeeds. |
| `ack` | Reliable delivery acknowledgement echoing client `ackId` and operation result. |
| `message.new` | New message delivered to all conversation members via Redis Pub/Sub. |
| `message.updated` | Message body edit or reaction update. |
| `message.deleted` | Message soft-delete notification. |
| `message.delivered` | Delivery receipt broadcast. |
| `message.read` | Read receipt broadcast. |
| `typing.start` | Member started typing in a conversation. |
| `typing.stop` | Member stopped typing in a conversation. |
| `user.status` | Peer transitioned `online` or `offline` (includes `lastSeenAt` when offline). |
| `call.signal` | Relayed WebRTC SDP/ICE/call state signal (`fromUserId`, `signalType`, `callId`, `data`). |
| `pong` | Reply to client `ping`. |
| `error` | Validation, permission, or runtime error (`{ code, message }`). |
