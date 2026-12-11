import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import WebSocket from 'ws';
import { createTestServer, TestServerContext } from './helpers/testHarness';

function connectWs(url: string, token?: string): Promise<WebSocket> {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(url, token ? { headers: { Authorization: `Bearer ${token}` } } : undefined);
    ws.once('open', () => resolve(ws));
    ws.once('error', reject);
  });
}

function nextFrame(ws: WebSocket, predicate?: (frame: any) => boolean): Promise<any> {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('Timed out waiting for WebSocket frame')), 5000);
    const handler = (raw: WebSocket.RawData) => {
      const parsed = JSON.parse(raw.toString('utf8'));
      if (!predicate || predicate(parsed)) {
        clearTimeout(timer);
        ws.off('message', handler);
        resolve(parsed);
      }
    };
    ws.on('message', handler);
  });
}

describe('Real-Time WebSocket Gateway & Redis Pub/Sub', () => {
  let ctx: TestServerContext;
  let aliceToken: string;
  let bobToken: string;
  let bobId: string;
  let conversationId: string;

  beforeAll(async () => {
    ctx = await createTestServer();

    const aRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'ws_alice@black.dev',
        password: 'Password#1234',
        displayName: 'WS Alice',
      }),
    });
    aliceToken = ((await aRes.json()) as any).data.tokens.accessToken;

    const bRes = await fetch(`${ctx.baseUrl}/api/v1/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        email: 'ws_bob@black.dev',
        password: 'Password#1234',
        displayName: 'WS Bob',
      }),
    });
    const bJson = (await bRes.json()) as any;
    bobToken = bJson.data.tokens.accessToken;
    bobId = bJson.data.user.id;

    const cRes = await fetch(`${ctx.baseUrl}/api/v1/conversations`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${aliceToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ type: 'private', targetUserId: bobId }),
    });
    conversationId = ((await cRes.json()) as any).data.conversation.id;
  });

  afterAll(async () => {
    await ctx.close();
  });

  it('rejects unauthenticated WebSocket clients and delivers real-time messages, typing, receipts, and call signals', async () => {
    // 1. Unauthenticated connection receives error & closes with 4001
    await new Promise<void>((resolve) => {
      const badWs = new WebSocket(ctx.wsUrl);
      badWs.on('close', (code) => {
        expect(code).toBe(4001);
        resolve();
      });
    });

    // 2. Connect Alice & Bob with Bearer JWT
    const aliceWs = await connectWs(ctx.wsUrl, aliceToken);
    const aliceReady = await nextFrame(aliceWs, (f) => f.type === 'connection.ready');
    expect(aliceReady.type).toBe('connection.ready');

    const bobWs = await connectWs(ctx.wsUrl, bobToken);
    const bobReady = await nextFrame(bobWs, (f) => f.type === 'connection.ready');
    expect(bobReady.type).toBe('connection.ready');

    // 3. Ping -> Pong
    aliceWs.send(JSON.stringify({ type: 'ping', ackId: 'ping-1' }));
    const pong = await nextFrame(aliceWs, (f) => f.type === 'pong');
    expect(pong.ackId).toBe('ping-1');

    // 4. Typing indicator
    const bobTypingPromise = nextFrame(bobWs, (f) => f.type === 'typing.start');
    aliceWs.send(
      JSON.stringify({ type: 'typing.start', ackId: 'type-1', payload: { conversationId } }),
    );
    const bobTyping = await bobTypingPromise;
    expect(bobTyping.data.conversationId).toBe(conversationId);

    // 5. Real-time message.send -> ACK to Alice + message.new to Bob
    const bobNewMsgPromise = nextFrame(bobWs, (f) => f.type === 'message.new');
    const aliceAckPromise = nextFrame(aliceWs, (f) => f.type === 'ack' && f.ackId === 'msg-1');

    aliceWs.send(
      JSON.stringify({
        type: 'message.send',
        ackId: 'msg-1',
        payload: {
          conversationId,
          clientMessageId: 'ws-msg-101',
          body: 'Real-time BLACK MESSENGER hello!',
        },
      }),
    );

    const [ackFrame, bobNewMsg] = await Promise.all([aliceAckPromise, bobNewMsgPromise]);
    expect(ackFrame.data.messageId).toBeTypeOf('string');
    expect(bobNewMsg.data.body).toBe('Real-time BLACK MESSENGER hello!');

    // 6. Bob marks message read -> Alice receives message.read
    const aliceReadPromise = nextFrame(aliceWs, (f) => f.type === 'message.read');
    bobWs.send(
      JSON.stringify({
        type: 'message.read',
        ackId: 'read-1',
        payload: { messageId: bobNewMsg.data.id },
      }),
    );
    const aliceRead = await aliceReadPromise;
    expect(aliceRead.data.messageId).toBe(bobNewMsg.data.id);

    // 7. WebRTC call signaling relay
    const bobCallPromise = nextFrame(bobWs, (f) => f.type === 'call.signal');
    aliceWs.send(
      JSON.stringify({
        type: 'call.signal',
        ackId: 'call-1',
        payload: {
          conversationId,
          signalType: 'offer',
          callId: 'call-xyz-1',
          data: { sdp: 'v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n' },
        },
      }),
    );
    const bobCall = await bobCallPromise;
    expect(bobCall.data.signalType).toBe('offer');
    expect(bobCall.data.callId).toBe('call-xyz-1');

    aliceWs.close();
    bobWs.close();
  });
});
