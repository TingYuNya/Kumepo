/**
 * Zero-dependency Tauri v2 IPC bridge for Kumepo Desktop Companion.
 * Automatically detects `window.__TAURI_INTERNALS__`; returns graceful `false` in standard Web browsers.
 */

interface TauriInternals {
  invoke<T = unknown>(cmd: string, args?: Record<string, unknown>): Promise<T>;
}

declare global {
  interface Window {
    __TAURI_INTERNALS__?: TauriInternals;
  }
}

export interface DesktopInfo {
  platform: string;
  arch: string;
  runner_command: string;
  managed_pid: number | null;
}

export interface LocalRunnerStatus {
  paired: boolean;
  daemon_running: boolean;
  pid: number | null;
  ws_connected: boolean;
  started_at: string | null;
  last_heartbeat_at: string | null;
  active_runs: string[];
  last_error: string | null;
  runner_id: string | null;
  device_name: string | null;
  backend_url: string | null;
  device_fingerprint: string | null;
  authorized_projects: number;
  interrupted_runs: number;
  autostart_installed: boolean;
  db_path: string;
}

export interface LocalRunnerDoctor {
  node_version: string;
  platform: string;
  paired: boolean;
  relay_reachable: boolean;
  installed_agents: Array<{ id: string; version: string | null }>;
  projects: Array<{
    ref: string;
    exists: boolean;
    git: { is_git: boolean; branch?: string | null; dirty?: boolean } | null;
  }>;
}

export interface LocalRunnerProject {
  local_project_ref: string;
  project_id: string;
  root_path: string;
  display_label: string;
  allow_write: boolean;
  allow_test: boolean;
  allow_pr: boolean;
  added_at: string;
}

export interface RunnerActionResult {
  ok: boolean;
  message: string;
  pid: number | null;
}

export function isDesktopApp(): boolean {
  return typeof window !== "undefined" && typeof window.__TAURI_INTERNALS__?.invoke === "function";
}

async function invokeDesktop<T>(cmd: string, args?: Record<string, unknown>): Promise<T> {
  if (!isDesktopApp()) {
    throw new Error("当前运行在浏览器中，请在 Kumepo 桌面客户端中使用本机控制功能。");
  }
  return window.__TAURI_INTERNALS__!.invoke<T>(cmd, args);
}

export const desktopRunner = {
  info: () => invokeDesktop<DesktopInfo>("kumepo_desktop_info"),
  status: async () => JSON.parse(await invokeDesktop<string>("kumepo_runner_status")) as LocalRunnerStatus,
  doctor: async () => JSON.parse(await invokeDesktop<string>("kumepo_runner_doctor")) as LocalRunnerDoctor,
  start: () => invokeDesktop<RunnerActionResult>("kumepo_runner_start"),
  stop: () => invokeDesktop<RunnerActionResult>("kumepo_runner_stop"),
  pair: async (params: { url: string; code: string; deviceName?: string; shared?: boolean }) =>
    JSON.parse(
      await invokeDesktop<string>("kumepo_runner_pair", {
        url: params.url,
        code: params.code,
        deviceName: params.deviceName ?? null,
        shared: params.shared ?? false,
      }),
    ) as { paired: boolean; runner_id: string; workspace_id: string },
  listProjects: async () =>
    (JSON.parse(await invokeDesktop<string>("kumepo_runner_projects_list")) as { projects: LocalRunnerProject[] }).projects,
  addProject: async (params: { projectId: string; dirPath: string; aliasRef?: string; readOnly?: boolean }) =>
    JSON.parse(
      await invokeDesktop<string>("kumepo_runner_project_add", {
        projectId: params.projectId,
        dirPath: params.dirPath,
        aliasRef: params.aliasRef ?? null,
        readOnly: params.readOnly ?? false,
      }),
    ),
  removeProject: async (aliasRef: string) =>
    JSON.parse(await invokeDesktop<string>("kumepo_runner_project_remove", { aliasRef })),
  service: async (action: "status" | "install" | "uninstall", dryRun = false) =>
    JSON.parse(await invokeDesktop<string>("kumepo_runner_service", { action, dryRun })) as {
      installed?: boolean;
      removed?: boolean;
      target_path: string;
    },
  logs: () => invokeDesktop<string[]>("kumepo_runner_logs"),
};
