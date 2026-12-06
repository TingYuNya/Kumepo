import { spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import type { InstalledAgentInfo } from "@kumepo/protocol";
import { AcpStdioAdapter } from "./acp-adapter.js";
import { ClaudeCodeAdapter } from "./claude-adapter.js";
import { CodexAdapter } from "./codex-adapter.js";
import type { AgentAdapter } from "./types.js";

/**
 * Kumepo Runner Adapter Registry (Section 12.4)
 *
 * Auto-detects real installed Coding Agents on the user's machine (`codex`, `claude`, `opencode`, `gemini`)
 * with honest capability reporting (never fakes installed status).
 */

function probeCli(cmd: string): { installed: boolean; version: string | null } {
  const res = spawnSync(cmd, ["--version"], {
    encoding: "utf8",
    windowsHide: true,
    shell: process.platform === "win32",
    timeout: 3000,
  });
  return {
    installed: res.status === 0,
    version: res.status === 0 ? (res.stdout || "").trim() : null,
  };
}

export class AdapterRegistry {
  private adapters = new Map<string, AgentAdapter>();

  constructor(opts?: { enableTestAcpAdapter?: boolean }) {
    this.register(new CodexAdapter());
    this.register(new ClaudeCodeAdapter());

    // OpenCode via ACP stdio if installed
    const ocCmd = process.platform === "win32" ? "opencode.cmd" : "opencode";
    const ocProbe = probeCli(ocCmd);
    if (ocProbe.installed) {
      this.register(
        new AcpStdioAdapter({
          adapterId: "opencode",
          displayName: "OpenCode (ACP)",
          command: ocCmd,
          args: ["acp"],
        }),
      );
    }

    // Gemini CLI via ACP stdio if installed
    const gmCmd = process.platform === "win32" ? "gemini.cmd" : "gemini";
    const gmProbe = probeCli(gmCmd);
    if (gmProbe.installed) {
      this.register(
        new AcpStdioAdapter({
          adapterId: "gemini_cli",
          displayName: "Gemini CLI (ACP)",
          command: gmCmd,
          args: ["--experimental-acp"],
        }),
      );
    }

    if (opts?.enableTestAcpAdapter) {
      const currentDir = path.dirname(fileURLToPath(import.meta.url));
      const compiledPath = path.resolve(currentDir, "../../dist/adapters/test-acp-agent.js");
      const siblingCompiled = path.join(currentDir, "test-acp-agent.js");
      const scriptPath = fs.existsSync(siblingCompiled) ? siblingCompiled : compiledPath;
      this.register(
        new AcpStdioAdapter({
          adapterId: "acp_test",
          displayName: "Kumepo ACP Test Agent [TEST]",
          command: process.execPath,
          args: [scriptPath],
          isTestAdapter: true,
        }),
      );
    }
  }

  register(adapter: AgentAdapter): void {
    this.adapters.set(adapter.adapterId, adapter);
  }

  get(adapterId: string): AgentAdapter | undefined {
    return this.adapters.get(adapterId);
  }

  async detectAll(): Promise<InstalledAgentInfo[]> {
    const out: InstalledAgentInfo[] = [];
    for (const adapter of this.adapters.values()) {
      out.push(await adapter.detect());
    }
    return out;
  }
}
