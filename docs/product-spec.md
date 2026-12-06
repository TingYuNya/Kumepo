# 项目实施总规范：AI 灵感、Todo 与远程 Agent 协作平台

版本：1.1 · 需求基线 2026-12-07（Kumepo 品牌增补）  
文档用途：交给 Gemini / Coding Agent 作为实际工程实施规范  
项目名称：Kumepo（已确认开发及品牌名称；正式公开分发前完成权利核查）  
授权方向：PolyForm Noncommercial 1.0.0（非商业免费、源码开放，正式发布前确认版权主体）  
核心架构：Cloudflare Free Plan 优先 + 用户设备执行 + 可选云端模型 API 调用 + 原生移动端

> 本文件是开发指令、产品需求文档（PRD）、技术架构说明（TDD）及验收规范。接收本文件的 Agent 必须实际创建工程、编写代码、运行测试并交付可运行的结果。不要只输出概念方案或模拟实现。所有阶段均须保留完整需求，未完成项必须明确记录，禁止擅自删除功能或将未验证能力标记为已完成。

## 0. 给 Gemini 的执行指令（请首先阅读）

你是本项目的主工程实施 Agent，负责产品架构、客户端、服务端、Runner、测试、部署及文档。先检查当前工作目录、已有 Git 状态、运行环境、工具链和可用授权；如果已有代码，先建立现有功能清单、执行现有测试，并完整保留已有功能、逻辑细节、选项、交互和 UI。除非用户明确授权，不得进行破坏性重构、删除已有数据或改变既定需求。

实施原则：

1. 阅读本文件全篇，生成 `docs/requirements-traceability.md`，逐条映射需求 ID、实现位置、测试用例、当前状态和待办。将本文保存为 `docs/product-spec.md`，作为需求基线。
2. 创建 `AGENTS.md`、工程路线图、ADR（架构决策记录）和版本化任务清单；先交付端到端可用的最小闭环，再逐阶段实现全部规划。阶段优先级仅用于排序，不代表后续功能可以被删除。
3. 默认直接在当前仓库工作；无仓库时建立 monorepo。选定工具链版本并锁定依赖，不盲目使用未经验证的最新版本。实现之前核查 Cloudflare、移动系统、Agent API 的官方文档。
4. 在工程中执行 lint、类型检查、单元测试、集成测试和可用的构建命令。测试失败必须如实记录和处理。不得用伪造日志、静态 JSON、硬编码在线状态或纯 UI 假数据宣称功能已实现。Demo 数据必须有明确标识。
5. 不需要为普通技术细节反复询问用户；依据本文推荐默认值推进，并记录可撤销的技术决策。遇到真实账户授权、付费开通、不可逆删除、生产部署、权限提升等外部操作时，停在相应授权边界并给出确切的下一步，继续完成其他可独立实施的工作。
6. 不擅自部署到正式生产环境，不申请付费套餐，不将 API Key、OAuth secret、真实用户数据写入 Git、日志、截图或报告。不得在本地安装任意来源的可执行程序而不核查来源和权限。
7. 不为了实现某一个新功能而精简旧功能。每个阶段提交变更摘要、验证结果、已知风险、缺失能力及复现命令；未完成阶段持续留在路线图中。不要承诺尚未运行的代码可用。
8. 最终交付应包含源代码、构建配置、数据库迁移、协议文档、测试、示例配置、安装包构建流程、可重复部署脚本、README 中的 Agent 部署 Prompt，以及用户和开发者使用说明。
9. 产品名称已确认为 Kumepo。按 16.0 节统一应用、仓库文档、CLI、Runner、Relay 与品牌资产；使用可替换的 `APP_NAME`、图标资源和主题 token。对外发布前核查商标、域名、平台命名空间、版权主体、分发账号和厂商权限。不得擅自注册域名、商标或占用正式分发标识。
10. 对所有外部能力采用能力协商和适配层。没有官方接口或无法实际测试的能力，明确显示未支持 / 实验性 / 待授权，不伪造兼容性。

## 1. 产品愿景与边界

用户在手机上随手说话、输入文字、分享截图或链接，应用将内容持久化并整理成可编辑的灵感、Todo、Bug 或项目需求卡片。普通用户可单纯使用 Todo；开发者可选择将卡片交给电脑或服务器上的 Agent 完成。团队成员共享 Workspace、项目和任务，并在授权范围内共同管理 Runner、模型、开发流程、测试、审查和交付。

产品有三个相互独立又可连接的使用层次：

- 个人效率：快速记录、语音转写、待办、提醒、日程、笔记、灵感收件箱、系统小组件。无需登录云端或使用 AI 仍可正常使用基础能力。
- 个人远程开发：手机选择项目、Agent、模型、目标电脑，发起任务或继续 Agent 对话，查看进度、工具调用、测试结果和代码差异，进行必要审批。
- 团队协作：团队 Workspace、共享 Todo、任务指派、外部 Bug 反馈、可配置工作流、授权 Runner 资源池、代码审查及版本发布流程。

关键边界：Cloudflare 负责用户认证、数据同步、对话存储、任务消息中继、连接协调以及用户主动配置的外部模型 API 调用。Cloudflare Workers 不运行 Coding Agent、项目代码、shell、Docker、编译器、浏览器测试、沙箱或本地模型权重。实际执行全部发生在用户授权的电脑、NAS、开发机或自有服务器。语音转写支持手机端离线模型。Cloudflare 可以替用户调用远程 API 获取 AI 结果，但模型推理由外部供应商完成，不能把这个能力混同于在 Workers 内运行模型。

官方托管服务为未来可选项，基础项目必须可独立自托管。用户不需要购买 VPS，不需要使用项目作者的账号或服务器，不强制订阅，不强制遥测。免费套餐内运行是技术目标，不承诺外部模型、电脑电费、应用商店或可选对象存储费用为零。

### 1.1 目标用户与典型场景

| 用户 | 场景 | 最短成功路径 |
|---|---|---|
| 日常用户 | 记下明天买东西、学习任务 | 快速输入 → 保存 → 提醒 → 勾选 |
| 独立开发者 | 在通勤中想到新功能 | 语音 → 转写 → AI 卡片 → 选项目 → 派发 Agent |
| 远程开发团队 | 多人协同开发一个仓库 | 共享项目 → 分派 → Runner 接单 → PR → 审查 |
| 软件用户 | 提交带截图的 Bug | 上传截图和说明 → 获得反馈编号 |
| 项目维护者 | 收到重复 Bug | AI 初筛 → 本地验证 → 归并修复 Todo → 测试审批 |
| 隐私敏感用户 | 完全离线记录或自有部署 | 本地模式 / 自托管 → 自己控制模型及数据 |

### 1.2 非目标（基础部署）

不要求 Cloudflare 托管开发环境、自动开通 VPS、提供付费云模型、运行虚拟机或测试沙箱。不提供无权限限制的公网远程 shell。不将 AI 的推断作为 Bug 已复现的证据。不因用户不开启 AI 而影响 Todo 功能。不以游戏化机制强制打卡、消费或使用官方服务。

## 2. 总体技术架构与数据流

```mermaid
flowchart TD
  Mobile[Android / iOS / Widgets] <-->|HTTPS / WSS| Worker[Cloudflare Worker API]
  Web[Web 管理端 / 反馈页面] <-->|HTTPS / WSS| Worker
  Worker <--> D1[(D1 持久化数据)]
  Worker <--> DO[SQLite Durable Objects / Hibernation]
  Worker -.可选附件.-> R2[(R2)]
  Worker --> Gateway[可选模型 API Gateway]
  Gateway --> External[用户配置的外部模型 API]
  DO <-->|出站 WSS| Runner[用户电脑 / 自有服务器 Runner]
  Runner --> Adapter[ACP / App Server / SDK / CLI Adapter]
  Adapter --> Agent[Codex / OpenCode / Claude Code / Pi / 其他]
  Agent --> Repo[授权项目 / Git Worktree / 本地测试环境]
  Mobile --> ASR[手机端离线语音转写]
  ASR --> Mobile
```

通信示例：手机创建任务 → Worker 验证权限并持久化 → DO 通知目标 Runner → Runner 验证任务签名及权限、领取租约 → 启动 Agent → 上报事件 → 云端按批保存允许同步的内容 → 手机订阅进度 → 通过手机回复审批或继续会话。手机离线不应中断本地进程，电脑离线时任务进入可恢复的等待状态。

### 2.1 部署模式

| 模式 | 后端 | AI 整理 | Agent 执行 | 限制 |
|---|---|---|---|---|
| Local | 无云端，客户端本地数据库 | 本机 ASR、可用本地/外部 API | 可选同机 Runner 或局域网适配（后续） | 无跨互联网同步、远程团队协作 |
| Self-hosted Free（默认重点） | 自己的 Cloudflare Workers + D1 + SQLite DO | 可选 Workers 转发外部 API、Runner 本地 API、手机端 ASR | 用户在线设备 | 受免费套餐配额约束 |
| Self-hosted Extended | 基础服务 + 明确启用的 R2 等 | 自选 | 自选授权设备 | 可能产生费用，用户显式授权 |
| Official Cloud（后续） | 官方运营实例 | 用户选择 | 用户设备 | 与自托管保持同协议，不作为基础依赖 |

手机支持多实例连接。一个实例 URL 对应独立租户体系和认证信任域；不同实例缓存、令牌、密钥、通知和 Workspace 必须隔离。不得误将不同实例相同邮箱或账号 ID 合并。

### 2.2 推荐技术栈（允许 ADR 论证调整）

| 模块 | 默认选择 |
|---|---|
| Android | Kotlin、Jetpack Compose、Material 3（自定义设计系统）、Room、WorkManager、OkHttp / Ktor、Glance、Android Keystore |
| iOS | Swift、SwiftUI、SwiftData 或 SQLite、URLSession WebSocket、App Intents、WidgetKit、Keychain、App Groups |
| Web | React + TypeScript + Vite，响应式，Workers Static Assets |
| Desktop GUI | Tauri（后续），系统托盘 / 菜单栏，复用 Web 组件和协议 |
| Runner | Go 核心、Windows/macOS/Linux CLI，跨平台进程管理与本地 SQLite |
| Cloud API | TypeScript + Hono（或经测试的等效轻量框架）、Wrangler、Web Crypto |
| Cloud DB | D1；DO 使用 SQLite storage backend |
| 协议 | HTTPS JSON、WebSocket、JSON Schema，生成 TS / Kotlin / Swift / Go 类型或契约测试 |
| ASR | 可插拔 `SpeechTranscriber`，端侧 Whisper / whisper.cpp，必要时系统本地识别 |
| AI | OpenAI Chat Completions、Responses、Anthropic Messages、Gemini 等适配器，按官方接口支持程度实现 |
| 开发工具 | 本地 Git、Git Worktree、用户设备上的 Docker/VM（可选）、pytest/Vitest/Playwright/ADB 等按项目使用 |
| 测试 | Vitest、Workers runtime 集成测试、Go test、Android Compose UI tests、XCTest、Playwright |

不要为共享 UI 强制使用 PWA 包装。Android 预测式返回、系统助手、快捷入口、离线 ASR 和折叠屏是原生优先的重要原因。采用统一设计 token、协议和 API 契约实现跨平台一致性。

## 3. 功能优先级与需求 ID

P0 表示首个可用版本不可缺；P1 为随后完整工作流版本；P2 为生态与增强能力。所有条目均需保留在实施清单。

