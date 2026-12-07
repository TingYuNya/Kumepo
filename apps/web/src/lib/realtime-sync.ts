import type { WsEnvelope } from "@kumepo/protocol";

/**
 * Targeted, Coalesced Realtime Sync Helpers for Kumepo Web
 *
 * Avoids firing 9 full-workspace API requests on every WebSocket message (such as high-frequency
 * Runner log batches or presence ticks), dramatically cutting Cloudflare Free Worker / D1 load.
 */

export type RefreshScope =
  | "tasks"
  | "items"
  | "projects"
  | "devices"
  | "runs"
  | "approvals"
  | "bugs"
  | "providers"
  | "usage";

export const ALL_REFRESH_SCOPES: readonly RefreshScope[] = [
  "tasks",
  "items",
  "projects",
  "devices",
  "runs",
  "approvals",
  "bugs",
  "providers",
  "usage",
];

export interface MinimalDevice {
  id: string;
  status: "online" | "offline" | "revoked";
  last_seen_at?: string | null;
}

export interface MinimalRun {
  id: string;
  status: string;
  diff_summary?: string | null;
}

export interface MinimalApproval {
  id: string;
  run_id: string;
  tool_name: string;
  command_or_scope: string;
  risk_level: string;
  reason: string;
  status: string;
  expires_at: string;
}

export interface MinimalRunEvent {
  sequence: number;
  kind: string;
  text?: string;
  diff_unified?: string;
}

const TERMINAL_RUN_STATUSES = new Set(["succeeded", "failed", "canceled", "interrupted"]);

/**
 * Applies a `presence` WS envelope directly in-memory when the runner already exists in state.
 * Only requests a `devices`-only refresh if an unknown runner comes online.
 */
export function applyPresenceEnvelope<T extends MinimalDevice>(
  devices: readonly T[],
  env: WsEnvelope,
): { devices: T[]; scopesToRefresh: RefreshScope[] } {
  const principalType = String(env.payload.principal_type ?? "");
  const principalId = String(env.payload.principal_id ?? "");
  const nextStatus = env.payload.status === "online" ? "online" : env.payload.status === "offline" ? "offline" : null;
  if (principalType !== "runner" || !principalId || !nextStatus) {
    return { devices: [...devices], scopesToRefresh: [] };
  }

  let matched = false;
  const lastSeen = typeof env.payload.last_seen_at === "string" ? env.payload.last_seen_at : new Date().toISOString();
  const updated = devices.map((d) => {
    if (d.id !== principalId) return d;
    matched = true;
    if (d.status === "revoked") return d;
    return { ...d, status: nextStatus, last_seen_at: lastSeen };
  });

  return {
    devices: updated,
    scopesToRefresh: matched ? [] : ["devices"],
  };
}

/**
 * Applies a `run.event.batch` WS envelope directly to `runs` and `selectedRunEvents` (0 HTTP calls
 * during streaming!). Only triggers a scoped `runs` (and `tasks` on success) fetch if the run is
 * unknown or reached a terminal state.
 */
export function applyRunEventBatchEnvelope<R extends MinimalRun>(
  runs: readonly R[],
  selectedRunId: string | null,
  selectedRunEvents: readonly MinimalRunEvent[],
  env: WsEnvelope,
): {
  runs: R[];
  selectedRunEvents: MinimalRunEvent[];
  scopesToRefresh: RefreshScope[];
} {
  const runId = env.run_id ?? (typeof env.payload.run_id === "string" ? env.payload.run_id : null);
  if (!runId) {
    return { runs: [...runs], selectedRunEvents: [...selectedRunEvents], scopesToRefresh: [] };
  }

  const nextStatus = typeof env.payload.status === "string" ? env.payload.status : undefined;
  const nextDiff = typeof env.payload.diff_summary === "string" ? env.payload.diff_summary : undefined;
  let foundRun = false;
  const updatedRuns = runs.map((r) => {
    if (r.id !== runId) return r;
    foundRun = true;
    return {
      ...r,
      ...(nextStatus ? { status: nextStatus } : {}),
      ...(nextDiff !== undefined ? { diff_summary: nextDiff } : {}),
    };
  });

  let updatedEvents = [...selectedRunEvents];
  if (selectedRunId === runId && Array.isArray(env.payload.events)) {
    const incoming = env.payload.events as MinimalRunEvent[];
    const seen = new Set(updatedEvents.map((e) => e.sequence));
    const fresh = incoming.filter((e) => !seen.has(e.sequence));
    if (fresh.length > 0) {
      updatedEvents = [...updatedEvents, ...fresh];
    }
  }

  const scopes: RefreshScope[] = [];
  if (!foundRun) {
    scopes.push("runs");
  } else if (nextStatus && TERMINAL_RUN_STATUSES.has(nextStatus)) {
    scopes.push("runs");
    if (nextStatus === "succeeded") {
      // Auto-complete-on-agent-pass may have updated a linked task
      scopes.push("tasks");
    }
  }

  return { runs: updatedRuns, selectedRunEvents: updatedEvents, scopesToRefresh: scopes };
}

