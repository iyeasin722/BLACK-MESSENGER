-- BLACK MESSENGER — Stage 4 Migration: Real-Time Calling & ICE Telemetry
-- Owner: Yeasin Ali | Brand: Powered by Yeasin XYZ
-- Apply with: psql "$DATABASE_URL" -f backend/black-server/sql/migrations/002_stage4_calling.sql

CREATE EXTENSION IF NOT EXISTS pgcrypto;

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
