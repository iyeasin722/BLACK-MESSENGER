import crypto from 'node:crypto';
import Busboy from 'busboy';
import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';
import { sanitizeFilename, sha256Hex } from '../../utils/crypto';
import { ConversationsService } from '../conversations/conversations.routes';
import { LocalMediaStorage, MediaStorageAdapter } from './media.storage';

const ALLOWED_MIME_TYPES = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/gif',
  'video/mp4',
  'video/webm',
  'audio/mpeg',
  'audio/mp4',
  'audio/ogg',
  'audio/webm',
  'application/pdf',
  'text/plain',
  'application/zip',
  'application/octet-stream',
]);

const mediaIdParamSchema = z.object({ id: z.string().uuid() });

const initSignedUploadSchema = z.object({
  fileName: z.string().trim().min(1).max(255),
  mimeType: z.string().trim().min(3).max(128),
  sizeBytes: z.number().int().positive(),
  mediaKind: z.enum(['image', 'video', 'audio', 'file']).default('file'),
  conversationId: z.string().uuid().optional(),
  metadata: z
    .object({
      width: z.number().int().positive().optional(),
      height: z.number().int().positive().optional(),
      durationMs: z.number().int().nonnegative().optional(),
    })
    .default({}),
});

export class MediaService {
  constructor(
    private readonly db: Database,
    private readonly config: AppConfig,
    private readonly storage: MediaStorageAdapter,
    private readonly conversationsService: ConversationsService,
  ) {}

  private inferKind(mimeType: string): 'image' | 'video' | 'audio' | 'file' {
    if (mimeType.startsWith('image/')) return 'image';
    if (mimeType.startsWith('video/')) return 'video';
    if (mimeType.startsWith('audio/')) return 'audio';
    return 'file';
  }

  private validateFileRules(mimeType: string, sizeBytes: number): void {
    if (!ALLOWED_MIME_TYPES.has(mimeType)) {
      throw AppError.badRequest(`Unsupported media type: ${mimeType}`, undefined, 'UNSUPPORTED_MEDIA_TYPE');
    }
    if (sizeBytes <= 0 || sizeBytes > this.config.mediaMaxFileBytes) {
      throw AppError.badRequest(
        `File size must be between 1 byte and ${this.config.mediaMaxFileBytes} bytes`,
        undefined,
        'FILE_TOO_LARGE',
      );
    }
  }

  async uploadBuffer(
    ownerId: string,
    input: {
      buffer: Buffer;
      fileName: string;
      mimeType: string;
      conversationId?: string;
      metadata?: Record<string, unknown>;
    },
  ) {
    this.validateFileRules(input.mimeType, input.buffer.length);
    if (input.conversationId) {
      await this.conversationsService.assertMembership(input.conversationId, ownerId);
    }

    const mediaId = crypto.randomUUID();
    const cleanName = sanitizeFilename(input.fileName);
    const storageKey = `${ownerId}/${mediaId}_${cleanName}`;
    const checksum = crypto.createHash('sha256').update(input.buffer).digest('hex');
    const mediaKind = this.inferKind(input.mimeType);

    await this.storage.putObject(storageKey, input.buffer, input.mimeType);

    const res = await this.db.query(
      `INSERT INTO media_files (
         id, owner_id, conversation_id, storage_provider, storage_key,
         original_name, mime_type, size_bytes, checksum_sha256, media_kind, metadata, upload_status
       ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11::jsonb, 'completed')
       RETURNING *`,
      [
        mediaId,
        ownerId,
        input.conversationId ?? null,
        this.storage.provider,
        storageKey,
        cleanName,
        input.mimeType,
        input.buffer.length,
        checksum,
        mediaKind,
        JSON.stringify(input.metadata ?? {}),
      ],
    );

    const downloadUrl = await this.storage.createSignedDownloadUrl(
      storageKey,
      mediaId,
      this.config.mediaSignedUrlTtlSeconds,
    );

    return {
      ...res.rows[0],
      downloadUrl,
    };
  }