/** Applies `task.claimed` in-memory to mark a run as leased without refreshing all 9 endpoints. */
export function applyTaskClaimedEnvelope<R extends MinimalRun>(
  runs: readonly R[],
  env: WsEnvelope,
): { runs: R[]; scopesToRefresh: RefreshScope[] } {
  const runId = env.run_id ?? (typeof env.payload.run_id === "string" ? env.payload.run_id : null);
  if (!runId) return { runs: [...runs], scopesToRefresh: ["runs"] };

  let found = false;
  const updated = runs.map((r) => {
    if (r.id !== runId) return r;
    found = true;
    return { ...r, status: "leased" };
  });
  return { runs: updated, scopesToRefresh: found ? [] : ["runs"] };
}

/** Optimistically upserts an `approval.request` and schedules only `approvals` + `runs` refresh. */
export function applyApprovalRequestEnvelope<A extends MinimalApproval>(
  approvals: readonly A[],
  env: WsEnvelope,
): { approvals: A[]; scopesToRefresh: RefreshScope[] } {
  const approvalId = typeof env.payload.approval_id === "string" ? env.payload.approval_id : null;
  const runId = env.run_id ?? (typeof env.payload.run_id === "string" ? env.payload.run_id : null);
  if (!approvalId || !runId) {
    return { approvals: [...approvals], scopesToRefresh: ["approvals", "runs"] };
  }

  const exists = approvals.some((a) => a.id === approvalId);
  const nextApprovals = exists
    ? [...approvals]
    : ([
        {
          id: approvalId,
          run_id: runId,
          tool_name: String(env.payload.tool_name ?? "tool"),
          command_or_scope: String(env.payload.command_or_scope ?? ""),
          risk_level: String(env.payload.risk_level ?? "medium"),
          reason: String(env.payload.reason ?? ""),
          status: "pending",
          expires_at: typeof env.payload.expires_at === "string" ? env.payload.expires_at : new Date(Date.now() + 300_000).toISOString(),
        } as A,
        ...approvals,
      ]);

  return { approvals: nextApprovals, scopesToRefresh: ["approvals", "runs"] };
}

/** Updates an approval decision in-memory immediately and refreshes only `approvals` + `runs`. */
export function applyApprovalDecisionEnvelope<A extends MinimalApproval>(
  approvals: readonly A[],
  env: WsEnvelope,
): { approvals: A[]; scopesToRefresh: RefreshScope[] } {
  const approvalId = typeof env.payload.approval_id === "string" ? env.payload.approval_id : null;
  const decision = typeof env.payload.decision === "string" ? env.payload.decision : null;
  if (!approvalId) return { approvals: [...approvals], scopesToRefresh: ["approvals"] };

  const updated = approvals.map((a) => {
    if (a.id !== approvalId) return a;
    const nextStatus = decision === "deny" ? "denied" : decision ? "approved" : a.status;
    return { ...a, status: nextStatus };
  });
  return { approvals: updated, scopesToRefresh: ["runs"] };
}

/** Maps a `sync.changed` WS notification to ONLY the affected entity scope. */
export function scopesForSyncChangedEnvelope(env: WsEnvelope): RefreshScope[] {
  const entityType = String(env.payload.entity_type ?? "");
  switch (entityType) {
    case "task":
      return ["tasks"];
    case "item":
      return ["items"];
    case "project":
      return ["projects"];
    case "bug":
      return ["bugs"];
    case "provider":
      return ["providers"];
    default:
      return ["tasks", "items"];
  }
}

/**
 * Coalesces short bursts of scoped refresh requests into a single flush containing only dirty scopes.
 * If new scopes arrive while a flush is in-flight, they are queued for one trailing flush after completion.
 */
export class ScopedRefreshCoalescer {
  private pending = new Set<RefreshScope>();
  private timer: ReturnType<typeof setTimeout> | null = null;
  private running = false;
  private disposed = false;

  constructor(
    private readonly onFlush: (scopes: ReadonlySet<RefreshScope>) => Promise<void>,
    private readonly debounceMs = 800,
  ) {}

  schedule(scopes: Iterable<RefreshScope>, immediate = false): void {
    if (this.disposed) return;
    let added = false;
    for (const s of scopes) {
      this.pending.add(s);
      added = true;
    }
    if (!added) return;

    if (this.running) {
      // Will automatically trigger another flush when current run completes
      return;
    }

    if (immediate) {
      if (this.timer !== null) {
        clearTimeout(this.timer);
        this.timer = null;
      }
      void this.drain();
      return;
    }

    if (this.timer !== null) {
      clearTimeout(this.timer);
    }
    this.timer = setTimeout(() => {
      this.timer = null;
      void this.drain();
    }, this.debounceMs);
  }

  private async drain(): Promise<void> {
    if (this.disposed || this.running || this.pending.size === 0) return;
    const batch = new Set(this.pending);
    this.pending.clear();
    this.running = true;
    try {
      await this.onFlush(batch);
    } finally {
      this.running = false;
      if (!this.disposed && this.pending.size > 0) {
        this.timer = setTimeout(() => {
          this.timer = null;
          void this.drain();
        }, this.debounceMs);
      }
    }
  }

  dispose(): void {
    this.disposed = true;
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
    this.pending.clear();
  }
}
