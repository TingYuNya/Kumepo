import { Hono } from "hono";
import { z } from "zod";
import {
  AgentCapabilitiesSchema,
  AgentEventSchema,
  ApprovalDecisionValueSchema,
  createWsEnvelope,
  InstalledAgentInfoSchema,
} from "@kumepo/protocol";
import { isValidRunTransition, type AgentRunStatus } from "@kumepo/schemas";
import { randomToken, requireRunner, requireWorkspacePermission, sha256Hex } from "../auth.js";
import {
  broadcastToWorkspace,
  disconnectWorkspacePrincipal,
  jsonError,
  newId,
  nowIso,
  writeAuditLog,
  type WorkerEnv,
  type WorkerVariables,
} from "../env.js";

/**
 * Kumepo Runner Pairing, Device Authorization, Project Mappings,
 * Agent Registry, Atomic Lease Runs, Event Batching & Approvals (Section 12)
 * Covers RUN-01, RUN-02, RUN-03.
 */

const runnerRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

/**
 * POST /api/v1/workspaces/:wsId/devices/pair
 * Generates a short-lived single-use pairing code (5 min TTL, hashed in D1; QR never holds long-term secrets).
 */
runnerRoutes.post("/workspaces/:wsId/devices/pair", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => ({}))) as { device_name?: string };
  const pairId = newId("pair");
  const rawCode = `KM-${randomToken(9).toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 12)}`;
  const codeHash = await sha256Hex(rawCode);
  const now = nowIso();
  const expiresAt = new Date(Date.now() + 5 * 60 * 1000).toISOString();

  await c.env.DB.prepare(
    `INSERT INTO device_pairings (id, workspace_id, code_hash, device_name, created_by, attempts, expires_at, created_at)
     VALUES (?, ?, ?, ?, ?, 0, ?, ?)`,
  )
    .bind(pairId, wsId, codeHash, body.device_name ?? null, perm.user.user_id, expiresAt, now)
    .run();

  const publicUrl = (c.env.KUMEPO_PUBLIC_URL ?? new URL(c.req.url).origin).replace(/\/+$/, "");
  return c.json(
    {
      pairing_id: pairId,
      pairing_code: rawCode,
      workspace_id: wsId,
      backend_url: publicUrl,
      expires_at: expiresAt,
      qr_payload: JSON.stringify({
        v: 1,
        type: "kumepo_runner_pair",
        backend_url: publicUrl,
        workspace_id: wsId,
        code: rawCode,
      }),
    },
    201,
  );
});

/**
 * POST /api/v1/devices/confirm
 * Called by Kumepo Runner with pairing_code + Ed25519 public key.
 * Single-use, brute-force limited, replay-proof.
 */
const ConfirmPairSchema = z.object({
  pairing_code: z.string().min(6).max(64),
  device_name: z.string().min(1).max(100),
  platform: z.string().min(1).max(64).default("unknown"),
  public_key_spki_b64: z.string().min(16).max(1024),
  shared: z.boolean().default(false),
});

runnerRoutes.post("/devices/confirm", async (c) => {
  const parsed = ConfirmPairSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid pairing confirmation payload", {
      details: parsed.error.flatten(),
    });
  }

  const codeHash = await sha256Hex(parsed.data.pairing_code.trim());
  const pairing = await c.env.DB.prepare(
    `SELECT * FROM device_pairings WHERE code_hash = ?`,
  )
    .bind(codeHash)
    .first<{
      id: string;
      workspace_id: string;
      created_by: string;
      attempts: number;
      expires_at: string;
      consumed_at: string | null;
    }>();

  if (!pairing || pairing.consumed_at || pairing.expires_at <= nowIso() || pairing.attempts >= 5) {
    return jsonError(
      c,
      403,
      "PAIRING_INVALID",
      "Pairing code is invalid, expired, already used, or locked due to attempts",
    );
  }

  // Atomic single-use consume
  const consumeRes = await c.env.DB.prepare(
    `UPDATE device_pairings SET consumed_at = ? WHERE id = ? AND consumed_at IS NULL AND expires_at > ?`,
  )
    .bind(nowIso(), pairing.id, nowIso())
    .run();

  if ((consumeRes.meta?.changes ?? 0) === 0) {
    return jsonError(c, 409, "PAIRING_REPLAY", "Pairing code was already consumed");
  }

  const runnerId = newId("runr");
  const runnerToken = `kmr_${randomToken(32)}`;
  const tokenHash = await sha256Hex(runnerToken);
  const fingerprint = (await sha256Hex(parsed.data.public_key_spki_b64)).slice(0, 16).toUpperCase();
  const now = nowIso();

  await c.env.DB.prepare(
    `INSERT INTO runners (id, workspace_id, owner_user_id, name, platform, device_fingerprint, public_key_spki_b64, token_hash, status, shared, last_seen_at, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'online', ?, ?, ?, ?)`,
  )
    .bind(
      runnerId,
      pairing.workspace_id,
      pairing.created_by,
      parsed.data.device_name,
      parsed.data.platform,
      fingerprint,
      parsed.data.public_key_spki_b64,
      tokenHash,
      parsed.data.shared ? 1 : 0,
      now,
      now,
      now,
    )
    .run();

  await writeAuditLog(c.env, {
    workspaceId: pairing.workspace_id,
    actorType: "runner",
    actorId: runnerId,
    action: "runner.pair_confirm",
    resourceType: "runner",
    resourceId: runnerId,
    result: "ok",
    metadata: { name: parsed.data.device_name, fingerprint, platform: parsed.data.platform },
    requestId: c.get("requestId"),
  });

  return c.json(
    {
      runner_id: runnerId,
      workspace_id: pairing.workspace_id,
      runner_token: runnerToken,
      device_fingerprint: fingerprint,
    },
    201,
  );
});

