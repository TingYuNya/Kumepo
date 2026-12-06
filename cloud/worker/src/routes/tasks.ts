import { Hono } from "hono";
import { z } from "zod";
import { createWsEnvelope } from "@kumepo/protocol";
import {
  CaptureIntentKindSchema,
  ItemSourceTypeSchema,
  SyncPushRequestSchema,
  TaskPrioritySchema,
  TaskStatusSchema,
} from "@kumepo/schemas";
import { mergeEntityMutation } from "@kumepo/sync-engine";
import {
  generateSortKeyBetween,
  getNextOccurrenceAfterCompletion,
  wouldCreateDependencyCycle,
} from "@kumepo/task-engine";
import { requireWorkspacePermission } from "../auth.js";
import {
  broadcastToWorkspace,
  jsonError,
  newId,
  nowIso,
  type WorkerEnv,
  type WorkerVariables,
} from "../env.js";

/**
 * Capture Items, Todo Lists, Tasks, Dependencies, Comments & Local-First Sync Routes
 * Covers CAP-01, TODO-01, TODO-02, SYNC-01.
 */

const taskRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

async function appendChangeLog(
  env: WorkerEnv,
  params: {
    workspaceId: string;
    entityType: string;
    entityId: string;
    operation: "create" | "update" | "delete";
    changedFields: string[];
    payload: Record<string, unknown>;
    version: number;
    actorId: string;
  },
): Promise<number> {
  // Atomically advance workspace sync_cursor inside D1
  const ws = await env.DB.prepare(
    `UPDATE workspaces SET sync_cursor = sync_cursor + 1, updated_at = ? WHERE id = ? RETURNING sync_cursor`,
  )
    .bind(nowIso(), params.workspaceId)
    .first<{ sync_cursor: number }>();

  const seq = ws?.sync_cursor ?? 1;
  await env.DB.prepare(
    `INSERT INTO change_log (workspace_id, seq, entity_type, entity_id, operation, changed_fields_json, payload_json, version, actor_id, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      params.workspaceId,
      seq,
      params.entityType,
      params.entityId,
      params.operation,
      JSON.stringify(params.changedFields),
      JSON.stringify(params.payload),
      params.version,
      params.actorId,
      nowIso(),
    )
    .run();

  await broadcastToWorkspace(
    env,
    params.workspaceId,
    createWsEnvelope("sync.changed", params.workspaceId, {
      seq,
      entity_type: params.entityType,
      entity_id: params.entityId,
      operation: params.operation,
    }),
    { targetPrincipalType: "user" },
  );

  return seq;
}

/**
 * Todo Lists
 */
taskRoutes.get("/workspaces/:wsId/lists", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const rows = await c.env.DB.prepare(
    `SELECT * FROM todo_lists WHERE workspace_id = ? AND deleted_at IS NULL ORDER BY sort_key ASC`,
  )
    .bind(wsId)
    .all();

  return c.json({ lists: rows.results });
});

taskRoutes.post("/workspaces/:wsId/lists", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    name?: string;
    project_id?: string | null;
    color_token?: string;
  } | null;
  if (!body?.name?.trim()) return jsonError(c, 400, "INVALID_INPUT", "name is required");

  const id = newId("lst");
  const now = nowIso();
  const sortKey = generateSortKeyBetween(null, null);
  await c.env.DB.prepare(
    `INSERT INTO todo_lists (id, workspace_id, project_id, name, color_token, sort_key, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(id, wsId, body.project_id ?? null, body.name.trim(), body.color_token ?? "brand.primary", sortKey, now, now)
    .run();

  return c.json({ id, workspace_id: wsId, name: body.name.trim(), sort_key: sortKey }, 201);
});

/**
 * Raw Capture Items (Unified Card Source, Section 5.3 & 4.1)
 */
const CreateItemSchema = z.object({
  project_id: z.string().nullable().optional(),
  source_type: ItemSourceTypeSchema.default("text"),
  intent_kind: CaptureIntentKindSchema.default("auto"),
  original_text: z.string().max(50000).default(""),
  machine_transcript: z.string().max(50000).nullable().optional(),
  edited_transcript: z.string().max(50000).nullable().optional(),
  asr_status: z.enum(["recording", "saved", "transcribing", "transcribed", "failed", "canceled"]).nullable().optional(),
  source_url: z.string().url().nullable().optional(),
  attachment_ids: z.array(z.string()).max(16).default([]),
  captured_timezone: z.string().max(64).default("UTC"),
});

taskRoutes.get("/workspaces/:wsId/items", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const status = c.req.query("status");
  const stmt = status
    ? c.env.DB.prepare(
        `SELECT * FROM items WHERE workspace_id = ? AND status = ? AND deleted_at IS NULL ORDER BY created_at DESC LIMIT 100`,
      ).bind(wsId, status)
    : c.env.DB.prepare(
        `SELECT * FROM items WHERE workspace_id = ? AND deleted_at IS NULL ORDER BY created_at DESC LIMIT 100`,
      ).bind(wsId);

  const res = await stmt.all();
  return c.json({ items: res.results });
});

