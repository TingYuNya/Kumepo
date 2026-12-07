import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";

/**
 * Kumepo Runner Local SQLite Storage (Section 12.1 & 12.5)
 *
 * Uses Node 22 built-in SQLite (`node:sqlite`) with zero native addon compilation headaches.
 * Persists:
 * - Paired instance config & Ed25519 device identity
 * - Local allowlisted project directories (never trusts arbitrary cloud shell paths)
 * - Active run recovery journal & complete local execution logs
 */

export interface RunnerIdentityRecord {
  backend_url: string;
  workspace_id: string;
  runner_id: string;
  runner_token: string;
  device_name: string;
  device_fingerprint: string;
  public_key_spki_b64: string;
  private_key_pkcs8_b64: string;
  paired_at: string;
}

export interface LocalProjectRecord {
  local_project_ref: string;
  project_id: string;
  root_path: string;
  display_label: string;
  allow_write: boolean;
  allow_test: boolean;
  allow_pr: boolean;
  added_at: string;
}

export interface LocalRunJournal {
  run_id: string;
  session_id: string;
  project_ref: string;
  worktree_path: string | null;
  branch_name: string | null;
  pid: number | null;
  lease_epoch: number;
  status: string;
  started_at: string;
  updated_at: string;
}

export interface RunnerRuntimeSnapshot {
  pid: number;
  running: boolean;
  ws_connected: boolean;
  runner_id: string | null;
  backend_url: string | null;
  started_at: string;
  last_heartbeat_at: string;
  active_runs: string[];
  detected_agents: Array<{ adapter_id: string; name: string; version: string | null; installed: boolean }>;
  last_error: string | null;
}

export function isProcessAlive(pid: number): boolean {
  if (!Number.isInteger(pid) || pid <= 0) return false;
  try {
    process.kill(pid, 0);
    return true;
  } catch (err) {
    // EPERM means the process exists under another privilege level
    return (err as NodeJS.ErrnoException)?.code === "EPERM";
  }
}

export function getDefaultRunnerDataDir(): string {
  return process.env.KUMEPO_RUNNER_HOME || path.join(os.homedir(), ".kumepo");
}

export class RunnerStorage {
  readonly dataDir: string;
  readonly dbPath: string;
  readonly pidFilePath: string;
  readonly runtimeFilePath: string;
  private db: DatabaseSync;

  constructor(dataDir = getDefaultRunnerDataDir()) {
    this.dataDir = dataDir;
    fs.mkdirSync(dataDir, { recursive: true, mode: 0o700 });
    this.dbPath = path.join(dataDir, "runner.sqlite");
    this.pidFilePath = path.join(dataDir, "runner.pid");
    this.runtimeFilePath = path.join(dataDir, "runtime.json");
    this.db = new DatabaseSync(this.dbPath);
    try {
      fs.chmodSync(this.dbPath, 0o600);
    } catch {
      // Windows NTFS ACLs apply instead of POSIX mode bits
    }
    this.migrate();
  }

