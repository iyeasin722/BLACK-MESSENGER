import crypto from 'node:crypto';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { AppConfig } from '../config/env';

const BCRYPT_COST = 12;

export interface AccessTokenPayload {
  sub: string;
  sid: string;
  did: string;
  role: 'user' | 'moderator' | 'admin';
  type: 'access';
}

export async function hashPassword(plainPassword: string): Promise<string> {
  return bcrypt.hash(plainPassword, BCRYPT_COST);
}

export async function verifyPassword(plainPassword: string, passwordHash: string): Promise<boolean> {
  return bcrypt.compare(plainPassword, passwordHash);
}

export function sha256Hex(value: string): string {
  return crypto.createHash('sha256').update(value, 'utf8').digest('hex');
}

export function hmacSha256Hex(value: string, secret: string): string {
  return crypto.createHmac('sha256', secret).update(value, 'utf8').digest('hex');
}

export function timingSafeEqualHex(aHex: string, bHex: string): boolean {
  const aBuf = Buffer.from(aHex, 'hex');
  const bBuf = Buffer.from(bHex, 'hex');
  if (aBuf.length === 0 || aBuf.length !== bBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(aBuf, bBuf);
}

export function generateNumericOtp(digits = 6): string {
  const max = 10 ** digits;
  const num = crypto.randomInt(0, max);
  return num.toString().padStart(digits, '0');
}

export function generateOpaqueToken(byteLength = 48): string {
  return crypto.randomBytes(byteLength).toString('base64url');
}

export function signAccessToken(
  payload: Omit<AccessTokenPayload, 'type'>,
  config: AppConfig,
): string {
  return jwt.sign({ ...payload, type: 'access' }, config.jwtAccessSecret, {
    expiresIn: config.jwtAccessTtlSeconds,
    issuer: 'black-server',
    audience: 'black-messenger',
  });
}

export function verifyAccessToken(token: string, config: AppConfig): AccessTokenPayload {
  const decoded = jwt.verify(token, config.jwtAccessSecret, {
    issuer: 'black-server',
    audience: 'black-messenger',
  });
  if (typeof decoded !== 'object' || decoded === null) {
    throw new Error('Invalid token payload');
  }
  const candidate = decoded as Partial<AccessTokenPayload>;
  if (
    candidate.type !== 'access' ||
    typeof candidate.sub !== 'string' ||
    typeof candidate.sid !== 'string' ||
    typeof candidate.did !== 'string' ||
    (candidate.role !== 'user' && candidate.role !== 'moderator' && candidate.role !== 'admin')
  ) {
    throw new Error('Malformed access token claims');
  }
  return candidate as AccessTokenPayload;
}

export function sanitizeFilename(name: string): string {
  const base = name.replace(/[^a-zA-Z0-9._-]/g, '_').replace(/\.{2,}/g, '.');
  return base.slice(0, 120) || 'file';
}
