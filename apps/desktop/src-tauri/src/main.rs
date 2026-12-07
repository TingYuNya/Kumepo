#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use serde::Serialize;
use std::collections::VecDeque;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;
use std::process::{Child, Command, Stdio};
use std::sync::{Arc, Mutex};
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{Manager, State, WindowEvent};

#[cfg(windows)]
use std::os::windows::process::CommandExt;

#[cfg(windows)]
const CREATE_NO_WINDOW: u32 = 0x08000000;

const MAX_LOG_LINES: usize = 250;

struct RunnerSupervisor {
    child: Option<Child>,
    logs: VecDeque<String>,
}

impl RunnerSupervisor {
    fn new() -> Self {
        Self {
            child: None,
            logs: VecDeque::with_capacity(MAX_LOG_LINES),
        }
    }

    fn push_log(&mut self, line: String) {
        let safe = redact_sensitive(&line);
        if self.logs.len() >= MAX_LOG_LINES {
            self.logs.pop_front();
        }
        self.logs.push_back(safe);
    }

    fn refresh_child_state(&mut self) -> Option<u32> {
        if let Some(child) = self.child.as_mut() {
            match child.try_wait() {
                Ok(Some(status)) => {
                    self.push_log(format!("[desktop] Runner process exited ({status})"));
                    self.child = None;
                    None
                }
                Ok(None) => Some(child.id()),
                Err(_) => {
                    self.child = None;
                    None
                }
            }
        } else {
            None
        }
    }

    fn stop_managed(&mut self) -> bool {
        if let Some(mut child) = self.child.take() {
            let pid = child.id();
            let _ = child.kill();
            let _ = child.wait();
            self.push_log(format!("[desktop] Stopped managed Runner process (PID {pid})"));
            return true;
        }
        false
    }
}

struct DesktopState {
    supervisor: Arc<Mutex<RunnerSupervisor>>,
}

#[derive(Serialize)]
struct DesktopInfo {
    platform: String,
    arch: String,
    runner_command: String,
    managed_pid: Option<u32>,
}

#[derive(Serialize)]
struct RunnerActionResult {
    ok: bool,
    message: String,
    pid: Option<u32>,
}

fn redact_sensitive(input: &str) -> String {
    let mut out = input.to_string();
    for marker in ["Authorization:", "X-Kumepo-Runner-Token:", "Bearer ", "kmref_", "kmrun_"] {
        if let Some(pos) = out.find(marker) {
            let prefix = &out[..pos + marker.len()];
            out = format!("{prefix}[REDACTED]");
        }
    }
    out
}

/// Resolves the best available Kumepo Runner executable:
/// 1. Explicit `KUMEPO_RUNNER_BIN` env var
/// 2. Workspace/bundled `runner/dist/cli.js` executed via `node`
/// 3. Global `kumepo` binary in PATH
fn build_runner_command(args: &[&str]) -> (Command, String) {
    if let Ok(explicit) = std::env::var("KUMEPO_RUNNER_BIN") {
        let mut cmd = Command::new(&explicit);
        cmd.args(args);
        apply_no_window(&mut cmd);
        return (cmd, explicit);
    }

    // Probe relative to current executable & working directory for monorepo or packaged runner/dist/cli.js
    let mut candidates: Vec<PathBuf> = Vec::new();
    if let Ok(cwd) = std::env::current_dir() {
        candidates.push(cwd.join("runner").join("dist").join("cli.js"));
        candidates.push(cwd.join("..").join("..").join("runner").join("dist").join("cli.js"));
    }
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            candidates.push(dir.join("runner").join("dist").join("cli.js"));
            candidates.push(dir.join("resources").join("runner").join("cli.js"));
        }
    }

    for cli_js in candidates {
        if cli_js.exists() {
            let mut cmd = Command::new("node");
            cmd.arg(&cli_js);
            cmd.args(args);
            apply_no_window(&mut cmd);
            return (cmd, format!("node {}", cli_js.display()));
        }
    }

    #[cfg(windows)]
    let bin = "kumepo.cmd";
    #[cfg(not(windows))]
    let bin = "kumepo";

    let mut cmd = Command::new(bin);
    cmd.args(args);
    apply_no_window(&mut cmd);
    (cmd, bin.to_string())
}

fn apply_no_window(cmd: &mut Command) {
    #[cfg(windows)]
    {
        cmd.creation_flags(CREATE_NO_WINDOW);
    }
    #[cfg(not(windows))]
    {
        let _ = cmd;
    }
}

fn run_cli_capture(args: &[&str]) -> Result<String, String> {
    let (mut cmd, label) = build_runner_command(args);
    let output = cmd
        .output()
        .map_err(|e| format!("无法执行 Kumepo Runner ({label}): {e}"))?;
    let stdout = String::from_utf8_lossy(&output.stdout).trim().to_string();
    let stderr = String::from_utf8_lossy(&output.stderr).trim().to_string();
    if !output.status.success() {
        let msg = if !stderr.is_empty() { stderr } else { stdout };
        return Err(if msg.is_empty() {
            format!("Runner 命令退出码 {}", output.status)
        } else {
            redact_sensitive(&msg)
        });
    }
    Ok(stdout)
}

