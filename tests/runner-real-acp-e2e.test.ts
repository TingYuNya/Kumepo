import { execFileSync } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { createWorkerApp } from "../cloud/worker/src/app.js";
import type { WorkerEnv } from "../cloud/worker/src/env.js";
import { assertPathWithinAllowedRoot } from "../runner/src/policy/security.js";
import { RunnerStorage } from "../runner/src/storage/db.js";
import { KumepoRunnerEngine } from "../runner/src/transport/runner-engine.js";
import { createTestD1Database } from "./helpers/sqlite-d1.js";

/**
 * FULL CLOSED-LOOP REAL E2E TEST (Section 23 & Delivery Goal):
 * Mobile/Client -> Cloudflare Worker + Real SQLite D1 -> Atomic Runner Lease ->
 * Real ACP JSON-RPC 2.0 Stdio Subprocess -> Real Human Approval -> Isolated Git Worktree ->
 * Real Unified Git Diff -> Batched Events synced back to Cloud -> Main User Working Tree Untouched!
 */

describe("Kumepo Runner + Real ACP Stdio Agent + Isolated Git Worktree E2E", () => {
  let closeDb: () => void;
  let env: WorkerEnv;
  let app: ReturnType<typeof createWorkerApp>;
  let tmpDir: string;
  let repoDir: string;
  let runnerHomeA: string;
  let runnerHomeB: string;

  beforeEach(() => {
    const testDb = createTestD1Database();
    closeDb = testDb.close;
    env = {
      DB: testDb.db,
      KUMEPO_APP_NAME: "Kumepo",
      KUMEPO_PUBLIC_URL: "https://kumepo.local.test",
      KUMEPO_FREE_MODE: "true",
      KUMEPO_MASTER_KEY: crypto.randomBytes(32).toString("base64"),
      KUMEPO_SESSION_SECRET: crypto.randomBytes(32).toString("base64"),
      KUMEPO_BOOTSTRAP_TOKEN: "runner_e2e_bootstrap_token_123456",
    };
    app = createWorkerApp();

    tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "kumepo-e2e-"));
    repoDir = path.join(tmpDir, "demo-repo");
    runnerHomeA = path.join(tmpDir, "runner-a");
    runnerHomeB = path.join(tmpDir, "runner-b");
    fs.mkdirSync(repoDir, { recursive: true });

    // Initialize a real temporary Git repository with an initial commit AND an uncommitted user edit!
    execFileSync("git", ["init", "-b", "main"], { cwd: repoDir });
    execFileSync("git", ["config", "user.email", "test@kumepo.local"], { cwd: repoDir });
    execFileSync("git", ["config", "user.name", "Kumepo Test"], { cwd: repoDir });
    fs.writeFileSync(path.join(repoDir, "README.md"), "# Demo Repo\n", "utf8");
    execFileSync("git", ["add", "README.md"], { cwd: repoDir });
    execFileSync("git", ["commit", "-m", "Initial commit"], { cwd: repoDir });
    // Uncommitted local change in user's main working tree MUST remain completely untouched!
    fs.writeFileSync(path.join(repoDir, "LOCAL_WIP.txt"), "user uncommitted edits\n", "utf8");
  });

  afterEach(() => {
    closeDb();
    try {
      fs.rmSync(tmpDir, { recursive: true, force: true });
    } catch {
      // ignore Windows transient handle locks on temp dirs
    }
  });

  function createWorkerFetch(): typeof fetch {
    return async (input, init) => {
      const req = input instanceof Request ? input : new Request(String(input), init);
      return app.fetch(req, env);
    };
  }

  it("blocks path traversal escapes outside authorized project root", () => {
    expect(() => assertPathWithinAllowedRoot(repoDir, "../outside.txt")).toThrow("PATH_TRAVERSAL_BLOCKED");
    const safePath = assertPathWithinAllowedRoot(repoDir, "README.md");
    expect(safePath.toLowerCase()).toContain("readme.md");
  });

  it("executes real ACP JSON-RPC 2.0 agent with atomic leases, approval gate, and real unified Git diff", async () => {
    const workerFetch = createWorkerFetch();

    // 1. Setup Owner & Project
    const claimRes = await workerFetch("https://kumepo.local.test/api/v1/setup/claim", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ bootstrap_token: env.KUMEPO_BOOTSTRAP_TOKEN, display_name: "Dev Owner" }),
    });
    const claim = (await claimRes.json()) as { access_token: string; workspace: { id: string } };
    const token = claim.access_token;
    const wsId = claim.workspace.id;

    const projRes = await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/projects`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
      body: JSON.stringify({ name: "Temp Test Repo" }),
    });
    const project = (await projRes.json()) as { id: string };

    // 2. Pair Runner A (and verify pairing code replay is rejected!)
    const pairA = (await (
      await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/devices/pair`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify({ device_name: "Runner-A" }),
      })
    ).json()) as { pairing_code: string };

    const storageA = new RunnerStorage(runnerHomeA);
    const runnerA = new KumepoRunnerEngine({
      storage: storageA,
      enableTestAcpAdapter: true,
      fetchImpl: workerFetch,
    });
    const idA = await runnerA.pair({
      backendUrl: "https://kumepo.local.test",
      pairingCode: pairA.pairing_code,
      deviceName: "Runner-A",
    });
    expect(idA.runner_id).toMatch(/^runr_/);

    // Replaying the same pairing code MUST fail!
    const storageB = new RunnerStorage(runnerHomeB);
    const runnerB = new KumepoRunnerEngine({
      storage: storageB,
      enableTestAcpAdapter: true,
      fetchImpl: workerFetch,
    });
    await expect(
      runnerB.pair({ backendUrl: "https://kumepo.local.test", pairingCode: pairA.pairing_code }),
    ).rejects.toThrow(/Pairing|invalid|already/i);

    // Pair Runner B cleanly with a fresh code to test atomic lease race!
    const pairB = (await (
      await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/devices/pair`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify({ device_name: "Runner-B" }),
      })
    ).json()) as { pairing_code: string };
    const idB = await runnerB.pair({
      backendUrl: "https://kumepo.local.test",
      pairingCode: pairB.pairing_code,
      deviceName: "Runner-B",
    });

    // Authorize project locally on both Runners & sync capabilities
    for (const st of [storageA, storageB]) {
      st.upsertProject({
        local_project_ref: "demo-repo",
        project_id: project.id,
        root_path: repoDir,
        display_label: "demo-repo",
        allow_write: true,
        allow_test: true,
        allow_pr: false,
        added_at: new Date().toISOString(),
      });
    }
    await runnerA.syncCapabilities();
    await runnerB.syncCapabilities();

    // 3. Dispatch a task targeting the real `acp_test` JSON-RPC 2.0 stdio agent
    const runRes = await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/runs`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
      body: JSON.stringify({
        project_id: project.id,
        adapter_id: "acp_test",
        prompt: "Create KUMEPO_TEST_OUTPUT.md after asking approval",
        intensity: "develop",
      }),
    });
    expect(runRes.status).toBe(201);
    const runData = (await runRes.json()) as { id: string };

    // 4. Test atomic lease race: Runner A runs & claims first; Runner B trying to claim same run MUST get 409!
    const runPromise = runnerA.executeSingleRun(runData.id, {
      pollApprovalIntervalMs: 50,
    });

    // Wait briefly until Runner A creates the real pending approval in D1
    let approvalId: string | null = null;
    for (let i = 0; i < 40; i++) {
      const aprList = (await (
        await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/approvals?status=pending`, {
          headers: { Authorization: `Bearer ${token}` },
        })
      ).json()) as { approvals: Array<{ id: string; tool_name: string }> };
      if (aprList.approvals.length > 0) {
        approvalId = aprList.approvals[0]!.id;
        break;
      }
      await new Promise((r) => setTimeout(r, 75));
    }
    expect(approvalId).toBeTruthy();

    // Verify Runner B CANNOT steal or double-lease the run!
    const doubleClaim = await workerFetch(`https://kumepo.local.test/api/v1/runs/${runData.id}/claim`, {
      method: "POST",
      headers: { "X-Kumepo-Runner-Token": idB.runner_token },
    });
    expect(doubleClaim.status).toBe(409);

    // 5. Human approves via Mobile/Web API (and verify replay fails with 409!)
    const decideRes = await workerFetch(
      `https://kumepo.local.test/api/v1/workspaces/${wsId}/approvals/${approvalId}/decide`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify({ decision: "approve_once" }),
      },
    );
    expect(decideRes.status).toBe(200);

    const replayDecide = await workerFetch(
      `https://kumepo.local.test/api/v1/workspaces/${wsId}/approvals/${approvalId}/decide`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify({ decision: "deny" }),
      },
    );
    expect(replayDecide.status).toBe(409);

    // 6. Wait for Runner A to complete the real ACP turn & extract real Git diff!
    const result = await runPromise;
    expect(result.status).toBe("succeeded");
    expect(result.changed_files).toContain("KUMEPO_TEST_OUTPUT.md");
    expect(result.diff_unified).toContain("+Prompt: Create KUMEPO_TEST_OUTPUT.md");

    // 7. Verify Mobile/Web can read persisted streaming events & unified diff from D1
    const eventsRes = (await (
      await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/runs/${runData.id}/events`, {
        headers: { Authorization: `Bearer ${token}` },
      })
    ).json()) as { run: { status: string; diff_summary: string }; events: Array<{ kind: string }> };

    expect(eventsRes.run.status).toBe("succeeded");
    expect(eventsRes.run.diff_summary).toContain("KUMEPO_TEST_OUTPUT.md");
    expect(eventsRes.events.some((e) => e.kind === "thought")).toBe(true);
    expect(eventsRes.events.some((e) => e.kind === "approval_requested")).toBe(true);
    expect(eventsRes.events.some((e) => e.kind === "diff")).toBe(true);

    // 8. Verify user's main working tree & uncommitted edits were NEVER touched!
    expect(fs.existsSync(path.join(repoDir, "KUMEPO_TEST_OUTPUT.md"))).toBe(false);
    expect(fs.readFileSync(path.join(repoDir, "LOCAL_WIP.txt"), "utf8")).toBe("user uncommitted edits\n");

    // 9. Second run where human DENIES approval -> ZERO files modified!
    const run2Res = (await (
      await workerFetch(`https://kumepo.local.test/api/v1/workspaces/${wsId}/runs`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify({
          project_id: project.id,
          adapter_id: "acp_test",
          prompt: "Attempt write that user will deny",
          intensity: "develop",
        }),
      })
    ).json()) as { id: string };

    const deniedResult = await runnerA.executeSingleRun(run2Res.id, {
      autoApproveForTest: "deny",
    });
    expect(deniedResult.changed_files).toHaveLength(0);
    expect(deniedResult.diff_unified).toBe("");

    storageA.close();
    storageB.close();
  });
});