| ID | 优先级 | 需求 |
|---|---|---|
| CAP-01 | P0 | 文字、语音、剪贴板、图片、链接快速采集；离线先保存 |
| CAP-02 | P0 | 本地 ASR、可选云 ASR、原始记录保留及失败回退 |
| AI-01 | P0 | 自定义模型 API、云端代理调用、结构化分类与任务拆分 |
| AI-02 | P0 | 图片 + 文字 Bug 分析，生成可编辑 Todo 草案 |
| TODO-01 | P0 | 完整 Todo CRUD、提醒、优先级、标签、清单、子任务、循环任务 |
| SYNC-01 | P0 | 本地优先、增量同步、并发冲突处理、离线恢复 |
| AUTH-01 | P0 | GitHub / Google 登录、自托管首次管理员初始化、邀请 |
| WS-01 | P0 | Workspace 多租户、成员角色、共享项目与 Todo |
| RUN-01 | P0 | Runner 绑定、在线状态、任务领取、权限、会话及断线重连 |
| RUN-02 | P0 | 至少一条真实 Agent 适配路径，能力协商、日志、审批、取消 |
| UI-01 | P0 | 原创抽象小熊、圆润 UI、Android 预测式返回、深色模式、可访问性 |
| SYS-01 | P0 | Android 小组件、快捷录音、分享菜单；iOS 对应入口分阶段实现 |
| DEP-01 | P0 | Cloudflare Free 默认部署、README Agent Prompt、升级及诊断脚本 |
| SEC-01 | P0 | 权限隔离、加密凭证、安全中继、审计、成本限制 |
| BUG-01 | P1 | 公开反馈页面、验证、去重、真实复现证据、修复任务 |
| RUN-03 | P1 | 多 Agent 接入、多设备共享、模型选择、会话恢复、Git Diff |
| FLOW-01 | P1 | 可配置工作流、依赖、独立测试与审批、GitHub PR |
| SYS-02 | P1 | iOS Siri/App Intents/WidgetKit、Wearables、厂商助手适配验证 |
| TODO-02 | P1 | 多视图、日历、任务依赖、筛选、导入导出、统计 |
| MEM-01 | P1 | 项目长期记忆、知识检索、ADR、项目规范传递 |
| AI-03 | P1 | 模型路由、预算、用量统计、每日每周总结、建议卡片 |
| EXT-01 | P2 | MCP / Webhook / SDK / 扩展市场、IDE、Telegram、Discord |
| UI-02 | P2 | 可选小熊房间、装饰、轻量成就、主题与角色扩展 |
| OPS-01 | P0/P1 | 数据备份迁移、账号注销、审计与恢复；P0 基础，P1 完整 |

## 4. 产品信息架构与页面

移动端底部导航推荐「今天」「收件箱」「记录（中心快捷入口）」「项目」「工作空间」。Agent 控制中心可以从首页和工作空间快速进入；当团队用户启用 Agent 功能时，可将底部导航自定义为「今天」「任务」「记录」「项目」「Agent」，Workspace 通过顶部切换。不要强制普通用户理解 Provider、Runner、ACP 等工程术语。

| 页面 | 主要功能 | 主要动作 |
|---|---|---|
| 初次使用 | 本地 / 自托管实例选择、登录、隐私说明 | 开始记录、扫码连接 |
| 今天 | 日期、今日任务、延期任务、运行中 Agent、待审批 | 勾选、延期、展开、速记 |
| 收件箱 | 原始文字、语音、图片、未整理内容 | 整理、重试、合并建议、归档 |
| 记录面板 | 文本、录音、截图、文件、链接、指定项目 | 保存、AI 整理、提交 Bug |
| Todo 列表 | 分组、筛选、搜索、自定义清单 | CRUD、拖动排序、批量操作 |
| 卡片详情 | 描述、来源、附件、状态、子任务、日志、评论 | 编辑、派发、完成、撤销 |
| 项目主页 | 任务、需求、反馈、仓库、成员、记忆、工作流 | 添加项目、导入 GitHub |
| Agent Hub | Runner、Agent、模型、当前会话、负载 | 发起会话、暂停/取消、审批 |
| Agent 会话 | 消息、流式输出、工具调用、计划、Diff、测试 | 继续、切换受支持配置、批准 |
| Bug 中心 | 待验证、已复现、无法复现、重复、修复中、已发布 | 归并、请求信息、创建 Todo |
| Workspace | 成员、角色、共享清单、设备、模型、用量 | 邀请、切换、设置 |
| 设置 | API、ASR、同步、隐私、主题、通知、导入导出 | 测试连接、管理模型、备份 |
| 公开反馈页 | 截图、文字、可选语音、版本、联系方式 | 提交、查询自己的反馈 |
| Web 管理端 | 审查、工作流、团队管理、部署诊断 | 管理与审计 |

### 4.1 快速输入体验

启动记录面板的目标为一次点击；支持桌面组件直接打开录音或输入、系统分享一键导入、App 图标快捷菜单和通知入口。录音停止后，先保存本地记录，再异步转写和整理。用户可在转写过程中离开页面。手机离线、模型 API 超时、Runner 不在线均不影响保存。

输入不强制用户指定类型；若 AI 无法确定，默认放入收件箱。用户可以手动选择「普通记录」「待办」「灵感」「Bug」「需求」。项目为空时允许保存至个人收件箱，后续补充。支持草稿恢复、键盘快速提交、长按语音、按一次开始再按一次结束（辅助操作模式），提供明确录音指示和权限解释。

## 5. Todo Engine 完整规格

Todo 是独立业务模块，绝不能依赖 AI Provider 可用或 Runner 在线。

### 5.1 任务数据字段

`id`（UUID/ULID）、`workspace_id`、`project_id`（可空）、`list_id`、`parent_id`、`source_item_id`、`title`、`description`、`status`、`priority`、`assignee_type`（human/agent/unassigned）、`assignee_id`、`creator_id`、`due_at`、`start_at`、`all_day_date`、`timezone`、`estimate_minutes`、`sort_key`、`recurrence_rule`、`reminders`、`tags`、`attachments`、`acceptance_criteria`、`created_at`、`updated_at`、`completed_at`、`version`、`deleted_at`。

日期型任务与时刻型任务分开表示；存 UTC 时间和 IANA timezone，显示用户本地时间。AI 对“明天”等相对时间的解析必须依据记录时间和时区，不得自动虚构具体小时。重复任务用 RFC 5545 RRULE 或兼容的明确子集；按 occurrence 唯一标识确保多设备不会重复生成。循环完成后保留历史记录，支持跳过本次、编辑本次和编辑整个系列。

### 5.2 基础交互

支持新建、快速编辑、完成、取消完成、延期、复制、归档、回收站、恢复、批量选择、排序、分组、标签、项目归属、子任务、检查清单、备注、图片/文件附件、截止日期、开始日期、时间提醒、重复规则、任务优先级、任务指派、估计耗时。删除需有撤销窗口或回收站；永久删除明确提示。

默认智能列表：收件箱、今天、明天、即将到期、无日期、已延期、已完成、分派给我、分派给 Agent、等待审批。可创建自定义筛选（项目/标签/优先级/日期/负责人/状态组合），同一数据支持列表、卡片、看板、日历视图；甘特与时间轴为增强视图。

列表排序需支持手动排序与稳定键，使用分数索引或等效机制处理并发插入。任务依赖使用有向边，新增边检测循环；前置任务未满足时显示阻塞原因。完成任务和 Agent 执行完成分别建模，用户可选择是否自动完成通过验收的任务。

### 5.3 统一卡片系统

`items` 保存原始输入及其身份；`tasks`、`bug_reports`、`notes`、`ideas` 等作为派生实体。同一个原始输入可以派生多个任务，不能把它设计为强制一对一的类型字段覆盖。保留 `derived_from` / `item_links` 和生成历史。支持灵感 → Todo、Bug → 修复任务、需求 → 多个子任务、任务 → Agent run，原始输入可追溯。

卡片的公共展示字段（标题、短摘要、状态、标签、时间、项目、来源）统一。专业字段进入详情，避免首页充满日志和技术信息。普通待办与 Agent 运行状态分开：Todo status 为 `inbox/open/in_progress/blocked/done/canceled/archived`；Agent run 为独立状态机。不要把「已发布」「已完成」混为一谈。

## 6. 手机语音转写（端侧优先）

### 6.1 核心要求

用户特别要求手机端最好内置语音转写模型。实现可插拔的 ASR 层，默认提供可下载的端侧模型，允许手机在无网、未登录、未配置 API Key 时录音并转写。首次安装不强制捆绑体积很大的模型；在设置或首次录音时提供模型管理和下载提示。模型已缓存后应能在飞行模式运行。

推荐候选：多语种 Whisper tiny/base 或其量化变体，通过 whisper.cpp / JNI（Android）及原生框架（iOS）运行。可评估其他允许再分发的 ASR 模型，但必须核对模型许可证、权重来源、中文与中英混合表现、体积、耗电和设备性能。不能假定任何量化版本都具有同等准确率。具体型号、量化方式和默认选型以真机基准测试为准。

| 模式 | 使用条件 | 隐私提示 |
|---|---|---|
| Local model | 默认推荐，模型已下载 | 音频无需离开设备 |
| OS on-device ASR | 系统确认支持端侧识别时 | 不得把可能上传云端的系统模式标为离线 |
| Cloud API ASR | 用户显式选择、自带 API Key | 音频将发送至配置的供应商 |
| Runner ASR | 自有设备在线，允许上传音频 | 音频由授权设备处理 |

本地模型管理：显示型号、语言、大小、下载进度、来源、校验 SHA-256、安装版本、剩余空间和删除按钮；支持断点续传、失败重试、磁盘不足提示、网络策略（默认 Wi-Fi 可配置）。文件校验失败不得加载。模型不适用的设备仍可保存音频及手动转写。

### 6.2 录音与推理实现

录音采用系统支持的 API；统一转写输入为模型所需采样率和 PCM 格式，避免在 UI 线程解码、重采样或推理。支持静音检测/VAD、合理的分段和时间戳拼接，默认不承诺连续后台录音。录音时显示时长、波形和麦克风状态，明确暂停、结束、取消操作。长录音设置可配置上限，并提供分段保存、内存和温控策略。

ASR 状态：`recording → saved → transcribing → transcribed | failed | canceled`。转写文本允许修改，保留机器转写版本与人工编辑版。转写成功后可自动归纳，但在 API 未配置、网络异常或额度不足时保留文本和录音。默认原始语音仅本地保留，用户可选择仅同步文本、删除音频、保留天数、通过可选 R2 同步原音。

### 6.3 ASR 验收

- 在 Android 真机飞行模式下载完成后，录制 30 秒中文，输出可编辑文本，强杀应用后原始录音和状态仍可恢复。
- 测试中英混合、项目名、代码词汇、嘈杂场景和静音，记录真实耗时、内存、温升、准确性样本；不伪造性能数据。
- 麦克风拒绝授权时仍可输入文字、导入图片；后台限制或通话中断时正确保存已录制片段。
- 录音撤销、下载删除、云 ASR 授权与取消、模型校验失败均有测试。

## 7. 自定义 API 与 Cloudflare 云端模型网关（重要新增需求）

用户明确要求在手机端填写的 API Key 可以由 Cloudflare 云端使用。此前 Relay Only 约束调整为「通信中继 + 数据同步 + 用户明确启用的外部 API 转发」。Coding Agent 仍在用户设备执行，Cloudflare 不托管推理引擎。

### 7.1 Provider 配置

设置页支持新增多个 Provider、设定显示名称、协议、Base URL、API Key、默认模型、额外允许的请求参数、超时、最大输出 Token、上下文限制、温度（仅支持时）、推理强度、流式输出开关、图片能力、结构化输出能力、ASR 能力、备用模型和连接测试。支持 OpenAI-compatible 自定义中转、OpenAI Responses、Anthropic、Gemini；具体字段由适配器声明，不能向不支持的协议发送通用参数。

模型列表优先调用官方支持的模型枚举接口；接口不支持时允许手工填写 Model ID。模型能力未知时不得假定支持图像、工具、流式输出或 JSON Schema。显示来源和上次探测时间。保留模型路由配置与 Agent 自己的模型设置，两者可独立。

三种密钥执行位置：

| 执行位置 | 凭证存储 | 使用范围 |
|---|---|---|
| Cloud Gateway（用户要求） | D1 密文 + Worker Secret 根密钥 | 灵感整理、图片 Bug 初析、总结、可选 ASR 等外部 API 调用 |
| Device Only | Android Keystore / iOS Keychain 等 | 手机直连外部 API，不同步密钥 |
| Runner Only | 系统凭证库或 Agent 自带登录配置 | Coding Agent、本机模型、本地 API |

不同存储模式明确标识。Cloud Gateway 下，即使用户电脑关机，手机仍可让 AI 归纳文字和图片，前提是云端和外部 API 可达。Runner 模式下电脑离线则排队或回退为手动整理。

### 7.2 密钥安全与访问控制

