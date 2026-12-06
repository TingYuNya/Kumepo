import { KUMEPO_BRAND } from "@kumepo/design-system";
import { PROTOCOL_ERROR_CODES } from "@kumepo/protocol";

/**
 * Kumepo Relay OpenAPI 3.1.0 Specification Generator (Section 13.4)
 * Served at GET /api/v1/openapi.json for cross-language client generation & contract tests.
 */
export function buildOpenApiSpec(serverUrl: string) {
  return {
    openapi: "3.1.0",
    info: {
      title: `${KUMEPO_BRAND.appName} Relay API`,
      version: "0.1.0",
      description:
        "Cloudflare Free Plan relay, authentication, local-first sync, Cloud AI Gateway, multimodal Bug triage, and Kumepo Runner orchestration API.",
      license: {
        name: "PolyForm Noncommercial License 1.0.0",
        identifier: "PolyForm-Noncommercial-1.0.0",
        url: "https://polyformproject.org/licenses/noncommercial/1.0.0",
      },
    },
    servers: [{ url: serverUrl }],
    components: {
      securitySchemes: {
        bearerAuth: { type: "http", scheme: "bearer", bearerFormat: "JWT" },
        runnerToken: { type: "apiKey", in: "header", name: "X-Kumepo-Runner-Token" },
      },
      schemas: {
        ApiError: {
          type: "object",
          required: ["error", "request_id"],
          properties: {
            error: {
              type: "object",
              required: ["code", "message", "retryable"],
              properties: {
                code: { type: "string", enum: Object.values(PROTOCOL_ERROR_CODES) },
                message: { type: "string" },
                retryable: { type: "boolean" },
                details: {},
              },
            },
            request_id: { type: "string" },
          },
        },
      },
    },
    paths: {
      "/health": {
        get: { summary: "Relay health & D1 check", responses: { "200": { description: "Healthy" } } },
      },
      "/api/v1/capabilities": {
        get: { summary: "Instance capabilities & auth methods", responses: { "200": { description: "Capabilities" } } },
      },
      "/api/v1/openapi.json": {
        get: { summary: "OpenAPI 3.1.0 contract document", responses: { "200": { description: "OpenAPI JSON" } } },
      },
      "/api/v1/setup/claim": {
        post: { summary: "One-time initial Owner bootstrap claim", responses: { "201": { description: "Claimed" }, "409": { description: "Already initialized" } } },
      },
      "/api/v1/auth/{provider}/start": {
        get: { summary: "Start GitHub OAuth or Google OIDC PKCE flow", responses: { "200": { description: "Auth URL" } } },
      },
      "/api/v1/auth/{provider}/callback": {
        get: { summary: "Complete OAuth callback", responses: { "200": { description: "Session issued" } } },
      },
      "/api/v1/auth/session/refresh": {
        post: { summary: "Rotate refresh token", responses: { "200": { description: "Tokens rotated" } } },
      },
      "/api/v1/auth/logout": {
        post: { security: [{ bearerAuth: [] }], summary: "Revoke active session", responses: { "200": { description: "Logged out" } } },
      },
      "/api/v1/ws/ticket": {
        post: { security: [{ bearerAuth: [] }], summary: "Mint 60s single-use WebSocket ticket", responses: { "200": { description: "Ticket issued" } } },
      },
      "/api/v1/workspaces": {
        get: { security: [{ bearerAuth: [] }], summary: "List user workspaces", responses: { "200": { description: "Workspaces" } } },
        post: { security: [{ bearerAuth: [] }], summary: "Create team/personal workspace", responses: { "201": { description: "Created" } } },
      },
      "/api/v1/workspaces/{wsId}/tasks": {
        get: { security: [{ bearerAuth: [] }], summary: "List tasks", responses: { "200": { description: "Tasks" } } },
        post: { security: [{ bearerAuth: [] }], summary: "Create task", responses: { "201": { description: "Created" } } },
      },
      "/api/v1/sync/push": {
        post: { security: [{ bearerAuth: [] }], summary: "Push idempotent local-first mutations", responses: { "200": { description: "Merged/Applied/Conflicts" } } },
      },
      "/api/v1/sync/pull": {
        get: { security: [{ bearerAuth: [] }], summary: "Pull incremental cursor changes", responses: { "200": { description: "Change delta" } } },
      },
      "/api/v1/sync/snapshot": {
        get: { security: [{ bearerAuth: [] }], summary: "Full workspace snapshot rebuild", responses: { "200": { description: "Snapshot" } } },
      },
      "/api/v1/workspaces/{wsId}/attachments": {
        post: { security: [{ bearerAuth: [] }], summary: "Upload Free-tier D1 chunked attachment (<=512 KiB, no SVG/HTML)", responses: { "201": { description: "Uploaded" } } },
      },
      "/api/v1/workspaces/{wsId}/providers": {
        get: { security: [{ bearerAuth: [] }], summary: "List AI providers (masked hints only)", responses: { "200": { description: "Providers" } } },
        post: { security: [{ bearerAuth: [] }], summary: "Register AI provider with AES-256-GCM encryption & SSRF guard", responses: { "201": { description: "Saved" } } },
      },
      "/api/v1/workspaces/{wsId}/providers/rotate-keys": {
        post: { security: [{ bearerAuth: [] }], summary: "Rotate encrypted provider credentials to current KUMEPO_KEY_VERSION", responses: { "200": { description: "Rotated" } } },
      },
      "/api/v1/workspaces/{wsId}/ai/organize": {
        post: { security: [{ bearerAuth: [] }], summary: "Organize raw capture item into structured Todo drafts", responses: { "200": { description: "Draft generated" } } },
      },
      "/api/v1/workspaces/{wsId}/bugs/{bugId}/analyze": {
        post: { security: [{ bearerAuth: [] }], summary: "Multimodal image+text Bug analysis into verification-first Todo drafts", responses: { "200": { description: "Bug analysis draft" } } },
      },
      "/api/v1/workspaces/{wsId}/bugs/{bugId}/duplicates": {
        get: { security: [{ bearerAuth: [] }], summary: "Find candidate duplicate bugs for maintainer review", responses: { "200": { description: "Ranked candidates" } } },
      },
      "/api/v1/public/feedback/{slug}": {
        post: { summary: "Public external bug feedback submission (isolated)", responses: { "201": { description: "Feedback created with status_token" } } },
      },
      "/api/v1/public/feedback/status": {
        post: { summary: "Query own public feedback status via opaque status_token", responses: { "200": { description: "Public status & replies" } } },
      },
      "/api/v1/workspaces/{wsId}/devices/pair": {
        post: { security: [{ bearerAuth: [] }], summary: "Create 5-minute single-use Runner pairing code", responses: { "201": { description: "Pairing challenge" } } },
      },
      "/api/v1/devices/confirm": {
        post: { summary: "Confirm Runner pairing with Ed25519 public key", responses: { "201": { description: "Runner registered" } } },
      },
      "/api/v1/workspaces/{wsId}/runs": {
        get: { security: [{ bearerAuth: [] }], summary: "List Agent runs", responses: { "200": { description: "Runs" } } },
        post: { security: [{ bearerAuth: [] }], summary: "Dispatch Agent run to authorized Runner", responses: { "201": { description: "Run queued" } } },
      },
      "/api/v1/runs/{runId}/claim": {
        post: { security: [{ runnerToken: [] }], summary: "Atomically lease queued Agent run", responses: { "200": { description: "Lease granted" }, "409": { description: "Lease conflict" } } },
      },
      "/api/v1/runs/{runId}/events": {
        post: { security: [{ runnerToken: [] }], summary: "Ingest batched Runner events fenced by lease_epoch", responses: { "200": { description: "Acked" } } },
      },
      "/api/v1/workspaces/{wsId}/approvals/{approvalId}/decide": {
        post: { security: [{ bearerAuth: [] }], summary: "Approve or deny pending Runner tool call", responses: { "200": { description: "Decision recorded" } } },
      },
      "/api/v1/workspaces/{wsId}/runs/{runId}/recover": {
        post: { security: [{ bearerAuth: [] }], summary: "Recover interrupted/recovery_required Agent run", responses: { "200": { description: "Recovery action applied" } } },
      },
      "/api/v1/workspaces/{wsId}/workflows": {
        get: { security: [{ bearerAuth: [] }], summary: "List versioned DAG workflows", responses: { "200": { description: "Workflows" } } },
        post: { security: [{ bearerAuth: [] }], summary: "Create DAG workflow with cycle validation", responses: { "201": { description: "Created" } } },
      },
      "/api/v1/workspaces/{wsId}/export": {
        get: { security: [{ bearerAuth: [] }], summary: "Export versioned workspace backup JSON (secrets excluded)", responses: { "200": { description: "Backup JSON" } } },
      },
      "/api/v1/workspaces/{wsId}/restore": {
        post: { security: [{ bearerAuth: [] }], summary: "Restore versioned workspace backup JSON", responses: { "200": { description: "Restored" } } },
      },
    },
  };
}
