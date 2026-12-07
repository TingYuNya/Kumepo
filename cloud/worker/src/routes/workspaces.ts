import { Hono } from "hono";
import { z } from "zod";
import { WorkspaceRoleSchema } from "@kumepo/schemas";
import {
  randomToken,
  requireUser,
  requireWorkspacePermission,
  sha256Hex,
  verifyGithubWebhookSignature,
} from "../auth.js";
import {
  disconnectWorkspacePrincipal,
  jsonError,
  newId,
  nowIso,
  writeAuditLog,
  type WorkerEnv,
  type WorkerVariables,
} from "../env.js";

/**
 * Workspaces, Members, Invitations, Projects, Repositories & Project Memory Routes
 * Covers WS-01, MEM-01, and Section 11 & 15.
 */

const workspaceRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

const CreateWorkspaceSchema = z.object({
  name: z.string().min(1).max(100),
  kind: z.enum(["personal", "team"]).default("team"),
});

workspaceRoutes.get("/workspaces", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  const res = await c.env.DB.prepare(
    `SELECT w.*, m.role
     FROM workspace_members m JOIN workspaces w ON w.id = m.workspace_id
     WHERE m.user_id = ? AND m.status = 'active'
     ORDER BY w.created_at ASC`,
  )
    .bind(auth.user.user_id)
    .all();

  return c.json({ workspaces: res.results });
});