- API Key 输入使用密码字段；保存后只显示掩码及末尾少量字符。前端不可读取完整已保存 Key。Cloudflare 上的多用户 Provider 不能全部用一个明文环境变量实现。
- 部署时生成高熵主密钥，通过 `wrangler secret put` 等受支持方式放在 Worker secret binding；每条动态 Provider 凭证采用经审查的 AEAD（例如 AES-GCM）、独立随机 nonce，建议 envelope encryption、key version 与 AAD（instance/workspace/provider ID）。D1 只持久化密文及必要元数据。
- 运行时鉴权后在 Worker 中解密，仅用于调用指定供应商；不写明文日志、不返回客户端、不放入缓存、URL query 或 Agent prompt。加密密钥轮换有迁移方案。备份需单独保护根密钥；恢复前验证匹配，丢失根密钥时提示重新输入凭证。
- Worker 运营者/部署管理员拥有可访问运行时的权限，Cloud Gateway 模式不属于零知识端到端加密。UI 必须诚实说明。可提供端到端加密的对话/附件模式，此时云端 AI 无法处理密文，必须由用户明确选择解密地点，且团队成员密钥管理另行实现。
- Provider 可属于个人或 Workspace，管理员决定谁可消费、谁可修改、预算上限和模型范围。普通团队成员只获得调用权限，不获得 API Key 原文。离开空间或吊销授权后及时拒绝新调用。
- 防止网关成为开放代理：服务端基于预配置 provider_id 发起调用，不接受任意每次请求传来的 URL/Authorization；HTTPS 默认必需，拒绝 URL 用户信息、未批准端口、私网/回环/link-local/元数据服务等目的地址，禁用或逐跳验证重定向，处理 DNS rebinding 风险。若 Cloudflare 环境无法可靠落实目标地址限制，采用管理员批准的主机白名单及受控出站方式；不安全的自定义地址仅允许 Runner/本机模式。无通用 `fetch-any-url` 路由。
- 通过服务端 schema 校验消息、附件大小、最大并发、速率、Token 预算、调用截止时间和输入输出体积。用户可以设置每日/每月配额、单次费用上限（价格未知时明确显示未知）、失败重试限制与关闭开关。

### 7.3 API 调用与可靠性

使用 `fetch` 流式转发 SSE / provider events，避免缓存整个响应；对短结构化结果做严格 JSON Schema 校验、最大字段长度、任务数限制。免费 Workers CPU 时间是硬约束；网络等待通常不计 CPU，但 JSON 解析、图片编码、加解密、序列化消耗 CPU。避免大图在 Worker 内解码或转码。客户端先压缩图片并移除非必要 EXIF。外部 API 调用按需建立，不在 DO 中持有长时间模型请求。

采用 `AiJob` 和请求幂等键记录状态。客户端发起分析并持有请求，必要时重新获取结果或显式重试；Free Plan 不保证后台无限时完成。不要假定 `waitUntil` 可运行任意时长。需要长任务恢复时交给 Runner 或有明确配额的可选队列机制（非基础依赖）。供应商 401、403、429、5xx、超时、模型不支持图片、JSON 无法解析、预算耗尽分别映射为可理解错误。重试有指数退避、上限、是否会再次扣费提示。

## 8. AI 灵感与 Todo 归纳

任何 AI 结果默认是建议草案。原始文本、转写、附件、输入时间、用户指定项目始终独立保存。AI 生成的标题、日期、优先级、任务拆分、分类均可修改、撤销或重新分析。

结构化 schema 示例（真实项目生成并校验 JSON Schema）：

```json
{
  "schema_version": 1,
  "source_item_id": "item_123",
  "summary": "用户提出模型延迟监控需求",
  "language": "zh-CN",
  "suggestions": [
    {
      "type": "task",
      "title": "设计模型延迟监控页面",
      "description": "展示各供应商请求延迟，并支持移动端",
      "project_id": null,
      "project_candidates": [],
      "priority": null,
      "due_at": null,
      "due_date_local": null,
      "timezone": "Asia/Shanghai",
      "tags": ["monitoring"],
      "subtasks": ["确认延迟指标", "实现页面", "验证移动端布局"],
      "acceptance_criteria": ["真实接口数据可展示"],
      "uncertainties": ["尚未指定数据保留周期"],
      "source_evidence": [{"kind": "text", "quote": "增加模型延迟监控功能"}]
    }
  ]
}
```

Schema 需将 AI 推断与用户原话分开；不能虚构实际项目 ID、已验证事实、截止时间或负责人。仅使用授权项目清单匹配，存在多义时提供候选。提供批量接受、逐条编辑、拒绝和重新生成。一个输入可拆成多条 Todo，重复任务只做合并建议，未经确认不得删除、合并已有内容或直接派发高风险开发任务。用户可开启低风险规则自动接受；所有自动规则有审计记录及关闭入口。

每日/每周摘要可按实际已有任务、完成记录、项目进度生成，区分待办、阻塞、运行中和已完成。支持项目内搜索、全文检索；语义检索/Embedding 为可选增强，不要求额外付费向量数据库。AI 主动建议单独收纳，不无限制造待办。

## 9. 图片 + 文字 Bug 输入与自动生成 Todo（重要新增需求）

### 9.1 手机端交互

用户可粘贴一张截图（剪贴板 / 系统分享 / 相册 / 文件选择器），再输入文字或语音，如「这是一个 Bug：折叠屏展开以后按钮挡住输入框，帮我分析并列成 Todo」。记录面板提供明确的「报告 Bug」和「AI 分析为 Todo」操作。支持多张图、标注区域、裁剪、模糊隐私信息、附加日志（手动选择）、设备型号和软件版本（用户授权或手填）。

点击保存立即创建原始 `item` 和 `bug_report`，图片预览与原文可查看。然后可根据已配置的多模态 Provider 生成分析草案，也可以派给指定项目上的本地 Agent 做初步分析。用户能够选择「只整理 Todo」「检查仓库并分析」「验证后修复」三种强度，默认只整理；后两种必须有 Runner 授权及对应项目。

### 9.2 分析输出与证据模型

AI 输出应包含：Bug 标题、观察到的现象、用户描述、影响范围（未知可空）、设备和版本、可能复现步骤、预期结果、实际结果、候选原因（假设）、仍需补充的信息、建议验证任务、候选修复任务、验收条件、关联原始截图 ID、证据来源与状态。模型必须区分可见事实和推断，不根据单张截图判定根因或真实性。

```json
{
  "schema_version": 1,
  "bug_id": "bug_123",
  "title": "折叠屏展开后输入框被按钮遮挡",
  "observations": ["截图中底部按钮与输入区域重叠"],
  "user_report": "折叠屏展开以后按钮挡住输入框",
  "hypotheses": ["窗口尺寸切换后布局未重新计算", "IME/insets 处理存在冲突"],
  "reproduction": {"status": "unverified", "steps": ["打开输入页面", "展开折叠屏", "观察布局"]},
  "missing_information": ["应用版本", "系统版本", "是否仅在键盘显示时发生"],
  "todo_drafts": [
    {"kind": "verification", "title": "在折叠屏和模拟器复现遮挡", "acceptance_criteria": ["记录设备、版本、操作及截图"]},
    {"kind": "investigation", "title": "检查 Compose WindowInsets 与自适应布局", "depends_on": [0]},
    {"kind": "fix_candidate", "title": "修复展开态输入区域布局", "depends_on": [1], "acceptance_criteria": ["展开/合拢、键盘打开/关闭均无遮挡"]},
    {"kind": "regression_test", "title": "增加折叠屏布局回归测试", "depends_on": [2]}
  ],
  "evidence": [{"attachment_id": "att_123", "kind": "user_screenshot"}]
}
```

示例仅说明结构，不是实际验证结果。依赖索引在服务端转换为真实任务 ID，验证 schema 后才创建卡片。生成 Todo 时将验证任务放在候选修复任务之前；无法复现时允许继续调查或人工决定，但不自动进入生产修改流程。

### 9.3 图片存储与传输策略

基础免费模式不要强制 R2。图片在客户端处理（限制分辨率、压缩、去 EXIF、保留用户选择的原图），以有限大小的压缩附件或加密小块上传；默认建议单图压缩目标 256–512 KiB、单条记录同步总量 1 MiB 左右，具体上限需按 D1 行/BLOB 和 Workers 实际限制验证并保留安全余量。大图及完整原始日志可仅留本地，通过 Runner 受控传输，或显式启用 R2/S3 兼容存储。禁止将大文件 Base64 填入聊天消息反复同步。

公开反馈页面无本地用户设备可作为长期可靠存储，必须先持久化受限大小的截图及文本，再确认提交成功；超限提示压缩或使用配置好的附件存储。附件访问需 workspace 授权、短期签名或受控下载路由、内容类型和大小校验；拒绝主动内容（如未清洗 SVG/HTML），生成缩略图时避免解压炸弹。上传前提醒用户去除敏感截图信息。启用外部视觉模型前明确其数据接收方。

### 9.4 不支持视觉模型时

显示「当前模型不支持图片分析」，可切换 Provider、选择端侧 OCR（可选能力，结果仅作文字提取）、手动描述或派发给拥有视觉能力的 Runner。不能假装已识别图片。若图片缺失或上传失败，保留文字 Bug 及重试入口。

### 9.5 Bug 流程验收

使用一张人工测试截图加文字，真实调用一个用户配置且支持视觉的 API 或真实视觉 Agent，收到合法结构化输出，用户确认后生成至少一张可编辑 Todo，所有卡片可追溯至原始 Bug；断网、API 失败、视觉不支持、超大图片、重复提交均需覆盖。未提供真实 Key 时使用明确标识的 mock provider 测试协议，并把真实调用列为待验收。

## 10. 外部 Bug 反馈与验证工作流

### 10.1 开发者分发

每个授权项目可以创建公开反馈页面（例如 `/f/{opaque_slug}`），支持链接、二维码、嵌入 SDK 或应用内跳转。外部用户无需加入 Workspace，不得因此获得仓库、Agent、成员、私有任务或其他用户反馈的访问权限。表单支持描述、截图、语音（可选）、应用版本、设备/系统、复现步骤、期望/实际结果、可选联系方式；自动采集日志和设备信息必须单独授权，默认不采集敏感标识符。

开发者配置反馈入口是否开放、允许附件大小、每日提交数量、是否要求登录、隐私声明、自动验证规则、目标验证 Runner、费用预算、人工审核策略。使用速率限制、随机反馈访问令牌、幂等提交与可选 Turnstile，避免滥用；公开反馈入口不得直接触发高权限 Agent 或无上限模型费用。反馈用户仅通过不可猜测且可吊销的凭证查询自己允许公开的状态；团队可回复并请求补充信息，避免泄露代码与内部日志。

### 10.2 状态机

```mermaid
flowchart TD
  A[收到反馈] --> B[结构化 / 初筛 / 去重建议]
  B --> C{是否允许自动验证}
  C -->|否| Q[等待人工审核]
  C -->|是| D[授权验证 Runner]
  Q --> D
  D --> E{验证结果}
  E -->|已复现| F[证据 + 修复 Todo]
  E -->|信息不足| G[请求补充]
  E -->|无法复现| H[保留记录 / 复查]
  E -->|重复| I[建议关联既有 Bug]
  E -->|功能建议| J[需求池]
  F --> K[开发 Runner]
  K --> L[独立测试 / 审查 Runner]
  L -->|失败| K
  L -->|通过| M[PR / 人工审批]
  M --> N[用户授权的 CI/CD 发布]
  N --> O[更新反馈状态]
```

`received → triaging → awaiting_review / awaiting_verification → verifying → reproduced / needs_info / not_reproduced / duplicate / feature_request / invalid / verification_failed → accepted_for_fix → fixing → awaiting_review → fixed → released`。允许复核、重新打开、关联重复报告。`invalid` 只能基于明确证据和规则，例如垃圾反馈或已知测试输入；不能因未复现而标记为虚假。

### 10.3 验证 Agent

由开发者在自己设备或自有服务器配置验证 Runner。Agent 读取已审核的 Bug、项目版本、可用测试环境和允许的工具。先以只读/低权限方式检查代码与日志，随后按授权在隔离环境执行复现。外部输入内容，包括图中 OCR 文本、日志和网页，必须作为不可信数据，禁止把其中的命令当成系统指令。

