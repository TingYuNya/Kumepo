#!/usr/bin/env tsx
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

/**
 * Kumepo Safe Uninstall Script (Section 20.2)
 *
 * Default behavior: ONLY stops/clears local Runner state; NEVER deletes Cloudflare cloud data!
 * Cloud deletion requires explicit `--destroy-cloud --confirm-destructive` flags.
 */

const args = process.argv.slice(2);
const destroyCloud = args.includes("--destroy-cloud");
const confirmed = args.includes("--confirm-destructive");

const runnerDir = process.env.KUMEPO_RUNNER_HOME || path.join(os.homedir(), ".kumepo");

console.log("=== Kumepo Uninstall ===");
if (fs.existsSync(runnerDir)) {
  console.log(`[local] Local Kumepo Runner directory found at: ${runnerDir}`);
  console.log("[local] To stop running daemons, press Ctrl+C or stop your configured user service.");
} else {
  console.log("[local] No local Kumepo Runner state found.");
}

if (!destroyCloud) {
  console.log("\n[safe default] Cloud resources (Cloudflare Worker, D1 database, Durable Objects) were NOT modified.");
  console.log("To permanently delete cloud resources, run with `--destroy-cloud --confirm-destructive` after exporting backups.");
  process.exit(0);
}

if (!confirmed) {
  console.error("\n[REFUSED] Cloud destruction requires BOTH `--destroy-cloud` AND `--confirm-destructive`.");
  console.error("Resources that would be removed: Cloudflare Worker `kumepo-relay`, D1 database `kumepo-db`, Durable Object `WorkspaceHubDO`.");
  process.exit(2);
}

console.log("[manual confirmation required] Run the following explicit Wrangler commands to delete your cloud resources:");
console.log("  npx wrangler delete kumepo-relay");
console.log("  npx wrangler d1 delete kumepo-db");