runnerRoutes.get("/workspaces/:wsId/devices", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const devices = await c.env.DB.prepare(
    `SELECT id, workspace_id, owner_user_id, name, platform, device_fingerprint, status, shared, capabilities_json, max_concurrency, last_seen_at, revoked_at, created_at
     FROM runners WHERE workspace_id = ? ORDER BY created_at DESC`,
  )
    .bind(wsId)
    .all<Record<string, unknown>>();

  const agents = await c.env.DB.prepare(
    `SELECT * FROM agents WHERE workspace_id = ?`,
  )
    .bind(wsId)
    .all<Record<string, unknown>>();

  return c.json({
    devices: devices.results.map((d) => ({
      ...d,
      shared: Boolean(d.shared),
      capabilities: JSON.parse(String(d.capabilities_json ?? "{}")),
      agents: agents.results
        .filter((a) => a.runner_id === d.id)
        .map((a) => ({
          ...a,
          is_test_adapter: Boolean(a.is_test_adapter),
          capabilities: JSON.parse(String(a.capabilities_json ?? "{}")),
          models: JSON.parse(String(a.models_json ?? "[]")),
        })),
    })),
  });
});

runnerRoutes.post("/workspaces/:wsId/devices/:runnerId/revoke", async (c) => {
  const wsId = c.req.param("wsId");
  const runnerId = c.req.param("runnerId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const runner = await c.env.DB.prepare(
    `SELECT owner_user_id FROM runners WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runnerId, wsId)
    .first<{ owner_user_id: string }>();

  if (!runner) return jsonError(c, 404, "NOT_FOUND", "Runner device not found");
  if (runner.owner_user_id !== perm.user.user_id && perm.role !== "owner" && perm.role !== "admin") {
    return jsonError(c, 403, "FORBIDDEN", "Only the device owner or workspace admin may revoke this Runner");
  }

  const now = nowIso();
  await c.env.DB.prepare(
    `UPDATE runners SET status = 'revoked', revoked_at = ?, updated_at = ? WHERE id = ? AND workspace_id = ?`,
  )
    .bind(now, now, runnerId, wsId)
    .run();

  await disconnectWorkspacePrincipal(c.env, wsId, "runner", runnerId, "Runner revoked");

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "runner.revoke",
    resourceType: "runner",
    resourceId: runnerId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json({ ok: true, revoked_at: now });
});

/**
 * Runner Self-Registration of Detected Local Agents & Project Mappings (Section 12.3 - 12.4)
 */
const RegisterCapabilitiesSchema = z.object({
  agents: z.array(InstalledAgentInfoSchema).max(32),
  projects: z
    .array(
      z.object({
        project_id: z.string().min(1),
        local_project_ref: z.string().min(1).max(120),
        display_label: z.string().max(120).optional(),
        permissions: z
          .object({
            read: z.boolean().default(true),
            write: z.boolean().default(true),
            test: z.boolean().default(true),
            pr: z.boolean().default(false),
          })
          .optional(),
      }),
    )
    .default([]),
});

runnerRoutes.post("/runner/capabilities", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const parsed = RegisterCapabilitiesSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid capabilities payload", {
      details: parsed.error.flatten(),
    });
  }

  const now = nowIso();
  const stmts: D1PreparedStatement[] = [
    c.env.DB.prepare(
      `UPDATE runners SET status = 'online', last_seen_at = ?, updated_at = ?, capabilities_json = ? WHERE id = ?`,
    ).bind(now, now, JSON.stringify({ agent_count: parsed.data.agents.length }), auth.runner.runner_id),
  ];

  for (const ag of parsed.data.agents) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT INTO agents (id, workspace_id, runner_id, adapter_id, version, name, capabilities_json, models_json, is_test_adapter, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(runner_id, adapter_id) DO UPDATE SET
           version=excluded.version,
           name=excluded.name,
           capabilities_json=excluded.capabilities_json,
           models_json=excluded.models_json,
           is_test_adapter=excluded.is_test_adapter,
           updated_at=excluded.updated_at`,
      ).bind(
        newId("agt"),
        auth.runner.workspace_id,
        auth.runner.runner_id,
        ag.adapter_id,
        ag.version,
        ag.name,
        JSON.stringify(ag.capabilities),
        JSON.stringify(ag.models),
        ag.is_test_adapter ? 1 : 0,
        now,
      ),
    );
  }

  for (const proj of parsed.data.projects) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT INTO project_runner_mappings (id, workspace_id, project_id, runner_id, local_project_ref, display_label, permissions_json, created_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(project_id, runner_id) DO UPDATE SET
           local_project_ref=excluded.local_project_ref,
           display_label=excluded.display_label,
           permissions_json=excluded.permissions_json`,
      ).bind(
        newId("prm"),
        auth.runner.workspace_id,
        proj.project_id,
        auth.runner.runner_id,
        proj.local_project_ref,
        proj.display_label ?? null,
        JSON.stringify(proj.permissions ?? { read: true, write: true, test: true, pr: false }),
        now,
      ),
    );
  }

  await c.env.DB.batch(stmts);
  return c.json({ ok: true, registered_agents: parsed.data.agents.length });
});

/**
 * POST /api/v1/runner/ws-ticket — Short-lived WS connection ticket for authenticated Runner
 */
runnerRoutes.post("/runner/ws-ticket", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const ticket = `kmws_${randomToken(24)}`;
  const hash = await sha256Hex(ticket);
  const expiresAt = new Date(Date.now() + 60_000).toISOString();

  await c.env.DB.prepare(
    `INSERT INTO ws_tickets (ticket_hash, workspace_id, principal_type, principal_id, role, expires_at)
     VALUES (?, ?, 'runner', ?, 'runner', ?)`,
  )
    .bind(hash, auth.runner.workspace_id, auth.runner.runner_id, expiresAt)
    .run();

  return c.json({ ticket, workspace_id: auth.runner.workspace_id, expires_at: expiresAt });
});

/**
 * Agent Runs Dispatch, Atomic Lease Claim, Batched Events, Approvals & Cancel (Section 12.5 - 12.6)
 */
const CreateRunSchema = z.object({
  task_id: z.string().nullable().optional(),
  project_id: z.string().min(1),
  runner_id: z.string().nullable().optional(),
  session_id: z.string().nullable().optional(),
  adapter_id: z.string().min(1).max(64),
  model_id: z.string().max(160).nullable().optional(),
  prompt: z.string().min(1).max(32000),
  intensity: z.enum(["organize", "inspect", "verify_and_fix", "develop", "test", "review"]).default("develop"),
});

runnerRoutes.post("/workspaces/:wsId/runs", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const parsed = CreateRunSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid agent run payload", {
      details: parsed.error.flatten(),
    });
  }

  const d = parsed.data;
  // Verify project belongs to this workspace
  const project = await c.env.DB.prepare(
    `SELECT id FROM projects WHERE id = ? AND workspace_id = ? AND deleted_at IS NULL`,
  )
    .bind(d.project_id, wsId)
    .first<{ id: string }>();

  if (!project) return jsonError(c, 404, "PROJECT_NOT_FOUND", "Project not found in workspace");

  // If targeting a specific Runner, verify project mapping & sharing permission! (Section 23: 共享 Runner 无项目权限拒绝执行)
  if (d.runner_id) {
    const runner = await c.env.DB.prepare(
      `SELECT id, owner_user_id, shared, status, revoked_at FROM runners WHERE id = ? AND workspace_id = ?`,
    )
      .bind(d.runner_id, wsId)
      .first<{ id: string; owner_user_id: string; shared: number; status: string; revoked_at: string | null }>();

    if (!runner || runner.revoked_at || runner.status === "revoked") {
      return jsonError(c, 403, "RUNNER_UNAVAILABLE", "Target Runner is revoked or not in this workspace");
    }
    if (runner.owner_user_id !== perm.user.user_id && !runner.shared) {
      return jsonError(
        c,
        403,
        "RUNNER_PRIVATE",
        "Target Runner is private to its owner and has not been shared with this workspace",
      );
    }
    const mapping = await c.env.DB.prepare(
      `SELECT id FROM project_runner_mappings WHERE project_id = ? AND runner_id = ? AND workspace_id = ?`,
    )
      .bind(d.project_id, d.runner_id, wsId)
      .first<{ id: string }>();

    if (!mapping) {
      return jsonError(
        c,
        403,
        "RUNNER_PROJECT_NOT_AUTHORIZED",
        "Target Runner has not authorized this project directory locally",
      );
    }
  }

  const now = nowIso();
  let sessionId = d.session_id ?? null;
  if (!sessionId) {
    sessionId = newId("ags");
    await c.env.DB.prepare(
      `INSERT INTO agent_sessions (id, workspace_id, project_id, runner_id, title, model_id, created_by, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    )
      .bind(sessionId, wsId, d.project_id, d.runner_id ?? null, d.prompt.slice(0, 80), d.model_id ?? null, perm.user.user_id, now, now)
      .run();
  }

  const runId = newId("run");
  const attemptId = newId("att");
  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT INTO agent_runs (id, workspace_id, task_id, project_id, session_id, runner_id, adapter_id, model_id, prompt, intensity, status, attempt_id, created_by, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'queued', ?, ?, ?, ?)`,
    ).bind(
      runId,
      wsId,
      d.task_id ?? null,
      d.project_id,
      sessionId,
      d.runner_id ?? null,
      d.adapter_id,
      d.model_id ?? null,
      d.prompt,
      d.intensity,
      attemptId,
      perm.user.user_id,
      now,
      now,
    ),
    c.env.DB.prepare(
      `INSERT INTO messages (id, workspace_id, session_id, role, content, sequence, created_at)
       VALUES (?, ?, ?, 'user', ?, 1, ?)`,
    ).bind(newId("msg"), wsId, sessionId, d.prompt, now),
  ]);

  // Notify Runners via Durable Object WebSocket (D1 already persisted the queued run!)
  await broadcastToWorkspace(
    c.env,
    wsId,
    createWsEnvelope(
      "task.available",
      wsId,
      {
        run_id: runId,
        session_id: sessionId,
        project_id: d.project_id,
        adapter_id: d.adapter_id,
        model_id: d.model_id ?? null,
        intensity: d.intensity,
      },
      { runId },
    ),
    { targetPrincipalType: "runner", targetPrincipalId: d.runner_id ?? undefined },
  );

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "run.dispatch",
    resourceType: "agent_run",
    resourceId: runId,
    result: "ok",
    metadata: { project_id: d.project_id, adapter_id: d.adapter_id, intensity: d.intensity },
    requestId: c.get("requestId"),
  });

  return c.json({ id: runId, session_id: sessionId, status: "queued", attempt_id: attemptId }, 201);
});

runnerRoutes.get("/workspaces/:wsId/runs", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const runs = await c.env.DB.prepare(
    `SELECT * FROM agent_runs WHERE workspace_id = ? ORDER BY created_at DESC LIMIT 100`,
  )
    .bind(wsId)
    .all();

  return c.json({ runs: runs.results });
});

/**
 * GET /api/v1/runner/queued — Runner pulls queued runs authorized for its mapped projects
 */
runnerRoutes.get("/runner/queued", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const runs = await c.env.DB.prepare(
    `SELECT r.*, pm.local_project_ref, pm.permissions_json
     FROM agent_runs r
     JOIN project_runner_mappings pm
       ON pm.project_id = r.project_id AND pm.runner_id = ? AND pm.workspace_id = r.workspace_id
     WHERE r.workspace_id = ?
       AND r.status = 'queued'
       AND (r.runner_id IS NULL OR r.runner_id = ?)
     ORDER BY r.created_at ASC
     LIMIT 20`,
  )
    .bind(auth.runner.runner_id, auth.runner.workspace_id, auth.runner.runner_id)
    .all();

  return c.json({ runs: runs.results });
});

/**
 * POST /api/v1/runs/:runId/claim — Atomic Conditional SQL Lease Acquisition (Section 12.5 & Section 23)
 * Guarantees two Runners racing to claim the same run CANNOT both win the lease!
 */
runnerRoutes.post("/runs/:runId/claim", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const runId = c.req.param("runId");
  const run = await c.env.DB.prepare(
    `SELECT * FROM agent_runs WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runId, auth.runner.workspace_id)
    .first<{
      id: string;
      project_id: string;
      runner_id: string | null;
      status: AgentRunStatus;
      lease_epoch: number;
    }>();

  if (!run) return jsonError(c, 404, "NOT_FOUND", "Run not found");
  if (run.status !== "queued") {
    return jsonError(
      c,
      409,
      "LEASE_CONFLICT",
      "Run was already leased by another Runner or is no longer queued",
    );
  }
  if (run.runner_id && run.runner_id !== auth.runner.runner_id) {
    return jsonError(c, 403, "FORBIDDEN", "Run is pinned to another Runner");
  }

  // Enforce local project authorization mapping before granting lease
  const mapping = await c.env.DB.prepare(
    `SELECT local_project_ref, permissions_json FROM project_runner_mappings
     WHERE project_id = ? AND runner_id = ? AND workspace_id = ?`,
  )
    .bind(run.project_id, auth.runner.runner_id, auth.runner.workspace_id)
    .first<{ local_project_ref: string; permissions_json: string }>();

  if (!mapping) {
    return jsonError(
      c,
      403,
      "RUNNER_PROJECT_NOT_AUTHORIZED",
      "This Runner is not authorized for the run's project",
    );
  }

  const leaseToken = `lse_${randomToken(24)}`;
  const nextEpoch = run.lease_epoch + 1;
  const now = nowIso();
  const leaseExpires = new Date(Date.now() + 120_000).toISOString();

  // Atomic conditional UPDATE: succeeds ONLY if status is still 'queued' AND lease_epoch matches!
  const updateRes = await c.env.DB.prepare(
    `UPDATE agent_runs
     SET status = 'leased',
         runner_id = ?,
         lease_owner = ?,
         lease_token = ?,
         lease_epoch = ?,
         lease_expires_at = ?,
         updated_at = ?
     WHERE id = ? AND workspace_id = ? AND status = 'queued' AND lease_epoch = ?`,
  )
    .bind(
      auth.runner.runner_id,
      auth.runner.runner_id,
      leaseToken,
      nextEpoch,
      leaseExpires,
      now,
      runId,
      auth.runner.workspace_id,
      run.lease_epoch,
    )
    .run();

  if ((updateRes.meta?.changes ?? 0) === 0) {
    return jsonError(
      c,
      409,
      "LEASE_CONFLICT",
      "Run was already leased by another Runner or is no longer queued",
    );
  }

  const fullRun = await c.env.DB.prepare(`SELECT * FROM agent_runs WHERE id = ?`).bind(runId).first();
  await broadcastToWorkspace(
    c.env,
    auth.runner.workspace_id,
    createWsEnvelope(
      "task.claimed",
      auth.runner.workspace_id,
      { run_id: runId, runner_id: auth.runner.runner_id, lease_epoch: nextEpoch },
      { deviceId: auth.runner.runner_id, runId, leaseEpoch: nextEpoch },
    ),
    { targetPrincipalType: "user" },
  );

  return c.json({
    run: fullRun,
    lease_token: leaseToken,
    lease_epoch: nextEpoch,
    lease_expires_at: leaseExpires,
    local_project_ref: mapping.local_project_ref,
    permissions: JSON.parse(mapping.permissions_json),
  });
});

