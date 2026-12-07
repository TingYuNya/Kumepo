import crypto from "node:crypto";
import os from "node:os";
import WebSocket from "ws";
import {
  createWsEnvelope,
  parseWsEnvelope,
  type AgentEvent,
  type ApprovalDecisionValue,
} from "@kumepo/protocol";
import { AdapterRegistry } from "../adapters/registry.js";
import type { SessionHandle } from "../adapters/types.js";
import { RunnerStorage, type RunnerIdentityRecord } from "../storage/db.js";
import { cleanupWorktree, extractUnifiedDiff, prepareIsolatedWorktree } from "../worktree/git.js";

/**
 * Kumepo Runner Execution & Relay Transport Engine (Section 12.1 - 12.6)
 *
 * - Outbound HTTPS + WSS (exponential backoff + jitter, auto ping)
 * - Atomic lease claiming against Kumepo Relay
 * - Batched event flushing (350ms / 20 events — never writes D1 token-by-token!)
 * - Real approval handshake + cancel process-tree termination
 * - Crash/restart recovery journal (never blindly re-runs side-effectful interrupted tasks)
 */

export type FetchLike = typeof fetch;

export class KumepoRunnerEngine {
  private readonly storage: RunnerStorage;
  private readonly registry: AdapterRegistry;
  private readonly fetchImpl: FetchLike;
  private ws: WebSocket | null = null;
  private running = false;
  private wsConnected = false;
  private startedAt = "";
  private lastError: string | null = null;
  private detectedAgentsCache: Array<{ adapter_id: string; name: string; version: string | null; installed: boolean }> = [];
  private activeRunIds = new Set<string>();
  private activeHandles = new Map<string, { adapterId: string; handle: SessionHandle }>();
  private pendingApprovals = new Map<string, (decision: ApprovalDecisionValue) => void>();
  private readonly maxConcurrentRuns: number;

  constructor(opts: {
    storage: RunnerStorage;
    enableTestAcpAdapter?: boolean;
    fetchImpl?: FetchLike;
    maxConcurrentRuns?: number;
  }) {
    this.storage = opts.storage;
    this.registry = new AdapterRegistry({ enableTestAcpAdapter: opts.enableTestAcpAdapter });
    this.fetchImpl = opts.fetchImpl ?? fetch;
    this.maxConcurrentRuns = Math.max(1, opts.maxConcurrentRuns ?? 2);
  }

