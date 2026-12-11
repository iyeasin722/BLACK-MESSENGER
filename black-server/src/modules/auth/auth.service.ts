import crypto from 'node:crypto';
import { Logger } from 'pino';
import { AppConfig } from '../../config/env';
import { Database, DbClient } from '../../database/pool';
import { AppError } from '../../utils/appError';
import {
  generateNumericOtp,
  generateOpaqueToken,
  hashPassword,
  hmacSha256Hex,
  sha256Hex,
  signAccessToken,
  timingSafeEqualHex,
  verifyPassword,
} from '../../utils/crypto';
import {
  ForgotPasswordInput,
  LoginInput,
  LogoutInput,
  RefreshInput,
  RegisterInput,
  ResetPasswordInput,
  VerifyOtpInput,
} from './auth.schemas';

export interface OtpDispatchPayload {
  target: string;
  channel: 'phone' | 'email';
  purpose: 'register' | 'login' | 'password_reset' | 'verify_contact';
  code: string;
  expiresAt: string;
}

export interface OtpDeliveryProvider {
  deliver(payload: OtpDispatchPayload): Promise<void>;
}

export class LoggingOtpDeliveryProvider implements OtpDeliveryProvider {
  constructor(private readonly logger: Logger) {}

  async deliver(payload: OtpDispatchPayload): Promise<void> {
    // Never log raw OTP in production logs; only channel and purpose metadata.
    this.logger.info(
      { channel: payload.channel, purpose: payload.purpose, expiresAt: payload.expiresAt },
      'OTP verification challenge dispatched',
    );
  }
}

export interface AuthTokenPair {
  accessToken: string;
  refreshToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  sessionId: string;
  deviceId: string;
}

export interface AuthUserSummary {
  id: string;
  phoneNumber: string | null;
  email: string | null;
  username: string | null;
  displayName: string;
  bio: string;
  isPhoneVerified: boolean;
  isEmailVerified: boolean;
  role: 'user' | 'moderator' | 'admin';
  isPremium: boolean;
}

interface UserRow {
  id: string;
  phone_number: string | null;
  email: string | null;
  username: string | null;
  password_hash: string;
  is_phone_verified: boolean;
  is_email_verified: boolean;
  account_status: string;
  role: 'user' | 'moderator' | 'admin';
  is_premium: boolean;
  display_name: string;
  bio: string;
}

export class AuthService {
  constructor(
    private readonly db: Database,
    private readonly config: AppConfig,
    private readonly otpProvider: OtpDeliveryProvider,
  ) {}

