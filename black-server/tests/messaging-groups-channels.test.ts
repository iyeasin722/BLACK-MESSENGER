import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestServer, TestServerContext } from './helpers/testHarness';

describe('Conversations, Messaging, Groups & Channels API', () => {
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
        email: 'msg_alice@black.dev',
        password: 'Password#1234',
        displayName: 'Msg Alice',
      }),
    });
    aliceToken = ((await aRes.json()) as any).data.tokens.accessToken;

    const bRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'msg_bob@black.dev',
        password: 'Password#1234',
        displayName: 'Msg Bob',
      }),
    });
    const bJson = (await bRes.json()) as any;
    bobToken = bJson.data.tokens.accessToken;
    bobId = bJson.data.user.id;
  });

  afterAll(async () => {
    await ctx.close();
  });

  it('creates private conversation, prevents duplicate clientMessageId, edits, reacts, marks read, searches, and deletes', async () => {
    const convRes = await fetch(`${ctx.baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ type: 'private', targetUserId: bobId }),
    });
    expect(convRes.status).toBe(201);
    const convId = ((await convRes.json()) as any).data.conversation.id;

    // Duplicate message prevention with clientMessageId
    const clientMessageId = 'client-msg-dedup-001';
    const send1 = await fetch(`${ctx.baseUrl}/api/v1/messages`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        conversationId: convId,
        clientMessageId,
        body: 'Hello Bob from BLACK SERVER',
      }),
    });
    expect(send1.status).toBe(201);
    const msg1 = ((await send1.json()) as any).data.message;

    const send2 = await fetch(`${ctx.baseUrl}/api/v1/messages`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        conversationId: convId,
        clientMessageId,
        body: 'Hello Bob from BLACK SERVER',
      }),
    });
    expect(send2.status).toBe(200);
    const send2Json = (await send2.json()) as any;
    expect(send2Json.data.deduplicated).toBe(true);
    expect(send2Json.data.message.id).toBe(msg1.id);

    // Edit message
    const editRes = await fetch(`${ctx.baseUrl}/api/v1/messages/${msg1.id}`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ body: 'Hello Bob (edited)' }),
    });
    expect(editRes.status).toBe(200);
    expect(((await editRes.json()) as any).data.message.body).toBe('Hello Bob (edited)');

    // Bob reacts and marks read
    const reactRes = await fetch(`${ctx.baseUrl}/api/v1/messages/${msg1.id}/reactions`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bobToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ emoji: '🔥' }),
    });
    expect(reactRes.status).toBe(200);

    const readRes = await fetch(`${ctx.baseUrl}/api/v1/messages/${msg1.id}/read`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(readRes.status).toBe(200);

    // Search messages
    const listRes = await fetch(`${ctx.baseUrl}/api/v1/conversations/${convId}/messages?q=edited`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(listRes.status).toBe(200);
    const listJson = (await listRes.json()) as any;
    expect(listJson.data.messages.length).toBe(1);
    expect(listJson.data.messages[0].reactions.length).toBe(1);

    // Delete message
    const delRes = await fetch(`${ctx.baseUrl}/api/v1/messages/${msg1.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(delRes.status).toBe(200);
  });

  it('manages groups and enforces channel broadcast permissions', async () => {
    // Group lifecycle
    const grpRes = await fetch(`${ctx.baseUrl}/api/v1/groups`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: 'BLACK Core Team', description: 'Engineering', memberIds: [] }),
    });
    expect(grpRes.status).toBe(201);
    const group = ((await grpRes.json()) as any).data.group;

    const addRes = await fetch(`${ctx.baseUrl}/api/v1/groups/${group.id}/members`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ userId: bobId, role: 'member' }),
    });
    expect(addRes.status).toBe(201);

    // Channel lifecycle + subscriber read-only check
    const chRes = await fetch(`${ctx.baseUrl}/api/v1/channels`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: 'BLACK Announcements', username: 'black_news', isPublic: true }),
    });
    expect(chRes.status).toBe(201);
    const channel = ((await chRes.json()) as any).data.channel;

    const subRes = await fetch(`${ctx.baseUrl}/api/v1/channels/${channel.id}/subscribe`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(subRes.status).toBe(200);
    expect(((await subRes.json()) as any).data.subscriberCount).toBe(2);

    // Subscriber Bob cannot post in channel
    const bobPost = await fetch(`${ctx.baseUrl}/api/v1/messages`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bobToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ conversationId: channel.conversation_id, body: 'Unauthorized post' }),
    });
    expect(bobPost.status).toBe(403);

    // Owner Alice CAN post in channel
    const alicePost = await fetch(`${ctx.baseUrl}/api/v1/messages`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ conversationId: channel.conversation_id, body: 'Official release v1.0!' }),
    });
    expect(alicePost.status).toBe(201);
  });
});
