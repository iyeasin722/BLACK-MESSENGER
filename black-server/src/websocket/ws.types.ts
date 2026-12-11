import { z } from 'zod';

export const wsClientEnvelopeSchema = z.discriminatedUnion('type', [
  z.object({
    type: z.literal('message.send'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      conversationId: z.string().uuid(),
      clientMessageId: z.string().min(1).max(128).optional(),
      messageType: z.enum(['text', 'image', 'video', 'audio', 'file', 'system']).default('text'),
      body: z.string().max(16000).default(''),
      replyToMessageId: z.string().uuid().optional(),
      forwardedFromMessageId: z.string().uuid().optional(),
      metadata: z.record(z.string(), z.unknown()).default({}),
    }),
  }),
  z.object({
    type: z.literal('message.edit'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      messageId: z.string().uuid(),
      body: z.string().min(1).max(16000),
    }),
  }),
  z.object({
    type: z.literal('message.delete'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      messageId: z.string().uuid(),
    }),
  }),
  z.object({
    type: z.literal('message.read'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      messageId: z.string().uuid(),
    }),
  }),
  z.object({
    type: z.literal('typing.start'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      conversationId: z.string().uuid(),
    }),
  }),
  z.object({
    type: z.literal('typing.stop'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      conversationId: z.string().uuid(),
    }),
  }),
  z.object({
    type: z.literal('user.online'),
    ackId: z.string().max(128).optional(),
    payload: z.object({}).optional(),
  }),
  z.object({
    type: z.literal('user.offline'),
    ackId: z.string().max(128).optional(),
    payload: z.object({}).optional(),
  }),
  z.object({
    type: z.literal('ping'),
    ackId: z.string().max(128).optional(),
    payload: z.object({}).optional(),
  }),
  z.object({
    type: z.literal('call.signal'),
    ackId: z.string().max(128).optional(),
    payload: z.object({
      conversationId: z.string().uuid(),
      signalType: z.enum(['offer', 'answer', 'ice', 'hangup', 'ringing']),
      callId: z.string().min(1).max(128),
      data: z.record(z.string(), z.unknown()).default({}),
    }),
  }),
]);

export type WsClientEnvelope = z.infer<typeof wsClientEnvelopeSchema>;

export interface WsServerFrame {
  type:
    | 'connection.ready'
    | 'message.new'
    | 'message.updated'
    | 'message.deleted'
    | 'message.delivered'
    | 'message.read'
    | 'typing.start'
    | 'typing.stop'
    | 'user.status'
    | 'call.signal'
    | 'ack'
    | 'pong'
    | 'error';
  ackId?: string;
  data: unknown;
  timestamp: string;
}

export interface PubSubRealtimeEvent {
  event:
    | 'message.new'
    | 'message.updated'
    | 'message.deleted'
    | 'message.delivered'
    | 'message.read'
    | 'typing.start'
    | 'typing.stop'
    | 'user.status'
    | 'call.signal';
  conversationId?: string;
  targetUserIds?: string[];
  data: unknown;
}
