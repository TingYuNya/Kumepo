# Kumepo Backup & Restore Guide

## Exporting a Workspace Backup

```bash
KUMEPO_ACCESS_TOKEN=<access_token> npm run backup -- \
  --url https://<your-worker>.workers.dev \
  --workspace-id <WORKSPACE_ID>
```

Outputs:
- `backups/kumepo-<ws>-<timestamp>.json` (schema v1: workspace settings, projects, todo lists, capture items, tasks, task dependencies, bug reports, project memory, workflows)
- `backups/kumepo-<ws>-<timestamp>.json.sha256` (SHA-256 integrity manifest)

## Master Key & Credential Security

- Cloud AI Gateway provider secrets are encrypted with `KUMEPO_MASTER_KEY` inside D1 and are **excluded** from JSON exports.
- Store `KUMEPO_MASTER_KEY` separately in a secure password manager or offline vault.
- When restoring into a brand-new Cloudflare Worker with a different `KUMEPO_MASTER_KEY`, re-enter provider API keys in **Settings -> AI Providers**.

## Verifying & Restoring into an Isolated Workspace

```bash
KUMEPO_ACCESS_TOKEN=<access_token> npm run restore -- \
  --file backups/kumepo-<ws>-<timestamp>.json \
  --url https://<target-worker>.workers.dev \
  --workspace-id <TARGET_WORKSPACE_ID>
```

The restore script verifies the `.sha256` digest automatically and aborts if corrupted.
