<div align="center">
  <img src="./docs/assets/kumepo-hero.svg" alt="Kumepo — 让每一个小小的灵感，都有发生的可能。" width="680" />

  <p>
    <a href="./README.md">English</a> · <strong>简体中文</strong>
  </p>

  <p>
    <a href="./LICENSE"><img src="https://img.shields.io/badge/License-PolyForm--Noncommercial--1.0.0-6B50B0?style=flat-square" alt="License: PolyForm Noncommercial 1.0.0" /></a>
    <img src="https://img.shields.io/badge/Cloudflare-Free_Plan_%E5%85%8D%E8%B4%B9%E4%BC%98%E5%85%88-F38020?style=flat-square&logo=cloudflare&logoColor=white" alt="Cloudflare 免费套餐优先" />
    <img src="https://img.shields.io/badge/Protocol-ACP_JSON--RPC_2.0-B7A5ED?style=flat-square" alt="ACP 协议" />
    <img src="https://img.shields.io/badge/Node-%3E%3D22.0-339933?style=flat-square&logo=node.js&logoColor=white" alt="Node 22+" />
    <img src="https://img.shields.io/badge/Android-Jetpack_Compose-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android Jetpack Compose" />
    <img src="https://img.shields.io/badge/iOS-SwiftUI-007AFF?style=flat-square&logo=apple&logoColor=white" alt="iOS SwiftUI" />
  </p>

  <p>
    <a href="#kumepo-是什么">项目介绍</a> ·
    <a href="#总体架构cloudflare-免费套餐优先">总体架构</a> ·
    <a href="#agent-一键部署-prompt中文">Agent 一键部署</a> ·
    <a href="#手动自主部署指南">自主部署</a> ·
    <a href="#kumepo-runner-本地执行端">Runner CLI</a> ·
    <a href="#安全隐私与许可边界">安全与许可</a>
  </p>
</div>

---

## Kumepo 是什么

**Kumepo** 是一个可独立自托管的 **AI 灵感速记、离线优先 Todo 管理、多模态截图 Bug 拆解与远程 Coding Agent 协作平台**。

一句话说明用途：你在手机上随手说话（支持端侧离线语音转写）、记文字或发截图，Kumepo 将内容先离线保存并整理成可编辑的 Todo 或 Bug 卡片；当你愿意时，可以直接把开发或查 Bug 任务安全派发给你**自己电脑上的 Codex、Claude Code、OpenCode、Gemini CLI 或任意 ACP Agent** 在隔离 Git Worktree 中执行，并在手机上实时查看日志、代码 Diff 和完成工具审批。

**核心闭环：**

`手机速记（文字 / 离线语音 / 截图） -> 本地保存并整理为 Todo / Bug DAG -> 自托管 Cloudflare 免费中继同步 -> 授权电脑上的 Kumepo Runner 隔离执行 -> 手机查看 Diff 与远程审批`

### 三个相互独立又可衔接的使用层次

| 使用层次 | 适用人群 | 核心能力 | 离线 / 无 AI 可用？ |
|---|---|---|---|
| **1. 个人效率** | 日常用户 / 隐私敏感用户 | 文字、端侧离线语音（`whisper.cpp`）、截图与链接速记；完整 Todo 引擎（优先级、标签、智能清单、子任务、任务依赖环检测、跨时区/DST RFC 5545 重复规则、列表/看板视图、Markdown/CSV/iCal 导出）、桌面小组件。 | **完全支持纯本地离线模式** |
| **2. 个人远程开发** | 独立开发者 / 工程师 | 通过自有 API Key（支持 Cloud Gateway 加密转发或本地调用）把灵感整理成可编辑 Todo 草案；一键派发给电脑上授权的 Coding Agent 在隔离 Git Worktree 中执行，手机实时看流式日志、等宽代码 Diff 并完成工具审批。 | **零 VPS、零付费云沙箱** |
| **3. 团队协作与 Bug 闭环** | 远程开发团队 / 开源维护者 | 多租户 Workspace 与五级 RBAC 权限、共享任务与项目长期记忆、对外公开的隔离反馈页面（`/f/:slug`）、截图 Bug 自动拆解验证优先 Todo DAG、重复 Bug 候选相似度检测、版本化 JSON DAG 工作流。 | **支持团队独立自托管** |

---

## 总体架构（Cloudflare 免费套餐优先）

`wrangler.jsonc` 默认**仅绑定免费套餐服务**：Workers、D1、SQLite-backed Durable Objects（`new_sqlite_classes` + WebSocket Hibernation）和 Static Assets。不依赖 Cloudflare Containers、Queues、VPS 或必需的 R2。

```mermaid
flowchart LR
  Clients["Android / iOS / Web / 公开反馈 /f/:slug"] <-->|HTTPS / WSS| Relay["Cloudflare Worker + D1 + SQLite DO"]
  Relay -.->|可选加密转发| LLM["用户配置的外部模型 API"]
  Relay <-->|仅出站 WSS| Runner["Kumepo Runner（用户授权电脑）"]
  Runner --> Agents["ACP / Codex / Claude / Git Worktree"]
```

- **Cloudflare 负责**：身份认证、持久化数据存储、增量同步、WebSocket 实时中继，以及用户主动启用的外部模型 API 加密代理调用。
- **用户设备（Kumepo Runner）负责**：全部 Coding Agent、代码写入、命令执行、构建、Bug 复现与回归测试；采用真实路径白名单防目录穿越与 Git Worktree 隔离保护本地未提交更改。
- **目标云端成本**：在 Cloudflare 当前免费配额内目标 **\$0/月**（外部模型 API 费用、电费及可选扩展另计）。完整架构文档见 [`docs/architecture.md`](./docs/architecture.md)。