taskRoutes.post("/workspaces/:wsId/items", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const parsed = CreateItemSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid capture item payload", {
      details: parsed.error.flatten(),
    });
  }

  const id = newId("itm");
  const now = nowIso();
  const d = parsed.data;
  await c.env.DB.prepare(
    `INSERT INTO items (id, workspace_id, project_id, source_type, intent_kind, original_text, machine_transcript, edited_transcript, asr_status, source_url, attachment_ids_json, captured_timezone, creator_id, status, version, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'inbox', 1, ?, ?)`,
  )
    .bind(
      id,
      wsId,
      d.project_id ?? null,
      d.source_type,
      d.intent_kind,
      d.original_text,
      d.machine_transcript ?? null,
      d.edited_transcript ?? null,
      d.asr_status ?? null,
      d.source_url ?? null,
      JSON.stringify(d.attachment_ids),
      d.captured_timezone,
      perm.user.user_id,
      now,
      now,
    )
    .run();

  const itemRecord = {
    id,
    workspace_id: wsId,
    project_id: d.project_id ?? null,
    source_type: d.source_type,
    intent_kind: d.intent_kind,
    original_text: d.original_text,
    attachment_ids: d.attachment_ids,
    captured_timezone: d.captured_timezone,
    creator_id: perm.user.user_id,
    status: "inbox",
    version: 1,
    created_at: now,
    updated_at: now,
  };

  await appendChangeLog(c.env, {
    workspaceId: wsId,
    entityType: "item",
    entityId: id,
    operation: "create",
    changedFields: Object.keys(itemRecord),
    payload: itemRecord,
    version: 1,
    actorId: perm.user.user_id,
  });

  return c.json(itemRecord, 201);
});

/**
 * Tasks CRUD (Section 5)
 */
const CreateTaskSchema = z.object({
  id: z.string().min(4).max(128).optional(),
  project_id: z.string().nullable().optional(),
  list_id: z.string().nullable().optional(),
  parent_id: z.string().nullable().optional(),
  source_item_id: z.string().nullable().optional(),
  title: z.string().min(1).max(300),
  description: z.string().max(20000).default(""),
  status: TaskStatusSchema.default("open"),
  priority: TaskPrioritySchema.default("none"),
  assignee_type: z.enum(["unassigned", "human", "agent"]).default("unassigned"),
  assignee_id: z.string().nullable().optional(),
  due_at: z.string().datetime().nullable().optional(),
  start_at: z.string().datetime().nullable().optional(),
  all_day_date: z
    .string()
    .regex(/^\d{4}-\d{2}-\d{2}$/)
    .nullable()
    .optional(),
  timezone: z.string().max(64).default("UTC"),
  estimate_minutes: z.number().int().min(0).max(100000).nullable().optional(),
  sort_key: z.string().max(128).optional(),
  recurrence_rule: z.string().max(500).nullable().optional(),
  tags: z.array(z.string().max(64)).max(32).default([]),
  attachments: z.array(z.string()).max(32).default([]),
  acceptance_criteria: z.array(z.string().max(500)).max(32).default([]),
  auto_complete_on_agent_pass: z.boolean().default(false),
});

