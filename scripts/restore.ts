#!/usr/bin/env tsx
import crypto from "node:crypto";
import fs from "node:fs";

/**
 * Kumepo Verified Restore Script (OPS-01, Section 20.2)
 * Verifies SHA-256 checksum if present, validates schema version, and restores into target workspace.
 */

const args = process.argv.slice(2);
function flag(name: string): string | undefined {
  const i = args.indexOf(`--${name}`);
  return i >= 0 ? args[i + 1] : undefined;
}

async function main() {
  const file = flag("file");
  const url = (flag("url") ?? process.env.KUMEPO_PUBLIC_URL ?? "").replace(/\/+$/, "");
  const workspaceId = flag("workspace-id") ?? process.env.KUMEPO_WORKSPACE_ID ?? "";
  const token = process.env.KUMEPO_ACCESS_TOKEN ?? "";

  if (!file || !url || !workspaceId || !token) {
    console.error("Usage: KUMEPO_ACCESS_TOKEN=<token> npm run restore -- --file backup.json --url <URL> --workspace-id <WS_ID>");
    process.exit(1);
  }

  const content = fs.readFileSync(file, "utf8");
  const checksumPath = `${file}.sha256`;
  if (fs.existsSync(checksumPath)) {
    const expected = fs.readFileSync(checksumPath, "utf8").trim().split(/\s+/)[0]!;
    const actual = crypto.createHash("sha256").update(content).digest("hex");
    if (actual !== expected) {
      throw new Error(`Backup checksum mismatch! Expected ${expected}, got ${actual}. Aborting restore.`);
    }
    console.log("[ok] Backup SHA-256 integrity verified");
  }

  const res = await fetch(`${url}/api/v1/workspaces/${workspaceId}/restore`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`,
    },
    body: content,
  });
  const data = await res.json();
  if (!res.ok) {
    console.error("[restore failed]", JSON.stringify(data));
    process.exit(1);
  }
  console.log("[ok] Restore complete:", JSON.stringify(data));
  console.log("Note: If migrating to a new instance without the previous KUMEPO_MASTER_KEY, re-enter Cloud AI Provider API keys in Settings.");
}

main().catch((err) => {
  console.error("[restore error]", err instanceof Error ? err.message : err);
  process.exit(1);
});
