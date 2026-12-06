# Security Policy — Kumepo

## Security Architecture Summary

Kumepo enforces defense-in-depth across its Cloudflare Relay, Cloud AI Gateway, native mobile apps, Web console, Public Feedback endpoint, and local Kumepo Runner:

1. **Tenant & Workspace Isolation**: Every API route, D1 query, attachment download, and Durable Object WebSocket event enforces server-side authentication and `workspace_id` + RBAC/ACL verification.
2. **Encrypted Provider Credentials (Cloud Gateway)**: User-supplied API keys for Cloud Gateway mode are encrypted with **AES-256-GCM** using a high-entropy Worker secret master key (`KUMEPO_MASTER_KEY`), per-record random 96-bit IV/nonce, key version tracking, and Additional Authenticated Data (`AAD = instance|workspace_id|provider_id|key_version`). Only ciphertext is stored in D1. Raw keys are never returned to clients, never logged, and never injected into Agent prompts.
3. **Honest Trust Boundary**: Because Cloud Gateway decrypts keys inside your Cloudflare Worker runtime, Cloud Gateway is **not** zero-knowledge end-to-end encryption. Users seeking zero-cloud key exposure can choose `Device Only` (Android Keystore / iOS Keychain) or `Runner Only` (local device credential store).
4. **SSRF & Open-Proxy Prevention**: Cloud AI Gateway only calls pre-registered `provider_id` endpoints over HTTPS, rejects URL userinfo, non-443 ports, private/loopback/link-local/metadata IP ranges, and unsafe HTTP redirects. Local `localhost`/LAN LLM endpoints (e.g., Ollama / LM Studio) are routed strictly through local Runner mode.
5. **Local Runner Execution Boundary**:
   - Outbound WSS only — no inbound public ports required.
   - Ed25519 device identity pairing with short-lived pairing codes and revocable tokens.
   - Local canonical realpath allowlist prevents symlink, junction, and `..` path traversal escapes.
   - Git Worktree isolation protects uncommitted user changes; external untrusted feedback tests require explicit user-managed container/VM isolation.
   - High-risk tools (destructive commands, pushes, secret access, deploys) require explicit approval bound to `(run_id, tool_call_id, lease_epoch, expires_at)`.
6. **Public Feedback Isolation & Prompt Injection Defense**: Public feedback pages (`/f/:slug`) cannot enumerate private projects, tasks, or other reporters' data. All external bug reports, OCR text, and uploaded logs are tagged as untrusted user data separated from trusted project instructions.

## Reporting a Vulnerability

Please do **not** open public issues for security vulnerabilities. Report suspected vulnerabilities privately to `<SECURITY_CONTACT_EMAIL>` *(placeholder prior to public release)* with reproduction steps, affected component, and impact assessment.

## Secrets Hygiene

Never commit `.env`, `.dev.vars`, OAuth secrets, API keys, private keys, raw audio recordings, or unredacted database backups. See `docs/security.md` for the full threat model and audit checklist.
