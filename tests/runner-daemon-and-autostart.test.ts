import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { describe, expect, it } from "vitest";
import {
  AcpStdioAdapter,
  getAutostartStatus,
  installAutostartService,
  isProcessAlive,
  RunnerStorage,
  uninstallAutostartService,
} from "@kumepo/runner";

describe("Kumepo Runner Daemon Lifecycle, Autostart Service & ACP Resilience", () => {
  it("persists PID lock, runtime telemetry snapshot, recent runs, and clears stale PIDs", () => {
    const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "kumepo-runner-life-"));
    const storage = new RunnerStorage(tmpDir);
    try {
      expect(storage.readRunningPid()).toBeNull();
      storage.writePidFile(process.pid);
      expect(storage.readRunningPid()).toBe(process.pid);
      expect(isProcessAlive(process.pid)).toBe(true);

      storage.writeRuntimeSnapshot({
        pid: process.pid,
        running: true,
        ws_connected: true,
        runner_id: "runr_test_1",
        backend_url: "https://relay.example.com",
        started_at: new Date().toISOString(),
        last_heartbeat_at: new Date().toISOString(),
        active_runs: ["run_abc"],
        detected_agents: [{ adapter_id: "acp_test", name: "Test [TEST]", version: "1.0.0", installed: true }],
        last_error: null,
      });

      const rt = storage.readRuntimeSnapshot();
      expect(rt?.running).toBe(true);
      expect(rt?.ws_connected).toBe(true);
      expect(rt?.active_runs).toEqual(["run_abc"]);

      storage.upsertRunJournal({
        run_id: "run_recent_1",
        session_id: "ses_1",
        project_ref: "kumepo",
        worktree_path: null,
        branch_name: "kumepo/run_recent_1",
        pid: null,
        lease_epoch: 1,
        status: "succeeded",
        started_at: new Date().toISOString(),
        updated_at: new Date().toISOString(),
      });
      expect(storage.listRecentRuns(5)[0]?.run_id).toBe("run_recent_1");

      // Stale impossible PID is automatically cleared
      fs.writeFileSync(storage.pidFilePath, "99999999\n", "utf8");
      expect(storage.readRunningPid()).toBeNull();
      expect(fs.existsSync(storage.pidFilePath)).toBe(false);
    } finally {
      storage.close();
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  });

  it("generates platform-accurate user autostart configuration safely in dry-run mode", () => {
    const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "kumepo-autostart-"));
    try {
      const status = getAutostartStatus(tmpDir);
      expect(status.target_path.length).toBeGreaterThan(5);
      expect(status.preview_content.toLowerCase()).toContain("start");

      const dryInstall = installAutostartService({ dryRun: true, dataDir: tmpDir });
      expect(dryInstall.dry_run).toBe(true);
      expect(dryInstall.target_path).toBe(status.target_path);

      const dryUninstall = uninstallAutostartService({ dryRun: true, dataDir: tmpDir });
      expect(dryUninstall.dry_run).toBe(true);
    } finally {
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  });

  it("rejects cleanly when spawning a nonexistent ACP binary instead of throwing an uncaught error", async () => {
    const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "kumepo-acp-err-"));
    try {
      const adapter = new AcpStdioAdapter({
        adapterId: "broken_bin",
        displayName: "Missing Binary [TEST]",
        command: "definitely-not-a-real-kumepo-agent-binary-xyz",
        args: [],
        isTestAdapter: true,
      });

      await expect(
        adapter.createSession({
          run_id: "run_missing",
          session_id: "ses_missing",
          working_dir: tmpDir,
          allowed_root: tmpDir,
          onApprovalRequest: async () => "deny",
        }),
      ).rejects.toThrow(/Failed to spawn ACP agent|exited/i);
    } finally {
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  });
});
