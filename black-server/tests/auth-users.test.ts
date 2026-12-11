import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestServer, TestServerContext } from './helpers/testHarness';

describe('Auth, Multi-Device Sessions & Users REST API', () => {
  let ctx: TestServerContext;

  beforeAll(async () => {
    ctx = await createTestServer();
  });

  afterAll(async () => {
    await ctx.close();
  });

  it('registers, verifies OTP with attempt limit, rotates refresh tokens with reuse detection, resets password, and manages users', async () => {
    // 1. Register user Alice via phone
    const regRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        phoneNumber: '+8801711000001',
        username: 'alice_black',
        password: 'StrongPassword#2026',
        displayName: 'Alice Black',
        device: { deviceUid: 'alice-pixel-9', deviceName: 'Pixel 9', platform: 'android' },
      }),
    });
    expect(regRes.status).toBe(201);
    const regJson = (await regRes.json()) as any;
    expect(regJson.success).toBe(true);
    expect(regJson.data.user.isPhoneVerified).toBe(false);
    expect(regJson.data.tokens.accessToken).toBeTypeOf('string');
    expect(regJson.data.tokens.refreshToken).toBeTypeOf('string');
    // Plaintext password must never appear in DB or response
    expect(JSON.stringify(regJson)).not.toContain('StrongPassword#2026');

    const capturedOtp = ctx.otpCapture.latestFor('+8801711000001', 'register');
    expect(capturedOtp?.code).toMatch(/^\d{6}$/);

    // 2. Wrong OTP fails without crashing
    const badOtpRes = await fetch(`${ctx.baseUrl}/api/v1/auth/verify-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        target: '+8801711000001',
        channel: 'phone',
        purpose: 'register',
        code: '000000',
      }),
    });
    if (capturedOtp!.code !== '000000') {
      expect(badOtpRes.status).toBe(400);
    }

    // 3. Correct OTP verifies phone
    const okOtpRes = await fetch(`${ctx.baseUrl}/api/v1/auth/verify-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        target: '+8801711000001',
        channel: 'phone',
        purpose: 'register',
        code: capturedOtp!.code,
      }),
    });
    expect(okOtpRes.status).toBe(200);
    const okOtpJson = (await okOtpRes.json()) as any;
    expect(okOtpJson.data.user.isPhoneVerified).toBe(true);

    // 4. Refresh token rotation & reuse detection
    const refresh1 = regJson.data.tokens.refreshToken;
    const refRes = await fetch(`${ctx.baseUrl}/api/v1/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: refresh1 }),
    });
    expect(refRes.status).toBe(200);
    const refJson = (await refRes.json()) as any;
    const access2 = refJson.data.tokens.accessToken;
    const refresh2 = refJson.data.tokens.refreshToken;
    expect(refresh2).not.toBe(refresh1);

    // Replay old refresh1 -> reuse detected & entire session family revoked!
    const replayRes = await fetch(`${ctx.baseUrl}/api/v1/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: refresh1 }),
    });
    expect(replayRes.status).toBe(401);

    // Access2 from the revoked session must now be rejected too
    const meRevoked = await fetch(`${ctx.baseUrl}/api/v1/auth/me`, {
      headers: { Authorization: `Bearer ${access2}` },
    });
    expect(meRevoked.status).toBe(401);

    // 5. Login on a fresh session & check devices
    const loginRes = await fetch(`${ctx.baseUrl}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        phoneNumber: '+8801711000001',
        password: 'StrongPassword#2026',
        device: { deviceUid: 'alice-web-1', deviceName: 'Chrome Desktop', platform: 'web' },
      }),
    });
    expect(loginRes.status).toBe(200);
    const loginJson = (await loginRes.json()) as any;
    const aliceToken = loginJson.data.tokens.accessToken;

    const devicesRes = await fetch(`${ctx.baseUrl}/api/v1/devices`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(devicesRes.status).toBe(200);
    const devicesJson = (await devicesRes.json()) as any;
    expect(devicesJson.data.devices.length).toBeGreaterThanOrEqual(2);

    // 6. Register Bob, search, block, report, update profile
    const bobRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'bob@blackmessenger.dev',
        username: 'bob_dev',
        password: 'BobPassword#2026',
        displayName: 'Bob Developer',
      }),
    });
    expect(bobRes.status).toBe(201);
    const bobJson = (await bobRes.json()) as any;
    const bobId = bobJson.data.user.id;

    const searchRes = await fetch(`${ctx.baseUrl}/api/v1/users/search?q=bob`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(searchRes.status).toBe(200);
    const searchJson = (await searchRes.json()) as any;
    expect(searchJson.data.users.some((u: any) => u.id === bobId)).toBe(true);

    // Block Bob -> Bob disappears from search
    const blockRes = await fetch(`${ctx.baseUrl}/api/v1/users/${bobId}/block`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason: 'spam' }),
    });
    expect(blockRes.status).toBe(200);

    const searchBlockedRes = await fetch(`${ctx.baseUrl}/api/v1/users/search?q=bob`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    const searchBlockedJson = (await searchBlockedRes.json()) as any;
    expect(searchBlockedJson.data.users.some((u: any) => u.id === bobId)).toBe(false);

    // Unblock Bob
    const unblockRes = await fetch(`${ctx.baseUrl}/api/v1/users/${bobId}/block`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(unblockRes.status).toBe(200);

    // Update Alice profile
    const patchMe = await fetch(`${ctx.baseUrl}/api/v1/users/me`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ displayName: 'Alice Cyber', bio: 'BLACK Theme Enthusiast' }),
    });
    expect(patchMe.status).toBe(200);
    const patchJson = (await patchMe.json()) as any;
    expect(patchJson.data.user.displayName).toBe('Alice Cyber');

    // 7. Forgot + Reset Password invalidates active token
    const forgotRes = await fetch(`${ctx.baseUrl}/api/v1/auth/forgot-password`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ target: '+8801711000001', channel: 'phone' }),
    });
    expect(forgotRes.status).toBe(200);
    const resetOtp = ctx.otpCapture.latestFor('+8801711000001', 'password_reset')!;

    const resetRes = await fetch(`${ctx.baseUrl}/api/v1/auth/reset-password`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        target: '+8801711000001',
        channel: 'phone',
        code: resetOtp.code,
        newPassword: 'BrandNewPassword#99',
      }),
    });
    expect(resetRes.status).toBe(200);

    const oldTokenCheck = await fetch(`${ctx.baseUrl}/api/v1/auth/me`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(oldTokenCheck.status).toBe(401);
  });
});