  async register(
    input: RegisterInput,
    meta: { ipAddress?: string; userAgent?: string },
  ): Promise<{ user: AuthUserSummary; tokens: AuthTokenPair; otpRequired: boolean }> {
    const passwordHash = await hashPassword(input.password);
    const otpTarget = input.phoneNumber ?? input.email!;
    const otpChannel: 'phone' | 'email' = input.phoneNumber ? 'phone' : 'email';
    const rawOtp = generateNumericOtp(6);
    const otpHash = hmacSha256Hex(`${otpChannel}:register:${otpTarget}:${rawOtp}`, this.config.otpHmacSecret);
    const otpExpiresAt = new Date(Date.now() + this.config.otpTtlSeconds * 1000);

    const created = await this.db.withTransaction(async (tx) => {
      const dupClauses: string[] = [];
      const dupParams: unknown[] = [];
      if (input.phoneNumber) {
        dupParams.push(input.phoneNumber);
        dupClauses.push(`phone_number = $${dupParams.length}`);
      }
      if (input.email) {
        dupParams.push(input.email);
        dupClauses.push(`email = $${dupParams.length}`);
      }
      if (input.username) {
        dupParams.push(input.username);
        dupClauses.push(`username = $${dupParams.length}`);
      }
      const existing = await tx.query<{ id: string }>(
        `SELECT id FROM users WHERE ${dupClauses.join(' OR ')} LIMIT 1`,
        dupParams,
      );

      if (existing.rows.length > 0) {
        throw AppError.conflict('Account with provided phone, email, or username already exists', 'USER_EXISTS');
      }

      const userId = crypto.randomUUID();
      await tx.query(
        `INSERT INTO users (id, phone_number, email, username, password_hash)
         VALUES ($1, $2, $3, $4, $5)`,
        [userId, input.phoneNumber ?? null, input.email ?? null, input.username ?? null, passwordHash],
      );

      await tx.query(
        `INSERT INTO user_profiles (user_id, display_name, bio)
         VALUES ($1, $2, '')`,
        [userId, input.displayName],
      );

      await tx.query(
        `INSERT INTO otp_verifications (id, user_id, target, channel, purpose, otp_hash, expires_at)
         VALUES ($1, $2, $3, $4, 'register', $5, $6)`,
        [crypto.randomUUID(), userId, otpTarget, otpChannel, otpHash, otpExpiresAt],
      );

      const tokens = await this.issueSessionAndTokens(
        tx,
        { userId, role: 'user' },
        input.device,
        meta,
      );

      return {
        user: {
          id: userId,
          phoneNumber: input.phoneNumber ?? null,
          email: input.email ?? null,
          username: input.username ?? null,
          displayName: input.displayName,
          bio: '',
          isPhoneVerified: false,
          isEmailVerified: false,
          role: 'user' as const,
          isPremium: false,
        },
        tokens,
      };
    });

    await this.otpProvider.deliver({
      target: otpTarget,
      channel: otpChannel,
      purpose: 'register',
      code: rawOtp,
      expiresAt: otpExpiresAt.toISOString(),
    });

    return { ...created, otpRequired: true };
  }

  async login(
    input: LoginInput,
    meta: { ipAddress?: string; userAgent?: string },
  ): Promise<{ user: AuthUserSummary; tokens: AuthTokenPair }> {
    const loginClauses: string[] = [];
    const loginParams: unknown[] = [];
    if (input.phoneNumber) {
      loginParams.push(input.phoneNumber);
      loginClauses.push(`u.phone_number = $${loginParams.length}`);
    }
    if (input.email) {
      loginParams.push(input.email);
      loginClauses.push(`u.email = $${loginParams.length}`);
    }
    if (input.username) {
      loginParams.push(input.username);
      loginClauses.push(`u.username = $${loginParams.length}`);
    }

    const userRes = await this.db.query<UserRow>(
      `SELECT u.id, u.phone_number, u.email, u.username, u.password_hash,
              u.is_phone_verified, u.is_email_verified, u.account_status, u.role, u.is_premium,
              p.display_name, p.bio
       FROM users u
       INNER JOIN user_profiles p ON p.user_id = u.id
       WHERE ${loginClauses.join(' OR ')}
       LIMIT 1`,
      loginParams,
    );

    const user = userRes.rows[0];
    if (!user) {
      throw AppError.unauthorized('Invalid credentials', 'INVALID_CREDENTIALS');
    }

    if (user.account_status !== 'active') {
      throw AppError.forbidden('Account is suspended or deleted', 'ACCOUNT_INACTIVE');
    }

    const passwordMatches = await verifyPassword(input.password, user.password_hash);
    if (!passwordMatches) {
      throw AppError.unauthorized('Invalid credentials', 'INVALID_CREDENTIALS');
    }

    const tokens = await this.db.withTransaction(async (tx) => {
      await tx.query('UPDATE users SET last_seen_at = NOW(), updated_at = NOW() WHERE id = $1', [user.id]);
      return this.issueSessionAndTokens(
        tx,
        { userId: user.id, role: user.role },
        input.device,
        meta,
      );
    });

    return {
      user: this.mapUser(user),
      tokens,
    };
  }

