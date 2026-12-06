#!/usr/bin/env node
import readline from "node:readline";
import { KumepoClient } from "@kumepo/sdk";

/**
 * Kumepo MCP Server over stdio (EXT-01, Section 24)
 *
 * Exposes minimal-scope authorized tools to third-party AI hosts (Claude Desktop, Cursor, IDEs):
 * - kumepo_list_tasks
 * - kumepo_create_task
 * - kumepo_capture_idea
 * - kumepo_dispatch_agent (requires explicit workspace permission & approval)
 */

const backendUrl = process.env.KUMEPO_BACKEND_URL ?? "http://127.0.0.1:8787";
const accessToken = process.env.KUMEPO_ACCESS_TOKEN ?? "";
const defaultWorkspaceId = process.env.KUMEPO_WORKSPACE_ID ?? "";
const client = new KumepoClient({ backendUrl, accessToken });

const TOOLS = [
  {
    name: "kumepo_list_tasks",
    description: "List active Todo tasks in an authorized Kumepo workspace.",
    inputSchema: {
      type: "object",
      properties: { workspace_id: { type: "string" } },
    },
  },
  {
    name: "kumepo_create_task",
    description: "Create a new Todo task in an authorized Kumepo workspace.",
    inputSchema: {
      type: "object",
      required: ["title"],
      properties: {
        workspace_id: { type: "string" },
        title: { type: "string" },
        description: { type: "string" },
        priority: { type: "string", enum: ["none", "low", "medium", "high", "urgent"] },
      },
    },
  },
  {
    name: "kumepo_capture_idea",
    description: "Capture raw inspiration text into Kumepo Inbox.",
    inputSchema: {
      type: "object",
      required: ["text"],
      properties: {
        workspace_id: { type: "string" },
        text: { type: "string" },
      },
    },
  },
];

function reply(id: number | string, result?: unknown, error?: { code: number; message: string }) {
  process.stdout.write(`${JSON.stringify({ jsonrpc: "2.0", id, ...(error ? { error } : { result }) })}\n`);
}

const rl = readline.createInterface({ input: process.stdin });
rl.on("line", async (line) => {
  const trimmed = line.trim();
  if (!trimmed) return;
  let req: { id?: number | string; method?: string; params?: Record<string, unknown> };
  try {
    req = JSON.parse(trimmed) as { id?: number | string; method?: string; params?: Record<string, unknown> };
  } catch {
    return;
  }
  if (req.id === undefined) return;

  if (req.method === "initialize") {
    reply(req.id, {
      protocolVersion: "2024-11-05",
      serverInfo: { name: "kumepo-mcp-server", version: "0.1.0" },
      capabilities: { tools: {} },
    });
    return;
  }

  if (req.method === "tools/list") {
    reply(req.id, { tools: TOOLS });
    return;
  }

  if (req.method === "tools/call") {
    const name = String(req.params?.name ?? "");
    const args = (req.params?.arguments ?? {}) as Record<string, unknown>;
    const wsId = String(args.workspace_id ?? defaultWorkspaceId);
    if (!accessToken || !wsId) {
      reply(req.id, undefined, {
        code: -32001,
        message: "Set KUMEPO_ACCESS_TOKEN and KUMEPO_WORKSPACE_ID environment variables",
      });
      return;
    }
    try {
      let data: unknown;
      if (name === "kumepo_list_tasks") {
        data = await client.listTasks(wsId);
      } else if (name === "kumepo_create_task") {
        data = await client.createTask(wsId, {
          title: String(args.title ?? ""),
          description: typeof args.description === "string" ? args.description : "",
          priority: typeof args.priority === "string" ? args.priority : "none",
        });
      } else if (name === "kumepo_capture_idea") {
        data = await client.captureIdea(wsId, String(args.text ?? ""));
      } else {
        reply(req.id, undefined, { code: -32601, message: `Unknown tool: ${name}` });
        return;
      }
      reply(req.id, { content: [{ type: "text", text: JSON.stringify(data, null, 2) }] });
    } catch (err) {
      reply(req.id, undefined, {
        code: -32000,
        message: err instanceof Error ? err.message : "Tool call failed",
      });
    }
  }
});
