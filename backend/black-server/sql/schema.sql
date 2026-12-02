-- BLACK MESSENGER — Independent BLACK Mode PostgreSQL Schema (Stage 1)
-- Owner: Yeasin Ali | Brand: Powered by Yeasin XYZ

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username        VARCHAR(32) NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    display_name    VARCHAR(80) NOT NULL,
    password_hash   TEXT NOT NULL,
    avatar_url      TEXT,
    bio             VARCHAR(280) DEFAULT '',
    is_suspended    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS sessions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash  TEXT NOT NULL,
    device_label        VARCHAR(120),
    expires_at          TIMESTAMPTZ NOT NULL,
    revoked_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sessions_user_id ON sessions(user_id);

CREATE TABLE IF NOT EXISTS conversations (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type            VARCHAR(16) NOT NULL CHECK (type IN ('PRIVATE', 'GROUP', 'CHANNEL')),
    title           VARCHAR(120) NOT NULL,
    handle          VARCHAR(64) UNIQUE,
    created_by      UUID NOT NULL REFERENCES users(id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS conversation_members (
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role            VARCHAR(16) NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (conversation_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_conv_members_user ON conversation_members(user_id);

CREATE TABLE IF NOT EXISTS upload_sessions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    file_name       VARCHAR(255) NOT NULL,
    mime_type       VARCHAR(128) NOT NULL,
    total_bytes     BIGINT NOT NULL CHECK (total_bytes > 0),
    chunk_size      INTEGER NOT NULL CHECK (chunk_size > 0),
    received_bytes  BIGINT NOT NULL DEFAULT 0,
    storage_key     TEXT NOT NULL,
    status          VARCHAR(24) NOT NULL DEFAULT 'IN_PROGRESS' CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS upload_chunks (
    upload_id       UUID NOT NULL REFERENCES upload_sessions(id) ON DELETE CASCADE,
    chunk_index     INTEGER NOT NULL CHECK (chunk_index >= 0),
    byte_length     INTEGER NOT NULL CHECK (byte_length > 0),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (upload_id, chunk_index)
);

CREATE TABLE IF NOT EXISTS messages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id       UUID NOT NULL REFERENCES users(id),
    client_msg_id   UUID NOT NULL,
    body            TEXT NOT NULL,
    attachment_id   UUID REFERENCES upload_sessions(id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (sender_id, client_msg_id)
);

CREATE INDEX IF NOT EXISTS idx_messages_conv_time ON messages(conversation_id, created_at DESC);

CREATE TABLE IF NOT EXISTS message_receipts (
    message_id      UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status          VARCHAR(16) NOT NULL CHECK (status IN ('DELIVERED', 'READ')),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS user_blocks (
    blocker_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason          VARCHAR(255) DEFAULT '',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (blocker_id, blocked_id)
);

CREATE TABLE IF NOT EXISTS abuse_reports (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id     UUID NOT NULL REFERENCES users(id),
    target_user_id  UUID REFERENCES users(id),
    conversation_id UUID REFERENCES conversations(id),
    category        VARCHAR(64) NOT NULL,
    details         TEXT NOT NULL,
    status          VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Stage 4: 1:1 WebRTC Call Sessions & Call Logs
CREATE TABLE IF NOT EXISTS call_sessions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller_id           UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    callee_id           UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    conversation_id     UUID REFERENCES conversations(id) ON DELETE SET NULL,
    call_type           VARCHAR(12) NOT NULL CHECK (call_type IN ('VOICE', 'VIDEO')),
    state               VARCHAR(24) NOT NULL CHECK (state IN ('INVITING', 'RINGING', 'CONNECTING', 'ACTIVE', 'ENDED')),
    end_reason          VARCHAR(32),
    started_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    answered_at         TIMESTAMPTZ,
    ended_at            TIMESTAMPTZ,
    duration_seconds    INTEGER NOT NULL DEFAULT 0 CHECK (duration_seconds >= 0),
    CONSTRAINT chk_no_self_call CHECK (caller_id <> callee_id)
);

CREATE INDEX IF NOT EXISTS idx_call_sessions_caller ON call_sessions(caller_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_call_sessions_callee ON call_sessions(callee_id, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_call_sessions_active ON call_sessions(state) WHERE state <> 'ENDED';
