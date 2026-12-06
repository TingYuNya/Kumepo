# Kumepo Agent & Wire Protocol Reference (`docs/agent-protocol.md`)

## 1. WebSocket Envelope (Protocol v1)

Max frame size: `262,144` bytes (256 KiB). Large attachments/logs use authenticated REST routes.

Message types (`packages/protocol/src/index.ts`):
`hello`, `hello_ack`, `capabilities`, `heartbeat`, `presence`, `task.available`, `task.claim`, `task.claimed`, `run.event.batch`, `run.ack`, `run.cancel`, `approval.request`, `approval.decision`, `sync.changed`, `error`, `reconnect`.

Hibernation heartbeat: Client/Runner sends plain text `"ping"`, Durable Object auto-responds `"pong"` via `setWebSocketAutoResponse` without waking DO compute.

## 2. ACP (Agent Client Protocol) Integration

`runner/src/adapters/acp-adapter.ts` implements JSON-RPC 2.0 over stdio:
- `initialize` -> negotiates protocol version & client fs capabilities
- `session/new` / `session/load` / `session/set_config_option` / `session/close`
- `session/prompt` -> streams `session/update` notifications (`agent_thought`, `agent_message`, `plan`, `tool_call`, `tool_call_update`)
- `session/cancel` + OS process-tree termination
- Reverse Agent -> Client RPC: `session/request_permission` (routed to Kumepo Cloud Approval), `fs/read_text_file` & `fs/write_text_file` (contained by `assertPathWithinAllowedRoot`)

## 3. REST API Summary (`/api/v1`)

- Instance: `GET /health`, `GET /api/v1/capabilities`, `POST /api/v1/setup/claim`
- Auth: `GET /api/v1/auth/:provider/start`, `GET /api/v1/auth/:provider/callback`, `POST /api/v1/auth/session/refresh`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me`, `POST /api/v1/ws/ticket`
- Workspaces & Projects: `GET/POST /api/v1/workspaces`, `/workspaces/:wsId/members`, `/workspaces/:wsId/invitations`, `POST /api/v1/invitations/accept`, `/workspaces/:wsId/projects`, `/projects/:projectId/repositories`, `/projects/:projectId/memory`, `POST /api/v1/webhooks/github`
- Capture, Tasks & Sync: `/workspaces/:wsId/lists`, `/items`, `/tasks`, `/dependencies`, `/comments`, `POST /api/v1/sync/push`, `GET /api/v1/sync/pull`, `GET /api/v1/sync/snapshot`
- Attachments: `POST/GET/DELETE /api/v1/workspaces/:wsId/attachments`
- AI & Bugs: `/workspaces/:wsId/providers`, `/providers/:id/test`, `POST /ai/organize`, `GET /summary`, `/bugs`, `/bugs/:id/analyze`, `/bugs/:id/accept-drafts`, `/bugs/:id/evidence`, `POST /api/v1/public/feedback/:slug`, `POST /api/v1/public/feedback/status`
- Runners & Runs: `/devices/pair`, `POST /api/v1/devices/confirm`, `/devices`, `/devices/:id/revoke`, `POST /api/v1/runner/capabilities`, `GET /api/v1/runner/queued`, `POST /api/v1/runs/:id/claim`, `POST /api/v1/runs/:id/events`, `/runs/:id/approvals`, `/approvals/:id/decide`, `/runs/:id/cancel`
- Workflows & Ops: `/workflows`, `/workflows/:id/run`, `/audit`, `/usage`, `/export`, `/restore`, `DELETE /api/v1/account`
