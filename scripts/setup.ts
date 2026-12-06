#!/usr/bin/env tsx
/**
 * Kumepo Initial Setup Helper (Section 20.2)
 * Claims initial Owner using one-time bootstrap token and prints Runner pairing command.
 */

const args = process.argv.slice(2);
function getFlag(name: string): string | undefined {
  const i = args.indexOf(`--${name}`);
  return i >= 0 ? args[i + 1] : undefined;
}

async function main() {
  const url = (getFlag("url") ?? process.env.KUMEPO_PUBLIC_URL ?? "http://127.0.0.1:8787").replace(/\/+$/, "");
  const token = getFlag("bootstrap-token") ?? process.env.KUMEPO_BOOTSTRAP_TOKEN;
  const name = getFlag("name") ?? "Owner";
  const workspaceName = getFlag("workspace") ?? "Kumepo Personal Space";

  if (!token) {
    console.error("Usage: npm run setup -- --url <BACKEND_URL> --bootstrap-token <TOKEN> [--name Owner]");
    process.exit(1);
  }

  const res = await fetch(`${url}/api/v1/setup/claim`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      bootstrap_token: token,
      display_name: name,
      workspace_name: workspaceName,
    }),
  });
  const data = (await res.json()) as Record<string, unknown>;
  if (!res.ok) {
    console.error("[setup failed]", JSON.stringify(data));
    process.exit(1);
  }

  const ws = data.workspace as { id: string; name: string };
  const accessToken = String(data.access_token ?? "");
  const pairRes = await fetch(`${url}/api/v1/workspaces/${ws.id}/devices/pair`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${accessToken}`,
    },
    body: JSON.stringify({ device_name: "Primary Developer Computer" }),
  });
  const pair = (await pairRes.json()) as { pairing_code?: string; expires_at?: string };

  console.log("Kumepo Owner initialized successfully!");
  console.log(`  Backend URL:   ${url}`);
  console.log(`  Workspace ID:  ${ws.id} (${ws.name})`);
  console.log(`  Runner Pair:   kumepo pair --url ${url} --code ${pair.pairing_code ?? "<CODE>"}`);
  console.log(`  Expires At:    ${pair.expires_at ?? "5m"}`);
  console.log("  Note: Access token was NOT printed to logs for security.");
}

main().catch((err) => {
  console.error("[setup error]", err instanceof Error ? err.message : err);
  process.exit(1);
});