  async verifyOtp(
    input: VerifyOtpInput,
    meta: { ipAddress?: string; userAgent?: string },
  ): Promise<{ verified: boolean; user?: AuthUserSummary; tokens?: AuthTokenPair }> {
    const normalizedTarget = input.channel === 'email' ? input.target.toLowerCase() : input.target;
    const expectedHash = hmacSha256Hex(
      `${input.channel}:${input.purpose}:${normalizedTarget}:${input.code}`,
      this.config.otpHmacSecret,
    );

    return this.db.withTransaction(async (tx) => {
      const otpRes = await tx.query<{
        id: string;
        user_id: string | null;
        otp_hash: string;
        attempts: number;
        max_attempts: number;
        verified_at: string | null;
        expires_at: string;
      }>(
        `SELECT id, user_id, otp_hash, attempts, max_attempts, verified_at, expires_at
         FROM otp_verifications
         WHERE target = $1 AND channel = $2 AND purpose = $3
         ORDER BY created_at DESC
         LIMIT 1`,
        [normalizedTarget, input.channel, input.purpose],
      );

      const record = otpRes.rows[0];
      if (!record || record.verified_at !== null) {
        throw AppError.badRequest('Invalid or already used OTP challenge', undefined, 'OTP_INVALID');
      }
      if (new Date(record.expires_at).getTime() <= Date.now()) {
        throw AppError.badRequest('OTP code has expired', undefined, 'OTP_EXPIRED');
      }
      if (record.attempts >= record.max_attempts) {
        throw AppError.tooManyRequests('Maximum OTP verification attempts exceeded', 'OTP_LOCKED');
      }

      const valid = timingSafeEqualHex(record.otp_hash, expectedHash);
      if (!valid) {
        await tx.query(
          'UPDATE otp_verifications SET attempts = attempts + 1, updated_at = NOW() WHERE id = $1',
          [record.id],
        );
        throw AppError.badRequest('Incorrect OTP verification code', undefined, 'OTP_MISMATCH');
      }

      await tx.query(
        'UPDATE otp_verifications SET verified_at = NOW(), updated_at = NOW() WHERE id = $1',
        [record.id],
      );

      if (!record.user_id) {
        return { verified: true };
      }

      if (input.channel === 'phone') {
        await tx.query('UPDATE users SET is_phone_verified = TRUE, updated_at = NOW() WHERE id = $1', [
          record.user_id,
        ]);
      } else {
        await tx.query('UPDATE users SET is_email_verified = TRUE, updated_at = NOW() WHERE id = $1', [
          record.user_id,
        ]);
      }

      const userRes = await tx.query<UserRow>(
        `SELECT u.id, u.phone_number, u.email, u.username, u.password_hash,
                u.is_phone_verified, u.is_email_verified, u.account_status, u.role, u.is_premium,
                p.display_name, p.bio
         FROM users u
         INNER JOIN user_profiles p ON p.user_id = u.id
         WHERE u.id = $1`,
        [record.user_id],
      );
      const user = userRes.rows[0];
      if (!user || user.account_status !== 'active') {
        return { verified: true };
      }

      const tokens = input.device
        ? await this.issueSessionAndTokens(tx, { userId: user.id, role: user.role }, input.device, meta)
        : undefined;

      return {
        verified: true,
        user: this.mapUser(user),
        tokens,
      };
    });
  }

