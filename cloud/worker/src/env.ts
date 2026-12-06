import type { Context } from "hono";
import type { WsEnvelope } from "@kumepo/protocol";

export interface WorkerEnv {
  DB: D1Database;
  WORKSPACE_HUB?: DurableObjectNamespace;
  ASSETS?: Fetcher;

  KUMEPO_APP_NAME?: string;
  KUMEPO_PUBLIC_URL?: string;
  KUMEPO_FREE_MODE?: string;
  KUMEPO_MASTER_KEY?: string;
  KUMEPO_MASTER_KEY_PREVIOUS?: string;
  KUMEPO_KEY_VERSION?: string;
  KUMEPO_SESSION_SECRET?: string;
  KUMEPO_BOOTSTRAP_TOKEN?: string;
  KUMEPO_ALLOWED_AI_HOSTS?: string;
  KUMEPO_MAX_ATTACHMENT_BYTES?: string;
  KUMEPO_MAX_ITEM_SYNC_BYTES?: string;

  GITHUB_OAUTH_CLIENT_ID?: string;
  GITHUB_OAUTH_CLIENT_SECRET?: string;
  GOOGLE_OAUTH_CLIENT_ID?: string;
  GOOGLE_OAUTH_CLIENT_SECRET?: string;
  GITHUB_APP_WEBHOOK_SECRET?: string;
  TURNSTILE_SECRET_KEY?: string;
}

export interface AuthenticatedUser {
  user_id: string;
  display_name: string;
  session_id: string;
}

export interface AuthenticatedRunner {
  runner_id: string;
  workspace_id: string;
  owner_user_id: string;
  name: string;
}

export interface WorkerVariables {
  requestId: string;
  user?: AuthenticatedUser;
  runner?: AuthenticatedRunner;
}

export type AppContext = Context<{ Bindings: WorkerEnv; Variables: WorkerVariables }>;

export function newId(prefix: string): string {
  return `${prefix}_${crypto.randomUUID().replace(/-/g, "")}`;
}

export function nowIso(): string {
  return new Date().toISOString();
}

export function jsonError(
  c: AppContext,
  status: 400 | 401 | 403 | 404 | 409 | 413 | 422 | 429 | 500 | 502 | 503 | 504,
  code: string,
  message: string,
  opts?: { retryable?: boolean; details?: unknown },
): Response {
  return c.json(
    {
      error: {
        code,
        message,
        retryable: opts?.retryable ?? false,
        ...(opts?.details !== undefined ? { details: opts.details } : {}),
      },
      request_id: c.get("requestId") ?? "req_unknown",
    },
    status,
  );
}

export async function writeAuditLog(
  env: WorkerEnv,
  params: {
    workspaceId?: string | null;
    actorType: "user" | "runner" | "system" | "public";
    actorId: string;
    action: string;
    resourceType: string;
    resourceId: string;
    result: "ok" | "denied" | "error";
    metadata?: Record<string, unknown>;
    requestId: string;
  },
): Promise<void> {
  await env.DB.prepare(
    `INSERT INTO audit_logs (id, workspace_id, actor_type, actor_id, action, resource_type, resource_id, result, metadata_json, request_id, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      newId("aud"),
      params.workspaceId ?? null,
      params.actorType,
      params.actorId,
      params.action,
      params.resourceType,
      params.resourceId,
      params.result,
      JSON.stringify(params.metadata ?? {}),
      params.requestId,
      nowIso(),
    )
    .run();
}

export async function broadcastToWorkspace(
  env: WorkerEnv,
  workspaceId: string,
  envelope: WsEnvelope,
  opts?: { targetPrincipalType?: "user" | "runner" | "all"; targetPrincipalId?: string },
): Promise<void> {
  if (!env.WORKSPACE_HUB) return;
  try {
    const id = env.WORKSPACE_HUB.idFromName(workspaceId);
    const stub = env.WORKSPACE_HUB.get(id);
    await stub.fetch("https://workspace-hub.internal/internal/broadcast", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        envelope,
        target_principal_type: opts?.targetPrincipalType ?? "all",
        target_principal_id: opts?.targetPrincipalId,
      }),
    });
  } catch {
    // WebSocket broadcast is best-effort; D1 remains the authoritative persistent store
  }
}

export async function disconnectWorkspacePrincipal(
  env: WorkerEnv,
  workspaceId: string,
  principalType: "user" | "runner",
  principalId: string,
  reason: string,
): Promise<void> {
  if (!env.WORKSPACE_HUB) return;
  try {
    const id = env.WORKSPACE_HUB.idFromName(workspaceId);
    const stub = env.WORKSPACE_HUB.get(id);
    await stub.fetch("https://workspace-hub.internal/internal/disconnect", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        principal_type: principalType,
        principal_id: principalId,
        reason,
      }),
    });
  } catch {
    // ignore if DO is unavailable in isolated unit tests
  }
}

export function getAllowedAiHosts(env: WorkerEnv): Set<string> {
  const raw = env.KUMEPO_ALLOWED_AI_HOSTS ?? "";
  return new Set(
    raw
      .split(",")
      .map((h) => h.trim().toLowerCase())
      .filter(Boolean),
  );
}
