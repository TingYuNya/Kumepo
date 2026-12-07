import { spawn, type ChildProcessWithoutNullStreams } from "node:child_process";
import fs from "node:fs";
import readline from "node:readline";
import type {
  AgentCapabilities,
  AgentEvent,
  InstalledAgentInfo,
  JsonRpcMessage,
  JsonRpcNotification,
  JsonRpcRequest,
  JsonRpcResponse,
  ModelOption,
} from "@kumepo/protocol";
import {
  assertPathWithinAllowedRoot,
  buildSafeChildEnv,
  classifyToolRisk,
  terminateProcessTree,
} from "../policy/security.js";
import type { AgentAdapter, CancelResult, SessionConfig, SessionHandle, TurnInput } from "./types.js";

/**
 * Real ACP (Agent Client Protocol) JSON-RPC 2.0 over stdio Adapter (Section 12.4 & 21)
 *
 * Implements the official ACP lifecycle:
 * - Client -> Agent: initialize, session/new, session/load, session/prompt, session/cancel, session/set_config_option, session/close
 * - Agent -> Client notifications: session/update (agent_thought, agent_message, tool_call, tool_call_update, plan)
 * - Agent -> Client reverse RPC: session/request_permission, fs/read_text_file, fs/write_text_file
 */

interface PendingRpc {
  resolve: (result: unknown) => void;
  reject: (err: Error) => void;
}

interface ActiveAcpProcess {
  child: ChildProcessWithoutNullStreams;
  config: SessionConfig;
  remoteSessionId: string;
  nextRpcId: number;
  pending: Map<number | string, PendingRpc>;
  eventQueue: AgentEvent[];
  eventWaiters: Array<() => void>;
  seq: number;
  done: boolean;
  sessionApprovedTools: Set<string>;
}

export class AcpStdioAdapter implements AgentAdapter {
  readonly adapterId: string;
  private readonly displayName: string;
  private readonly command: string;
  private readonly args: string[];
  private readonly isTestAdapter: boolean;
  private active = new Map<string, ActiveAcpProcess>();

  constructor(opts: {
    adapterId: string;
    displayName: string;
    command: string;
    args: string[];
    isTestAdapter?: boolean;
  }) {
    this.adapterId = opts.adapterId;
    this.displayName = opts.displayName;
    this.command = opts.command;
    this.args = opts.args;
    this.isTestAdapter = opts.isTestAdapter ?? false;
  }

  async capabilities(): Promise<AgentCapabilities> {
    return {
      supports_resume: true,
      supports_streaming: true,
      supports_model_selection: true,
      supports_reasoning_effort: false,
      supports_approval: true,
      supports_cancel: true,
      supports_pause: false,
      supports_images: false,
      supports_tool_events: true,
      supports_session_modes: true,
      supports_diff: true,
      protocol: "acp",
      unsupported_reasons: {
        supports_pause: "ACP v1 supports session/cancel but not mid-turn pause",
        supports_reasoning_effort: "Exposed only when agent declares reasoning config option",
      },
    };
  }

  async listModels(): Promise<ModelOption[]> {
    if (this.isTestAdapter) {
      return [
        {
          id: "acp-test-deterministic-v1",
          display_name: "ACP Reference Test Agent (Local Stdio)",
          provider: "kumepo_test_acp",
          source: "discovered",
          supports_vision: false,
          supports_reasoning_effort: false,
        },
      ];
    }
    return [];
  }

  async detect(): Promise<InstalledAgentInfo> {
    return {
      adapter_id: this.adapterId,
      name: this.displayName,
      installed: true,
      version: this.isTestAdapter ? "1.0.0-test" : "acp-stdio",
      executable_path: this.command,
      auth_status: "ready",
      capabilities: await this.capabilities(),
      models: await this.listModels(),
      is_test_adapter: this.isTestAdapter,
    };
  }