  /**
   * Pairs this device with a self-hosted Kumepo Relay instance using Ed25519 keypair + short-lived pairing code.
   */
  async pair(params: {
    backendUrl: string;
    pairingCode: string;
    deviceName?: string;
    shared?: boolean;
  }): Promise<RunnerIdentityRecord> {
    const { publicKey, privateKey } = crypto.generateKeyPairSync("ed25519");
    const pubSpkiB64 = (publicKey.export({ type: "spki", format: "der" }) as Buffer).toString("base64");
    const privPkcs8B64 = (privateKey.export({ type: "pkcs8", format: "der" }) as Buffer).toString("base64");

    const base = params.backendUrl.replace(/\/+$/, "");
    const deviceName = params.deviceName ?? os.hostname();
    const res = await this.fetchImpl(`${base}/api/v1/devices/confirm`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        pairing_code: params.pairingCode,
        device_name: deviceName,
        platform: `${process.platform}-${process.arch}`,
        public_key_spki_b64: pubSpkiB64,
        shared: params.shared ?? false,
      }),
    });

    const data = (await res.json()) as {
      runner_id?: string;
      workspace_id?: string;
      runner_token?: string;
      device_fingerprint?: string;
      error?: { message?: string };
    };
    if (!res.ok || !data.runner_id || !data.runner_token || !data.workspace_id) {
      throw new Error(data.error?.message ?? `Pairing failed (HTTP ${res.status})`);
    }

    const identity: RunnerIdentityRecord = {
      backend_url: base,
      workspace_id: data.workspace_id,
      runner_id: data.runner_id,
      runner_token: data.runner_token,
      device_name: deviceName,
      device_fingerprint: data.device_fingerprint ?? "",
      public_key_spki_b64: pubSpkiB64,
      private_key_pkcs8_b64: privPkcs8B64,
      paired_at: new Date().toISOString(),
    };
    this.storage.saveIdentity(identity);
    return identity;
  }

  /**
   * Publishes detected local agents & locally allowlisted project mappings to Kumepo Relay.
   */
  async syncCapabilities(): Promise<{ agents_count: number; projects_count: number }> {
    const id = this.requireIdentity();
    const agents = await this.registry.detectAll();
    this.detectedAgentsCache = agents.map((a) => ({
      adapter_id: a.adapter_id,
      name: a.name,
      version: a.version ?? null,
      installed: a.installed,
    }));
    this.persistRuntimeState();
    const projects = this.storage.listProjects().map((p) => ({
      project_id: p.project_id,
      local_project_ref: p.local_project_ref,
      display_label: p.display_label,
      permissions: {
        read: true,
        write: p.allow_write,
        test: p.allow_test,
        pr: p.allow_pr,
      },
    }));

    const res = await this.fetchImpl(`${id.backend_url}/api/v1/runner/capabilities`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Kumepo-Runner-Token": id.runner_token,
      },
      body: JSON.stringify({ agents, projects }),
    });
    if (!res.ok) {
      throw new Error(`Failed to register capabilities (HTTP ${res.status})`);
    }
    return { agents_count: agents.length, projects_count: projects.length };
  }

  /**
   * Claims and executes a single queued run end-to-end (usable both by daemon loop & integration tests).
   */
  async executeSingleRun(
    runId: string,
    opts?: {
      autoApproveForTest?: ApprovalDecisionValue;
      keepWorktree?: boolean;
      pollApprovalIntervalMs?: number;
    },
  ): Promise<{
    run_id: string;
    status: "succeeded" | "failed" | "canceled";
    diff_unified: string;
    changed_files: string[];
    events_emitted: number;
  }> {
    const id = this.requireIdentity();
    if (this.activeRunIds.has(runId)) {
      throw new Error(`Run ${runId} is already executing on this Runner`);
    }
    this.activeRunIds.add(runId);
    this.persistRuntimeState();

    try {
      // 1. Atomic lease claim
      const claimRes = await this.fetchImpl(`${id.backend_url}/api/v1/runs/${runId}/claim`, {
        method: "POST",
        headers: { "X-Kumepo-Runner-Token": id.runner_token },
      });
      const claimData = (await claimRes.json()) as {
        run?: {
          id: string;
          session_id: string;
          project_id: string;
          adapter_id: string;
          model_id: string | null;
          prompt: string;
        };
        lease_token?: string;
        lease_epoch?: number;
        local_project_ref?: string;
        error?: { message?: string };
      };

      if (!claimRes.ok || !claimData.run || !claimData.lease_token || !claimData.lease_epoch) {
        throw new Error(claimData.error?.message ?? `Lease claim failed (HTTP ${claimRes.status})`);
      }

      const { run, lease_token: leaseToken, lease_epoch: leaseEpoch } = claimData;
      const localProject =
        (claimData.local_project_ref ? this.storage.getProjectByRef(claimData.local_project_ref) : null) ??
        this.storage.getProjectById(run.project_id);

      if (!localProject) {
        throw new Error(`Local project directory not authorized on this Runner for project ${run.project_id}`);
      }

      const adapter = this.registry.get(run.adapter_id);
      if (!adapter) {
        throw new Error(`Adapter '${run.adapter_id}' is not installed on this Runner`);
      }

      // 2. Prepare isolated Git Worktree (protects user's uncommitted local edits!)
      const wt = prepareIsolatedWorktree(localProject.root_path, run.id);
      const now = new Date().toISOString();
      this.storage.upsertRunJournal({
        run_id: run.id,
        session_id: run.session_id,
        project_ref: localProject.local_project_ref,
        worktree_path: wt.working_dir,
        branch_name: wt.branch_name,
        pid: null,
        lease_epoch: leaseEpoch,
        status: "starting",
        started_at: now,
        updated_at: now,
      });

      const flushEvents = async (
        events: AgentEvent[],
        nextStatus?: "starting" | "running" | "succeeded" | "failed" | "canceled",
        extras?: { diff_summary?: string; error_message?: string },
      ) => {
        if (events.length === 0 && !nextStatus) return;
        const seqFrom = events[0]?.sequence ?? 1;
        const seqTo = events[events.length - 1]?.sequence ?? seqFrom;
        for (const ev of events) {
          this.storage.appendLocalLog(run.id, ev.sequence, ev);
        }
        await this.fetchImpl(`${id.backend_url}/api/v1/runs/${run.id}/events`, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "X-Kumepo-Runner-Token": id.runner_token,
          },
          body: JSON.stringify({
            lease_epoch: leaseEpoch,
            lease_token: leaseToken,
            sequence_from: seqFrom,
            sequence_to: seqTo,
            next_status: nextStatus,
            diff_summary: extras?.diff_summary,
            error_message: extras?.error_message,
            events,
          }),
        });
      };

      const handle = await adapter.createSession({
        run_id: run.id,
        session_id: run.session_id,
        working_dir: wt.working_dir,
        allowed_root: wt.working_dir,
        model_id: run.model_id,
        sandbox_mode: localProject.allow_write ? "workspace-write" : "read-only",
        onApprovalRequest: async (req) => {
          // Persist real approval request in Kumepo Cloud
          const aprRes = await this.fetchImpl(`${id.backend_url}/api/v1/runs/${run.id}/approvals`, {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              "X-Kumepo-Runner-Token": id.runner_token,
            },
            body: JSON.stringify({
              lease_epoch: leaseEpoch,
              lease_token: leaseToken,
              tool_call_id: req.tool_call_id,
              agent_name: adapter.adapterId,
              tool_name: req.tool_name,
              command_or_scope: req.command_or_scope,
              risk_level: req.risk_level,
              reason: req.reason,
            }),
          });
          const aprData = (await aprRes.json()) as { id?: string };
          const approvalId = aprData.id;

          if (opts?.autoApproveForTest) {
            return opts.autoApproveForTest;
          }
          if (!approvalId) return "deny";

          // Wait via WebSocket push OR fallback poll until decided or expired
          return new Promise<ApprovalDecisionValue>((resolve) => {
            const key = `${run.id}:${req.tool_call_id}`;
            let settled = false;
            const finish = (val: ApprovalDecisionValue) => {
              if (settled) return;
              settled = true;
              this.pendingApprovals.delete(key);
              clearInterval(poller);
              resolve(val);
            };
            this.pendingApprovals.set(key, finish);

            const poller = setInterval(async () => {
              try {
                const r = await this.fetchImpl(
                  `${id.backend_url}/api/v1/runs/${run.id}/approvals/${approvalId}`,
                  { headers: { "X-Kumepo-Runner-Token": id.runner_token } },
                );
                const j = (await r.json()) as { approval?: { status: string } };
                const st = j.approval?.status;
                if (st === "approve_once" || st === "approve_session" || st === "deny") {
                  finish(st);
                } else if (st === "expired") {
                  finish("deny");
                }
              } catch {
                // keep waiting until TTL
              }
            }, opts?.pollApprovalIntervalMs ?? 500);
          });
        },
      });

      this.activeHandles.set(run.id, { adapterId: adapter.adapterId, handle });
      this.storage.upsertRunJournal({
        run_id: run.id,
        session_id: run.session_id,
        project_ref: localProject.local_project_ref,
        worktree_path: wt.working_dir,
        branch_name: wt.branch_name,
        pid: handle.pid ?? null,
        lease_epoch: leaseEpoch,
        status: "running",
        started_at: now,
        updated_at: new Date().toISOString(),
      });

      const batch: AgentEvent[] = [];
      let totalEvents = 0;
      let finalStatus: "succeeded" | "failed" | "canceled" = "succeeded";
      let errorMessage: string | undefined;
      let flushChain: Promise<void> = Promise.resolve();

      const scheduleBatchFlush = () => {
        if (batch.length === 0) return;
        const snapshot = batch.splice(0, batch.length);
        flushChain = flushChain.then(() => flushEvents(snapshot)).catch(() => {
          // Retain local logs even if an intermediate relay batch hiccups
        });
      };

      // Hybrid 350ms / 15-event batch flusher: responsive real-time logs without per-token D1 writes
      const flushTimer = setInterval(scheduleBatchFlush, 350);

      await flushEvents(
        [{ sequence: 1, timestamp: new Date().toISOString(), kind: "status", text: "Runner started agent session" }],
        "running",
      );

      try {
        for await (const ev of adapter.sendTurn(handle, { prompt: run.prompt })) {
          const shifted: AgentEvent = { ...ev, sequence: ev.sequence + 1 };
          totalEvents += 1;
          batch.push(shifted);
          if (batch.length >= 15) {
            scheduleBatchFlush();
          }
        }
      } catch (err) {
        finalStatus = "failed";
        errorMessage = err instanceof Error ? err.message : "Agent execution error";
      } finally {
        clearInterval(flushTimer);
        await flushChain;
        await adapter.close(handle);
        this.activeHandles.delete(run.id);
      }

      const diff = extractUnifiedDiff(wt.working_dir);
      if (diff.diff_unified) {
        batch.push({
          sequence: totalEvents + 2,
          timestamp: new Date().toISOString(),
          kind: "diff",
          diff_unified: diff.diff_unified,
          text: `Modified ${diff.changed_files.length} file(s): ${diff.changed_files.join(", ")}`,
        });
      }

      await flushEvents(batch, finalStatus, {
        diff_summary: diff.diff_unified || undefined,
        error_message: errorMessage,
      });

      this.storage.upsertRunJournal({
        run_id: run.id,
        session_id: run.session_id,
        project_ref: localProject.local_project_ref,
        worktree_path: wt.working_dir,
        branch_name: wt.branch_name,
        pid: null,
        lease_epoch: leaseEpoch,
        status: finalStatus,
        started_at: now,
        updated_at: new Date().toISOString(),
      });

      if (wt.is_worktree && !opts?.keepWorktree) {
        cleanupWorktree(localProject.root_path, wt.working_dir);
      }

      return {
        run_id: run.id,
        status: finalStatus,
        diff_unified: diff.diff_unified,
        changed_files: diff.changed_files,
        events_emitted: totalEvents,
      };
    } finally {
      this.activeRunIds.delete(runId);
      this.persistRuntimeState();
    }
  }

  /**
   * Starts long-running daemon mode: checks interrupted runs, syncs capabilities, opens outbound WSS with backoff+jitter.
   */
  async startDaemon(): Promise<void> {
    const id = this.requireIdentity();
    const existingPid = this.storage.readRunningPid();
    if (existingPid && existingPid !== process.pid) {
      throw new Error(`Kumepo Runner is already running (PID ${existingPid}). Run \`kumepo stop\` first.`);
    }

    this.running = true;
    this.wsConnected = false;
    this.lastError = null;
    this.startedAt = new Date().toISOString();
    this.storage.writePidFile(process.pid);
    this.persistRuntimeState();

    // Never blindly re-execute crashed/interrupted runs (Section 12.5)
    const interrupted = this.storage.findInterruptedRuns();
    if (interrupted.length > 0) {
      console.warn(
        `[kumepo-runner] Detected ${interrupted.length} interrupted run(s) from previous session; marking recovery_required instead of auto-retrying side effects.`,
      );
      for (const r of interrupted) {
        this.storage.upsertRunJournal({
          ...r,
          status: "recovery_required",
          updated_at: new Date().toISOString(),
        });
      }
    }

    try {
      await this.syncCapabilities();
      await this.pollQueuedRuns();

      let attempt = 0;
      while (this.running) {
        try {
          await this.connectWebSocketOnce(id);
          attempt = 0;
        } catch (err) {
          this.wsConnected = false;
          this.lastError = err instanceof Error ? err.message : "WebSocket error";
          this.persistRuntimeState();
          if (!this.running) break;
          attempt += 1;
          const baseDelay = Math.min(30_000, 1000 * 2 ** Math.min(attempt, 5));
          const jitter = Math.floor(Math.random() * 1000);
          console.warn(
            `[kumepo-runner] WebSocket disconnected (${this.lastError}); reconnecting in ${baseDelay + jitter}ms`,
          );
          await new Promise((r) => setTimeout(r, baseDelay + jitter));
        }
      }
    } finally {
      this.running = false;
      this.wsConnected = false;
      this.persistRuntimeState();
      this.storage.clearPidFile();
    }
  }

  stopDaemon(): void {
    this.running = false;
    this.wsConnected = false;
    for (const [, active] of this.activeHandles) {
      const adapter = this.registry.get(active.adapterId);
      void adapter?.cancel(active.handle).catch(() => undefined);
    }
    this.ws?.close();
    this.persistRuntimeState();
    this.storage.clearPidFile();
  }

  private async pollQueuedRuns(): Promise<void> {
    const id = this.requireIdentity();
    const res = await this.fetchImpl(`${id.backend_url}/api/v1/runner/queued`, {
      headers: { "X-Kumepo-Runner-Token": id.runner_token },
    });
    if (!res.ok) return;
    const data = (await res.json()) as { runs?: Array<{ id: string }> };
    for (const r of data.runs ?? []) {
      if (this.activeRunIds.has(r.id) || this.activeRunIds.size >= this.maxConcurrentRuns) continue;
      void this.executeSingleRun(r.id).catch((e) =>
        console.error(`[kumepo-runner] Run ${r.id} error:`, e instanceof Error ? e.message : e),
      );
    }
  }

  private async connectWebSocketOnce(id: RunnerIdentityRecord): Promise<void> {
    const ticketRes = await this.fetchImpl(`${id.backend_url}/api/v1/runner/ws-ticket`, {
      method: "POST",
      headers: { "X-Kumepo-Runner-Token": id.runner_token },
    });
    if (!ticketRes.ok) {
      throw new Error(`Failed to fetch WS ticket (HTTP ${ticketRes.status})`);
    }
    const { ticket } = (await ticketRes.json()) as { ticket: string };
    const wsUrl = id.backend_url.replace(/^http/i, "ws") + `/ws?ticket=${encodeURIComponent(ticket)}`;

    await new Promise<void>((resolve, reject) => {
      const sock = new WebSocket(wsUrl);
      this.ws = sock;
      let pingTimer: NodeJS.Timeout | undefined;
      let pongWatchdog: NodeJS.Timeout | undefined;
      const clearTimers = () => {
        if (pingTimer) clearInterval(pingTimer);
        if (pongWatchdog) clearTimeout(pongWatchdog);
      };

      sock.on("open", () => {
        this.wsConnected = true;
        this.lastError = null;
        this.persistRuntimeState();
        console.log(`[kumepo-runner] Connected outbound WSS to ${id.backend_url} (runner=${id.runner_id})`);
        // Catch up any runs queued while asleep or offline
        void this.pollQueuedRuns().catch(() => undefined);

        // Lightweight text "ping" uses Durable Object Hibernation auto-response without waking CPU,
        // paired with an 18s pong watchdog to detect half-open zombie connections after laptop sleep.
        pingTimer = setInterval(() => {
          if (sock.readyState !== WebSocket.OPEN) return;
          sock.send("ping");
          if (pongWatchdog) clearTimeout(pongWatchdog);
          pongWatchdog = setTimeout(() => {
            console.warn("[kumepo-runner] Pong watchdog expired; terminating stale WebSocket to reconnect.");
            sock.terminate();
          }, 18_000);
        }, 45_000);
      });

      sock.on("message", async (raw) => {
        const text = raw.toString("utf8");
        if (pongWatchdog) {
          clearTimeout(pongWatchdog);
          pongWatchdog = undefined;
        }
        this.persistRuntimeState();
        if (text === "pong") return;
        const parsed = parseWsEnvelope(text);
        if (!parsed.ok) return;
        const env = parsed.envelope;

        if (env.type === "task.available" && typeof env.payload.run_id === "string") {
          if (this.activeRunIds.size < this.maxConcurrentRuns) {
            void this.executeSingleRun(env.payload.run_id).catch((e) =>
              console.error(`[kumepo-runner] Run error:`, e instanceof Error ? e.message : e),
            );
          }
        } else if (env.type === "approval.decision") {
          const key = `${env.run_id}:${String(env.payload.tool_call_id ?? "")}`;
          const resolver = this.pendingApprovals.get(key);
          const decision = env.payload.decision as ApprovalDecisionValue | undefined;
          if (resolver && decision) resolver(decision);
        } else if (env.type === "run.cancel" && env.run_id) {
          const active = this.activeHandles.get(env.run_id);
          if (active) {
            const adapter = this.registry.get(active.adapterId);
            await adapter?.cancel(active.handle);
          }
        }
      });

      sock.on("close", (code, reason) => {
        clearTimers();
        this.wsConnected = false;
        this.persistRuntimeState();
        if (code === 4003) {
          this.running = false;
          reject(new Error(`Runner access revoked: ${reason.toString()}`));
        } else {
          resolve();
        }
      });

      sock.on("error", (err) => {
        clearTimers();
        this.wsConnected = false;
        this.persistRuntimeState();
        reject(err);
      });
    });
  }

  private persistRuntimeState(): void {
    const id = this.storage.getIdentity();
    try {
      this.storage.writeRuntimeSnapshot({
        pid: process.pid,
        running: this.running,
        ws_connected: this.wsConnected,
        runner_id: id?.runner_id ?? null,
        backend_url: id?.backend_url ?? null,
        started_at: this.startedAt || new Date().toISOString(),
        last_heartbeat_at: new Date().toISOString(),
        active_runs: Array.from(this.activeRunIds),
        detected_agents: this.detectedAgentsCache,
        last_error: this.lastError,
      });
    } catch {
      // Never crash daemon if runtime snapshot write fails
    }
  }

  private requireIdentity(): RunnerIdentityRecord {
    const id = this.storage.getIdentity();
    if (!id) {
      throw new Error("Runner is not paired yet. Run `kumepo pair --url <BACKEND_URL> --code <PAIR_CODE>` first.");
    }
    return id;
  }
}

export function createTestCapabilitiesPayload(workspaceId: string) {
  return createWsEnvelope("capabilities", workspaceId, { runner: "kumepo" });
}
