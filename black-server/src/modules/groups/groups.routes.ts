import crypto from 'node:crypto';
import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';
import { ConversationsService } from '../conversations/conversations.routes';

const groupIdParamSchema = z.object({ id: z.string().uuid() });
const groupMemberParamSchema = z.object({ id: z.string().uuid(), userId: z.string().uuid() });

const createGroupSchema = z.object({
  title: z.string().trim().min(1).max(160),
  description: z.string().trim().max(1000).default(''),
  isPublic: z.boolean().default(false),
  memberIds: z.array(z.string().uuid()).max(200).default([]),
});

const updateGroupSchema = z.object({
  title: z.string().trim().min(1).max(160).optional(),
  description: z.string().trim().max(1000).optional(),
  isPublic: z.boolean().optional(),
});

const addMemberSchema = z.object({
  userId: z.string().uuid(),
  role: z.enum(['admin', 'member']).default('member'),
});

export class GroupsService {
  constructor(
    private readonly db: Database,
    private readonly conversationsService: ConversationsService,
  ) {}

  async createGroup(ownerId: string, input: z.infer<typeof createGroupSchema>) {
    const uniqueMembers = Array.from(new Set(input.memberIds.filter((id) => id !== ownerId)));

    return this.db.withTransaction(async (tx) => {
      const conversationId = crypto.randomUUID();
      const groupId = crypto.randomUUID();
      const inviteSlug = crypto.randomBytes(6).toString('hex');

      await tx.query(
        `INSERT INTO conversations (id, type, title, created_by)
         VALUES ($1, 'group', $2, $3)`,
        [conversationId, input.title, ownerId],
      );

      const groupRes = await tx.query(
        `INSERT INTO groups (id, conversation_id, title, description, owner_id, is_public, invite_slug)
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING *`,
        [groupId, conversationId, input.title, input.description, ownerId, input.isPublic, inviteSlug],
      );

      await tx.query(
        `INSERT INTO conversation_members (id, conversation_id, user_id, role)
         VALUES ($1, $2, $3, 'owner')`,
        [crypto.randomUUID(), conversationId, ownerId],
      );
      await tx.query(
        `INSERT INTO group_members (id, group_id, user_id, role, can_send_messages)
         VALUES ($1, $2, $3, 'owner', TRUE)`,
        [crypto.randomUUID(), groupId, ownerId],
      );

      for (const memberId of uniqueMembers) {
        await tx.query(
          `INSERT INTO conversation_members (id, conversation_id, user_id, role)
           VALUES ($1, $2, $3, 'member') ON CONFLICT DO NOTHING`,
          [crypto.randomUUID(), conversationId, memberId],
        );
        await tx.query(
          `INSERT INTO group_members (id, group_id, user_id, role, can_send_messages)
           VALUES ($1, $2, $3, 'member', TRUE) ON CONFLICT DO NOTHING`,
          [crypto.randomUUID(), groupId, memberId],
        );
      }

      return groupRes.rows[0];
    });
  }

  async getGroup(requesterId: string, groupId: string) {
    const groupRes = await this.db.query<{ conversation_id: string; is_public: boolean } & Record<string, unknown>>(
      'SELECT * FROM groups WHERE id = $1',
      [groupId],
    );
    const group = groupRes.rows[0];
    if (!group) {
      throw AppError.notFound('Group not found', 'GROUP_NOT_FOUND');
    }

    if (!group.is_public) {
      await this.conversationsService.assertMembership(group.conversation_id, requesterId);
    }

    const membersRes = await this.db.query(
      `SELECT gm.user_id, gm.role, gm.can_send_messages, gm.joined_at,
              u.username, p.display_name, p.avatar_url
       FROM group_members gm
       INNER JOIN users u ON u.id = gm.user_id
       INNER JOIN user_profiles p ON p.user_id = gm.user_id
       WHERE gm.group_id = $1
       ORDER BY gm.joined_at ASC`,
      [groupId],
    );

    return { ...group, members: membersRes.rows };
  }

  async updateGroup(requesterId: string, groupId: string, input: z.infer<typeof updateGroupSchema>) {
    return this.db.withTransaction(async (tx) => {
      const roleRes = await tx.query<{ role: string; conversation_id: string }>(
        `SELECT gm.role, g.conversation_id
         FROM group_members gm
         INNER JOIN groups g ON g.id = gm.group_id
         WHERE gm.group_id = $1 AND gm.user_id = $2`,
        [groupId, requesterId],
      );
      const membership = roleRes.rows[0];
      if (!membership || (membership.role !== 'owner' && membership.role !== 'admin')) {
        throw AppError.forbidden('Only group owner or admins can update group settings');
      }

      const updated = await tx.query(
        `UPDATE groups
         SET title = COALESCE($2, title),
             description = COALESCE($3, description),
             is_public = COALESCE($4, is_public),
             updated_at = NOW()
         WHERE id = $1
         RETURNING *`,
        [groupId, input.title ?? null, input.description ?? null, input.isPublic ?? null],
      );

      if (input.title) {
        await tx.query('UPDATE conversations SET title = $2, updated_at = NOW() WHERE id = $1', [
          membership.conversation_id,
          input.title,
        ]);
      }

      return updated.rows[0];
    });
  }

