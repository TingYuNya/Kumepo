#!/usr/bin/env tsx
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

/**
 * Kumepo Workspace Backup Script (OPS-01, Section 20.2)
 * Exports versioned workspace data + SHA-256 checksum. Never exports raw API keys.
 */

const args = process.argv.slice(2);
function flag(name: string): string | undefined {
  const i = args.indexOf(`--${name}`);
  return i >= 0 ? args[i + 1] : undefined;
}

async function main() {
  const url = (flag("url") ?? process.env.KUMEPO_PUBLIC_URL ?? "").replace(/\/+$/, "");
  const workspaceId = flag("workspace-id") ?? process.env.KUMEPO_WORKSPACE_ID ?? "";
  const token = process.env.KUMEPO_ACCESS_TOKEN ?? "";
  const outPath = flag("out") ?? path.join(process.cwd(), "backups", `kumepo-${workspaceId}-${Date.now()}.json`);

  if (!url || !workspaceId || !token) {
    console.error("Usage: KUMEPO_ACCESS_TOKEN=<token> npm run backup -- --url <URL> --workspace-id <WS_ID> [--out file.json]");
    process.exit(1);
  }

  const res = await fetch(`${url}/api/v1/workspaces/${workspaceId}/export`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!res.ok) {
    console.error(`Backup export failed: HTTP ${res.status}`);
    process.exit(1);
  }
  const text = await res.text();
  const sha256 = crypto.createHash("sha256").update(text).digest("hex");

  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, text, "utf8");
  fs.writeFileSync(`${outPath}.sha256`, `${sha256}  ${path.basename(outPath)}\n`, "utf8");

  console.log(`Backup written: ${outPath}`);
  console.log(`SHA-256:        ${sha256}`);
  console.log("Reminder: Protect your Worker secret KUMEPO_MASTER_KEY separately; raw AI provider keys are not included in JSON backups.");
}

main().catch((err) => {
  console.error("[backup error]", err);
  process.exit(1);
});
