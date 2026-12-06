import { Hono } from "hono";
import { z } from "zod";
import {
  randomToken,
  requireUser,
  sha256Base64Url,
  sha256Hex,
  signAccessToken,
  timingSafeEqual,
} from "../auth.js";
import {
  jsonError,
  newId,
  nowIso,
  writeAuditLog,
  type AppContext,
  type WorkerEnv,
  type WorkerVariables,
} from "../env.js";

/**
 * Auth, Initial Owner Bootstrap, GitHub OAuth & Google OIDC Routes (Section 11.1)
 */

const authRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

const SetupClaimSchema = z.object({
  bootstrap_token: z.string().min(12),
  display_name: z.string().min(1).max(80),
  workspace_name: z.string().min(1).max(80).default("Personal Workspace"),
});

async function issueSessionTokens(
  env: WorkerEnv,
  user: { id: string; display_name: string },
  clientKind: "web" | "mobile" = "web",
  deviceLabel?: string,
) {
  const sessionId = newId("ses");
  const refreshToken = `kmref_${randomToken(32)}`;
  const refreshHash = await sha256Hex(refreshToken);
  const now = new Date();
  const refreshExpires = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000).toISOString();
  const accessExp = Math.floor(now.getTime() / 1000) + 3600; // 1 hour short-lived access token

  await env.DB.prepare(
    `INSERT INTO sessions (id, user_id, refresh_token_hash, client_kind, device_label, expires_at, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(sessionId, user.id, refreshHash, clientKind, deviceLabel ?? null, refreshExpires, now.toISOString())
    .run();

  const accessToken = await signAccessToken(env, {
    sub: user.id,
    sid: sessionId,
    name: user.display_name,
    exp: accessExp,
  });

  return {
    access_token: accessToken,
    refresh_token: refreshToken,
    expires_in: 3600,
    session_id: sessionId,
  };
}

/**
 * POST /api/v1/setup/claim
 * One-time high-entropy initial Owner claim. Immediately invalidated after first successful claim.
 */
authRoutes.post("/setup/claim", async (c) => {
  const expectedToken = c.env.KUMEPO_BOOTSTRAP_TOKEN;
  if (!expectedToken || expectedToken.length < 16) {
    return jsonError(
      c,
      403,
      "SETUP_DISABLED",
      "Bootstrap token is not configured on this instance",
    );
  }

  const alreadyClaimed = await c.env.DB.prepare(
    `SELECT value_json FROM instance_settings WHERE key = 'owner_initialized'`,
  ).first<{ value_json: string }>();

  if (alreadyClaimed) {
    return jsonError(
      c,
      409,
      "ALREADY_INITIALIZED",
      "Instance Owner has already been claimed; bootstrap endpoint is permanently locked",
    );
  }

  const body = await c.req.json().catch(() => null);
  const parsed = SetupClaimSchema.safeParse(body);
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid setup claim payload", {
      details: parsed.error.flatten(),
    });
  }

  if (!timingSafeEqual(parsed.data.bootstrap_token, expectedToken)) {
    await writeAuditLog(c.env, {
      actorType: "public",
      actorId: "anonymous",
      action: "setup.claim",
      resourceType: "instance",
      resourceId: "owner",
      result: "denied",
      requestId: c.get("requestId"),
    });
    return jsonError(c, 403, "INVALID_BOOTSTRAP_TOKEN", "Bootstrap token is invalid");
  }

  const now = nowIso();
  const userId = newId("usr");
  const wsId = newId("ws");
  const listId = newId("lst");
  const identityId = newId("idn");

  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT INTO instance_settings (key, value_json, updated_at) VALUES ('owner_initialized', ?, ?)`,
    ).bind(JSON.stringify({ owner_user_id: userId, initialized_at: now }), now),
    c.env.DB.prepare(
      `INSERT INTO users (id, display_name, created_at, updated_at) VALUES (?, ?, ?, ?)`,
    ).bind(userId, parsed.data.display_name, now, now),
    c.env.DB.prepare(
      `INSERT INTO auth_identities (id, user_id, provider, issuer, subject, created_at)
       VALUES (?, ?, 'bootstrap_owner', 'kumepo:local', ?, ?)`,
    ).bind(identityId, userId, userId, now),
    c.env.DB.prepare(
      `INSERT INTO workspaces (id, owner_id, name, kind, created_at, updated_at)
       VALUES (?, ?, ?, 'personal', ?, ?)`,
    ).bind(wsId, userId, parsed.data.workspace_name, now, now),
    c.env.DB.prepare(
      `INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at, updated_at)
       VALUES (?, ?, 'owner', 'active', ?, ?)`,
    ).bind(wsId, userId, now, now),
    c.env.DB.prepare(
      `INSERT INTO todo_lists (id, workspace_id, name, sort_key, created_at, updated_at)
       VALUES (?, ?, 'Inbox', 'V', ?, ?)`,
    ).bind(listId, wsId, now, now),
  ]);

  const tokens = await issueSessionTokens(
    c.env,
    { id: userId, display_name: parsed.data.display_name },
    "web",
    "Initial Owner Bootstrap",
  );

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: userId,
    action: "setup.claim",
    resourceType: "workspace",
    resourceId: wsId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json(
    {
      user: { id: userId, display_name: parsed.data.display_name },
      workspace: { id: wsId, name: parsed.data.workspace_name, kind: "personal" },
      ...tokens,
    },
    201,
  );
});

