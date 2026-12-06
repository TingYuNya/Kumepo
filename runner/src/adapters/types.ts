import type {
  AgentCapabilities,
  AgentEvent,
  ApprovalDecisionValue,
  InstalledAgentInfo,
  ModelOption,
} from "@kumepo/protocol";

/**
 * Kumepo Runner AgentAdapter Contract (Section 12.4)
 */

export interface SessionConfig {
  run_id: string;
  session_id: string;
  working_dir: string;
  allowed_root: string;
  model_id?: string | null;
  reasoning_effort?: "low" | "medium" | "high" | null;
  sandbox_mode?: "read-only" | "workspace-write";
  onApprovalRequest: (req: {
    tool_call_id: string;
    tool_name: string;
    command_or_scope: string;
    risk_level: "low" | "medium" | "high" | "critical";
    reason: string;
  }) => Promise<ApprovalDecisionValue>;
}

export interface SessionHandle {
  session_id: string;
  remote_session_ref: string;
  adapter_id: string;
  pid?: number;
}

export interface TurnInput {
  prompt: string;
  image_paths?: string[];
}

export interface CancelResult {
  canceled: boolean;
  termination_detail: string;
}

export interface AgentAdapter {
  readonly adapterId: string;
  detect(): Promise<InstalledAgentInfo>;
  capabilities(): Promise<AgentCapabilities>;
  listModels(): Promise<ModelOption[]>;
  createSession(config: SessionConfig): Promise<SessionHandle>;
  resumeSession(handle: SessionHandle, config: SessionConfig): Promise<{ resumed: boolean; detail: string }>;
  sendTurn(handle: SessionHandle, input: TurnInput): AsyncIterable<AgentEvent>;
  cancel(handle: SessionHandle): Promise<CancelResult>;
  close(handle: SessionHandle): Promise<void>;
}
