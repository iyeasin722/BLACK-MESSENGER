import { z } from 'zod';

const deviceSchema = z
  .object({
    deviceUid: z.string().trim().min(4).max(128).default('default-device'),
    deviceName: z.string().trim().min(1).max(120).default('BLACK Client'),
    platform: z.enum(['android', 'ios', 'web', 'desktop', 'unknown']).default('android'),
    appVersion: z.string().trim().min(1).max(32).default('1.0.0'),
  })
  .default({
    deviceUid: 'default-device',
    deviceName: 'BLACK Client',
    platform: 'android',
    appVersion: '1.0.0',
  });

export const registerSchema = z
  .object({
    phoneNumber: z
      .string()
      .trim()
      .regex(/^\+[1-9]\d{6,14}$/, 'Phone number must be E.164 format (e.g. +8801712345678)')
      .optional(),
    email: z.string().trim().email().max(255).toLowerCase().optional(),
    username: z
      .string()
      .trim()
      .regex(/^[a-zA-Z0-9_]{3,32}$/, 'Username must be 3-32 alphanumeric or underscore characters')
      .toLowerCase()
      .optional(),
    password: z.string().min(8, 'Password must be at least 8 characters').max(128),
    displayName: z.string().trim().min(1).max(120),
    device: deviceSchema,
  })
  .refine((data) => Boolean(data.phoneNumber || data.email), {
    message: 'Either phoneNumber or email is required',
  });

export const loginSchema = z
  .object({
    phoneNumber: z.string().trim().min(5).max(32).optional(),
    email: z.string().trim().email().toLowerCase().optional(),
    username: z.string().trim().toLowerCase().optional(),
    password: z.string().min(1).max(128),
    device: deviceSchema,
  })
  .refine((data) => Boolean(data.phoneNumber || data.email || data.username), {
    message: 'phoneNumber, email, or username is required',
  });

export const verifyOtpSchema = z.object({
  target: z.string().trim().min(3).max(255),
  channel: z.enum(['phone', 'email']),
  purpose: z.enum(['register', 'login', 'password_reset', 'verify_contact']).default('register'),
  code: z.string().trim().regex(/^\d{6}$/, 'OTP code must be 6 digits'),
  device: deviceSchema.optional(),
});

export const refreshSchema = z.object({
  refreshToken: z.string().trim().min(20).max(512),
});

export const logoutSchema = z.object({
  refreshToken: z.string().trim().min(20).max(512).optional(),
  allDevices: z.boolean().optional().default(false),
});

export const forgotPasswordSchema = z.object({
  target: z.string().trim().min(3).max(255),
  channel: z.enum(['phone', 'email']),
});

export const resetPasswordSchema = z.object({
  target: z.string().trim().min(3).max(255),
  channel: z.enum(['phone', 'email']),
  code: z.string().trim().regex(/^\d{6}$/),
  newPassword: z.string().min(8).max(128),
});

export type RegisterInput = z.infer<typeof registerSchema>;
export type LoginInput = z.infer<typeof loginSchema>;
export type VerifyOtpInput = z.infer<typeof verifyOtpSchema>;
export type RefreshInput = z.infer<typeof refreshSchema>;
export type LogoutInput = z.infer<typeof logoutSchema>;
export type ForgotPasswordInput = z.infer<typeof forgotPasswordSchema>;
export type ResetPasswordInput = z.infer<typeof resetPasswordSchema>;
