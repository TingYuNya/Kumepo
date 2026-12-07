import type { WorkspaceRole } from "@kumepo/schemas";
import { jsonError, nowIso, type AppContext, type AuthenticatedRunner, type AuthenticatedUser, type WorkerEnv } from "./env.js";

/**
 * Cryptographic & RBAC Authorization Core (Section 11 & 18)
 */

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function bytesToBase64Url(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]!);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlToBytes(str: string): Uint8Array {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (str.length % 4)) % 4);
  const binary = atob(padded);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
  return out;
}

export function randomToken(byteLength = 32): string {
  return bytesToBase64Url(crypto.getRandomValues(new Uint8Array(byteLength)));
}

export async function sha256Hex(input: string | Uint8Array): Promise<string> {
  const data = typeof input === "string" ? new TextEncoder().encode(input) : input;
  const hash = await crypto.subtle.digest("SHA-256", data);
  return bytesToHex(new Uint8Array(hash));
}

export async function sha256Base64Url(input: string): Promise<string> {
  const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(input));
  return bytesToBase64Url(new Uint8Array(hash));
}

export function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

async function importHmacKey(secret: string): Promise<CryptoKey> {
  return crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign", "verify"],
  );
}

export async function signAccessToken(
  env: WorkerEnv,
  payload: { sub: string; sid: string; name: string; exp: number },
): Promise<string> {
  const secret = env.KUMEPO_SESSION_SECRET;
  if (!secret || secret.length < 16) {
    throw new Error("KUMEPO_SESSION_SECRET is not configured");
  }
  const headerB64 = bytesToBase64Url(new TextEncoder().encode(JSON.stringify({ alg: "HS256", typ: "JWT" })));
  const bodyB64 = bytesToBase64Url(new TextEncoder().encode(JSON.stringify(payload)));
  const signingInput = `${headerB64}.${bodyB64}`;
  const key = await importHmacKey(secret);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(signingInput));
  return `${signingInput}.${bytesToBase64Url(new Uint8Array(sig))}`;
}

export async function verifyAccessToken(
  env: WorkerEnv,
  token: string,
): Promise<{ sub: string; sid: string; name: string; exp: number } | null> {
  const secret = env.KUMEPO_SESSION_SECRET;
  if (!secret) return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerB64, bodyB64, sigB64] = parts as [string, string, string];
  const signingInput = `${headerB64}.${bodyB64}`;
  try {
    const key = await importHmacKey(secret);
    const sigBytes = base64UrlToBytes(sigB64);
    const valid = await crypto.subtle.verify(
      "HMAC",
      key,
      sigBytes,
      new TextEncoder().encode(signingInput),
    );
    if (!valid) return null;
    const payload = JSON.parse(new TextDecoder().decode(base64UrlToBytes(bodyB64))) as {
      sub: string;
      sid: string;
      name: string;
      exp: number;
    };
    if (!payload.sub || !payload.sid || typeof payload.exp !== "number") return null;
    if (Date.now() / 1000 >= payload.exp) return null;
    return payload;
  } catch {
    return null;
  }
}

export async function verifyGithubWebhookSignature(
  secret: string,
  rawBody: string,
  signatureHeader: string | undefined,
): Promise<boolean> {
  if (!signatureHeader || !signatureHeader.startsWith("sha256=")) return false;
  const key = await importHmacKey(secret);
  const mac = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(rawBody));
  const expected = `sha256=${bytesToHex(new Uint8Array(mac))}`;
  return timingSafeEqual(expected, signatureHeader);
}

/**
 * Extract bearer token from Authorization header or HttpOnly session cookie
 */
function extractBearerOrCookieToken(c: AppContext): string | null {
  const auth = c.req.header("Authorization");
  if (auth && auth.startsWith("Bearer ")) {
    return auth.slice(7).trim();
  }
  const cookie = c.req.header("Cookie");
  if (cookie) {
    const match = cookie.match(/(?:^|;\s*)kumepo_access=([^;]+)/);
    if (match) return decodeURIComponent(match[1]!);
  }
  return null;
}

export async function authenticateUser(c: AppContext): Promise<AuthenticatedUser | null> {
  const token = extractBearerOrCookieToken(c);
  if (!token) return null;
  const payload = await verifyAccessToken(c.env, token);
  if (!payload) return null;

  // Verify session is not revoked
  const session = await c.env.DB.prepare(
    `SELECT id, user_id, revoked_at, expires_at FROM sessions WHERE id = ? AND user_id = ?`,
  )
    .bind(payload.sid, payload.sub)
    .first<{ id: string; user_id: string; revoked_at: string | null; expires_at: string }>();

  if (!session || session.revoked_at || session.expires_at <= nowIso()) {
    return null;
  }

  return {
    user_id: payload.sub,
    display_name: payload.name,
    session_id: payload.sid,
  };
}

