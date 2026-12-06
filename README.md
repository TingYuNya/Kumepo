<div align="center">
  <img src="./docs/assets/kumepo-hero.svg" alt="Kumepo — Little ideas, big adventures." width="100%" />

  <p>
    <strong>English</strong> · <a href="./README.zh-CN.md">简体中文</a>
  </p>

  <p>
    <a href="./LICENSE"><img src="https://img.shields.io/badge/License-PolyForm--Noncommercial--1.0.0-6B50B0?style=flat-square" alt="License: PolyForm Noncommercial 1.0.0" /></a>
    <img src="https://img.shields.io/badge/Cloudflare-Free_Plan_First-F38020?style=flat-square&logo=cloudflare&logoColor=white" alt="Cloudflare Free Plan" />
    <img src="https://img.shields.io/badge/Protocol-ACP_JSON--RPC_2.0-B7A5ED?style=flat-square" alt="ACP JSON-RPC 2.0" />
    <img src="https://img.shields.io/badge/Node-%3E%3D22.0-339933?style=flat-square&logo=node.js&logoColor=white" alt="Node 22+" />
    <img src="https://img.shields.io/badge/Android-Jetpack_Compose_%2B_Predictive_Back-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android Jetpack Compose" />
    <img src="https://img.shields.io/badge/iOS-SwiftUI_%2B_App_Intents-007AFF?style=flat-square&logo=apple&logoColor=white" alt="iOS SwiftUI" />
  </p>

  <p>
    <a href="#-why-kumepo">Why Kumepo</a> •
    <a href="#-meet-pepo">Meet Pepo</a> •
    <a href="#-architecture">Architecture</a> •
    <a href="#-agent-one-click-deployment-prompt-english">Agent 1-Click Deploy</a> •
    <a href="#-manual-self-hosting-cloudflare-free-plan">Self-Hosting Guide</a> •
    <a href="#-kumepo-runner-cli">Runner CLI</a> •
    <a href="#-security--privacy-boundaries">Security</a> •
    <a href="#-license">License</a>
  </p>
</div>

---

## ✨ Why Kumepo

Most productivity apps stop at checklists, while most AI agent tools lock you into paid cloud sandboxes, VPS subscriptions, or opaque SaaS accounts. **Kumepo** bridges all three layers cleanly in one self-hostable platform:

| Layer | Who It's For | What It Does | Works Without Cloud / AI? |
|---|---|---|---|
| **1. Personal Productivity** | Everyday users & privacy-first thinkers | Instant text, offline voice (`whisper.cpp`), screenshot & link capture, full Todo engine (priorities, tags, smart lists, subtasks, DAG dependencies, DST-safe RFC 5545 RRULE recurrence, Kanban/List, Markdown/CSV/iCal export), home widgets. | **Yes — 100% offline Local Mode.** |
| **2. Remote Personal Dev** | Solo & indie developers | Organize raw captures into editable Todo drafts via your own API keys (Cloud Gateway or local), dispatch tasks from your phone to **Codex / Claude Code / OpenCode / Gemini / ACP** running on your own computer inside isolated **Git Worktrees**, inspect live streaming logs & monospace unified diffs, and approve/deny risky tool calls on mobile. | **Zero VPS, zero paid cloud sandboxes.** |
| **3. Team Collaboration & Bug Triage** | Engineering teams & maintainers | Multi-tenant Workspaces with RBAC (`Owner / Admin / Developer / Member / Guest`), shared Todo lists & projects, long-term project memory, isolated public bug feedback pages (`/f/:slug`), multimodal screenshot Bug -> verification-first Todo DAG, duplicate bug candidate ranking, and versioned JSON DAG workflows. | **Self-hosted on Cloudflare Free Plan.** |

---

## 🐻 Meet Pepo

**Pepo** is Kumepo's original 2D abstract bear mascot (`packages/mascot`). Every animation reflects **truthful live system or Runner state**—never fabricated progress—and respects `prefers-reduced-motion` as well as an optional hide-decorations toggle.

