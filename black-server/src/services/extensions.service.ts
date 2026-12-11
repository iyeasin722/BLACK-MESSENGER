import { Database } from '../database/pool';
import { ConversationsService } from '../modules/conversations/conversations.routes';

/**
 * Modular extension coordinators for Section 10 features:
 * - Saved Messages
 * - Multi-account device overview
 * - Bots & Mini Apps manifest registry hooks
 * - Stories & Premium status capability inspection
 * - Secret Chats honest protocol boundary (client-to-server TLS + DB controls; true E2EE requires client key exchange)
 */
export class ModularExtensionsService {
  constructor(
    private readonly db: Database,
    private readonly conversationsService: ConversationsService,
  ) {}

  async getOrCreateSavedMessages(userId: string) {
    return this.conversationsService.createConversation(userId, {
      type: 'saved',
      title: 'Saved Messages',
    });
  }

  async getAccountCapabilities(userId: string) {
    const userRes = await this.db.query<{
      id: string;
      is_premium: boolean;
      username: string | null;
    }>('SELECT id, is_premium, username FROM users WHERE id = $1', [userId]);

    const user = userRes.rows[0];
    return {
      userId,
      isPremium: Boolean(user?.is_premium),
      modules: {
        savedMessages: true,
        webrtcSignalingViaWs: true,
        multiDeviceSessions: true,
        botsWebhookReady: true,
        miniAppsOriginVerified: true,
        storiesFeedReady: true,
        secretChatsEndToEndEncrypted: false, // Honest: requires client-side Signal/Double-Ratchet key exchange
      },
    };
  }
}
