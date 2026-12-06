# Kumepo Deployment, Backup/Restore & Troubleshooting Guide

## Deployment (`docs/deployment.md`)

1. Run `npm install && npm run build && npm run test`.
2. Preview Free-tier compliance: `npm run deploy -- --dry-run --free-only`.
3. Authenticate Wrangler with your own Cloudflare account: `npx wrangler login`.
4. Create D1 database (`npx wrangler d1 create kumepo-db`) and set `database_id` in `wrangler.jsonc`.
5. Configure secrets via stdin (never commit `.env` or `.dev.vars`):
   - `KUMEPO_MASTER_KEY` (32-byte base64)
   - `KUMEPO_SESSION_SECRET` (32-byte base64)
   - `KUMEPO_BOOTSTRAP_TOKEN` (one-time high-entropy string)
6. Deploy: `npm run deploy -- --free-only`.
7. Claim initial Owner: `npm run setup -- --url https://<your-worker>.workers.dev --bootstrap-token <TOKEN>`.
8. Verify: `npm run doctor -- --url https://<your-worker>.workers.dev`.

## OAuth Setup (Self-Hosted Per Instance)

Each self-hosted Cloudflare instance registers its own OAuth client credentials:
- **GitHub OAuth App** (Login only, `read:user` scope): Callback `https://<your-worker>/api/v1/auth/github/callback`.
- **Google OIDC Client** (`openid profile email` with PKCE): Callback `https://<your-worker>/api/v1/auth/google/callback`.
- Accounts are uniquely identified by `(provider, issuer, subject)` and never auto-merged by email alone.

## Backup & Restore (`docs/backup-and-restore.md`)

- Export: `KUMEPO_ACCESS_TOKEN=<token> npm run backup -- --url <URL> --workspace-id <WS_ID>` writes versioned JSON + `.sha256`.
- Restore: `KUMEPO_ACCESS_TOKEN=<token> npm run restore -- --file backups/<file>.json --url <URL> --workspace-id <WS_ID>` verifies SHA-256 integrity before restoring.
- **Master Key Protection**: Raw provider keys are never included in JSON backups. Back up `KUMEPO_MASTER_KEY` separately in a password manager; if lost, re-enter provider API keys in Settings.

## Troubleshooting (`docs/troubleshooting.md`)

- **Cloudflare `workers.dev` connectivity issues**: Bind your own custom domain on Cloudflare DNS or verify outbound HTTPS/WSS proxy settings.
- **Runner offline / computer asleep**: Tasks stay durably `queued` in D1 and are automatically claimed when Runner reconnects.
- **Provider 401/429/Timeout**: Raw capture items and screenshots remain safely preserved in Inbox; inspect error badge and retry after fixing key/quota.
- **Android ASR model verification failure**: Delete and re-download the ggml model over Wi-Fi; audio WAV stays preserved locally for manual editing or retry.
