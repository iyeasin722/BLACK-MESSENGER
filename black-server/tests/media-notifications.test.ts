import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestServer, TestServerContext } from './helpers/testHarness';

describe('Media Storage, Chunked Upload, Notifications & Health API', () => {
  let ctx: TestServerContext;
  let aliceToken: string;
  let bobToken: string;
  let bobId: string;

  beforeAll(async () => {
    ctx = await createTestServer();

    const aRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'media_alice@black.dev',
        password: 'Password#1234',
        displayName: 'Media Alice',
      }),
    });
    aliceToken = ((await aRes.json()) as any).data.tokens.accessToken;

    const bRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'media_bob@black.dev',
        password: 'Password#1234',
        displayName: 'Media Bob',
      }),
    });
    const bJson = (await bRes.json()) as any;
    bobToken = bJson.data.tokens.accessToken;
    bobId = bJson.data.user.id;
  });

  afterAll(async () => {
    await ctx.close();
  });

  it('handles multipart media upload, signed download URLs, chunked upload, and access permissions', async () => {
    // 1. Multipart upload by Alice
    const form = new FormData();
    const blob = new Blob([Buffer.from('BLACK-PNG-TEST-PAYLOAD')], { type: 'image/png' });
    form.append('file', blob, 'avatar.png');

    const upRes = await fetch(`${ctx.baseUrl}/api/v1/media/upload`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}` },
      body: form,
    });
    expect(upRes.status).toBe(201);
    const upJson = (await upRes.json()) as any;
    const media = upJson.data.media;
    expect(media.upload_status).toBe('completed');
    expect(media.downloadUrl).toContain('/download?exp=');

    // 2. Non-owner Bob without signed URL cannot fetch metadata
    const bobGet = await fetch(`${ctx.baseUrl}/api/v1/media/${media.id}`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(bobGet.status).toBe(403);

    // 3. Signed download URL works
    const dlRes = await fetch(`${ctx.baseUrl}${media.downloadUrl}`);
    expect(dlRes.status).toBe(200);
    expect(await dlRes.text()).toBe('BLACK-PNG-TEST-PAYLOAD');

    // 4. Chunked upload workflow
    const initRes = await fetch(`${ctx.baseUrl}/api/v1/media/upload`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        fileName: 'voice.ogg',
        mimeType: 'audio/ogg',
        sizeBytes: 12,
        mediaKind: 'audio',
      }),
    });
    expect(initRes.status).toBe(201);
    const chunkedId = ((await initRes.json()) as any).data.media.id;

    const c1 = await fetch(`${ctx.baseUrl}/api/v1/media/${chunkedId}/chunks`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        chunkIndex: 0,
        totalChunks: 2,
        byteOffset: 0,
        dataBase64: Buffer.from('HELLO-').toString('base64'),
      }),
    });
    expect(c1.status).toBe(200);
    expect(((await c1.json()) as any).data.progressPercent).toBe(50);

    const c2 = await fetch(`${ctx.baseUrl}/api/v1/media/${chunkedId}/chunks`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        chunkIndex: 1,
        totalChunks: 2,
        byteOffset: 6,
        dataBase64: Buffer.from('BLACK!').toString('base64'),
      }),
    });
    expect(c2.status).toBe(200);
    expect(((await c2.json()) as any).data.status).toBe('completed');

    const assembledRes = await fetch(`${ctx.baseUrl}/api/v1/media/${chunkedId}/download`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(assembledRes.status).toBe(200);
    expect(await assembledRes.text()).toBe('HELLO-BLACK!');

    // 5. Delete media
    const delRes = await fetch(`${ctx.baseUrl}/api/v1/media/${media.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(delRes.status).toBe(200);
  });

  it('dispatches push notifications via outbox worker and serves health/capabilities', async () => {
    // Register push token for Bob
    const pushRes = await fetch(`${ctx.baseUrl}/api/v1/devices/current/push`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${bobToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ pushToken: 'fcm-token-bob-device-123456', pushProvider: 'fcm' }),
    });
    expect(pushRes.status).toBe(200);

    // Alice starts DM and sends message -> outbox event -> worker dispatches push
    const convRes = await fetch(`${ctx.baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ type: 'private', targetUserId: bobId }),
    });
    const convId = ((await convRes.json()) as any).data.conversation.id;

    await fetch(`${ctx.baseUrl}/api/v1/messages`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ conversationId: convId, body: 'Ping for push notification!' }),
    });

    const processed = await ctx.outboxWorker.processBatch();
    expect(processed).toBeGreaterThanOrEqual(1);
    expect(ctx.pushCapture.sent.some((m) => m.token === 'fcm-token-bob-device-123456')).toBe(true);

    const notifRes = await fetch(`${ctx.baseUrl}/api/v1/notifications`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(notifRes.status).toBe(200);
    const notifJson = (await notifRes.json()) as any;
    expect(notifJson.data.notifications.length).toBeGreaterThanOrEqual(1);

    const readyRes = await fetch(`${ctx.baseUrl}/ready`);
    expect(readyRes.status).toBe(200);

    const capRes = await fetch(`${ctx.baseUrl}/api/v1/capabilities`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(capRes.status).toBe(200);
    const capJson = (await capRes.json()) as any;
    expect(capJson.data.modules.secretChatsEndToEndEncrypted).toBe(false);
  });
});