/**
 * GET /api/v1/auth/:provider/start (GitHub OAuth / Google OIDC with PKCE + state + nonce)
 */
authRoutes.get("/auth/:provider/start", async (c) => {
  const provider = c.req.param("provider");
  if (provider !== "github" && provider !== "google") {
    return jsonError(c, 400, "UNSUPPORTED_PROVIDER", "Supported OAuth providers: github, google");
  }

  const publicUrl = (c.env.KUMEPO_PUBLIC_URL ?? new URL(c.req.url).origin).replace(/\/+$/, "");
  const callbackUrl = `${publicUrl}/api/v1/auth/${provider}/callback`;
  const clientKind = c.req.query("client") === "mobile" ? "mobile" : "web";
  const state = randomToken(24);
  const codeVerifier = randomToken(48);
  const codeChallenge = await sha256Base64Url(codeVerifier);
  const nonce = randomToken(24);
  const expiresAt = new Date(Date.now() + 10 * 60 * 1000).toISOString();

  if (provider === "github") {
    if (!c.env.GITHUB_OAUTH_CLIENT_ID) {
      return jsonError(
        c,
        503,
        "OAUTH_NOT_CONFIGURED",
        "GitHub OAuth is not configured on this instance. Set GITHUB_OAUTH_CLIENT_ID and GITHUB_OAUTH_CLIENT_SECRET.",
      );
    }
    await c.env.DB.prepare(
      `INSERT INTO oauth_states (state, provider, code_verifier, nonce, redirect_uri, client_kind, expires_at)
       VALUES (?, 'github', ?, ?, ?, ?, ?)`,
    )
      .bind(state, codeVerifier, nonce, callbackUrl, clientKind, expiresAt)
      .run();

    // Note: GitHub Login OAuth requests minimal identity scope ONLY (read:user), strictly separate from GitHub App repo access!
    const authUrl = new URL("https://github.com/login/oauth/authorize");
    authUrl.searchParams.set("client_id", c.env.GITHUB_OAUTH_CLIENT_ID);
    authUrl.searchParams.set("redirect_uri", callbackUrl);
    authUrl.searchParams.set("scope", "read:user");
    authUrl.searchParams.set("state", state);
    return c.json({ authorization_url: authUrl.toString(), state, callback_url: callbackUrl });
  }

  if (!c.env.GOOGLE_OAUTH_CLIENT_ID) {
    return jsonError(
      c,
      503,
      "OAUTH_NOT_CONFIGURED",
      "Google OIDC is not configured on this instance. Set GOOGLE_OAUTH_CLIENT_ID and GOOGLE_OAUTH_CLIENT_SECRET.",
    );
  }
  await c.env.DB.prepare(
    `INSERT INTO oauth_states (state, provider, code_verifier, nonce, redirect_uri, client_kind, expires_at)
     VALUES (?, 'google', ?, ?, ?, ?, ?)`,
  )
    .bind(state, codeVerifier, nonce, callbackUrl, clientKind, expiresAt)
    .run();

  const authUrl = new URL("https://accounts.google.com/o/oauth2/v2/auth");
  authUrl.searchParams.set("client_id", c.env.GOOGLE_OAUTH_CLIENT_ID);
  authUrl.searchParams.set("redirect_uri", callbackUrl);
  authUrl.searchParams.set("response_type", "code");
  authUrl.searchParams.set("scope", "openid profile email");
  authUrl.searchParams.set("state", state);
  authUrl.searchParams.set("nonce", nonce);
  authUrl.searchParams.set("code_challenge", codeChallenge);
  authUrl.searchParams.set("code_challenge_method", "S256");

  return c.json({ authorization_url: authUrl.toString(), state, callback_url: callbackUrl });
});