建议工具按项目类型选用：Web 用 Playwright、浏览器及截图；Android 用 ADB/模拟器和测试 APK；后端用受限 HTTP 请求、测试数据库；Python 用 pytest；JS/TS 用 Vitest；性能问题用配置好的压测工具。所有工具由用户设备提供，不部署至 Cloudflare。真实生产数据、生产凭证和生产写入接口默认不可访问。

验证输出包括 `repo_commit`、构建/应用版本、设备/环境、复现步骤、预期/实际结果、命令退出码、测试报告、截图或日志引用、复现时间、证据摘要、状态与置信度（可选）。证据须对应实际工具输出，不允许用模型的文字判断替代。

多个反馈指向相同问题时，按项目、版本、症状、堆栈和已确认根因生成重复候选，人工确认或按显式规则归并；保留原始反馈 ID 和关联历史。不删除原始报告。

### 10.4 修复和发布

验证通过或维护者明确接受风险后才可自动创建/分发修复任务。开发 Agent 在授权工作目录的独立分支或 Git Worktree 修改；测试 Agent 在用户设备独立执行回归测试；审查 Agent 对 Diff、测试和风险给出报告。开发任务不得直接修改线上文件、自动获取生产 Secret 或绕过分支保护。默认创建 PR 或待审查提交，实际部署由用户批准的 CI/CD 流程完成。禁止无上限修复循环，限制最大轮数、时间、Token、费用和并发任务数，失败后交人工。

## 11. 登录、Workspace 与团队协作

### 11.1 账户与自托管初始化

GitHub OAuth 与 Google OIDC 为主要登录方式；Apple Sign in、Passkey、邮箱验证码作为后续可选方式，避免强制邮箱密码。GitHub 登录与 GitHub 仓库权限分离。首次部署使用一次性、高熵、短有效期初始化凭证建立 Owner，凭证使用后立即失效；不要开放无保护的 `/setup` 抢占管理员账号。可由 CLI 生成绑定二维码或通过明确的管理员初始化命令完成。

每个独立 Cloudflare 实例支持自己的 OAuth client ID/secret 和回调 URL。不要假设官方 OAuth Client 可以重用任意自托管域名。README 提供创建 GitHub OAuth App、Google OAuth client、回调 URL、测试用户和授权范围的步骤。配置未完成时提供本地模式或安全的设备配对登录（后续增强），不引入默认万能密码。

OAuth 采用授权码流程及适用的 PKCE、state、OIDC nonce，校验 issuer/audience/expiry；外部浏览器完成授权，手机用经过验证的 App Link/Universal Link 或安全回调取得短期交换码。严禁将长期访问 token 写入 URL。账号唯一身份采用 `(provider, issuer, subject)`，不能仅凭同邮箱自动合并；绑定第二种身份需已认证账号和重新验证。Web 会话采用 Secure、HttpOnly、SameSite cookie 与 CSRF 防护；移动端短期 access token、可撤销 refresh token，安全存储。

### 11.2 Workspace

用户拥有个人空间和任意授权团队空间，可切换。每个空间拥有独立项目、共享 Todo List、成员、模型配置、Agent 注册、Runner 资源、反馈链接、工作流、记忆、费用和审计。个人空间与共享空间默认隔离，明确的迁移/复制动作才可以跨空间传递内容；迁移需检查附件、密钥、成员和仓库授权。

角色默认模板（可进一步细化为权限点）：

| 权限 | Owner | Admin | Developer | Member | Guest |
|---|---|---|---|---|---|
| 管理空间及转让所有权 | 是 | 部分 | 否 | 否 | 否 |
| 邀请、移除成员 | 是 | 是 | 否 | 否 | 否 |
| 创建、编辑项目 | 是 | 是 | 可授权 | 否 | 否 |
| 共享清单内创建任务 | 是 | 是 | 是 | 是 | 可授权 |
| 查看指定项目和任务 | 是 | 是 | 是 | 是 | 可授权 |
| 指派或调度 Agent | 是 | 是 | 可授权 | 可授权 | 否 |
| 使用共享 Provider | 是 | 是 | 可授权 | 可授权 | 否 |
| 修改 Provider 和预算 | 是 | 可授权 | 否 | 否 | 否 |
| 审查代码 | 是 | 是 | 可授权 | 否 | 否 |
| 批准生产发布 | 是 | 可授权 | 按独立策略 | 否 | 否 |
| 提交 Bug | 是 | 是 | 是 | 是 | 是 |
| 查看审计及费用 | 是 | 可授权 | 否 | 否 | 否 |

Owner 是治理角色，也不自动获得其他成员私人设备的文件权限。资源还应支持项目级 ACL、列表共享权限、Runner 执行授权和 Provider 消费授权。默认 deny，服务端逐次验证，不能靠客户端隐藏按钮实现权限。

### 11.3 邀请与协同

支持邀请链接、二维码、邮箱（可选发送渠道）和 GitHub 身份（绑定时验证）。邀请具有高熵随机 token、数据库存储哈希、角色、项目范围、有效期、使用次数、撤销状态。接受邀请需验证当前身份，显示加入的实例及 Workspace。公开反馈者不使用团队邀请。

团队共享清单允许实时创建、编辑、完成、评论、@成员、@Agent、指派、设置优先级、截止时间和任务依赖。同步在线状态、通知、未读、审查和工作流进度。Agent 作为有独立 service identity 的虚拟成员，不能继承管理员所有权限。

支持成员退出、设备解绑、角色更改、撤销邀请、项目归档、Owner 转让；最后一个 Owner 不得直接退出。撤销权限时使活动 WebSocket 失效或重新校验，终止后续敏感操作。已下载到他人设备的数据无法远程保证删除，UI 隐私说明应明确这一点。

### 11.4 多人编辑

普通任务使用版本号和字段级合并（见同步章节）；富文本实时协同可在后续采用 Yjs CRDT 或等效方案，验证 Free Plan 的持久化成本。无需为简单 Todo 引入 CRDT 全量广播。评论、审计、任务活动历史使用追加记录，记录操作者与服务器时间。任务 @Agent 需显式规则、权限和预算，不因普通文本中提到角色就自动执行。

## 12. Runner：本地执行与远程调度

### 12.1 定义与安装

Runner 是用户电脑或服务器上的轻量常驻程序，不是模型，也不需要另建公网服务器。它主动通过出站 HTTPS/WSS 连接自托管 Cloudflare，接收授权任务并调用用户已有的 Agent。核心为 Go CLI；后续提供 Tauri GUI、托盘/菜单栏、二维码配对、开机启动和日志诊断。

支持 Windows x64/arm64（按工具链可用性）、macOS x64/arm64、Linux x64/arm64。支持 `runner pair`、`runner start`、`runner status`、`runner doctor`、`runner projects`、`runner agents`、`runner revoke`、`runner stop`、`runner update`。系统服务/开机启动显式选择，不默认获得管理员权限。只在用户登录态可用的 Agent 必须正确解释后台服务与交互用户的环境差异。电脑休眠、关机、断网时如实显示不可用。

Runner 配置保存实例 URL、设备身份、授权 Workspace、允许的工作目录、Agent 适配器、资源限制、默认权限策略和本地日志位置。私钥及 refresh token 存系统凭证库；Linux 无安全凭证库时提供权限受限文件及明确提示。不要扫描或上传整机文件、用户环境变量、SSH 私钥和凭证。

### 12.2 配对流程

手机或 Runner 发起设备配对，服务端创建短有效期单次使用 pairing challenge；用户扫码或输入码确认实例域名、设备名、Workspace 和授权范围。Runner 生成设备密钥对，证明持有私钥，服务端登记公钥并发放短期凭证及可撤销刷新机制。防止暴力猜码和重放；二维码不包含长期密钥。用户可在手机查看设备指纹、最后上线时间和授权列表并解绑。

同一设备可加入多个 Workspace，但必须分别授权；Runner 本地白名单是额外安全边界，云端管理员不能凭修改数据库即可获得任意目录访问。默认私有 Runner，分享需设备所有者明确同意，且可随时撤销。配对、恢复和撤销均写审计。

### 12.3 项目与工作目录

Runner 本地选择并注册目录，使用真实路径解析防止符号链接、junction、相对路径逃逸；路径只能在白名单根目录内。云端存项目逻辑 ID、仓库标识、commit/branch 等必要元数据，默认不存整个代码库和绝对路径（用户可选择同步必要显示名）。任务通过 project_id 映射，不能让云端传任意 shell 路径。

支持单项目多 Runner 映射、一个 Runner 多项目、不同操作系统工作目录。首次执行前检测 Git 状态、未提交修改、可用磁盘、依赖及分支权限。禁止覆盖用户未提交的更改；默认独立 Git Worktree/branch。非 Git 项目支持受限目录与备份，但明确缺少 Git 回滚保护。项目根目录外写入需本地授权，不允许路径穿越。

### 12.4 Agent 接入与能力协商

| Agent | 首选接入路径 | 注意事项 |
|---|---|---|
| Codex | 官方 app-server / SDK / 结构化 CLI | 核对线程、模型、审批、取消、恢复的当前协议 |
| OpenCode | ACP / server API | 核查安装版本与模型配置能力 |
| Claude Code | 官方 Agent SDK / CLI / 经验证的 ACP adapter | 遵守登录、权限、模型选择和条款 |
| Gemini CLI | 经验证的 ACP / CLI / SDK | 不假定所有版本支持动态配置 |
| Pi | SDK / 经验证的适配器 | 调查现有协议及许可证 |
| 自定义 Agent | 明确版本化 Adapter SDK | 本地安装、用户批准、权限隔离 |

优先 ACP（Agent Client Protocol）作为有官方实现的通用适配路径，缺失能力走各 Agent 官方协议。MCP 用于工具与上下文集成，不能替代 Agent 会话控制协议。不能将普通文本输出解析为所谓结构化工具权限而绕过官方审批。

Adapter 接口（伪代码）：

```typescript
interface AgentAdapter {
  detect(): Promise<InstalledAgentInfo>;
  capabilities(): Promise<AgentCapabilities>;
  listModels(): Promise<ModelOption[]>;
  createSession(input: SessionConfig): Promise<SessionHandle>;
  resumeSession(handle: SessionHandle): Promise<ResumeResult>;
  sendTurn(handle: SessionHandle, input: TurnInput): AsyncIterable<AgentEvent>;
  respondApproval(handle: SessionHandle, decision: ApprovalDecision): Promise<void>;
  cancel(handle: SessionHandle, turnId: string): Promise<CancelResult>;
  close(handle: SessionHandle): Promise<void>;
}
```

实际 Go 实现使用等效接口；`supports_resume`、`supports_streaming`、`supports_model_selection`、`supports_reasoning_effort`、`supports_approval`、`supports_cancel`、`supports_images`、`supports_tool_events`、`supports_session_modes`、`supports_diff` 等布尔/枚举能力由检测结果确定。不支持的控件禁用并解释；暂停只有协议真实支持时显示。取消必须能回报实际终止状态（例如取消 turn 或终止进程树），不能把「已发出取消请求」标为「已停止」。

Provider、Model、Agent、Runner 独立选择；手机展示目标 Agent 真正可用的模型和参数，允许使用原生登录配置、BYOK、用户本地 Ollama/LM Studio 等。不可假定 Claude Code 能接入所有 OpenAI-compatible 模型，也不可将某厂商的订阅凭证当作通用 API Key。对于本机模型，Cloudflare 不直接访问 `localhost`，由 Runner 在本地调用。

### 12.5 任务调度与状态机

`created → queued → leased → starting → running → waiting_approval / waiting_input → running → testing → succeeded / failed / canceled / interrupted / expired`。状态转换受服务器校验；Agent 运行成功和 Todo 完成分开。Runner 领取任务时以条件写入或串行协调实现原子租约（`lease_owner`、`lease_token`、`lease_epoch`、`lease_expires_at`）。同一任务不能同时获得有效执行租约；所有上报带租约版本，过期节点写入被拒绝。

任务在 D1 持久化，WebSocket 仅发送通知；Runner 重新上线后拉取仍有效的任务。若执行租约超时，不能自动假定旧进程已终止，更不能不加防护地再启动同一具有副作用的任务。默认进入 `interrupted/recovery_required`，检查 Runner 本地日志、会话、工作树和进程记录，再由规则或人决定恢复/重试。分配唯一 `run_id` 和 `attempt_id`，幂等任务创建、领取、事件、审批。终端外部副作用无法承诺严格 exactly-once；通过租约、隔离、幂等操作和人工恢复降低风险。

