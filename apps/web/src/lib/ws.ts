import { parseWsEnvelope, type WsEnvelope } from "@kumepo/protocol";
import { apiRequest, type InstanceConnection } from "./api.js";

/**
 * Live WebSocket Client for Kumepo Web Console (Section 13.1 - 13.2)
 *
 * - Authenticates with short-lived single-use tickets from POST /api/v1/ws/ticket
 * - Sends lightweight "ping" every 45s matching Durable Object Hibernation auto-response
 * - Reconnects with exponential backoff + jitter
 */
export class KumepoWebSocketClient {
  private ws: WebSocket | null = null;
  private closedManually = false;
  private attempt = 0;
  private pingTimer: number | null = null;
  private reconnectTimer: number | null = null;

  constructor(
    private readonly getConn: () => InstanceConnection,
    private readonly onEnvelope: (env: WsEnvelope) => void,
    private readonly onStatusChange: (status: "connecting" | "connected" | "disconnected") => void,
  ) {}

  start(): void {
    this.closedManually = false;
    void this.connect();
  }

  stop(): void {
    this.closedManually = true;
    if (this.pingTimer !== null) window.clearInterval(this.pingTimer);
    if (this.reconnectTimer !== null) window.clearTimeout(this.reconnectTimer);
    this.ws?.close();
    this.ws = null;
    this.onStatusChange("disconnected");
  }

  private async connect(): Promise<void> {
    const conn = this.getConn();
    if (this.closedManually || conn.mode !== "self_hosted" || !conn.accessToken || !conn.workspaceId) {
      return;
    }
    this.onStatusChange("connecting");
    try {
      const { ticket } = await apiRequest<{ ticket: string }>(conn, "/api/v1/ws/ticket", {
        method: "POST",
        body: JSON.stringify({ workspace_id: conn.workspaceId }),
      });
      const wsBase = conn.backendUrl.replace(/\/+$/, "").replace(/^http/i, "ws");
      const sock = new WebSocket(`${wsBase}/ws?ticket=${encodeURIComponent(ticket)}`);
      this.ws = sock;

      sock.onopen = () => {
        this.attempt = 0;
        this.onStatusChange("connected");
        this.pingTimer = window.setInterval(() => {
          if (sock.readyState === WebSocket.OPEN) sock.send("ping");
        }, 45_000);
      };

      sock.onmessage = (event) => {
        const text = typeof event.data === "string" ? event.data : "";
        if (!text || text === "pong") return;
        const parsed = parseWsEnvelope(text);
        if (parsed.ok) {
          this.onEnvelope(parsed.envelope);
        }
      };

      sock.onclose = () => {
        if (this.pingTimer !== null) window.clearInterval(this.pingTimer);
        this.onStatusChange("disconnected");
        this.scheduleReconnect();
      };

      sock.onerror = () => {
        sock.close();
      };
    } catch {
      this.onStatusChange("disconnected");
      this.scheduleReconnect();
    }
  }

  private scheduleReconnect(): void {
    if (this.closedManually) return;
    this.attempt += 1;
    const delay = Math.min(30_000, 1000 * 2 ** Math.min(this.attempt, 5)) + Math.floor(Math.random() * 800);
    this.reconnectTimer = window.setTimeout(() => void this.connect(), delay);
  }
}
