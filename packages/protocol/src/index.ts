import { z } from "zod";

/**
 * Kumepo Wire Protocol v1
 *
 * Covers:
 * 1. Cloud <-> Mobile/Web/Runner WebSocket envelope & 16 message types (Section 13.2)
 * 2. Runner AgentCapabilities negotiation contract (Section 12.4)
 * 3. ACP (Agent Client Protocol) JSON-RPC 2.0 wire types (Section 12.4 & 21)
 */

export const PROTOCOL_VERSION = 1 as const;
export const MAX_WS_FRAME_BYTES = 262_144; // 256 KiB hard cap per frame

export const WsMessageTypeSchema = z.enum([
  "hello",
  "hello_ack",
  "capabilities",
  "heartbeat",
  "presence",
  "task.available",
  "task.claim",
  "task.claimed",
  "run.event.batch",
  "run.ack",
  "run.cancel",
  "approval.request",
  "approval.decision",
  "sync.changed",
  "error",
  "reconnect",
]);
export type WsMessageType = z.infer<typeof WsMessageTypeSchema>;

export const WsEnvelopeSchema = z.object({
  protocol_version: z.literal(PROTOCOL_VERSION),
  type: WsMessageTypeSchema,
  message_id: z.string().min(1).max(128),
  correlation_id: z.string().max(128).optional(),
  workspace_id: z.string().min(1).max(128),
  device_id: z.string().max(128).optional(),
  run_id: z.string().max(128).optional(),
  lease_epoch: z.number().int().min(0).optional(),
  sequence_from: z.number().int().min(0).optional(),
  sequence_to: z.number().int().min(0).optional(),
  sent_at: z.string().datetime(),
  payload: z.record(z.unknown()).default({}),
});
export type WsEnvelope = z.infer<typeof WsEnvelopeSchema>;

export const AgentCapabilitiesSchema = z.object({
  supports_resume: z.boolean(),
  supports_streaming: z.boolean(),
  supports_model_selection: z.boolean(),
  supports_reasoning_effort: z.boolean(),
  supports_approval: z.boolean(),
  supports_cancel: z.boolean(),
  supports_pause: z.boolean(),
  supports_images: z.boolean(),
  supports_tool_events: z.boolean(),
  supports_session_modes: z.boolean(),
  supports_diff: z.boolean(),
  protocol: z.enum(["acp", "codex_app_server", "codex_exec", "claude_stream_json", "cli", "custom"]),
  unsupported_reasons: z.record(z.string()).default({}),
});
export type AgentCapabilities = z.infer<typeof AgentCapabilitiesSchema>;

export const ModelOptionSchema = z.object({
  id: z.string().min(1),
  display_name: z.string().min(1),
  provider: z.string().min(1),
  source: z.enum(["discovered", "config", "manual"]),
  supports_vision: z.boolean().nullable().default(null),
  supports_reasoning_effort: z.boolean().nullable().default(null),
});
export type ModelOption = z.infer<typeof ModelOptionSchema>;

export const InstalledAgentInfoSchema = z.object({
  adapter_id: z.string().min(1),
  name: z.string().min(1),
  installed: z.boolean(),
  version: z.string().nullable().default(null),
  executable_path: z.string().nullable().default(null),
  auth_status: z.enum(["ready", "needs_login", "unknown", "unavailable"]).default("unknown"),
  capabilities: AgentCapabilitiesSchema,
  models: z.array(ModelOptionSchema).default([]),
  is_test_adapter: z.boolean().default(false),
});
export type InstalledAgentInfo = z.infer<typeof InstalledAgentInfoSchema>;

export const AgentEventKindSchema = z.enum([
  "status",
  "thought",
  "message_delta",
  "message_complete",
  "plan",
  "tool_call",
  "tool_result",
  "approval_requested",
  "approval_resolved",
  "diff",
  "test_result",
  "error",
  "completed",
]);
export type AgentEventKind = z.infer<typeof AgentEventKindSchema>;

export const AgentEventSchema = z.object({
  sequence: z.number().int().min(1),
  timestamp: z.string().datetime(),
  kind: AgentEventKindSchema,
  text: z.string().optional(),
  tool_call_id: z.string().optional(),
  tool_name: z.string().optional(),
  risk_level: z.enum(["low", "medium", "high", "critical"]).optional(),
  diff_unified: z.string().optional(),
  exit_code: z.number().int().optional(),
  metadata: z.record(z.unknown()).optional(),
});
export type AgentEvent = z.infer<typeof AgentEventSchema>;

export const ApprovalDecisionValueSchema = z.enum([
  "approve_once",
  "approve_session",
  "deny",
]);
export type ApprovalDecisionValue = z.infer<typeof ApprovalDecisionValueSchema>;