| <img src="./packages/mascot/assets/pepo-idle.svg" width="64" alt="Pepo Idle"/> | <img src="./packages/mascot/assets/pepo-recording.svg" width="64" alt="Pepo Recording"/> | <img src="./packages/mascot/assets/pepo-organizing.svg" width="64" alt="Pepo Organizing"/> | <img src="./packages/mascot/assets/pepo-coding.svg" width="64" alt="Pepo Coding"/> | <img src="./packages/mascot/assets/pepo-verifying.svg" width="64" alt="Pepo Verifying"/> | <img src="./packages/mascot/assets/pepo-approval.svg" width="64" alt="Pepo Approval"/> | <img src="./packages/mascot/assets/pepo-celebrating.svg" width="64" alt="Pepo Celebrating"/> | <img src="./packages/mascot/assets/pepo-offline.svg" width="64" alt="Pepo Offline"/> |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Idle** | **Recording** | **Organizing** | **Coding** | **Verifying** | **Approval** | **Celebrating** | **Offline** |

---

## 🏗 Architecture

**Cloudflare Free Plan First**: `wrangler.jsonc` binds **ONLY** Free-tier primitives — **Workers**, **D1**, **SQLite-backed Durable Objects (`new_sqlite_classes`) with WebSocket Hibernation**, and **Static Assets**. No Cloudflare Containers, no Queues, no VPS, and no mandatory R2.

```mermaid
flowchart TD
  Mobile["Android (Compose + Predictive Back + Whisper ASR) / iOS (SwiftUI)"] <-->|HTTPS / WSS| Worker["Cloudflare Worker Relay (Hono + OpenAPI 3.1)"]
  Web["Web Console & Public Feedback (/f/:slug)"] <-->|HTTPS / WSS| Worker
  Worker <--> D1[("Cloudflare D1 SQLite")]
  Worker <--> DO["WorkspaceHubDO (SQLite DO + WS Hibernation)"]
  Worker --> GW["Optional Cloud AI Gateway (AES-256-GCM + SSRF Guard)"]
  GW --> External["User-Configured External Model APIs"]
  DO <-->|"Outbound WSS Only (No Inbound Ports)"| Runner["Kumepo Runner CLI (User's Computer / Server)"]
  Runner --> Adapters["ACP JSON-RPC 2.0 · Codex · Claude Code · OpenCode · Gemini"]
  Adapters --> Worktree["Authorized Project · Isolated Git Worktree · Local Tests"]
```

### Strict Execution & Cost Boundaries
- **Cloudflare handles**: authentication, durable D1 storage, local-first cursor sync, WebSocket Hibernation real-time relay, and optional Cloud AI Gateway forwarding of user-configured external model APIs.
- **User devices (`Kumepo Runner`) handle**: all Coding Agents, repository writes, shell execution, builds, bug reproduction, and tests—with canonical `realpath` containment and isolated Git Worktrees protecting uncommitted local edits.
- **Target Cloudflare cost**: **\$0/month** within official Cloudflare Free Plan quotas. *(External AI API fees, electricity, optional R2, and app store accounts are separate.)*

---

## 🤖 Agent One-Click Deployment Prompt (English)

Paste this prompt into **Claude Code**, **Codex**, **Gemini CLI**, **Antigravity**, or any coding agent to deploy Kumepo to your own Cloudflare Free account and connect your local coding agents:

```text
Deploy Kumepo from https://github.com/TingYuNya/Kumepo to my own Cloudflare account and connect my local coding agents.
Read README.md, AGENTS.md and the deployment/security documentation first. Inspect the current environment and existing deployment before changing anything.
Use the repository's official, idempotent deployment scripts and default to Cloudflare Free Plan only: Workers, D1 and SQLite-backed Durable Objects with WebSocket Hibernation, plus static assets. Do not provision paid services, cloud containers, VMs or external servers. Do not enable optional R2 or other billable features without my explicit approval.
Cloudflare is a relay, authentication, storage and synchronization service. It may proxy user-configured external model APIs when enabled. All coding agents, repository access, commands, builds, verification and tests must run on my authorized devices. On-device speech transcription stays local when selected.
Detect supported dependencies and installed coding agents. Set up secure secrets, initialize or migrate the database, deploy the Worker and static frontend, configure supported authentication, build or install the Runner, pair the device and verify HTTPS/WebSocket connectivity.
Never expose API keys or tokens in logs or Git. Preserve existing user data and configuration. Ask me for real account authorization, OAuth credentials, elevated privileges or potentially billable/destructive operations only when needed; do not fabricate credentials or bypass authorization.
Run health checks, authentication and synchronization checks, plus a harmless real Runner test in a temporary authorized test project. Do not modify a production repository as a test. Report actual results and manual steps if any check could not be performed.
Return the backend URL, web URL, pairing instructions/QR code, supported agents/models, health status, free-tier usage caveats, and commands for updating, backing up, restoring and uninstalling.
Perform every supported deployment step now. Do not merely describe deployment. Target $0/month Cloudflare infrastructure cost within current free quotas; external model costs are separate.
```

## 🤖 Agent 一键部署 Prompt（中文）

将以下 Prompt 直接发给你的 Coding Agent，即可自主部署到你自己的 Cloudflare 免费套餐账户并连接本机 Coding Agent：

```text
请将 Kumepo（https://github.com/TingYuNya/Kumepo）部署到我自己的 Cloudflare 账户，并连接我电脑上已有的 Coding Agent。
先完整阅读 README.md、AGENTS.md、部署和安全文档，检查现有工程、工具链、账号授权及部署资源。
使用仓库提供的可重复执行部署脚本，默认仅使用 Cloudflare Free Plan 的 Workers、D1、SQLite Durable Objects（WebSocket Hibernation）和静态资源。不购买 VPS、不启用付费容器或必需的 R2 等计费资源。任何可能产生账单、删除数据或提升权限的操作必须先获得我的明确确认。
Cloudflare 只负责认证、中继、同步、存储，以及我明确配置的外部模型 API 调用；Agent、代码修改、命令、构建、测试和 Bug 验证全部在我授权的设备执行。选择端侧语音转写时音频保留在手机端。
自动检测系统环境与可用 Agent，安装依赖，初始化/迁移数据库，安全配置密钥，部署后端和前端，安装 Runner，完成设备配对并验证连接。已有部署必须保留数据、配置和密钥。
不要打印或提交 API Key、token、OAuth secret。需要真实账户授权或凭证时让我完成授权，不要伪造结果。运行健康检查、同步测试、权限检查和无害的真实远程执行测试，不要修改生产仓库来测试。
完成后给出后端 URL、Web URL、配对二维码或配对码、手机连接方法、可用 Agent 和模型、实际测试结果、仍需人工完成的步骤，以及升级、备份、恢复和卸载命令。
现在实际执行可完成的部署步骤，不要只输出教程。目标为 Cloudflare 免费额度内每月零元，外部模型费用另计。
```

---

## 🚀 Manual Self-Hosting (Cloudflare Free Plan)

### Prerequisites
- **Node.js >= 22.0** (uses built-in `node:sqlite`, Web Crypto, ESM) & **npm >= 10**
- **Git** (for isolated Runner Git Worktrees)
- A free **Cloudflare** account

### 1. Clone, Build & Verify Locally
```bash
git clone https://github.com/TingYuNya/Kumepo.git
cd Kumepo
npm install
npm run build
npm run typecheck
npm run test
npm run deploy -- --dry-run --free-only
```

### 2. Provision Free D1 Database & Worker Secrets
```bash
npx wrangler login
npx wrangler d1 create kumepo-db
# Copy the returned database_id into wrangler.jsonc

# Set high-entropy secrets via stdin (never commit secrets or .dev.vars!)
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_MASTER_KEY
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_SESSION_SECRET
node -e "console.log(require('crypto').randomBytes(24).toString('base64url'))" | npx wrangler secret put KUMEPO_BOOTSTRAP_TOKEN
```

