#!/usr/bin/env node
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { AdapterRegistry } from "./adapters/registry.js";
import { getAutostartStatus, installAutostartService, uninstallAutostartService } from "./service/autostart.js";
import { isProcessAlive, RunnerStorage } from "./storage/db.js";
import { KumepoRunnerEngine } from "./transport/runner-engine.js";
import { cleanupWorktree, extractUnifiedDiff, inspectRepository, prepareIsolatedWorktree } from "./worktree/git.js";

/**
 * Kumepo Runner CLI (`kumepo`) (Section 12.1)
 *
 * Commands:
 * - kumepo pair --url <backend_url> --code <pairing_code> [--name <device_name>] [--shared]
 * - kumepo start [--enable-test-agent]
 * - kumepo status
 * - kumepo doctor
 * - kumepo projects add --project-id <id> --path <dir> [--ref <alias>] [--read-only]
 * - kumepo projects list
 * - kumepo projects remove --ref <alias>
 * - kumepo agents
 * - kumepo revoke
 * - kumepo stop
 * - kumepo update
 */

function parseFlags(args: string[]): Record<string, string | boolean> {
  const out: Record<string, string | boolean> = {};
  for (let i = 0; i < args.length; i++) {
    const a = args[i]!;
    if (a.startsWith("--")) {
      const key = a.slice(2);
      const next = args[i + 1];
      if (next && !next.startsWith("--")) {
        out[key] = next;
        i++;
      } else {
        out[key] = true;
      }
    }
  }
  return out;
}

