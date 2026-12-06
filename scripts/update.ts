#!/usr/bin/env tsx
import { spawnSync } from "node:child_process";

/**
 * Kumepo Safe Upgrade Script (Section 20.2)
 * Runs pre-checks -> build -> idempotent deploy -> post-deploy doctor verification.
 */

const passthrough = process.argv.slice(2);
function run(cmd: string, args: string[]) {
  const r = spawnSync(cmd, args, { stdio: "inherit", shell: process.platform === "win32" });
  if (r.status !== 0) process.exit(r.status ?? 1);
}

console.log("=== Kumepo Safe Update ===");
console.log("Reminder: Run `npm run backup` before applying irreversible schema upgrades.");
run("npm", ["run", "typecheck"]);
run("npm", ["run", "test"]);
run("npm", ["run", "deploy", "--", "--free-only", ...passthrough]);
run("npm", ["run", "doctor"]);