  async createSession(config: SessionConfig): Promise<SessionHandle> {
    const child = spawn(this.command, this.args, {
      cwd: config.working_dir,
      env: buildSafeChildEnv(),
      stdio: ["pipe", "pipe", "pipe"],
      windowsHide: true,
    });

    const proc: ActiveAcpProcess = {
      child,
      config,
      remoteSessionId: "",
      nextRpcId: 1,
      pending: new Map(),
      eventQueue: [],
      eventWaiters: [],
      seq: 0,
      done: false,
      sessionApprovedTools: new Set(),
    };

    const rl = readline.createInterface({ input: child.stdout });
    rl.on("line", (line) => {
      const trimmed = line.trim();
      if (!trimmed) return;
      try {
        const msg = JSON.parse(trimmed) as JsonRpcMessage;
        this.handleIncomingRpc(proc, msg);
      } catch {
        this.pushEvent(proc, { kind: "message_delta", text: trimmed });
      }
    });

    child.stderr.on("data", (chunk: Buffer) => {
      const txt = chunk.toString("utf8").trim();
      if (txt) {
        this.pushEvent(proc, { kind: "status", text: `[stderr] ${txt}` });
      }
    });

    child.on("error", (err) => {
      proc.done = true;
      for (const [, p] of proc.pending) {
        p.reject(new Error(`Failed to spawn ACP agent '${this.command}': ${err.message}`));
      }
      proc.pending.clear();
      this.wakeWaiters(proc);
    });

    child.on("exit", (code) => {
      proc.done = true;
      for (const [, p] of proc.pending) {
        p.reject(new Error(`ACP process exited with code ${code ?? -1}`));
      }
      proc.pending.clear();
      this.wakeWaiters(proc);
    });

    // 1. ACP Handshake: initialize (bounded timeout so hung binaries fail cleanly)
    await this.sendRpc(
      proc,
      "initialize",
      {
        protocolVersion: 1,
        clientInfo: { name: "Kumepo Runner", version: "0.1.0" },
        clientCapabilities: {
          fs: { readTextFile: true, writeTextFile: true },
          terminal: false,
        },
      },
      30_000,
    );

    // 2. ACP Session creation: session/new
    const sessionRes = (await this.sendRpc(
      proc,
      "session/new",
      {
        cwd: config.working_dir,
        mcpServers: [],
      },
      30_000,
    )) as { sessionId?: string };

    const remoteSessionId = sessionRes.sessionId ?? config.session_id;
    proc.remoteSessionId = remoteSessionId;

    if (config.model_id) {
      await this.sendRpc(proc, "session/set_config_option", {
        sessionId: remoteSessionId,
        configId: "model",
        value: config.model_id,
      }).catch(() => {
        // Optional capability on some ACP agents
      });
    }

    this.active.set(config.session_id, proc);
    return {
      session_id: config.session_id,
      remote_session_ref: remoteSessionId,
      adapter_id: this.adapterId,
      pid: child.pid,
    };
  }

  async resumeSession(
    handle: SessionHandle,
    config: SessionConfig,
  ): Promise<{ resumed: boolean; detail: string }> {
    const existing = this.active.get(handle.session_id);
    if (existing && !existing.done) {
      return { resumed: true, detail: "Attached to active ACP stdio session" };
    }
    const recreated = await this.createSession(config);
    const proc = this.active.get(recreated.session_id);
    if (!proc) return { resumed: false, detail: "Failed to initialize ACP process for resume" };
    try {
      await this.sendRpc(proc, "session/load", {
        sessionId: handle.remote_session_ref,
        cwd: config.working_dir,
        mcpServers: [],
      });
      proc.remoteSessionId = handle.remote_session_ref;
      return { resumed: true, detail: `Loaded ACP session ${handle.remote_session_ref}` };
    } catch (err) {
      return {
        resumed: false,
        detail: err instanceof Error ? err.message : "Agent does not support session/load",
      };
    }
  }

  async *sendTurn(handle: SessionHandle, input: TurnInput): AsyncIterable<AgentEvent> {
    const proc = this.active.get(handle.session_id);
    if (!proc) {
      throw new Error(`ACP session '${handle.session_id}' is not active`);
    }

    let turnDone = false;
    let turnError: Error | null = null;

    const promptPromise = this.sendRpc(proc, "session/prompt", {
      sessionId: proc.remoteSessionId,
      prompt: [{ type: "text", text: input.prompt }],
    })
      .then((res) => {
        this.pushEvent(proc, {
          kind: "completed",
          text: typeof res === "object" && res !== null && "stopReason" in res
            ? `Turn completed (${String((res as { stopReason: unknown }).stopReason)})`
            : "Turn completed",
        });
      })
      .catch((err) => {
        turnError = err instanceof Error ? err : new Error(String(err));
        this.pushEvent(proc, { kind: "error", text: turnError.message });
      })
      .finally(() => {
        turnDone = true;
        this.wakeWaiters(proc);
      });

    while (!turnDone || proc.eventQueue.length > 0) {
      while (proc.eventQueue.length > 0) {
        yield proc.eventQueue.shift()!;
      }
      if (!turnDone && !proc.done) {
        await new Promise<void>((resolve) => proc.eventWaiters.push(resolve));
      } else {
        break;
      }
    }

    await promptPromise;
    if (turnError) throw turnError;
  }