function hydrateTaskRow(row: Record<string, unknown>): Record<string, unknown> {
  return {
    ...row,
    reminders: JSON.parse(String(row.reminders_json ?? "[]")),
    tags: JSON.parse(String(row.tags_json ?? "[]")),
    attachments: JSON.parse(String(row.attachments_json ?? "[]")),
    acceptance_criteria: JSON.parse(String(row.acceptance_criteria_json ?? "[]")),
    auto_complete_on_agent_pass: Boolean(row.auto_complete_on_agent_pass),
  };
}

taskRoutes.get("/workspaces/:wsId/tasks", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const projectId = c.req.query("project_id");
  const status = c.req.query("status");
  let sql = `SELECT * FROM tasks WHERE workspace_id = ? AND deleted_at IS NULL`;
  const binds: unknown[] = [wsId];
  if (projectId) {
    sql += ` AND project_id = ?`;
    binds.push(projectId);
  }
  if (status) {
    sql += ` AND status = ?`;
    binds.push(status);
  }
  sql += ` ORDER BY sort_key ASC, created_at DESC LIMIT 250`;

  const res = await c.env.DB.prepare(sql)
    .bind(...binds)
    .all<Record<string, unknown>>();

  return c.json({ tasks: res.results.map(hydrateTaskRow) });
});