  private migrate(): void {
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS runner_config (
        key TEXT PRIMARY KEY,
        value_json TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );

      CREATE TABLE IF NOT EXISTS local_projects (
        local_project_ref TEXT PRIMARY KEY,
        project_id TEXT NOT NULL,
        root_path TEXT NOT NULL,
        display_label TEXT NOT NULL,
        allow_write INTEGER NOT NULL DEFAULT 1,
        allow_test INTEGER NOT NULL DEFAULT 1,
        allow_pr INTEGER NOT NULL DEFAULT 0,
        added_at TEXT NOT NULL
      );

      CREATE TABLE IF NOT EXISTS run_journal (
        run_id TEXT PRIMARY KEY,
        session_id TEXT NOT NULL,
        project_ref TEXT NOT NULL,
        worktree_path TEXT,
        branch_name TEXT,
        pid INTEGER,
        lease_epoch INTEGER NOT NULL,
        status TEXT NOT NULL,
        started_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      );

      CREATE TABLE IF NOT EXISTS local_run_logs (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        run_id TEXT NOT NULL,
        sequence INTEGER NOT NULL,
        event_json TEXT NOT NULL,
        created_at TEXT NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_local_run_logs ON local_run_logs(run_id, sequence);
    `);
  }

  saveIdentity(identity: RunnerIdentityRecord): void {
    const stmt = this.db.prepare(
      `INSERT INTO runner_config (key, value_json, updated_at) VALUES ('identity', ?, ?)
       ON CONFLICT(key) DO UPDATE SET value_json=excluded.value_json, updated_at=excluded.updated_at`,
    );
    stmt.run(JSON.stringify(identity), new Date().toISOString());
  }

  getIdentity(): RunnerIdentityRecord | null {
    const row = this.db
      .prepare(`SELECT value_json FROM runner_config WHERE key = 'identity'`)
      .get() as { value_json: string } | undefined;
    return row ? (JSON.parse(row.value_json) as RunnerIdentityRecord) : null;
  }

  clearIdentity(): void {
    this.db.prepare(`DELETE FROM runner_config WHERE key = 'identity'`).run();
  }

  upsertProject(proj: LocalProjectRecord): void {
    this.db
      .prepare(
        `INSERT INTO local_projects (local_project_ref, project_id, root_path, display_label, allow_write, allow_test, allow_pr, added_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(local_project_ref) DO UPDATE SET
           project_id=excluded.project_id,
           root_path=excluded.root_path,
           display_label=excluded.display_label,
           allow_write=excluded.allow_write,
           allow_test=excluded.allow_test,
           allow_pr=excluded.allow_pr`,
      )
      .run(
        proj.local_project_ref,
        proj.project_id,
        proj.root_path,
        proj.display_label,
        proj.allow_write ? 1 : 0,
        proj.allow_test ? 1 : 0,
        proj.allow_pr ? 1 : 0,
        proj.added_at,
      );
  }

  listProjects(): LocalProjectRecord[] {
    const rows = this.db.prepare(`SELECT * FROM local_projects ORDER BY added_at ASC`).all() as Array<
      Record<string, unknown>
    >;
    return rows.map((r) => ({
      local_project_ref: String(r.local_project_ref),
      project_id: String(r.project_id),
      root_path: String(r.root_path),
      display_label: String(r.display_label),
      allow_write: Boolean(r.allow_write),
      allow_test: Boolean(r.allow_test),
      allow_pr: Boolean(r.allow_pr),
      added_at: String(r.added_at),
    }));
  }

  getProjectByRef(ref: string): LocalProjectRecord | null {
    return this.listProjects().find((p) => p.local_project_ref === ref) ?? null;
  }

  getProjectById(projectId: string): LocalProjectRecord | null {
    return this.listProjects().find((p) => p.project_id === projectId) ?? null;
  }

  removeProject(ref: string): boolean {
    const res = this.db.prepare(`DELETE FROM local_projects WHERE local_project_ref = ?`).run(ref);
    return Number(res.changes) > 0;
  }

  upsertRunJournal(entry: LocalRunJournal): void {
    this.db
      .prepare(
        `INSERT INTO run_journal (run_id, session_id, project_ref, worktree_path, branch_name, pid, lease_epoch, status, started_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(run_id) DO UPDATE SET
           worktree_path=excluded.worktree_path,
           branch_name=excluded.branch_name,
           pid=excluded.pid,
           status=excluded.status,
           updated_at=excluded.updated_at`,
      )
      .run(
        entry.run_id,
        entry.session_id,
        entry.project_ref,
        entry.worktree_path,
        entry.branch_name,
        entry.pid,
        entry.lease_epoch,
        entry.status,
        entry.started_at,
        entry.updated_at,
      );
  }

  findInterruptedRuns(): LocalRunJournal[] {
    const rows = this.db
      .prepare(`SELECT * FROM run_journal WHERE status IN ('leased', 'starting', 'running', 'waiting_approval')`)
      .all() as Array<Record<string, unknown>>;
    return rows.map((r) => ({
      run_id: String(r.run_id),
      session_id: String(r.session_id),
      project_ref: String(r.project_ref),
      worktree_path: r.worktree_path ? String(r.worktree_path) : null,
      branch_name: r.branch_name ? String(r.branch_name) : null,
      pid: r.pid !== null ? Number(r.pid) : null,
      lease_epoch: Number(r.lease_epoch),
      status: String(r.status),
      started_at: String(r.started_at),
      updated_at: String(r.updated_at),
    }));
  }

  appendLocalLog(runId: string, sequence: number, event: unknown): void {
    this.db
      .prepare(
        `INSERT INTO local_run_logs (run_id, sequence, event_json, created_at) VALUES (?, ?, ?, ?)`,
      )
      .run(runId, sequence, JSON.stringify(event), new Date().toISOString());
  }

  getLocalLogs(runId: string): unknown[] {
    const rows = this.db
      .prepare(`SELECT event_json FROM local_run_logs WHERE run_id = ? ORDER BY sequence ASC`)
      .all(runId) as Array<{ event_json: string }>;
    return rows.map((r) => JSON.parse(r.event_json));
  }

  listRecentRuns(limit = 20): LocalRunJournal[] {
    const rows = this.db
      .prepare(`SELECT * FROM run_journal ORDER BY updated_at DESC LIMIT ?`)
      .all(limit) as Array<Record<string, unknown>>;
    return rows.map((r) => ({
      run_id: String(r.run_id),
      session_id: String(r.session_id),
      project_ref: String(r.project_ref),
      worktree_path: r.worktree_path ? String(r.worktree_path) : null,
      branch_name: r.branch_name ? String(r.branch_name) : null,
      pid: r.pid !== null ? Number(r.pid) : null,
      lease_epoch: Number(r.lease_epoch),
      status: String(r.status),
      started_at: String(r.started_at),
      updated_at: String(r.updated_at),
    }));
  }

  writePidFile(pid = process.pid): void {
    fs.writeFileSync(this.pidFilePath, `${pid}\n`, { encoding: "utf8", mode: 0o600 });
  }

  readRunningPid(): number | null {
    if (!fs.existsSync(this.pidFilePath)) return null;
    const raw = fs.readFileSync(this.pidFilePath, "utf8").trim();
    const pid = Number.parseInt(raw, 10);
    if (!Number.isInteger(pid) || pid <= 0) return null;
    if (!isProcessAlive(pid)) {
      this.clearPidFile();
      return null;
    }
    return pid;
  }

  clearPidFile(): void {
    try {
      if (fs.existsSync(this.pidFilePath)) fs.unlinkSync(this.pidFilePath);
    } catch {
      // ignore cleanup race
    }
  }

  writeRuntimeSnapshot(snapshot: RunnerRuntimeSnapshot): void {
    const tmp = `${this.runtimeFilePath}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(snapshot, null, 2), { encoding: "utf8", mode: 0o600 });
    fs.renameSync(tmp, this.runtimeFilePath);
  }

  readRuntimeSnapshot(): RunnerRuntimeSnapshot | null {
    if (!fs.existsSync(this.runtimeFilePath)) return null;
    try {
      const parsed = JSON.parse(fs.readFileSync(this.runtimeFilePath, "utf8")) as RunnerRuntimeSnapshot;
      const alive = isProcessAlive(parsed.pid);
      return {
        ...parsed,
        running: Boolean(parsed.running && alive),
        ws_connected: Boolean(parsed.ws_connected && alive),
      };
    } catch {
      return null;
    }
  }

  close(): void {
    this.db.close();
  }
}
