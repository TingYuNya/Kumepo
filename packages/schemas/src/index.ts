import { z } from "zod";

/**
 * Kumepo Shared Domain Schemas (v1)
 *
 * Strictly separates Todo status, Agent Run status, Bug Verification status,
 * ASR transcription status, and Workspace RBAC roles per product-spec.md.
 */

export const WorkspaceRoleSchema = z.enum(["owner", "admin", "developer", "member", "guest"]);
export type WorkspaceRole = z.infer<typeof WorkspaceRoleSchema>;

export const TaskStatusSchema = z.enum([
  "inbox",
  "open",
  "in_progress",
  "blocked",
  "done",
  "canceled",
  "archived",
]);
export type TaskStatus = z.infer<typeof TaskStatusSchema>;

export const TaskPrioritySchema = z.enum(["none", "low", "medium", "high", "urgent"]);
export type TaskPriority = z.infer<typeof TaskPrioritySchema>;

export const AssigneeTypeSchema = z.enum(["unassigned", "human", "agent"]);
export type AssigneeType = z.infer<typeof AssigneeTypeSchema>;

export const AsrStatusSchema = z.enum([
  "recording",
  "saved",
  "transcribing",
  "transcribed",
  "failed",
  "canceled",
]);
export type AsrStatus = z.infer<typeof AsrStatusSchema>;

export const AgentRunStatusSchema = z.enum([
  "created",
  "queued",
  "leased",
  "starting",
  "running",
  "waiting_approval",
  "waiting_input",
  "testing",
  "succeeded",
  "failed",
  "canceled",
  "interrupted",
  "recovery_required",
  "expired",
]);
export type AgentRunStatus = z.infer<typeof AgentRunStatusSchema>;

export const BugStatusSchema = z.enum([
  "received",
  "triaging",
  "awaiting_review",
  "awaiting_verification",
  "verifying",
  "reproduced",
  "needs_info",
  "not_reproduced",
  "duplicate",
  "feature_request",
  "invalid",
  "verification_failed",
  "accepted_for_fix",
  "fixing",
  "awaiting_fix_review",
  "fixed",
  "released",
]);
export type BugStatus = z.infer<typeof BugStatusSchema>;

export const ProviderProtocolSchema = z.enum([
  "openai_chat",
  "openai_responses",
  "anthropic_messages",
  "gemini_generate",
  "openai_compatible",
  "mock_test",
]);
export type ProviderProtocol = z.infer<typeof ProviderProtocolSchema>;

export const CredentialLocationSchema = z.enum(["cloud_gateway", "device_only", "runner_only"]);
export type CredentialLocation = z.infer<typeof CredentialLocationSchema>;

export const ItemSourceTypeSchema = z.enum([
  "text",
  "voice",
  "image",
  "link",
  "clipboard",
  "share",
  "public_feedback",
  "bug_report",
]);
export type ItemSourceType = z.infer<typeof ItemSourceTypeSchema>;

export const CaptureIntentKindSchema = z.enum(["auto", "note", "todo", "idea", "bug", "requirement"]);
export type CaptureIntentKind = z.infer<typeof CaptureIntentKindSchema>;

export const ReminderSchema = z.object({
  id: z.string().min(1),
  reminder_at: z.string().datetime(),
  channel: z.enum(["local", "push", "in_app"]).default("local"),
  delivery_status: z.enum(["pending", "sent", "dismissed", "failed"]).default("pending"),
});
export type Reminder = z.infer<typeof ReminderSchema>;

