import { z } from "zod";
import type { Task } from "@kumepo/schemas";

/**
 * Kumepo TypeScript SDK & Extension Manifest Contract (EXT-01, Section 24)
 */

export const ExtensionManifestSchema = z.object({
  manifest_version: z.literal(1),
  id: z.string().regex(/^[a-z0-9][a-z0-9._-]{2,64}$/),
  name: z.string().min(1).max(80),
  version: z.string().min(1).max(32),
  kind: z.enum([
    "agent_adapter",
    "skill",
    "mcp",
    "workflow_template",
    "integration",
    "theme",
    "mascot",
  ]),
  permissions: z.array(
    z.enum([
      "tasks:read",
      "tasks:write",
      "capture:write",
      "project_memory:read",
      "agent:dispatch",
      "network:allowlisted",
    ]),
  ),
  source_url: z.string().url(),
  sha256_integrity: z.string().regex(/^[a-f0-9]{64}$/),
});
export type ExtensionManifest = z.infer<typeof ExtensionManifestSchema>;

export class KumepoClient {
  private readonly baseUrl: string;
  private readonly token: string;

  constructor(opts: { backendUrl: string; accessToken: string }) {
    this.baseUrl = opts.backendUrl.replace(/\/+$/, "");
    this.token = opts.accessToken;
  }

  private async request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const res = await fetch(`${this.baseUrl}${path}`, {
      ...init,
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${this.token}`,
        ...(init.headers ?? {}),
      },
    });
    const data = (await res.json()) as Record<string, unknown>;
    if (!res.ok) {
      throw new Error((data.error as { message?: string } | undefined)?.message ?? `HTTP ${res.status}`);
    }
    return data as T;
  }

  listTasks(workspaceId: string): Promise<{ tasks: Task[] }> {
    return this.request(`/api/v1/workspaces/${workspaceId}/tasks`);
  }

  createTask(workspaceId: string, input: { title: string; description?: string; project_id?: string | null; priority?: string }): Promise<Task> {
    return this.request(`/api/v1/workspaces/${workspaceId}/tasks`, {
      method: "POST",
      body: JSON.stringify(input),
    });
  }

  captureIdea(workspaceId: string, text: string, projectId?: string | null): Promise<{ id: string }> {
    return this.request(`/api/v1/workspaces/${workspaceId}/items`, {
      method: "POST",
      body: JSON.stringify({ source_type: "text", intent_kind: "idea", original_text: text, project_id: projectId ?? null }),
    });
  }

  dispatchAgent(workspaceId: string, input: { project_id: string; adapter_id: string; prompt: string; task_id?: string }): Promise<{ id: string; status: string }> {
    return this.request(`/api/v1/workspaces/${workspaceId}/runs`, {
      method: "POST",
      body: JSON.stringify(input),
    });
  }
}
