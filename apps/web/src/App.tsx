import React, { useEffect, useMemo, useState } from "react";
import {
  Bug,
  Check,
  Cpu,
  Download,
  FolderKanban,
  Inbox,
  Mic,
  Moon,
  Plus,
  RefreshCw,
  Settings,
  ShieldAlert,
  Sparkles,
  Sun,
  Terminal,
  Upload,
  Users,
  WifiOff,
} from "lucide-react";
import { KUMEPO_BRAND } from "@kumepo/design-system";
import { PEPO_STATE_LABELS, type PepoState, type PepoVariant } from "@kumepo/mascot";
import type { Task, TaskPriority, TaskStatus } from "@kumepo/schemas";
import {
  exportTasksToCsv,
  exportTasksToICalendar,
  exportTasksToMarkdown,
  filterSmartList,
  generateSortKeyBetween,
} from "@kumepo/task-engine";
import { PepoAvatar } from "./components/PepoAvatar.js";
import {
  apiRequest,
  compressImageAndStripExif,
  getInstanceCacheKey,
  loadConnection,
  saveConnection,
  type InstanceConnection,
} from "./lib/api.js";
import { KumepoWebSocketClient } from "./lib/ws.js";

type TabId = "today" | "inbox" | "tasks" | "projects" | "agents" | "bugs" | "workspace" | "settings";

interface CaptureItem {
  id: string;
  source_type: string;
  intent_kind: string;
  original_text: string;
  status: string;
  created_at: string;
  attachment_ids?: string[];
}

interface ProjectItem {
  id: string;
  name: string;
  description: string;
  color_token: string;
  repo_ref?: string | null;
}

interface RunnerDevice {
  id: string;
  name: string;
  platform: string;
  device_fingerprint: string;
  status: "online" | "offline" | "revoked";
  shared: boolean;
  last_seen_at?: string | null;
  agents: Array<{
    adapter_id: string;
    name: string;
    version: string | null;
    is_test_adapter: boolean;
    capabilities: Record<string, unknown>;
    models: Array<{ id: string; display_name: string }>;
  }>;
}

interface AgentRunItem {
  id: string;
  project_id: string;
  adapter_id: string;
  model_id?: string | null;
  prompt: string;
  status: string;
  diff_summary?: string | null;
  created_at: string;
}

interface ApprovalItem {
  id: string;
  run_id: string;
  tool_name: string;
  command_or_scope: string;
  risk_level: string;
  reason: string;
  status: string;
  expires_at: string;
}

interface BugItem {
  id: string;
  title: string;
  description: string;
  status: string;
  analysis_json?: string | null;
  created_at: string;
}

interface ProviderItem {
  id: string;
  display_name: string;
  protocol: string;
  credential_location: string;
  default_model: string;
  key_hint?: string | null;
  enabled: boolean;
}