taskRoutes.post("/workspaces/:wsId/tasks", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const parsed = CreateTaskSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid task payload", {
      details: parsed.error.flatten(),
    });
  }

  const d = parsed.data;
  const id = d.id ?? newId("tsk");
  const now = nowIso();
  const sortKey = d.sort_key ?? generateSortKeyBetween(null, null);

  await c.env.DB.prepare(
    `INSERT INTO tasks (
      id, workspace_id, project_id, list_id, parent_id, source_item_id,
      title, description, status, priority, assignee_type, assignee_id, creator_id,
      due_at, start_at, all_day_date, timezone, estimate_minutes, sort_key,
      recurrence_rule, tags_json, attachments_json, acceptance_criteria_json,
      auto_complete_on_agent_pass, created_at, updated_at, version
    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
  )
    .bind(
      id,
      wsId,
      d.project_id ?? null,
      d.list_id ?? null,
      d.parent_id ?? null,
      d.source_item_id ?? null,
      d.title,
      d.description,
      d.status,
      d.priority,
      d.assignee_type,
      d.assignee_id ?? null,
      perm.user.user_id,
      d.due_at ?? null,
      d.start_at ?? null,
      d.all_day_date ?? null,
      d.timezone,
      d.estimate_minutes ?? null,
      sortKey,
      d.recurrence_rule ?? null,
      JSON.stringify(d.tags),
      JSON.stringify(d.attachments),
      JSON.stringify(d.acceptance_criteria),
      d.auto_complete_on_agent_pass ? 1 : 0,
      now,
      now,
    )
    .run();

  if (d.source_item_id) {
    await c.env.DB.prepare(
      `INSERT OR IGNORE INTO item_links (id, workspace_id, source_item_id, target_type, target_id, relation, created_at)
       VALUES (?, ?, ?, 'task', ?, 'derived_from', ?)`,
    )
      .bind(newId("lnk"), wsId, d.source_item_id, id, now)
      .run();
  }

  const saved = await c.env.DB.prepare(`SELECT * FROM tasks WHERE id = ?`).bind(id).first<Record<string, unknown>>();
  const hydrated = hydrateTaskRow(saved!);

  await appendChangeLog(c.env, {
    workspaceId: wsId,
    entityType: "task",
    entityId: id,
    operation: "create",
    changedFields: Object.keys(hydrated),
    payload: hydrated,
    version: 1,
    actorId: perm.user.user_id,
  });

  return c.json(hydrated, 201);
});

taskRoutes.patch("/workspaces/:wsId/tasks/:taskId", async (c) => {
  const wsId = c.req.param("wsId");
  const taskId = c.req.param("taskId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const existing = await c.env.DB.prepare(
    `SELECT * FROM tasks WHERE id = ? AND workspace_id = ?`,
  )
    .bind(taskId, wsId)
    .first<Record<string, unknown>>();

  if (!existing || existing.deleted_at) {
    return jsonError(c, 404, "NOT_FOUND", "Task not found");
  }

  const patch = (await c.req.json().catch(() => null)) as Record<string, unknown> | null;
  if (!patch || typeof patch !== "object") {
    return jsonError(c, 400, "INVALID_INPUT", "Expected JSON patch object");
  }

  const now = nowIso();
  const nextVersion = Number(existing.version ?? 1) + 1;
  const nextStatus = typeof patch.status === "string" ? patch.status : String(existing.status);
  const completedAt =
    nextStatus === "done"
      ? (existing.completed_at as string | null) ?? now
      : patch.status !== undefined
        ? null
        : (existing.completed_at as string | null);

  await c.env.DB.prepare(
    `UPDATE tasks SET
      title = ?,
      description = ?,
      status = ?,
      priority = ?,
      project_id = ?,
      list_id = ?,
      assignee_type = ?,
      assignee_id = ?,
      due_at = ?,
      all_day_date = ?,
      sort_key = ?,
      recurrence_rule = ?,
      tags_json = ?,
      acceptance_criteria_json = ?,
      completed_at = ?,
      updated_at = ?,
      version = ?
     WHERE id = ? AND workspace_id = ?`,
  )
    .bind(
      patch.title !== undefined ? String(patch.title) : existing.title,
      patch.description !== undefined ? String(patch.description) : existing.description,
      nextStatus,
      patch.priority !== undefined ? String(patch.priority) : existing.priority,
      patch.project_id !== undefined ? patch.project_id : existing.project_id,
      patch.list_id !== undefined ? patch.list_id : existing.list_id,
      patch.assignee_type !== undefined ? String(patch.assignee_type) : existing.assignee_type,
      patch.assignee_id !== undefined ? patch.assignee_id : existing.assignee_id,
      patch.due_at !== undefined ? patch.due_at : existing.due_at,
      patch.all_day_date !== undefined ? patch.all_day_date : existing.all_day_date,
      patch.sort_key !== undefined ? String(patch.sort_key) : existing.sort_key,
      patch.recurrence_rule !== undefined ? patch.recurrence_rule : existing.recurrence_rule,
      patch.tags !== undefined ? JSON.stringify(patch.tags) : existing.tags_json,
      patch.acceptance_criteria !== undefined
        ? JSON.stringify(patch.acceptance_criteria)
        : existing.acceptance_criteria_json,
      completedAt,
      now,
      nextVersion,
      taskId,
      wsId,
    )
    .run();

  // If a recurring task just transitioned to done, materialize its next unique occurrence (idempotent via UNIQUE(workspace_id, recurrence_occurrence_id))
  let nextRecurrenceTaskId: string | null = null;
  if (nextStatus === "done" && existing.status !== "done" && typeof existing.recurrence_rule === "string" && existing.recurrence_rule) {
    const anchor = String(existing.all_day_date ?? now.slice(0, 10));
    const nextOcc = getNextOccurrenceAfterCompletion({
      seriesId: String(existing.parent_id ?? existing.id),
      rule: existing.recurrence_rule,
      anchorLocalDate: anchor,
      completedLocalDate: anchor,
      timezone: String(existing.timezone ?? "UTC"),
    });
    if (nextOcc) {
      const nextId = newId("tsk");
      const insertNext = await c.env.DB.prepare(
        `INSERT OR IGNORE INTO tasks (
          id, workspace_id, project_id, list_id, parent_id, title, description,
          status, priority, assignee_type, assignee_id, creator_id,
          all_day_date, timezone, sort_key, recurrence_rule, recurrence_occurrence_id,
          tags_json, acceptance_criteria_json, created_at, updated_at, version
        ) VALUES (?, ?, ?, ?, ?, ?, ?, 'open', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
      )
        .bind(
          nextId,
          wsId,
          existing.project_id,
          existing.list_id,
          existing.parent_id ?? existing.id,
          existing.title,
          existing.description,
          existing.priority,
          existing.assignee_type,
          existing.assignee_id,
          existing.creator_id,
          nextOcc.local_date,
          nextOcc.timezone,
          existing.sort_key,
          existing.recurrence_rule,
          nextOcc.occurrence_id,
          existing.tags_json,
          existing.acceptance_criteria_json,
          now,
          now,
        )
        .run();
      if ((insertNext.meta?.changes ?? 0) > 0) {
        nextRecurrenceTaskId = nextId;
      }
    }
  }

  const updated = await c.env.DB.prepare(`SELECT * FROM tasks WHERE id = ?`).bind(taskId).first<Record<string, unknown>>();
  const hydrated = hydrateTaskRow(updated!);

  await appendChangeLog(c.env, {
    workspaceId: wsId,
    entityType: "task",
    entityId: taskId,
    operation: "update",
    changedFields: Object.keys(patch),
    payload: hydrated,
    version: nextVersion,
    actorId: perm.user.user_id,
  });

  return c.json({ ...hydrated, next_recurrence_task_id: nextRecurrenceTaskId });
});

