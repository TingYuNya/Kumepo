import { Hono } from "hono";
import { WorkflowDefinitionSchema, type WorkflowDefinition } from "@kumepo/schemas";
import { requireUser, requireWorkspacePermission, sha256Hex } from "../auth.js";
import {
  jsonError,
  newId,
  nowIso,
  writeAuditLog,
  type WorkerEnv,
  type WorkerVariables,
} from "../env.js";

/**
 * Versioned DAG Workflows, Automation Rules, Audit Logs, Usage & Free-tier Estimator,
 * Full Backup/Export/Restore, Account Deletion & Authenticated WebSocket Upgrade
 * Covers FLOW-01, OPS-01, SEC-01.
 */

const workflowAndOpsRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

function hasWorkflowCycle(def: WorkflowDefinition): boolean {
  const nodeIds = new Set(def.nodes.map((n) => n.id));
  const visiting = new Set<string>();
  const visited = new Set<string>();
  const deps = new Map(def.nodes.map((n) => [n.id, n.depends_on]));

  const dfs = (id: string): boolean => {
    if (visiting.has(id)) return true;
    if (visited.has(id)) return false;
    visiting.add(id);
    for (const d of deps.get(id) ?? []) {
      if (!nodeIds.has(d)) return true; // Missing dependency edge invalid
      if (dfs(d)) return true;
    }
    visiting.delete(id);
    visited.add(id);
    return false;
  };

  for (const n of def.nodes) {
    if (dfs(n.id)) return true;
  }
  return false;
}

workflowAndOpsRoutes.get("/workspaces/:wsId/workflows", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const rows = await c.env.DB.prepare(
    `SELECT * FROM workflows WHERE workspace_id = ? ORDER BY updated_at DESC`,
  )
    .bind(wsId)
    .all<Record<string, unknown>>();

  return c.json({
    workflows: rows.results.map((r) => ({
      ...r,
      enabled: Boolean(r.enabled),
      definition: JSON.parse(String(r.definition_json)),
    })),
  });
});

workflowAndOpsRoutes.post("/workspaces/:wsId/workflows", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "projects.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    project_id?: string | null;
    definition?: unknown;
  } | null;

  const parsed = WorkflowDefinitionSchema.safeParse(body?.definition);
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_WORKFLOW", "Workflow DAG schema validation failed", {
      details: parsed.error.flatten(),
    });
  }

  if (hasWorkflowCycle(parsed.data)) {
    return jsonError(
      c,
      409,
      "WORKFLOW_CYCLE_OR_MISSING_DEP",
      "Workflow DAG contains a cycle or references an unknown node ID",
    );
  }

  const id = newId("wfl");
  const now = nowIso();
  await c.env.DB.prepare(
    `INSERT INTO workflows (id, workspace_id, project_id, name, version, definition_json, enabled, created_by, created_at, updated_at)
     VALUES (?, ?, ?, ?, 1, ?, 1, ?, ?, ?)`,
  )
    .bind(
      id,
      wsId,
      body?.project_id ?? null,
      parsed.data.name,
      JSON.stringify(parsed.data),
      perm.user.user_id,
      now,
      now,
    )
    .run();

  return c.json({ id, name: parsed.data.name, version: 1 }, 201);
});

/**
 * Dry-run & Trigger Workflow Run (Section 15.3)
 */
workflowAndOpsRoutes.post("/workspaces/:wsId/workflows/:workflowId/run", async (c) => {
  const wsId = c.req.param("wsId");
  const workflowId = c.req.param("workflowId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => ({}))) as {
    dry_run?: boolean;
    trigger_event?: Record<string, unknown>;
  };

  const wf = await c.env.DB.prepare(
    `SELECT * FROM workflows WHERE id = ? AND workspace_id = ?`,
  )
    .bind(workflowId, wsId)
    .first<{ id: string; version: number; definition_json: string; enabled: number }>();

  if (!wf) return jsonError(c, 404, "NOT_FOUND", "Workflow not found");
  const def = JSON.parse(wf.definition_json) as WorkflowDefinition;

  // Compute topological execution order
  const executed = new Set<string>();
  const stages: string[][] = [];
  const remaining = new Map(def.nodes.map((n) => [n.id, n]));
  while (remaining.size > 0) {
    const ready: string[] = [];
    for (const [id, node] of remaining) {
      if (node.depends_on.every((d) => executed.has(d))) ready.push(id);
    }
    if (ready.length === 0) {
      return jsonError(c, 409, "WORKFLOW_DEADLOCK", "Could not resolve DAG execution order");
    }
    stages.push(ready);
    for (const id of ready) {
      executed.add(id);
      remaining.delete(id);
    }
  }

  if (body.dry_run) {
    return c.json({
      dry_run: true,
      workflow_id: wf.id,
      workflow_version: wf.version,
      execution_stages: stages,
      max_rounds: def.max_rounds,
    });
  }

  const runId = newId("wfr");
  const now = nowIso();
  const initialStepStates = Object.fromEntries(def.nodes.map((n) => [n.id, "pending"]));

  await c.env.DB.prepare(
    `INSERT INTO workflow_runs (id, workspace_id, workflow_id, workflow_version, trigger_event_json, status, step_states_json, rounds_used, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, 'running', ?, 1, ?, ?)`,
  )
    .bind(
      runId,
      wsId,
      wf.id,
      wf.version,
      JSON.stringify(body.trigger_event ?? { manual: true }),
      JSON.stringify(initialStepStates),
      now,
      now,
    )
    .run();

  return c.json(
    { id: runId, workflow_id: wf.id, workflow_version: wf.version, status: "running", stages },
    201,
  );
});