export const ApprovalPayloadSchema = z.object({
  approval_id: z.string().min(1),
  run_id: z.string().min(1),
  tool_call_id: z.string().min(1),
  lease_epoch: z.number().int().min(1),
  agent_name: z.string().min(1),
  device_id: z.string().min(1),
  tool_name: z.string().min(1),
  command_or_scope: z.string().min(1).max(2000),
  risk_level: z.enum(["low", "medium", "high", "critical"]),
  reason: z.string().max(1000),
  expires_at: z.string().datetime(),
});
export type ApprovalPayload = z.infer<typeof ApprovalPayloadSchema>;

/**
 * ACP (Agent Client Protocol) JSON-RPC 2.0 Types
 * Ref: https://agentclientprotocol.com/
 */
export interface JsonRpcRequest {
  jsonrpc: "2.0";
  id: number | string;
  method: string;
  params?: Record<string, unknown>;
}

export interface JsonRpcNotification {
  jsonrpc: "2.0";
  method: string;
  params?: Record<string, unknown>;
}

export interface JsonRpcResponse {
  jsonrpc: "2.0";
  id: number | string;
  result?: unknown;
  error?: {
    code: number;
    message: string;
    data?: unknown;
  };
}

export type JsonRpcMessage = JsonRpcRequest | JsonRpcNotification | JsonRpcResponse;

export const PROTOCOL_ERROR_CODES = {
  UNAUTHORIZED: "UNAUTHORIZED",
  FORBIDDEN: "FORBIDDEN",
  NOT_FOUND: "NOT_FOUND",
  FRAME_TOO_LARGE: "FRAME_TOO_LARGE",
  INVALID_ENVELOPE: "INVALID_ENVELOPE",
  LEASE_CONFLICT: "LEASE_CONFLICT",
  STALE_LEASE_EPOCH: "STALE_LEASE_EPOCH",
  APPROVAL_EXPIRED: "APPROVAL_EXPIRED",
  APPROVAL_REPLAY: "APPROVAL_REPLAY",
  PATH_TRAVERSAL_BLOCKED: "PATH_TRAVERSAL_BLOCKED",
  SSRF_BLOCKED: "SSRF_BLOCKED",
  QUOTA_EXCEEDED: "QUOTA_EXCEEDED",
  BUDGET_EXCEEDED: "BUDGET_EXCEEDED",
  UNSUPPORTED_CAPABILITY: "UNSUPPORTED_CAPABILITY",
} as const;

export function parseWsEnvelope(raw: string): { ok: true; envelope: WsEnvelope } | { ok: false; code: string; message: string } {
  const bytes = new TextEncoder().encode(raw).byteLength;
  if (bytes > MAX_WS_FRAME_BYTES) {
    return {
      ok: false,
      code: PROTOCOL_ERROR_CODES.FRAME_TOO_LARGE,
      message: `Frame exceeds ${MAX_WS_FRAME_BYTES} bytes (${bytes} bytes)`,
    };
  }
  try {
    const json = JSON.parse(raw);
    const parsed = WsEnvelopeSchema.safeParse(json);
    if (!parsed.success) {
      return {
        ok: false,
        code: PROTOCOL_ERROR_CODES.INVALID_ENVELOPE,
        message: parsed.error.issues.map((i) => `${i.path.join(".")}: ${i.message}`).join("; "),
      };
    }
    return { ok: true, envelope: parsed.data };
  } catch (err) {
    return {
      ok: false,
      code: PROTOCOL_ERROR_CODES.INVALID_ENVELOPE,
      message: err instanceof Error ? err.message : "Invalid JSON",
    };
  }
}

export function createWsEnvelope(
  type: WsMessageType,
  workspaceId: string,
  payload: Record<string, unknown>,
  opts?: {
    messageId?: string;
    correlationId?: string;
    deviceId?: string;
    runId?: string;
    leaseEpoch?: number;
    sequenceFrom?: number;
    sequenceTo?: number;
  },
): WsEnvelope {
  return {
    protocol_version: PROTOCOL_VERSION,
    type,
    message_id: opts?.messageId ?? `msg_${crypto.randomUUID().replace(/-/g, "")}`,
    correlation_id: opts?.correlationId,
    workspace_id: workspaceId,
    device_id: opts?.deviceId,
    run_id: opts?.runId,
    lease_epoch: opts?.leaseEpoch,
    sequence_from: opts?.sequenceFrom,
    sequence_to: opts?.sequenceTo,
    sent_at: new Date().toISOString(),
    payload,
  };
}