export const TaskSchema = z.object({
  id: z.string().min(1),
  workspace_id: z.string().min(1),
  project_id: z.string().nullable().default(null),
  list_id: z.string().nullable().default(null),
  parent_id: z.string().nullable().default(null),
  source_item_id: z.string().nullable().default(null),
  title: z.string().min(1).max(300),
  description: z.string().max(20000).default(""),
  status: TaskStatusSchema.default("open"),
  priority: TaskPrioritySchema.default("none"),
  assignee_type: AssigneeTypeSchema.default("unassigned"),
  assignee_id: z.string().nullable().default(null),
  creator_id: z.string().min(1),
  due_at: z.string().datetime().nullable().default(null),
  start_at: z.string().datetime().nullable().default(null),
  all_day_date: z
    .string()
    .regex(/^\d{4}-\d{2}-\d{2}$/)
    .nullable()
    .default(null),
  timezone: z.string().min(1).default("UTC"),
  estimate_minutes: z.number().int().min(0).max(100000).nullable().default(null),
  sort_key: z.string().min(1).default("a0"),
  recurrence_rule: z.string().max(500).nullable().default(null),
  recurrence_occurrence_id: z.string().nullable().default(null),
  reminders: z.array(ReminderSchema).default([]),
  tags: z.array(z.string().min(1).max(64)).max(32).default([]),
  attachments: z.array(z.string().min(1)).max(32).default([]),
  acceptance_criteria: z.array(z.string().min(1).max(500)).max(32).default([]),
  auto_complete_on_agent_pass: z.boolean().default(false),
  created_at: z.string().datetime(),
  updated_at: z.string().datetime(),
  completed_at: z.string().datetime().nullable().default(null),
  version: z.number().int().min(1).default(1),
  deleted_at: z.string().datetime().nullable().default(null),
});
export type Task = z.infer<typeof TaskSchema>;

export const ItemSchema = z.object({
  id: z.string().min(1),
  workspace_id: z.string().min(1),
  project_id: z.string().nullable().default(null),
  source_type: ItemSourceTypeSchema,
  intent_kind: CaptureIntentKindSchema.default("auto"),
  original_text: z.string().max(50000).default(""),
  machine_transcript: z.string().max(50000).nullable().default(null),
  edited_transcript: z.string().max(50000).nullable().default(null),
  asr_status: AsrStatusSchema.nullable().default(null),
  source_url: z.string().url().nullable().default(null),
  attachment_ids: z.array(z.string()).default([]),
  captured_timezone: z.string().default("UTC"),
  creator_id: z.string().min(1),
  status: z.enum(["inbox", "organized", "archived"]).default("inbox"),
  created_at: z.string().datetime(),
  updated_at: z.string().datetime(),
  version: z.number().int().min(1).default(1),
  deleted_at: z.string().datetime().nullable().default(null),
});
export type Item = z.infer<typeof ItemSchema>;

/**
 * Section 8: Structured AI Inspiration -> Todo Organization Schema
 */
export const AiSuggestionSchema = z.object({
  type: z.enum(["task", "idea", "note", "bug", "requirement"]),
  title: z.string().min(1).max(200),
  description: z.string().max(4000).default(""),
  project_id: z.string().nullable().default(null),
  project_candidates: z.array(z.string()).max(5).default([]),
  priority: TaskPrioritySchema.nullable().default(null),
  due_at: z.string().datetime().nullable().default(null),
  due_date_local: z
    .string()
    .regex(/^\d{4}-\d{2}-\d{2}$/)
    .nullable()
    .default(null),
  timezone: z.string().min(1).default("UTC"),
  tags: z.array(z.string().max(48)).max(12).default([]),
  subtasks: z.array(z.string().min(1).max(200)).max(20).default([]),
  acceptance_criteria: z.array(z.string().min(1).max(400)).max(15).default([]),
  uncertainties: z.array(z.string().min(1).max(300)).max(15).default([]),
  source_evidence: z
    .array(
      z.object({
        kind: z.enum(["text", "transcript", "image", "link"]),
        quote: z.string().max(500),
      }),
    )
    .max(10)
    .default([]),
});
export type AiSuggestion = z.infer<typeof AiSuggestionSchema>;

export const AiOrganizeOutputSchema = z.object({
  schema_version: z.literal(1),
  source_item_id: z.string().min(1),
  summary: z.string().min(1).max(1000),
  language: z.string().min(2).max(20).default("zh-CN"),
  suggestions: z.array(AiSuggestionSchema).min(1).max(20),
});
export type AiOrganizeOutput = z.infer<typeof AiOrganizeOutputSchema>;