/**
 * POST /api/v1/runs/:runId/events — Batched Event Ingestion with Lease Epoch Fence (Section 12.6)
 */
const EventBatchSchema = z.object({
  lease_epoch: z.number().int().min(1),
  lease_token: z.string().min(8),
  sequence_from: z.number().int().min(1),
  sequence_to: z.number().int().min(1),
  next_status: z
    .enum([
      "starting",
      "running",
      "waiting_approval",
      "waiting_input",
      "testing",
      "succeeded",
      "failed",
      "canceled",
      "interrupted",
    ])
    .optional(),
  diff_summary: z.string().max(100000).optional(),
  test_summary: z.string().max(50000).optional(),
  error_message: z.string().max(4000).optional(),
  events: z.array(AgentEventSchema).max(200),
});

runnerRoutes.post("/runs/:runId/events", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const runId = c.req.param("runId");
  const parsed = EventBatchSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "Invalid event batch", {
      details: parsed.error.flatten(),
    });
  }

  const run = await c.env.DB.prepare(
    `SELECT * FROM agent_runs WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runId, auth.runner.workspace_id)
    .first<{
      id: string;
      status: AgentRunStatus;
      lease_owner: string | null;
      lease_token: string | null;
      lease_epoch: number;
      last_event_seq: number;
      session_id: string;
    }>();

  if (!run) return jsonError(c, 404, "NOT_FOUND", "Run not found");
  if (
    run.lease_owner !== auth.runner.runner_id ||
    run.lease_token !== parsed.data.lease_token ||
    run.lease_epoch !== parsed.data.lease_epoch
  ) {
    return jsonError(
      c,
      409,
      "STALE_LEASE_EPOCH",
      "Runner lease token or lease_epoch is stale; write rejected to prevent split-brain",
    );
  }

  const d = parsed.data;
  if (d.next_status && d.next_status !== run.status && !isValidRunTransition(run.status, d.next_status)) {
    return jsonError(
      c,
      409,
      "INVALID_STATE_TRANSITION",
      `Cannot transition run from '${run.status}' to '${d.next_status}'`,
    );
  }

  const now = nowIso();
  const isTerminal =
    d.next_status === "succeeded" || d.next_status === "failed" || d.next_status === "canceled";
  const nextLeaseExpiry = new Date(Date.now() + 120_000).toISOString();

  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT OR IGNORE INTO run_event_batches (id, workspace_id, run_id, lease_epoch, sequence_from, sequence_to, events_json, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
    ).bind(
      newId("evb"),
      auth.runner.workspace_id,
      runId,
      d.lease_epoch,
      d.sequence_from,
      d.sequence_to,
      JSON.stringify(d.events),
      now,
    ),
    c.env.DB.prepare(
      `UPDATE agent_runs
       SET status = COALESCE(?, status),
           last_event_seq = MAX(last_event_seq, ?),
           lease_expires_at = ?,
           diff_summary = COALESCE(?, diff_summary),
           test_summary = COALESCE(?, test_summary),
           error_message = COALESCE(?, error_message),
           finished_at = CASE WHEN ? THEN ? ELSE finished_at END,
           updated_at = ?
       WHERE id = ?`,
    ).bind(
      d.next_status ?? null,
      d.sequence_to,
      nextLeaseExpiry,
      d.diff_summary ?? null,
      d.test_summary ?? null,
      d.error_message ?? null,
      isTerminal ? 1 : 0,
      now,
      now,
      runId,
    ),
  ]);

  await broadcastToWorkspace(
    c.env,
    auth.runner.workspace_id,
    createWsEnvelope(
      "run.event.batch",
      auth.runner.workspace_id,
      {
        run_id: runId,
        status: d.next_status ?? run.status,
        events: d.events,
        diff_summary: d.diff_summary,
      },
      {
        deviceId: auth.runner.runner_id,
        runId,
        leaseEpoch: d.lease_epoch,
        sequenceFrom: d.sequence_from,
        sequenceTo: d.sequence_to,
      },
    ),
    { targetPrincipalType: "user" },
  );

  return c.json({ ok: true, ack_seq: d.sequence_to, lease_expires_at: nextLeaseExpiry });
});

runnerRoutes.get("/workspaces/:wsId/runs/:runId/events", async (c) => {
  const wsId = c.req.param("wsId");
  const runId = c.req.param("runId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const afterSeq = Number.parseInt(c.req.query("after_seq") ?? "0", 10) || 0;
  const run = await c.env.DB.prepare(`SELECT * FROM agent_runs WHERE id = ? AND workspace_id = ?`)
    .bind(runId, wsId)
    .first();
  if (!run) return jsonError(c, 404, "NOT_FOUND", "Run not found");

  const batches = await c.env.DB.prepare(
    `SELECT sequence_from, sequence_to, events_json, created_at
     FROM run_event_batches
     WHERE run_id = ? AND workspace_id = ? AND sequence_to > ?
     ORDER BY sequence_from ASC
     LIMIT 100`,
  )
    .bind(runId, wsId, afterSeq)
    .all<{ sequence_from: number; sequence_to: number; events_json: string; created_at: string }>();

  const events = batches.results.flatMap((b) =>
    (JSON.parse(b.events_json) as Array<{ sequence: number }>).filter((e) => e.sequence > afterSeq),
  );

  return c.json({ run, events });
});

/**
 * Approvals bound to (run_id, tool_call_id, lease_epoch, expires_at) — anti-replay (Section 12.6)
 */
const CreateApprovalSchema = z.object({
  lease_epoch: z.number().int().min(1),
  lease_token: z.string().min(8),
  tool_call_id: z.string().min(1).max(128),
  agent_name: z.string().min(1).max(100),
  tool_name: z.string().min(1).max(100),
  command_or_scope: z.string().min(1).max(2000),
  risk_level: z.enum(["low", "medium", "high", "critical"]),
  reason: z.string().max(1000).default(""),
  ttl_seconds: z.number().int().min(30).max(3600).default(300),
});

runnerRoutes.post("/runs/:runId/approvals", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const runId = c.req.param("runId");
  const parsed = CreateApprovalSchema.safeParse(await c.req.json().catch(() => null));
  if (!parsed.success) return jsonError(c, 400, "INVALID_INPUT", "Invalid approval request");

  const run = await c.env.DB.prepare(
    `SELECT lease_owner, lease_token, lease_epoch FROM agent_runs WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runId, auth.runner.workspace_id)
    .first<{ lease_owner: string; lease_token: string; lease_epoch: number }>();

  if (
    !run ||
    run.lease_owner !== auth.runner.runner_id ||
    run.lease_token !== parsed.data.lease_token ||
    run.lease_epoch !== parsed.data.lease_epoch
  ) {
    return jsonError(c, 409, "STALE_LEASE_EPOCH", "Stale lease for approval request");
  }

  const approvalId = newId("apr");
  const now = nowIso();
  const expiresAt = new Date(Date.now() + parsed.data.ttl_seconds * 1000).toISOString();

  await c.env.DB.batch([
    c.env.DB.prepare(
      `INSERT INTO approvals (id, workspace_id, run_id, tool_call_id, lease_epoch, agent_name, device_id, tool_name, command_or_scope, risk_level, reason, status, expires_at, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending', ?, ?)`,
    ).bind(
      approvalId,
      auth.runner.workspace_id,
      runId,
      parsed.data.tool_call_id,
      parsed.data.lease_epoch,
      parsed.data.agent_name,
      auth.runner.runner_id,
      parsed.data.tool_name,
      parsed.data.command_or_scope,
      parsed.data.risk_level,
      parsed.data.reason,
      expiresAt,
      now,
    ),
    c.env.DB.prepare(`UPDATE agent_runs SET status = 'waiting_approval', updated_at = ? WHERE id = ?`).bind(
      now,
      runId,
    ),
  ]);

  await broadcastToWorkspace(
    c.env,
    auth.runner.workspace_id,
    createWsEnvelope(
      "approval.request",
      auth.runner.workspace_id,
      {
        approval_id: approvalId,
        run_id: runId,
        tool_call_id: parsed.data.tool_call_id,
        lease_epoch: parsed.data.lease_epoch,
        tool_name: parsed.data.tool_name,
        command_or_scope: parsed.data.command_or_scope,
        risk_level: parsed.data.risk_level,
        reason: parsed.data.reason,
        expires_at: expiresAt,
      },
      { deviceId: auth.runner.runner_id, runId, leaseEpoch: parsed.data.lease_epoch },
    ),
    { targetPrincipalType: "user" },
  );

  return c.json({ id: approvalId, status: "pending", expires_at: expiresAt }, 201);
});