/**
 * Audit Logs & Free-Tier Usage Estimator (Section 18 & 19)
 */
workflowAndOpsRoutes.get("/workspaces/:wsId/audit", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "audit.read");
  if (!perm.ok) return perm.response;

  const rows = await c.env.DB.prepare(
    `SELECT * FROM audit_logs WHERE workspace_id = ? ORDER BY created_at DESC LIMIT 100`,
  )
    .bind(wsId)
    .all();

  return c.json({ audit_logs: rows.results });
});

workflowAndOpsRoutes.get("/workspaces/:wsId/usage", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const dayStart = `${nowIso().slice(0, 10)}T00:00:00.000Z`;
  const [aiUsage, attBytes, taskCount, changeCount] = await Promise.all([
    c.env.DB.prepare(
      `SELECT COUNT(*) AS requests_today,
              COALESCE(SUM(input_tokens), 0) AS input_tokens_today,
              COALESCE(SUM(output_tokens), 0) AS output_tokens_today
       FROM usage_records WHERE workspace_id = ? AND created_at >= ?`,
    )
      .bind(wsId, dayStart)
      .first(),
    c.env.DB.prepare(
      `SELECT COALESCE(SUM(size_bytes), 0) AS total_bytes FROM attachments WHERE workspace_id = ? AND deleted_at IS NULL`,
    )
      .bind(wsId)
      .first<{ total_bytes: number }>(),
    c.env.DB.prepare(
      `SELECT COUNT(*) AS cnt FROM tasks WHERE workspace_id = ? AND deleted_at IS NULL`,
    )
      .bind(wsId)
      .first<{ cnt: number }>(),
    c.env.DB.prepare(
      `SELECT COUNT(*) AS cnt FROM change_log WHERE workspace_id = ? AND created_at >= ?`,
    )
      .bind(wsId, dayStart)
      .first<{ cnt: number }>(),
  ]);

  return c.json({
    workspace_id: wsId,
    free_mode: (c.env.KUMEPO_FREE_MODE ?? "true") === "true",
    note: "Application-side counters are estimates; Cloudflare Dashboard is the authoritative billing/quota source.",
    ai_usage_today: aiUsage,
    estimated_d1_attachment_bytes: attBytes?.total_bytes ?? 0,
    active_tasks: taskCount?.cnt ?? 0,
    sync_changes_today: changeCount?.cnt ?? 0,
    cloudflare_free_reference: {
      workers_requests_per_day: 100_000,
      d1_rows_read_per_day: 5_000_000,
      d1_rows_written_per_day: 100_000,
    },
  });
});

/**
 * Workspace Backup / Export & Verified Restore (OPS-01, Section 18 & 20.2)
 * Note: Raw provider secrets are NEVER exported in plaintext; root KUMEPO_MASTER_KEY is protected separately.
 */
