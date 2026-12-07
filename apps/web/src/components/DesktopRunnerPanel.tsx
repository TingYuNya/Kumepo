import React, { useCallback, useEffect, useState } from "react";
import {
  Activity,
  FolderPlus,
  Play,
  Power,
  RefreshCw,
  Square,
  Stethoscope,
  Terminal,
  Trash2,
} from "lucide-react";
import {
  desktopRunner,
  isDesktopApp,
  type DesktopInfo,
  type LocalRunnerDoctor,
  type LocalRunnerProject,
  type LocalRunnerStatus,
} from "../lib/desktop.js";
import { StatusBadge } from "./ui.js";

interface DesktopRunnerPanelProps {
  relayUrl?: string | null;
  pairingCode?: string | null;
  workspaceProjects: Array<{ id: string; name: string }>;
  onPairedOrChanged?: () => void;
  onNotice: (kind: "ok" | "error", text: string) => void;
}

export function DesktopRunnerPanel({
  relayUrl,
  pairingCode,
  workspaceProjects,
  onPairedOrChanged,
  onNotice,
}: DesktopRunnerPanelProps) {
  const desktop = isDesktopApp();
  const [info, setInfo] = useState<DesktopInfo | null>(null);
  const [status, setStatus] = useState<LocalRunnerStatus | null>(null);
  const [doctor, setDoctor] = useState<LocalRunnerDoctor | null>(null);
  const [localProjects, setLocalProjects] = useState<LocalRunnerProject[]>([]);
  const [logs, setLogs] = useState<string[]>([]);
  const [showLogs, setShowLogs] = useState(false);
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  // Quick pair & local project authorization inputs
  const [pairUrlInput, setPairUrlInput] = useState(relayUrl ?? "");
  const [pairCodeInput, setPairCodeInput] = useState(pairingCode ?? "");
  const [projIdInput, setProjIdInput] = useState(workspaceProjects[0]?.id ?? "");
  const [projDirInput, setProjDirInput] = useState("");
  const [projAliasInput, setProjAliasInput] = useState("");
  const [projReadOnly, setProjReadOnly] = useState(false);

  useEffect(() => {
    if (relayUrl) setPairUrlInput(relayUrl);
  }, [relayUrl]);

  useEffect(() => {
    if (pairingCode) setPairCodeInput(pairingCode);
  }, [pairingCode]);

  useEffect(() => {
    if (!projIdInput && workspaceProjects[0]?.id) {
      setProjIdInput(workspaceProjects[0].id);
    }
  }, [projIdInput, workspaceProjects]);

  const refresh = useCallback(async () => {
    if (!desktop) return;
    setError(null);
    try {
      const [i, st, projs, lg] = await Promise.all([
        desktopRunner.info(),
        desktopRunner.status(),
        desktopRunner.listProjects(),
        desktopRunner.logs(),
      ]);
      setInfo(i);
      setStatus(st);
      setLocalProjects(projs);
      setLogs(lg);
    } catch (e) {
      setError(e instanceof Error ? e.message : "读取本机 Runner 状态失败");
    }
  }, [desktop]);

  useEffect(() => {
    if (!desktop) return;
    void refresh();
    const timer = window.setInterval(() => void refresh(), 5000);
    return () => window.clearInterval(timer);
  }, [desktop, refresh]);

  if (!desktop) {
    return (
      <div className="km-card panel" style={{ marginBottom: 16 }}>
        <div className="panel-header" style={{ marginBottom: 8 }}>
          <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <Terminal size={16} />
            <h3 className="panel-title" style={{ margin: 0 }}>
              电脑端 Kumepo Desktop & Runner 伴侣
            </h3>
          </div>
          <StatusBadge tone="peach">CLI / Tauri 桌面版</StatusBadge>
        </div>
        <p className="muted small" style={{ margin: "0 0 10px" }}>
          在电脑端使用 Kumepo Desktop（Tauri 系统托盘伴侣）可直接一键启停 Runner、管理授权本地目录、开启开机自启与查看实时日志；也可在电脑终端运行以下常用命令：
        </p>
        <pre className="km-terminal" style={{ margin: 0 }}>
          {`kumepo status             # 查看守护进程、WSS 连接与活跃任务
kumepo doctor             # 诊断 Node / Relay / 本机 Coding Agent / Git 目录
kumepo service install    # 配置用户级开机自启（支持 --dry-run）
kumepo stop               # 优雅停止正在运行的本机 Runner`}
        </pre>
      </div>
    );
  }

  async function runAction(key: string, fn: () => Promise<void>) {
    setBusy(key);
    setError(null);
    try {
      await fn();
      await refresh();
      onPairedOrChanged?.();
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      setError(msg);
      onNotice("error", msg);
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="km-card panel" style={{ marginBottom: 16 }}>
      <div className="panel-header" style={{ marginBottom: 10, gap: 8, flexWrap: "wrap" }}>
        <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
          <Activity size={17} />
          <h3 className="panel-title" style={{ margin: 0 }}>
            本机 Runner 控制台（Desktop）
          </h3>
          {status?.daemon_running ? (
            <StatusBadge tone={status.ws_connected ? "green" : "yellow"} dot>
              {status.ws_connected ? `在线 · PID ${status.pid}` : `重连中 · PID ${status.pid}`}
            </StatusBadge>
          ) : (
            <StatusBadge tone="neutral">{status?.paired ? "已配对 · 未启动" : "尚未配对"}</StatusBadge>
          )}
        </div>
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
          {status?.daemon_running ? (
            <button
              type="button"
              className="km-btn km-btn-secondary"
              disabled={busy !== null}
              onClick={() =>
                void runAction("stop", async () => {
                  const res = await desktopRunner.stop();
                  onNotice("ok", res.message);
                })
              }
            >
              <Square size={14} /> 停止 Runner
            </button>
          ) : (
            <button
              type="button"
              className="km-btn km-btn-primary"
              disabled={busy !== null || !status?.paired}
              onClick={() =>
                void runAction("start", async () => {
                  const res = await desktopRunner.start();
                  onNotice("ok", res.message);
                })
              }
            >
              <Play size={14} /> 启动 Runner
            </button>
          )}
          <button
            type="button"
            className="km-btn km-btn-secondary"
            disabled={busy !== null}
            onClick={() =>
              void runAction("doctor", async () => {
                const res = await desktopRunner.doctor();
                setDoctor(res);
                onNotice(
                  "ok",
                  `自检完成：检测到 ${res.installed_agents.length} 个 Agent，Relay ${res.relay_reachable ? "可达" : "不可达"}`,
                );
              })
            }
          >
            <Stethoscope size={14} /> 自检 Doctor
          </button>
          <button
            type="button"
            className="km-btn km-btn-secondary"
            disabled={busy !== null}
            onClick={() =>
              void runAction("autostart", async () => {
                const action = status?.autostart_installed ? "uninstall" : "install";
                const res = await desktopRunner.service(action);
                onNotice(
                  "ok",
                  action === "install"
                    ? `已开启开机自启 (${res.target_path})`
                    : "已关闭开机自启",
                );
              })
            }
          >
            <Power size={14} /> {status?.autostart_installed ? "关闭开机自启" : "开启开机自启"}
          </button>
          <button
            type="button"
            className="km-btn km-btn-ghost"
            onClick={() => setShowLogs((v) => !v)}
          >
            <Terminal size={14} /> {showLogs ? "隐藏日志" : `实时日志 (${logs.length})`}
          </button>
          <button type="button" className="km-btn km-btn-ghost" onClick={() => void refresh()}>
            <RefreshCw size={14} />
          </button>
        </div>
      </div>

      {info && (
        <p className="muted" style={{ fontSize: 12, margin: "0 0 10px" }}>
          本机环境：{info.platform}-{info.arch} · Runner 入口：<code>{info.runner_command}</code>
          {status?.active_runs?.length ? ` · 活跃任务 ${status.active_runs.length} 个` : ""}
        </p>
      )}

      {error && (
        <p style={{ color: "var(--km-danger)", fontSize: 13, margin: "0 0 10px" }}>
          {error}
        </p>
      )}

      {/* One-click pairing inside Desktop GUI */}
      {!status?.paired && (
        <div
          style={{
            padding: 12,
            borderRadius: 12,
            border: "1.5px solid var(--km-hairline)",
            background: "var(--km-bg-subtle)",
            marginBottom: 12,
          }}
        >
          <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 8 }}>一键配对本机 Runner</div>
          <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
            <input
              className="km-input"
              style={{ flex: "1 1 220px" }}
              placeholder="Relay URL (https://...)"
              value={pairUrlInput}
              onChange={(e) => setPairUrlInput(e.target.value)}
            />
            <input
              className="km-input"
              style={{ flex: "0 1 160px" }}
              placeholder="配对码"
              value={pairCodeInput}
              onChange={(e) => setPairCodeInput(e.target.value)}
            />
            <button
              type="button"
              className="km-btn km-btn-primary"
              disabled={busy !== null || !pairUrlInput.trim() || !pairCodeInput.trim()}
              onClick={() =>
                void runAction("pair", async () => {
                  const res = await desktopRunner.pair({ url: pairUrlInput.trim(), code: pairCodeInput.trim() });
                  onNotice("ok", `配对成功：Runner ${res.runner_id}`);
                })
              }
            >
              立即配对
            </button>
          </div>
        </div>
      )}

      {/* Local Allowlisted Project Directories */}
      <div style={{ marginTop: 8 }}>
        <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 6 }}>
          本机授权项目目录 ({localProjects.length})
        </div>
        {localProjects.length > 0 && (
          <div style={{ display: "grid", gap: 6, marginBottom: 10 }}>
            {localProjects.map((lp) => (
              <div
                key={lp.local_project_ref}
                className="row-between"
                style={{
                  padding: "8px 10px",
                  borderRadius: 10,
                  border: "1px solid var(--km-hairline)",
                  background: "var(--km-surface)",
                }}
              >
                <div style={{ minWidth: 0 }}>
                  <div style={{ fontWeight: 700, fontSize: 13 }}>
                    {lp.display_label}{" "}
                    <span className="muted" style={{ fontWeight: 500 }}>
                      ({lp.local_project_ref} → {lp.project_id})
                    </span>
                  </div>
                  <div className="muted" style={{ fontSize: 12, wordBreak: "break-all" }}>
                    {lp.root_path} · {lp.allow_write ? "可读写 (Git Worktree 隔离)" : "仅只读"}
                  </div>
                </div>
                <button
                  type="button"
                  className="km-btn km-btn-ghost"
                  onClick={() =>
                    void runAction("rm_proj", async () => {
                      await desktopRunner.removeProject(lp.local_project_ref);
                      onNotice("ok", `已取消授权目录 ${lp.local_project_ref}`);
                    })
                  }
                >
                  <Trash2 size={14} />
                </button>
              </div>
            ))}
          </div>
        )}

        <div style={{ display: "flex", gap: 8, flexWrap: "wrap", alignItems: "center" }}>
          <input
            className="km-input"
            style={{ flex: "0 1 160px" }}
            placeholder="Project ID"
            value={projIdInput}
            onChange={(e) => setProjIdInput(e.target.value)}
          />
          <input
            className="km-input"
            style={{ flex: "1 1 220px" }}
            placeholder="本地代码目录绝对路径 (如 F:\Kumepo)"
            value={projDirInput}
            onChange={(e) => setProjDirInput(e.target.value)}
          />
          <input
            className="km-input"
            style={{ flex: "0 1 120px" }}
            placeholder="别名（可选）"
            value={projAliasInput}
            onChange={(e) => setProjAliasInput(e.target.value)}
          />
          <label style={{ display: "flex", alignItems: "center", gap: 4, fontSize: 12 }}>
            <input type="checkbox" checked={projReadOnly} onChange={(e) => setProjReadOnly(e.target.checked)} />
            只读
          </label>
          <button
            type="button"
            className="km-btn km-btn-secondary"
            disabled={busy !== null || !projIdInput.trim() || !projDirInput.trim()}
            onClick={() =>
              void runAction("add_proj", async () => {
                await desktopRunner.addProject({
                  projectId: projIdInput.trim(),
                  dirPath: projDirInput.trim(),
                  aliasRef: projAliasInput.trim() || undefined,
                  readOnly: projReadOnly,
                });
                setProjDirInput("");
                setProjAliasInput("");
                onNotice("ok", "已授权本地项目目录");
              })
            }
          >
            <FolderPlus size={14} /> 添加授权目录
          </button>
        </div>
      </div>

      {doctor && (
        <div style={{ marginTop: 12, fontSize: 12 }} className="muted">
          <strong>Doctor 自检：</strong>Node {doctor.node_version} · Relay{" "}
          {doctor.relay_reachable ? "可达" : "不可达"} · 已安装 Agent：
          {doctor.installed_agents.length > 0
            ? doctor.installed_agents.map((a) => `${a.id}(${a.version ?? "ok"})`).join(" / ")
            : "无（可在电脑安装 codex / claude / opencode / gemini）"}
        </div>
      )}

      {showLogs && (
        <pre className="km-terminal" style={{ marginTop: 12, maxHeight: 220, overflow: "auto", fontSize: 12 }}>
          {logs.length > 0 ? logs.join("\n") : "暂无桌面端托管 Runner 日志。点击上方「启动 Runner」后实时输出。"}
        </pre>
      )}
    </div>
  );
}