  async initSignedUpload(ownerId: string, input: z.infer<typeof initSignedUploadSchema>) {
    this.validateFileRules(input.mimeType, input.sizeBytes);
    if (input.conversationId) {
      await this.conversationsService.assertMembership(input.conversationId, ownerId);
    }

    const mediaId = crypto.randomUUID();
    const cleanName = sanitizeFilename(input.fileName);
    const storageKey = `${ownerId}/${mediaId}_${cleanName}`;

    const res = await this.db.query(
      `INSERT INTO media_files (
         id, owner_id, conversation_id, storage_provider, storage_key,
         original_name, mime_type, size_bytes, media_kind, metadata, upload_status
       ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10::jsonb, 'pending')
       RETURNING *`,
      [
        mediaId,
        ownerId,
        input.conversationId ?? null,
        this.storage.provider,
        storageKey,
        cleanName,
        input.mimeType,
        input.sizeBytes,
        input.mediaKind,
        JSON.stringify(input.metadata ?? {}),
      ],
    );

    const uploadUrl = await this.storage.createSignedUploadUrl(
      storageKey,
      input.mimeType,
      this.config.mediaSignedUrlTtlSeconds,
    );

    return {
      media: res.rows[0],
      uploadUrl,
      expiresInSeconds: this.config.mediaSignedUrlTtlSeconds,
    };
  }

  async uploadChunk(
    ownerId: string,
    mediaId: string,
    input: { chunkIndex: number; totalChunks: number; data: Buffer; byteOffset: number },
  ) {
    const fileRes = await this.db.query<{
      id: string;
      owner_id: string;
      storage_key: string;
      mime_type: string;
      size_bytes: string;
      upload_status: string;
    }>('SELECT * FROM media_files WHERE id = $1 AND deleted_at IS NULL', [mediaId]);

    const file = fileRes.rows[0];
    if (!file) throw AppError.notFound('Media upload session not found');
    if (file.owner_id !== ownerId) throw AppError.forbidden('You do not own this media file');

    const chunkKey = `${file.storage_key}.part.${input.chunkIndex}`;
    await this.storage.putObject(chunkKey, input.data, 'application/octet-stream');

    const checksum = sha256Hex(input.data.toString('base64'));
    await this.db.query(
      `INSERT INTO media_upload_chunks (id, media_id, chunk_index, byte_offset, byte_length, checksum_sha256)
       VALUES ($1, $2, $3, $4, $5, $6)
       ON CONFLICT (media_id, chunk_index)
       DO UPDATE SET byte_length = EXCLUDED.byte_length, checksum_sha256 = EXCLUDED.checksum_sha256, updated_at = NOW()`,
      [crypto.randomUUID(), mediaId, input.chunkIndex, input.byteOffset, input.data.length, checksum],
    );

    const countRes = await this.db.query<{ cnt: string; total_bytes: string }>(
      'SELECT COUNT(*)::text AS cnt, COALESCE(SUM(byte_length), 0)::text AS total_bytes FROM media_upload_chunks WHERE media_id = $1',
      [mediaId],
    );
    const uploadedChunks = Number.parseInt(countRes.rows[0]?.cnt ?? '0', 10);
    const uploadedBytes = Number.parseInt(countRes.rows[0]?.total_bytes ?? '0', 10);

    if (uploadedChunks >= input.totalChunks) {
      const buffers: Buffer[] = [];
      for (let i = 0; i < input.totalChunks; i += 1) {
        const partKey = `${file.storage_key}.part.${i}`;
        buffers.push(await this.storage.getObject(partKey));
      }
      const assembled = Buffer.concat(buffers);
      await this.storage.putObject(file.storage_key, assembled, file.mime_type);
      for (let i = 0; i < input.totalChunks; i += 1) {
        await this.storage.deleteObject(`${file.storage_key}.part.${i}`);
      }
      await this.db.query(
        `UPDATE media_files
         SET upload_status = 'completed', size_bytes = $2, updated_at = NOW()
         WHERE id = $1`,
        [mediaId, assembled.length],
      );
      return {
        mediaId,
        status: 'completed',
        uploadedChunks,
        totalChunks: input.totalChunks,
        progressPercent: 100,
      };
    }

    await this.db.query(
      "UPDATE media_files SET upload_status = 'uploading', updated_at = NOW() WHERE id = $1",
      [mediaId],
    );

    return {
      mediaId,
      status: 'uploading',
      uploadedChunks,
      uploadedBytes,
      totalChunks: input.totalChunks,
      progressPercent: Math.min(99, Math.round((uploadedChunks / input.totalChunks) * 100)),
    };
  }