---

## 吉祥物：Pepo

**Pepo** 是专为 Kumepo 打造的原创二维抽象小熊形象（矢量源文件位于 [`packages/mascot/assets/`](./packages/mascot/assets)）。全部 8 种状态严格由真实运行状态驱动，绝不伪造工作进度，并支持减少动态效果及关闭装饰。

| <img src="./packages/mascot/assets/pepo-idle.svg" width="44" alt="待机中"/> | <img src="./packages/mascot/assets/pepo-recording.svg" width="44" alt="录音中"/> | <img src="./packages/mascot/assets/pepo-organizing.svg" width="44" alt="整理灵感"/> | <img src="./packages/mascot/assets/pepo-coding.svg" width="44" alt="Agent 开发中"/> | <img src="./packages/mascot/assets/pepo-verifying.svg" width="44" alt="复现验证"/> | <img src="./packages/mascot/assets/pepo-approval.svg" width="44" alt="等待审批"/> | <img src="./packages/mascot/assets/pepo-celebrating.svg" width="44" alt="已完成"/> | <img src="./packages/mascot/assets/pepo-offline.svg" width="44" alt="离线休眠"/> |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| 待机中 | 正在录音 | 整理灵感 | 开发中 | 复现验证 | 等待审批 | 已完成 | 离线休眠 |

---

## Agent 一键部署 Prompt（中文）

直接复制下面整段 Prompt 发给你的 Coding Agent（Claude Code、Codex、Gemini CLI、Antigravity 等）：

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

> 英文版 Agent 一键部署 Prompt 请见 [`README.md`](./README.md#agent-one-click-deployment-prompt-english)。

---

## 手动自主部署指南

### 1. 环境准备与本地自检
需要 **Node.js >= 22**、**npm >= 10**、**Git** 及免费的 Cloudflare 账户：

```bash
git clone https://github.com/TingYuNya/Kumepo.git
cd Kumepo
npm install
npm run build
npm run typecheck
npm run test
npm run deploy -- --dry-run --free-only
```

### 2. 创建免费 D1 数据库并配置高熵 Secret
```bash
npx wrangler login
npx wrangler d1 create kumepo-db
# 将返回的 database_id 填入 wrangler.jsonc

# 通过标准输入安全写入 Worker Secrets（严禁提交到 Git）
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_MASTER_KEY
node -e "console.log(require('crypto').randomBytes(32).toString('base64'))" | npx wrangler secret put KUMEPO_SESSION_SECRET
node -e "console.log(require('crypto').randomBytes(24).toString('base64url'))" | npx wrangler secret put KUMEPO_BOOTSTRAP_TOKEN
```

### 3. 一键免费部署并初始化首位 Owner
```bash
npm run deploy -- --free-only
npm run setup -- \
  --url https://kumepo-relay.<your-subdomain>.workers.dev \
  --bootstrap-token <你的高熵一次性凭证> \
  --name "Owner"
```

---

## Kumepo Runner 本地执行端

```bash
# 自动检测本机真实安装的 Coding Agent 与能力矩阵
npm run runner -- agents

# 在临时目录中执行一次无害的真实 ACP JSON-RPC 2.0 + Git Worktree 自检（不触碰生产仓库）
npm run runner -- test-run

# 使用一次性 5 分钟配对码完成 Ed25519 设备配对
npm run runner -- pair --url https://<your-worker-url> --code <PAIR_CODE> --name "我的开发机"

# 在本机显式添加允许访问的项目白名单目录
npm run runner -- projects add --project-id <PROJECT_ID> --path /path/to/repo

# 启动出站 WSS 常驻进程
npm run runner -- start
```

### 日常维护命令
- 环境与云端诊断：`npm run doctor -- --url https://<your-worker-url>`
- 安全升级：`npm run update`
- 导出版本化 JSON 备份（自动生成 SHA-256）：`KUMEPO_ACCESS_TOKEN=<tok> npm run backup -- --url <URL> --workspace-id <WS>`
- 校验并恢复备份：`KUMEPO_ACCESS_TOKEN=<tok> npm run restore -- --file backups/<file>.json --url <URL> --workspace-id <WS>`
- 安全卸载（默认仅停止本地、不删云端数据）：`npm run uninstall:kumepo`

---

## 安全、隐私与许可边界

- **多租户隔离与加密**：所有路由、附件、D1 查询和 WebSocket 消息均在服务端强制校验 `workspace_id` 与 RBAC；Cloud Gateway API Key 使用 AES-256-GCM + 随机 IV + AAD 密文落库并支持主密钥轮换（UI 诚实提示 Cloud Gateway 非零知识 E2EE，也可随时选 Device Only / Runner Only）。
- **SSRF 与路径穿越防护**：Cloud Gateway 强制 HTTPS、拦截私网/回环/元数据地址与 3xx 重定向；Runner 使用 `realpath` 严防软链接/目录逃逸，并通过原子 SQL 租约与防重放审批保障执行安全。
- **许可证**：源代码采用 **[PolyForm Noncommercial License 1.0.0](./LICENSE)**（源码开放，非商业免费；商业用途需另行授权，详见 [`COMMERCIAL.md`](./COMMERCIAL.md) 与 [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md)）。
- **文档索引**：[产品需求基线](./docs/product-spec.md) · [需求追踪矩阵](./docs/requirements-traceability.md) · [系统架构](./docs/architecture.md) · [ADR 决策记录](./docs/adr/ADR-001-to-006.md) · [品牌与 Pepo 规范](./docs/brand.md) · [免费配额模型](./docs/free-tier.md) · [安全威胁模型](./docs/security.md) · [移动端集成与 ASR](./docs/mobile-integrations.md) · [开源调研审计](./docs/oss-research.md)。