/**
 * Section 9.2: Multimodal Image + Text Bug Analysis -> Todo Draft Schema
 */
export const BugTodoDraftSchema = z.object({
  kind: z.enum(["verification", "investigation", "fix_candidate", "regression_test"]),
  title: z.string().min(1).max(200),
  description: z.string().max(2000).optional().default(""),
  depends_on: z.array(z.number().int().min(0)).max(10).optional().default([]),
  acceptance_criteria: z.array(z.string().min(1).max(400)).max(10).optional().default([]),
});
export type BugTodoDraft = z.infer<typeof BugTodoDraftSchema>;

export const BugAnalysisOutputSchema = z.object({
  schema_version: z.literal(1),
  bug_id: z.string().min(1),
  title: z.string().min(1).max(200),
  observations: z.array(z.string().min(1).max(500)).min(1).max(20),
  user_report: z.string().max(5000),
  impact_scope: z.string().max(500).nullable().default(null),
  device_and_version: z.string().max(300).nullable().default(null),
  expected_result: z.string().max(1000).nullable().default(null),
  actual_result: z.string().max(1000).nullable().default(null),
  hypotheses: z.array(z.string().min(1).max(500)).max(15).default([]),
  reproduction: z.object({
    status: z.enum(["unverified", "verified", "not_reproduced"]).default("unverified"),
    steps: z.array(z.string().min(1).max(400)).max(20).default([]),
  }),
  missing_information: z.array(z.string().min(1).max(300)).max(15).default([]),
  todo_drafts: z.array(BugTodoDraftSchema).min(1).max(16),
  evidence: z
    .array(
      z.object({
        attachment_id: z.string().min(1),
        kind: z.enum(["user_screenshot", "log", "ocr_extract", "runner_capture"]),
      }),
    )
    .max(20)
    .default([]),
});
export type BugAnalysisOutput = z.infer<typeof BugAnalysisOutputSchema>;

/**
 * Section 7.1: AI Provider Configuration
 */
export const ProviderCapabilitiesSchema = z.object({
  streaming: z.boolean().default(false),
  vision: z.boolean().default(false),
  structured_json: z.boolean().default(false),
  asr: z.boolean().default(false),
  tools: z.boolean().default(false),
  reasoning_effort: z.boolean().default(false),
});
export type ProviderCapabilities = z.infer<typeof ProviderCapabilitiesSchema>;

export const CreateProviderInputSchema = z.object({
  display_name: z.string().min(1).max(100),
  owner_scope: z.enum(["personal", "workspace"]).default("workspace"),
  credential_location: CredentialLocationSchema.default("cloud_gateway"),
  protocol: ProviderProtocolSchema,
  base_url: z.string().url().max(500),
  api_key: z.string().min(1).max(512).optional(),
  default_model: z.string().min(1).max(160),
  fallback_model: z.string().max(160).nullable().default(null),
  timeout_ms: z.number().int().min(1000).max(120000).default(30000),
  max_output_tokens: z.number().int().min(64).max(128000).default(4096),
  context_limit: z.number().int().min(1024).max(2000000).default(128000),
  temperature: z.number().min(0).max(2).nullable().default(null),
  reasoning_effort: z.enum(["low", "medium", "high"]).nullable().default(null),
  capabilities: ProviderCapabilitiesSchema.default({}),
  daily_budget_usd: z.number().min(0).max(10000).nullable().default(null),
  monthly_budget_usd: z.number().min(0).max(100000).nullable().default(null),
  max_requests_per_day: z.number().int().min(1).max(100000).default(500),
  enabled: z.boolean().default(true),
});
export type CreateProviderInput = z.infer<typeof CreateProviderInputSchema>;

/**
 * Section 13.3: Sync Push/Pull Schemas
 */