  async getMedia(requesterId: string, mediaId: string) {
    const res = await this.db.query<{
      id: string;
      owner_id: string;
      conversation_id: string | null;
      storage_key: string;
      mime_type: string;
      original_name: string;
      size_bytes: string;
      media_kind: string;
      metadata: Record<string, unknown>;
      upload_status: string;
      created_at: string;
    }>('SELECT * FROM media_files WHERE id = $1 AND deleted_at IS NULL', [mediaId]);

    const file = res.rows[0];
    if (!file) {
      throw AppError.notFound('Media file not found');
    }

    if (file.owner_id !== requesterId) {
      if (!file.conversation_id) {
        throw AppError.forbidden('You do not have access to this media file');
      }
      await this.conversationsService.assertMembership(file.conversation_id, requesterId);
    }

    const downloadUrl = await this.storage.createSignedDownloadUrl(
      file.storage_key,
      file.id,
      this.config.mediaSignedUrlTtlSeconds,
    );

    return {
      ...file,
      downloadUrl,
    };
  }

  async downloadContent(requesterId: string | undefined, mediaId: string, exp?: number, sig?: string) {
    const res = await this.db.query<{
      id: string;
      owner_id: string;
      conversation_id: string | null;
      storage_key: string;
      mime_type: string;
      original_name: string;
    }>('SELECT * FROM media_files WHERE id = $1 AND deleted_at IS NULL', [mediaId]);

    const file = res.rows[0];
    if (!file) {
      throw AppError.notFound('Media file not found');
    }

    const hasValidSignedUrl =
      this.storage instanceof LocalMediaStorage &&
      typeof exp === 'number' &&
      typeof sig === 'string' &&
      this.storage.verifySignature('download', [file.id, file.storage_key], exp, sig);

    if (!hasValidSignedUrl) {
      if (!requesterId) {
        throw AppError.unauthorized('Authentication or valid signed URL required');
      }
      if (file.owner_id !== requesterId) {
        if (!file.conversation_id) {
          throw AppError.forbidden('Access denied');
        }
        await this.conversationsService.assertMembership(file.conversation_id, requesterId);
      }
    }

    const buffer = await this.storage.getObject(file.storage_key);
    return {
      buffer,
      mimeType: file.mime_type,
      fileName: file.original_name,
    };
  }

  async deleteMedia(ownerId: string, mediaId: string): Promise<{ deleted: true }> {
    const res = await this.db.query<{ id: string; owner_id: string; storage_key: string }>(
      'SELECT id, owner_id, storage_key FROM media_files WHERE id = $1 AND deleted_at IS NULL',
      [mediaId],
    );
    const file = res.rows[0];
    if (!file) throw AppError.notFound('Media file not found');
    if (file.owner_id !== ownerId) throw AppError.forbidden('Only the uploader can delete this media file');

    await this.storage.deleteObject(file.storage_key);
    await this.db.query(
      "UPDATE media_files SET upload_status = 'deleted', deleted_at = NOW(), updated_at = NOW() WHERE id = $1",
      [mediaId],
    );
    return { deleted: true };
  }
}