async function main() {
  const [cmd, sub, ...rest] = process.argv.slice(2);
  const flags = parseFlags(sub?.startsWith("--") ? [sub, ...rest] : rest);
  const storage = new RunnerStorage();

  try {
    if (!cmd || cmd === "help" || cmd === "--help" || cmd === "-h") {
      console.log(`Kumepo Runner CLI (kumepo v0.1.0)
Little ideas, big adventures.

Usage:
  kumepo pair --url <BACKEND_URL> --code <PAIR_CODE> [--name <NAME>] [--shared]
  kumepo start [--enable-test-agent]
  kumepo status
  kumepo doctor
  kumepo projects add --project-id <PROJECT_ID> --path <DIR> [--ref <ALIAS>] [--read-only]
  kumepo projects list
  kumepo projects remove --ref <ALIAS>
  kumepo agents [--enable-test-agent]
  kumepo logs [--run <RUN_ID>] [--tail <N>]
  kumepo service <status|install|uninstall> [--dry-run]
  kumepo test-run
  kumepo revoke
  kumepo stop
  kumepo update
`);
      return;
    }

    if (cmd === "agents") {
      const reg = new AdapterRegistry({ enableTestAcpAdapter: Boolean(flags["enable-test-agent"]) });
      const detected = await reg.detectAll();
      console.log(JSON.stringify({ agents: detected }, null, 2));
      return;
    }

    if (cmd === "test-run") {
      // Safe, harmless real ACP stdio + Git Worktree self-test inside a temporary repo (never touches production repos!)
      const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), "kumepo-self-test-"));
      try {
        execFileSync("git", ["init", "-b", "main"], { cwd: tmpRoot, stdio: "ignore" });
        execFileSync("git", ["config", "user.email", "test@kumepo.local"], { cwd: tmpRoot, stdio: "ignore" });
        execFileSync("git", ["config", "user.name", "Kumepo Self Test"], { cwd: tmpRoot, stdio: "ignore" });
        fs.writeFileSync(path.join(tmpRoot, "README.md"), "# Temporary Kumepo Test Repo\n", "utf8");
        execFileSync("git", ["add", "README.md"], { cwd: tmpRoot, stdio: "ignore" });
        execFileSync("git", ["commit", "-m", "init"], { cwd: tmpRoot, stdio: "ignore" });

        const wt = prepareIsolatedWorktree(tmpRoot, `selftest_${Date.now()}`);
        const reg = new AdapterRegistry({ enableTestAcpAdapter: true });
        const adapter = reg.get("acp_test")!;
        let approvalsRequested = 0;
        const handle = await adapter.createSession({
          run_id: "self_test",
          session_id: "self_test_sess",
          working_dir: wt.working_dir,
          allowed_root: wt.working_dir,
          onApprovalRequest: async () => {
            approvalsRequested += 1;
            return "approve_once";
          },
        });
        const events = [];
        for await (const ev of adapter.sendTurn(handle, { prompt: "Verify harmless ACP self-test" })) {
          events.push(ev);
        }
        await adapter.close(handle);
        const diff = extractUnifiedDiff(wt.working_dir);
        cleanupWorktree(tmpRoot, wt.working_dir);
        console.log(
          JSON.stringify(
            {
              ok: diff.changed_files.includes("KUMEPO_TEST_OUTPUT.md"),
              adapter: "acp_test [TEST]",
              approvals_requested: approvalsRequested,
              events_received: events.length,
              changed_files: diff.changed_files,
              main_tree_untouched: !fs.existsSync(path.join(tmpRoot, "KUMEPO_TEST_OUTPUT.md")),
            },
            null,
            2,
          ),
        );
      } finally {
        fs.rmSync(tmpRoot, { recursive: true, force: true });
      }
      return;
    }

    if (cmd === "pair") {
      const url = String(flags.url ?? "");
      const code = String(flags.code ?? "");
      if (!url || !code) {
        console.error("Usage: kumepo pair --url <BACKEND_URL> --code <PAIR_CODE>");
        process.exit(1);
      }
      const engine = new KumepoRunnerEngine({ storage });
      const id = await engine.pair({
        backendUrl: url,
        pairingCode: code,
        deviceName: typeof flags.name === "string" ? flags.name : undefined,
        shared: Boolean(flags.shared),
      });
      console.log(
        JSON.stringify(
          {
            paired: true,
            runner_id: id.runner_id,
            workspace_id: id.workspace_id,
            backend_url: id.backend_url,
            device_fingerprint: id.device_fingerprint,
          },
          null,
          2,
        ),
      );
      return;
    }

    if (cmd === "projects") {
      if (sub === "add") {
        const projectId = String(flags["project-id"] ?? "");
        const dirPath = String(flags.path ?? "");
        if (!projectId || !dirPath) {
          console.error("Usage: kumepo projects add --project-id <ID> --path <DIR> [--ref <ALIAS>]");
          process.exit(1);
        }
        const canonical = fs.realpathSync(path.resolve(dirPath));
        const ref = typeof flags.ref === "string" ? flags.ref : path.basename(canonical);
        const repoInfo = inspectRepository(canonical);
        storage.upsertProject({
          local_project_ref: ref,
          project_id: projectId,
          root_path: canonical,
          display_label: path.basename(canonical),
          allow_write: !flags["read-only"],
          allow_test: true,
          allow_pr: Boolean(flags["allow-pr"]),
          added_at: new Date().toISOString(),
        });
        console.log(JSON.stringify({ added: true, local_project_ref: ref, root_path: canonical, git: repoInfo }, null, 2));
        return;
      }
      if (sub === "remove") {
        const ref = String(flags.ref ?? "");
        const ok = storage.removeProject(ref);
        console.log(JSON.stringify({ removed: ok, local_project_ref: ref }));
        return;
      }
      console.log(JSON.stringify({ projects: storage.listProjects() }, null, 2));
      return;
    }

    if (cmd === "status") {
      const id = storage.getIdentity();
      const runningPid = storage.readRunningPid();
      const rt = storage.readRuntimeSnapshot();
      const autostart = getAutostartStatus(storage.dataDir);
      const recentRuns = storage.listRecentRuns(8);
      console.log(
        JSON.stringify(
          {
            paired: Boolean(id),
            daemon_running: Boolean(runningPid),
            pid: runningPid,
            ws_connected: Boolean(runningPid && rt?.ws_connected),
            started_at: runningPid ? rt?.started_at ?? null : null,
            last_heartbeat_at: rt?.last_heartbeat_at ?? null,
            active_runs: runningPid ? rt?.active_runs ?? [] : [],
            last_error: rt?.last_error ?? null,
            runner_id: id?.runner_id ?? null,
            device_name: id?.device_name ?? null,
            backend_url: id?.backend_url ?? null,
            device_fingerprint: id?.device_fingerprint ?? null,
            authorized_projects: storage.listProjects().length,
            interrupted_runs: storage.findInterruptedRuns().length,
            recent_runs: recentRuns,
            autostart_installed: autostart.installed,
            db_path: storage.dbPath,
          },
          null,
          2,
        ),
      );
      return;
    }

    if (cmd === "logs") {
      const runId = typeof flags.run === "string" ? flags.run : storage.listRecentRuns(1)[0]?.run_id;
      const tail = typeof flags.tail === "string" ? Math.max(1, Number.parseInt(flags.tail, 10) || 40) : 40;
      if (!runId) {
        console.log(JSON.stringify({ run_id: null, events: [] }, null, 2));
        return;
      }
      const events = storage.getLocalLogs(runId);
      console.log(JSON.stringify({ run_id: runId, total: events.length, events: events.slice(-tail) }, null, 2));
      return;
    }

    if (cmd === "service") {
      const dryRun = Boolean(flags["dry-run"]);
      if (sub === "install") {
        console.log(JSON.stringify(installAutostartService({ dryRun, dataDir: storage.dataDir }), null, 2));
        return;
      }
      if (sub === "uninstall") {
        console.log(JSON.stringify(uninstallAutostartService({ dryRun, dataDir: storage.dataDir }), null, 2));
        return;
      }
      console.log(JSON.stringify(getAutostartStatus(storage.dataDir), null, 2));
      return;
    }

    if (cmd === "doctor") {
      const id = storage.getIdentity();
      const reg = new AdapterRegistry();
      const agents = await reg.detectAll();
      let relayReachable = false;
      if (id) {
        try {
          const r = await fetch(`${id.backend_url}/health`);
          relayReachable = r.ok;
        } catch {
          relayReachable = false;
        }
      }
      const projects = storage.listProjects().map((p) => ({
        ref: p.local_project_ref,
        exists: fs.existsSync(p.root_path),
        git: fs.existsSync(p.root_path) ? inspectRepository(p.root_path) : null,
      }));
      console.log(
        JSON.stringify(
          {
            node_version: process.version,
            platform: `${process.platform}-${process.arch}`,
            paired: Boolean(id),
            relay_reachable: relayReachable,
            installed_agents: agents.filter((a) => a.installed).map((a) => ({ id: a.adapter_id, version: a.version })),
            projects,
          },
          null,
          2,
        ),
      );
      return;
    }

    if (cmd === "start") {
      const engine = new KumepoRunnerEngine({
        storage,
        enableTestAcpAdapter: Boolean(flags["enable-test-agent"]),
      });
      process.on("SIGINT", () => engine.stopDaemon());
      process.on("SIGTERM", () => engine.stopDaemon());
      await engine.startDaemon();
      return;
    }

    if (cmd === "revoke") {
      storage.clearIdentity();
      console.log("Local Kumepo Runner credentials cleared. Also revoke device in Kumepo Workspace Settings if remote token should be invalidated immediately.");
      return;
    }

    if (cmd === "stop") {
      const pid = storage.readRunningPid();
      if (!pid) {
        console.log(JSON.stringify({ stopped: false, reason: "No running Kumepo Runner daemon found." }, null, 2));
        return;
      }
      try {
        process.kill(pid, "SIGTERM");
      } catch {
        // Fallback if signal fails on Windows
      }
      const deadline = Date.now() + 4000;
      while (Date.now() < deadline && isProcessAlive(pid)) {
        await new Promise((r) => setTimeout(r, 150));
      }
      if (isProcessAlive(pid)) {
        try {
          process.kill(pid, "SIGKILL");
        } catch {
          // ignore
        }
      }
      storage.clearPidFile();
      console.log(JSON.stringify({ stopped: !isProcessAlive(pid), pid }, null, 2));
      return;
    }

    if (cmd === "update") {
      console.log("Run `git pull && npm install && npm run build:runner` in your Kumepo repository checkout, then restart `kumepo start`.");
      return;
    }

    console.error(`Unknown command: ${cmd}`);
    process.exit(1);
  } finally {
    storage.close();
  }
}

main().catch((err) => {
  console.error("[kumepo]", err instanceof Error ? err.message : err);
  process.exit(1);
});
