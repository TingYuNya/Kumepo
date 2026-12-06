# kumepo.

**Little ideas, big adventures.** · **让每一个小小的灵感，都有发生的可能。**

**Kumepo** is a local-first AI inspiration capture, full-featured Todo engine, multimodal Bug triage workbench, and remote Coding Agent collaboration platform designed to run on the **Cloudflare Free Plan** by default, while keeping all Coding Agents, repository writes, shell execution, builds, and tests strictly on **user-authorized computers** via **Kumepo Runner**.

- **Brand & Mascot**: Kumepo (`kumepo.`), featuring **Pepo**, an original 2D abstract bear whose 8 states strictly mirror real runtime activity.
- **License**: [PolyForm Noncommercial License 1.0.0](./LICENSE) (`PolyForm-Noncommercial-1.0.0`, source-available, free for noncommercial use; commercial use requires a separate license — see [`COMMERCIAL.md`](./COMMERCIAL.md)). *Note: PolyForm Noncommercial 1.0.0 is source-available, not OSI-approved open source.*
- **Candidate Public Identifiers**: `kumepo/kumepo`, `@kumepo`, and `app.kumepo.mobile` are candidate development identifiers pending formal trademark/domain/store clearance before public distribution.

---

## Core Architecture (Cloudflare Free Plan Default)

- **Cloudflare Relay (`cloud/worker`, `cloud/migrations`, `cloud/durable-objects`)**: Workers + D1 + SQLite-backed Durable Objects (`new_sqlite_classes`) with WebSocket Hibernation + Static Assets. Handles auth, local-first sync, durable storage, real-time relay, and optional **Cloud AI Gateway** (AES-256-GCM encrypted user API keys with SSRF defense).
- **Zero Forced Paid Infrastructure**: No Cloudflare Containers, no paid sandboxes, no mandatory R2, no Queues, and no VPS required. Target Cloudflare infrastructure cost is **\$0/month** within official Cloudflare free quotas (external model API costs are separate).
- **Kumepo Runner (`runner/`)**: Local CLI (`kumepo`) connecting outbound over HTTPS/WSS to your self-hosted Cloudflare Relay. Runs real Coding Agents (**ACP JSON-RPC 2.0**, **Codex CLI**, **Claude Code**, **OpenCode**, **Gemini CLI**) inside isolated **Git Worktrees** with canonical realpath containment and explicit human approvals.
- **Native Mobile & Web Clients**:
  - **Android (`apps/android`)**: Native Kotlin + Jetpack Compose + Material 3, true Android **Predictive Back** (`NavHost` + `PredictiveBackHandler` + `enableOnBackInvokedCallback`), foldable adaptive two-pane UI, offline SQLite + WorkManager sync, pluggable offline ASR (`whisper.cpp` JNI + SHA-256 model manager + OS fallback), Glance home widgets, Quick Settings Tile, App Shortcuts, and Share Sheet capture.
  - **iOS (`apps/ios`)**: Native SwiftUI + `NavigationStack` + App Intents / Siri Shortcuts + Keychain + pluggable `whisper.cpp` ASR interface *(source delivered; macOS/Xcode signing & physical iOS verification pending)*.
  - **Web Console & Public Feedback (`apps/web`, `apps/feedback`)**: Responsive React + TypeScript SPA served via Workers Static Assets + isolated `/f/:slug` public bug reporting page.

---

## Agent One-Click Deployment Prompt (English)

Copy and paste the prompt below to your Coding Agent (Claude Code, Codex, Gemini CLI, Antigravity, etc.) to deploy Kumepo to your own Cloudflare Free account and pair your local Runner:

```text
Deploy Kumepo from <REPOSITORY_URL> to my own Cloudflare account and connect my local coding agents.
Read README.md, AGENTS.md and the deployment/security documentation first. Inspect the current environment and existing deployment before changing anything.
Use the repository's official, idempotent deployment scripts and default to Cloudflare Free Plan only: Workers, D1 and SQLite-backed Durable Objects with WebSocket Hibernation, plus static assets. Do not provision paid services, cloud containers, VMs or external servers. Do not enable optional R2 or other billable features without my explicit approval.
Cloudflare is a relay, authentication, storage and synchronization service. It may proxy user-configured external model APIs when enabled. All coding agents, repository access, commands, builds, verification and tests must run on my authorized devices. On-device speech transcription stays local when selected.
Detect supported dependencies and installed coding agents. Set up secure secrets, initialize or migrate the database, deploy the Worker and static frontend, configure supported authentication, build or install the Runner, pair the device and verify HTTPS/WebSocket connectivity.
Never expose API keys or tokens in logs or Git. Preserve existing user data and configuration. Ask me for real account authorization, OAuth credentials, elevated privileges or potentially billable/destructive operations only when needed; do not fabricate credentials or bypass authorization.
Run health checks, authentication and synchronization checks, plus a harmless real Runner test in a temporary authorized test project. Do not modify a production repository as a test. Report actual results and manual steps if any check could not be performed.
Return the backend URL, web URL, pairing instructions/QR code, supported agents/models, health status, free-tier usage caveats, and commands for updating, backing up, restoring and uninstalling.
Perform every supported deployment step now. Do not merely describe deployment. Target $0/month Cloudflare infrastructure cost within current free quotas; external model costs are separate.
```

## Agent 一键部署 Prompt（中文）

复制以下 Prompt 发给你的 Coding Agent，将 Kumepo 自主部署到你自己的 Cloudflare 免费账户并配对本机 Runner：