fn start_runner_internal(supervisor: &Arc<Mutex<RunnerSupervisor>>) -> Result<RunnerActionResult, String> {
    {
        let mut guard = supervisor.lock().map_err(|_| "Runner 状态锁异常".to_string())?;
        if let Some(pid) = guard.refresh_child_state() {
            return Ok(RunnerActionResult {
                ok: true,
                message: format!("本机 Runner 已在运行 (PID {pid})"),
                pid: Some(pid),
            });
        }
    }

    let (mut cmd, label) = build_runner_command(&["start"]);
    cmd.stdout(Stdio::piped()).stderr(Stdio::piped());
    let mut child = cmd
        .spawn()
        .map_err(|e| format!("启动本机 Runner 失败 ({label}): {e}"))?;
    let pid = child.id();

    if let Some(stdout) = child.stdout.take() {
        let sup = Arc::clone(supervisor);
        std::thread::spawn(move || {
            for line in BufReader::new(stdout).lines().map_while(Result::ok) {
                if let Ok(mut g) = sup.lock() {
                    g.push_log(line);
                }
            }
        });
    }
    if let Some(stderr) = child.stderr.take() {
        let sup = Arc::clone(supervisor);
        std::thread::spawn(move || {
            for line in BufReader::new(stderr).lines().map_while(Result::ok) {
                if let Ok(mut g) = sup.lock() {
                    g.push_log(format!("[stderr] {line}"));
                }
            }
        });
    }

    let mut guard = supervisor.lock().map_err(|_| "Runner 状态锁异常".to_string())?;
    guard.push_log(format!("[desktop] Started Kumepo Runner ({label}, PID {pid})"));
    guard.child = Some(child);

    Ok(RunnerActionResult {
        ok: true,
        message: format!("本机 Runner 已启动 (PID {pid})"),
        pid: Some(pid),
    })
}

fn stop_runner_internal(supervisor: &Arc<Mutex<RunnerSupervisor>>) -> Result<RunnerActionResult, String> {
    let stopped_managed = supervisor
        .lock()
        .map_err(|_| "Runner 状态锁异常".to_string())?
        .stop_managed();
    let cli_out = run_cli_capture(&["stop"]).ok();
    Ok(RunnerActionResult {
        ok: true,
        message: if stopped_managed {
            "已停止桌面端托管的本机 Runner".to_string()
        } else if let Some(out) = cli_out {
            format!("已发送停止指令：{out}")
        } else {
            "本机 Runner 当前未运行".to_string()
        },
        pid: None,
    })
}

#[tauri::command]
fn kumepo_desktop_info(state: State<'_, DesktopState>) -> Result<DesktopInfo, String> {
    let (_, runner_command) = build_runner_command(&["status"]);
    let managed_pid = state
        .supervisor
        .lock()
        .ok()
        .and_then(|mut g| g.refresh_child_state());
    Ok(DesktopInfo {
        platform: std::env::consts::OS.to_string(),
        arch: std::env::consts::ARCH.to_string(),
        runner_command,
        managed_pid,
    })
}

#[tauri::command]
fn kumepo_runner_status() -> Result<String, String> {
    run_cli_capture(&["status"])
}

#[tauri::command]
fn kumepo_runner_doctor() -> Result<String, String> {
    run_cli_capture(&["doctor"])
}

#[tauri::command]
fn kumepo_runner_start(state: State<'_, DesktopState>) -> Result<RunnerActionResult, String> {
    start_runner_internal(&state.supervisor)
}

#[tauri::command]
fn kumepo_runner_stop(state: State<'_, DesktopState>) -> Result<RunnerActionResult, String> {
    stop_runner_internal(&state.supervisor)
}

#[tauri::command]
fn kumepo_runner_pair(
    url: String,
    code: String,
    device_name: Option<String>,
    shared: Option<bool>,
) -> Result<String, String> {
    let mut owned_args = vec![
        "pair".to_string(),
        "--url".to_string(),
        url,
        "--code".to_string(),
        code,
    ];
    if let Some(name) = device_name {
        let trimmed = name.trim();
        if !trimmed.is_empty() {
            owned_args.push("--name".to_string());
            owned_args.push(trimmed.to_string());
        }
    }
    if shared.unwrap_or(false) {
        owned_args.push("--shared".to_string());
    }
    let refs: Vec<&str> = owned_args.iter().map(|s| s.as_str()).collect();
    run_cli_capture(&refs)
}

#[tauri::command]
fn kumepo_runner_projects_list() -> Result<String, String> {
    run_cli_capture(&["projects", "list"])
}

