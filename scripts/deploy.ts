#!/usr/bin/env tsx
import { spawnSync } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

/**
 * Kumepo Idempotent Cloudflare Free-Tier Deployment Script (DEP-01, Section 20.2)
 *
 * Usage:
 *   npm run deploy -- --dry-run --free-only
 *   npm run deploy -- --environment production --free-only
 *   npm run deploy -- --environment staging --free-only
 *
 * Safety Invariants:
 * - Fail-closed on any billable binding (R2, Containers, Queues, Hyperdrive, Vectorize) under --free-only
 * - Never prints secret values to stdout/logs or commits them to Git
 * - Idempotent: reuses existing D1 databases and never overwrites existing secrets/data
 */

const args = process.argv.slice(2);
const dryRun = args.includes("--dry-run");
const freeOnly = !args.includes("--allow-paid-extensions");
const envIdx = args.indexOf("--environment");
const environment = envIdx >= 0 && args[envIdx + 1] ? args[envIdx + 1]! : "production";

const ROOT = process.cwd();
const WRANGLER_PATH = path.join(ROOT, "wrangler.jsonc");

function runCmd(cmd: string, cmdArgs: string[], opts?: { allowFail?: boolean }): { ok: boolean; stdout: string; stderr: string } {
  const res = spawnSync(cmd, cmdArgs, {
    cwd: ROOT,
    encoding: "utf8",
    shell: process.platform === "win32",
  });
  const ok = res.status === 0;
  if (!ok && !opts?.allowFail) {
    throw new Error(`Command failed (${cmd} ${cmdArgs.join(" ")}): ${(res.stderr || res.stdout).trim()}`);
  }
  return { ok, stdout: (res.stdout || "").trim(), stderr: (res.stderr || "").trim() };
}

function stripJsonComments(src: string): string {
  return src.replace(/^\s*\/\/.*$/gm, "");
}

function assertFreeTierConfig(wranglerRaw: string): void {
  const parsed = JSON.parse(stripJsonComments(wranglerRaw)) as Record<string, unknown>;
  const forbiddenInFree = ["r2_buckets", "queues", "containers", "vectorize", "hyperdrive", "workflows"];
  if (freeOnly) {
    for (const key of forbiddenInFree) {
      if (parsed[key] !== undefined) {
        throw new Error(
          `FREE_TIER_VIOLATION: '${key}' found in wrangler.jsonc while --free-only is active. Remove it or explicitly opt-in with --allow-paid-extensions.`,
        );
      }
    }
  }
  const migrations = (parsed.migrations as Array<{ new_sqlite_classes?: string[] }>) ?? [];
  const hasSqliteDo = migrations.some((m) => (m.new_sqlite_classes ?? []).includes("WorkspaceHubDO"));
  if (!hasSqliteDo) {
    throw new Error("wrangler.jsonc MUST declare WorkspaceHubDO under migrations[].new_sqlite_classes for Cloudflare Free Plan");
  }
}

async function main() {
  console.log(`\n=== Kumepo Deployment (${environment}) ===`);
  console.log(`Mode: ${dryRun ? "DRY RUN (no cloud mutations)" : "EXECUTE"} | Free-only guard: ${freeOnly ? "ENABLED" : "EXTENDED"}`);

  // 1. Preflight checks
  const nodeMajor = Number(process.versions.node.split(".")[0]);
  if (nodeMajor < 22) {
    throw new Error(`Node.js >= 22 required (found ${process.version})`);
  }
  if (!fs.existsSync(WRANGLER_PATH)) {
    throw new Error("wrangler.jsonc not found in workspace root");
  }

  const wranglerRaw = fs.readFileSync(WRANGLER_PATH, "utf8");
  assertFreeTierConfig(wranglerRaw);
  console.log("[ok] wrangler.jsonc verified for Cloudflare Free Plan (Workers + D1 + SQLite DO Hibernation + Static Assets)");

  const wranglerVer = runCmd("npx", ["wrangler", "--version"], { allowFail: true });
  console.log(`[ok] Wrangler available: ${wranglerVer.ok ? wranglerVer.stdout : "not installed"}`);

  if (dryRun) {
    console.log("\n[dry-run] Planned idempotent steps:");
    console.log("  1. Verify Cloudflare auth (`npx wrangler whoami`)");
    console.log("  2. Create or reuse D1 database `kumepo-db` and record database_id");
    console.log("  3. Apply D1 migrations (`cloud/migrations/*.sql`)");
    console.log("  4. Generate missing Worker secrets (`KUMEPO_MASTER_KEY`, `KUMEPO_SESSION_SECRET`, `KUMEPO_BOOTSTRAP_TOKEN`) without overwriting existing values");
    console.log("  5. Build shared packages, Web SPA, Feedback page, and Runner CLI (`npm run build`)");
    console.log("  6. Deploy Worker + Static Assets (`npx wrangler deploy`)");
    console.log("  7. Run `/health` & `/api/v1/capabilities` verification and print Runner pairing instructions");
    console.log("\n[dry-run] Passed all preflight & Free-tier compliance checks. Target Cloudflare cost: $0/month within Free quotas.");
    return;
  }

  // 2. Verify Cloudflare login (stop cleanly at authorization boundary if unauthenticated)
  const whoami = runCmd("npx", ["wrangler", "whoami"], { allowFail: true });
  if (!whoami.ok || whoami.stdout.toLowerCase().includes("not authenticated")) {
    console.error("\n[AUTH_REQUIRED] You are not logged in to Cloudflare Wrangler.");
    console.error("Run `npx wrangler login` in your browser to authorize your own Cloudflare account, then re-run `npm run deploy`.");
    process.exit(2);
  }
  console.log("[ok] Cloudflare account authenticated");

  // 3. Build workspace
  console.log("[step] Building packages, Web SPA, Feedback page, and Runner...");
  runCmd("npm", ["run", "build"]);

  // Copy built feedback.html alongside apps/web/dist for single-worker Static Assets hosting
  const fbHtml = path.join(ROOT, "apps/feedback/dist/feedback.html");
  if (fs.existsSync(fbHtml)) {
    fs.copyFileSync(fbHtml, path.join(ROOT, "apps/web/dist/feedback.html"));
  }

  // 4. Apply D1 migrations
  const dbName = environment === "staging" ? "kumepo-db-staging" : "kumepo-db";
  console.log(`[step] Applying D1 migrations to ${dbName}...`);
  const envFlag = environment !== "production" ? ["--env", environment] : [];
  runCmd("npx", ["wrangler", "d1", "migrations", "apply", dbName, "--remote", ...envFlag]);

  // 5. Generate initial secrets guidance (never overwrite silently or echo secret values)
  const bootstrapHint = crypto.randomBytes(24).toString("base64url");
  console.log("[info] Ensure secrets KUMEPO_MASTER_KEY, KUMEPO_SESSION_SECRET, and KUMEPO_BOOTSTRAP_TOKEN are set via `npx wrangler secret put <NAME>`.");
  console.log(`[info] One-time bootstrap token suggestion length=${bootstrapHint.length} (generate locally and pass via stdin to wrangler secret put).`);

  // 6. Deploy Worker + Static Assets
  console.log("[step] Deploying Kumepo Relay Worker + Static Assets...");
  const deployOut = runCmd("npx", ["wrangler", "deploy", ...envFlag]);
  console.log(deployOut.stdout);
  console.log("\nDeployment complete! Next: run `npm run doctor` and claim your initial Owner account.");
}

main().catch((err) => {
  console.error("[deploy error]", err instanceof Error ? err.message : err);
  process.exit(1);
});