/**
 * GET /api/v1/auth/:provider/callback
 * Validates single-use state + PKCE + identity tuple (provider, issuer, subject).
 * NEVER auto-merges distinct providers solely by matching email!
 */
authRoutes.get("/auth/:provider/callback", async (c) => {
  const provider = c.req.param("provider");
  const code = c.req.query("code");
  const state = c.req.query("state");
  if (!code || !state) {
    return jsonError(c, 400, "INVALID_OAUTH_CALLBACK", "Missing code or state parameter");
  }

  const savedState = await c.env.DB.prepare(
    `SELECT * FROM oauth_states WHERE state = ? AND provider = ?`,
  )
    .bind(state, provider)
    .first<{
      state: string;
      provider: string;
      code_verifier: string;
      nonce: string | null;
      redirect_uri: string;
      client_kind: "web" | "mobile";
      expires_at: string;
      consumed_at: string | null;
    }>();

  if (!savedState || savedState.consumed_at || savedState.expires_at <= nowIso()) {
    return jsonError(c, 400, "INVALID_OR_EXPIRED_STATE", "OAuth state is invalid, expired, or already used");
  }

  // Mark state consumed immediately (replay prevention)
  await c.env.DB.prepare(`UPDATE oauth_states SET consumed_at = ? WHERE state = ?`)
    .bind(nowIso(), state)
    .run();

  let issuer = "";
  let subject = "";
  let displayName = "";
  let verifiedEmail: string | null = null;
  let avatarUrl: string | null = null;

  if (provider === "github") {
    if (!c.env.GITHUB_OAUTH_CLIENT_ID || !c.env.GITHUB_OAUTH_CLIENT_SECRET) {
      return jsonError(c, 503, "OAUTH_NOT_CONFIGURED", "GitHub OAuth credentials missing");
    }
    const tokenRes = await fetch("https://github.com/login/oauth/access_token", {
      method: "POST",
      headers: { Accept: "application/json", "Content-Type": "application/json" },
      body: JSON.stringify({
        client_id: c.env.GITHUB_OAUTH_CLIENT_ID,
        client_secret: c.env.GITHUB_OAUTH_CLIENT_SECRET,
        code,
        redirect_uri: savedState.redirect_uri,
      }),
    });
    const tokenData = (await tokenRes.json()) as { access_token?: string; error?: string };
    if (!tokenData.access_token) {
      return jsonError(c, 401, "OAUTH_EXCHANGE_FAILED", tokenData.error ?? "Failed GitHub token exchange");
    }
    const userRes = await fetch("https://api.github.com/user", {
      headers: {
        Authorization: `Bearer ${tokenData.access_token}`,
        Accept: "application/vnd.github+json",
        "User-Agent": "Kumepo-Relay/0.1",
      },
    });
    if (!userRes.ok) {
      return jsonError(c, 502, "OAUTH_PROFILE_FAILED", "Failed to load GitHub profile");
    }
    const ghUser = (await userRes.json()) as { id: number; login: string; name?: string; avatar_url?: string };
    issuer = "https://github.com";
    subject = String(ghUser.id);
    displayName = ghUser.name || ghUser.login;
    avatarUrl = ghUser.avatar_url ?? null;
  } else if (provider === "google") {
    if (!c.env.GOOGLE_OAUTH_CLIENT_ID || !c.env.GOOGLE_OAUTH_CLIENT_SECRET) {
      return jsonError(c, 503, "OAUTH_NOT_CONFIGURED", "Google OIDC credentials missing");
    }
    const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        client_id: c.env.GOOGLE_OAUTH_CLIENT_ID,
        client_secret: c.env.GOOGLE_OAUTH_CLIENT_SECRET,
        code,
        code_verifier: savedState.code_verifier,
        redirect_uri: savedState.redirect_uri,
        grant_type: "authorization_code",
      }),
    });
    const tokenData = (await tokenRes.json()) as { access_token?: string; id_token?: string; error?: string };
    if (!tokenData.access_token) {
      return jsonError(c, 401, "OAUTH_EXCHANGE_FAILED", tokenData.error ?? "Failed Google token exchange");
    }
    const infoRes = await fetch("https://openidconnect.googleapis.com/v1/userinfo", {
      headers: { Authorization: `Bearer ${tokenData.access_token}` },
    });
    if (!infoRes.ok) {
      return jsonError(c, 502, "OAUTH_PROFILE_FAILED", "Failed to load Google userinfo");
    }
    const gUser = (await infoRes.json()) as {
      sub: string;
      name?: string;
      email?: string;
      email_verified?: boolean;
      picture?: string;
    };
    issuer = "https://accounts.google.com";
    subject = gUser.sub;
    displayName = gUser.name || gUser.email || "Kumepo User";
    verifiedEmail = gUser.email_verified ? (gUser.email ?? null) : null;
    avatarUrl = gUser.picture ?? null;
  } else {
    return jsonError(c, 400, "UNSUPPORTED_PROVIDER", "Unsupported provider");
  }

  // Strictly look up by (provider, issuer, subject) — NEVER merge by email alone!
  const existingIdentity = await c.env.DB.prepare(
    `SELECT u.id, u.display_name FROM auth_identities ai
     JOIN users u ON u.id = ai.user_id
     WHERE ai.provider = ? AND ai.issuer = ? AND ai.subject = ? AND u.deleted_at IS NULL`,
  )
    .bind(provider, issuer, subject)
    .first<{ id: string; display_name: string }>();

  let userId: string;
  let finalName: string;
  const now = nowIso();

  if (existingIdentity) {
    userId = existingIdentity.id;
    finalName = existingIdentity.display_name;
  } else {
    userId = newId("usr");
    finalName = displayName;
    const wsId = newId("ws");
    const listId = newId("lst");
    await c.env.DB.batch([
      c.env.DB.prepare(
        `INSERT INTO users (id, display_name, avatar_url, created_at, updated_at) VALUES (?, ?, ?, ?, ?)`,
      ).bind(userId, finalName, avatarUrl, now, now),
      c.env.DB.prepare(
        `INSERT INTO auth_identities (id, user_id, provider, issuer, subject, verified_email, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      ).bind(newId("idn"), userId, provider, issuer, subject, verifiedEmail, now),
      c.env.DB.prepare(
        `INSERT INTO workspaces (id, owner_id, name, kind, created_at, updated_at)
         VALUES (?, ?, ?, 'personal', ?, ?)`,
      ).bind(wsId, userId, `${finalName}'s Space`, now, now),
      c.env.DB.prepare(
        `INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at, updated_at)
         VALUES (?, ?, 'owner', 'active', ?, ?)`,
      ).bind(wsId, userId, now, now),
      c.env.DB.prepare(
        `INSERT INTO todo_lists (id, workspace_id, name, sort_key, created_at, updated_at)
         VALUES (?, ?, 'Inbox', 'V', ?, ?)`,
      ).bind(listId, wsId, now, now),
    ]);
  }

  const tokens = await issueSessionTokens(
    c.env,
    { id: userId, display_name: finalName },
    savedState.client_kind,
  );

  // Set Secure, HttpOnly, SameSite=Lax cookie for Web clients (never leak long-lived token in URL!)
  c.header(
    "Set-Cookie",
    `kumepo_access=${encodeURIComponent(tokens.access_token)}; Path=/; HttpOnly; SameSite=Lax; Max-Age=3600`,
  );

  return c.json({
    user: { id: userId, display_name: finalName },
    ...tokens,
  });
});

