#!/usr/bin/env node
import readline from "node:readline";

/**
 * Kumepo Reference ACP (Agent Client Protocol) Test Agent Subprocess
 *
 * Explicitly labeled `is_test_adapter: true`.
 * Speaks REAL ACP JSON-RPC 2.0 over stdin/stdout so end-to-end integration tests exercise:
 * - Real process spawning & stdio JSON-RPC framing
 * - Real `initialize`, `session/new`, `session/prompt`, `session/cancel`, `session/close`
 * - Real `session/update` streaming (`agent_thought`, `plan`, `tool_call`, `agent_message`)
 * - Real reverse `session/request_permission` approval handshake
 * - Real `fs/write_text_file` inside an isolated Git worktree -> real unified Git Diff!
 */

let nextClientReqId = 1000;
const pendingClientCalls = new Map<number | string, (res: unknown) => void>();
let canceled = false;

function send(msg: Record<string, unknown>): void {
  process.stdout.write(`${JSON.stringify(msg)}\n`);
}

function sendReverseRpc(method: string, params: Record<string, unknown>): Promise<Record<string, unknown>> {
  const id = nextClientReqId++;
  return new Promise((resolve) => {
    pendingClientCalls.set(id, (res) => resolve((res ?? {}) as Record<string, unknown>));
    send({ jsonrpc: "2.0", id, method, params });
  });
}

const rl = readline.createInterface({ input: process.stdin });
rl.on("line", async (line) => {
  const trimmed = line.trim();
  if (!trimmed) return;
  const msg = JSON.parse(trimmed) as {
    id?: number | string;
    method?: string;
    params?: Record<string, unknown>;
    result?: unknown;
    error?: unknown;
  };

  if (msg.id !== undefined && !msg.method) {
    const resolver = pendingClientCalls.get(msg.id);
    if (resolver) {
      pendingClientCalls.delete(msg.id);
      resolver(msg.result ?? { error: msg.error });
    }
    return;
  }

  if (msg.method === "initialize") {
    send({
      jsonrpc: "2.0",
      id: msg.id,
      result: {
        protocolVersion: 1,
        agentInfo: { name: "Kumepo Test ACP Agent", version: "0.1.0-test" },
        agentCapabilities: { loadSession: true },
      },
    });
    return;
  }

  if (msg.method === "session/new") {
    send({
      jsonrpc: "2.0",
      id: msg.id,
      result: { sessionId: `acp_sess_${Date.now()}` },
    });
    return;
  }

  if (msg.method === "session/set_config_option") {
    send({ jsonrpc: "2.0", id: msg.id, result: { ok: true } });
    return;
  }

  if (msg.method === "session/cancel") {
    canceled = true;
    return;
  }

  if (msg.method === "session/close") {
    send({ jsonrpc: "2.0", id: msg.id, result: { closed: true } });
    process.exit(0);
  }

  if (msg.method === "session/prompt") {
    const sessionId = String(msg.params?.sessionId ?? "");
    const blocks = (msg.params?.prompt as Array<{ text?: string }>) ?? [];
    const promptText = blocks.map((b) => b.text ?? "").join("\n");

    send({
      jsonrpc: "2.0",
      method: "session/update",
      params: {
        sessionId,
        update: {
          sessionUpdate: "agent_thought",
          text: `[TEST_ACP] Analyzing authorized worktree for prompt: ${promptText.slice(0, 120)}`,
        },
      },
    });

    send({
      jsonrpc: "2.0",
      method: "session/update",
      params: {
        sessionId,
        update: {
          sessionUpdate: "plan",
          entries: [
            { content: "Request file write approval via ACP session/request_permission", status: "in_progress" },
            { content: "Write harmless verification note inside isolated Git worktree", status: "pending" },
          ],
        },
      },
    });

    const toolCallId = `tc_${Date.now()}`;
    send({
      jsonrpc: "2.0",
      method: "session/update",
      params: {
        sessionId,
        update: {
          sessionUpdate: "tool_call",
          toolCallId,
          title: "fs/write_text_file",
          rawInput: "KUMEPO_TEST_OUTPUT.md",
        },
      },
    });

    // Trigger REAL ACP reverse approval request before writing!
    const permRes = await sendReverseRpc("session/request_permission", {
      sessionId,
      toolCallId,
      toolName: "fs/write_text_file",
      commandOrScope: "Write KUMEPO_TEST_OUTPUT.md inside isolated Git worktree",
    });

    if (canceled) {
      send({ jsonrpc: "2.0", id: msg.id, result: { stopReason: "cancelled" } });
      return;
    }

    const outcome = (permRes.outcome as { outcome?: string } | undefined)?.outcome;
    if (outcome === "selected") {
      const writeRes = await sendReverseRpc("fs/write_text_file", {
        path: "KUMEPO_TEST_OUTPUT.md",
        content: `# Kumepo Real ACP Test Verification\n\nPrompt: ${promptText}\nTimestamp: ${new Date().toISOString()}\n`,
      });
      send({
        jsonrpc: "2.0",
        method: "session/update",
        params: {
          sessionId,
          update: {
            sessionUpdate: "tool_call_update",
            toolCallId,
            status: writeRes.error ? "failed" : "completed",
            output: JSON.stringify(writeRes),
          },
        },
      });
      send({
        jsonrpc: "2.0",
        method: "session/update",
        params: {
          sessionId,
          update: {
            sessionUpdate: "agent_message",
            text: "Approved and wrote KUMEPO_TEST_OUTPUT.md in isolated worktree.",
          },
        },
      });
    } else {
      send({
        jsonrpc: "2.0",
        method: "session/update",
        params: {
          sessionId,
          update: {
            sessionUpdate: "agent_message",
            text: "File write permission was denied by user; no files modified.",
          },
        },
      });
    }

    send({ jsonrpc: "2.0", id: msg.id, result: { stopReason: "end_turn" } });
  }
});
