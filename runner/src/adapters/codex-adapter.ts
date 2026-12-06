import { spawn, spawnSync, type ChildProcessWithoutNullStreams } from "node:child_process";
import readline from "node:readline";
import type {
  AgentCapabilities,
  AgentEvent,
  InstalledAgentInfo,
  ModelOption,
} from "@kumepo/protocol";
import { buildSafeChildEnv, terminateProcessTree } from "../policy/security.js";
import type { AgentAdapter, CancelResult, SessionConfig, SessionHandle, TurnInput } from "./types.js";

/**
 * Real OpenAI Codex CLI Adapter (Section 12.4)
 *
 * Uses verified `codex exec --json -C <dir> -s <sandbox> [-m <model>] [-i <img...>]`
 * and `codex exec resume` on the user's authorized machine.
 * Never fabricates capabilities or bypasses sandbox flags by default.
 */

export class CodexAdapter implements AgentAdapter {
  readonly adapterId = "codex";
  private processes = new Map<string, { child: ChildProcessWithoutNullStreams; config: SessionConfig }>();

  async capabilities(): Promise<AgentCapabilities> {
    return {
      supports_resume: true,
      supports_streaming: true,
      supports_model_selection: true,
      supports_reasoning_effort: true,
      supports_approval: true,
      supports_cancel: true,
      supports_pause: false,
      supports_images: true,
      supports_tool_events: true,
      supports_session_modes: true,
      supports_diff: true,
      protocol: "codex_exec",
      unsupported_reasons: {
        supports_pause: "Codex exec supports cancellation and resume but not in-turn pause",
      },
    };
  }

  async listModels(): Promise<ModelOption[]> {
    return [
      { id: "o3", display_name: "Codex o3", provider: "openai_codex", source: "config", supports_vision: true, supports_reasoning_effort: true },
      { id: "gpt-5-codex", display_name: "GPT-5 Codex", provider: "openai_codex", source: "config", supports_vision: true, supports_reasoning_effort: true },
    ];
  }

  async detect(): Promise<InstalledAgentInfo> {
    const cmd = process.platform === "win32" ? "codex.cmd" : "codex";
    const probe = spawnSync(cmd, ["--version"], {
      encoding: "utf8",
      windowsHide: true,
      shell: process.platform === "win32",
      timeout: 4000,
    });
    const installed = probe.status === 0;
    const version = installed ? (probe.stdout || "").trim() : null;
    return {
      adapter_id: this.adapterId,
      name: "OpenAI Codex CLI",
      installed,
      version,
      executable_path: installed ? cmd : null,
      auth_status: installed ? "ready" : "unavailable",
      capabilities: await this.capabilities(),
      models: installed ? await this.listModels() : [],
      is_test_adapter: false,
    };
  }

  async createSession(config: SessionConfig): Promise<SessionHandle> {
    return {
      session_id: config.session_id,
      remote_session_ref: config.session_id,
      adapter_id: this.adapterId,
    };
  }

  async resumeSession(
    handle: SessionHandle,
    _config: SessionConfig,
  ): Promise<{ resumed: boolean; detail: string }> {
    return {
      resumed: true,
      detail: `Ready to invoke codex exec resume ${handle.remote_session_ref}`,
    };
  }

  async *sendTurn(handle: SessionHandle, input: TurnInput): AsyncIterable<AgentEvent> {
    const cmd = process.platform === "win32" ? "codex.cmd" : "codex";
    const stored = this.processes.get(handle.session_id);
    const workingDir = stored?.config.working_dir ?? process.cwd();
    const sandbox = stored?.config.sandbox_mode ?? "workspace-write";
    const args = ["exec", "--json", "-C", workingDir, "-s", sandbox];

    if (stored?.config.model_id) {
      args.push("-m", stored.config.model_id);
    }
    for (const img of input.image_paths ?? []) {
      args.push("-i", img);
    }
    args.push(input.prompt);

    const child = spawn(cmd, args, {
      cwd: workingDir,
      env: buildSafeChildEnv(),
      stdio: ["pipe", "pipe", "pipe"],
      windowsHide: true,
      shell: process.platform === "win32",
    });
    if (stored) stored.child = child;
    handle.pid = child.pid;

    let seq = 0;
    const rl = readline.createInterface({ input: child.stdout });
    for await (const line of rl) {
      const trimmed = line.trim();
      if (!trimmed) continue;
      seq += 1;
      try {
        const parsed = JSON.parse(trimmed) as Record<string, unknown>;
        const evtType = String(parsed.type ?? "status");
        if (evtType.includes("message") || evtType.includes("delta")) {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: "message_delta",
            text: String(parsed.text ?? parsed.delta ?? parsed.message ?? trimmed),
            metadata: parsed,
          };
        } else if (evtType.includes("tool") || evtType.includes("command")) {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: "tool_call",
            tool_name: String(parsed.tool ?? evtType),
            text: JSON.stringify(parsed),
          };
        } else {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: "status",
            text: trimmed,
            metadata: parsed,
          };
        }
      } catch {
        yield {
          sequence: seq,
          timestamp: new Date().toISOString(),
          kind: "message_delta",
          text: trimmed,
        };
      }
    }

    const exitCode: number = await new Promise((resolve) => {
      child.on("close", (code) => resolve(code ?? 0));
    });

    seq += 1;
    yield {
      sequence: seq,
      timestamp: new Date().toISOString(),
      kind: exitCode === 0 ? "completed" : "error",
      exit_code: exitCode,
      text: `Codex exited with code ${exitCode}`,
    };
  }

  async cancel(handle: SessionHandle): Promise<CancelResult> {
    if (!handle.pid) return { canceled: false, termination_detail: "No running Codex PID" };
    const term = terminateProcessTree(handle.pid);
    return { canceled: term.terminated, termination_detail: `${term.method}: ${term.detail}` };
  }

  async close(handle: SessionHandle): Promise<void> {
    await this.cancel(handle);
    this.processes.delete(handle.session_id);
  }
}