  async addMember(requesterId: string, groupId: string, input: z.infer<typeof addMemberSchema>) {
    const out = await this.db.withTransaction(async (tx) => {
      const roleRes = await tx.query<{ role: string; conversation_id: string }>(
        `SELECT gm.role, g.conversation_id
         FROM group_members gm
         INNER JOIN groups g ON g.id = gm.group_id
         WHERE gm.group_id = $1 AND gm.user_id = $2`,
        [groupId, requesterId],
      );
      const requesterRole = roleRes.rows[0];
      if (!requesterRole || (requesterRole.role !== 'owner' && requesterRole.role !== 'admin')) {
        throw AppError.forbidden('Only group owner or admins can add members');
      }

      const userExists = await tx.query<{ id: string }>(
        "SELECT id FROM users WHERE id = $1 AND account_status = 'active'",
        [input.userId],
      );
      if (!userExists.rows[0]) {
        throw AppError.notFound('Target user not found');
      }

      await tx.query(
        `INSERT INTO group_members (id, group_id, user_id, role, can_send_messages)
         VALUES ($1, $2, $3, $4, TRUE)
         ON CONFLICT (group_id, user_id) DO UPDATE SET role = EXCLUDED.role, updated_at = NOW()`,
        [crypto.randomUUID(), groupId, input.userId, input.role],
      );

      await tx.query(
        `INSERT INTO conversation_members (id, conversation_id, user_id, role)
         VALUES ($1, $2, $3, $4)
         ON CONFLICT (conversation_id, user_id) DO UPDATE SET role = EXCLUDED.role, updated_at = NOW()`,
        [crypto.randomUUID(), requesterRole.conversation_id, input.userId, input.role],
      );

      return { groupId, userId: input.userId, role: input.role, conversationId: requesterRole.conversation_id };
    });

    await this.conversationsService.invalidateMembershipCache(out.conversationId, input.userId);
    return { groupId: out.groupId, userId: out.userId, role: out.role };
  }

  async removeMember(requesterId: string, groupId: string, targetUserId: string) {
    const out = await this.db.withTransaction(async (tx) => {
      const groupRes = await tx.query<{ owner_id: string; conversation_id: string }>(
        'SELECT owner_id, conversation_id FROM groups WHERE id = $1',
        [groupId],
      );
      const group = groupRes.rows[0];
      if (!group) {
        throw AppError.notFound('Group not found');
      }
      if (targetUserId === group.owner_id) {
        throw AppError.badRequest('Group owner cannot be removed');
      }

      if (requesterId !== targetUserId) {
        const reqRole = await tx.query<{ role: string }>(
          'SELECT role FROM group_members WHERE group_id = $1 AND user_id = $2',
          [groupId, requesterId],
        );
        const role = reqRole.rows[0]?.role;
        if (role !== 'owner' && role !== 'admin') {
          throw AppError.forbidden('Only admins or the owner can remove members');
        }
      }

      await tx.query('DELETE FROM group_members WHERE group_id = $1 AND user_id = $2', [
        groupId,
        targetUserId,
      ]);
      await tx.query('DELETE FROM conversation_members WHERE conversation_id = $1 AND user_id = $2', [
        group.conversation_id,
        targetUserId,
      ]);

      return { removed: true, conversationId: group.conversation_id };
    });

    await this.conversationsService.invalidateMembershipCache(out.conversationId, targetUserId);
    return { removed: true };
  }
}

export function createGroupsRouter(groupsService: GroupsService, config: AppConfig, db: Database): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.post(
    '/',
    validateBody(createGroupSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const group = await groupsService.createGroup(req.auth!.userId, req.body);
        res.status(201).json({ success: true, data: { group } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get(
    '/:id',
    validateParams(groupIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const group = await groupsService.getGroup(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { group } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.patch(
    '/:id',
    validateParams(groupIdParamSchema),
    validateBody(updateGroupSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const group = await groupsService.updateGroup(req.auth!.userId, req.params.id!, req.body);
        res.json({ success: true, data: { group } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/members',
    validateParams(groupIdParamSchema),
    validateBody(addMemberSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const member = await groupsService.addMember(req.auth!.userId, req.params.id!, req.body);
        res.status(201).json({ success: true, data: { member } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id/members/:userId',
    validateParams(groupMemberParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await groupsService.removeMember(
          req.auth!.userId,
          req.params.id!,
          req.params.userId!,
        );
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
