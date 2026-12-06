# Kumepo System Architecture

## High-Level Topology

```mermaid
flowchart TD
  Android[Native Android Compose + Glance + Whisper ASR] <-->|HTTPS / WSS| Worker[Cloudflare Worker Relay]
  IOS[Native iOS SwiftUI + App Intents + WidgetKit] <-->|HTTPS / WSS| Worker
  Web[Web Console & Public Feedback SPA] <-->|HTTPS / WSS| Worker
  Worker <--> D1[(Cloudflare D1 SQLite)]
  Worker <--> DO[WorkspaceHubDO SQLite + WS Hibernation]
  Worker --> GW[Cloud AI Gateway AEAD + SSRF Guard]
  GW --> LLM[User-Configured External Model APIs]
  DO <-->|Outbound WSS Only| Runner[Kumepo Runner CLI on User Device]
  Runner --> Adapter[ACP / Codex / Claude / OpenCode / Gemini]
  Adapter --> WT[Isolated Git Worktree + Local Tests]
```

## Core Architectural Boundaries

1. **Cloudflare Free Plan Default (`wrangler.jsonc`)**:
   - Static frontends (`apps/web/dist`) served directly by Workers Static Assets.
   - Authoritative persistent data stored in Cloudflare D1 (`cloud/migrations/0001_initial_schema.sql`).
   - Ephemeral presence, live streaming event relay, and approval pushes routed through per-workspace sharded `WorkspaceHubDO` SQLite Durable Objects with WebSocket Hibernation (`setWebSocketAutoResponse("ping", "pong")`).
   - Optional Cloud AI Gateway decrypts user API keys inside Worker runtime (AES-256-GCM + AAD) to call external HTTPS AI APIs.
2. **User-Device Execution (`runner/`)**:
   - All Coding Agents, file edits, git worktrees, tests, and bug reproductions execute exclusively on user-authorized computers.
   - No inbound firewall ports or VPS required; Runner opens outbound HTTPS/WSS connections using short-lived WS tickets.
3. **Offline-First & Multi-Instance Isolation**:
   - Clients persist tasks, capture items, and sync outboxes locally (`SQLite` on Android, `localStorage` on Web) partitioned by backend instance URL.
   - Basic personal Todo and on-device ASR operate without Cloudflare login or AI API keys.