### 3. Deploy & Claim Initial Owner
```bash
npm run deploy -- --free-only
npm run setup -- \
  --url https://kumepo-relay.<your-subdomain>.workers.dev \
  --bootstrap-token <YOUR_ONE_TIME_TOKEN> \
  --name "Your Name"
```
> The bootstrap endpoint (`/api/v1/setup/claim`) locks permanently after the first successful Owner claim.

### 4. Configure OAuth Login (Optional)
Each self-hosted instance uses its own OAuth App credentials (never shares a third-party OAuth client):
- **GitHub OAuth App** *(Login only, `read:user`; strictly separated from GitHub App repo access)*:
  - Callback: `https://<your-worker-url>/api/v1/auth/github/callback`
  - Secrets: `GITHUB_OAUTH_CLIENT_ID`, `GITHUB_OAUTH_CLIENT_SECRET`
- **Google OIDC Client** *(PKCE + state + nonce)*:
  - Callback: `https://<your-worker-url>/api/v1/auth/google/callback`
  - Secrets: `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET`

---

## 💻 Kumepo Runner CLI

```bash
# Detect locally installed Coding Agents & real capabilities
npm run runner -- agents

# Run a harmless real ACP JSON-RPC 2.0 + Git Worktree self-test in a temporary directory
npm run runner -- test-run

# Pair this workstation with your self-hosted Kumepo Relay (Ed25519 keypair + 5-min single-use code)
npm run runner -- pair --url https://<your-worker-url> --code <PAIR_CODE> --name "My Workstation"

# Explicitly allowlist a local repository (cloud admins cannot access unapproved directories)
npm run runner -- projects add --project-id <PROJECT_ID> --path /path/to/repo

# Start outbound WSS daemon
npm run runner -- start
```

### Day-2 Operations Commands
| Task | Command |
|---|---|
| Health & Free-tier Diagnostics | `npm run doctor -- --url https://<your-worker-url>` |
| Safe Upgrade | `npm run update` |
| Versioned JSON Backup (+ SHA-256) | `KUMEPO_ACCESS_TOKEN=<tok> npm run backup -- --url <URL> --workspace-id <WS>` |
| Integrity-Checked Restore | `KUMEPO_ACCESS_TOKEN=<tok> npm run restore -- --file backups/<f>.json --url <URL> --workspace-id <WS>` |
| Safe Uninstall (Local Only by Default) | `npm run uninstall:kumepo` |

---

## 📱 Mobile, Web & Ecosystem Modules

| Module | Directory | Tech Stack & Highlights | Build / Status |
|---|---|---|---|
| **Cloudflare Relay** | [`cloud/`](./cloud) | Hono + D1 (`0001_initial_schema.sql`) + `WorkspaceHubDO` SQLite Hibernation + OpenAPI 3.1 (`/api/v1/openapi.json`) | Verified (`wrangler deploy --dry-run`: 122.7 KiB gzip) |
| **Kumepo Runner** | [`runner/`](./runner) | Node 22 SQLite + Ed25519 + Realpath Guard + Git Worktrees + ACP / Codex / Claude / OpenCode / Gemini adapters | Verified (Real ACP E2E & `codex`/`claude` detection) |
| **Web Console** | [`apps/web`](./apps/web) | React 19 + Vite + Live WSS + AI Drafts + Bug Center + Kanban/List + Light/Dark + Pepo | Verified (`vite build`) |
| **Public Feedback** | [`apps/feedback`](./apps/feedback) | Standalone `/f/:slug` form + client EXIF strip & WebP compression + opaque token status check | Verified (`vite build`) |
| **Native Android** | [`apps/android`](./apps/android) | Kotlin + Jetpack Compose + **True Android Predictive Back** (`NavHost` + `PredictiveBackHandler` + `enableOnBackInvokedCallback`) + Foldable Two-Pane + Glance Widgets + Quick Settings Tile + Share Sheet + Offline `whisper.cpp` Model Manager + Keystore | Verified (`gradle testDebugUnitTest assembleDebug`, builds cleanly locally; APK excluded from Git) |
| **Native iOS** | [`apps/ios`](./apps/ios) | SwiftUI + `NavigationStack` + Keychain + `AppIntents` / Siri Shortcuts + `whisper.cpp` bridge | Source & XcodeGen `project.yml` delivered (macOS/Xcode signing pending) |
| **Desktop GUI** | [`apps/desktop`](./apps/desktop) | Tauri v2 companion shell wrapping Web Console + system tray + Runner status bridge | Scaffold delivered |
| **SDK & MCP Server** | [`sdk/`](./sdk) | `@kumepo/sdk` (typed client + extension manifest schema) & `@kumepo/mcp-server` (stdio JSON-RPC 2.0) | Verified (`tsc` + stdio `initialize`/`tools/list`) |