function makeLocalId(prefix: string): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 10)}${Date.now().toString(36)}`;
}

export const App: React.FC = () => {
  const [conn, setConn] = useState<InstanceConnection>(() => loadConnection());
  const [tab, setTab] = useState<TabId>("today");
  const [darkMode, setDarkMode] = useState<boolean>(() => localStorage.getItem("kumepo:theme") === "dark");
  const [compactMode, setCompactMode] = useState<boolean>(false);
  const [highDensityLogs, setHighDensityLogs] = useState<boolean>(false);
  const [showPepoDecor, setShowPepoDecor] = useState<boolean>(true);
  const [pepoVariant, setPepoVariant] = useState<PepoVariant>("cream");
  const [pepoAccessory, setPepoAccessory] = useState<"none" | "scarf" | "glasses" | "beret">("none");
  const [viewMode, setViewMode] = useState<"list" | "kanban">("list");
  const [isOffline, setIsOffline] = useState<boolean>(() => typeof navigator !== "undefined" && !navigator.onLine);
  const [notice, setNotice] = useState<{ kind: "info" | "error" | "ok"; text: string } | null>(null);

  // Domain state (persisted locally for Local Mode / Offline-First)
  const cacheTasksKey = getInstanceCacheKey(conn.backendUrl, "tasks");
  const cacheItemsKey = getInstanceCacheKey(conn.backendUrl, "items");
  const cacheProjectsKey = getInstanceCacheKey(conn.backendUrl, "projects");

  const [tasks, setTasks] = useState<Task[]>(() => {
    try {
      const saved = localStorage.getItem(cacheTasksKey);
      return saved ? (JSON.parse(saved) as Task[]) : [];
    } catch {
      return [];
    }
  });
  const [items, setItems] = useState<CaptureItem[]>(() => {
    try {
      const saved = localStorage.getItem(cacheItemsKey);
      return saved ? (JSON.parse(saved) as CaptureItem[]) : [];
    } catch {
      return [];
    }
  });
  const [projects, setProjects] = useState<ProjectItem[]>(() => {
    try {
      const saved = localStorage.getItem(cacheProjectsKey);
      return saved ? (JSON.parse(saved) as ProjectItem[]) : [];
    } catch {
      return [];
    }
  });
  const [devices, setDevices] = useState<RunnerDevice[]>([]);
  const [runs, setRuns] = useState<AgentRunItem[]>([]);
  const [selectedRunEvents, setSelectedRunEvents] = useState<Array<{ sequence: number; kind: string; text?: string; diff_unified?: string }>>([]);
  const [selectedRunId, setSelectedRunId] = useState<string | null>(null);
  const [approvals, setApprovals] = useState<ApprovalItem[]>([]);
  const [bugs, setBugs] = useState<BugItem[]>([]);
  const [providers, setProviders] = useState<ProviderItem[]>([]);
  const [usageSummary, setUsageSummary] = useState<Record<string, unknown> | null>(null);
  const [wsStatus, setWsStatus] = useState<"connecting" | "connected" | "disconnected">("disconnected");
  const [selectedProviderId, setSelectedProviderId] = useState<string>("");
  const [aiDraftByItem, setAiDraftByItem] = useState<
    Record<string, { summary: string; is_mock: boolean; suggestions: Array<{ title: string; description: string; priority: string | null; tags: string[]; uncertainties: string[] }> }>
  >({});
  const [bugDuplicates, setBugDuplicates] = useState<Record<string, Array<{ bug_id: string; title: string; similarity_score: number; status: string }>>>({});
  const [feedbackLinks, setFeedbackLinks] = useState<Record<string, string>>({});
  const [inviteOutput, setInviteOutput] = useState<string>("");

  // Quick Capture modal state
  const [captureOpen, setCaptureOpen] = useState<boolean>(false);
  const [captureText, setCaptureText] = useState<string>("");
  const [captureKind, setCaptureKind] = useState<"auto" | "todo" | "idea" | "bug">("auto");
  const [captureProjectId, setCaptureProjectId] = useState<string>("");
  const [captureScreenshot, setCaptureScreenshot] = useState<{ filename: string; mime_type: string; data_base64: string; size_bytes: number } | null>(null);
  const [isRecording, setIsRecording] = useState<boolean>(false);

  // Quick Add Task inline state
  const [newTaskTitle, setNewTaskTitle] = useState<string>("");
  const [newTaskPriority, setNewTaskPriority] = useState<TaskPriority>("medium");
  const [newTaskDueDate, setNewTaskDueDate] = useState<string>(() => new Date().toISOString().slice(0, 10));
  const [taskSearch, setTaskSearch] = useState<string>("");

  // Self-hosted setup / onboarding state
  const [setupUrl, setSetupUrl] = useState<string>(conn.backendUrl);
  const [bootstrapToken, setBootstrapToken] = useState<string>("");
  const [ownerName, setOwnerName] = useState<string>("");
  const [pairingOutput, setPairingOutput] = useState<string>("");

  // Dispatch Agent form state
  const [dispatchProjectId, setDispatchProjectId] = useState<string>("");
  const [dispatchAdapterId, setDispatchAdapterId] = useState<string>("codex");
  const [dispatchPrompt, setDispatchPrompt] = useState<string>("");

  // Provider form state
  const [provName, setProvName] = useState<string>("");
  const [provProtocol, setProvProtocol] = useState<string>("openai_compatible");
  const [provBaseUrl, setProvBaseUrl] = useState<string>("https://api.openai.com/v1");
  const [provModel, setProvModel] = useState<string>("gpt-4o-mini");
  const [provApiKey, setProvApiKey] = useState<string>("");
  const [provLocation, setProvLocation] = useState<"cloud_gateway" | "device_only" | "runner_only">("cloud_gateway");
  const [provVision, setProvVision] = useState<boolean>(true);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", darkMode ? "dark" : "light");
    localStorage.setItem("kumepo:theme", darkMode ? "dark" : "light");
  }, [darkMode]);

  useEffect(() => {
    const onOnline = () => setIsOffline(false);
    const onOffline = () => setIsOffline(true);
    window.addEventListener("online", onOnline);
    window.addEventListener("offline", onOffline);
    return () => {
      window.removeEventListener("online", onOnline);
      window.removeEventListener("offline", onOffline);
    };
  }, []);

  useEffect(() => {
    localStorage.setItem(cacheTasksKey, JSON.stringify(tasks));
  }, [tasks, cacheTasksKey]);

  useEffect(() => {
    localStorage.setItem(cacheItemsKey, JSON.stringify(items));
  }, [items, cacheItemsKey]);

  useEffect(() => {
    localStorage.setItem(cacheProjectsKey, JSON.stringify(projects));
  }, [projects, cacheProjectsKey]);

  const showNotice = (kind: "info" | "error" | "ok", text: string) => {
    setNotice({ kind, text });
    setTimeout(() => setNotice((prev) => (prev?.text === text ? null : prev)), 5000);
  };

  // Derive truthful Pepo mascot state strictly from real live application state (NEVER faked!)
  const pepoState: PepoState = useMemo(() => {
    if (isOffline) return "offline";
    if (isRecording) return "recording";
    if (approvals.some((a) => a.status === "pending")) return "approval";
    if (runs.some((r) => r.status === "running" || r.status === "starting" || r.status === "leased")) return "coding";
    if (bugs.some((b) => b.status === "verifying")) return "verifying";
    if (tasks.length > 0 && tasks.every((t) => t.status === "done" || t.deleted_at)) return "celebrating";
    return "idle";
  }, [isOffline, isRecording, approvals, runs, bugs, tasks]);

  const refreshCloudWorkspace = async (activeConn = conn) => {
    if (activeConn.mode !== "self_hosted" || !activeConn.accessToken || !activeConn.workspaceId) return;
    try {
      const ws = activeConn.workspaceId;
      const [tRes, iRes, pRes, dRes, rRes, aRes, bRes, prvRes, uRes] = await Promise.all([
        apiRequest<{ tasks: Task[] }>(activeConn, `/api/v1/workspaces/${ws}/tasks`),
        apiRequest<{ items: CaptureItem[] }>(activeConn, `/api/v1/workspaces/${ws}/items`),
        apiRequest<{ projects: ProjectItem[] }>(activeConn, `/api/v1/workspaces/${ws}/projects`),
        apiRequest<{ devices: RunnerDevice[] }>(activeConn, `/api/v1/workspaces/${ws}/devices`),
        apiRequest<{ runs: AgentRunItem[] }>(activeConn, `/api/v1/workspaces/${ws}/runs`),
        apiRequest<{ approvals: ApprovalItem[] }>(activeConn, `/api/v1/workspaces/${ws}/approvals`),
        apiRequest<{ bugs: BugItem[] }>(activeConn, `/api/v1/workspaces/${ws}/bugs`),
        apiRequest<{ providers: ProviderItem[] }>(activeConn, `/api/v1/workspaces/${ws}/providers`).catch(() => ({ providers: [] })),
        apiRequest<Record<string, unknown>>(activeConn, `/api/v1/workspaces/${ws}/usage`).catch(() => null),
      ]);
      setTasks(tRes.tasks);
      setItems(iRes.items);
      setProjects(pRes.projects);
      setDevices(dRes.devices);
      setRuns(rRes.runs);
      setApprovals(aRes.approvals);
      setBugs(bRes.bugs);
      setProviders(prvRes.providers);
      setUsageSummary(uRes);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to sync workspace");
    }
  };

  useEffect(() => {
    if (conn.mode === "self_hosted" && conn.accessToken && conn.workspaceId) {
      void refreshCloudWorkspace(conn);
      const wsClient = new KumepoWebSocketClient(
        conn,
        (env) => {
          if (env.type === "sync.changed" || env.type === "presence" || env.type === "approval.request" || env.type === "task.claimed") {
            void refreshCloudWorkspace(conn);
          } else if (env.type === "run.event.batch" && env.run_id) {
            if (selectedRunId === env.run_id) {
              const incoming = (env.payload.events as Array<{ sequence: number; kind: string; text?: string; diff_unified?: string }>) ?? [];
              setSelectedRunEvents((prev) => {
                const seen = new Set(prev.map((e) => e.sequence));
                return [...prev, ...incoming.filter((e) => !seen.has(e.sequence))];
              });
            }
            void refreshCloudWorkspace(conn);
          }
        },
        (st) => setWsStatus(st),
      );
      wsClient.start();
      return () => wsClient.stop();
    } else {
      setWsStatus("disconnected");
    }
  }, [conn.mode, conn.workspaceId, conn.accessToken]);

  const handleOrganizeItem = async (itemId: string) => {
    const pid = selectedProviderId || providers[0]?.id;
    if (!conn.workspaceId || !pid) {
      showNotice("error", "请先在「设置」中配置至少一个 AI Provider（或 Mock Test Provider）");
      return;
    }
    try {
      const res = await apiRequest<{
        is_mock: boolean;
        draft: { summary: string; suggestions: Array<{ title: string; description: string; priority: string | null; tags: string[]; uncertainties: string[] }> };
      }>(conn, `/api/v1/workspaces/${conn.workspaceId}/ai/organize`, {
        method: "POST",
        body: JSON.stringify({ item_id: itemId, provider_id: pid }),
      });
      setAiDraftByItem((prev) => ({
        ...prev,
        [itemId]: { summary: res.draft.summary, is_mock: res.is_mock, suggestions: res.draft.suggestions },
      }));
      showNotice("ok", res.is_mock ? "已生成 AI 草案（来自 Mock Test Provider）" : "AI 已生成可编辑 Todo 草案");
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "AI 整理失败（原始记录已保留）");
    }
  };

  const handleAcceptSuggestion = async (itemId: string, s: { title: string; description: string; priority: string | null; tags: string[] }) => {
    if (!conn.workspaceId) return;
    await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/tasks`, {
      method: "POST",
      body: JSON.stringify({
        source_item_id: itemId,
        title: s.title,
        description: s.description,
        priority: s.priority ?? "medium",
        tags: s.tags,
      }),
    });
    showNotice("ok", `已采纳草案并创建 Todo：${s.title}`);
    await refreshCloudWorkspace();
  };

  const handleAnalyzeBug = async (bugId: string) => {
    const pid = selectedProviderId || providers[0]?.id;
    if (!conn.workspaceId || !pid) {
      showNotice("error", "请先配置支持视觉的 AI Provider");
      return;
    }
    try {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/analyze`, {
        method: "POST",
        body: JSON.stringify({ provider_id: pid }),
      });
      showNotice("ok", "多模态 Bug 分析完成，已生成验证优先 Todo 草案");
      await refreshCloudWorkspace();
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Bug 分析失败");
    }
  };

  const handleAcceptBugDrafts = async (bugId: string) => {
    if (!conn.workspaceId) return;
    const res = await apiRequest<{ created_task_ids: string[] }>(
      conn,
      `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/accept-drafts`,
      { method: "POST" },
    );
    showNotice("ok", `已采纳并创建 ${res.created_task_ids.length} 条带依赖关系的验证/修复 Todo`);
    await refreshCloudWorkspace();
  };

  const handleCheckBugDuplicates = async (bugId: string) => {
    if (!conn.workspaceId) return;
    const res = await apiRequest<{ candidates: Array<{ bug_id: string; title: string; similarity_score: number; status: string }> }>(
      conn,
      `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/duplicates`,
    );
    setBugDuplicates((prev) => ({ ...prev, [bugId]: res.candidates }));
    showNotice("info", `检测到 ${res.candidates.length} 条疑似重复 Bug 候选`);
  };

  const handleCreateFeedbackLink = async (projectId: string) => {
    if (!conn.workspaceId) return;
    const res = await apiRequest<{ public_path: string }>(
      conn,
      `/api/v1/workspaces/${conn.workspaceId}/projects/${projectId}/feedback-endpoint`,
      { method: "POST", body: JSON.stringify({ enabled: true, daily_submission_limit: 50 }) },
    );
    const fullUrl = `${conn.backendUrl.replace(/\/+$/, "")}${res.public_path}`;
    setFeedbackLinks((prev) => ({ ...prev, [projectId]: fullUrl }));
    showNotice("ok", `公开反馈链接已创建：${fullUrl}`);
  };

  const handleCreateInvite = async () => {
    if (!conn.workspaceId) return;
    const res = await apiRequest<{ invite_token: string; expires_at: string }>(
      conn,
      `/api/v1/workspaces/${conn.workspaceId}/invitations`,
      { method: "POST", body: JSON.stringify({ role: "developer", max_uses: 5, expires_in_hours: 72 }) },
    );
    setInviteOutput(`邀请码（Developer，最多 5 次，72h 有效）：${res.invite_token}`);
  };

  const handleExportBackup = async () => {
    if (!conn.workspaceId) return;
    const data = await apiRequest<Record<string, unknown>>(conn, `/api/v1/workspaces/${conn.workspaceId}/export`);
    exportFile(`kumepo-backup-${conn.workspaceId}.json`, JSON.stringify(data, null, 2), "application/json");
    showNotice("ok", "工作空间 JSON 备份已导出（不包含明文 API Key）");
  };

  const handleBootstrapClaim = async () => {
    try {
      const tmpConn: InstanceConnection = { ...conn, mode: "self_hosted", backendUrl: setupUrl.trim() };
      const res = await apiRequest<{
        user: { id: string; display_name: string };
        workspace: { id: string; name: string };
        access_token: string;
        refresh_token: string;
      }>(tmpConn, "/api/v1/setup/claim", {
        method: "POST",
        body: JSON.stringify({
          bootstrap_token: bootstrapToken.trim(),
          display_name: ownerName.trim() || "Owner",
          workspace_name: "Kumepo Space",
        }),
      });
      const updated: InstanceConnection = {
        mode: "self_hosted",
        backendUrl: setupUrl.trim(),
        accessToken: res.access_token,
        refreshToken: res.refresh_token,
        workspaceId: res.workspace.id,
        userName: res.user.display_name,
      };
      setConn(updated);
      saveConnection(updated);
      setBootstrapToken("");
      showNotice("ok", `Connected to ${updated.backendUrl} as ${res.user.display_name}`);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Bootstrap claim failed");
    }
  };

  const handleAddTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newTaskTitle.trim()) return;
    const now = new Date().toISOString();
    const lastSort = tasks.length > 0 ? tasks[tasks.length - 1]!.sort_key : null;
    const sortKey = generateSortKeyBetween(lastSort, null);

    if (conn.mode === "self_hosted" && conn.accessToken && conn.workspaceId && !isOffline) {
      try {
        const created = await apiRequest<Task>(conn, `/api/v1/workspaces/${conn.workspaceId}/tasks`, {
          method: "POST",
          body: JSON.stringify({
            title: newTaskTitle.trim(),
            priority: newTaskPriority,
            all_day_date: newTaskDueDate || null,
            timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
            sort_key: sortKey,
          }),
        });
        setTasks((prev) => [created, ...prev]);
        setNewTaskTitle("");
        showNotice("ok", "Task saved & synced");
        return;
      } catch (err) {
        showNotice("error", `Cloud sync failed; saved locally: ${err instanceof Error ? err.message : ""}`);
      }
    }

    const localTask: Task = {
      id: makeLocalId("tsk"),
      workspace_id: conn.workspaceId ?? "local_ws",
      project_id: null,
      list_id: null,
      parent_id: null,
      source_item_id: null,
      title: newTaskTitle.trim(),
      description: "",
      status: "open",
      priority: newTaskPriority,
      assignee_type: "unassigned",
      assignee_id: null,
      creator_id: "local_user",
      due_at: null,
      start_at: null,
      all_day_date: newTaskDueDate || null,
      timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
      estimate_minutes: null,
      sort_key: sortKey,
      recurrence_rule: null,
      recurrence_occurrence_id: null,
      reminders: [],
      tags: [],
      attachments: [],
      acceptance_criteria: [],
      auto_complete_on_agent_pass: false,
      created_at: now,
      updated_at: now,
      completed_at: null,
      version: 1,
      deleted_at: null,
    };
    setTasks((prev) => [localTask, ...prev]);
    setNewTaskTitle("");
  };

  const handleToggleTask = async (task: Task) => {
    const nextStatus: TaskStatus = task.status === "done" ? "open" : "done";
    setTasks((prev) =>
      prev.map((t) =>
        t.id === task.id
          ? { ...t, status: nextStatus, completed_at: nextStatus === "done" ? new Date().toISOString() : null }
          : t,
      ),
    );
    if (conn.mode === "self_hosted" && conn.accessToken && conn.workspaceId && !isOffline) {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/tasks/${task.id}`, {
        method: "PATCH",
        body: JSON.stringify({ status: nextStatus }),
      }).catch(() => undefined);
    }
  };

  const handleSaveCapture = async () => {
    if (!captureText.trim() && !captureScreenshot) return;
    const now = new Date().toISOString();

    if (conn.mode === "self_hosted" && conn.accessToken && conn.workspaceId && !isOffline) {
      try {
        const attIds: string[] = [];
        if (captureScreenshot) {
          const att = await apiRequest<{ id: string }>(conn, `/api/v1/workspaces/${conn.workspaceId}/attachments`, {
            method: "POST",
            body: JSON.stringify(captureScreenshot),
          });
          attIds.push(att.id);
        }
        if (captureKind === "bug") {
          await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/bugs`, {
            method: "POST",
            body: JSON.stringify({
              project_id: captureProjectId || null,
              title: captureText.trim().slice(0, 90) || "Screenshot Bug Report",
              description: captureText.trim(),
              attachment_ids: attIds,
            }),
          });
          showNotice("ok", "Bug report saved with screenshot evidence");
        } else {
          await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/items`, {
            method: "POST",
            body: JSON.stringify({
              project_id: captureProjectId || null,
              source_type: captureScreenshot ? "image" : "text",
              intent_kind: captureKind,
              original_text: captureText.trim(),
              attachment_ids: attIds,
              captured_timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
            }),
          });
          showNotice("ok", "Capture saved to Inbox");
        }
        setCaptureText("");
        setCaptureScreenshot(null);
        setCaptureOpen(false);
        await refreshCloudWorkspace();
        return;
      } catch (err) {
        showNotice("error", err instanceof Error ? err.message : "Failed to upload capture");
      }
    }

    const localItem: CaptureItem = {
      id: makeLocalId("itm"),
      source_type: captureScreenshot ? "image" : "text",
      intent_kind: captureKind,
      original_text: captureText.trim(),
      status: "inbox",
      created_at: now,
    };
    setItems((prev) => [localItem, ...prev]);
    setCaptureText("");
    setCaptureScreenshot(null);
    setCaptureOpen(false);
    showNotice("ok", "Saved locally to Inbox (offline-first)");
  };

  const handleDispatchRun = async () => {
    if (conn.mode !== "self_hosted" || !conn.workspaceId) {
      showNotice("error", "Connect a Self-Hosted Kumepo Relay and pair a Runner first.");
      return;
    }
    if (!dispatchProjectId || !dispatchPrompt.trim()) {
      showNotice("error", "Select a project and enter instructions for the Agent.");
      return;
    }
    try {
      const res = await apiRequest<{ id: string }>(conn, `/api/v1/workspaces/${conn.workspaceId}/runs`, {
        method: "POST",
        body: JSON.stringify({
          project_id: dispatchProjectId,
          adapter_id: dispatchAdapterId,
          prompt: dispatchPrompt.trim(),
          intensity: "develop",
        }),
      });
      setDispatchPrompt("");
      showNotice("ok", `Dispatched run ${res.id} to authorized Runner`);
      await refreshCloudWorkspace();
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Dispatch failed");
    }
  };

  const handleLoadRunEvents = async (runId: string) => {
    setSelectedRunId(runId);
    if (conn.mode !== "self_hosted" || !conn.workspaceId) return;
    const res = await apiRequest<{ events: Array<{ sequence: number; kind: string; text?: string; diff_unified?: string }> }>(
      conn,
      `/api/v1/workspaces/${conn.workspaceId}/runs/${runId}/events`,
    );
    setSelectedRunEvents(res.events);
  };

  const handleDecideApproval = async (approvalId: string, decision: "approve_once" | "approve_session" | "deny") => {
    if (!conn.workspaceId) return;
    try {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/approvals/${approvalId}/decide`, {
        method: "POST",
        body: JSON.stringify({ decision }),
      });
      showNotice("ok", `Approval marked '${decision}'`);
      await refreshCloudWorkspace();
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to submit approval decision");
    }
  };

  const handleCreateProvider = async (e: React.FormEvent) => {
    e.preventDefault();
    if (conn.mode !== "self_hosted" || !conn.workspaceId) {
      showNotice("error", "Connect a Self-Hosted Relay to store encrypted Cloud Gateway providers.");
      return;
    }
    try {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/providers`, {
        method: "POST",
        body: JSON.stringify({
          display_name: provName.trim() || "Custom AI Provider",
          protocol: provProtocol,
          credential_location: provLocation,
          base_url: provBaseUrl.trim(),
          api_key: provApiKey.trim() || undefined,
          default_model: provModel.trim(),
          capabilities: { vision: provVision, structured_json: true, streaming: true },
        }),
      });
      setProvApiKey("");
      setProvName("");
      showNotice("ok", "Provider saved securely (AES-256-GCM encrypted in D1)");
      await refreshCloudWorkspace();
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to save provider");
    }
  };

  const handleGeneratePairing = async () => {
    if (!conn.workspaceId) return;
    try {
      const res = await apiRequest<{ pairing_code: string; backend_url: string; expires_at: string }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/devices/pair`,
        { method: "POST", body: JSON.stringify({ device_name: "Developer Workstation" }) },
      );
      setPairingOutput(
        `kumepo pair --url ${res.backend_url} --code ${res.pairing_code}  (expires ${res.expires_at})`,
      );
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to generate pairing code");
    }
  };

  const todayTasks = useMemo(
    () => filterSmartList(tasks, "today", { viewerTimezone: Intl.DateTimeFormat().resolvedOptions().timeZone }),
    [tasks],
  );
  const overdueTasks = useMemo(
    () => filterSmartList(tasks, "overdue", { viewerTimezone: Intl.DateTimeFormat().resolvedOptions().timeZone }),
    [tasks],
  );
  const filteredTasks = useMemo(() => {
    const q = taskSearch.trim().toLowerCase();
    return tasks.filter(
      (t) =>
        !t.deleted_at &&
        (!q || t.title.toLowerCase().includes(q) || t.description.toLowerCase().includes(q)),
    );
  }, [tasks, taskSearch]);

  const exportFile = (filename: string, content: string, mime: string) => {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="app-shell">
      {/* Desktop / Tablet Sidebar */}
      <aside className="app-sidebar" aria-label="Primary Navigation">
        <div className="brand-lockup">
          <PepoAvatar state={pepoState} variant={pepoVariant} accessory={pepoAccessory} size={42} darkMode={darkMode} />
          <div>
            <div className="brand-wordmark">
              kumepo<span className="dot">.</span>
            </div>
            <div style={{ fontSize: "0.73rem", color: "var(--km-text-secondary)" }}>
              {conn.mode === "local"
                ? "Local Mode (Offline)"
                : wsStatus === "connected"
                  ? "Self-Hosted · WS 实时在线"
                  : "Self-Hosted · HTTP 同步"}
            </div>
          </div>
        </div>

        <button className="km-btn km-btn-primary" onClick={() => setCaptureOpen(true)} style={{ width: "100%" }}>
          <Plus size={18} /> 快速记录 Capture
        </button>

        <nav style={{ display: "flex", flexDirection: "column", gap: 4 }}>
          {(
            [
              ["today", "今天 Today", Sparkles],
              ["inbox", `收件箱 Inbox (${items.length})`, Inbox],
              ["tasks", `任务 Tasks (${tasks.filter((t) => t.status !== "done").length})`, Check],
              ["projects", `项目 Projects (${projects.length})`, FolderKanban],
              ["agents", `Agent Hub (${devices.filter((d) => d.status === "online").length})`, Cpu],
              ["bugs", `Bug 中心 (${bugs.length})`, Bug],
              ["workspace", "工作空间 Workspace", Users],
              ["settings", "设置 Settings", Settings],
            ] as const
          ).map(([id, label, Icon]) => (
            <button key={id} className={`nav-item ${tab === id ? "active" : ""}`} onClick={() => setTab(id)}>
              <Icon size={18} />
              <span>{label}</span>
            </button>
          ))}
        </nav>

        <div style={{ marginTop: "auto", display: "flex", gap: 8 }}>
          <button
            className="km-btn"
            style={{ flex: 1 }}
            onClick={() => setDarkMode((d) => !d)}
            aria-label="Toggle Light/Dark Theme"
          >
            {darkMode ? <Sun size={16} /> : <Moon size={16} />}
            {darkMode ? "浅色" : "深色"}
          </button>
          {conn.mode === "self_hosted" && (
            <button className="km-btn" onClick={() => void refreshCloudWorkspace()} aria-label="Sync Now">
              <RefreshCw size={16} />
            </button>
          )}
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="app-main">
        {isOffline && (
          <div className="km-card km-card-compact" style={{ background: "var(--km-accent-peach)", marginBottom: 14, display: "flex", alignItems: "center", gap: 10 }}>
            <WifiOff size={18} />
            <strong>离线模式 Offline</strong> — 所有任务与记录保存在本地，恢复联网后增量同步。
          </div>
        )}

        {notice && (
          <div
            role="status"
            className="km-card km-card-compact"
            style={{
              marginBottom: 14,
              background:
                notice.kind === "error"
                  ? "var(--km-danger-surface)"
                  : notice.kind === "ok"
                    ? "var(--km-accent-green)"
                    : "var(--km-accent-blue)",
              color:
                notice.kind === "error"
                  ? "var(--km-danger-text)"
                  : notice.kind === "ok"
                    ? "var(--km-accent-green-text)"
                    : "var(--km-accent-blue-text)",
              fontWeight: 700,
            }}
          >
            {notice.text}
          </div>
        )}

        {/* TODAY TAB */}
        {tab === "today" && (
          <section>
            <div className="app-header">
              <div>
                <h1 style={{ margin: 0, fontSize: "1.65rem" }}>今天 Today</h1>
                <div style={{ color: "var(--km-text-secondary)", fontSize: "0.9rem" }}>
                  {new Date().toLocaleDateString("zh-CN", { weekday: "long", month: "long", day: "numeric" })} ·{" "}
                  {KUMEPO_BRAND.slogans.zhCN}
                </div>
              </div>
              <div style={{ display: "flex", gap: 8 }}>
                <button className="km-btn" onClick={() => setCompactMode((c) => !c)}>
                  {compactMode ? "舒适视图" : "紧凑视图"}
                </button>
                <button className="km-btn km-btn-lavender" onClick={() => setCaptureOpen(true)}>
                  <Mic size={16} /> 速记 / 截图 Bug
                </button>
              </div>
            </div>

            {showPepoDecor && (
              <div className="pepo-banner">
                <PepoAvatar state={pepoState} variant={pepoVariant} accessory={pepoAccessory} size={76} darkMode={darkMode} />
                <div style={{ flex: 1 }}>
                  <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
                    <strong>Pepo · {PEPO_STATE_LABELS[pepoState].zhCN}</strong>
                    <span className="km-badge km-badge-blue">
                      今日 {todayTasks.length} 项 · 延期 {overdueTasks.length} 项
                    </span>
                    {approvals.filter((a) => a.status === "pending").length > 0 && (
                      <span className="km-badge km-badge-peach">
                        <ShieldAlert size={13} /> 待审批 {approvals.filter((a) => a.status === "pending").length}
                      </span>
                    )}
                  </div>
                  <p style={{ margin: "6px 0 0", color: "var(--km-text-secondary)", fontSize: "0.9rem" }}>
                    Todo 引擎完全独立于 AI 与 Runner。随时离线记录，需要时再一键交给你授权电脑上的 Coding Agent。
                  </p>
                </div>
              </div>
            )}

            <form onSubmit={handleAddTask} className="km-card" style={{ marginBottom: 18, display: "flex", gap: 10, flexWrap: "wrap" }}>
              <input
                className="km-input"
                style={{ flex: "1 1 240px" }}
                placeholder="记一条今天要做的事…（回车直接保存）"
                value={newTaskTitle}
                onChange={(e) => setNewTaskTitle(e.target.value)}
              />
              <select
                className="km-select"
                style={{ width: 130 }}
                value={newTaskPriority}
                onChange={(e) => setNewTaskPriority(e.target.value as TaskPriority)}
                aria-label="Priority"
              >
                <option value="none">无优先级</option>
                <option value="low">低 Low</option>
                <option value="medium">中 Medium</option>
                <option value="high">高 High</option>
                <option value="urgent">紧急 Urgent</option>
              </select>
              <input
                type="date"
                className="km-input"
                style={{ width: 155 }}
                value={newTaskDueDate}
                onChange={(e) => setNewTaskDueDate(e.target.value)}
                aria-label="Due Date"
              />
              <button type="submit" className="km-btn km-btn-primary">
                <Plus size={17} /> 添加任务
              </button>
            </form>

            {filteredTasks.length === 0 ? (
              <div className="km-card" style={{ textAlign: "center", padding: "36px 20px" }}>
                <PepoAvatar state="idle" variant={pepoVariant} size={88} darkMode={darkMode} />
                <h3 style={{ marginBottom: 6 }}>今天还没有待办</h3>
                <p style={{ color: "var(--km-text-secondary)", marginTop: 0 }}>
                  输入第一条任务，或点击「快速记录」随时语音 / 粘贴截图。
                </p>
              </div>
            ) : (
              filteredTasks.map((task) => (
                <div
                  key={task.id}
                  className={`task-row ${task.status === "done" ? "done" : ""}`}
                  style={compactMode ? { padding: "9px 12px" } : undefined}
                >
                  <button
                    className={`task-check ${task.status === "done" ? "checked" : ""}`}
                    onClick={() => void handleToggleTask(task)}
                    aria-label={task.status === "done" ? "Mark incomplete" : "Mark complete"}
                  >
                    {task.status === "done" && <Check size={15} />}
                  </button>
                  <div style={{ flex: 1 }}>
                    <div
                      style={{
                        fontWeight: 700,
                        textDecoration: task.status === "done" ? "line-through" : "none",
                      }}
                    >
                      {task.title}
                    </div>
                    <div style={{ display: "flex", gap: 6, flexWrap: "wrap", marginTop: 4 }}>
                      {task.all_day_date && <span className="km-badge km-badge-blue">{task.all_day_date}</span>}
                      {task.priority !== "none" && <span className="km-badge km-badge-peach">{task.priority}</span>}
                      {task.tags.map((tag) => (
                        <span key={tag} className="km-badge km-badge-yellow">
                          #{tag}
                        </span>
                      ))}
                    </div>
                  </div>
                </div>
              ))
            )}
          </section>
        )}

        {/* INBOX TAB */}
        {tab === "inbox" && (
          <section>
            <div className="app-header">
              <h1 style={{ margin: 0 }}>收件箱 Inbox</h1>
              <button className="km-btn km-btn-primary" onClick={() => setCaptureOpen(true)}>
                <Plus size={16} /> 新建原始记录
              </button>
            </div>
            {items.length === 0 ? (
              <div className="km-card" style={{ textAlign: "center", padding: 32 }}>
                <PepoAvatar state="organizing" variant={pepoVariant} size={84} darkMode={darkMode} />
                <p style={{ color: "var(--km-text-secondary)" }}>收件箱空空如也。随时丢进来文字、语音转写、截图或链接。</p>
              </div>
            ) : (
              items.map((item) => {
                const draft = aiDraftByItem[item.id];
                return (
                  <div key={item.id} className="km-card" style={{ marginBottom: 12 }}>
                    <div style={{ display: "flex", justifyContent: "space-between", gap: 8, marginBottom: 6, flexWrap: "wrap" }}>
                      <span className="km-badge km-badge-yellow">
                        {item.source_type} · {item.intent_kind}
                      </span>
                      <div style={{ display: "flex", gap: 8, alignItems: "center" }}>
                        {conn.mode === "self_hosted" && (
                          <button className="km-btn km-btn-lavender" style={{ minHeight: 34, padding: "4px 12px" }} onClick={() => void handleOrganizeItem(item.id)}>
                            <Sparkles size={14} /> AI 整理为 Todo 草案
                          </button>
                        )}
                        <span style={{ fontSize: "0.8rem", color: "var(--km-text-muted)" }}>
                          {new Date(item.created_at).toLocaleString()}
                        </span>
                      </div>
                    </div>
                    <p style={{ margin: "6px 0", whiteSpace: "pre-wrap" }}>{item.original_text}</p>
                    {draft && (
                      <div style={{ marginTop: 10, padding: 12, borderRadius: 16, background: "var(--km-bg-subtle)", border: "1.5px solid var(--km-border-default)" }}>
                        <div style={{ fontWeight: 700, marginBottom: 6 }}>
                          AI 草案摘要：{draft.summary} {draft.is_mock && <span className="km-badge km-badge-peach">MOCK_TEST</span>}
                        </div>
                        {draft.suggestions.map((s, idx) => (
                          <div key={idx} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, padding: "6px 0", borderTop: "1px solid var(--km-border-default)" }}>
                            <div>
                              <strong>{s.title}</strong>
                              <div style={{ fontSize: "0.8rem", color: "var(--km-text-secondary)" }}>{s.description}</div>
                            </div>
                            <button className="km-btn km-btn-green" style={{ minHeight: 34, padding: "4px 12px" }} onClick={() => void handleAcceptSuggestion(item.id, s)}>
                              采纳创建 Todo
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })
            )}
          </section>
        )}

        {/* TASKS MULTI-VIEW TAB */}
        {tab === "tasks" && (
          <section>
            <div className="app-header">
              <h1 style={{ margin: 0 }}>任务视图 Tasks</h1>
              <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
                <input
                  className="km-input"
                  style={{ width: 200 }}
                  placeholder="搜索任务…"
                  value={taskSearch}
                  onChange={(e) => setTaskSearch(e.target.value)}
                />
                <button className="km-btn" onClick={() => setViewMode(viewMode === "list" ? "kanban" : "list")}>
                  {viewMode === "list" ? "看板视图 Kanban" : "列表视图 List"}
                </button>
                <button
                  className="km-btn"
                  onClick={() => exportFile("kumepo-tasks.md", exportTasksToMarkdown(tasks), "text/markdown")}
                >
                  <Download size={15} /> MD
                </button>
                <button
                  className="km-btn"
                  onClick={() => exportFile("kumepo-tasks.csv", exportTasksToCsv(tasks), "text/csv")}
                >
                  <Download size={15} /> CSV
                </button>
                <button
                  className="km-btn"
                  onClick={() => exportFile("kumepo-tasks.ics", exportTasksToICalendar(tasks), "text/calendar")}
                >
                  <Download size={15} /> iCal
                </button>
              </div>
            </div>

            {viewMode === "kanban" ? (
              <div className="kanban-grid">
                {(["inbox", "open", "in_progress", "done"] as const).map((colStatus) => (
                  <div key={colStatus} className="kanban-col">
                    <h3 style={{ marginTop: 0, textTransform: "uppercase", fontSize: "0.85rem" }}>{colStatus}</h3>
                    {filteredTasks
                      .filter((t) => t.status === colStatus)
                      .map((t) => (
                        <div key={t.id} className="km-card km-card-compact" style={{ marginBottom: 8 }}>
                          <div style={{ fontWeight: 700 }}>{t.title}</div>
                          <div style={{ fontSize: "0.78rem", color: "var(--km-text-secondary)", marginTop: 4 }}>
                            {t.priority} {t.all_day_date ? `· ${t.all_day_date}` : ""}
                          </div>
                        </div>
                      ))}
                  </div>
                ))}
              </div>
            ) : (
              filteredTasks.map((t) => (
                <div key={t.id} className={`task-row ${t.status === "done" ? "done" : ""}`}>
                  <button className={`task-check ${t.status === "done" ? "checked" : ""}`} onClick={() => void handleToggleTask(t)}>
                    {t.status === "done" && <Check size={15} />}
                  </button>
                  <div>
                    <div style={{ fontWeight: 700 }}>{t.title}</div>
                    <div style={{ fontSize: "0.82rem", color: "var(--km-text-secondary)" }}>
                      状态: {t.status} · 优先级: {t.priority}
                    </div>
                  </div>
                </div>
              ))
            )}
          </section>
        )}

        {/* PROJECTS TAB */}
        {tab === "projects" && (
          <section>
            <div className="app-header">
              <h1 style={{ margin: 0 }}>项目 Projects</h1>
              <button
                className="km-btn km-btn-primary"
                onClick={async () => {
                  const name = prompt("新项目名称 Project Name:");
                  if (!name?.trim()) return;
                  if (conn.mode === "self_hosted" && conn.workspaceId) {
                    await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/projects`, {
                      method: "POST",
                      body: JSON.stringify({ name: name.trim() }),
                    });
                    await refreshCloudWorkspace();
                  } else {
                    setProjects((p) => [...p, { id: makeLocalId("prj"), name: name.trim(), description: "", color_token: "accent.blue" }]);
                  }
                }}
              >
                <Plus size={16} /> 创建项目
              </button>
            </div>
            <div className="grid-2">
              {projects.map((p) => (
                <div key={p.id} className="km-card">
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
                    <h3 style={{ margin: "0 0 6px" }}>{p.name}</h3>
                    {conn.mode === "self_hosted" && (
                      <button className="km-btn" style={{ minHeight: 34, padding: "4px 10px" }} onClick={() => void handleCreateFeedbackLink(p.id)}>
                        生成公开反馈页
                      </button>
                    )}
                  </div>
                  <p style={{ margin: 0, color: "var(--km-text-secondary)", fontSize: "0.9rem" }}>
                    {p.description || "无描述"} · ID: <code>{p.id}</code>
                  </p>
                  {feedbackLinks[p.id] && (
                    <div style={{ marginTop: 8, fontSize: "0.82rem" }}>
                      公开反馈地址：<code>{feedbackLinks[p.id]}</code>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </section>
        )}

        {/* AGENT HUB TAB */}
        {tab === "agents" && (
          <section>
            <div className="app-header">
              <div>
                <h1 style={{ margin: 0 }}>Kumepo Hub · 远程 Agent 控制中心</h1>
                <div style={{ color: "var(--km-text-secondary)", fontSize: "0.88rem" }}>
                  所有 Coding Agent 与代码修改均运行在你授权的电脑 Runner，绝不在 Cloudflare 执行。
                </div>
              </div>
              <div style={{ display: "flex", gap: 8 }}>
                <button className="km-btn" onClick={() => setHighDensityLogs((v) => !v)}>
                  <Terminal size={15} /> {highDensityLogs ? "标准日志" : "高密度审查"}
                </button>
                <button className="km-btn km-btn-lavender" onClick={() => void handleGeneratePairing()}>
                  生成 Runner 配对码
                </button>
              </div>
            </div>

            {pairingOutput && (
              <div className="km-card" style={{ marginBottom: 16, background: "var(--km-accent-yellow)" }}>
                <strong>在你的电脑终端运行以配对 Runner（单次有效，5 分钟过期）：</strong>
                <pre className="km-terminal" style={{ marginTop: 8 }}>{pairingOutput}</pre>
              </div>
            )}

            {/* Pending Approvals */}
            {approvals.filter((a) => a.status === "pending").length > 0 && (
              <div className="km-card" style={{ marginBottom: 16, borderColor: "var(--km-danger-strong)" }}>
                <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: 8 }}>
                  <ShieldAlert size={18} /> 待人工审批 Tool Approvals
                </h3>
                {approvals
                  .filter((a) => a.status === "pending")
                  .map((a) => (
                    <div key={a.id} style={{ padding: "10px 0", borderTop: "1px solid var(--km-border-default)" }}>
                      <div>
                        <strong>{a.tool_name}</strong>{" "}
                        <span className="km-badge km-badge-danger">{a.risk_level}</span>
                      </div>
                      <pre className="km-terminal" style={{ margin: "8px 0" }}>{a.command_or_scope}</pre>
                      <div style={{ display: "flex", gap: 8 }}>
                        <button className="km-btn km-btn-green" onClick={() => void handleDecideApproval(a.id, "approve_once")}>
                          仅本次批准
                        </button>
                        <button className="km-btn km-btn-lavender" onClick={() => void handleDecideApproval(a.id, "approve_session")}>
                          本会话批准
                        </button>
                        <button className="km-btn km-btn-danger" onClick={() => void handleDecideApproval(a.id, "deny")}>
                          拒绝执行
                        </button>
                      </div>
                    </div>
                  ))}
              </div>
            )}

            <div className="grid-2" style={{ marginBottom: 16 }}>
              <div className="km-card">
                <h3 style={{ marginTop: 0 }}>已配对设备 Runners ({devices.length})</h3>
                {devices.length === 0 ? (
                  <p style={{ color: "var(--km-text-secondary)" }}>暂无配对设备。点击上方「生成 Runner 配对码」绑定你的电脑。</p>
                ) : (
                  devices.map((d) => (
                    <div key={d.id} style={{ padding: "8px 0", borderBottom: "1px solid var(--km-border-default)" }}>
                      <div style={{ display: "flex", justifyContent: "space-between" }}>
                        <strong>{d.name}</strong>
                        <span className={`km-badge ${d.status === "online" ? "km-badge-green" : "km-badge-peach"}`}>
                          {d.status}
                        </span>
                      </div>
                      <div style={{ fontSize: "0.8rem", color: "var(--km-text-secondary)" }}>
                        {d.platform} · 指纹 {d.device_fingerprint} · {d.agents.length} 个 Agent
                      </div>
                    </div>
                  ))
                )}
              </div>

              <div className="km-card">
                <h3 style={{ marginTop: 0 }}>派发远程 Agent 任务</h3>
                <div style={{ display: "flex", flexDirection: "column", gap: 10 }}>
                  <select className="km-select" value={dispatchProjectId} onChange={(e) => setDispatchProjectId(e.target.value)}>
                    <option value="">选择已授权项目…</option>
                    {projects.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                  <select className="km-select" value={dispatchAdapterId} onChange={(e) => setDispatchAdapterId(e.target.value)}>
                    <option value="codex">OpenAI Codex CLI</option>
                    <option value="claude_code">Claude Code CLI</option>
                    <option value="opencode">OpenCode (ACP)</option>
                    <option value="gemini_cli">Gemini CLI (ACP)</option>
                    <option value="acp_test">Kumepo ACP Test Agent [TEST]</option>
                  </select>
                  <textarea
                    className="km-textarea"
                    rows={3}
                    placeholder="描述你想让电脑上的 Agent 在隔离 Git Worktree 中执行的任务…"
                    value={dispatchPrompt}
                    onChange={(e) => setDispatchPrompt(e.target.value)}
                  />
                  <button className="km-btn km-btn-primary" onClick={() => void handleDispatchRun()}>
                    派发到 Runner
                  </button>
                </div>
              </div>
            </div>

            {/* Runs + Monospace Stream / Diff Inspector */}
            <div className="km-card">
              <h3 style={{ marginTop: 0 }}>执行记录与代码 Diff ({runs.length})</h3>
              {runs.map((r) => (
                <div key={r.id} style={{ padding: "10px 0", borderBottom: "1px solid var(--km-border-default)" }}>
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8 }}>
                    <div>
                      <strong>{r.adapter_id}</strong> · <span className="km-badge km-badge-blue">{r.status}</span>
                      <div style={{ fontSize: "0.88rem", marginTop: 4 }}>{r.prompt}</div>
                    </div>
                    <button className="km-btn" onClick={() => void handleLoadRunEvents(r.id)}>
                      查看日志 & Diff
                    </button>
                  </div>
                  {selectedRunId === r.id && (
                    <div style={{ marginTop: 10 }}>
                      <div className="km-terminal" style={highDensityLogs ? { fontSize: "0.75rem", lineHeight: 1.35 } : undefined}>
                        {selectedRunEvents.length === 0 ? (
                          <div>暂无事件日志</div>
                        ) : (
                          selectedRunEvents.map((ev) => (
                            <div key={ev.sequence}>
                              [{ev.sequence}] ({ev.kind}) {ev.text}
                              {ev.diff_unified && (
                                <pre style={{ margin: "6px 0" }}>
                                  {ev.diff_unified.split("\n").map((line, i) => (
                                    <span
                                      key={i}
                                      className={
                                        line.startsWith("+") && !line.startsWith("+++")
                                          ? "km-diff-add"
                                          : line.startsWith("-") && !line.startsWith("---")
                                            ? "km-diff-del"
                                            : undefined
                                      }
                                    >
                                      {line}
                                      {"\n"}
                                    </span>
                                  ))}
                                </pre>
                              )}
                            </div>
                          ))
                        )}
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </section>
        )}

        {/* BUG CENTER TAB */}
        {tab === "bugs" && (
          <section>
            <div className="app-header">
              <h1 style={{ margin: 0 }}>Bug 中心</h1>
              <button
                className="km-btn km-btn-peach"
                onClick={() => {
                  setCaptureKind("bug");
                  setCaptureOpen(true);
                }}
              >
                <Bug size={16} /> 截图报告 Bug
              </button>
            </div>
            {bugs.length === 0 ? (
              <div className="km-card" style={{ textAlign: "center", padding: 32 }}>
                <PepoAvatar state="verifying" variant={pepoVariant} size={84} darkMode={darkMode} />
                <p style={{ color: "var(--km-text-secondary)" }}>暂无 Bug 反馈。可截图上报或在项目内开启公开反馈页 `/f/:slug`。</p>
              </div>
            ) : (
              bugs.map((b) => (
                <div key={b.id} className="km-card" style={{ marginBottom: 12 }}>
                  <div style={{ display: "flex", justifyContent: "space-between", gap: 8, flexWrap: "wrap" }}>
                    <strong>{b.title}</strong>
                    <span className="km-badge km-badge-peach">{b.status}</span>
                  </div>
                  <p style={{ color: "var(--km-text-secondary)", whiteSpace: "pre-wrap" }}>{b.description}</p>
                  {conn.mode === "self_hosted" && (
                    <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginTop: 8 }}>
                      <button className="km-btn km-btn-lavender" style={{ minHeight: 36, padding: "4px 12px" }} onClick={() => void handleAnalyzeBug(b.id)}>
                        多模态 AI 分析
                      </button>
                      {b.analysis_json && (
                        <button className="km-btn km-btn-green" style={{ minHeight: 36, padding: "4px 12px" }} onClick={() => void handleAcceptBugDrafts(b.id)}>
                          采纳验证优先 Todo 链
                        </button>
                      )}
                      <button className="km-btn" style={{ minHeight: 36, padding: "4px 12px" }} onClick={() => void handleCheckBugDuplicates(b.id)}>
                        检查重复候选
                      </button>
                    </div>
                  )}
                  {bugDuplicates[b.id] && bugDuplicates[b.id]!.length > 0 && (
                    <div style={{ marginTop: 8, fontSize: "0.82rem", color: "var(--km-text-secondary)" }}>
                      疑似重复：{bugDuplicates[b.id]!.map((d) => `${d.title} (${Math.round(d.similarity_score * 100)}%)`).join(" / ")}
                    </div>
                  )}
                </div>
              ))
            )}
          </section>
        )}

        {/* WORKSPACE TAB */}
        {tab === "workspace" && (
          <section>
            <h1 style={{ marginTop: 0 }}>工作空间与实例连接</h1>
            <div className="grid-2">
              <div className="km-card">
                <h3 style={{ marginTop: 0 }}>连接自托管 Cloudflare Relay</h3>
                <p style={{ fontSize: "0.86rem", color: "var(--km-text-secondary)" }}>
                  每个实例 URL 拥有独立认证域与缓存隔离。支持本地模式或自己的 Cloudflare 免费套餐部署。
                </p>
                <div style={{ display: "flex", flexDirection: "column", gap: 10 }}>
                  <input className="km-input" placeholder="Backend URL (e.g. https://kumepo.xxx.workers.dev)" value={setupUrl} onChange={(e) => setSetupUrl(e.target.value)} />
                  <input className="km-input" placeholder="首次部署一次性 Bootstrap Token" type="password" value={bootstrapToken} onChange={(e) => setBootstrapToken(e.target.value)} />
                  <input className="km-input" placeholder="Owner 显示名" value={ownerName} onChange={(e) => setOwnerName(e.target.value)} />
                  <div style={{ display: "flex", gap: 8 }}>
                    <button className="km-btn km-btn-primary" onClick={() => void handleBootstrapClaim()}>
                      初始化 Owner 并连接
                    </button>
                    <button
                      className="km-btn"
                      onClick={() => {
                        const local: InstanceConnection = {
                          mode: "local",
                          backendUrl: "local://offline",
                          accessToken: null,
                          refreshToken: null,
                          workspaceId: "local_ws",
                          userName: "Local User",
                        };
                        setConn(local);
                        saveConnection(local);
                        showNotice("info", "Switched to 100% Local Offline Mode");
                      }}
                    >
                      切回纯本地模式
                    </button>
                  </div>
                </div>
              </div>

              <div className="km-card">
                <h3 style={{ marginTop: 0 }}>Cloudflare Free Plan 配额估算 & 协作操作</h3>
                {conn.mode === "self_hosted" && (
                  <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 10 }}>
                    <button className="km-btn km-btn-lavender" onClick={() => void handleCreateInvite()}>
                      生成团队邀请码
                    </button>
                    <button className="km-btn" onClick={() => void handleExportBackup()}>
                      <Download size={15} /> 导出完整 JSON 备份
                    </button>
                  </div>
                )}
                {inviteOutput && (
                  <div className="km-card km-card-compact" style={{ background: "var(--km-accent-yellow)", marginBottom: 10, fontSize: "0.84rem" }}>
                    <code>{inviteOutput}</code>
                  </div>
                )}
                <pre className="km-terminal">{JSON.stringify(usageSummary ?? { mode: conn.mode, free_tier: "Workers 100k/day, D1 5M reads / 100k writes" }, null, 2)}</pre>
              </div>
            </div>
          </section>
        )}

        {/* SETTINGS TAB */}
        {tab === "settings" && (
          <section>
            <h1 style={{ marginTop: 0 }}>设置 Settings</h1>
            <div className="grid-2">
              <form className="km-card" onSubmit={handleCreateProvider}>
                <h3 style={{ marginTop: 0 }}>配置自定义 AI Provider</h3>
                <p style={{ fontSize: "0.84rem", color: "var(--km-text-secondary)" }}>
                  Cloud Gateway 模式下 API Key 在 D1 中以 AES-256-GCM 密文保存，并在你的 Worker 中解密转发（非零知识 E2EE）。
                </p>
                <div style={{ display: "flex", flexDirection: "column", gap: 10 }}>
                  <input className="km-input" placeholder="显示名称 (e.g. OpenAI / Anthropic / DeepSeek)" value={provName} onChange={(e) => setProvName(e.target.value)} />
                  <select className="km-select" value={provLocation} onChange={(e) => setProvLocation(e.target.value as "cloud_gateway" | "device_only" | "runner_only")}>
                    <option value="cloud_gateway">Cloud Gateway（Cloudflare 加密转发）</option>
                    <option value="device_only">Device Only（仅本机密钥库）</option>
                    <option value="runner_only">Runner Only（仅本地电脑/Ollama）</option>
                  </select>
                  <select className="km-select" value={provProtocol} onChange={(e) => setProvProtocol(e.target.value)}>
                    <option value="openai_chat">OpenAI Chat Completions</option>
                    <option value="openai_responses">OpenAI Responses</option>
                    <option value="anthropic_messages">Anthropic Messages</option>
                    <option value="gemini_generate">Google Gemini</option>
                    <option value="openai_compatible">OpenAI-Compatible 中转</option>
                    <option value="mock_test">Mock Test Provider [TEST ONLY]</option>
                  </select>
                  <input className="km-input" placeholder="Base URL (HTTPS)" value={provBaseUrl} onChange={(e) => setProvBaseUrl(e.target.value)} />
                  <input className="km-input" placeholder="默认 Model ID" value={provModel} onChange={(e) => setProvModel(e.target.value)} />
                  <input className="km-input" type="password" placeholder="API Key（保存后仅显示掩码，绝不回传明文）" value={provApiKey} onChange={(e) => setProvApiKey(e.target.value)} />
                  <label style={{ display: "flex", alignItems: "center", gap: 8 }}>
                    <input type="checkbox" checked={provVision} onChange={(e) => setProvVision(e.target.checked)} />
                    支持图片视觉分析 (Vision)
                  </label>
                  <button type="submit" className="km-btn km-btn-primary">保存 Provider</button>
                </div>

                {providers.length > 0 && (
                  <div style={{ marginTop: 14 }}>
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, marginBottom: 6 }}>
                      <strong>已配置 Providers ({providers.length})</strong>
                      <button
                        type="button"
                        className="km-btn"
                        style={{ minHeight: 34, padding: "4px 10px" }}
                        onClick={async () => {
                          if (!conn.workspaceId) return;
                          try {
                            const r = await apiRequest<{ rotated: number; target_version: string }>(
                              conn,
                              `/api/v1/workspaces/${conn.workspaceId}/providers/rotate-keys`,
                              { method: "POST" },
                            );
                            showNotice("ok", `密钥轮换完成：已重加密 ${r.rotated} 条凭证至 ${r.target_version}`);
                          } catch (err) {
                            showNotice("error", err instanceof Error ? err.message : "密钥轮换失败");
                          }
                        }}
                      >
                        轮换加密主密钥
                      </button>
                    </div>
                    {providers.map((p) => (
                      <div key={p.id} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, fontSize: "0.85rem", padding: "6px 0", borderBottom: "1px solid var(--km-border-default)" }}>
                        <div>
                          <input
                            type="radio"
                            name="active_provider"
                            checked={(selectedProviderId || providers[0]?.id) === p.id}
                            onChange={() => setSelectedProviderId(p.id)}
                            style={{ marginRight: 6 }}
                          />
                          {p.display_name} ({p.protocol}) · {p.default_model} · Key: <code>{p.key_hint ?? "none"}</code>
                        </div>
                        <button
                          type="button"
                          className="km-btn"
                          style={{ minHeight: 32, padding: "2px 10px", fontSize: "0.78rem" }}
                          onClick={async () => {
                            if (!conn.workspaceId) return;
                            try {
                              const r = await apiRequest<{ ok: boolean; model_used: string }>(
                                conn,
                                `/api/v1/workspaces/${conn.workspaceId}/providers/${p.id}/test`,
                                { method: "POST" },
                              );
                              showNotice("ok", `连通性测试成功：${r.model_used}`);
                            } catch (err) {
                              showNotice("error", err instanceof Error ? err.message : "连通性测试失败");
                            }
                          }}
                        >
                          测试连接
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </form>

              <div className="km-card">
                <h3 style={{ marginTop: 0 }}>Pepo 小熊装饰与主题（可选）</h3>
                <div style={{ display: "flex", alignItems: "center", gap: 16, marginBottom: 14 }}>
                  <PepoAvatar state="celebrating" variant={pepoVariant} accessory={pepoAccessory} size={96} darkMode={darkMode} />
                  <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
                    <label style={{ display: "flex", alignItems: "center", gap: 8 }}>
                      <input type="checkbox" checked={showPepoDecor} onChange={(e) => setShowPepoDecor(e.target.checked)} />
                      在首页展示 Pepo 助手卡片
                    </label>
                    <select className="km-select" value={pepoVariant} onChange={(e) => setPepoVariant(e.target.value as PepoVariant)}>
                      <option value="cream">奶油小熊 Cream</option>
                      <option value="lavender">浅雾紫 Lavender</option>
                      <option value="mint">薄荷绿 Mint</option>
                      <option value="sky">云朵蓝 Sky</option>
                      <option value="peach">蜜桃粉 Peach</option>
                    </select>
                    <select className="km-select" value={pepoAccessory} onChange={(e) => setPepoAccessory(e.target.value as "none" | "scarf" | "glasses" | "beret")}>
                      <option value="none">无配饰</option>
                      <option value="scarf">紫色小围巾</option>
                      <option value="glasses">圆框眼镜</option>
                      <option value="beret">画家贝雷帽</option>
                    </select>
                  </div>
                </div>
                <p style={{ fontSize: "0.82rem", color: "var(--km-text-secondary)" }}>
                  版本 0.1.0 · License: PolyForm-Noncommercial-1.0.0（非商业免费，源码开放）。
                </p>
              </div>
            </div>
          </section>
        )}
      </main>

      {/* Mobile Bottom Navigation */}
      <nav className="mobile-bottom-nav" aria-label="Mobile Navigation">
        <button className={`mobile-nav-btn ${tab === "today" ? "active" : ""}`} onClick={() => setTab("today")}>
          <Sparkles size={20} /> 今天
        </button>
        <button className={`mobile-nav-btn ${tab === "inbox" ? "active" : ""}`} onClick={() => setTab("inbox")}>
          <Inbox size={20} /> 收件箱
        </button>
        <button className="km-btn km-btn-primary" style={{ borderRadius: 999, padding: "8px 16px" }} onClick={() => setCaptureOpen(true)} aria-label="Quick Capture">
          <Plus size={20} />
        </button>
        <button className={`mobile-nav-btn ${tab === "projects" ? "active" : ""}`} onClick={() => setTab("projects")}>
          <FolderKanban size={20} /> 项目
        </button>
        <button className={`mobile-nav-btn ${tab === "agents" ? "active" : ""}`} onClick={() => setTab("agents")}>
          <Cpu size={20} /> Agent
        </button>
      </nav>

      {/* Quick Capture / Multimodal Bug Sheet */}
      {captureOpen && (
        <div className="modal-backdrop" onClick={() => setCaptureOpen(false)}>
          <div className="modal-sheet" onClick={(e) => e.stopPropagation()} role="dialog" aria-label="Quick Capture">
            <div style={{ display: "flex", alignItems: "center", gap: 12, marginBottom: 14 }}>
              <PepoAvatar state={isRecording ? "recording" : "organizing"} variant={pepoVariant} size={56} darkMode={darkMode} />
              <div>
                <h2 style={{ margin: 0, fontSize: "1.2rem" }}>快速记录 · 文字 / 语音 / 截图 Bug</h2>
                <div style={{ fontSize: "0.82rem", color: "var(--km-text-secondary)" }}>
                  先安全持久化原始记录，离线也不丢；截图自动压缩并移除 EXIF 隐私信息。
                </div>
              </div>
            </div>

            <div style={{ display: "flex", gap: 8, marginBottom: 10, flexWrap: "wrap" }}>
              {(
                [
                  ["auto", "自动分类"],
                  ["todo", "待办 Todo"],
                  ["idea", "灵感 Idea"],
                  ["bug", "报告 Bug"],
                ] as const
              ).map(([k, lbl]) => (
                <button
                  key={k}
                  className={`km-btn ${captureKind === k ? "km-btn-lavender" : ""}`}
                  onClick={() => setCaptureKind(k)}
                >
                  {lbl}
                </button>
              ))}
            </div>

            <textarea
              className="km-textarea"
              rows={4}
              placeholder="随手写下灵感、待办，或粘贴截图并描述 Bug（例如：折叠屏展开以后按钮挡住输入框…）"
              value={captureText}
              onChange={(e) => setCaptureText(e.target.value)}
            />

            <div style={{ display: "flex", gap: 10, alignItems: "center", marginTop: 12, flexWrap: "wrap" }}>
              <label className="km-btn" style={{ cursor: "pointer" }}>
                <Upload size={16} /> 选择截图（自动去 EXIF）
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  style={{ display: "none" }}
                  onChange={async (e) => {
                    const f = e.target.files?.[0];
                    if (!f) return;
                    const compressed = await compressImageAndStripExif(f);
                    setCaptureScreenshot(compressed);
                  }}
                />
              </label>
              <button
                type="button"
                className={`km-btn ${isRecording ? "km-btn-danger" : "km-btn-peach"}`}
                onClick={() => setIsRecording((r) => !r)}
              >
                <Mic size={16} /> {isRecording ? "停止录音指示" : "语音记录"}
              </button>
              <select
                className="km-select"
                style={{ width: 170 }}
                value={captureProjectId}
                onChange={(e) => setCaptureProjectId(e.target.value)}
              >
                <option value="">个人收件箱（稍后选项目）</option>
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            {captureScreenshot && (
              <div style={{ marginTop: 10, fontSize: "0.84rem" }}>
                <span className="km-badge km-badge-green">
                  已压缩截图：{captureScreenshot.filename} ({Math.round(captureScreenshot.size_bytes / 1024)} KiB, EXIF 已清除)
                </span>
              </div>
            )}

            <div style={{ display: "flex", justifyContent: "flex-end", gap: 10, marginTop: 18 }}>
              <button className="km-btn" onClick={() => setCaptureOpen(false)}>取消</button>
              <button className="km-btn km-btn-primary" onClick={() => void handleSaveCapture()}>
                保存记录
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
