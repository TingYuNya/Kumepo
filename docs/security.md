# Security Architecture & Threat Model (`docs/security.md`)

## Threat Matrix & Implemented Controls

| Threat | Mitigation Implemented in Kumepo | Verified Test |
|---|---|---|
| Cross-Workspace Privilege Escalation | Server-side `requireWorkspacePermission()` RBAC matrix + `workspace_id` scoped SQL + DO tenant check | `tests/worker-e2e.test.ts` |
| API Key Theft / Plaintext Exposure | AES-256-GCM AEAD with 96-bit random IV, Worker secret root key, `AAD=instance\|ws\|provider\|ver`, masked hints only | `tests/ai-gateway-security.test.ts`, `tests/worker-e2e.test.ts` |
| Cloud Gateway SSRF / Open Proxy | Pre-registered `provider_id` only, HTTPS required, blocks private/loopback/link-local/metadata IPs, userinfo, non-443 ports, unallowlisted hosts, and 3xx redirects | `tests/ai-gateway-security.test.ts`, `tests/worker-e2e.test.ts` |
| Runner Path Traversal / Symlink Escape | `assertPathWithinAllowedRoot()` resolves `fs.realpathSync()` containment on every file access | `tests/runner-real-acp-e2e.test.ts` |
| Split-Brain Double Agent Execution | Atomic SQL conditional lease (`WHERE status='queued' AND lease_epoch=?`) + `lease_epoch` fencing on event batches | `tests/runner-real-acp-e2e.test.ts` |
| Approval Replay / Escalation | Approvals bound to `(run_id, tool_call_id, lease_epoch, expires_at)` with single-use atomic state update; critical/session approvals require Owner/Admin | `tests/runner-real-acp-e2e.test.ts` |
| Public Feedback Prompt Injection / Data Leak | External reports tagged `[UNTRUSTED_EXTERNAL_FEEDBACK]`, separated from `trusted_project` memory, never auto-trigger privileged agents; opaque token hash lookup returns public replies only | `tests/worker-e2e.test.ts` |
| Active Attachment XSS (SVG/HTML) | Strict MIME allowlist rejects `image/svg+xml`, `text/html`, JS; `X-Content-Type-Options: nosniff`; 512 KiB Free-tier cap | `tests/worker-e2e.test.ts` |
| Cross-Site WebSocket Hijacking (CSWSH) | Single-use 60s WS ticket + Origin check before upgrade; immediate `close(4003)` on member or Runner revocation | `cloud/worker/src/index.ts`, `cloud/durable-objects/src/workspace-hub.ts` |
| Setup Takeover / Bootstrap Replay | High-entropy `KUMEPO_BOOTSTRAP_TOKEN` permanently locked in `instance_settings` upon first Owner claim | `tests/worker-e2e.test.ts` |

## Honest Trust Boundary Notice

- **Cloud Gateway Mode** decrypts user API keys inside the user's self-hosted Cloudflare Worker runtime. It is **not** zero-knowledge end-to-end encryption.
- Users wanting zero cloud exposure of API keys should choose **Device Only** (Android Keystore / iOS Keychain) or **Runner Only** (local workstation / Ollama).
- Git Worktree isolates code diffs from uncommitted work, NOT malicious untrusted code execution. Untrusted external bug reproduction should run inside a user-managed container/VM on the Runner device.