export async function authenticateRunner(c: AppContext): Promise<AuthenticatedRunner | null> {
  const runnerToken = c.req.header("X-Kumepo-Runner-Token") ?? extractBearerOrCookieToken(c);
  if (!runnerToken || !runnerToken.startsWith("kmr_")) return null;
  const tokenHash = await sha256Hex(runnerToken);
  const runner = await c.env.DB.prepare(
    `SELECT id, workspace_id, owner_user_id, name, status, revoked_at FROM runners WHERE token_hash = ?`,
  )
    .bind(tokenHash)
    .first<{
      id: string;
      workspace_id: string;
      owner_user_id: string;
      name: string;
      status: string;
      revoked_at: string | null;
    }>();

  if (!runner || runner.revoked_at || runner.status === "revoked") return null;
  return {
    runner_id: runner.id,
    workspace_id: runner.workspace_id,
    owner_user_id: runner.owner_user_id,
    name: runner.name,
  };
}

export async function requireUser(
  c: AppContext,
): Promise<{ ok: true; user: AuthenticatedUser } | { ok: false; response: Response }> {
  const user = await authenticateUser(c);
  if (!user) {
    return {
      ok: false,
      response: jsonError(c, 401, "UNAUTHORIZED", "Authentication required"),
    };
  }
  c.set("user", user);
  return { ok: true, user };
}

export async function requireRunner(
  c: AppContext,
): Promise<{ ok: true; runner: AuthenticatedRunner } | { ok: false; response: Response }> {
  const runner = await authenticateRunner(c);
  if (!runner) {
    return {
      ok: false,
      response: jsonError(c, 401, "UNAUTHORIZED", "Valid non-revoked Runner token required"),
    };
  }
  c.set("runner", runner);
  return { ok: true, runner };
}

/**
 * RBAC Permission Matrix (Section 11.2)
 * Server-side default-deny verification.
 */
export type WorkspacePermission =
  | "workspace.transfer_owner"
  | "workspace.manage"
  | "members.manage"
  | "projects.write"
  | "tasks.read"
  | "tasks.write"
  | "agent.dispatch"
  | "providers.use"
  | "providers.manage"
  | "code.review"
  | "release.approve"
  | "bugs.submit"
  | "audit.read";

const ROLE_PERMISSIONS: Record<WorkspaceRole, ReadonlySet<WorkspacePermission>> = {
  owner: new Set([
    "workspace.transfer_owner",
    "workspace.manage",
    "members.manage",
    "projects.write",
    "tasks.read",
    "tasks.write",
    "agent.dispatch",
    "providers.use",
    "providers.manage",
    "code.review",
    "release.approve",
    "bugs.submit",
    "audit.read",
  ]),
  admin: new Set([
    "workspace.manage",
    "members.manage",
    "projects.write",
    "tasks.read",
    "tasks.write",
    "agent.dispatch",
    "providers.use",
    "providers.manage",
    "code.review",
    "release.approve",
    "bugs.submit",
    "audit.read",
  ]),
  developer: new Set([
    "projects.write",
    "tasks.read",
    "tasks.write",
    "agent.dispatch",
    "providers.use",
    "code.review",
    "bugs.submit",
  ]),
  member: new Set(["tasks.read", "tasks.write", "providers.use", "bugs.submit"]),
  guest: new Set(["tasks.read", "bugs.submit"]),
};

export async function requireWorkspacePermission(
  c: AppContext,
  workspaceId: string,
  permission: WorkspacePermission,
): Promise<
  | { ok: true; user: AuthenticatedUser; role: WorkspaceRole }
  | { ok: false; response: Response }
> {
  const auth = await requireUser(c);
  if (!auth.ok) return auth;

  const member = await c.env.DB.prepare(
    `SELECT role, status, permissions_json FROM workspace_members WHERE workspace_id = ? AND user_id = ?`,
  )
    .bind(workspaceId, auth.user.user_id)
    .first<{ role: WorkspaceRole; status: string; permissions_json: string }>();

  if (!member || member.status !== "active") {
    return {
      ok: false,
      response: jsonError(c, 403, "FORBIDDEN", "Not an active member of this workspace"),
    };
  }

  let customPerms: Record<string, boolean> = {};
  try {
    customPerms = JSON.parse(member.permissions_json) as Record<string, boolean>;
  } catch {
    customPerms = {};
  }

  const allowedByRole = ROLE_PERMISSIONS[member.role]?.has(permission) ?? false;
  const explicitlyDenied = customPerms[permission] === false;
  const explicitlyGranted = customPerms[permission] === true;

  if (explicitlyDenied || (!allowedByRole && !explicitlyGranted)) {
    return {
      ok: false,
      response: jsonError(
        c,
        403,
        "FORBIDDEN",
        `Role '${member.role}' lacks permission '${permission}' in this workspace`,
      ),
    };
  }

  return { ok: true, user: auth.user, role: member.role };
}
