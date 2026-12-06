# kumepo.（中文文档）

**让每一个小小的灵感，都有发生的可能。** · *Little ideas, big adventures.*

**Kumepo** 是一个以 **Cloudflare Free Plan（免费套餐）** 为默认云端方案、支持完全离线本地优先记录的 AI 灵感采集、全功能 Todo 引擎、多模态图片 Bug 拆解与远程 Coding Agent 协作平台。

- **吉祥物**：原创二维抽象小熊 **Pepo**，8 种状态动画严格由真实运行状态驱动。
- **核心安全与成本原则**：Cloudflare 仅负责身份认证、数据存储、增量同步、WebSocket 实时中继以及用户主动配置的外部模型 API 加密转发；**所有 Coding Agent、代码修改、命令执行、构建、Bug 复现与测试均在用户授权的本地电脑或自有服务器通过 Kumepo Runner 执行**。不强制购买 VPS、Cloudflare Containers 或付费 R2。
- **许可证**：采用 [`PolyForm-Noncommercial-1.0.0`](./LICENSE)（源码开放，非商业免费；商业使用需另行授权，详见 [`COMMERCIAL.md`](./COMMERCIAL.md)）。

## 快速开始

### Agent 一键部署 Prompt（中文）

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

### 本地开发与测试

```bash
npm install
npm run build
npm run typecheck
npm run test
npm run deploy -- --dry-run --free-only
npm run doctor
```

详细英文文档与手动部署步骤请参见 [`README.md`](./README.md) 与 [`docs/deployment.md`](./docs/deployment.md)。