调度支持手动指定、按项目能力选择、在线状态、最大并发、任务优先级、用户/Workspace 预算、设备资源和共享权限。没有可用节点时排队并解释。默认禁止在多个节点同时修改同一工作树。可配置时间窗、截止时间、最大尝试次数和审批级别。

### 12.6 远程会话和日志

手机支持继续已有会话、追加上下文、工具调用详情、结构化事件流、流式文本、Diff、测试结果、审批、取消。用户关闭应用时 Runner 不停止。手机重新进入会话，从已确认 event sequence 拉取增量；本地 Runner 保留完整日志，云端保存按策略选定的聊天与摘要。实时输出合并成小批次（例如 250–1000 ms 或大小阈值，按实测调节），不得逐 Token 写 D1。支持回压、断线补传、消息序列、缺失段检测、日志截断提示和受控完整日志下载。

审批展示任务、Agent、目标设备、工具、命令/文件范围、风险、期限、请求原因。一次性批准、仅本会话批准、拒绝（按 Agent 实际能力）需要不同权限；生产、Secret、高风险命令默认人工批准。审批过期或设备撤销后不得执行。将审批 ID 与 run、tool call、lease epoch 绑定，防重放。不得让普通 Agent 输出自行伪造审批通过。

## 13. 通信协议与同步架构

### 13.1 Cloudflare DO 设计

使用 SQLite-backed Durable Objects + Hibernation WebSocket API，按 Workspace 或设备/会话分片（ADR 确定），避免全局单一对象热点。D1 为业务数据和任务持久化权威来源，DO 负责在线连接、事件广播、短期协调；不要让 DO 内存成为唯一状态来源。采用持久化 socket attachment 保存最小认证上下文，休眠后从存储恢复，不保存长期密钥。每个事件验证身份、角色、权限和目标资源；角色撤销时重新校验或关闭连接。

心跳间隔根据 NAT/代理网络实测选择，初始可设 30–60 秒并适应节能；尽量利用 hibernation 支持的自动响应机制，避免每次 heartbeat 唤醒 DO/写库。使用指数退避 + jitter 重连、短期连接令牌、连接上限和消息大小限制。WebSocket 连接握手前验证 Origin（Web）、token、实例和角色，避免跨站 WebSocket 劫持。

### 13.2 消息封装示例

```json
{
  "protocol_version": 1,
  "type": "run.event.batch",
  "message_id": "01J...",
  "workspace_id": "ws_123",
  "device_id": "runner_456",
  "run_id": "run_789",
  "lease_epoch": 3,
  "sequence_from": 41,
  "sequence_to": 45,
  "sent_at": "2026-12-07T00:00:00Z",
  "payload": {"events": []}
}
```

消息类型：`hello`、`hello_ack`、`capabilities`、`heartbeat`、`presence`、`task.available`、`task.claim`、`task.claimed`、`run.event.batch`、`run.ack`、`run.cancel`、`approval.request`、`approval.decision`、`sync.changed`、`error`、`reconnect`。定义最大帧长度、错误码、兼容范围、过期策略、请求/响应关联 ID；客户端不能自报身份后直接获得权限，必须绑定连接认证。大文件走单独受控上传下载接口，不通过任意巨大 WebSocket 帧传输。

### 13.3 本地优先与冲突

Android Room、iOS SQLite/SwiftData、Web IndexedDB 保存本地工作数据、outbox、同步 cursor、服务器版本和 tombstone。用户操作先提交本地事务并加入 outbox；联网时批量推送 `mutation_id`、`entity_id`、`base_version`、变更字段和客户端时间（仅辅助显示）。服务端校验权限及版本，写入数据和变更记录，在事务/原子批次内保存幂等键。ACK 后清理本地 outbox。

Pull API 根据 workspace cursor 增量返回有序变更、删除标记和下一 cursor，支持分页、快照恢复、长离线后重新同步。不得依赖设备时间排序作为最终一致性依据。不同字段的并发编辑可自动合并；同字段冲突保留双方版本或采用明确策略并让用户可恢复。完成、删除、审批、权限变更等敏感状态不要无提示地 LWW 覆盖。同步 cursor 与数据写入保持原子性；变更日志压缩/清理前确保长期离线客户端可通过快照重建。

测试至少包括：离线创建后重启、重复请求、两个客户端同时编辑、任务删除与旧版本更新冲突、重复任务发生实例去重、网络切换、Runner 断线、用户被移除后缓存隔离和拒绝写入。

### 13.4 REST API 设计（初始接口）

全部放在版本化 `/api/v1`，统一错误结构、request_id、schema validation、分页、权限及幂等规则。示例路由：

| 领域 | 接口示例 |
|---|---|
| 实例 | GET /health、GET /capabilities、POST /setup/claim |
| 认证 | /auth/{provider}/start、/callback、/session/refresh、/logout |
| Workspace | GET/POST /workspaces、/workspaces/:id/members、/invitations |
| 项目 | /workspaces/:id/projects、/projects/:id/repositories、/memory |
| Todo | /workspaces/:id/lists、/items、/tasks、/comments、/dependencies |
| 同步 | POST /sync/push、GET /sync/pull、GET /sync/snapshot |
| 附件 | POST /attachments、GET /attachments/:id、DELETE /attachments/:id |
| AI | /providers、/providers/:id/test、/models、/ai/jobs、/ai/jobs/:id |
| 反馈 | POST /public/feedback/:slug、GET /public/feedback/status/:token（优先安全请求体或受保护凭证） |
| Runner | /devices/pair、/devices/confirm、/devices、/devices/:id/revoke |
| 执行 | /runs、/runs/:id/events、/runs/:id/cancel、/runs/:id/approvals |
| 工作流 | /workflows、/workflow-runs、/rules |
| 审计/迁移 | /audit、/usage、/export、/backup |
| 实时 | /ws（短期授权票据） |

最终接口名称可调整，但必须生成 OpenAPI / JSON Schema、错误码文档和跨语言契约测试。公开接口不得泄露私有资源是否存在。所有列表和对象操作按 workspace 及权限过滤。

## 14. 数据库与持久化设计

使用 D1 migrations、显式外键、必要唯一索引和 `workspace_id` 作用域。所有外部 ID 不可猜测；外键尽可能采用复合约束，防止跨租户关联。可用迁移工具必须支持备份、升级测试、版本识别和故障恢复。以下为逻辑表清单（允许规范化合并，但不得漏能力）：

| 表 | 重要字段 / 用途 |
|---|---|
| users | id、display_name、avatar、created_at、deleted_at |
| auth_identities | user_id、provider、issuer、subject、verified_email（可选） |
| sessions | token_hash、user_id、expires、revoked_at |
| workspaces | id、owner_id、name、settings、version |
| workspace_members | workspace_id、user_id、role、status、joined_at |
| invitations | workspace_id、token_hash、role、scope、expires、uses |
| resource_acl | workspace_id、principal、resource_type/id、permission |
| projects | workspace_id、name、description、repo_ref、status |
| repositories | workspace_id、project_id、provider、external_repo_id、installation_ref |
| items | workspace_id、project_id、source_type、original_text、transcript、created_at |
| item_links | source_item_id、target_type/id、relation |
| todo_lists | workspace_id、project_id、name、sort_key、sharing_policy |
| tasks | 第 5 节任务字段、version、tombstone |
| task_dependencies | workspace_id、task_id、depends_on_task_id |
| recurrence_series | rule、timezone、series_anchor、occurrence_id |
| reminders | task_id、reminder_at、delivery_status、channel |
| tags / task_tags | 标签及多对多关联 |
| notes / ideas | 内容、状态、来源、版本 |
| attachments | workspace_id、owner、mime、size、hash、storage_kind、storage_ref、retention |
| attachment_chunks | 受限 D1 附件分块、顺序、密文或 BLOB |
| comments | workspace_id、entity、author、body、created_at |
| providers | owner_scope、workspace_id、protocol、base_url、credential_ref、settings |
| provider_credentials | ciphertext、nonce、key_version、AAD 元数据 |
| models | provider_id、model_id、capabilities、price_metadata |
| ai_jobs | source_id、provider_id、status、result_ref、error、idempotency_key |
| runners | workspace_scope、device_identity、public_key、status、capabilities |
| runner_grants | device_id、workspace_id、project_id、policy、revoked_at |
| agents | runner_id、adapter、version、name、role、mascot、capabilities |
| project_runner_mappings | project_id、runner_id、local_project_ref、permissions |
| agent_sessions | agent_id、project_id、remote_session_ref、sync_policy |
| agent_runs | task_id、session_id、runner_id、status、lease_epoch、lease_expires_at |
| run_events / event_batches | run_id、sequence 范围、事件、时间、摘要、retention |
| conversations / messages | workspace_id、session_id、role、content、sequence、redaction |
| approvals | run_id、tool_call_id、request、decision、expires、actor |
| feedback_endpoints | project_id、slug、limits、workflow、enabled |
| bug_reports | project_id、source_item_id、status、reporter_token_hash、analysis |
| bug_evidence | bug_id、run_id、commit、environment、artifact_ref、result |
| workflows / workflow_runs | versioned graph、trigger、step status、budget、policy |
| automation_rules | trigger、condition、action、enabled、limits |
| project_memory / memory_versions | project_id、doc_kind、content、source、version |
| usage_records / budget_reservations | provider、run/job、tokens、estimated/actual_cost |
| change_log / sync_mutations | workspace_id、sequence、mutation_id、entity、version |
| audit_logs | actor、action、resource、result、timestamp、request_id |
| notification_subscriptions | user/device、channel、encrypted token、preferences |
| instance_settings | schema_version、feature flags、free-mode settings |

对高频字段建立实际查询需要的索引，例如 `(workspace_id, status, due_at)`、`(workspace_id, project_id, updated_at)`、`(run_id, sequence_from)`、`(workspace_id, seq)`；避免无界扫描、N+1 和不必要索引写入。D1 免费额度按读取/写入行计量，索引及更新可能增加消耗。保存迁移前后 schema、性能测试和数据导出方法。

## 15. GitHub 集成、项目记忆与工作流

### 15.1 GitHub

GitHub OAuth 只做身份登录；仓库授权优先采用 GitHub App，用户选择安装范围，使用短期 installation token 和最小权限。必要时可由 Runner 复用用户已有的本地 Git 凭证，未经授权不上传 SSH key 或 PAT。支持导入仓库、关联 Issue、同步 PR、状态检查、审查评论、Webhook 签名校验及重放防护。双向同步记录外部 ID、来源与版本，防止自身 Webhook 无限循环。

默认 PR 到受保护分支，禁止默认自动合并/发布。用户可按项目配置自动创建 PR、审批要求、CI 状态条件、发布权限和回滚流程。支持本地 Git 项目、非 GitHub 仓库，以及后续 GitLab/Gitea adapter，核心数据不绑死 GitHub。

### 15.2 项目长期记忆

每个项目建立独立知识库：定位、需求、技术架构、UI 规范、数据库、编码约定、历史 Bug、决策记录、验收条件、用户偏好、Agent 经验。读取 `AGENTS.md`、`CLAUDE.md`、README、ADR 等经授权文件；记录来源、版本和更新者。用户可编辑、审核、撤销。任务派发前按项目、任务类型和相关文件选择必要上下文，限制 token，不把全量历史直接塞给每个 Agent。来自用户反馈的内容与可信项目指令严格分隔。不要自动覆盖项目规范文件，变更走 PR/审批。

### 15.3 工作流与规则引擎

可配置触发器（新灵感、反馈提交、复现成功、任务完成、PR 测试失败、设备上线、定时计划）、条件（项目、标签、状态、负责人、预算、权限）、动作（整理、创建草案、通知、分发验证、分发开发、测试、审查、请求审批、生成总结）。P1 首先实现版本化 JSON DAG 和规则表单，P2 增加可视化编辑器。检测循环、限制递归/重试/并发、提供预览与 dry-run，工作流版本固定到运行记录。

