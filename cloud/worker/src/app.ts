import { Hono } from "hono";
import { KUMEPO_BRAND } from "@kumepo/design-system";
import { sha256Hex } from "./auth.js";
import { jsonError, newId, nowIso, type WorkerEnv, type WorkerVariables } from "./env.js";
import { buildOpenApiSpec } from "./openapi.js";
import { aiAndBugRoutes } from "./routes/ai-and-bugs.js";
import { attachmentRoutes } from "./routes/attachments.js";
import { authRoutes } from "./routes/auth.js";
import { runnerRoutes } from "./routes/runners-and-runs.js";
import { taskRoutes } from "./routes/tasks.js";
import { workflowAndOpsRoutes } from "./routes/workflows-and-ops.js";
import { workspaceRoutes } from "./routes/workspaces.js";

/**
 * Kumepo Relay Hono Application Factory
 * Separated from `index.ts` (which re-exports `WorkspaceHubDO` from `cloudflare:workers`)
 * so both Cloudflare Workers runtime and Node-based real SQLite E2E tests execute the exact same router.
 */

export function createWorkerApp() {
  const app = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

  app.use("*", async (c, next) => {
    const reqId = c.req.header("X-Request-Id") ?? newId("req");
    c.set("requestId", reqId);
    await next();
    c.header("X-Request-Id", reqId);
    c.header("X-Content-Type-Options", "nosniff");
    c.header("X-Frame-Options", "DENY");
    c.header("Referrer-Policy", "strict-origin-when-cross-origin");
  });

  app.get("/health", async (c) => {
    let dbHealthy = false;
    try {
      await c.env.DB.prepare("SELECT 1 AS ok").first();
      dbHealthy = true;
    } catch {
      dbHealthy = false;
    }
    return c.json({
      status: dbHealthy ? "ok" : "degraded",
      app_name: c.env.KUMEPO_APP_NAME ?? KUMEPO_BRAND.appName,
      module: KUMEPO_BRAND.modules.relay,
      protocol_version: 1,
      free_mode: (c.env.KUMEPO_FREE_MODE ?? "true") === "true",
      d1_connected: dbHealthy,
      timestamp: nowIso(),
    });
  });

  app.get("/api/v1/health", (c) => c.redirect("/health", 307));

  app.get("/api/v1/openapi.json", (c) => {
    const serverUrl = (c.env.KUMEPO_PUBLIC_URL ?? new URL(c.req.url).origin).replace(/\/+$/, "");
    return c.json(buildOpenApiSpec(serverUrl));
  });

  app.get("/api/v1/capabilities", async (c) => {
    const initialized = await c.env.DB.prepare(
      `SELECT 1 AS ok FROM instance_settings WHERE key = 'owner_initialized'`,
    )
      .first()
      .catch(() => null);

    return c.json({
      app_name: c.env.KUMEPO_APP_NAME ?? KUMEPO_BRAND.appName,
      wordmark: KUMEPO_BRAND.wordmark,
      protocol_version: 1,
      free_mode: (c.env.KUMEPO_FREE_MODE ?? "true") === "true",
      owner_initialized: Boolean(initialized),
      auth_methods: {
        bootstrap_setup: !initialized && Boolean(c.env.KUMEPO_BOOTSTRAP_TOKEN),
        github_oauth: Boolean(c.env.GITHUB_OAUTH_CLIENT_ID && c.env.GITHUB_OAUTH_CLIENT_SECRET),
        google_oidc: Boolean(c.env.GOOGLE_OAUTH_CLIENT_ID && c.env.GOOGLE_OAUTH_CLIENT_SECRET),
      },
      cloud_ai_gateway_ready: Boolean(c.env.KUMEPO_MASTER_KEY),
      limits: {
        max_attachment_bytes: Number.parseInt(c.env.KUMEPO_MAX_ATTACHMENT_BYTES ?? "524288", 10),
        max_item_sync_bytes: Number.parseInt(c.env.KUMEPO_MAX_ITEM_SYNC_BYTES ?? "1048576", 10),
      },
    });
  });

  app.get("/ws", async (c) => {
    if (c.req.header("Upgrade")?.toLowerCase() !== "websocket") {
      return jsonError(c, 426 as 400, "UPGRADE_REQUIRED", "WebSocket upgrade required");
    }

    const origin = c.req.header("Origin");
    const publicUrl = c.env.KUMEPO_PUBLIC_URL;
    if (origin && publicUrl) {
      try {
        const expectedOrigin = new URL(publicUrl).origin;
        if (
          origin !== expectedOrigin &&
          !origin.startsWith("http://localhost:") &&
          !origin.startsWith("http://127.0.0.1:")
        ) {
          return jsonError(c, 403, "INVALID_ORIGIN", "Cross-site WebSocket origin rejected");
        }
      } catch {
        // ignore malformed publicUrl
      }
    }

    const ticket = c.req.query("ticket");
    if (!ticket) {
      return jsonError(c, 401, "MISSING_WS_TICKET", "Short-lived WebSocket ticket required");
    }
    const ticketHash = await sha256Hex(ticket);
    const row = await c.env.DB.prepare(`SELECT * FROM ws_tickets WHERE ticket_hash = ?`)
      .bind(ticketHash)
      .first<{
        ticket_hash: string;
        workspace_id: string;
        principal_type: "user" | "runner";
        principal_id: string;
        role: string;
        expires_at: string;
        consumed_at: string | null;
      }>();

    if (!row || row.consumed_at || row.expires_at <= nowIso()) {
      return jsonError(c, 401, "INVALID_WS_TICKET", "WebSocket ticket is invalid, expired, or already used");
    }

    const consume = await c.env.DB.prepare(
      `UPDATE ws_tickets SET consumed_at = ? WHERE ticket_hash = ? AND consumed_at IS NULL`,
    )
      .bind(nowIso(), ticketHash)
      .run();
    if ((consume.meta?.changes ?? 0) === 0) {
      return jsonError(c, 401, "WS_TICKET_REPLAY", "WebSocket ticket already used");
    }

    if (!c.env.WORKSPACE_HUB) {
      return jsonError(c, 503, "DO_UNAVAILABLE", "WorkspaceHubDO binding is not available");
    }

    const doId = c.env.WORKSPACE_HUB.idFromName(row.workspace_id);
    const stub = c.env.WORKSPACE_HUB.get(doId);
    const forwardHeaders = new Headers(c.req.raw.headers);
    forwardHeaders.set("X-Kumepo-Workspace-Id", row.workspace_id);
    forwardHeaders.set("X-Kumepo-Principal-Type", row.principal_type);
    forwardHeaders.set("X-Kumepo-Principal-Id", row.principal_id);
    forwardHeaders.set("X-Kumepo-Role", row.role);

    return stub.fetch(new Request(c.req.url, { headers: forwardHeaders }));
  });

  const api = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();
  api.route("/", authRoutes);
  api.route("/", workspaceRoutes);
  api.route("/", taskRoutes);
  api.route("/", attachmentRoutes);
  api.route("/", aiAndBugRoutes);
  api.route("/", runnerRoutes);
  api.route("/", workflowAndOpsRoutes);

  app.route("/api/v1", api);

  app.get("/f/:slug", async (c) => {
    if (c.env.ASSETS) {
      return c.env.ASSETS.fetch(new Request(new URL("/feedback.html", c.req.url), c.req.raw));
    }
    const slug = c.req.param("slug");
    const ep = await c.env.DB.prepare(
      `SELECT slug, privacy_notice, max_attachment_bytes FROM feedback_endpoints WHERE slug = ? AND enabled = 1`,
    )
      .bind(slug)
      .first();
    if (!ep) return jsonError(c, 404, "NOT_FOUND", "Feedback form not found");
    return c.json({ app_name: KUMEPO_BRAND.appName, endpoint: ep });
  });

  app.all("*", async (c) => {
    if (c.req.path.startsWith("/api/")) {
      return jsonError(c, 404, "NOT_FOUND", `Route not found: ${c.req.method} ${c.req.path}`);
    }
    if (c.env.ASSETS) {
      const direct = await c.env.ASSETS.fetch(c.req.raw);
      if (direct.status !== 404 || c.req.method !== "GET") return direct;
      return c.env.ASSETS.fetch(new Request(new URL("/index.html", c.req.url), c.req.raw));
    }
    return jsonError(c, 404, "NOT_FOUND", "Static assets not built yet");
  });

  app.onError((err, c) => {
    return jsonError(c, 500, "INTERNAL_ERROR", err.message || "Unexpected server error");
  });

  return app;
}