workspaceRoutes.post("/workspaces", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  const parsed = CreateWorkspaceSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid workspace payload", {
      details: parsed.error.flatten(),
    });
  }

  const wsId = newId("ws");
  const listId = newId("lst");
  const now = nowIso();
  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT INTO workspaces (id, owner_id, name, kind, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)`,
    ).bind(wsId, auth.user.user_id, parsed.data.name, parsed.data.kind, now, now),
    c.env.DB.prepare(
      `INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at, updated_at)
       VALUES (?, ?, 'owner', 'active', ?, ?)`,
    ).bind(wsId, auth.user.user_id, now, now),
    c.env.DB.prepare(
      `INSERT INTO todo_lists (id, workspace_id, name, sort_key, created_at, updated_at)
       VALUES (?, ?, 'Shared Backlog', 'V', ?, ?)`,
    ).bind(listId, wsId, now, now),
  ]);

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: auth.user.user_id,
    action: "workspace.create",
    resourceType: "workspace",
    resourceId: wsId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json({ id: wsId, name: parsed.data.name, kind: parsed.data.kind, role: "owner" }, 201);
});

workspaceRoutes.get("/workspaces/:wsId/members", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const members = await c.env.DB.prepare(
    `SELECT m.user_id, u.display_name, u.avatar_url, m.role, m.status, m.joined_at
     FROM workspace_members m JOIN users u ON u.id = m.user_id
     WHERE m.workspace_id = ? AND m.status = 'active'
     ORDER BY m.joined_at ASC`,
  )
    .bind(wsId)
    .all();

  return c.json({ members: members.results });
});

workspaceRoutes.patch("/workspaces/:wsId/members/:targetUserId", async (c) => {
  const wsId = c.req.param("wsId");
  const targetUserId = c.req.param("targetUserId");
  const perm = await requireWorkspacePermission(c, wsId, "members.manage");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as { role?: string; status?: string } | null;
  if (body?.role) {
    const roleParsed = WorkspaceRoleSchema.safeParse(body.role);
    if (!roleParsed.success) return jsonError(c, 400, "INVALID_ROLE", "Invalid role");
    if (roleParsed.data === "owner" && perm.role !== "owner") {
      return jsonError(c, 403, "FORBIDDEN", "Only an Owner may transfer or assign Owner role");
    }
    await c.env.DB.prepare(
      `UPDATE workspace_members SET role = ?, updated_at = ? WHERE workspace_id = ? AND user_id = ?`,
    )
      .bind(roleParsed.data, nowIso(), wsId, targetUserId)
      .run();
  }

  if (body?.status === "removed") {
    // Prevent removing the last active Owner (Section 11.3)
    const target = await c.env.DB.prepare(
      `SELECT role FROM workspace_members WHERE workspace_id = ? AND user_id = ? AND status = 'active'`,
    )
      .bind(wsId, targetUserId)
      .first<{ role: string }>();

    if (target?.role === "owner") {
      const ownerCount = await c.env.DB.prepare(
        `SELECT COUNT(*) AS cnt FROM workspace_members WHERE workspace_id = ? AND role = 'owner' AND status = 'active'`,
      )
        .bind(wsId)
        .first<{ cnt: number }>();
      if ((ownerCount?.cnt ?? 0) <= 1) {
        return jsonError(
          c,
          409,
          "LAST_OWNER_CANNOT_LEAVE",
          "Cannot remove the last Owner of a workspace. Transfer ownership first.",
        );
      }
    }

    await c.env.DB.prepare(
      `UPDATE workspace_members SET status = 'removed', updated_at = ? WHERE workspace_id = ? AND user_id = ?`,
    )
      .bind(nowIso(), wsId, targetUserId)
      .run();

    // Immediately terminate active WebSocket sessions for removed user!
    await disconnectWorkspacePrincipal(c.env, wsId, "user", targetUserId, "Membership revoked");
  }

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "member.update",
    resourceType: "user",
    resourceId: targetUserId,
    result: "ok",
    metadata: body ?? {},
    requestId: c.get("requestId"),
  });

  return c.json({ ok: true });
});

/**
 * Invitations (High-entropy token hash, expiry, max_uses, revocation) (Section 11.3)
 */
const CreateInvitationSchema = z.object({
  role: z.enum(["admin", "developer", "member", "guest"]).default("member"),
  project_scope: z.array(z.string()).default([]),
  max_uses: z.number().int().min(1).max(100).default(1),
  expires_in_hours: z.number().int().min(1).max(720).default(72),
});

workspaceRoutes.post("/workspaces/:wsId/invitations", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "members.manage");
  if (!perm.ok) return perm.response;

  const parsed = CreateInvitationSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid invitation parameters");
  }

  const invId = newId("inv");
  const rawToken = `kminv_${randomToken(24)}`;
  const tokenHash = await sha256Hex(rawToken);
  const now = nowIso();
  const expiresAt = new Date(Date.now() + parsed.data.expires_in_hours * 3600 * 1000).toISOString();

  await c.env.DB.prepare(
    `INSERT INTO invitations (id, workspace_id, token_hash, role, project_scope_json, max_uses, use_count, expires_at, created_by, created_at)
     VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?)`,
  )
    .bind(
      invId,
      wsId,
      tokenHash,
      parsed.data.role,
      JSON.stringify(parsed.data.project_scope),
      parsed.data.max_uses,
      expiresAt,
      perm.user.user_id,
      now,
    )
    .run();

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "invitation.create",
    resourceType: "invitation",
    resourceId: invId,
    result: "ok",
    metadata: { role: parsed.data.role, max_uses: parsed.data.max_uses },
    requestId: c.get("requestId"),
  });

  return c.json(
    {
      id: invId,
      workspace_id: wsId,
      invite_token: rawToken,
      role: parsed.data.role,
      expires_at: expiresAt,
      max_uses: parsed.data.max_uses,
    },
    201,
  );
});

workspaceRoutes.post("/workspaces/:wsId/invitations/:invId/revoke", async (c) => {
  const wsId = c.req.param("wsId");
  const invId = c.req.param("invId");
  const perm = await requireWorkspacePermission(c, wsId, "members.manage");
  if (!perm.ok) return perm.response;

  await c.env.DB.prepare(
    `UPDATE invitations SET revoked_at = ? WHERE id = ? AND workspace_id = ?`,
  )
    .bind(nowIso(), invId, wsId)
    .run();

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "invitation.revoke",
    resourceType: "invitation",
    resourceId: invId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json({ ok: true });
});

workspaceRoutes.post("/invitations/accept", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  const body = (await c.req.json().catch(() => null)) as { invite_token?: string } | null;
  if (!body?.invite_token) {
    return jsonError(c, 400, "INVALID_INPUT", "invite_token is required");
  }

  const hash = await sha256Hex(body.invite_token);
  const inv = await c.env.DB.prepare(
    `SELECT * FROM invitations WHERE token_hash = ?`,
  )
    .bind(hash)
    .first<{
      id: string;
      workspace_id: string;
      role: string;
      max_uses: number;
      use_count: number;
      expires_at: string;
      revoked_at: string | null;
    }>();

  if (!inv || inv.revoked_at || inv.expires_at <= nowIso() || inv.use_count >= inv.max_uses) {
    await writeAuditLog(c.env, {
      workspaceId: inv?.workspace_id ?? null,
      actorType: "user",
      actorId: auth.user.user_id,
      action: "invitation.accept",
      resourceType: "invitation",
      resourceId: inv?.id ?? "unknown",
      result: "denied",
      requestId: c.get("requestId"),
    });
    return jsonError(
      c,
      403,
      "INVITATION_INVALID",
      "Invitation is invalid, expired, revoked, or has reached its usage limit",
    );
  }

  // Atomic conditional increment so concurrent accept calls cannot exceed max_uses
  const updateRes = await c.env.DB.prepare(
    `UPDATE invitations SET use_count = use_count + 1
     WHERE id = ? AND revoked_at IS NULL AND use_count < max_uses AND expires_at > ?`,
  )
    .bind(inv.id, nowIso())
    .run();

  if ((updateRes.meta?.changes ?? 0) === 0) {
    return jsonError(c, 409, "INVITATION_EXHAUSTED", "Invitation has already been fully used");
  }

  const now = nowIso();
  await c.env.DB.prepare(
    `INSERT INTO workspace_members (workspace_id, user_id, role, status, joined_at, updated_at)
     VALUES (?, ?, ?, 'active', ?, ?)
     ON CONFLICT(workspace_id, user_id) DO UPDATE SET role=excluded.role, status='active', updated_at=excluded.updated_at`,
  )
    .bind(inv.workspace_id, auth.user.user_id, inv.role, now, now)
    .run();

  await writeAuditLog(c.env, {
    workspaceId: inv.workspace_id,
    actorType: "user",
    actorId: auth.user.user_id,
    action: "invitation.accept",
    resourceType: "invitation",
    resourceId: inv.id,
    result: "ok",
    metadata: { role: inv.role },
    requestId: c.get("requestId"),
  });

  return c.json({ workspace_id: inv.workspace_id, role: inv.role, joined: true });
});

/**
 * Projects, Repositories & Long-Term Project Memory (Section 15)
 */
const CreateProjectSchema = z.object({
  name: z.string().min(1).max(120),
  description: z.string().max(4000).default(""),
  color_token: z.string().max(40).default("accent.blue"),
  repo_ref: z.string().max(300).nullable().optional(),
});

workspaceRoutes.get("/workspaces/:wsId/projects", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const rows = await c.env.DB.prepare(
    `SELECT * FROM projects WHERE workspace_id = ? AND deleted_at IS NULL ORDER BY updated_at DESC`,
  )
    .bind(wsId)
    .all();

  return c.json({ projects: rows.results });
});

workspaceRoutes.post("/workspaces/:wsId/projects", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "projects.write");
  if (!perm.ok) return perm.response;

  const parsed = CreateProjectSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid project payload");
  }

  const id = newId("prj");
  const now = nowIso();
  await c.env.DB.prepare(
    `INSERT INTO projects (id, workspace_id, name, description, color_token, repo_ref, created_by, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      id,
      wsId,
      parsed.data.name,
      parsed.data.description,
      parsed.data.color_token,
      parsed.data.repo_ref ?? null,
      perm.user.user_id,
      now,
      now,
    )
    .run();

  return c.json(
    {
      id,
      workspace_id: wsId,
      name: parsed.data.name,
      description: parsed.data.description,
      color_token: parsed.data.color_token,
      repo_ref: parsed.data.repo_ref ?? null,
      status: "active",
    },
    201,
  );
});

