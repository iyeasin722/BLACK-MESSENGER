# BLACK SERVER — BLACK MESSENGER Backend

Production-oriented Node.js + TypeScript + Express + PostgreSQL + Redis + WebSocket backend for **BLACK MESSENGER** (`BLACK / WHITE / CYAN #06B6D4`).

> **Scope & Compatibility Notice:** BLACK SERVER operates alongside the existing BLACK MESSENGER Android app without altering Android's TDLib MTProto authentication, Telegram API keys, or existing Telegram messaging flows.

## Architecture Overview

- **API Gateway & Security (`src/app.ts`, `src/middleware/`)**: Express v1 router, Helmet security headers, strict CORS allowlist, Redis sliding-window rate limiting, Pino structured logging with secret redaction, Zod input validation, and request ID correlation.
- **Auth & Sessions (`src/modules/auth/`, `src/modules/devices/`)**: Phone/Email/Username registration & login, `bcrypt` password hashing, HMAC-SHA256 OTP challenges with attempt limits, JWT access tokens, rotating SHA-256 refresh tokens with reuse detection, multi-device session tracking, and password reset revocation.
- **Messaging, Groups & Channels (`src/modules/conversations/`, `src/modules/messages/`, `src/modules/groups/`, `src/modules/channels/`)**: Private chats, Saved Messages, Groups, Read-only Broadcast Channels, idempotent `clientMessageId` deduplication, reply/forward/edit/soft-delete, emoji reactions, read/delivery receipts, search, and sync.
- **Real-Time WebSocket & Pub/Sub (`src/websocket/`)**: Authenticated `/ws` gateway with heartbeat monitoring, `ackId` delivery confirmation, typing indicators, online/offline presence, WebRTC call signaling relay, and Redis Pub/Sub multi-instance fanout.
- **Media Storage (`src/modules/media/`)**: Pluggable Local / S3 / Cloudflare R2 adapters, MIME allowlist, size limits, path confinement, signed upload/download URLs, and resumable chunked uploads.
- **Notifications & Outbox Worker (`src/modules/notifications/`, `src/workers/`)**: Transactional PostgreSQL `outbox_events` polling with exponential retry backoff and FCM v1 HTTP push delivery honoring per-device preferences.

## Security & Protocol Honesty

- Passwords are stored exclusively as `bcrypt` hashes; refresh tokens as SHA-256 hashes; OTP codes as HMAC-SHA256 digests.
- Secret Chats on BLACK SERVER are **not** claimed to provide end-to-end encryption (E2EE) unless a dedicated client-side Double Ratchet / key-exchange protocol is implemented on both clients (`capabilities.modules.secretChatsEndToEndEncrypted === false`).

## Documentation

- [REST API v1 Reference](docs/API.md)
- [WebSocket Protocol Reference](docs/WEBSOCKET.md)
- [Installation & Production Deployment](docs/DEPLOYMENT.md)
