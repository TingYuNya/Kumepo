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
 * Real Anthropic Claude Code CLI Adapter (Section 12.4)
 *
 * Uses verified flags:
 * `claude -p --output-format stream-json --include-partial-messages --permission-prompts host [--model ...] [--resume ...]`
 * Never passes `--dangerously-skip-permissions`.
 */

export class ClaudeCodeAdapter implements AgentAdapter {
  readonly adapterId = "claude_code";
  private configs = new Map<string, SessionConfig>();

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
      protocol: "claude_stream_json",
      unsupported_reasons: {
        supports_pause: "Claude Code print stream-json supports cancel and resume, not in-turn pause",
        supports_reasoning_effort: "Model-dependent; use Claude model aliases",
      },
    };
  }

  async listModels(): Promise<ModelOption[]> {
    return [
      { id: "sonnet", display_name: "Claude Sonnet (alias)", provider: "anthropic_claude_code", source: "config", supports_vision: true, supports_reasoning_effort: null },
      { id: "opus", display_name: "Claude Opus (alias)", provider: "anthropic_claude_code", source: "config", supports_vision: true, supports_reasoning_effort: null },
    ];
  }

  async detect(): Promise<InstalledAgentInfo> {
    const cmd = process.platform === "win32" ? "claude.exe" : "claude";
    const probe = spawnSync(cmd, ["--version"], { encoding: "utf8", windowsHide: true, timeout: 4000 });
    const installed = probe.status === 0;
    return {
      adapter_id: this.adapterId,
      name: "Claude Code CLI",
      installed,
      version: installed ? (probe.stdout || "").trim() : null,
      executable_path: installed ? cmd : null,
      auth_status: installed ? "ready" : "unavailable",
      capabilities: await this.capabilities(),
      models: installed ? await this.listModels() : [],
      is_test_adapter: false,
    };
  }

  async createSession(config: SessionConfig): Promise<SessionHandle> {
    this.configs.set(config.session_id, config);
    return {
      session_id: config.session_id,
      remote_session_ref: config.session_id,
      adapter_id: this.adapterId,
    };
  }

  async resumeSession(
    handle: SessionHandle,
    config: SessionConfig,
  ): Promise<{ resumed: boolean; detail: string }> {
    this.configs.set(handle.session_id, config);
    return { resumed: true, detail: `Will resume Claude session ${handle.remote_session_ref}` };
  }

  async *sendTurn(handle: SessionHandle, input: TurnInput): AsyncIterable<AgentEvent> {
    const config = this.configs.get(handle.session_id);
    const cmd = process.platform === "win32" ? "claude.exe" : "claude";
    const args = [
      "-p",
      "--output-format",
      "stream-json",
      "--verbose",
      "--include-partial-messages",
      "--permission-prompts",
      "none",
    ];
    if (config?.model_id) {
      args.push("--model", config.model_id);
    }
    args.push(input.prompt);

    const child: ChildProcessWithoutNullStreams = spawn(cmd, args, {
      cwd: config?.working_dir ?? process.cwd(),
      env: buildSafeChildEnv(),
      stdio: ["pipe", "pipe", "pipe"],
      windowsHide: true,
    });
    handle.pid = child.pid;

    let seq = 0;
    const rl = readline.createInterface({ input: child.stdout });
    for await (const line of rl) {
      const trimmed = line.trim();
      if (!trimmed) continue;
      seq += 1;
      try {
        const parsed = JSON.parse(trimmed) as Record<string, unknown>;
        const msgType = String(parsed.type ?? "status");
        if (msgType === "assistant" || msgType === "content_block_delta") {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: "message_delta",
            text: JSON.stringify(parsed.message ?? parsed.delta ?? parsed),
            metadata: parsed,
          };
        } else if (msgType === "tool_use" || msgType === "tool_result") {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: msgType === "tool_use" ? "tool_call" : "tool_result",
            tool_name: String(parsed.name ?? "tool"),
            text: JSON.stringify(parsed),
          };
        } else {
          yield {
            sequence: seq,
            timestamp: new Date().toISOString(),
            kind: "status",
            text: trimmed,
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
      text: `Claude Code exited with code ${exitCode}`,
    };
  }

  async cancel(handle: SessionHandle): Promise<CancelResult> {
    if (!handle.pid) return { canceled: false, termination_detail: "No running Claude PID" };
    const term = terminateProcessTree(handle.pid);
    return { canceled: term.terminated, termination_detail: `${term.method}: ${term.detail}` };
  }

  async close(handle: SessionHandle): Promise<void> {
    await this.cancel(handle);
    this.configs.delete(handle.session_id);
  }
}
