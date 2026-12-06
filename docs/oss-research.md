# Open-Source & Product Research Audit

Conducted prior to and during Kumepo architecture implementation (2026-12-07). All licensing boundaries were verified before designing Kumepo's original `PolyForm-Noncommercial-1.0.0` codebase. **Zero AGPL/GPL code was copied.**

## 1. Open-Source Projects Studied

| Project | Repository | Verified License | Key Engineering Insights Applied Originally in Kumepo |
|---|---|---|---|
| **Vikunja** | `go-vikunja/vikunja` | AGPL-3.0 | Task relations/dependencies, multi-view projections (List/Kanban/Calendar), single-binary UX inspiration; zero code copied |
| **Tasks.org** | `tasks/tasks` | GPL-3.0 | Native Android reminders, RFC 5545 recurrence UX, home screen widget utility; zero code copied |
| **OpenTodo** | `OpenTodoApp/OpenTodo` | AGPL-3.0 | Local-first client store + sync architecture concepts; zero code copied |
| **It's a Plan** | `croffasia/itsaplan` | AGPL-3.0 | Combined human + AI agent project workspace and runner dispatch workflows; zero code copied |
| **Plane** | `makeplane/plane` | AGPL-3.0 | Workspace -> Project -> Issue/Module/Cycle hierarchy and RBAC permission boundaries; zero code copied |
| **Vibe Kanban** | `BloopAI/vibe-kanban` | Apache-2.0 | **Git Worktree isolation per Agent run**, parallel non-blocking execution, unified Git diff streaming (`runner/src/worktree/git.ts`) |
| **Paperclip** | `paperclipai/paperclip` | MIT | **Atomic task lease checkout** preventing double execution, per-workspace budget governance, approval checkpoints |
| **Super Productivity** | `super-productivity/super-productivity` | MIT | Local-first responsiveness, daily planner & non-intrusive personal productivity ergonomics |
| **Memos** | `usememos/memos` | MIT | Zero-friction capture inbox where raw thoughts are persisted immediately before optional organization |
| **whisper.cpp** | `ggml-org/whisper.cpp` | MIT | On-device offline quantized Whisper (`ggml-tiny-q5_1` ~31 MB, `ggml-base-q5_1` ~57 MB) JNI/XCFramework architecture |
| **ACP** | `agentclientprotocol.com` | Open Spec / Apache-2.0 | JSON-RPC 2.0 stdio protocol (`initialize`, `session/new`, `session/load`, `session/prompt`, `session/cancel`, `session/update`, reverse `session/request_permission` & `fs/*`) implemented natively in `runner/src/adapters/acp-adapter.ts` |

## 2. Commercial Product Interaction References

- **Lody (`lody.ai`) & Paseo (`paseo.sh`)**: Verified as real mobile companion control panels for remote AI coding agents (Claude Code, Codex, OpenCode) emphasizing live streaming logs, git worktrees, voice capture, readable mobile diffs, and one-tap approvals.
- **Duolingo**: Tactile chunky 3D-pressable buttons, warm approachable illustration language, and cheerful micro-feedback without punitive streaks or dark patterns.
- **Todoist / Things 3 / Linear**: Instant keyboard-first task entry, clean visual hierarchy separating everyday Todo lists from deep developer inspection panes.
