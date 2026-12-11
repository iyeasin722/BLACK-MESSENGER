# BLACK SERVER — Installation & Production Deployment Guide

## 1. Local Development

1. Copy environment template:
   ```bash
   cp .env.example .env
   ```
2. Install dependencies:
   ```bash
   npm install
   ```
3. Ensure PostgreSQL 16+ and Redis 7+ are running, then apply SQL migrations:
   ```bash
   npm run migrate
   ```
4. Start development server with hot reload:
   ```bash
   npm run dev
   ```

## 2. Automated Verification

Run TypeScript strict type-check, production build, and test suite (migrations, REST API, media, notifications, and WebSocket):

```bash
npm run typecheck
npm run build
npm test
```

## 3. Production Deployment (Docker Compose + HTTPS/WSS Nginx)

1. Provide strong production secrets in `.env`:
   - `JWT_ACCESS_SECRET` (64+ char random hex)
   - `JWT_REFRESH_SECRET` (64+ char random hex)
   - `OTP_HMAC_SECRET` (64+ char random hex)
   - `CORS_ORIGINS` (comma-separated trusted HTTPS origins, never `*`)
   - `POSTGRES_PASSWORD`, `DATABASE_URL`
   - Optional object storage (`MEDIA_STORAGE_PROVIDER=r2` or `s3`, `S3_BUCKET`, `S3_ENDPOINT`, `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`)
   - Optional push notifications (`FCM_PROJECT_ID`, `FCM_ACCESS_TOKEN`)
2. Place TLS certificates (`fullchain.pem`, `privkey.pem`) inside `./docker/certs/`.
3. Launch all services:
   ```bash
   docker compose up -d --build
   ```
4. Verify health and readiness:
   ```bash
   curl -fsS https://your-domain/health
   curl -fsS https://your-domain/ready
   ```

## 4. Database Migrations & Rollback Strategy

- Apply pending migrations: `npm run migrate`
- Roll back latest N migrations: `npm run migrate:down 1`
- Check migration status: `npx tsx src/database/cli.ts status`

## 5. Database Backups

Schedule `./docker/postgres-backup.sh` via cron/systemd timer:

```bash
DATABASE_URL="postgresql://black_user:...@postgres:5432/black_messenger" \
BACKUP_DIR="/var/backups/black-messenger" \
RETENTION_DAYS=14 \
./docker/postgres-backup.sh
```

Each backup generates a compressed custom `pg_dump` archive plus a `.sha256` verification checksum.