taskRoutes.delete("/workspaces/:wsId/tasks/:taskId", async (c) => {
  const wsId = c.req.param("wsId");
  const taskId = c.req.param("taskId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const existing = await c.env.DB.prepare(
    `SELECT version FROM tasks WHERE id = ? AND workspace_id = ? AND deleted_at IS NULL`,
  )
    .bind(taskId, wsId)
    .first<{ version: number }>();

  if (!existing) return jsonError(c, 404, "NOT_FOUND", "Task not found");

  const now = nowIso();
  const nextVersion = existing.version + 1;
  await c.env.DB.prepare(
    `UPDATE tasks SET deleted_at = ?, updated_at = ?, version = ? WHERE id = ? AND workspace_id = ?`,
  )
    .bind(now, now, nextVersion, taskId, wsId)
    .run();

  await appendChangeLog(c.env, {
    workspaceId: wsId,
    entityType: "task",
    entityId: taskId,
    operation: "delete",
    changedFields: ["deleted_at"],
    payload: { id: taskId, deleted_at: now, version: nextVersion },
    version: nextVersion,
    actorId: perm.user.user_id,
  });

  return c.json({ id: taskId, deleted_at: now, recoverable: true });
});

/**
 * Task Dependencies with Directed Cycle Detection (Section 5.2)
 */
taskRoutes.post("/workspaces/:wsId/dependencies", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    task_id?: string;
    depends_on_task_id?: string;
  } | null;
  if (!body?.task_id || !body?.depends_on_task_id) {
    return jsonError(c, 400, "INVALID_INPUT", "task_id and depends_on_task_id are required");
  }

  const existingEdges = await c.env.DB.prepare(
    `SELECT task_id, depends_on_task_id FROM task_dependencies WHERE workspace_id = ?`,
  )
    .bind(wsId)
    .all<{ task_id: string; depends_on_task_id: string }>();

  if (wouldCreateDependencyCycle(existingEdges.results, body.task_id, body.depends_on_task_id)) {
    return jsonError(
      c,
      409,
      "DEPENDENCY_CYCLE",
      "Adding this dependency would create a circular dependency cycle",
    );
  }

  await c.env.DB.prepare(
    `INSERT OR IGNORE INTO task_dependencies (workspace_id, task_id, depends_on_task_id, created_at)
     VALUES (?, ?, ?, ?)`,
  )
    .bind(wsId, body.task_id, body.depends_on_task_id, nowIso())
    .run();

  return c.json({ ok: true, task_id: body.task_id, depends_on_task_id: body.depends_on_task_id }, 201);
});

