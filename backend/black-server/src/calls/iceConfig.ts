import crypto from "node:crypto";

export interface IceServerEntry {
  urls: string[];
  username?: string;
  credential?: string;
}

export interface IceServersPayload {
  iceServers: IceServerEntry[];
  hasTurn: boolean;
  ttlSeconds: number;
  note: string;
}

export interface IceEnvConfig {
  stunUrlsRaw?: string;
  turnUrlsRaw?: string;
  turnSecret?: string;
  turnUsername?: string;
  turnCredential?: string;
  turnTtlSeconds?: number;
}

const DEFAULT_STUN_URLS = [
  "stun:stun.l.google.com:19302",
  "stun:stun1.l.google.com:19302"
];

function splitCsvUrls(raw?: string): string[] {
  if (!raw) return [];
  return raw
    .split(",")
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
}

/**
 * Builds ICE server list from server environment variables.
 * Supports Coturn ephemeral HMAC-SHA1 credentials (use-auth-secret)
 * as well as static username/credential pairs. Never embeds secrets in client code.
 */
export function buildIceServersPayload(
  userId: string,
  env: IceEnvConfig = {
    stunUrlsRaw: process.env.STUN_URLS,
    turnUrlsRaw: process.env.TURN_URLS,
    turnSecret: process.env.TURN_SECRET,
    turnUsername: process.env.TURN_USERNAME,
    turnCredential: process.env.TURN_CREDENTIAL,
    turnTtlSeconds: Number(process.env.TURN_TTL_SECONDS ?? 3600)
  },
  nowEpochSeconds: number = Math.floor(Date.now() / 1000)
): IceServersPayload {
  const stunUrls = splitCsvUrls(env.stunUrlsRaw);
  const effectiveStun = stunUrls.length > 0 ? stunUrls : DEFAULT_STUN_URLS;
  const iceServers: IceServerEntry[] = [{ urls: effectiveStun }];

  const turnUrls = splitCsvUrls(env.turnUrlsRaw);
  const ttlSeconds = Number.isFinite(env.turnTtlSeconds) && (env.turnTtlSeconds ?? 0) > 0
    ? Math.floor(env.turnTtlSeconds!)
    : 3600;

  let hasTurn = false;
  if (turnUrls.length > 0) {
    const secret = env.turnSecret?.trim();
    const staticUser = env.turnUsername?.trim();
    const staticCred = env.turnCredential?.trim();

    if (secret) {
      const expiry = nowEpochSeconds + ttlSeconds;
      const username = `${expiry}:${userId}`;
      const credential = crypto
        .createHmac("sha1", secret)
        .update(username)
        .digest("base64");
      iceServers.push({ urls: turnUrls, username, credential });
      hasTurn = true;
    } else if (staticUser && staticCred) {
      iceServers.push({
        urls: turnUrls,
        username: staticUser,
        credential: staticCred
      });
      hasTurn = true;
    }
  }

  return {
    iceServers,
    hasTurn,
    ttlSeconds,
    note: hasTurn
      ? "STUN + authenticated TURN relay configured via server environment."
      : "STUN-only ICE configured. Symmetric NAT or strict carrier firewalls may require configuring self-hosted Coturn TURN_URLS."
  };
}