  async cancel(handle: SessionHandle): Promise<CancelResult> {
    const proc = this.active.get(handle.session_id);
    if (!proc) return { canceled: false, termination_detail: "No active process for session" };

    // Send cooperative ACP session/cancel notification first
    try {
      this.writeRpc(proc, {
        jsonrpc: "2.0",
        method: "session/cancel",
        params: { sessionId: proc.remoteSessionId },
      });
    } catch {
      // fallback to OS kill
    }

    const term = proc.child.pid
      ? terminateProcessTree(proc.child.pid)
      : { terminated: true, method: "none", detail: "No PID" };
    proc.done = true;
    this.wakeWaiters(proc);
    return {
      canceled: term.terminated,
      termination_detail: `${term.method}: ${term.detail}`,
    };
  }

  async close(handle: SessionHandle): Promise<void> {
    const proc = this.active.get(handle.session_id);
    if (!proc) return;
    try {
      if (!proc.done) {
        await Promise.race([
          this.sendRpc(proc, "session/close", { sessionId: proc.remoteSessionId }).catch(() => undefined),
          new Promise((r) => setTimeout(r, 500)),
        ]);
      }
    } finally {
      if (proc.child.pid && !proc.done) {
        terminateProcessTree(proc.child.pid);
      }
      this.active.delete(handle.session_id);
    }
  }

  private writeRpc(proc: ActiveAcpProcess, msg: JsonRpcMessage): void {
    proc.child.stdin.write(`${JSON.stringify(msg)}\n`);
  }

  private sendRpc(
    proc: ActiveAcpProcess,
    method: string,
    params: Record<string, unknown>,
    timeoutMs?: number,
  ): Promise<unknown> {
    const id = proc.nextRpcId++;
    return new Promise((resolve, reject) => {
      let timer: NodeJS.Timeout | undefined;
      const cleanup = () => {
        if (timer) clearTimeout(timer);
      };
      if (timeoutMs && timeoutMs > 0) {
        timer = setTimeout(() => {
          if (proc.pending.delete(id)) {
            reject(new Error(`ACP RPC '${method}' timed out after ${timeoutMs}ms`));
          }
        }, timeoutMs);
      }
      proc.pending.set(id, {
        resolve: (v) => {
          cleanup();
          resolve(v);
        },
        reject: (e) => {
          cleanup();
          reject(e);
        },
      });
      this.writeRpc(proc, { jsonrpc: "2.0", id, method, params });
    });
  }

  private pushEvent(proc: ActiveAcpProcess, partial: Omit<AgentEvent, "sequence" | "timestamp">): void {
    proc.seq += 1;
    proc.eventQueue.push({
      sequence: proc.seq,
      timestamp: new Date().toISOString(),
      ...partial,
    });
    this.wakeWaiters(proc);
  }

  private wakeWaiters(proc: ActiveAcpProcess): void {
    while (proc.eventWaiters.length > 0) {
      proc.eventWaiters.shift()!();
    }
  }

  private handleIncomingRpc(proc: ActiveAcpProcess, msg: JsonRpcMessage): void {
    // 1. Response to our Client -> Agent request
    if ("id" in msg && !("method" in msg)) {
      const resp = msg as JsonRpcResponse;
      const pending = proc.pending.get(resp.id);
      if (pending) {
        proc.pending.delete(resp.id);
        if (resp.error) {
          pending.reject(new Error(`ACP error ${resp.error.code}: ${resp.error.message}`));
        } else {
          pending.resolve(resp.result);
        }
      }
      return;
    }

    // 2. Notification from Agent (session/update)
    if ("method" in msg && !("id" in msg)) {
      const notif = msg as JsonRpcNotification;
      if (notif.method === "session/update" && notif.params) {
        const update = (notif.params.update ?? notif.params) as Record<string, unknown>;
        const kind = String(update.sessionUpdate ?? update.type ?? "status");
        if (kind === "agent_thought" || kind === "agent_thought_chunk") {
          this.pushEvent(proc, { kind: "thought", text: String(update.text ?? update.content ?? "") });
        } else if (kind === "agent_message" || kind === "agent_message_chunk") {
          this.pushEvent(proc, { kind: "message_delta", text: String(update.text ?? update.content ?? "") });
        } else if (kind === "plan") {
          this.pushEvent(proc, { kind: "plan", text: JSON.stringify(update.entries ?? update) });
        } else if (kind === "tool_call") {
          this.pushEvent(proc, {
            kind: "tool_call",
            tool_call_id: String(update.toolCallId ?? ""),
            tool_name: String(update.title ?? update.toolName ?? "tool"),
            text: String(update.rawInput ?? update.title ?? ""),
          });
        } else if (kind === "tool_call_update") {
          this.pushEvent(proc, {
            kind: "tool_result",
            tool_call_id: String(update.toolCallId ?? ""),
            text: String(update.status ?? update.output ?? ""),
          });
        }
      }
      return;
    }

    // 3. Reverse Request from Agent -> Client (permission & sandboxed fs access)
    if ("method" in msg && "id" in msg) {
      void this.handleReverseRequest(proc, msg as JsonRpcRequest);
    }
  }