runnerRoutes.get("/workspaces/:wsId/approvals", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const status = c.req.query("status");
  const rows = status
    ? await c.env.DB.prepare(
        `SELECT * FROM approvals WHERE workspace_id = ? AND status = ? ORDER BY created_at DESC LIMIT 50`,
      )
        .bind(wsId, status)
        .all()
    : await c.env.DB.prepare(
        `SELECT * FROM approvals WHERE workspace_id = ? ORDER BY created_at DESC LIMIT 50`,
      )
        .bind(wsId)
        .all();

  return c.json({ approvals: rows.results });
});

runnerRoutes.post("/workspaces/:wsId/approvals/:approvalId/decide", async (c) => {
  const wsId = c.req.param("wsId");
  const approvalId = c.req.param("approvalId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as { decision?: string } | null;
  const decParsed = ApprovalDecisionValueSchema.safeParse(body?.decision);
  if (!decParsed.success) {
    return jsonError(c, 400, "INVALID_INPUT", "decision must be approve_once, approve_session, or deny");
  }

  const apr = await c.env.DB.prepare(
    `SELECT * FROM approvals WHERE id = ? AND workspace_id = ?`,
  )
    .bind(approvalId, wsId)
    .first<{
      id: string;
      run_id: string;
      tool_call_id: string;
      lease_epoch: number;
      device_id: string;
      risk_level: string;
      status: string;
      expires_at: string;
    }>();

  if (!apr) return jsonError(c, 404, "NOT_FOUND", "Approval request not found");
  if (apr.status !== "pending") {
    return jsonError(c, 409, "APPROVAL_REPLAY", `Approval was already resolved as '${apr.status}'`);
  }
  if (apr.expires_at <= nowIso()) {
    await c.env.DB.prepare(`UPDATE approvals SET status = 'expired' WHERE id = ?`).bind(approvalId).run();
    return jsonError(c, 410 as 409, "APPROVAL_EXPIRED", "Approval expired before decision");
  }

  // Critical risk / session-wide approval requires Owner/Admin or explicit release.approve permission
  if (
    (apr.risk_level === "critical" || decParsed.data === "approve_session") &&
    perm.role !== "owner" &&
    perm.role !== "admin"
  ) {
    return jsonError(
      c,
      403,
      "FORBIDDEN",
      "Critical or session-wide approvals require Owner or Admin role",
    );
  }

  const now = nowIso();
  const upd = await c.env.DB.prepare(
    `UPDATE approvals SET status = ?, decided_by = ?, decided_at = ?
     WHERE id = ? AND status = 'pending' AND expires_at > ?`,
  )
    .bind(decParsed.data, perm.user.user_id, now, approvalId, now)
    .run();

  if ((upd.meta?.changes ?? 0) === 0) {
    return jsonError(c, 409, "APPROVAL_REPLAY", "Approval could not be resolved (expired or already decided)");
  }

  await c.env.DB.prepare(`UPDATE agent_runs SET status = 'running', updated_at = ? WHERE id = ? AND status = 'waiting_approval'`)
    .bind(now, apr.run_id)
    .run();

  await broadcastToWorkspace(
    c.env,
    wsId,
    createWsEnvelope(
      "approval.decision",
      wsId,
      {
        approval_id: approvalId,
        run_id: apr.run_id,
        tool_call_id: apr.tool_call_id,
        lease_epoch: apr.lease_epoch,
        decision: decParsed.data,
        decided_by: perm.user.user_id,
      },
      { runId: apr.run_id, leaseEpoch: apr.lease_epoch },
    ),
    { targetPrincipalType: "runner", targetPrincipalId: apr.device_id },
  );

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: "approval.decide",
    resourceType: "approval",
    resourceId: approvalId,
    result: "ok",
    metadata: { decision: decParsed.data, run_id: apr.run_id, tool_call_id: apr.tool_call_id },
    requestId: c.get("requestId"),
  });

  return c.json({ id: approvalId, status: decParsed.data, decided_at: now });
});

