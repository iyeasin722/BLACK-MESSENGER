-- Migration 003 DOWN: Rollback Media, Notifications, and Outbox Events tables

DROP TABLE IF EXISTS outbox_events CASCADE;
DROP TABLE IF EXISTS notifications CASCADE;
DROP TABLE IF EXISTS media_upload_chunks CASCADE;
DROP TABLE IF EXISTS media_files CASCADE;