  async refreshTokens(input: RefreshInput): Promise<AuthTokenPair> {
    const incomingHash = sha256Hex(input.refreshToken);

    return this.db.withTransaction(async (tx) => {
      const tokenRes = await tx.query<{
        id: string;
        user_id: string;
        session_id: string;
        family_id: string;
        replaced_by_id: string | null;
        expires_at: string;
        revoked_at: string | null;
        device_id: string;
        session_revoked_at: string | null;
        account_status: string;
        role: 'user' | 'moderator' | 'admin';
      }>(
        `SELECT rt.id, rt.user_id, rt.session_id, rt.family_id, rt.replaced_by_id,
                rt.expires_at, rt.revoked_at,
                s.device_id, s.revoked_at AS session_revoked_at,
                u.account_status, u.role
         FROM refresh_tokens rt
         INNER JOIN user_sessions s ON s.id = rt.session_id
         INNER JOIN users u ON u.id = rt.user_id
         WHERE rt.token_hash = $1
         LIMIT 1`,
        [incomingHash],
      );

      const current = tokenRes.rows[0];
      if (!current) {
        throw AppError.unauthorized('Invalid refresh token', 'INVALID_REFRESH_TOKEN');
      }

      // Reuse detection: if token was already rotated or revoked, invalidate the entire family & session
      if (current.revoked_at !== null || current.replaced_by_id !== null) {
        await tx.query(
          'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE family_id = $1 AND revoked_at IS NULL',
          [current.family_id],
        );
        await tx.query(
          'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE id = $1',
          [current.session_id],
        );
        throw AppError.unauthorized('Refresh token reuse detected; session revoked', 'TOKEN_REUSE_DETECTED');
      }

      if (current.session_revoked_at !== null || current.account_status !== 'active') {
        throw AppError.unauthorized('Session is no longer active', 'SESSION_REVOKED');
      }

      if (new Date(current.expires_at).getTime() <= Date.now()) {
        throw AppError.unauthorized('Refresh token expired', 'REFRESH_TOKEN_EXPIRED');
      }

      const nextRawRefresh = generateOpaqueToken(48);
      const nextHash = sha256Hex(nextRawRefresh);
      const nextId = crypto.randomUUID();
      const nextExpiresAt = new Date(Date.now() + this.config.jwtRefreshTtlDays * 24 * 60 * 60 * 1000);

      await tx.query(
        `INSERT INTO refresh_tokens (id, user_id, session_id, family_id, token_hash, expires_at)
         VALUES ($1, $2, $3, $4, $5, $6)`,
        [nextId, current.user_id, current.session_id, current.family_id, nextHash, nextExpiresAt],
      );

      await tx.query(
        `UPDATE refresh_tokens
         SET revoked_at = NOW(), replaced_by_id = $2, updated_at = NOW()
         WHERE id = $1`,
        [current.id, nextId],
      );

      await tx.query(
        'UPDATE user_sessions SET last_activity_at = NOW(), updated_at = NOW() WHERE id = $1',
        [current.session_id],
      );

      const accessToken = signAccessToken(
        {
          sub: current.user_id,
          sid: current.session_id,
          did: current.device_id,
          role: current.role,
        },
        this.config,
      );

      return {
        accessToken,
        refreshToken: nextRawRefresh,
        tokenType: 'Bearer',
        expiresIn: this.config.jwtAccessTtlSeconds,
        sessionId: current.session_id,
        deviceId: current.device_id,
      };
    });
  }

  async logout(
    auth: { userId: string; sessionId: string },
    input: LogoutInput,
  ): Promise<{ loggedOut: true }> {
    await this.db.withTransaction(async (tx) => {
      if (input.allDevices) {
        await tx.query(
          'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
          [auth.userId],
        );
        await tx.query(
          'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
          [auth.userId],
        );
      } else {
        await tx.query(
          'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE id = $1 AND user_id = $2',
          [auth.sessionId, auth.userId],
        );
        await tx.query(
          'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE session_id = $1 AND user_id = $2 AND revoked_at IS NULL',
          [auth.sessionId, auth.userId],
        );
        if (input.refreshToken) {
          await tx.query(
            'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE token_hash = $1 AND user_id = $2',
            [sha256Hex(input.refreshToken), auth.userId],
          );
        }
      }
    });

    return { loggedOut: true };
  }

