# Changelog

All notable changes to **Kumepo** are documented in this file.

## [0.1.0] - 2026-12-07

### Added
- Initial Kumepo monorepo with Cloudflare Free Plan default architecture (`Workers + D1 + SQLite Durable Objects with WebSocket Hibernation + Static Assets`).
- Shared packages: `@kumepo/schemas`, `@kumepo/protocol`, `@kumepo/task-engine`, `@kumepo/sync-engine`, `@kumepo/ai-gateway`, `@kumepo/intent-protocol`, `@kumepo/design-system`, `@kumepo/mascot` (original Pepo 2D abstract bear vector & animation system).
- Cloudflare D1 schema (`0001_initial_schema.sql`), SQLite Durable Object (`WorkspaceHubDO`), and Hono REST + WebSocket API (`/api/v1/*`, `/ws`, `/f/:slug`).
- Kumepo Runner CLI (`kumepo`) with Ed25519 device pairing, local SQLite storage, realpath security allowlist, Git worktree isolation, and real adapters (ACP JSON-RPC 2.0, Codex CLI/app-server, Claude Code stream-json, OpenCode, Gemini CLI).
- React + TypeScript Web Console and standalone Public Bug Feedback page.
- Native Android Jetpack Compose app with Android Predictive Back (`NavHost` + `PredictiveBackHandler` + `enableOnBackInvokedCallback`), foldable adaptive layout, Room + outbox sync, pluggable offline ASR (`whisper.cpp` JNI interface + OS fallback + model manager), Glance widgets, Quick Settings Tile, App Shortcuts, and Share Intent capture.
- Native iOS SwiftUI source project with NavigationStack, App Intents, WidgetKit, Keychain, and pluggable ASR bridge.
- Tauri v2 Desktop companion shell, MCP Server (`@kumepo/mcp-server`), TypeScript SDK (`@kumepo/sdk`), and idempotent deployment/ops scripts (`deploy`, `setup`, `doctor`, `update`, `backup`, `restore`, `uninstall`).