export function createMediaRouter(
  mediaService: MediaService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  const optionalAuth = createAuthMiddleware(config, db);

  // Signed download endpoint can authorize either via signed query or Bearer token
  router.get(
    '/:id/download',
    validateParams(mediaIdParamSchema),
    (req: Request, res: Response, next: NextFunction) => {
      if (req.headers.authorization?.startsWith('Bearer ')) {
        void optionalAuth(req, res, next);
        return;
      }
      next();
    },
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const expRaw = typeof req.query.exp === 'string' ? Number.parseInt(req.query.exp, 10) : undefined;
        const sigRaw = typeof req.query.sig === 'string' ? req.query.sig : undefined;
        const content = await mediaService.downloadContent(
          req.auth?.userId,
          req.params.id!,
          expRaw,
          sigRaw,
        );
        res.setHeader('Content-Type', content.mimeType);
        res.setHeader('Content-Disposition', `inline; filename="${sanitizeFilename(content.fileName)}"`);
        res.send(content.buffer);
      } catch (err) {
        next(err);
      }
    },
  );

  router.use(requireAuth);

  // Supports multipart/form-data file upload OR JSON signed-upload initialization
  router.post('/upload', async (req: Request, res: Response, next: NextFunction) => {
    try {
      const contentType = req.headers['content-type'] ?? '';
      if (contentType.includes('application/json')) {
        const parsed = initSignedUploadSchema.parse(req.body);
        const init = await mediaService.initSignedUpload(req.auth!.userId, parsed);
        res.status(201).json({ success: true, data: init });
        return;
      }

      if (!contentType.includes('multipart/form-data')) {
        throw AppError.badRequest('Use multipart/form-data or application/json for media upload');
      }

      const busboy = Busboy({
        headers: req.headers,
        limits: {
          files: 1,
          fileSize: config.mediaMaxFileBytes,
        },
      });

      let fileBuffer: Buffer | null = null;
      let fileName = 'upload.bin';
      let mimeType = 'application/octet-stream';
      let conversationId: string | undefined;
      let width: number | undefined;
      let height: number | undefined;
      let durationMs: number | undefined;
      let sizeLimitHit = false;

      await new Promise<void>((resolve, reject) => {
        busboy.on('field', (name, val) => {
          if (name === 'conversationId' && val) conversationId = val;
          if (name === 'width' && val) width = Number.parseInt(val, 10) || undefined;
          if (name === 'height' && val) height = Number.parseInt(val, 10) || undefined;
          if (name === 'durationMs' && val) durationMs = Number.parseInt(val, 10) || undefined;
        });

        busboy.on('file', (_fieldname, stream, info) => {
          fileName = info.filename || 'upload.bin';
          mimeType = info.mimeType || 'application/octet-stream';
          const chunks: Buffer[] = [];
          stream.on('limit', () => {
            sizeLimitHit = true;
          });
          stream.on('data', (chunk: Buffer) => chunks.push(chunk));
          stream.on('end', () => {
            fileBuffer = Buffer.concat(chunks);
          });
        });

        busboy.on('finish', resolve);
        busboy.on('error', reject);
        req.pipe(busboy);
      });

      if (sizeLimitHit) {
        throw AppError.badRequest('Uploaded file exceeds maximum allowed size', undefined, 'FILE_TOO_LARGE');
      }
      if (!fileBuffer) {
        throw AppError.badRequest('No file provided in multipart upload');
      }

      const uploaded = await mediaService.uploadBuffer(req.auth!.userId, {
        buffer: fileBuffer,
        fileName,
        mimeType,
        conversationId,
        metadata: { width, height, durationMs },
      });

      res.status(201).json({ success: true, data: { media: uploaded } });
    } catch (err) {
      next(err);
    }
  });

  // Chunked upload endpoint using base64 payload for resumable uploads & progress
  const chunkBodySchema = z.object({
    chunkIndex: z.number().int().min(0),
    totalChunks: z.number().int().min(1).max(2000),
    byteOffset: z.number().int().min(0),
    dataBase64: z.string().min(1),
  });

  router.post(
    '/:id/chunks',
    validateParams(mediaIdParamSchema),
    validateBody(chunkBodySchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const payload = req.body as z.infer<typeof chunkBodySchema>;
        const data = Buffer.from(payload.dataBase64, 'base64');
        const progress = await mediaService.uploadChunk(req.auth!.userId, req.params.id!, {
          chunkIndex: payload.chunkIndex,
          totalChunks: payload.totalChunks,
          byteOffset: payload.byteOffset,
          data,
        });
        res.json({ success: true, data: progress });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get(
    '/:id',
    validateParams(mediaIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const media = await mediaService.getMedia(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { media } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id',
    validateParams(mediaIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await mediaService.deleteMedia(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