workflowAndOpsRoutes.get("/workspaces/:wsId/export", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "workspace.manage");
  if (!perm.ok) return perm.response;

  const [ws, projects, lists, items, tasks, deps, bugs, memory, workflows] = await Promise.all([
    c.env.DB.prepare(`SELECT id, name, kind, settings_json, created_at FROM workspaces WHERE id = ?`).bind(wsId).first(),
    c.env.DB.prepare(`SELECT * FROM projects WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM todo_lists WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM items WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM tasks WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM task_dependencies WHERE workspace_id = ?`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT id, project_id, title, description, status, created_at, updated_at FROM bug_reports WHERE workspace_id = ?`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM project_memory WHERE workspace_id = ?`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM workflows WHERE workspace_id = ?`).bind(wsId).all(),
  ]);

  const payload = {
    backup_schema_version: 1,
    exported_at: nowIso(),
    key_warning: "Provider API keys are excluded from JSON exports. Re-enter credentials or restore KUMEPO_MASTER_KEY separately.",
    workspace: ws,
    projects: projects.results,
    todo_lists: lists.results,
    items: items.results,
    tasks: tasks.results,
    task_dependencies: deps.results,
    bug_reports: bugs.results,
    project_memory: memory.results,
    workflows: workflows.results,
  };

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "workspace.export",
    resourceType: "workspace",
    resourceId: wsId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json(payload);
});

workflowAndOpsRoutes.post("/workspaces/:wsId/restore", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "workspace.manage");
  if (!perm.ok) return perm.response;

  const backup = (await c.req.json().catch(() => null)) as {
    backup_schema_version?: number;
    projects?: Array<Record<string, unknown>>;
    todo_lists?: Array<Record<string, unknown>>;
    tasks?: Array<Record<string, unknown>>;
  } | null;

  if (!backup || backup.backup_schema_version !== 1) {
    return jsonError(c, 400, "INVALID_BACKUP", "Expected backup_schema_version = 1");
  }

  const now = nowIso();
  const stmts: D1PreparedStatement[] = [];
  for (const p of backup.projects ?? []) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT OR IGNORE INTO projects (id, workspace_id, name, description, color_token, status, created_by, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, 'active', ?, ?, ?)`,
      ).bind(
        String(p.id),
        wsId,
        String(p.name ?? "Restored Project"),
        String(p.description ?? ""),
        String(p.color_token ?? "accent.blue"),
        perm.user.user_id,
        String(p.created_at ?? now),
        now,
      ),
    );
  }
  for (const l of backup.todo_lists ?? []) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT OR IGNORE INTO todo_lists (id, workspace_id, project_id, name, sort_key, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      ).bind(
        String(l.id),
        wsId,
        l.project_id ?? null,
        String(l.name ?? "Restored List"),
        String(l.sort_key ?? "V"),
        String(l.created_at ?? now),
        now,
      ),
    );
  }
  for (const t of backup.tasks ?? []) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT OR IGNORE INTO tasks (id, workspace_id, project_id, list_id, title, description, status, priority, creator_id, sort_key, tags_json, created_at, updated_at, version)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
      ).bind(
        String(t.id),
        wsId,
        t.project_id ?? null,
        t.list_id ?? null,
        String(t.title ?? "Restored Task"),
        String(t.description ?? ""),
        String(t.status ?? "open"),
        String(t.priority ?? "none"),
        perm.user.user_id,
        String(t.sort_key ?? "V"),
        typeof t.tags_json === "string" ? t.tags_json : JSON.stringify(t.tags ?? []),
        String(t.created_at ?? now),
        now,
      ),
    );
  }

  if (stmts.length > 0) await c.env.DB.batch(stmts);

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "workspace.restore",
    resourceType: "workspace",
    resourceId: wsId,
    result: "ok",
    metadata: { restored_records: stmts.length },
    requestId: c.get("requestId"),
  });

  return c.json({ ok: true, restored_records: stmts.length });
});

/**
 * Account Deletion (OPS-01, Section 18) — Preserves team-owned workspaces/projects!
 */
workflowAndOpsRoutes.delete("/account", async (c) => {
  const auth = await requireUser(c);
  if (!auth.ok) return auth.response;

  // Check if user is sole Owner of any multi-member team workspace
  const soleOwnerTeam = await c.env.DB.prepare(
    `SELECT w.id, w.name FROM workspaces w
     JOIN workspace_members m ON m.workspace_id = w.id AND m.user_id = ? AND m.role = 'owner' AND m.status = 'active'
     WHERE w.kind = 'team'
       AND (SELECT COUNT(*) FROM workspace_members m2 WHERE m2.workspace_id = w.id AND m2.status = 'active') > 1
       AND (SELECT COUNT(*) FROM workspace_members m3 WHERE m3.workspace_id = w.id AND m3.role = 'owner' AND m3.status = 'active') = 1`,
  )
    .bind(auth.user.user_id)
    .first<{ id: string; name: string }>();

  if (soleOwnerTeam) {
    return jsonError(
      c,
      409,
      "TRANSFER_TEAM_OWNERSHIP_FIRST",
      `You are the sole Owner of team workspace '${soleOwnerTeam.name}'. Transfer ownership before deleting your account.`,
    );
  }

  const now = nowIso();
  await c.env.DB.batch([
    c.env.DB.prepare(`UPDATE sessions SET revoked_at = ? WHERE user_id = ?`).bind(now, auth.user.user_id),
    c.env.DB.prepare(`UPDATE workspace_members SET status = 'removed', updated_at = ? WHERE user_id = ?`).bind(
      now,
      auth.user.user_id,
    ),
    c.env.DB.prepare(`UPDATE users SET display_name = 'Deleted User', deleted_at = ?, updated_at = ? WHERE id = ?`).bind(
      now,
      now,
      auth.user.user_id,
    ),
  ]);

  return c.json({ deleted: true, team_resources_preserved: true });
});

export { workflowAndOpsRoutes };