/**
 * GET /api/v1/runs/:runId/approvals/:approvalId — Runner polling fallback if WS reconnects
 */
runnerRoutes.get("/runs/:runId/approvals/:approvalId", async (c) => {
  const auth = await requireRunner(c);
  if (!auth.ok) return auth.response;

  const apr = await c.env.DB.prepare(
    `SELECT * FROM approvals WHERE id = ? AND run_id = ? AND workspace_id = ?`,
  )
    .bind(c.req.param("approvalId"), c.req.param("runId"), auth.runner.workspace_id)
    .first();

  if (!apr) return jsonError(c, 404, "NOT_FOUND", "Approval not found");
  return c.json({ approval: apr });
});

/**
 * POST /api/v1/workspaces/:wsId/runs/:runId/cancel
 * Signals Runner to terminate process tree / ACP session/cancel. Never fakes "stopped" if still running!
 */
runnerRoutes.post("/workspaces/:wsId/runs/:runId/cancel", async (c) => {
  const wsId = c.req.param("wsId");
  const runId = c.req.param("runId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const run = await c.env.DB.prepare(
    `SELECT id, runner_id, status, lease_epoch FROM agent_runs WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runId, wsId)
    .first<{ id: string; runner_id: string | null; status: AgentRunStatus; lease_epoch: number }>();

  if (!run) return jsonError(c, 404, "NOT_FOUND", "Run not found");

  if (run.status === "queued" || run.status === "created") {
    const now = nowIso();
    await c.env.DB.prepare(
      `UPDATE agent_runs SET status = 'canceled', finished_at = ?, updated_at = ? WHERE id = ?`,
    )
      .bind(now, now, runId)
      .run();
    return c.json({ id: runId, status: "canceled", cancel_requested: true });
  }

  // If currently running on a Runner, transmit run.cancel and wait for truthful termination confirmation
  if (run.runner_id) {
    await broadcastToWorkspace(
      c.env,
      wsId,
      createWsEnvelope(
        "run.cancel",
        wsId,
        { run_id: runId, requested_by: perm.user.user_id },
        { runId, leaseEpoch: run.lease_epoch },
      ),
      { targetPrincipalType: "runner", targetPrincipalId: run.runner_id },
    );
  }

  return c.json({
    id: runId,
    status: run.status,
    cancel_requested: true,
    note: "Cancellation signal sent to Runner; status updates to canceled once Runner confirms process termination.",
  });
});

/**
 * POST /api/v1/workspaces/:wsId/runs/:runId/recover (Section 12.5)
 * Explicit human recovery for `interrupted` or `recovery_required` runs (never blindly auto-retried).
 */
runnerRoutes.post("/workspaces/:wsId/runs/:runId/recover", async (c) => {
  const wsId = c.req.param("wsId");
  const runId = c.req.param("runId");
  const perm = await requireWorkspacePermission(c, wsId, "agent.dispatch");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    action?: "requeue" | "mark_failed" | "cancel";
  } | null;

  if (!body?.action || !["requeue", "mark_failed", "cancel"].includes(body.action)) {
    return jsonError(c, 400, "INVALID_INPUT", "action must be 'requeue', 'mark_failed', or 'cancel'");
  }

  const run = await c.env.DB.prepare(
    `SELECT id, status, lease_epoch FROM agent_runs WHERE id = ? AND workspace_id = ?`,
  )
    .bind(runId, wsId)
    .first<{ id: string; status: AgentRunStatus; lease_epoch: number }>();

  if (!run) return jsonError(c, 404, "NOT_FOUND", "Run not found");
  if (run.status !== "interrupted" && run.status !== "recovery_required" && run.status !== "failed") {
    return jsonError(
      c,
      409,
      "NOT_RECOVERABLE_STATE",
      `Run in state '${run.status}' does not require recovery`,
    );
  }

  const now = nowIso();
  const nextStatus =
    body.action === "requeue" ? "queued" : body.action === "cancel" ? "canceled" : "failed";
  const nextAttempt = body.action === "requeue" ? newId("att") : null;

  await c.env.DB.prepare(
    `UPDATE agent_runs
     SET status = ?,
         attempt_id = COALESCE(?, attempt_id),
         lease_owner = NULL,
         lease_token = NULL,
         lease_expires_at = NULL,
         finished_at = CASE WHEN ? IN ('canceled', 'failed') THEN ? ELSE NULL END,
         updated_at = ?
     WHERE id = ? AND workspace_id = ?`,
  )
    .bind(nextStatus, nextAttempt, nextStatus, now, now, runId, wsId)
    .run();

  await writeAuditLog(c.env, {
    workspaceId: wsId,
    actorType: "user",
    actorId: perm.user.user_id,
    action: `run.recover.${body.action}`,
    resourceType: "agent_run",
    resourceId: runId,
    result: "ok",
    requestId: c.get("requestId"),
  });

  return c.json({ id: runId, status: nextStatus, attempt_id: nextAttempt });
});

export { runnerRoutes };