/**
 * Comments (Append-only activity & collaboration)
 */
taskRoutes.get("/workspaces/:wsId/comments", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const entityType = c.req.query("entity_type") ?? "task";
  const entityId = c.req.query("entity_id");
  if (!entityId) return jsonError(c, 400, "INVALID_INPUT", "entity_id is required");

  const rows = await c.env.DB.prepare(
    `SELECT * FROM comments WHERE workspace_id = ? AND entity_type = ? AND entity_id = ? ORDER BY created_at ASC`,
  )
    .bind(wsId, entityType, entityId)
    .all();

  return c.json({ comments: rows.results });
});

taskRoutes.post("/workspaces/:wsId/comments", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    entity_type?: string;
    entity_id?: string;
    body?: string;
    visibility?: "internal" | "public_reply";
  } | null;
  if (!body?.entity_type || !body?.entity_id || !body?.body?.trim()) {
    return jsonError(c, 400, "INVALID_INPUT", "entity_type, entity_id, and body are required");
  }

  const id = newId("cmt");
  const now = nowIso();
  await c.env.DB.prepare(
    `INSERT INTO comments (id, workspace_id, entity_type, entity_id, author_type, author_id, body, visibility, created_at)
     VALUES (?, ?, ?, ?, 'human', ?, ?, ?, ?)`,
  )
    .bind(
      id,
      wsId,
      body.entity_type,
      body.entity_id,
      perm.user.user_id,
      body.body.trim(),
      body.visibility ?? "internal",
      now,
    )
    .run();

  return c.json({ id, created_at: now }, 201);
});

/**
 * Local-First Sync Push / Pull / Snapshot (SYNC-01, Section 13.3)
 */