  async forgotPassword(input: ForgotPasswordInput): Promise<{ accepted: true }> {
    const normalizedTarget = input.channel === 'email' ? input.target.toLowerCase() : input.target;
    const userRes = await this.db.query<{ id: string }>(
      input.channel === 'phone'
        ? "SELECT id FROM users WHERE phone_number = $1 AND account_status = 'active' LIMIT 1"
        : "SELECT id FROM users WHERE email = $1 AND account_status = 'active' LIMIT 1",
      [normalizedTarget],
    );

    const user = userRes.rows[0];
    if (!user) {
      // Prevent account enumeration
      return { accepted: true };
    }

    const rawOtp = generateNumericOtp(6);
    const otpHash = hmacSha256Hex(
      `${input.channel}:password_reset:${normalizedTarget}:${rawOtp}`,
      this.config.otpHmacSecret,
    );
    const expiresAt = new Date(Date.now() + this.config.passwordResetTtlSeconds * 1000);

    await this.db.query(
      `INSERT INTO otp_verifications (id, user_id, target, channel, purpose, otp_hash, expires_at)
       VALUES ($1, $2, $3, $4, 'password_reset', $5, $6)`,
      [crypto.randomUUID(), user.id, normalizedTarget, input.channel, otpHash, expiresAt],
    );

    await this.otpProvider.deliver({
      target: normalizedTarget,
      channel: input.channel,
      purpose: 'password_reset',
      code: rawOtp,
      expiresAt: expiresAt.toISOString(),
    });

    return { accepted: true };
  }

  async resetPassword(input: ResetPasswordInput): Promise<{ reset: true }> {
    const normalizedTarget = input.channel === 'email' ? input.target.toLowerCase() : input.target;
    const expectedHash = hmacSha256Hex(
      `${input.channel}:password_reset:${normalizedTarget}:${input.code}`,
      this.config.otpHmacSecret,
    );
    const newHash = await hashPassword(input.newPassword);

    await this.db.withTransaction(async (tx) => {
      const otpRes = await tx.query<{
        id: string;
        user_id: string | null;
        otp_hash: string;
        attempts: number;
        max_attempts: number;
        verified_at: string | null;
        expires_at: string;
      }>(
        `SELECT id, user_id, otp_hash, attempts, max_attempts, verified_at, expires_at
         FROM otp_verifications
         WHERE target = $1 AND channel = $2 AND purpose = 'password_reset'
         ORDER BY created_at DESC
         LIMIT 1`,
        [normalizedTarget, input.channel],
      );

      const record = otpRes.rows[0];
      if (!record || !record.user_id || record.verified_at !== null) {
        throw AppError.badRequest('Invalid or already used password reset OTP', undefined, 'OTP_INVALID');
      }
      if (new Date(record.expires_at).getTime() <= Date.now()) {
        throw AppError.badRequest('Password reset OTP expired', undefined, 'OTP_EXPIRED');
      }
      if (record.attempts >= record.max_attempts) {
        throw AppError.tooManyRequests('Maximum OTP attempts exceeded', 'OTP_LOCKED');
      }
      if (!timingSafeEqualHex(record.otp_hash, expectedHash)) {
        await tx.query(
          'UPDATE otp_verifications SET attempts = attempts + 1, updated_at = NOW() WHERE id = $1',
          [record.id],
        );
        throw AppError.badRequest('Incorrect password reset OTP', undefined, 'OTP_MISMATCH');
      }

      await tx.query(
        'UPDATE otp_verifications SET verified_at = NOW(), updated_at = NOW() WHERE id = $1',
        [record.id],
      );
      await tx.query('UPDATE users SET password_hash = $2, updated_at = NOW() WHERE id = $1', [
        record.user_id,
        newHash,
      ]);
      // Revoke all sessions and refresh tokens across all devices upon password reset
      await tx.query(
        'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
        [record.user_id],
      );
      await tx.query(
        'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
        [record.user_id],
      );
    });

    return { reset: true };
  }