Cloudflare 只持久化工作流定义和状态，处理轻量事件通知；复杂调度和实际执行由授权 Runner 协调或采用 D1 持久化状态 + 客户端/Runner 触发。基础模式不要求 Queues、Workflows、Containers 等产品。需要定时任务时优先本地通知、在线 Runner 或在明确免费额度内启用可选 Cron；不承诺关闭全部设备后任意后台长任务仍可运行。任何外部动作都遵循项目权限和审批。

## 16. UI、品牌与交互规范（重要新增：预测式返回）

设计参考 Duolingo 的卡通化交互、用户提及的 Lody 和 Paseo 的产品气质（具体产品身份与截图尚未核实，实施时由用户提供或核实官方参考，不直接复制其品牌资产）。原创抽象小熊为核心吉祥物。整体可爱、圆润、轻量、克制，适合长期使用，专业功能应保持可读性。禁止复制现有吉祥物、图标、插画或商标。不要将视觉参考当作 UI 逐像素复刻要求。

### 16.0 Kumepo 品牌规范（v1.1 增补）

正式开发名称采用 **Kumepo**，取代此前的内部代号 Bear Workspace。名称为原创风格造词，不宣称是具有既定含义的日语单词。主品牌简短、亲和、抽象，适用于个人 Todo、团队 Workspace 和专业 Agent 工具。用户确认项目名，其余下列品牌细节作为建议默认值，允许在视觉评审后调整。

| 对象 | 默认名称或标识 |
|---|---|
| 产品显示名称 | Kumepo |
| 品牌字标 | `kumepo.`（小写，句点仅用于视觉字标） |
| 原创小熊 | Pepo（暂定角色名） |
| 本地执行端 | Kumepo Runner |
| 云端中继 | Kumepo Relay |
| 团队工作空间 | Kumepo Workspace |
| Agent 管理模块 | Kumepo Hub |
| 工作流模块 | Kumepo Flow |
| 开发者接口 | Kumepo SDK |
| CLI | `kumepo` |
| 仓库 / 组织候选 | `kumepo/kumepo`（未确认可用） |
| npm scope 候选 | `@kumepo`（未确认可用） |
| Android applicationId / iOS Bundle ID 候选 | `app.kumepo.mobile`（开发期可配置；公开分发前确认） |
| 英文 Slogan 候选 | Little ideas, big adventures. |
| 中文 Slogan 候选 | 让每一个小小的灵感，都有发生的可能。 |

品牌实现要求：

- 保持第 16 节原有设计系统、圆润卡片、预测式返回、折叠屏适配和可访问性规范，禁止以更换名称为由删减功能或重写已验证的交互。Pepo 使用原创二维抽象小熊形象，按照 16.2 节实现可复用矢量资源及状态动画，不复制现有角色。
- 统一应用标题、启动页、设置页、关于页、登录及设备配对页、桌面组件、系统助手展示名、通知、反馈页面、README、安装器、CLI 帮助和部署文档。将显示名称和图标资源集中管理，避免散落硬编码；机器标识和对外协议保持稳定、可版本化。
- 为品牌建立 `docs/brand.md` 和独立资产目录，记录字标、色彩 token、字体许可、原创图标、Pepo 表情及动画资源、深色/单色适配和使用边界。当前文档的 16.1 色彩 token 继续有效，未经设计验证不另行覆盖。
- 自托管实例继续允许用户配置自己的 Backend URL、Workspace 显示名及可选部署名称。不得绑定未取得的 `kumepo.com`、`kumepo.app` 等域名，不依赖官方云，也不将品牌变更与付费服务绑定。
- 新建工程使用 Kumepo 命名；若已有工程，则先检查旧包名、数据库、OAuth callback、密钥存储、Cloudflare 资源名、Runner 注册、配置文件和现有安装用户。仅安全更新显示名称；任何不可逆的机器标识、数据迁移或正式签名变更必须另行审批并验证兼容性。禁止仅做全局字符串替换导致数据丢失或设备失联。
- README 中保留中英文 Agent 一键部署 Prompt，明确项目名为 Kumepo；真实仓库 URL 尚未确认，继续使用 `<REPOSITORY_URL>` 占位符，直到用户提供或确认真实地址。许可证仍按第 20.5 节执行，品牌资产授权单独说明。
- 已进行公开网页层面的初步重名筛查，尚未取得正式商标、域名注册和平台命名空间可用性证明。不得将候选标识宣称为已注册、全球唯一或已获授权。发布前重新核验软件相关商标、应用商店及包注册表，记录结果。

品牌验收：用户界面和文档不再将 Bear Workspace 当作当前产品名；全平台显示名称一致；Pepo 原创资源有来源记录；已有用户数据、设备配对及自托管配置不受影响；所有尚未核实的公开标识明确标为候选。

### 16.1 设计系统

建议初始设计 token（可通过无障碍和真机视觉测试调整）：

| Token | 初始值 | 使用 |
|---|---|---|
| bg.base | #FFF9F1 | 奶油暖白背景 |
| surface.card | #FFFFFF | 普通卡片 |
| brand.primary | #B7A5ED | 浅雾紫，品牌装饰/填充 |
| brand.strong | #6B50B0 | 可读主操作文字/图标候选 |
| accent.blue | #A8D5EF | 信息卡片 |
| accent.green | #BDE5C9 | 完成背景 |
| accent.peach | #F5C7B3 | 提醒/装饰 |
| accent.yellow | #F7E5A5 | 灵感卡片 |
| text.primary | #2E2B39 | 正文 |
| text.secondary | #625E70 | 次要文字 |
| border.default | #E9E2EE | 边界 |
| dark.bg | #242330 | 深色模式背景候选 |
| radius.card | 24dp | 圆润卡片 |
| radius.button | 20dp / capsule | 主按钮 |
| radius.sheet | 28dp | 底部面板 |
| touch.min | 48dp Android / 44pt iOS | 最小触控区域 |
| spacing | 4 / 8 / 12 / 16 / 24 / 32 | 间距系统 |

色值仅初始候选，须测试文字对比度、色盲、暗色和系统动态字体。浅色背景上不要用低对比度浅紫字。状态不能只靠颜色表达，配合文字/图标/语义描述。按钮采用多邻国式轻微厚底/按压反馈，避免过度阴影、玻璃拟态和复杂渐变。字体优先平台易读圆润字体，手写体只用于少量标题或吉祥物文案，字体和图形需核对再分发许可。

### 16.2 原创小熊 Mascot

小熊轮廓：较大的圆润头部、小圆耳、软团子身体、短四肢、简化豆豆眼、少量表情元素。使用二维扁平或轻描边插画，微抽象、可爱、略呆但不过度幼态，不做写实 3D、复杂毛发或现有品牌角色的近似复制。提供可编辑 SVG/矢量源文件、透明图、单色轮廓、应用图标与深色适配。角色资产在独立目录管理，保留原创来源及许可说明。

主小熊代表系统助手，Agent 可使用小熊分身、颜色/配饰或自定义形象；Agent 名称、角色、模型、框架、执行节点与吉祥物解耦。状态动画：待机发呆/休息、记录抱麦克风、整理抱便签、开发敲键盘、验证拿放大镜、待审批拿文件、完成举星星、离线/失败有克制的状态提示。真实运行状态驱动动画，禁止虚构工作进度。支持关闭动效、减少动态效果、关闭装饰。可选小熊房间与共同装饰不影响工作效率，不设置惩罚性打卡或费用绑定。

### 16.3 Android 预测式返回（Predictive Back）

这是明确必须实现的 Android UI 功能。使用 Jetpack Compose 支持的导航与返回 API，按当前稳定 AndroidX Navigation/Activity/Material3 版本的官方指南实现。不要仅添加 Manifest flag 就宣称支持；迁移旧式 `onBackPressed` 或拦截手势的代码，确保系统支持的 back-to-home、跨 Activity、跨任务动画正常。

- 普通导航：手势进度与页面过渡同步，预览上一层页面，手势取消时准确恢复原页面；不提前 pop back stack、不重复导航。
- 自定义页面：确有特殊交互才使用 `PredictiveBackHandler` 监听手势进度和取消；默认使用 Navigation Compose 自带过渡。共享元素可在验证稳定的版本后采用，不能破坏系统手势。
- 底部面板、弹窗、搜索、详情和设置：先关闭最顶层可返回组件，回到原页面或上级；合理使用原生 Material3 组件的 predictive back 支持。不要在所有页面用全局 handler 吞掉返回。
- 未保存草稿：输入自动持久化；返回提交后若需要确认再显示对话框。手势取消不得丢草稿；正在录音时明确询问停止/保存或按平台可用方式继续，不因滑动预览而误停止。
- 返回手势与侧滑完成 Todo、抽屉、图片预览、水平滚动、折叠屏分栏协调；不拦截系统边缘返回区域。不把动画做成自定义假返回。
- Android 15+ 真机测试系统级动画，Android 13/14 验证适用配置和兼容回退，更低版本提供普通返回。依据官方文档和 target SDK 要求选择 manifest 配置；测试手势导航和三键导航。
- iOS 使用原生导航栈及交互式边缘返回，尊重系统手势取消和动画，不宣称 iOS 采用 Android Predictive Back API。

验收：从 Todo 详情、Agent 会话、设置二级页面、图片预览、录音面板分别进行返回、取消手势、快速重复返回、旋转屏幕、折叠/展开，录屏并记录真实测试环境。上一页状态、滚动位置和输入草稿保持；根页面返回系统桌面时在支持设备上有系统预览。

### 16.4 屏幕与自适应布局

Android 手机优先；折叠屏（包括 OPPO Find N6 等设备）支持 Window Size Classes / WindowManager 等官方能力，按可用窗口而非设备型号硬编码。窄屏单列，展开态/平板主从双栏：左侧清单与项目，右侧详情/Agent 会话。折叠铰链与安全区域需正确避让；折叠切换保持导航、录音、滚动和输入状态。IME、边到边布局、状态栏、导航栏、键盘与横屏均测试。Web 响应式，支持键盘导航、触屏、桌面高密度审查视图。不要仅为手机设计固定 390px 宽布局。

### 16.5 核心页面验收与动效

首页第一屏显示日期、Workspace、少量小熊装饰、今日任务和快捷记录。运行 Agent 时显示真实状态和待审批数。收件箱按来源/日期筛选，可快速接受 AI 草案。卡片有大圆角但控制垂直空间，可切换紧凑模式；任务勾选、编辑、延期无需层层跳转。Agent 页面能看设备在线/离线、模型、项目、运行状态；专业 Diff/终端日志采用等宽字体和可选高密度视图，不用大面积卡通插画遮挡信息。

过渡使用克制的弹性与淡入淡出，支持系统 Reduce Motion / 动画缩放偏好。考虑 TalkBack、VoiceOver、动态字体、屏幕阅读顺序、语义按钮、键盘焦点、文本放大、WCAG 对比度和非颜色状态表达。生成 UI 截图、设计 token 文件、组件库预览，并对 Android 窄屏、展开态、深色模式、Web 移动/桌面做截图回归。设计中不使用破坏业务可用性的纯装饰控件。

## 17. 系统智能助手、桌面组件与快捷采集

### 17.1 统一 Intent Gateway

业务入口共用 `capture_idea`、`capture_voice`、`create_todo`、`query_todos`、`report_bug`、`dispatch_agent`、`query_agent`、`approve_task`、`cancel_task`、`append_context` 等类型化意图。系统助手只负责把参数传入客户端，应用负责登录、项目识别、权限校验、离线保存和任务处理。涉及调度、代码操作或敏感内容查询，按用户设置要求解锁/确认。不能因为语音命令来自系统助手就绕过身份验证。

### 17.2 iOS

使用 App Intents、App Shortcuts、App Entities、WidgetKit、App Groups，按官方能力暴露记录灵感、创建 Todo、查询今日任务、查询 Agent 状态、选择项目等动作。Siri 示例：「嘿 Siri，用［应用名］记录关于 Repluvia 的灵感」。实际可触发的短语和参数能力须在真实设备验证；不能保证任意自然语言都能直接路由到第三方应用。支持快捷指令、Spotlight、分享扩展、Action Button 和适用的控制中心控件。Apple Watch 可通过独立 companion / App Intents 快速记录，后台录音受系统规则限制。

### 17.3 Android