taskRoutes.post("/sync/push", async (c) => {
  const parsed = SyncPushRequestSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid sync push payload", {
      details: parsed.error.flatten(),
    });
  }

  const { workspace_id: wsId, client_id: clientId, mutations } = parsed.data;
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const results: Array<{
    mutation_id: string;
    outcome: "applied" | "merged" | "duplicate" | "conflict";
    version: number;
    conflicts?: unknown[];
    server_record?: Record<string, unknown>;
  }> = [];

  for (const mut of mutations) {
    // 1. Idempotency check (retry-safe)
    const already = await c.env.DB.prepare(
      `SELECT outcome, result_version FROM sync_mutations WHERE workspace_id = ? AND mutation_id = ?`,
    )
      .bind(wsId, mut.mutation_id)
      .first<{ outcome: string; result_version: number }>();

    if (already) {
      results.push({
        mutation_id: mut.mutation_id,
        outcome: "duplicate",
        version: already.result_version,
      });
      continue;
    }

    if (mut.entity_type === "task") {
      const serverRow = await c.env.DB.prepare(
        `SELECT * FROM tasks WHERE id = ? AND workspace_id = ?`,
      )
        .bind(mut.entity_id, wsId)
        .first<Record<string, unknown>>();

      const hydratedServer = serverRow ? hydrateTaskRow(serverRow) : null;
      const serverVersion = hydratedServer ? Number(hydratedServer.version ?? 1) : 0;

      // Determine fields changed on server since client's base_version
      const recentChanges = await c.env.DB.prepare(
        `SELECT changed_fields_json FROM change_log
         WHERE workspace_id = ? AND entity_type = 'task' AND entity_id = ? AND version > ?`,
      )
        .bind(wsId, mut.entity_id, mut.base_version)
        .all<{ changed_fields_json: string }>();

      const serverChangedFields = new Set<string>();
      for (const ch of recentChanges.results) {
        try {
          for (const f of JSON.parse(ch.changed_fields_json) as string[]) {
            serverChangedFields.add(f);
          }
        } catch {
          // ignore
        }
      }

      const merged = mergeEntityMutation({
        serverRecord: hydratedServer,
        serverVersion,
        serverChangedFieldsSinceBase: serverChangedFields,
        mutation: mut,
      });

      const now = nowIso();
      if (merged.outcome === "conflict") {
        await c.env.DB.prepare(
          `INSERT INTO sync_mutations (workspace_id, mutation_id, client_id, entity_type, entity_id, outcome, result_version, created_at)
           VALUES (?, ?, ?, ?, ?, 'conflict', ?, ?)`,
        )
          .bind(wsId, mut.mutation_id, clientId, mut.entity_type, mut.entity_id, serverVersion, now)
          .run();

        results.push({
          mutation_id: mut.mutation_id,
          outcome: "conflict",
          version: serverVersion,
          conflicts: merged.conflicts,
          server_record: merged.merged_record,
        });
        continue;
      }

      const rec = merged.merged_record;
      if (mut.operation === "create") {
        await c.env.DB.prepare(
          `INSERT INTO tasks (
            id, workspace_id, project_id, list_id, title, description, status, priority,
            assignee_type, assignee_id, creator_id, due_at, all_day_date, timezone,
            sort_key, tags_json, created_at, updated_at, version
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
        )
          .bind(
            mut.entity_id,
            wsId,
            rec.project_id ?? null,
            rec.list_id ?? null,
            String(rec.title ?? "Untitled"),
            String(rec.description ?? ""),
            String(rec.status ?? "open"),
            String(rec.priority ?? "none"),
            String(rec.assignee_type ?? "unassigned"),
            rec.assignee_id ?? null,
            perm.user.user_id,
            rec.due_at ?? null,
            rec.all_day_date ?? null,
            String(rec.timezone ?? "UTC"),
            String(rec.sort_key ?? "V"),
            JSON.stringify(Array.isArray(rec.tags) ? rec.tags : []),
            now,
            now,
          )
          .run();
      } else {
        await c.env.DB.prepare(
          `UPDATE tasks SET
            title = ?, description = ?, status = ?, priority = ?,
            project_id = ?, list_id = ?, assignee_type = ?, assignee_id = ?,
            due_at = ?, all_day_date = ?, sort_key = ?, tags_json = ?,
            deleted_at = ?, updated_at = ?, version = ?
           WHERE id = ? AND workspace_id = ?`,
        )
          .bind(
            String(rec.title ?? ""),
            String(rec.description ?? ""),
            String(rec.status ?? "open"),
            String(rec.priority ?? "none"),
            rec.project_id ?? null,
            rec.list_id ?? null,
            String(rec.assignee_type ?? "unassigned"),
            rec.assignee_id ?? null,
            rec.due_at ?? null,
            rec.all_day_date ?? null,
            String(rec.sort_key ?? "V"),
            JSON.stringify(Array.isArray(rec.tags) ? rec.tags : []),
            rec.deleted_at ?? null,
            now,
            merged.next_version,
            mut.entity_id,
            wsId,
          )
          .run();
      }

      await c.env.DB.prepare(
        `INSERT INTO sync_mutations (workspace_id, mutation_id, client_id, entity_type, entity_id, outcome, result_version, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      )
        .bind(wsId, mut.mutation_id, clientId, mut.entity_type, mut.entity_id, merged.outcome, merged.next_version, now)
        .run();

      await appendChangeLog(c.env, {
        workspaceId: wsId,
        entityType: "task",
        entityId: mut.entity_id,
        operation: mut.operation,
        changedFields: Object.keys(mut.changed_fields),
        payload: rec,
        version: merged.next_version,
        actorId: perm.user.user_id,
      });

      results.push({
        mutation_id: mut.mutation_id,
        outcome: merged.outcome,
        version: merged.next_version,
        server_record: rec,
      });
    } else {
      // Items / generic entities
      const now = nowIso();
      if (mut.entity_type === "item" && mut.operation === "create") {
        await c.env.DB.prepare(
          `INSERT OR IGNORE INTO items (id, workspace_id, source_type, original_text, creator_id, status, version, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, 'inbox', 1, ?, ?)`,
        )
          .bind(
            mut.entity_id,
            wsId,
            String(mut.changed_fields.source_type ?? "text"),
            String(mut.changed_fields.original_text ?? ""),
            perm.user.user_id,
            now,
            now,
          )
          .run();
      }
      await c.env.DB.prepare(
        `INSERT INTO sync_mutations (workspace_id, mutation_id, client_id, entity_type, entity_id, outcome, result_version, created_at)
         VALUES (?, ?, ?, ?, ?, 'applied', 1, ?)`,
      )
        .bind(wsId, mut.mutation_id, clientId, mut.entity_type, mut.entity_id, now)
        .run();
      await appendChangeLog(c.env, {
        workspaceId: wsId,
        entityType: mut.entity_type,
        entityId: mut.entity_id,
        operation: mut.operation,
        changedFields: Object.keys(mut.changed_fields),
        payload: { id: mut.entity_id, ...mut.changed_fields, version: 1 },
        version: 1,
        actorId: perm.user.user_id,
      });
      results.push({ mutation_id: mut.mutation_id, outcome: "applied", version: 1 });
    }
  }

  const wsCursor = await c.env.DB.prepare(`SELECT sync_cursor FROM workspaces WHERE id = ?`)
    .bind(wsId)
    .first<{ sync_cursor: number }>();

  return c.json({ results, next_cursor: wsCursor?.sync_cursor ?? 0 });
});

