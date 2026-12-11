#!/usr/bin/env sh
set -eu

BACKUP_DIR="${BACKUP_DIR:-/var/backups/black-messenger}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
DATABASE_URL="${DATABASE_URL:?DATABASE_URL must be set}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="$BACKUP_DIR/black_messenger_${STAMP}.dump"

echo "[backup] Starting logical PostgreSQL backup to $OUT_FILE"
pg_dump --format=custom --compress=9 --no-owner --no-privileges "$DATABASE_URL" > "$OUT_FILE"
sha256sum "$OUT_FILE" > "${OUT_FILE}.sha256"

echo "[backup] Pruning backups older than $RETENTION_DAYS days"
find "$BACKUP_DIR" -type f \( -name "*.dump" -o -name "*.sha256" \) -mtime "+${RETENTION_DAYS}" -delete

echo "[backup] Completed successfully: $OUT_FILE"