#[tauri::command]
fn kumepo_runner_project_add(
    project_id: String,
    dir_path: String,
    alias_ref: Option<String>,
    read_only: Option<bool>,
) -> Result<String, String> {
    let mut owned_args = vec![
        "projects".to_string(),
        "add".to_string(),
        "--project-id".to_string(),
        project_id,
        "--path".to_string(),
        dir_path,
    ];
    if let Some(alias) = alias_ref {
        let trimmed = alias.trim();
        if !trimmed.is_empty() {
            owned_args.push("--ref".to_string());
            owned_args.push(trimmed.to_string());
        }
    }
    if read_only.unwrap_or(false) {
        owned_args.push("--read-only".to_string());
    }
    let refs: Vec<&str> = owned_args.iter().map(|s| s.as_str()).collect();
    run_cli_capture(&refs)
}

#[tauri::command]
fn kumepo_runner_project_remove(alias_ref: String) -> Result<String, String> {
    run_cli_capture(&["projects", "remove", "--ref", &alias_ref])
}

#[tauri::command]
fn kumepo_runner_service(action: String, dry_run: Option<bool>) -> Result<String, String> {
    let sub = match action.as_str() {
        "install" => "install",
        "uninstall" => "uninstall",
        _ => "status",
    };
    if dry_run.unwrap_or(false) {
        run_cli_capture(&["service", sub, "--dry-run"])
    } else {
        run_cli_capture(&["service", sub])
    }
}

#[tauri::command]
fn kumepo_runner_logs(state: State<'_, DesktopState>) -> Result<Vec<String>, String> {
    let guard = state
        .supervisor
        .lock()
        .map_err(|_| "Runner 状态锁异常".to_string())?;
    Ok(guard.logs.iter().cloned().collect())
}

fn main() {
    let supervisor = Arc::new(Mutex::new(RunnerSupervisor::new()));

    tauri::Builder::default()
        .manage(DesktopState {
            supervisor: Arc::clone(&supervisor),
        })
        .setup(move |app| {
            let show_item = MenuItem::with_id(app, "show", "打开 Kumepo", true, None::<&str>)?;
            let start_item = MenuItem::with_id(app, "runner_start", "启动本机 Runner", true, None::<&str>)?;
            let stop_item = MenuItem::with_id(app, "runner_stop", "停止本机 Runner", true, None::<&str>)?;
            let quit_item = MenuItem::with_id(app, "quit", "退出 Kumepo", true, None::<&str>)?;
            let menu = Menu::with_items(app, &[&show_item, &start_item, &stop_item, &quit_item])?;

            let sup_for_menu = Arc::clone(&supervisor);
            let mut tray_builder = TrayIconBuilder::with_id("kumepo-tray")
                .tooltip("Kumepo — Desktop & Runner Companion")
                .menu(&menu)
                .show_menu_on_left_click(false)
                .on_menu_event(move |app_handle, event| match event.id.as_ref() {
                    "show" => {
                        if let Some(w) = app_handle.get_webview_window("main") {
                            let _ = w.show();
                            let _ = w.unminimize();
                            let _ = w.set_focus();
                        }
                    }
                    "runner_start" => {
                        let _ = start_runner_internal(&sup_for_menu);
                    }
                    "runner_stop" => {
                        let _ = stop_runner_internal(&sup_for_menu);
                    }
                    "quit" => {
                        let _ = stop_runner_internal(&sup_for_menu);
                        app_handle.exit(0);
                    }
                    _ => {}
                })
                .on_tray_icon_event(|tray, event| {
                    if let TrayIconEvent::Click {
                        button: MouseButton::Left,
                        button_state: MouseButtonState::Up,
                        ..
                    } = event
                    {
                        let app_handle = tray.app_handle();
                        if let Some(w) = app_handle.get_webview_window("main") {
                            let _ = w.show();
                            let _ = w.unminimize();
                            let _ = w.set_focus();
                        }
                    }
                });

            if let Some(icon) = app.default_window_icon() {
                tray_builder = tray_builder.icon(icon.clone());
            }
            let _ = tray_builder.build(app)?;
            Ok(())
        })
        .on_window_event(|window, event| {
            // Hide main window to system tray instead of killing active Runner tasks
            if let WindowEvent::CloseRequested { api, .. } = event {
                let _ = window.hide();
                api.prevent_close();
            }
        })
        .invoke_handler(tauri::generate_handler![
            kumepo_desktop_info,
            kumepo_runner_status,
            kumepo_runner_doctor,
            kumepo_runner_start,
            kumepo_runner_stop,
            kumepo_runner_pair,
            kumepo_runner_projects_list,
            kumepo_runner_project_add,
            kumepo_runner_project_remove,
            kumepo_runner_service,
            kumepo_runner_logs,
        ])
        .run(tauri::generate_context!())
        .expect("error while running Kumepo Desktop");
}
