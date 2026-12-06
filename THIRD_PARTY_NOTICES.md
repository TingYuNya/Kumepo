# Third-Party Notices & Open-Source License Audit

This document records (1) direct software dependencies used by Kumepo and (2) the license verification of open-source projects studied during architecture research.

## 1. Direct Runtime & Build Dependencies

All direct npm/Android/Swift dependencies used by Kumepo are permissively licensed (MIT, Apache-2.0, BSD, ISC):

- **Hono** — MIT License (Cloudflare Worker router)
- **Zod** — MIT License (Runtime schema validation)
- **React & React DOM** — MIT License (Web SPA & Feedback page)
- **Vite** — MIT License (Web bundler)
- **Lucide React** — ISC License (UI iconography)
- **ws** — MIT License (Node.js WebSocket client/server for Runner & tests)
- **Wrangler** — MIT / Apache-2.0 License (Cloudflare CLI)
- **Vitest** — MIT License (Test runner)
- **AndroidX / Jetpack Compose / Material 3 / Room / WorkManager / Glance** — Apache License 2.0
- **Kotlin / Kotlinx Coroutines / Serialization** — Apache License 2.0
- **OkHttp** — Apache License 2.0
- **whisper.cpp** (`ggml-org/whisper.cpp`, optional native on-device ASR integration) — MIT License. Whisper base/tiny model weights are distributed by OpenAI under the MIT License; downloaded on demand with SHA-256 verification and never bundled without attribution.
- **ChillRoundF (寒蝉全圆体)** (`Warren2060/ChillRound`, Copyright ChillType) — SIL Open Font License 1.1 (OFL-1.1). Bundled rounded CJK + Latin typeface for Android and Web typography.
- **Nunito** (`google/fonts`, Copyright Vernon Adams et al.) — SIL Open Font License 1.1 (OFL-1.1). Bundled rounded Latin & numeral typeface for Web typography.

## 2. Studied Reference Projects (Architectural Study Only — Zero Code Copied)

During active research, the following projects were inspected for architectural patterns, data modeling, and licensing compatibility. **No code was copied from copyleft (AGPL/GPL) projects.**

| Project | Repository | Verified License | Reuse Policy |
|---|---|---|---|
| Vikunja | `go-vikunja/vikunja` | AGPL-3.0 | Studied task relations & views conceptually only; **zero code copied** |
| OpenTodo | `OpenTodoApp/OpenTodo` | AGPL-3.0 | Studied local-first IndexedDB sync conceptually only; **zero code copied** |
| It's a Plan | `croffasia/itsaplan` | AGPL-3.0 | Studied human+agent project board concepts only; **zero code copied** |
| Plane | `makeplane/plane` | AGPL-3.0 | Studied workspace/project RBAC model conceptually only; **zero code copied** |
| Tasks.org | `tasks/tasks` | GPL-3.0 | Studied Android reminder/recurrence UX conceptually only; **zero code copied** |
| Vibe Kanban | `BloopAI/vibe-kanban` | Apache-2.0 | Studied Git worktree agent isolation & diff streaming architecture |
| Paperclip | `paperclipai/paperclip` | MIT | Studied agent atomic checkout/lease & budget governance concepts |
| Super Productivity | `super-productivity/super-productivity` | MIT | Studied local-first planning & focus ergonomics |
| Memos | `usememos/memos` | MIT | Studied zero-friction capture inbox & resource attachment patterns |
| ACP | `agentclientprotocol.com` | Apache-2.0 / Open Spec | Implemented Kumepo's original JSON-RPC 2.0 ACP client adapter per official spec |
| whisper.cpp | `ggml-org/whisper.cpp` | MIT | Planned native JNI/C-bridge target for on-device Whisper models |

## 3. Original Brand & Artwork

The Kumepo wordmark (`kumepo.`), design system tokens, and **Pepo** 2D abstract bear SVG assets in `packages/mascot` are original works created specifically for Kumepo. No assets from Duolingo, Lody, Paseo, or third-party mascot libraries were copied.
