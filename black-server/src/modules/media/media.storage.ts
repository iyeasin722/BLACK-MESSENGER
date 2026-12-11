import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import path from 'node:path';
import {
  DeleteObjectCommand,
  GetObjectCommand,
  PutObjectCommand,
  S3Client,
} from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import { AppConfig } from '../../config/env';
import { AppError } from '../../utils/appError';
import { hmacSha256Hex } from '../../utils/crypto';

export interface MediaStorageAdapter {
  readonly provider: 'local' | 's3' | 'r2';
  putObject(key: string, body: Buffer, mimeType: string): Promise<void>;
  getObject(key: string): Promise<Buffer>;
  deleteObject(key: string): Promise<void>;
  createSignedUploadUrl(key: string, mimeType: string, ttlSeconds: number): Promise<string>;
  createSignedDownloadUrl(key: string, mediaId: string, ttlSeconds: number): Promise<string>;
}

export class LocalMediaStorage implements MediaStorageAdapter {
  public readonly provider = 'local' as const;
  private readonly baseDir: string;

  constructor(
    localDir: string,
    private readonly signingSecret: string,
    private readonly apiVersion: string,
  ) {
    this.baseDir = path.resolve(localDir);
  }

  private resolveSafePath(storageKey: string): string {
    const cleanKey = storageKey.replace(/^\/+/, '');
    const resolved = path.resolve(this.baseDir, cleanKey);
    if (!resolved.startsWith(this.baseDir + path.sep)) {
      throw AppError.badRequest('Invalid media storage key');
    }
    return resolved;
  }

  async putObject(key: string, body: Buffer): Promise<void> {
    const target = this.resolveSafePath(key);
    await fs.mkdir(path.dirname(target), { recursive: true });
    await fs.writeFile(target, body);
  }

  async getObject(key: string): Promise<Buffer> {
    const target = this.resolveSafePath(key);
    return fs.readFile(target);
  }

  async deleteObject(key: string): Promise<void> {
    const target = this.resolveSafePath(key);
    await fs.rm(target, { force: true });
  }

  async createSignedUploadUrl(key: string, _mimeType: string, ttlSeconds: number): Promise<string> {
    const exp = Math.floor(Date.now() / 1000) + ttlSeconds;
    const sig = hmacSha256Hex(`upload:${key}:${exp}`, this.signingSecret);
    return `/api/${this.apiVersion}/media/direct-upload?key=${encodeURIComponent(key)}&exp=${exp}&sig=${sig}`;
  }

  async createSignedDownloadUrl(key: string, mediaId: string, ttlSeconds: number): Promise<string> {
    const exp = Math.floor(Date.now() / 1000) + ttlSeconds;
    const sig = hmacSha256Hex(`download:${mediaId}:${key}:${exp}`, this.signingSecret);
    return `/api/${this.apiVersion}/media/${encodeURIComponent(mediaId)}/download?exp=${exp}&sig=${sig}`;
  }

  verifySignature(action: 'upload' | 'download', parts: string[], exp: number, sig: string): boolean {
    if (!Number.isFinite(exp) || exp < Math.floor(Date.now() / 1000)) {
      return false;
    }
    const expected = hmacSha256Hex(`${action}:${parts.join(':')}:${exp}`, this.signingSecret);
    const a = Buffer.from(expected, 'hex');
    const b = Buffer.from(sig, 'hex');
    return a.length > 0 && a.length === b.length && crypto.timingSafeEqual(a, b);
  }
}

export class S3CompatibleMediaStorage implements MediaStorageAdapter {
  public readonly provider: 's3' | 'r2';
  private readonly client: S3Client;
  private readonly bucket: string;

  constructor(config: AppConfig) {
    this.provider = config.mediaStorageProvider === 'r2' ? 'r2' : 's3';
    this.bucket = config.s3Bucket;
    this.client = new S3Client({
      region: config.s3Region || 'auto',
      endpoint: config.s3Endpoint || undefined,
      forcePathStyle: config.s3ForcePathStyle,
      credentials:
        config.s3AccessKeyId && config.s3SecretAccessKey
          ? {
              accessKeyId: config.s3AccessKeyId,
              secretAccessKey: config.s3SecretAccessKey,
            }
          : undefined,
    });
  }

  async putObject(key: string, body: Buffer, mimeType: string): Promise<void> {
    await this.client.send(
      new PutObjectCommand({
        Bucket: this.bucket,
        Key: key,
        Body: body,
        ContentType: mimeType,
      }),
    );
  }

  async getObject(key: string): Promise<Buffer> {
    const res = await this.client.send(
      new GetObjectCommand({
        Bucket: this.bucket,
        Key: key,
      }),
    );
    if (!res.Body) {
      throw AppError.notFound('Stored object body not found');
    }
    const bytes = await res.Body.transformToByteArray();
    return Buffer.from(bytes);
  }

  async deleteObject(key: string): Promise<void> {
    await this.client.send(
      new DeleteObjectCommand({
        Bucket: this.bucket,
        Key: key,
      }),
    );
  }

  async createSignedUploadUrl(key: string, mimeType: string, ttlSeconds: number): Promise<string> {
    const cmd = new PutObjectCommand({
      Bucket: this.bucket,
      Key: key,
      ContentType: mimeType,
    });
    return getSignedUrl(this.client, cmd, { expiresIn: ttlSeconds });
  }

  async createSignedDownloadUrl(key: string, _mediaId: string, ttlSeconds: number): Promise<string> {
    const cmd = new GetObjectCommand({
      Bucket: this.bucket,
      Key: key,
    });
    return getSignedUrl(this.client, cmd, { expiresIn: ttlSeconds });
  }
}

export function createMediaStorage(config: AppConfig): MediaStorageAdapter {
  if ((config.mediaStorageProvider === 's3' || config.mediaStorageProvider === 'r2') && config.s3Bucket) {
    return new S3CompatibleMediaStorage(config);
  }
  return new LocalMediaStorage(config.mediaLocalDir, config.jwtAccessSecret, config.apiVersion);
}
