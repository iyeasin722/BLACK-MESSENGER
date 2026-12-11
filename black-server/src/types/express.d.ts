export interface AuthenticatedContext {
  userId: string;
  sessionId: string;
  deviceId: string;
  role: 'user' | 'moderator' | 'admin';
}

declare global {
  namespace Express {
    interface Request {
      requestId: string;
      auth?: AuthenticatedContext;
    }
  }
}

export {};
