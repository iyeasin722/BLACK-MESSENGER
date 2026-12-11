import { Logger } from 'pino';
import { AppConfig } from '../config/env';
import { Database } from '../database/pool';
import { NotificationsService } from '../modules/notifications/notifications.routes';

export class OutboxWorker {
  private timer: NodeJS.Timeout | null = null;
  private running = false;

  constructor(
    private readonly config: AppConfig,
    private readonly db: Database,
    private readonly notificationsService: NotificationsService,
    private readonly logger: Logger,
  ) {}

  start(): void {
    if (this.timer) return;
    this.timer = setInterval(() => {
      if (this.running) return;
      this.running = true;
      this.processBatch()
        .catch((err) => this.logger.error({ err }, 'Outbox worker batch error'))
        .finally(() => {
          this.running = false;
        });
    }, this.config.outboxPollIntervalMs);
  }

  stop(): void {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  async processBatch(): Promise<number> {
    const res = await this.db.query<{
      id: string;
      event_type: string;
      payload: {
        conversationId?: string;
        data?: { id?: string; sender_id?: string; body?: string };
      };
      retry_count: number;
    }>(
      `SELECT id, event_type, payload, retry_count
       FROM outbox_events
       WHERE status = 'pending' AND next_retry_at <= NOW()
       ORDER BY created_at ASC
       LIMIT $1`,
      [this.config.outboxBatchSize],
    );

    let processed = 0;
    for (const row of res.rows) {
      try {
        if (
          row.event_type === 'message.new' &&
          row.payload?.conversationId &&
          row.payload?.data?.id &&
          row.payload?.data?.sender_id
        ) {
          await this.notificationsService.createAndDispatchForConversation({
            conversationId: row.payload.conversationId,
            messageId: row.payload.data.id,
            senderId: row.payload.data.sender_id,
            preview: row.payload.data.body ?? '',
          });
        }

        await this.db.query(
          `UPDATE outbox_events
           SET status = 'dispatched', dispatched_at = NOW(), updated_at = NOW()
           WHERE id = $1`,
          [row.id],
        );
        processed += 1;
      } catch (err) {
        const nextRetry = row.retry_count + 1;
        const exhausted = nextRetry >= this.config.outboxMaxRetries;
        const backoffMs = Math.min(60_000, 1000 * 2 ** nextRetry);
        const nextRetryAt = new Date(Date.now() + backoffMs).toISOString();
        const errMessage = err instanceof Error ? err.message : 'Unknown error';

        await this.db.query(
          `UPDATE outbox_events
           SET status = $2, retry_count = $3, next_retry_at = $4, last_error = $5, updated_at = NOW()
           WHERE id = $1`,
          [row.id, exhausted ? 'failed' : 'pending', nextRetry, nextRetryAt, errMessage],
        );
      }
    }

    return processed;
  }

  async cleanupExpiredAuthArtifacts(): Promise<void> {
    await this.db.query(
      "DELETE FROM otp_verifications WHERE expires_at < NOW() - INTERVAL '1 day'",
    );
    await this.db.query(
      "DELETE FROM refresh_tokens WHERE expires_at < NOW() - INTERVAL '7 days'",
    );
  }
}