---

## 🔒 Security & Privacy Boundaries

- **Server-Side Tenant Isolation**: Every route, attachment download, D1 query, and WebSocket message enforces `workspace_id` and RBAC permissions.
- **AES-256-GCM Provider Encryption & Rotation**: Cloud Gateway API keys are encrypted at rest with per-record 96-bit IVs, `AAD = instance|workspace|provider|key_version`, and `/providers/rotate-keys` rotation support. Raw keys are never returned or logged.
- **Honest Trust Boundary**: Cloud Gateway decrypts API keys inside your own Cloudflare Worker runtime (it is **not** zero-knowledge E2EE). Choose **Device Only** (Android Keystore / iOS Keychain) or **Runner Only** (local workstation / Ollama) if you never want keys in Cloudflare.
- **SSRF & Open-Proxy Blocking**: Cloud Gateway mandates HTTPS, blocks private/loopback/link-local/cloud-metadata IPs, URL userinfo, non-443 ports, unallowlisted hosts, and 3xx redirects.
- **Runner Containment**: Canonical `fs.realpathSync` allowlist blocks `../`, symlinks, and NTFS junctions; atomic SQL leases prevent split-brain double execution; approvals are bound to `(run_id, tool_call_id, lease_epoch, expires_at)`.
- **Public Feedback Isolation**: External reports are tagged `[UNTRUSTED_EXTERNAL_FEEDBACK]`, isolated from trusted project instructions, and never auto-trigger privileged agents.

---

## 📚 Documentation

- Product Baseline Spec: [`docs/product-spec.md`](./docs/product-spec.md)
- Requirements Traceability Matrix: [`docs/requirements-traceability.md`](./docs/requirements-traceability.md)
- Architecture & ADRs (001–006): [`docs/architecture.md`](./docs/architecture.md) · [`docs/adr/ADR-001-to-006.md`](./docs/adr/ADR-001-to-006.md)
- Brand & Pepo Mascot System: [`docs/brand.md`](./docs/brand.md)
- Cloudflare Free-Tier Capacity Model: [`docs/free-tier.md`](./docs/free-tier.md)
- Agent & Wire Protocol: [`docs/agent-protocol.md`](./docs/agent-protocol.md)
- Security & Threat Model: [`docs/security.md`](./docs/security.md)
- Deployment, Backup/Restore & Troubleshooting: [`docs/deployment.md`](./docs/deployment.md) · [`docs/backup-and-restore.md`](./docs/backup-and-restore.md) · [`docs/troubleshooting.md`](./docs/troubleshooting.md)
- Mobile Integrations & OSS License Audit: [`docs/mobile-integrations.md`](./docs/mobile-integrations.md) · [`docs/oss-research.md`](./docs/oss-research.md)

---

## 📜 License

Kumepo is source-available under the **[PolyForm Noncommercial License 1.0.0](./LICENSE)** (`PolyForm-Noncommercial-1.0.0`):
- **Free for noncommercial use** (personal study, hobby projects, research, and qualifying noncommercial organizations as defined in [`LICENSE`](./LICENSE)).
- **Commercial use requires a separate commercial license** — see [`COMMERCIAL.md`](./COMMERCIAL.md).
- *Note*: PolyForm Noncommercial 1.0.0 is a source-available license, not an OSI-approved open-source license. Third-party attributions and license audits are maintained in [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md).
- Candidate public identifiers (`kumepo/kumepo`, `@kumepo`, `app.kumepo.mobile`) remain candidates until formal trademark/domain/store clearance before public store distribution.
