import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { io as createSocketClient, Socket as ClientSocket } from 'socket.io-client';
import { createTestServer, TestServerContext } from './helpers/testHarness';

function connectSocket(url: string, token?: string): Promise<ClientSocket> {
  return new Promise((resolve, reject) => {
    const socket = createSocketClient(url, {
      path: '/socket.io',
      transports: ['websocket'],
      auth: token ? { token } : undefined,
      reconnection: false,
      timeout: 4000,
    });
    socket.once('connect', () => resolve(socket));
    socket.once('connect_error', (err) => {
      socket.close();
      reject(err);
    });
  });
}

function emitWithAck(socket: ClientSocket, event: string, payload: unknown): Promise<any> {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(`Ack timeout for ${event}`)), 4000);
    socket.emit(event, payload, (response: any) => {
      clearTimeout(timer);
      resolve(response);
    });
  });
}

describe('Socket.io Gateway & Premium API', () => {
  let ctx: TestServerContext;
  let aliceToken: string;
  let aliceId: string;
  let bobToken: string;
  let bobId: string;
  let outsiderToken: string;
  let conversationId: string;

  beforeAll(async () => {
    ctx = await createTestServer();

    const register = async (email: string, displayName: string) => {
      const res = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password: 'Password#1234', displayName }),
      });
      const json = (await res.json()) as any;
      return { token: json.data.tokens.accessToken as string, userId: json.data.user.id as string };
    };

    const alice = await register('sio_alice@black.dev', 'SIO Alice');
    const bob = await register('sio_bob@black.dev', 'SIO Bob');
    const outsider = await register('sio_eve@black.dev', 'SIO Eve');

    aliceToken = alice.token;
    aliceId = alice.userId;
    bobToken = bob.token;
    bobId = bob.userId;
    outsiderToken = outsider.token;

    const convRes = await fetch(`${ctx.baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ type: 'private', targetUserId: bobId }),
    });
    const convJson = (await convRes.json()) as any;
    conversationId = convJson.data.conversation.id;
  });

  afterAll(async () => {
    await ctx.close();
  });

  it('rejects unauthenticated Socket.io handshakes', async () => {
    await expect(connectSocket(ctx.socketIoUrl)).rejects.toThrow(/UNAUTHORIZED/i);
  });

  it('delivers messages in real time and blocks non-members from joining rooms', async () => {
    const aliceSocket = await connectSocket(ctx.socketIoUrl, aliceToken);
    const bobSocket = await connectSocket(ctx.socketIoUrl, bobToken);
    const eveSocket = await connectSocket(ctx.socketIoUrl, outsiderToken);

    try {
      const eveJoin = await emitWithAck(eveSocket, 'conversation:join', { conversationId });
      expect(eveJoin.ok).toBe(false);
      expect(eveJoin.error.code).toBe('NOT_CONVERSATION_MEMBER');

      const aliceJoin = await emitWithAck(aliceSocket, 'conversation:join', { conversationId });
      const bobJoin = await emitWithAck(bobSocket, 'conversation:join', { conversationId });
      expect(aliceJoin.ok).toBe(true);
      expect(bobJoin.ok).toBe(true);

      const received = new Promise<any>((resolve, reject) => {
        const timer = setTimeout(() => reject(new Error('Timed out waiting for message.new')), 4000);
        bobSocket.once('message.new', (evt) => {
          clearTimeout(timer);
          resolve(evt);
        });
      });

      const sendAck = await emitWithAck(aliceSocket, 'message:send', {
        conversationId,
        body: 'Hello over Socket.io!',
      });
      expect(sendAck.ok).toBe(true);
      expect(sendAck.data.message.body).toBe('Hello over Socket.io!');

      const pushed = await received;
      expect(pushed.type).toBe('message.new');
      expect(pushed.data.body).toBe('Hello over Socket.io!');
    } finally {
      aliceSocket.close();
      bobSocket.close();
      eveSocket.close();
    }
  });

  it('returns premium status and enforces admin-only premium updates', async () => {
    const initialRes = await fetch(`${ctx.baseUrl}/api/v1/premium`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(initialRes.status).toBe(200);
    const initialJson = (await initialRes.json()) as any;
    expect(initialJson.data.isPremium).toBe(false);
    expect(Array.isArray(initialJson.data.perks)).toBe(true);
    expect(initialJson.data.perks.length).toBeGreaterThanOrEqual(4);

    // Non-admin user cannot grant themselves or anyone else premium.
    const selfPromote = await fetch(`${ctx.baseUrl}/api/v1/premium/users/${bobId}`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${bobToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ isPremium: true }),
    });
    expect(selfPromote.status).toBe(403);

    // Elevate Alice to admin directly in PostgreSQL, then update Bob's premium flag.
    await ctx.db.query("UPDATE users SET role = 'admin' WHERE id = $1", [aliceId]);
    const adminUpdate = await fetch(`${ctx.baseUrl}/api/v1/premium/users/${bobId}`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ isPremium: true }),
    });
    expect(adminUpdate.status).toBe(200);
    const updatedJson = (await adminUpdate.json()) as any;
    expect(updatedJson.data.isPremium).toBe(true);

    const afterRes = await fetch(`${ctx.baseUrl}/api/v1/premium`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    const afterJson = (await afterRes.json()) as any;
    expect(afterJson.data.isPremium).toBe(true);
    expect(afterJson.data.maxUploadBytes).toBe(4 * 1024 * 1024 * 1024);

    // Non-admin cannot list or add premium accounts.
    const nonAdminList = await fetch(`${ctx.baseUrl}/api/v1/premium/accounts`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    expect(nonAdminList.status).toBe(403);

    const nonAdminAdd = await fetch(`${ctx.baseUrl}/api/v1/premium/accounts`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${bobToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'sio_eve@black.dev', isPremium: true }),
    });
    expect(nonAdminAdd.status).toBe(403);

    // Admin can add a premium account by email and list all premium accounts.
    const addByEmail = await fetch(`${ctx.baseUrl}/api/v1/premium/accounts`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'sio_eve@black.dev', isPremium: true }),
    });
    expect(addByEmail.status).toBe(200);
    const addedJson = (await addByEmail.json()) as any;
    expect(addedJson.data.email).toBe('sio_eve@black.dev');
    expect(addedJson.data.isPremium).toBe(true);

    const unknownRes = await fetch(`${ctx.baseUrl}/api/v1/premium/accounts`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'nobody@black.dev', isPremium: true }),
    });
    expect(unknownRes.status).toBe(404);

    const listRes = await fetch(`${ctx.baseUrl}/api/v1/premium/accounts`, {
      headers: { Authorization: `Bearer ${aliceToken}` },
    });
    expect(listRes.status).toBe(200);
    const listJson = (await listRes.json()) as any;
    const listedEmails = listJson.data.accounts.map((a: any) => a.email);
    expect(listedEmails).toContain('sio_bob@black.dev');
    expect(listedEmails).toContain('sio_eve@black.dev');
  });
});