  private async handleReverseRequest(proc: ActiveAcpProcess, req: JsonRpcRequest): Promise<void> {
    const params = req.params ?? {};
    try {
      if (req.method === "session/request_permission") {
        const toolCallId = String(params.toolCallId ?? `tc_${req.id}`);
        const toolName = String(params.toolName ?? params.title ?? "tool");
        const scope = String(params.commandOrScope ?? params.description ?? toolName);
        const risk = classifyToolRisk(toolName, scope);

        if (proc.sessionApprovedTools.has(toolName) && risk.risk_level !== "critical") {
          this.writeRpc(proc, {
            jsonrpc: "2.0",
            id: req.id,
            result: { outcome: { outcome: "selected", optionId: "allow_always" } },
          });
          return;
        }

        this.pushEvent(proc, {
          kind: "approval_requested",
          tool_call_id: toolCallId,
          tool_name: toolName,
          risk_level: risk.risk_level,
          text: scope,
        });

        const decision = await proc.config.onApprovalRequest({
          tool_call_id: toolCallId,
          tool_name: toolName,
          command_or_scope: scope,
          risk_level: risk.risk_level,
          reason: risk.reason,
        });

        if (decision === "approve_session") {
          proc.sessionApprovedTools.add(toolName);
        }

        this.pushEvent(proc, {
          kind: "approval_resolved",
          tool_call_id: toolCallId,
          tool_name: toolName,
          text: `Decision: ${decision}`,
        });

        const approved = decision === "approve_once" || decision === "approve_session";
        this.writeRpc(proc, {
          jsonrpc: "2.0",
          id: req.id,
          result: {
            outcome: approved
              ? { outcome: "selected", optionId: decision === "approve_session" ? "allow_always" : "allow_once" }
              : { outcome: "cancelled" },
          },
        });
        return;
      }

      if (req.method === "fs/read_text_file") {
        const target = assertPathWithinAllowedRoot(proc.config.allowed_root, String(params.path ?? ""));
        const full = fs.readFileSync(target, "utf8");
        const startLine = typeof params.line === "number" && params.line >= 1 ? Math.floor(params.line) : null;
        const limit = typeof params.limit === "number" && params.limit > 0 ? Math.floor(params.limit) : null;
        const content =
          startLine !== null || limit !== null
            ? full
                .split(/\r?\n/)
                .slice((startLine ?? 1) - 1, limit !== null ? (startLine ?? 1) - 1 + limit : undefined)
                .join("\n")
            : full;
        this.writeRpc(proc, { jsonrpc: "2.0", id: req.id, result: { content } });
        return;
      }

      if (req.method === "fs/write_text_file") {
        const target = assertPathWithinAllowedRoot(proc.config.allowed_root, String(params.path ?? ""));
        fs.writeFileSync(target, String(params.content ?? ""), "utf8");
        this.writeRpc(proc, { jsonrpc: "2.0", id: req.id, result: { ok: true } });
        return;
      }

      this.writeRpc(proc, {
        jsonrpc: "2.0",
        id: req.id,
        error: { code: -32601, message: `Unsupported client RPC method: ${req.method}` },
      });
    } catch (err) {
      this.writeRpc(proc, {
        jsonrpc: "2.0",
        id: req.id,
        error: { code: -32000, message: err instanceof Error ? err.message : "Client RPC failed" },
      });
    }
  }
}
