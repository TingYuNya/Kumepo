#!/usr/bin/env tsx
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";

/**
 * Kumepo Diagnostics Tool (`npm run doctor`) (Section 20.2)
 * Checks toolchain, Free-tier wrangler config, D1 migrations, remote /health,
 * installed coding agents, and secret hygiene (NEVER prints secret values).
 */

const ROOT = process.cwd();
const urlArgIdx = process.argv.indexOf("--url");
const targetUrl = urlArgIdx >= 0 ? process.argv[urlArgIdx + 1] : process.env.KUMEPO_PUBLIC_URL;

function checkCmd(cmd: string, args: string[]): { available: boolean; version: string } {
  const res = spawnSync(cmd, args, { encoding: "utf8", shell: process.platform === "win32", timeout: 4000 });
  return { available: res.status === 0, version: (res.stdout || "").trim().split(/\r?\n/)[0] ?? "" };
}

async function main() {
  const report: Record<string, unknown> = {
    checked_at: new Date().toISOString(),
    node: process.version,
    platform: `${process.platform}-${process.arch}`,
  };

  // 1. Wrangler & Free-tier config check
  const wranglerPath = path.join(ROOT, "wrangler.jsonc");
  if (fs.existsSync(wranglerPath)) {
    const raw = fs.readFileSync(wranglerPath, "utf8").replace(/^\s*\/\/.*$/gm, "");
    const cfg = JSON.parse(raw) as Record<string, unknown>;
    const paidKeys = ["r2_buckets", "queues", "containers", "vectorize"].filter((k) => cfg[k] !== undefined);
    report.wrangler_config = {
      present: true,
      free_tier_clean: paidKeys.length === 0,
      paid_bindings_detected: paidKeys,
    };
  } else {
    report.wrangler_config = { present: false };
  }

  // 2. D1 Migrations present
  const migDir = path.join(ROOT, "cloud/migrations");
  const migrations = fs.existsSync(migDir) ? fs.readdirSync(migDir).filter((f) => f.endsWith(".sql")) : [];
  report.migrations = migrations;

  // 3. Installed Coding Agents
  report.local_coding_agents = {
    codex: checkCmd("codex", ["--version"]),
    claude: checkCmd("claude", ["--version"]),
    opencode: checkCmd("opencode", ["--version"]),
    gemini: checkCmd("gemini", ["--version"]),
    git: checkCmd("git", ["--version"]),
  };

  // 4. Local secret presence check (boolean only — NEVER logs values!)
  report.local_env_secrets_present = {
    KUMEPO_MASTER_KEY: Boolean(process.env.KUMEPO_MASTER_KEY),
    KUMEPO_SESSION_SECRET: Boolean(process.env.KUMEPO_SESSION_SECRET),
    GITHUB_OAUTH_CLIENT_ID: Boolean(process.env.GITHUB_OAUTH_CLIENT_ID),
    GOOGLE_OAUTH_CLIENT_ID: Boolean(process.env.GOOGLE_OAUTH_CLIENT_ID),
  };

  // 5. Optional live endpoint check
  if (targetUrl) {
    const base = targetUrl.replace(/\/+$/, "");
    try {
      const [h, cap] = await Promise.all([
        fetch(`${base}/health`).then((r) => r.json()),
        fetch(`${base}/api/v1/capabilities`).then((r) => r.json()),
      ]);
      report.remote_relay = { url: base, reachable: true, health: h, capabilities: cap };
    } catch (err) {
      report.remote_relay = {
        url: base,
        reachable: false,
        error: err instanceof Error ? err.message : "Unreachable",
      };
    }
  }

  console.log(JSON.stringify(report, null, 2));
}

main().catch((err) => {
  console.error("[doctor error]", err);
  process.exit(1);
});