  async getMe(userId: string): Promise<AuthUserSummary> {
    const res = await this.db.query<UserRow>(
      `SELECT u.id, u.phone_number, u.email, u.username, u.password_hash,
              u.is_phone_verified, u.is_email_verified, u.account_status, u.role, u.is_premium,
              p.display_name, p.bio
       FROM users u
       INNER JOIN user_profiles p ON p.user_id = u.id
       WHERE u.id = $1 AND u.account_status = 'active'`,
      [userId],
    );
    const user = res.rows[0];
    if (!user) {
      throw AppError.notFound('User not found', 'USER_NOT_FOUND');
    }
    return this.mapUser(user);
  }

  private async issueSessionAndTokens(
    tx: DbClient,
    account: { userId: string; role: 'user' | 'moderator' | 'admin' },
    deviceInput: RegisterInput['device'],
    meta: { ipAddress?: string; userAgent?: string },
  ): Promise<AuthTokenPair> {
    const existingDevice = await tx.query<{ id: string }>(
      'SELECT id FROM user_devices WHERE user_id = $1 AND device_uid = $2 LIMIT 1',
      [account.userId, deviceInput.deviceUid],
    );

    let deviceId: string;
    if (existingDevice.rows[0]) {
      deviceId = existingDevice.rows[0].id;
      await tx.query(
        `UPDATE user_devices
         SET device_name = $2, platform = $3, app_version = $4,
             last_ip = $5, last_active_at = NOW(), revoked_at = NULL, updated_at = NOW()
         WHERE id = $1`,
        [
          deviceId,
          deviceInput.deviceName,
          deviceInput.platform,
          deviceInput.appVersion,
          meta.ipAddress ?? null,
        ],
      );
    } else {
      deviceId = crypto.randomUUID();
      await tx.query(
        `INSERT INTO user_devices (id, user_id, device_uid, device_name, platform, app_version, last_ip)
         VALUES ($1, $2, $3, $4, $5, $6, $7)`,
        [
          deviceId,
          account.userId,
          deviceInput.deviceUid,
          deviceInput.deviceName,
          deviceInput.platform,
          deviceInput.appVersion,
          meta.ipAddress ?? null,
        ],
      );
    }

    const sessionId = crypto.randomUUID();
    const refreshExpiresAt = new Date(Date.now() + this.config.jwtRefreshTtlDays * 24 * 60 * 60 * 1000);
    await tx.query(
      `INSERT INTO user_sessions (id, user_id, device_id, ip_address, user_agent, expires_at)
       VALUES ($1, $2, $3, $4, $5, $6)`,
      [sessionId, account.userId, deviceId, meta.ipAddress ?? null, meta.userAgent ?? null, refreshExpiresAt],
    );

    const rawRefresh = generateOpaqueToken(48);
    const refreshHash = sha256Hex(rawRefresh);
    const familyId = crypto.randomUUID();

    await tx.query(
      `INSERT INTO refresh_tokens (id, user_id, session_id, family_id, token_hash, expires_at)
       VALUES ($1, $2, $3, $4, $5, $6)`,
      [crypto.randomUUID(), account.userId, sessionId, familyId, refreshHash, refreshExpiresAt],
    );

    const accessToken = signAccessToken(
      {
        sub: account.userId,
        sid: sessionId,
        did: deviceId,
        role: account.role,
      },
      this.config,
    );

    return {
      accessToken,
      refreshToken: rawRefresh,
      tokenType: 'Bearer',
      expiresIn: this.config.jwtAccessTtlSeconds,
      sessionId,
      deviceId,
    };
  }

  private mapUser(row: UserRow): AuthUserSummary {
    return {
      id: row.id,
      phoneNumber: row.phone_number,
      email: row.email,
      username: row.username,
      displayName: row.display_name,
      bio: row.bio,
      isPhoneVerified: row.is_phone_verified,
      isEmailVerified: row.is_email_verified,
      role: row.role,
      isPremium: row.is_premium,
    };
  }
}