export const SyncMutationSchema = z.object({
  mutation_id: z.string().min(8).max(128),
  entity_type: z.enum(["task", "item", "todo_list", "project", "comment", "bug_report"]),
  entity_id: z.string().min(1).max(128),
  operation: z.enum(["create", "update", "delete"]),
  base_version: z.number().int().min(0),
  changed_fields: z.record(z.unknown()),
  client_timestamp: z.string().datetime(),
});
export type SyncMutation = z.infer<typeof SyncMutationSchema>;

export const SyncPushRequestSchema = z.object({
  workspace_id: z.string().min(1),
  client_id: z.string().min(1).max(128),
  mutations: z.array(SyncMutationSchema).min(1).max(100),
});
export type SyncPushRequest = z.infer<typeof SyncPushRequestSchema>;

/**
 * Section 15.3: Versioned JSON DAG Workflow Definition
 */
export const WorkflowTriggerSchema = z.enum([
  "item.created",
  "feedback.submitted",
  "bug.reproduced",
  "task.completed",
  "pr.test_failed",
  "runner.online",
  "schedule.cron",
]);

export const WorkflowNodeSchema = z.object({
  id: z.string().min(1).max(64),
  action: z.enum([
    "ai.organize",
    "ai.bug_analyze",
    "task.create_draft",
    "notify.member",
    "runner.dispatch_verify",
    "runner.dispatch_dev",
    "runner.dispatch_test",
    "runner.dispatch_review",
    "approval.request",
    "ai.summarize",
  ]),
  depends_on: z.array(z.string()).default([]),
  config: z.record(z.unknown()).default({}),
  requires_approval: z.boolean().default(false),
  max_retries: z.number().int().min(0).max(5).default(1),
});

export const WorkflowDefinitionSchema = z.object({
  schema_version: z.literal(1),
  name: z.string().min(1).max(120),
  trigger: WorkflowTriggerSchema,
  conditions: z
    .object({
      project_ids: z.array(z.string()).optional(),
      tags: z.array(z.string()).optional(),
      max_budget_usd: z.number().min(0).optional(),
    })
    .default({}),
  max_rounds: z.number().int().min(1).max(10).default(3),
  max_concurrency: z.number().int().min(1).max(5).default(1),
  nodes: z.array(WorkflowNodeSchema).min(1).max(25),
});
export type WorkflowDefinition = z.infer<typeof WorkflowDefinitionSchema>;

/**
 * Unified API Error Envelope (Section 13.4)
 */
export const ApiErrorEnvelopeSchema = z.object({
  error: z.object({
    code: z.string(),
    message: z.string(),
    retryable: z.boolean().default(false),
    details: z.unknown().optional(),
  }),
  request_id: z.string(),
});
export type ApiErrorEnvelope = z.infer<typeof ApiErrorEnvelopeSchema>;

/**
 * Valid Agent Run State Transitions (Section 12.5)
 */
export const VALID_RUN_TRANSITIONS: Record<AgentRunStatus, readonly AgentRunStatus[]> = {
  created: ["queued", "canceled"],
  queued: ["leased", "canceled", "expired"],
  leased: ["starting", "running", "canceled", "interrupted", "expired"],
  starting: ["running", "failed", "canceled", "interrupted"],
  running: [
    "waiting_approval",
    "waiting_input",
    "testing",
    "succeeded",
    "failed",
    "canceled",
    "interrupted",
  ],
  waiting_approval: ["running", "canceled", "interrupted", "expired", "failed"],
  waiting_input: ["running", "canceled", "interrupted", "expired"],
  testing: ["running", "succeeded", "failed", "canceled", "interrupted"],
  succeeded: [],
  failed: ["queued"],
  canceled: [],
  interrupted: ["recovery_required", "canceled"],
  recovery_required: ["queued", "running", "canceled", "failed"],
  expired: ["queued"],
};

export function isValidRunTransition(from: AgentRunStatus, to: AgentRunStatus): boolean {
  return VALID_RUN_TRANSITIONS[from]?.includes(to) ?? false;
}