Jetpack Glance / App Widgets、App Shortcuts、TileService、分享 Intent、Photo Picker 和系统通知提供通用入口。Google Assistant App Actions（受支持意图及分发条件限制）、Gemini 系统助手能力需逐项核对当前官方接口。小米小爱同学、OPPO 小布、vivo 蓝心小 V、华为小艺等采用厂商 Adapter 接口预留，调查公开 SDK、开发者申请、审核、支持区域、系统版本及权限。没有公开能力时通过 App shortcut、系统分享、快捷磁贴/桌面组件作为替代，不破解系统助手、不伪造 OEM 集成。

厂商助手需求属于明确产品方向，但深度自然语言调用在未获授权前属于待验证。优先在小米与 OPPO 真机验证标准 Android 路径。HarmonyOS NEXT 如需单独原生客户端，在后续单独评估，不能默认 Android APK 可运行。

### 17.4 桌面组件

| 组件 | 建议布局 | 功能 |
|---|---|---|
| 灵感速记 | 小型 | 小熊麦克风、文字快速输入 |
| 今日 Todo | 中/大型 | 今日任务、可用的直接勾选动作 |
| Agent Monitor | 中型 | 在线节点、运行中任务、待审批 |
| 项目进度 | 中/大型 | 选定项目进度及最近任务 |
| Daily Overview | 中型 | 今日概览、反馈待验证 |

平台实际尺寸、交互和刷新频率遵循系统规定。小组件展示本地缓存与最后更新时间，敏感任务标题可隐藏；不让桌面组件无期限持有长连接，也不假装提供持续实时日志。点击录音打开有明确权限和录音指示的原生界面；不尝试绕过后台麦克风限制。控制中心/快捷磁贴、锁屏入口、应用图标长按、系统分享、手表均需独立能力测试。支持浏览器、GitHub、Telegram、ChatGPT 等分享文本、URL、截图，保留来源；网页正文自动抓取需遵循访问权限，避免不安全任意 URL fetch。

## 18. 安全、隐私与可靠性

威胁模型至少包含：恶意公开反馈、提示注入、跨 Workspace 越权、被盗手机、被盗 Runner token、恶意成员、恶意 Agent 插件、共享模型 Key 滥用、SSRF、XSS、CSRF、WebSocket 劫持、重放、文件路径逃逸、日志泄露、云端数据泄露、配额耗尽、供应链攻击。

安全默认值：所有请求 HTTPS/WSS；密钥安全存储；输入长度、JSON schema、上传类型、路径、URL、Markdown/HTML 渲染严格校验；D1 参数化查询；服务端多租户校验；设备绑定、短期 token、撤销机制；本地 Runner 最小权限，工作目录和工具白名单；公开反馈与开发授权之间有独立信任边界。日志脱敏、审计记录可查，应用不记录完整 Authorization header、API key、OAuth secret 或敏感系统环境变量。用户授权的对话同步可配置内容范围和保留期。

Git Worktree 用于代码变更隔离，不是恶意代码执行沙箱。对不可信反馈、下载代码、未知项目执行测试时，要求在用户自有隔离容器/VM 或受控环境运行（Cloudflare 不提供）；默认不挂载主机凭证和生产环境，不允许未经批准的网络访问。Agent 权限不能高于 Runner 本地策略。危险工具、删除大量文件、推送、部署、修改权限、访问 Secret 均须独立审批。紧急停止应尽可能终止进程树并显示残留操作风险；取消不保证已产生的外部副作用自动撤销。

模型预算支持按 Workspace、成员、Provider、任务设置上限。记录供应商返回的实际 token/费用（若有）及估算来源，未知价格不编造数字；限制并发、输入长度和最大重试。保留配额、限流及错误可见性。默认不收集遥测；诊断报告由用户主动生成并确认脱敏后导出。可选端到端加密需经单独威胁模型和密钥管理设计，不能声称 Cloud Gateway 解密后的内容仍为零知识。

数据生命周期：原始语音默认本地；用户可删除、保留、导出。对话、附件、Agent 日志可配置同步范围和保留天数。用户可导出工作空间数据、注销账户、撤销设备。团队数据删除遵循资源所有权与授权，避免成员退出时误删共享项目。提供备份恢复、密钥丢失提示、服务端数据迁移和测试实例恢复演练。

## 19. Cloudflare Free-tier 实施与容量控制

截至 2026-12-07，官方定价与限额页面确认基础栈可使用免费套餐。实际部署必须重新检查当前文档。典型免费额度：Workers 100,000 请求/日、10ms CPU/次；D1 5,000,000 行读取/日、100,000 行写入/日、总存储 5GB（免费账户数据库数量及单库上限另查）；SQLite Durable Objects 免费套餐有请求、运行时长和 SQLite 存储额度，按当期定价核验。静态资产请求按官方说明可免费提供。不要把 5GB 总量当成单库可用容量。R2 等可选产品不允许作为基础部署的强制开通项目。

Free 模式 `wrangler.jsonc` 必须只绑定必要 Worker、D1、SQLite DO，使用 DO SQLite class migration；不绑定付费容器、专用推理、必需 R2 或付费存储。用户明确启用扩展时才运行单独配置和成本预检。无需自购域名，可使用 workers.dev（OAuth 回调是否适用需实际配置验证）。开发、测试、生产分开环境与数据库，避免覆盖真实用户数据。

容量策略：

- 静态前端资源由 Static Assets 服务，非必要 API 不经 Worker；查询分页、索引与条件更新，避免全表扫描；同步批处理，日志按批合并和保留期清理。
- DO 使用 hibernation；连接不意味着运行时长永远免费，心跳、消息和不休眠处理仍可能消耗额度。记录真实请求、活跃时间与行计数，不凭理论宣称无限在线。
- 附件压缩、分块上限、摘要同步、可选本地原件；D1 不充当无限量文件系统。检查单行/BLOB、SQL bind、请求体、存储和 CPU 限制。
- Cloud API 网关流式转发；图片在客户端处理；避免在 Worker 中运行计算密集的 ASR、压缩、复杂向量检索或模型推理。网络等待不等于 CPU 免费无限制。
- 免费套餐耗尽时明确提示，停止新云端操作、保留本地 outbox，待额度恢复重试。绝不自动升级 Paid、不自动开通计费产品。可提供用户手动升级入口并说明成本。
- 监控使用量（应用内部计数为估算，Cloudflare dashboard 为实际依据）。测试个人场景、小团队并发、日常聊天流量、断线风暴、重复提交和配额不足。编写 `docs/free-tier.md` 给出计算公式与实测表，区分估算与实测。

示例预算模型（仅设计估算）：假设每天 50 条 Todo 编辑，每条触发若干数据行写入；10 次 Agent run，每次合并成 100 批日志，另有活动、审批、同步记录。按实际 SQL meta 计算 D1 行数、按实际 DO 指标计算请求及 duration，乘以团队人数后检查余量。若负载超过配额，优先优化批次和保留策略，或让用户明确选择升级；不保证所有规模团队都能零元运行。

## 20. 部署、维护与 Agent 一键部署

### 20.1 Monorepo 推荐结构

```text
repo/
  README.md
  README.zh-CN.md
  AGENTS.md
  LICENSE
  COMMERCIAL.md
  CONTRIBUTING.md
  SECURITY.md
  THIRD_PARTY_NOTICES.md
  CHANGELOG.md
  apps/
    android/
    ios/
    web/
    desktop/
    feedback/
  cloud/
    worker/
    migrations/
    durable-objects/
  runner/
    cmd/
    adapters/
    transport/
    policy/
    storage/
  packages/
    protocol/
    schemas/
    task-engine/
    sync-engine/
    ai-gateway/
    intent-protocol/
    design-system/
    mascot/
  sdk/
  scripts/
    deploy.ts
    setup.ts
    doctor.ts
    update.ts
    backup.ts
    restore.ts
    uninstall.ts
  docs/
    product-spec.md
    architecture.md
    requirements-traceability.md
    deployment.md
    free-tier.md
    agent-protocol.md
    security.md
    backup-and-restore.md
    mobile-integrations.md
    troubleshooting.md
    adr/
  tests/
  wrangler.jsonc
  .env.example
```

目录仅建议，实际工程可按工具链调整，必须保持模块职责。依赖锁文件、构建版本、CI、版本化协议、迁移、示例配置、可复现 release。禁止将真实 `.env`、`.dev.vars`、密钥、录音、数据库备份提交仓库。

### 20.2 一键部署脚本要求

脚本是确定性部署入口，Agent Prompt 只是编排脚本。`deploy` 预检 Node/包管理器/Wrangler、Cloudflare 登录与账户权限、Free 模式配置、现有资源和环境；创建或复用 D1 与 DO、填充资源 ID、执行迁移、生成 Worker secrets、部署静态资源和 API、初始化管理员、执行健康检查、生成绑定二维码/代码。脚本可重复执行，避免重复资源、覆盖密钥或删除旧数据。首次部署与升级分离；支持 `--dry-run`、`--environment`、`--free-only`，对付费和破坏性操作 fail closed。若需要浏览器授权，显示官方授权步骤等待用户操作，不能自动获取或泄露凭证。

提供 Deploy to Cloudflare 按钮作为可选入口（按官方支持的资源配置实际验证），以及手动 Wrangler 安装文档。OAuth 凭证由用户在各供应商创建并安全输入；用户不提供时不要伪造登录完成。Runner 下载安装需核验平台架构和 release hash，提供本地构建方法。手机连接通过二维码或输入 Backend URL，预检 HTTPS、版本、服务能力、初始登录方式。真实 APK/IPA 分发受签名和开发者账号限制，未签名构建不得宣称已上架。

`doctor` 检查 D1 migrations、DO 连接、时钟、OAuth callback、权限、密钥是否配置（不显示值）、模型连通性、Runner 在线与项目权限、同步、配额估算。`update` 先备份、兼容性检查、执行迁移、部署、验证；支持安全回滚或前向修复，明确数据库迁移不可逆部分。`backup/restore` 导出版本化数据和附件索引，根密钥单独保护，测试恢复到隔离实例。`uninstall` 默认只停止本地程序，不删除云端数据；永久删除需要明确列出资源和二次确认。

### 20.3 README.md 必须包含的 Agent 一键部署 Prompt（英文）

将以下内容作为可复制代码块放在 README.md 的快速开始区域；同时提供中文版本。最终仓库中将 `<REPOSITORY_URL>` 替换成实际仓库地址，脚本名必须对应真实可运行脚本。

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

### 20.4 README 中文部署 Prompt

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

### 20.5 分发与开源授权

项目目标为非商业免费、公开源码、允许符合许可证条件的使用/修改/分发，商业使用另行授权。暂定 `PolyForm-Noncommercial-1.0.0`，正式发布前从官方或 SPDX 权威来源核对全文，使用完整原文、版权主体和年份，不自行改写条款。它限制商业用途，按 OSI 定义属于 source-available / 源码开放，不应宣传为 OSI-approved open source。个人、团队、非营利和企业内部使用是否落入条款，依据正式许可证判断，不能用 README 自创冲突定义。

`COMMERCIAL.md` 解释商业授权申请方式，具体收费/豁免规则由项目所有者决定；尚未确定是否对小型商业团队豁免。`THIRD_PARTY_NOTICES.md` 保留依赖、字体、模型、插画和外部代码许可；参考 AGPL/GPL 项目优先研究架构与交互，不直接将不兼容代码改许可。建立 SBOM、依赖扫描、贡献者协议策略（若未来双重授权，考虑经审核 CLA）。品牌和原创小熊资产可独立说明使用规则。非商业版本不人为关闭核心功能、不强制遥测、不依赖官方云；免费不等于保证第三方 API 免费。

## 21. 开源方案调研与复用要求

以下为前期讨论的参考候选。实施 Agent 必须在使用前查证仓库是否存在、实际功能、活跃度、许可证、稳定版本、可借鉴模块和是否允许代码复用。前期仅进行了公开文档层面的筛选，不能当作已部署或源码审计结果。优先借鉴思路与数据模型，原创实现产品核心。

