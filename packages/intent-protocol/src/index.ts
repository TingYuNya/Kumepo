import { z } from "zod";

/**
 * Kumepo Unified Intent Gateway Protocol (Section 17.1)
 *
 * Shared across Android App Shortcuts / Quick Settings Tile / Glance Widgets /
 * Share Sheet / OEM Assistant Adapters, iOS App Intents / Siri / WidgetKit,
 * and Desktop Global Shortcuts.
 *
 * Security Invariant: System assistants ONLY pass typed parameters into Kumepo.
 * Kumepo ALWAYS verifies authentication, workspace permissions, and explicit
 * unlock/confirmation for sensitive actions (dispatch_agent, approve_task, cancel_task).
 */

export const KumepoIntentNameSchema = z.enum([
  "capture_idea",
  "capture_voice",
  "create_todo",
  "query_todos",
  "report_bug",
  "dispatch_agent",
  "query_agent",
  "approve_task",
  "cancel_task",
  "append_context",
]);
export type KumepoIntentName = z.infer<typeof KumepoIntentNameSchema>;

export const IntentSourceSchema = z.enum([
  "widget",
  "shortcut",
  "tile",
  "share_sheet",
  "siri",
  "google_assistant",
  "oem_assistant",
  "watch",
  "desktop_hotkey",
  "deep_link",
]);
export type IntentSource = z.infer<typeof IntentSourceSchema>;

export const KumepoIntentPayloadSchema = z.object({
  intent: KumepoIntentNameSchema,
  source: IntentSourceSchema,
  workspace_id: z.string().optional(),
  project_name_or_id: z.string().max(160).optional(),
  text: z.string().max(20000).optional(),
  url: z.string().url().optional(),
  task_id: z.string().optional(),
  run_id: z.string().optional(),
  approval_id: z.string().optional(),
  filter: z.enum(["today", "inbox", "overdue", "agent", "approvals"]).optional(),
  auto_start_recording: z.boolean().default(false),
});
export type KumepoIntentPayload = z.infer<typeof KumepoIntentPayloadSchema>;

export const SENSITIVE_INTENTS: ReadonlySet<KumepoIntentName> = new Set([
  "dispatch_agent",
  "approve_task",
  "cancel_task",
]);

export function requiresDeviceUnlockAndConfirm(intent: KumepoIntentName): boolean {
  return SENSITIVE_INTENTS.has(intent);
}

export function serializeIntentDeepLink(payload: KumepoIntentPayload): string {
  const params = new URLSearchParams();
  params.set("source", payload.source);
  if (payload.workspace_id) params.set("workspace_id", payload.workspace_id);
  if (payload.project_name_or_id) params.set("project", payload.project_name_or_id);
  if (payload.text) params.set("text", payload.text);
  if (payload.url) params.set("url", payload.url);
  if (payload.task_id) params.set("task_id", payload.task_id);
  if (payload.run_id) params.set("run_id", payload.run_id);
  if (payload.approval_id) params.set("approval_id", payload.approval_id);
  if (payload.filter) params.set("filter", payload.filter);
  if (payload.auto_start_recording) params.set("record", "1");
  return `kumepo://intent/${payload.intent}?${params.toString()}`;
}

export function parseIntentDeepLink(uri: string): KumepoIntentPayload | null {
  try {
    const parsed = new URL(uri);
    if (parsed.protocol !== "kumepo:" || parsed.hostname !== "intent") {
      return null;
    }
    const intentName = parsed.pathname.replace(/^\/+/, "");
    const candidate = {
      intent: intentName,
      source: parsed.searchParams.get("source") ?? "deep_link",
      workspace_id: parsed.searchParams.get("workspace_id") ?? undefined,
      project_name_or_id: parsed.searchParams.get("project") ?? undefined,
      text: parsed.searchParams.get("text") ?? undefined,
      url: parsed.searchParams.get("url") ?? undefined,
      task_id: parsed.searchParams.get("task_id") ?? undefined,
      run_id: parsed.searchParams.get("run_id") ?? undefined,
      approval_id: parsed.searchParams.get("approval_id") ?? undefined,
      filter: parsed.searchParams.get("filter") ?? undefined,
      auto_start_recording: parsed.searchParams.get("record") === "1",
    };
    const res = KumepoIntentPayloadSchema.safeParse(candidate);
    return res.success ? res.data : null;
  } catch {
    return null;
  }
}