```text
请将 Kumepo（<REPOSITORY_URL>）部署到我自己的 Cloudflare 账户，并连接我电脑上已有的 Coding Agent。
先完整阅读 README.md、AGENTS.md、部署和安全文档，检查现有工程、工具链、账号授权及部署资源。
使用仓库提供的可重复执行部署脚本，默认仅使用 Cloudflare Free Plan 的 Workers、D1、SQLite Durable Objects（WebSocket Hibernation）和静态资源。不购买 VPS、不启用付费容器或必需的 R2 等计费资源。任何可能产生账单、删除数据或提升权限的操作必须先获得我的明确确认。
Cloudflare 只负责认证、中继、同步、存储，以及我明确配置的外部模型 API 调用；Agent、代码修改、命令、构建、测试和 Bug 验证全部在我授权的设备执行。选择端侧语音转写时音频保留在手机端。
自动检测系统环境与可用 Agent，安装依赖，初始化/迁移数据库，安全配置密钥，部署后端和前端，安装 Runner，完成设备配对并验证连接。已有部署必须保留数据、配置和密钥。
不要打印或提交 API Key、token、OAuth secret。需要真实账户授权或凭证时让我完成授权，不要伪造结果。运行健康检查、同步测试、权限检查和无害的真实远程执行测试，不要修改生产仓库来测试。
完成后给出后端 URL、Web URL、配对二维码或配对码、手机连接方法、可用 Agent 和模型、实际测试结果、仍需人工完成的步骤，以及升级、备份、恢复和卸载命令。
现在实际执行可完成的部署步骤，不要只输出教程。目标为 Cloudflare 免费额度内每月零元，外部模型费用另计。
```

---

## Manual Self-Hosting Quick Start (Cloudflare Free Plan)

### Prerequisites
- **Node.js 22+** and **npm 10+**
- A free **Cloudflare** account (`npx wrangler login`)
- **Git** (for isolated Runner Git Worktrees)

### 1. Install, Build & Verify Locally
```bash
npm install
npm run build
npm run typecheck
npm run test
npm run deploy -- --dry-run --free-only
```

### 2. Provision D1 & Secrets (Cloudflare Free Plan)
```bash
npx wrangler login
npx wrangler d1 create kumepo-db
# Paste the returned database_id into wrangler.jsonc

# Set high-entropy secrets (never commit to Git)
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_MASTER_KEY
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_SESSION_SECRET
node -e "console.log(require('crypto').randomBytes(24).toString('base64url'))" | npx wrangler secret put KUMEPO_BOOTSTRAP_TOKEN
```

### 3. Deploy & Claim Initial Owner
```bash
npm run deploy -- --free-only
npm run setup -- --url https://kumepo-relay.<your-subdomain>.workers.dev --bootstrap-token <YOUR_ONE_TIME_TOKEN> --name "Your Name"
```

### 4. Configure OAuth (Optional — GitHub Login & Google OIDC)
- **GitHub OAuth App** (Authentication ONLY, separate from GitHub App repo access):
  - Callback URL: `https://<your-worker-url>/api/v1/auth/github/callback`
  - Secrets: `GITHUB_OAUTH_CLIENT_ID`, `GITHUB_OAUTH_CLIENT_SECRET`
- **Google OIDC OAuth Client**:
  - Callback URL: `https://<your-worker-url>/api/v1/auth/google/callback`
  - Secrets: `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET`

### 5. Pair & Start Local Kumepo Runner
```bash
npm run runner -- agents
npm run runner -- pair --url https://<your-worker-url> --code <PAIR_CODE> --name "My Workstation"
npm run runner -- projects add --project-id <PROJECT_ID> --path /path/to/repo
npm run runner -- start
```

### 6. Operations Commands
- **Diagnostics**: `npm run doctor -- --url https://<your-worker-url>`
- **Safe Update**: `npm run update`
- **Backup**: `KUMEPO_ACCESS_TOKEN=<token> npm run backup -- --url https://<your-worker-url> --workspace-id <WS_ID>`
- **Restore**: `KUMEPO_ACCESS_TOKEN=<token> npm run restore -- --file backups/<file>.json --url https://<your-worker-url> --workspace-id <WS_ID>`
- **Uninstall (Safe Local Default)**: `npm run uninstall:kumepo`

---

## Documentation Map

- Chinese README: [`README.zh-CN.md`](./README.zh-CN.md)
- Product Baseline Spec: [`docs/product-spec.md`](./docs/product-spec.md)
- Requirements Traceability Matrix: [`docs/requirements-traceability.md`](./docs/requirements-traceability.md)
- Architecture & ADRs: [`docs/architecture.md`](./docs/architecture.md), [`docs/adr/`](./docs/adr/)
- Brand & Pepo Mascot System: [`docs/brand.md`](./docs/brand.md)
- Cloudflare Free-Tier Capacity Model: [`docs/free-tier.md`](./docs/free-tier.md)
- Agent & Wire Protocol: [`docs/agent-protocol.md`](./docs/agent-protocol.md)
- Security & Threat Model: [`docs/security.md`](./docs/security.md)
- Deployment, Backup/Restore & Troubleshooting: [`docs/deployment.md`](./docs/deployment.md), [`docs/backup-and-restore.md`](./docs/backup-and-restore.md), [`docs/troubleshooting.md`](./docs/troubleshooting.md)
- Mobile Integrations & OSS Audit: [`docs/mobile-integrations.md`](./docs/mobile-integrations.md), [`docs/oss-research.md`](./docs/oss-research.md)