taskRoutes.get("/sync/pull", async (c) => {
  const wsId = c.req.query("workspace_id");
  if (!wsId) return jsonError(c, 400, "INVALID_INPUT", "workspace_id is required");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const cursor = Number.parseInt(c.req.query("cursor") ?? "0", 10) || 0;
  const limit = Math.min(Number.parseInt(c.req.query("limit") ?? "100", 10) || 100, 200);

  const changes = await c.env.DB.prepare(
    `SELECT seq, entity_type, entity_id, operation, changed_fields_json, payload_json, version, actor_id, created_at
     FROM change_log
     WHERE workspace_id = ? AND seq > ?
     ORDER BY seq ASC
     LIMIT ?`,
  )
    .bind(wsId, cursor, limit)
    .all<{
      seq: number;
      entity_type: string;
      entity_id: string;
      operation: string;
      changed_fields_json: string;
      payload_json: string;
      version: number;
      actor_id: string;
      created_at: string;
    }>();

  const lastSeq = changes.results.length > 0 ? changes.results[changes.results.length - 1]!.seq : cursor;
  return c.json({
    workspace_id: wsId,
    cursor_from: cursor,
    next_cursor: lastSeq,
    has_more: changes.results.length === limit,
    changes: changes.results.map((r) => ({
      seq: r.seq,
      entity_type: r.entity_type,
      entity_id: r.entity_id,
      operation: r.operation,
      changed_fields: JSON.parse(r.changed_fields_json),
      payload: JSON.parse(r.payload_json),
      version: r.version,
      actor_id: r.actor_id,
      created_at: r.created_at,
    })),
  });
});

taskRoutes.get("/sync/snapshot", async (c) => {
  const wsId = c.req.query("workspace_id");
  if (!wsId) return jsonError(c, 400, "INVALID_INPUT", "workspace_id is required");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const [ws, projects, lists, tasks, items] = await Promise.all([
    c.env.DB.prepare(`SELECT id, name, kind, sync_cursor FROM workspaces WHERE id = ?`).bind(wsId).first(),
    c.env.DB.prepare(`SELECT * FROM projects WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM todo_lists WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
    c.env.DB.prepare(`SELECT * FROM tasks WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all<Record<string, unknown>>(),
    c.env.DB.prepare(`SELECT * FROM items WHERE workspace_id = ? AND deleted_at IS NULL`).bind(wsId).all(),
  ]);

  return c.json({
    workspace: ws,
    cursor: (ws as { sync_cursor?: number } | null)?.sync_cursor ?? 0,
    projects: projects.results,
    lists: lists.results,
    tasks: tasks.results.map(hydrateTaskRow),
    items: items.results,
    generated_at: nowIso(),
  });
});

export { taskRoutes };