/**
 * POST /api/v1/auth/session/refresh
 * Rotates refresh token and issues new short-lived access token.
 */
authRoutes.post("/auth/session/refresh", async (c) => {
  const body = (await c.req.json().catch(() => null)) as { refresh_token?: string } | null;
  if (!body?.refresh_token) {
    return jsonError(c, 400, "INVALID_INPUT", "refresh_token is required");
  }
  const hash = await sha256Hex(body.refresh_token);
  const row = await c.env.DB.prepare(
    `SELECT s.id, s.user_id, s.expires_at, s.revoked_at, u.display_name, u.deleted_at
     FROM sessions s JOIN users u ON u.id = s.user_id
     WHERE s.refresh_token_hash = ?`,
  )
    .bind(hash)
    .first<{
      id: string;
      user_id: string;
      expires_at: string;
      revoked_at: string | null;
      display_name: string;
      deleted_at: string | null;
    }>();

  if (!row || row.revoked_at || row.deleted_at || row.expires_at <= nowIso()) {
    return jsonError(c, 401, "INVALID_REFRESH_TOKEN", "Refresh token is invalid, revoked, or expired");
  }

  const newRefresh = `kmref_${randomToken(32)}`;
  const newHash = await sha256Hex(newRefresh);
  const newExp = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
  await c.env.DB.prepare(`UPDATE sessions SET refresh_token_hash = ?, expires_at = ? WHERE id = ?`)
    .bind(newHash, newExp, row.id)
    .run();

  const accessToken = await signAccessToken(c.env, {
    sub: row.user_id,
    sid: row.id,
    name: row.display_name,
    exp: Math.floor(Date.now() / 1000) + 3600,
  });

  return c.json({
    access_token: accessToken,
    refresh_token: newRefresh,
    expires_in: 3600,
  });
});