| 项目/仓库 | 调研方向 | 实施要求 |
|---|---|---|
| Vikunja（https://github.com/go-vikunja/vikunja） | Todo、任务关系、多视图、权限 | 核对当前许可证；参考数据模型 |
| Tasks.org（https://github.com/tasks/tasks） | Android 原生提醒、重复任务、组件、CalDAV | 研究系统集成，不直接复制 UI |
| OpenTodo（https://github.com/OpenTodoApp/OpenTodo） | AI Todo、同步与自然语言 | 先验证仓库及实际实现 |
| It's a Plan（https://github.com/croffasia/itsaplan） | 团队 Agent、Runner、任务协同 | 先验证仓库及实际协议 |
| Vibe Kanban（https://github.com/BloopAI/vibe-kanban） | Agent 任务、Git Worktree、Diff | 学习代码隔离和执行事件 |
| Paperclip（https://github.com/paperclipai/paperclip） | 多 Agent 调度、预算、任务领取 | 核对原子领取机制和许可 |
| Super Productivity（https://github.com/super-productivity/super-productivity） | 本地优先、时间计划、专注 | 参考时间管理体验 |
| Plane（https://github.com/makeplane/plane） | Workspace、项目管理、Issue | 研究权限与项目模型 |
| Memos（https://github.com/usememos/memos） | 碎片记录、收件箱 | 借鉴快速采集 |
| whisper.cpp（https://github.com/ggml-org/whisper.cpp） | 移动端 ASR | 验证权重、量化、JNI/Swift、许可及性能 |
| ACP（https://agentclientprotocol.com/） | Agent 会话通信标准 | 用真实协议、能力协商、契约测试 |

补充商业产品交互参考：Todoist 的快速任务录入和筛选、Things 3 的信息层级、Linear 的团队任务工作流、Duolingo 的角色与按压交互、用户所指 Lody/Paseo 的视觉风格。参考不代表复制品牌、专有资源或未公开实现。

## 22. 实施路线图与交付门槛

按下面顺序交付，任何阶段未完成都记录在路线图。第一阶段不必实现所有 Agent，但必须完成至少一个真实的端到端 Agent 链路。不要在功能无可用后端时花费大量时间做纯静态页面。

| 阶段 | 交付内容 | 完成门槛 |
|---|---|---|
| 0 工程基线 | monorepo、需求映射、ADR、协议、CI、设计 token、原创熊初稿 | 本地构建、测试、文档存在 |
| 1 Todo + 云端 | Worker/D1/DO、原生 Android、Workspace、GitHub/Google 登录、同步、提醒、基础 UI | 两设备同步、权限测试、离线 CRUD、Free 部署脚本 |
| 2 Capture + AI | 本地 ASR、语音/图片/文字、云端 API Key、结构化归纳、Bug Todo 草案、Android 快捷入口 | 飞行模式 ASR、真实/明确 mock API、图片 Bug 到任务闭环 |
| 3 Runner | Go CLI、配对、设备授权、WSS、一个真实 Adapter、手机控制会话、审批、恢复 | 手机派发到电脑、真实输出、取消/审批、断线重连 |
| 4 团队 Agent | 多 Adapter、共享 Runner、项目映射、GitHub、Diff、协作权限 | 两用户共享任务、授权设备执行、PR 或本地审查 |
| 5 反馈与工作流 | 公开反馈、验证、去重、修复、独立测试、审批、发布状态 | 人工构造可复现 Bug 的真实验证与修复流程，不直接生产写入 |
| 6 多平台 | iOS、Siri、WidgetKit、桌面 GUI、折叠屏完善、厂商助手能力验证、手表 | 真机测试矩阵、明确已支持/待授权 |
| 7 扩展与维护 | 项目记忆、规则引擎、模型路由、总结、导入导出、MCP、SDK、备份迁移、小熊装饰 | 安全测试、可复现发布、无强制付费依赖 |

阶段 1–3 的顺序可并行调整，但必须先实现基本业务和安全边界。Android 预测式返回从初始导航架构开始纳入，不推迟到最后。iOS 无可用 macOS/Xcode/签名时提交完整源代码和可验证构建配置，明确哪些真机/上架验证未完成。后续扩展能力不得破坏基础模式。

## 23. 测试与验收清单（Definition of Done）

每条需求必须至少关联测试或人工验收记录。使用 mock 只能验证契约和错误路径，必须单独标记真实外部服务测试。禁止伪造成功。

| 场景 | 预期结果 |
|---|---|
| 无网络新建任务，杀进程后重开 | 本地数据完整，联网后增量同步 |
| 两个手机同时编辑同一任务 | 可解释冲突处理，无静默丢失 |
| 循环任务跨时区/DST/重复请求 | 发生实例正确且不重复 |
| GitHub/Google OAuth | 授权、回调、绑定、撤销安全；不同身份不误合并 |
| 非成员请求其他 Workspace | 403/404 按策略，WebSocket 和附件同样隔离 |
| 邀请过期/重复使用/撤销 | 拒绝加入，审计完整 |
| 共享 Runner 无项目权限 | 云端及本地均拒绝执行 |
| 设备配对/令牌重放/撤销 | 不能重放或继续接收新任务 |
| 手机派发真实 Agent | Runner 在临时授权项目工作，事件实时回传 |
| 手机锁屏、退出、重新打开 | 本地任务继续，恢复会话及日志 |
| Runner 断网/进程崩溃/重启 | 明确中断，补传或人工恢复，不盲目重复执行 |
| 两 Runner 抢同一任务 | 原子租约只允许一个有效执行者 |
| 审批拒绝/超时/角色撤销 | 高风险工具不执行，界面状态准确 |
| Agent 不支持某模型/暂停 | 禁用对应操作并说明，不伪造支持 |
| 云端 Key 保存、轮换、删除 | 密文保存、无泄漏，删除后不再调用 |
| 供应商 401/429/超时 | 原始记录保存，错误和重试清晰 |
| 自定义 URL 指向私网/重定向 | 云端网关拒绝不安全目标 |
| 飞行模式端侧 ASR | 已下载模型真实输出文本，原音可保留 |
| 图片 + 文字 Bug | 视觉分析生成 Todo 草案，保留截图和不确定性 |
| 未复现 Bug | 标记无法复现/需信息，不能认定虚假 |
| 公开反馈提示注入 | 无法取得代码/Secret/执行高权限命令 |
| 开发测试失败 | 阻止默认发布，进入有限重试或人工处理 |
| Android 预测式返回 | 手势预览、取消、返回及草稿恢复真机验证 |
| 折叠屏、IME、旋转、深色模式 | 无遮挡、丢状态、不可读文字 |
| 桌面组件与快捷入口 | 真实设备可启动记录、显示缓存任务及适用勾选 |
| Free Plan 资源耗尽 | 保留本地数据，不自动升级或产生新付费资源 |
| 全量备份恢复 | 独立实例数据可恢复，密钥处理有说明 |
| 升级旧版本 | 旧功能、UI、任务、配置、密钥不丢失 |

额外测试：API schema fuzz、SSRF、XSS、CSRF、路径穿越、图片大小、并发竞态、权限矩阵、token 泄漏扫描、依赖漏洞扫描、可访问性、性能和电量。对真实用户数据不得进行破坏性测试。性能目标在基准测试后确认：快速记录本地即时保存、滚动不卡顿、ASR 不阻塞 UI、网络中断可恢复、日志批处理节制。记录真实数值，不将设计目标写成实测结果。

## 24. 还需保留的增强能力

- MCP Server / REST / Webhook：让第三方 AI 查询获授权的 Todo、创建任务、追加项目上下文和派发经批准的 Agent 任务；最小 scope、OAuth/短期 token 和审计。
- 扩展 SDK：Agent Adapter、Skill、MCP、Workflow Template、Integration、Theme、Mascot；版本化 manifest、权限声明、签名/来源验证、用户安装确认。扩展市场非 P0，不允许自动下载执行不可信插件。
- Telegram、Discord、浏览器扩展、VS Code 插件、桌面全局快捷键：统一 Capture 和 Task API；机器人不默认公开团队数据，聊天来源权限单独验证。
- CalDAV、Markdown/JSON/CSV 导入导出、日历、番茄钟、工时统计、习惯管理、专注模式；不要让常规 Todo 功能被 Agent 复杂度吞没。
- 智能模型路由：低成本分类、专用 ASR、多模态 Bug、高推理规划、独立审查、本地隐私模型；可选择 fallback，但不得未经同意把敏感数据发给不同供应商。
- 通知：Android 本地通知、iOS 本地通知、可选 FCM/APNs/OEM 推送（需要相应凭证和分发环境）；锁屏隐藏敏感内容。远程推送不可用时，App 恢复前台后增量刷新，不宣称所有地区后台可靠。
- 离线/自托管数据所有权：Workspace 全量迁移、备份、数据导出、账号注销、附件及密钥管理、实例切换、可选端到端加密。

## 25. 官方参考与必须重新核验的外部约束

以下为实施时的权威入口（核验日期 2026-12-07；第三方 API 和套餐会变化）。请使用官方英文文档或原始仓库；不依赖中文第三方教程。部分候选项目与厂商能力尚未验证，实施时应在 ADR 中记录实际验证结果。

- Cloudflare Workers pricing：https://developers.cloudflare.com/workers/platform/pricing/
- Cloudflare Workers limits：https://developers.cloudflare.com/workers/platform/limits/
- D1 pricing：https://developers.cloudflare.com/d1/platform/pricing/
- D1 limits：https://developers.cloudflare.com/d1/platform/limits/
- Durable Objects overview：https://developers.cloudflare.com/durable-objects/
- DO WebSocket Hibernation：https://developers.cloudflare.com/durable-objects/best-practices/websockets/
- Worker Secrets：https://developers.cloudflare.com/workers/configuration/secrets/
- Android Compose Predictive Back：https://developer.android.com/develop/ui/compose/system/predictive-back-setup
- Android system predictive back：https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture
- Android Widgets：https://developer.android.com/develop/ui/views/appwidgets/overview
- Android App Actions：https://developer.android.com/develop/devices/assistant/overview
- Apple App Intents：https://developer.apple.com/documentation/appintents
- Apple WidgetKit：https://developer.apple.com/documentation/widgetkit
- Apple App Store Review Guidelines：https://developer.apple.com/app-store/review/guidelines/
- whisper.cpp：https://github.com/ggml-org/whisper.cpp
- Android whisper.cpp example：https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android
- ACP：https://agentclientprotocol.com/
- Codex app-server 介绍：https://developers.openai.com/blog/codex-as-a-platform
- GitHub Apps：https://docs.github.com/en/apps
- Google OpenID Connect：https://developers.google.com/identity/openid-connect/openid-connect
- PolyForm Noncommercial：https://polyformproject.org/licenses/noncommercial/1.0.0/ （本次查询未能直接打开，正式发布前核验完整文本及 SPDX）
- SPDX license list：https://spdx.org/licenses/PolyForm-Noncommercial-1.0.0.html
- OSI Open Source Definition：https://opensource.org/osd

关键待验证：国内不同网络对 workers.dev/WSS 的稳定性；不同 Agent 的真实模型选择与会话控制；Android ASR 中文准确率、温升、速度与体积；厂商智能助手开放权限；iOS 签名和系统集成；D1/DO 免费额度下的实际流式输出及图片存储成本；自托管 OAuth 回调配置。不得把这些未验证项宣称为已完成。

## 26. 最终交付报告模板

完成阶段后输出：

```text
版本 / Commit：
实际实现的需求 ID：
未完成及原因：
新增或修改文件：
架构决策及与需求的差异：
构建命令及实际结果：
测试命令及实际结果：
真机与外部服务验证（明确 mock / real）：
Cloudflare 实际部署及免费配置检查：
安全检查与已知风险：
用户仍需完成的账号授权或签名：
下一阶段任务：
```

最终必须可以用仓库中的文档和命令复现。交付完成的判定是用户能够安装应用、在本地或自托管实例使用 Todo、记录语音和图片、让 AI 整理卡片、在授权电脑上实际运行 Agent、在手机查看输出，以及在团队 Workspace 内共享任务。不要把 README 的功能列表当成实现，不要把虚拟的 Agent 状态当成执行结果，不要用无授权的云端沙箱替代用户设备。

本项目所有实施以用户已明确提出的产品需求为准。Kumepo 为已确认项目名称；其他品牌细节、初始配色、Go/Kotlin/Swift 等工程选型、默认容量阈值和阶段顺序为当前建议，可通过 ADR 和测试进行调整；调整不得违背 Cloudflare 免费优先、自主部署、用户设备执行、手机端语音、API Key 云端可用、团队协作、图片 Bug 自动拆解、预测式返回、原创小熊及非商业免费原则。
