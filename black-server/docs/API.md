# BLACK SERVER — REST API v1 Documentation

Base URL: `/api/v1`  
Content-Type: `application/json` (except `POST /api/v1/media/upload` multipart form uploads)  
Authentication: `Authorization: Bearer <accessToken>`

---

## 1. Health & Readiness

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | Public | Liveness probe returning server status and branding. |
| `GET` | `/ready` | Public | Readiness probe verifying PostgreSQL and Redis connectivity. |

---

## 2. Authentication (`/api/v1/auth`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Public | Register with `phoneNumber` (E.164) and/or `email`, `password` (min 8), `displayName`, optional `username`, and `device`. Hashes password via `bcrypt` (cost 12) and dispatches 6-digit HMAC-hashed OTP. |
| `POST` | `/auth/login` | Public | Authenticate via `phoneNumber`, `email`, or `username` + `password` and `device`. Issues JWT access token + rotating opaque refresh token. |
| `POST` | `/auth/verify-otp` | Public | Verify 6-digit OTP (`target`, `channel`, `purpose`, `code`). Enforces max 5 attempts & expiry. |
| `POST` | `/auth/refresh` | Public | Rotate refresh token (`refreshToken`). Implements reuse detection: replaying an already-rotated token revokes the entire token family and active session. |
| `POST` | `/auth/logout` | Bearer | Revoke current session & refresh tokens (`{ allDevices?: boolean }`). |
| `POST` | `/auth/forgot-password` | Public | Issue password reset OTP (`target`, `channel`) without leaking account existence. |
| `POST` | `/auth/reset-password` | Public | Verify reset OTP, update `bcrypt` password hash, and revoke all existing sessions across all devices. |
| `GET` | `/auth/me` | Bearer | Return authenticated user summary, active `sessionId`, and `deviceId`. |

---

## 3. Users (`/api/v1/users`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/users/search?q=&limit=&offset=` | Bearer | Search active users by username or display name, excluding blocked relationships. |
| `GET` | `/users/:id` | Bearer | Get public profile respecting privacy rules (`privacyLastSeen`, `privacyProfilePhoto`) and block status. |
| `PATCH` | `/users/me` | Bearer | Update `displayName`, `bio`, `username`, `avatarMediaId`, privacy settings, `preferredTheme` (`black_cyan` \| `dark` \| `light` \| `system`), and `languageCode`. |
| `DELETE` | `/users/me` | Bearer | Soft-delete account and revoke all active sessions and refresh tokens. |
| `POST` | `/users/:id/block` | Bearer | Block user (`{ reason?: string }`). |
| `DELETE` | `/users/:id/block` | Bearer | Unblock user. |
| `POST` | `/users/:id/report` | Bearer | Submit moderation report (`{ reason, details? }`). |

---

## 4. Devices (`/api/v1/devices`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/devices` | Bearer | List active linked devices and session counts. |
| `PATCH` | `/devices/current/push` | Bearer | Register/update `pushToken`, `pushProvider`, and granular notification toggles (`notifyMessages`, `notifyGroups`, `notifyChannels`, `notifyCalls`). |
| `DELETE` | `/devices/:id` | Bearer | Remotely revoke a device and invalidate all of its sessions and refresh tokens. |

---

## 5. Conversations (`/api/v1/conversations`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/conversations` | Bearer | Create or fetch idempotent `private` (`targetUserId`) or `saved` conversation. |
| `GET` | `/conversations` | Bearer | List conversations ordered by latest activity, including unread counters and mute status. |
| `GET` | `/conversations/:id` | Bearer | Fetch conversation details and member roster (member access enforced). |
| `DELETE` | `/conversations/:id` | Bearer | Leave or delete conversation depending on conversation type and role. |

---

## 6. Messages (`/api/v1/messages` & `/api/v1/conversations/:id/messages`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/messages` | Bearer | Send `text`, `image`, `video`, `audio`, `file`, or `system` message. Supports `clientMessageId` idempotency, `replyToMessageId`, `forwardedFromMessageId`, and `attachments`. Writes transactional `outbox_events` and publishes via Redis Pub/Sub. |
| `GET` | `/conversations/:id/messages` | Bearer | Paginate/search/sync messages (`?limit=&offset=&q=&since=`) including attachments and reactions. |
| `PATCH` | `/messages/:id` | Bearer | Edit message authored by caller and broadcast `message.updated`. |
| `DELETE` | `/messages/:id` | Bearer | Soft-delete message (author or group/channel admin/owner) and broadcast `message.deleted`. |
| `POST` | `/messages/:id/reactions` | Bearer | Toggle emoji reaction (`{ emoji }`). |
| `POST` | `/messages/:id/read` | Bearer | Record read receipt, reset `unread_count`, and broadcast `message.read`. |
| `POST` | `/messages/:id/delivered` | Bearer | Record delivery receipt and broadcast `message.delivered`. |

---

## 7. Groups (`/api/v1/groups`) & Channels (`/api/v1/channels`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/groups` | Bearer | Create group conversation and initial member list. |
| `GET` | `/groups/:id` | Bearer | Retrieve group metadata and members (checks membership if private). |
| `PATCH` | `/groups/:id` | Bearer | Update title, description, or visibility (owner/admin only). |
| `POST` | `/groups/:id/members` | Bearer | Add/promote member (`{ userId, role }`, owner/admin only). |
| `DELETE` | `/groups/:id/members/:userId` | Bearer | Remove member or leave group. |
| `POST` | `/channels` | Bearer | Create broadcast channel (`title`, optional `username`, `description`, `isPublic`). |
| `GET` | `/channels/:id` | Bearer | Fetch channel metadata and subscription state. |
| `POST` | `/channels/:id/subscribe` | Bearer | Subscribe to a public channel and increment `subscriber_count`. |
| `DELETE` | `/channels/:id/subscribe` | Bearer | Unsubscribe from a channel. |

---

## 8. Media (`/api/v1/media`) & Notifications (`/api/v1/notifications`)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/media/upload` | Bearer | Multipart upload (`file`, optional `conversationId`, `width`, `height`, `durationMs`) OR JSON request (`{ fileName, mimeType, sizeBytes, mediaKind }`) returning a signed upload URL. |
| `POST` | `/media/:id/chunks` | Bearer | Upload base64 chunk (`{ chunkIndex, totalChunks, byteOffset, dataBase64 }`) with progress reporting and automatic assembly on final chunk. |
| `GET` | `/media/:id` | Bearer | Fetch media metadata and fresh signed download URL (owner or conversation member only). |
| `GET` | `/media/:id/download` | Signed URL or Bearer | Stream stored media object safely. |
| `DELETE` | `/media/:id` | Bearer | Delete media object from storage and mark metadata deleted (owner only). |
| `GET` | `/notifications` | Bearer | List user notifications (`?limit=&offset=`). |
| `POST` | `/notifications/:id/read` | Bearer | Mark notification as read. |
| `GET` | `/capabilities` | Bearer | Inspect modular feature availability and protocol capabilities. |
| `POST` | `/saved-messages` | Bearer | Get or initialize personal Saved Messages conversation. |
