import { DurableObject } from "cloudflare:workers";
import {
  createWsEnvelope,
  MAX_WS_FRAME_BYTES,
  parseWsEnvelope,
  PROTOCOL_ERROR_CODES,
  type WsEnvelope,
} from "@kumepo/protocol";

/**
 * WorkspaceHubDO — SQLite-backed Cloudflare Durable Object with WebSocket Hibernation API
 *
 * Per Section 13.1 & Section 19:
 * - Sharded per Workspace ID (eliminates global singleton hotspot)
 * - Uses WebSocket Hibernation (`ctx.acceptWebSocket` + `serializeAttachment`) so idle
 *   connections sleep without consuming paid duration quotas
 * - Uses `setWebSocketAutoResponse` for heartbeat ping/pong without waking the DO
 * - D1 remains the authoritative durable store; DO SQLite stores only ephemeral presence/routing state
 * - Never stores long-lived secrets in socket attachments
 */

export interface SocketAuthAttachment {
  workspace_id: string;
  principal_type: "user" | "runner";
  principal_id: string;
  role: string;
  connected_at: string;
}

export class WorkspaceHubDO extends DurableObject {
  constructor(ctx: DurableObjectState, env: unknown) {
    super(ctx, env);
    this.ctx.blockConcurrencyWhile(async () => {
      this.ctx.storage.sql.exec(`
        CREATE TABLE IF NOT EXISTS presence (
          principal_key TEXT PRIMARY KEY,
          principal_type TEXT NOT NULL,
          principal_id TEXT NOT NULL,
          status TEXT NOT NULL,
          capabilities_json TEXT NOT NULL DEFAULT '{}',
          last_seen_at TEXT NOT NULL
        );
      `);
      // Auto-respond to lightweight heartbeat pings without waking DO CPU (Free-tier optimization)
      this.ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair("ping", "pong"));
    });
  }

  override async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);

    // Internal broadcast / control endpoints invoked only by the trusted Kumepo Worker
    if (request.method === "POST" && url.pathname === "/internal/broadcast") {
      const body = (await request.json()) as {
        envelope: WsEnvelope;
        target_principal_type?: "user" | "runner" | "all";
        target_principal_id?: string;
      };
      const delivered = this.broadcastEnvelope(
        body.envelope,
        body.target_principal_type ?? "all",
        body.target_principal_id,
      );
      return Response.json({ delivered });
    }

    if (request.method === "POST" && url.pathname === "/internal/disconnect") {
      // Used immediately when a member or Runner is revoked (Section 11.3 & 12.2)
      const body = (await request.json()) as {
        principal_type: "user" | "runner";
        principal_id: string;
        reason?: string;
      };
      const closed = this.disconnectPrincipal(
        body.principal_type,
        body.principal_id,
        body.reason ?? "Access revoked",
      );
      return Response.json({ closed });
    }

    if (request.method === "GET" && url.pathname === "/internal/presence") {
      const rows = this.ctx.storage.sql
        .exec(`SELECT principal_type, principal_id, status, capabilities_json, last_seen_at FROM presence`)
        .toArray();
      return Response.json({ presence: rows, active_sockets: this.ctx.getWebSockets().length });
    }

    // WebSocket Upgrade (already authenticated via short-lived ticket in Worker before forwarding)
    if (request.headers.get("Upgrade")?.toLowerCase() === "websocket") {
      const workspaceId = request.headers.get("X-Kumepo-Workspace-Id");
      const principalType = request.headers.get("X-Kumepo-Principal-Type") as "user" | "runner" | null;
      const principalId = request.headers.get("X-Kumepo-Principal-Id");
      const role = request.headers.get("X-Kumepo-Role") ?? "member";

      if (!workspaceId || !principalType || !principalId) {
        return new Response("Missing authenticated attachment headers", { status: 401 });
      }

      // Free-tier safety cap: prevent single-workspace connection flood
      if (this.ctx.getWebSockets().length >= 200) {
        return new Response("Workspace WebSocket connection limit reached", { status: 429 });
      }

      const pair = new WebSocketPair();
      const [client, server] = Object.values(pair) as [WebSocket, WebSocket];

      const attachment: SocketAuthAttachment = {
        workspace_id: workspaceId,
        principal_type: principalType,
        principal_id: principalId,
        role,
        connected_at: new Date().toISOString(),
      };

      const tag = `${principalType}:${principalId}`;
      this.ctx.acceptWebSocket(server, [tag, principalType]);
      server.serializeAttachment(attachment);

      const now = new Date().toISOString();
      this.ctx.storage.sql.exec(
        `INSERT INTO presence (principal_key, principal_type, principal_id, status, last_seen_at)
         VALUES (?, ?, ?, 'online', ?)
         ON CONFLICT(principal_key) DO UPDATE SET status='online', last_seen_at=excluded.last_seen_at`,
        tag,
        principalType,
        principalId,
        now,
      );

      // Send hello_ack and notify workspace of online presence
      const ack = createWsEnvelope("hello_ack", workspaceId, {
        principal_type: principalType,
        principal_id: principalId,
        role,
        heartbeat_hint_ms: 45_000,
        max_frame_bytes: MAX_WS_FRAME_BYTES,
      });
      server.send(JSON.stringify(ack));

      this.broadcastEnvelope(
        createWsEnvelope("presence", workspaceId, {
          principal_type: principalType,
          principal_id: principalId,
          status: "online",
          last_seen_at: now,
        }),
        "all",
      );

      return new Response(null, { status: 101, webSocket: client });
    }

    return new Response("Not Found", { status: 404 });
  }

  override async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    const attachment = ws.deserializeAttachment() as SocketAuthAttachment | null;
    if (!attachment) {
      ws.close(1008, "Missing authentication context");
      return;
    }

    const raw = typeof message === "string" ? message : new TextDecoder().decode(message);
    if (raw === "ping") {
      ws.send("pong");
      return;
    }

    const parsed = parseWsEnvelope(raw);
    if (!parsed.ok) {
      ws.send(
        JSON.stringify(
          createWsEnvelope("error", attachment.workspace_id, {
            code: parsed.code,
            message: parsed.message,
          }),
        ),
      );
      return;
    }

    const env = parsed.envelope;
    // Enforce tenant isolation: client cannot spoof another workspace_id
    if (env.workspace_id !== attachment.workspace_id) {
      ws.send(
        JSON.stringify(
          createWsEnvelope("error", attachment.workspace_id, {
            code: PROTOCOL_ERROR_CODES.FORBIDDEN,
            message: "Cross-workspace WebSocket message rejected",
          }),
        ),
      );
      return;
    }

    const now = new Date().toISOString();
    const key = `${attachment.principal_type}:${attachment.principal_id}`;

    if (env.type === "heartbeat") {
      this.ctx.storage.sql.exec(
        `UPDATE presence SET last_seen_at = ?, status = 'online' WHERE principal_key = ?`,
        now,
        key,
      );
      return;
    }

    if (env.type === "capabilities" && attachment.principal_type === "runner") {
      this.ctx.storage.sql.exec(
        `UPDATE presence SET capabilities_json = ?, last_seen_at = ? WHERE principal_key = ?`,
        JSON.stringify(env.payload),
        now,
        key,
      );
      this.broadcastEnvelope(
        createWsEnvelope(
          "capabilities",
          attachment.workspace_id,
          { ...env.payload, runner_id: attachment.principal_id },
          { deviceId: attachment.principal_id },
        ),
        "user",
      );
      return;
    }

    // Relay live streaming events & approval requests from authenticated Runners to Workspace users
    if (
      attachment.principal_type === "runner" &&
      (env.type === "run.event.batch" || env.type === "approval.request" || env.type === "task.claimed")
    ) {
      const sanitized: WsEnvelope = {
        ...env,
        device_id: attachment.principal_id,
        workspace_id: attachment.workspace_id,
      };
      this.broadcastEnvelope(sanitized, "user");
      ws.send(
        JSON.stringify(
          createWsEnvelope(
            "run.ack",
            attachment.workspace_id,
            { ack_message_id: env.message_id, sequence_to: env.sequence_to ?? 0 },
            { correlationId: env.message_id, runId: env.run_id },
          ),
        ),
      );
      return;
    }

    // Reject unauthenticated/unauthorized client impersonation of runner-only events
    if (attachment.principal_type === "user" && env.type === "run.event.batch") {
      ws.send(
        JSON.stringify(
          createWsEnvelope("error", attachment.workspace_id, {
            code: PROTOCOL_ERROR_CODES.FORBIDDEN,
            message: "Only authenticated Runners may emit run.event.batch",
          }),
        ),
      );
    }
  }

  override async webSocketClose(ws: WebSocket): Promise<void> {
    this.handleSocketGone(ws);
  }

  override async webSocketError(ws: WebSocket): Promise<void> {
    this.handleSocketGone(ws);
  }

  private handleSocketGone(ws: WebSocket): void {
    const attachment = ws.deserializeAttachment() as SocketAuthAttachment | null;
    if (!attachment) return;
    const tag = `${attachment.principal_type}:${attachment.principal_id}`;
    const remaining = this.ctx.getWebSockets(tag).filter((s) => s !== ws);
    if (remaining.length === 0) {
      const now = new Date().toISOString();
      this.ctx.storage.sql.exec(
        `UPDATE presence SET status = 'offline', last_seen_at = ? WHERE principal_key = ?`,
        now,
        tag,
      );
      this.broadcastEnvelope(
        createWsEnvelope("presence", attachment.workspace_id, {
          principal_type: attachment.principal_type,
          principal_id: attachment.principal_id,
          status: "offline",
          last_seen_at: now,
        }),
        "all",
      );
    }
  }

  private broadcastEnvelope(
    envelope: WsEnvelope,
    targetType: "user" | "runner" | "all",
    targetPrincipalId?: string,
  ): number {
    const serialized = JSON.stringify(envelope);
    let sockets: WebSocket[];
    if (targetPrincipalId && targetType !== "all") {
      sockets = this.ctx.getWebSockets(`${targetType}:${targetPrincipalId}`);
    } else if (targetType !== "all") {
      sockets = this.ctx.getWebSockets(targetType);
    } else {
      sockets = this.ctx.getWebSockets();
    }
    let delivered = 0;
    for (const sock of sockets) {
      try {
        sock.send(serialized);
        delivered++;
      } catch {
        // Socket may already be closing
      }
    }
    return delivered;
  }

  private disconnectPrincipal(
    principalType: "user" | "runner",
    principalId: string,
    reason: string,
  ): number {
    const tag = `${principalType}:${principalId}`;
    const sockets = this.ctx.getWebSockets(tag);
    for (const sock of sockets) {
      try {
        sock.close(4003, reason);
      } catch {
        // ignore
      }
    }
    this.ctx.storage.sql.exec(`DELETE FROM presence WHERE principal_key = ?`, tag);
    return sockets.length;
  }
}