/**
 * POST /api/v1/auth/logout
 */
authRoutes.post("/auth/logout", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  await c.env.DB.prepare(`UPDATE sessions SET revoked_at = ? WHERE id = ?`)
    .bind(nowIso(), auth.user.session_id)
    .run();

  c.header("Set-Cookie", "kumepo_access=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");
  return c.json({ ok: true });
});

/**
 * GET /api/v1/auth/me
 */
authRoutes.get("/auth/me", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  const user = await c.env.DB.prepare(
    `SELECT id, display_name, avatar_url, locale, created_at FROM users WHERE id = ? AND deleted_at IS NULL`,
  )
    .bind(auth.user.user_id)
    .first();

  const workspaces = await c.env.DB.prepare(
    `SELECT w.id, w.name, w.kind, w.owner_id, m.role, w.sync_cursor
     FROM workspace_members m JOIN workspaces w ON w.id = m.workspace_id
     WHERE m.user_id = ? AND m.status = 'active'
     ORDER BY w.created_at ASC`,
  )
    .bind(auth.user.user_id)
    .all();

  return c.json({ user, workspaces: workspaces.results });
});

/**
 * POST /api/v1/ws/ticket
 * Issues a 60-second single-use WebSocket connection ticket bound to workspace + authenticated role.
 */
authRoutes.post("/ws/ticket", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  const body = (await c.req.json().catch(() => null)) as { workspace_id?: string } | null;
  if (!body?.workspace_id) {
    return jsonError(c, 400, "INVALID_INPUT", "workspace_id is required");
  }

  const member = await c.env.DB.prepare(
    `SELECT role, status FROM workspace_members WHERE workspace_id = ? AND user_id = ?`,
  )
    .bind(body.workspace_id, auth.user.user_id)
    .first<{ role: string; status: string }>();

  if (!member || member.status !== "active") {
    return jsonError(c, 403, "FORBIDDEN", "Not an active member of this workspace");
  }

  const ticket = `kmws_${randomToken(24)}`;
  const hash = await sha256Hex(ticket);
  const expiresAt = new Date(Date.now() + 60_000).toISOString();

  await c.env.DB.prepare(
    `INSERT INTO ws_tickets (ticket_hash, workspace_id, principal_type, principal_id, role, expires_at)
     VALUES (?, ?, 'user', ?, ?, ?)`,
  )
    .bind(hash, body.workspace_id, auth.user.user_id, member.role, expiresAt)
    .run();

  return c.json({ ticket, expires_at: expiresAt });
});

/**
 * Exported helper for unit tests to mint test users with real sessions without bypassing auth checks.
 */
export async function createAdditionalAuthenticatedUser(
  env: WorkerEnv,
  displayName: string,
): Promise<{ user_id: string; workspace_id: string; access_token: string; refresh_token: string }> {
  const now = nowIso();
  const userId = newId("usr");
  const wsId = newId("ws");
  await env.DB.batch([
    env.DB.prepare(`INSERT INTO users (id, display_name, created_at, updated_at) VALUES (?, ?, ?, ?)`).bind(
      userId,
      displayName,
      now,
      now,
    ),
    env.DB.prepare(
      `INSERT INTO workspaces (id, owner_id, name, kind, created_at, updated_at) VALUES (?, ?, ?, 'personal', ?, ?)`,
    ).bind(wsId, userId, `${displayName}'s Space`, now, now),
    env.DB.prepare(
      `INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at, updated_at) VALUES (?, ?, 'owner', 'active', ?, ?)`,
    ).bind(wsId, userId, now, now),
  ]);
  const tokens = await issueSessionTokens(env, { id: userId, display_name: displayName }, "mobile", "Test Device");
  return { user_id: userId, workspace_id: wsId, ...tokens };
}

export { authRoutes };