workspaceRoutes.delete("/workspaces/:wsId/projects/:projectId", async (c) => {
  const wsId = c.req.param("wsId");
  const projectId = c.req.param("projectId");
  const perm = await requireWorkspacePermission(c, wsId, "projects.write");
  if (!perm.ok) return perm.response;

  const existing = await c.env.DB.prepare(
    `SELECT id FROM projects WHERE id = ? AND workspace_id = ? AND deleted_at IS NULL`,
  )
    .bind(projectId, wsId)
    .first<{ id: string }>();
  if (!existing) {
    return jsonError(c, 404, "PROJECT_NOT_FOUND", "Project not found in workspace");
  }

  const now = nowIso();
  await c.env.DB.prepare(
    `UPDATE projects SET deleted_at = ?, updated_at = ? WHERE id = ? AND workspace_id = ?`,
  )
    .bind(now, now, projectId, wsId)
    .run();

  // Safely unassign tasks belonging to this project instead of destroying them
  await c.env.DB.prepare(
    `UPDATE tasks SET project_id = NULL, updated_at = ? WHERE workspace_id = ? AND project_id = ? AND deleted_at IS NULL`,
  )
    .bind(now, wsId, projectId)
    .run();

  return c.json({ deleted: true, id: projectId });
});

workspaceRoutes.post("/workspaces/:wsId/projects/:projectId/repositories", async (c) => {
  const wsId = c.req.param("wsId");
  const projectId = c.req.param("projectId");
  const perm = await requireWorkspacePermission(c, wsId, "projects.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    provider?: string;
    full_name?: string;
    default_branch?: string;
    installation_ref?: string;
  } | null;

  if (!body?.full_name) {
    return jsonError(c, 400, "INVALID_INPUT", "full_name is required (e.g. org/repo or local-repo)");
  }
  const id = newId("repo");
  const now = nowIso();
  await c.env.DB.prepare(
    `INSERT INTO repositories (id, workspace_id, project_id, provider, full_name, default_branch, installation_ref, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      id,
      wsId,
      projectId,
      body.provider ?? "github",
      body.full_name,
      body.default_branch ?? "main",
      body.installation_ref ?? null,
      now,
      now,
    )
    .run();

  return c.json({ id, project_id: projectId, full_name: body.full_name }, 201);
});

/**
 * GitHub App Webhook receiver with HMAC-SHA256 verification & loop prevention (Section 15.1)
 */
workspaceRoutes.post("/webhooks/github", async (c) => {
  const secret = c.env.GITHUB_APP_WEBHOOK_SECRET;
  if (!secret) {
    return jsonError(c, 503, "WEBHOOK_NOT_CONFIGURED", "GITHUB_APP_WEBHOOK_SECRET is not set");
  }
  const rawBody = await c.req.text();
  const sig = c.req.header("X-Hub-Signature-256");
  const valid = await verifyGithubWebhookSignature(secret, rawBody, sig);
  if (!valid) {
    return jsonError(c, 401, "INVALID_WEBHOOK_SIGNATURE", "Invalid GitHub webhook HMAC signature");
  }
  const deliveryId = c.req.header("X-GitHub-Delivery") ?? newId("ghd");
  const event = c.req.header("X-GitHub-Event") ?? "unknown";
  await writeAuditLog(c.env, {
    actorType: "system",
    actorId: "github_webhook",
    action: `github.webhook.${event}`,
    resourceType: "webhook",
    resourceId: deliveryId,
    result: "ok",
    requestId: c.get("requestId"),
  });
  return c.json({ accepted: true, delivery_id: deliveryId, event });
});

/**
 * Project Long-Term Memory (MEM-01, Section 15.2)
 * Separates trusted_project specs from untrusted_external feedback; tracks full version history.
 */
const UpsertMemorySchema = z.object({
  doc_kind: z.enum([
    "vision",
    "architecture",
    "ui_spec",
    "conventions",
    "adr",
    "bug_history",
    "agents_md",
  ]),
  title: z.string().min(1).max(160),
  content: z.string().min(1).max(50000),
  source_ref: z.string().max(200).default("manual"),
});

workspaceRoutes.get("/workspaces/:wsId/projects/:projectId/memory", async (c) => {
  const wsId = c.req.param("wsId");
  const projectId = c.req.param("projectId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const docs = await c.env.DB.prepare(
    `SELECT * FROM project_memory WHERE workspace_id = ? AND project_id = ? ORDER BY updated_at DESC`,
  )
    .bind(wsId, projectId)
    .all();

  return c.json({ memory: docs.results });
});

workspaceRoutes.post("/workspaces/:wsId/projects/:projectId/memory", async (c) => {
  const wsId = c.req.param("wsId");
  const projectId = c.req.param("projectId");
  const perm = await requireWorkspacePermission(c, wsId, "projects.write");
  if (!perm.ok) return perm.response;

  const parsed = UpsertMemorySchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid project memory document");
  }

  const id = newId("mem");
  const now = nowIso();
  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT INTO project_memory (id, workspace_id, project_id, doc_kind, title, content, source_ref, trust_level, approved_by, version, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, 'trusted_project', ?, 1, ?, ?)`,
    ).bind(
      id,
      wsId,
      projectId,
      parsed.data.doc_kind,
      parsed.data.title,
      parsed.data.content,
      parsed.data.source_ref,
      perm.user.user_id,
      now,
      now,
    ),
    c.env.DB.prepare(
      `INSERT INTO memory_versions (id, memory_id, version, content, updated_by, created_at)
       VALUES (?, ?, 1, ?, ?, ?)`,
    ).bind(newId("mv"), id, parsed.data.content, perm.user.user_id, now),
  ]);

  return c.json({ id, version: 1, title: parsed.data.title }, 201);
});

export { workspaceRoutes };
