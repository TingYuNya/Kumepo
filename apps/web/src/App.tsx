import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Bug,
  Check,
  ChevronsUpDown,
  Copy,
  Cpu,
  Download,
  Ellipsis,
  FileText,
  FolderKanban,
  Image as ImageIcon,
  Inbox,
  ListTodo,
  Mic,
  Moon,
  Plus,
  RefreshCw,
  Rows3,
  Search,
  Settings,
  ShieldAlert,
  Sparkles,
  Sun,
  Terminal,
  Upload,
  Users,
  WifiOff,
  X,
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
import { DesktopRunnerPanel } from "./components/DesktopRunnerPanel.js";
import { KumepoAppIcon, PepoAvatar } from "./components/PepoAvatar.js";
import { TaskRow, priorityLabel, taskStatusLabel } from "./components/TaskRow.js";
import {
  EmptyState,
  ErrorState,
  Field,
  SectionHeader,
  SkeletonRows,
  StatusBadge,
  bugStatusTone,
  deviceTone,
  riskTone,
  runStatusTone,
} from "./components/ui.js";
import {
  apiRequest,
  compressImageAndStripExif,
  getInstanceCacheKey,
  loadConnection,
  onConnectionChange,
  saveConnection,
  type InstanceConnection,
} from "./lib/api.js";
import {
  enqueueOutboxEntry,
  flushOfflineOutbox,
  loadOutbox,
  mergeBugsWithOutbox,
  mergeItemsWithOutbox,
  mergeTasksWithOutbox,
  saveOfflineMedia,
  type OutboxEntry,
} from "./lib/offline-queue.js";
import {
  ALL_REFRESH_SCOPES,
  ScopedRefreshCoalescer,
  applyApprovalDecisionEnvelope,
  applyApprovalRequestEnvelope,
  applyPresenceEnvelope,
  applyRunEventBatchEnvelope,
  applyTaskClaimedEnvelope,
  scopesForSyncChangedEnvelope,
  type RefreshScope,
} from "./lib/realtime-sync.js";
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
  pending_sync?: boolean;
  local_screenshot_name?: string;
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
  pending_sync?: boolean;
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

type RunEvent = { sequence: number; kind: string; text?: string; diff_unified?: string };

function makeLocalId(prefix: string): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 10)}${Date.now().toString(36)}`;
}

function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString("zh-CN", { month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit" });
}

function formatRelative(iso: string | null | undefined): string {
  if (!iso) return "从未";
  const d = new Date(iso).getTime();
  if (Number.isNaN(d)) return iso;
  const diff = Math.round((Date.now() - d) / 1000);
  if (diff < 45) return "刚刚";
  if (diff < 3600) return `${Math.round(diff / 60)} 分钟前`;
  if (diff < 86400) return `${Math.round(diff / 3600)} 小时前`;
  return formatDateTime(iso);
}

const PAGE_META: Record<TabId, { title: string; subtitle?: string }> = {
  today: { title: "今天" },
  inbox: { title: "收件箱", subtitle: "原始记录先安全保存，再由你决定是否整理为 Todo。" },
  tasks: { title: "任务" },
  projects: { title: "项目" },
  agents: { title: "Agent Hub", subtitle: "Coding Agent 与代码修改只在你授权的电脑（Kumepo Runner）上执行，Cloudflare 仅负责中继。" },
  bugs: { title: "Bug 中心" },
  workspace: { title: "工作空间", subtitle: "每个实例 URL 拥有独立认证域与本地缓存。" },
  settings: { title: "设置" },
};

export const App: React.FC = () => {
  const [conn, setConn] = useState<InstanceConnection>(() => loadConnection());
  const [tab, setTab] = useState<TabId>("today");
  const [darkMode, setDarkMode] = useState<boolean>(() => {
    // `?theme=dark|light` overrides the saved preference (handy for links & visual QA).
    const q = typeof window !== "undefined" ? new URLSearchParams(window.location.search).get("theme") : null;
    if (q === "dark" || q === "light") return q === "dark";
    return localStorage.getItem("kumepo:theme") === "dark";
  });
  const [compactMode, setCompactMode] = useState<boolean>(false);
  const [highDensityLogs, setHighDensityLogs] = useState<boolean>(false);
  const [showPepoDecor, setShowPepoDecor] = useState<boolean>(true);
  const [pepoVariant, setPepoVariant] = useState<PepoVariant>("cream");
  const [pepoAccessory, setPepoAccessory] = useState<"none" | "scarf" | "glasses" | "beret">("none");
  const [viewMode, setViewMode] = useState<"list" | "kanban">("list");
  const [isOffline, setIsOffline] = useState<boolean>(() => typeof navigator !== "undefined" && !navigator.onLine);
  const [notice, setNotice] = useState<{ kind: "info" | "error" | "ok"; text: string } | null>(null);
  const [moreOpen, setMoreOpen] = useState<boolean>(false);

  // Sync status (truthful — derived from real request outcomes only)
  const [syncState, setSyncState] = useState<"idle" | "loading" | "ok" | "error">("idle");
  const [syncError, setSyncError] = useState<string | null>(null);
  const [lastSyncedAt, setLastSyncedAt] = useState<string | null>(null);
  const [hasLoadedCloud, setHasLoadedCloud] = useState<boolean>(false);
  const [tasksNextCursor, setTasksNextCursor] = useState<string | null>(null);
  const [tasksHasMore, setTasksHasMore] = useState<boolean>(false);
  const [loadingMoreTasks, setLoadingMoreTasks] = useState<boolean>(false);
  const [pendingOutboxCount, setPendingOutboxCount] = useState<number>(() => loadOutbox(conn.backendUrl).length);

  // Domain state (persisted locally for Local Mode / Offline-First)
  const cacheTasksKey = getInstanceCacheKey(conn.backendUrl, "tasks");
  const cacheItemsKey = getInstanceCacheKey(conn.backendUrl, "items");
  const cacheProjectsKey = getInstanceCacheKey(conn.backendUrl, "projects");

  const [tasks, setTasks] = useState<Task[]>(() => {
    try {
      const saved = localStorage.getItem(cacheTasksKey);
      const cached = saved ? (JSON.parse(saved) as Task[]) : [];
      return mergeTasksWithOutbox(cached, loadOutbox(conn.backendUrl));
    } catch {
      return [];
    }
  });
  const [items, setItems] = useState<CaptureItem[]>(() => {
    try {
      const saved = localStorage.getItem(cacheItemsKey);
      const cached = saved ? (JSON.parse(saved) as CaptureItem[]) : [];
      return mergeItemsWithOutbox(cached, loadOutbox(conn.backendUrl));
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
  const [selectedRunEvents, setSelectedRunEvents] = useState<RunEvent[]>([]);
  const [selectedRunId, setSelectedRunId] = useState<string | null>(null);
  const [runEventsLoading, setRunEventsLoading] = useState<boolean>(false);
  const [runEventsError, setRunEventsError] = useState<string | null>(null);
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
  const [busyKey, setBusyKey] = useState<string | null>(null);

  // Quick Capture modal state
  const [captureOpen, setCaptureOpen] = useState<boolean>(false);
  const [captureText, setCaptureText] = useState<string>("");
  const [captureKind, setCaptureKind] = useState<"auto" | "todo" | "idea" | "bug">("auto");
  const [captureProjectId, setCaptureProjectId] = useState<string>("");
  const [captureScreenshot, setCaptureScreenshot] = useState<{ filename: string; mime_type: string; data_base64: string; size_bytes: number } | null>(null);
  const [isRecording, setIsRecording] = useState<boolean>(false);
  const [captureDragOver, setCaptureDragOver] = useState<boolean>(false);

  // Quick Add Task inline state
  const [newTaskTitle, setNewTaskTitle] = useState<string>("");
  const [newTaskPriority, setNewTaskPriority] = useState<TaskPriority>("medium");
  const [newTaskDueDate, setNewTaskDueDate] = useState<string>(() => new Date().toISOString().slice(0, 10));
  const [taskSearch, setTaskSearch] = useState<string>("");

  // Inline project creation
  const [newProjectName, setNewProjectName] = useState<string>("");
  const projectInputRef = useRef<HTMLInputElement | null>(null);

  // Self-hosted setup / onboarding state
  const [setupUrl, setSetupUrl] = useState<string>(conn.backendUrl);
  const [bootstrapToken, setBootstrapToken] = useState<string>("");
  const [ownerName, setOwnerName] = useState<string>("");
  const [pairingOutput, setPairingOutput] = useState<string>("");

  // Dispatch Agent form state
  const [dispatchProjectId, setDispatchProjectId] = useState<string>("");
  const [dispatchAdapterId, setDispatchAdapterId] = useState<string>("codex");
  const [dispatchPrompt, setDispatchPrompt] = useState<string>("");
  const dispatchPromptRef = useRef<HTMLTextAreaElement | null>(null);

  // Provider form state
  const [provName, setProvName] = useState<string>("");
  const [provProtocol, setProvProtocol] = useState<string>("openai_compatible");
  const [provBaseUrl, setProvBaseUrl] = useState<string>("https://api.openai.com/v1");
  const [provModel, setProvModel] = useState<string>("gpt-4o-mini");
  const [provApiKey, setProvApiKey] = useState<string>("");
  const [provLocation, setProvLocation] = useState<"cloud_gateway" | "device_only" | "runner_only">("cloud_gateway");
  const [provVision, setProvVision] = useState<boolean>(true);

  const quickAddRef = useRef<HTMLInputElement | null>(null);
  const connRef = useRef<InstanceConnection>(conn);
  useEffect(() => {
    connRef.current = conn;
  }, [conn]);

  const selectedRunIdRef = useRef<string | null>(null);
  useEffect(() => {
    selectedRunIdRef.current = selectedRunId;
  }, [selectedRunId]);

  const tasksNextCursorRef = useRef<string | null>(null);
  useEffect(() => {
    tasksNextCursorRef.current = tasksNextCursor;
  }, [tasksNextCursor]);

  const refreshCoalescerRef = useRef<ScopedRefreshCoalescer | null>(null);

  // Stay synced when apiRequest automatically rotates expired access/refresh tokens in the background
  useEffect(() => {
    return onConnectionChange((updated) => {
      setConn((prev) => {
        if (
          prev.mode === updated.mode &&
          prev.backendUrl === updated.backendUrl &&
          prev.workspaceId === updated.workspaceId &&
          prev.accessToken === updated.accessToken &&
          prev.refreshToken === updated.refreshToken
        ) {
          return prev;
        }
        return updated;
      });
    });
  }, []);

  useEffect(() => {
    setPendingOutboxCount(loadOutbox(conn.backendUrl).length);
  }, [conn.backendUrl]);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", darkMode ? "dark" : "light");
    localStorage.setItem("kumepo:theme", darkMode ? "dark" : "light");
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", darkMode ? "#171412" : "#FFFBF6");
  }, [darkMode]);

  useEffect(() => {
    const onOnline = () => {
      setIsOffline(false);
      const active = connRef.current;
      if (active.mode === "self_hosted" && active.accessToken && active.workspaceId) {
        void refreshCloudScopes(["tasks", "items", "bugs"], active);
      }
    };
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

  // Close overlays with Escape
  useEffect(() => {
    if (!captureOpen && !moreOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setCaptureOpen(false);
        setMoreOpen(false);
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [captureOpen, moreOpen]);

  const showNotice = (kind: "info" | "error" | "ok", text: string) => {
    setNotice({ kind, text });
    setTimeout(() => setNotice((prev) => (prev?.text === text ? null : prev)), 5000);
  };

  const copyText = async (text: string, label = "已复制到剪贴板") => {
    try {
      await navigator.clipboard.writeText(text);
      showNotice("ok", label);
    } catch {
      showNotice("error", "无法访问剪贴板，请手动复制");
    }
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

  const isCloud = conn.mode === "self_hosted" && !!conn.accessToken && !!conn.workspaceId;

  /**
   * Fetches ONLY the requested workspace scopes (instead of all 9 endpoints on every event),
   * flushes any pending offline outbox first, and preserves still-unsynced local tasks/items/bugs.
   */
  const refreshCloudScopes = async (
    scopes: Iterable<RefreshScope>,
    activeConn = connRef.current,
    opts: { showLoading?: boolean } = {},
  ) => {
    if (activeConn.mode !== "self_hosted" || !activeConn.accessToken || !activeConn.workspaceId) return;
    const scopeSet = new Set(scopes);
    if (scopeSet.size === 0) return;

    const showLoading = opts.showLoading ?? scopeSet.size >= ALL_REFRESH_SCOPES.length;
    if (showLoading) setSyncState("loading");

    try {
      const ws = activeConn.workspaceId;

      // Flush pending offline outbox BEFORE pulling fresh cloud state so local offline edits are confirmed first!
      const preOutboxCount = loadOutbox(activeConn.backendUrl).length;
      if (preOutboxCount > 0 && (typeof navigator === "undefined" || navigator.onLine)) {
        const flushed = await flushOfflineOutbox(activeConn);
        setPendingOutboxCount(flushed.remainingCount);
        if (flushed.flushedCount > 0) {
          if (flushed.flushedTaskIds.length > 0) scopeSet.add("tasks");
          if (flushed.flushedCaptures > 0) {
            scopeSet.add("items");
            scopeSet.add("bugs");
          }
          showNotice("ok", `已同步 ${flushed.flushedCount} 项离线修改到云端`);
        }
      }

      const reqs: Promise<void>[] = [];
      if (scopeSet.has("tasks")) {
        reqs.push(
          apiRequest<{ tasks: Task[]; next_cursor?: string | null; has_more?: boolean }>(
            activeConn,
            `/api/v1/workspaces/${ws}/tasks?limit=250`,
          ).then((tRes) => {
            const currentOutbox = loadOutbox(activeConn.backendUrl);
            setPendingOutboxCount(currentOutbox.length);
            setTasks(mergeTasksWithOutbox(tRes.tasks, currentOutbox));
            setTasksNextCursor(tRes.next_cursor ?? null);
            setTasksHasMore(Boolean(tRes.has_more));
          }),
        );
      }
      if (scopeSet.has("items")) {
        reqs.push(
          apiRequest<{ items: CaptureItem[] }>(activeConn, `/api/v1/workspaces/${ws}/items`).then((iRes) => {
            const currentOutbox = loadOutbox(activeConn.backendUrl);
            setItems(mergeItemsWithOutbox(iRes.items, currentOutbox));
          }),
        );
      }
      if (scopeSet.has("projects")) {
        reqs.push(
          apiRequest<{ projects: ProjectItem[] }>(activeConn, `/api/v1/workspaces/${ws}/projects`).then((pRes) => {
            setProjects(pRes.projects);
          }),
        );
      }
      if (scopeSet.has("devices")) {
        reqs.push(
          apiRequest<{ devices: RunnerDevice[] }>(activeConn, `/api/v1/workspaces/${ws}/devices`).then((dRes) => {
            setDevices(dRes.devices);
          }),
        );
      }
      if (scopeSet.has("runs")) {
        reqs.push(
          apiRequest<{ runs: AgentRunItem[] }>(activeConn, `/api/v1/workspaces/${ws}/runs`).then((rRes) => {
            setRuns(rRes.runs);
          }),
        );
      }
      if (scopeSet.has("approvals")) {
        reqs.push(
          apiRequest<{ approvals: ApprovalItem[] }>(activeConn, `/api/v1/workspaces/${ws}/approvals`).then((aRes) => {
            setApprovals(aRes.approvals);
          }),
        );
      }
      if (scopeSet.has("bugs")) {
        reqs.push(
          apiRequest<{ bugs: BugItem[] }>(activeConn, `/api/v1/workspaces/${ws}/bugs`).then((bRes) => {
            const currentOutbox = loadOutbox(activeConn.backendUrl);
            setBugs(mergeBugsWithOutbox(bRes.bugs, currentOutbox));
          }),
        );
      }
      if (scopeSet.has("providers")) {
        reqs.push(
          apiRequest<{ providers: ProviderItem[] }>(activeConn, `/api/v1/workspaces/${ws}/providers`)
            .catch(() => ({ providers: [] }))
            .then((prvRes) => setProviders(prvRes.providers)),
        );
      }
      if (scopeSet.has("usage")) {
        reqs.push(
          apiRequest<Record<string, unknown>>(activeConn, `/api/v1/workspaces/${ws}/usage`)
            .catch(() => null)
            .then((uRes) => setUsageSummary(uRes)),
        );
      }

      await Promise.all(reqs);
      setSyncState("ok");
      setSyncError(null);
      if (scopeSet.size >= ALL_REFRESH_SCOPES.length) {
        setHasLoadedCloud(true);
      }
      setLastSyncedAt(new Date().toISOString());
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Failed to sync workspace";
      if (showLoading) {
        setSyncState("error");
        setSyncError(msg);
        showNotice("error", msg);
      }
    }
  };

  const refreshCloudWorkspace = async (activeConn = connRef.current) => {
    await refreshCloudScopes(ALL_REFRESH_SCOPES, activeConn, { showLoading: true });
  };

  const handleLoadMoreTasks = async () => {
    const activeConn = connRef.current;
    const cursor = tasksNextCursorRef.current;
    if (
      activeConn.mode !== "self_hosted" ||
      !activeConn.accessToken ||
      !activeConn.workspaceId ||
      !cursor ||
      loadingMoreTasks
    ) {
      return;
    }
    setLoadingMoreTasks(true);
    try {
      const res = await apiRequest<{ tasks: Task[]; next_cursor?: string | null; has_more?: boolean }>(
        activeConn,
        `/api/v1/workspaces/${activeConn.workspaceId}/tasks?limit=250&cursor=${encodeURIComponent(cursor)}`,
      );
      const currentOutbox = loadOutbox(activeConn.backendUrl);
      setTasks((prev) => mergeTasksWithOutbox([...prev, ...res.tasks], currentOutbox));
      setTasksNextCursor(res.next_cursor ?? null);
      setTasksHasMore(Boolean(res.has_more));
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "加载更多任务失败");
    } finally {
      setLoadingMoreTasks(false);
    }
  };

  const hasCloudAuth = Boolean(conn.accessToken);

  useEffect(() => {
    setHasLoadedCloud(false);
    setSyncError(null);
    setSyncState("idle");
    setTasksNextCursor(null);
    setTasksHasMore(false);

    if (conn.mode === "self_hosted" && hasCloudAuth && conn.workspaceId) {
      const coalescer = new ScopedRefreshCoalescer(async (dirtyScopes) => {
        await refreshCloudScopes(dirtyScopes, connRef.current, { showLoading: false });
      }, 800);
      refreshCoalescerRef.current = coalescer;

      void refreshCloudWorkspace(connRef.current);

      const wsClient = new KumepoWebSocketClient(
        () => connRef.current,
        (env) => {
          if (env.type === "presence") {
            setDevices((prev) => {
              const res = applyPresenceEnvelope(prev, env);
              if (res.scopesToRefresh.length > 0) coalescer.schedule(res.scopesToRefresh);
              return res.devices;
            });
          } else if (env.type === "run.event.batch") {
            let nextScopes: RefreshScope[] = [];
            setRuns((prevRuns) => {
              const res = applyRunEventBatchEnvelope(prevRuns, selectedRunIdRef.current, [], env);
              nextScopes = res.scopesToRefresh;
              return res.runs;
            });
            if (selectedRunIdRef.current && (env.run_id ?? env.payload.run_id) === selectedRunIdRef.current) {
              const incoming = Array.isArray(env.payload.events) ? (env.payload.events as RunEvent[]) : [];
              if (incoming.length > 0) {
                setSelectedRunEvents((prev) => {
                  const seen = new Set(prev.map((e) => e.sequence));
                  return [...prev, ...incoming.filter((e) => !seen.has(e.sequence))];
                });
              }
            }
            if (nextScopes.length > 0) coalescer.schedule(nextScopes);
          } else if (env.type === "task.claimed") {
            setRuns((prev) => {
              const res = applyTaskClaimedEnvelope(prev, env);
              if (res.scopesToRefresh.length > 0) coalescer.schedule(res.scopesToRefresh);
              return res.runs;
            });
          } else if (env.type === "approval.request") {
            setApprovals((prev) => {
              const res = applyApprovalRequestEnvelope(prev, env);
              if (res.scopesToRefresh.length > 0) coalescer.schedule(res.scopesToRefresh);
              return res.approvals;
            });
          } else if (env.type === "approval.decision") {
            setApprovals((prev) => {
              const res = applyApprovalDecisionEnvelope(prev, env);
              if (res.scopesToRefresh.length > 0) coalescer.schedule(res.scopesToRefresh);
              return res.approvals;
            });
          } else if (env.type === "sync.changed") {
            coalescer.schedule(scopesForSyncChangedEnvelope(env));
          }
        },
        (st) => setWsStatus(st),
      );
      wsClient.start();
      return () => {
        wsClient.stop();
        coalescer.dispose();
        refreshCoalescerRef.current = null;
      };
    } else {
      setWsStatus("disconnected");
    }
  }, [conn.mode, conn.backendUrl, conn.workspaceId, hasCloudAuth]);

  const handleOrganizeItem = async (itemId: string) => {
    const pid = selectedProviderId || providers[0]?.id;
    if (!conn.workspaceId || !pid) {
      showNotice("error", "请先在「设置」中配置至少一个 AI Provider（或 Mock Test Provider）");
      return;
    }
    setBusyKey(`organize:${itemId}`);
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
    } finally {
      setBusyKey(null);
    }
  };

  const handleAcceptSuggestion = async (itemId: string, s: { title: string; description: string; priority: string | null; tags: string[] }) => {
    if (!conn.workspaceId) return;
    try {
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
      await refreshCloudScopes(["tasks", "items"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "创建 Todo 失败");
    }
  };

  const handleAnalyzeBug = async (bugId: string) => {
    const pid = selectedProviderId || providers[0]?.id;
    if (!conn.workspaceId || !pid) {
      showNotice("error", "请先配置支持视觉的 AI Provider");
      return;
    }
    setBusyKey(`analyze:${bugId}`);
    try {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/analyze`, {
        method: "POST",
        body: JSON.stringify({ provider_id: pid }),
      });
      showNotice("ok", "多模态 Bug 分析完成，已生成验证优先 Todo 草案");
      await refreshCloudScopes(["bugs"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Bug 分析失败");
    } finally {
      setBusyKey(null);
    }
  };

  const handleAcceptBugDrafts = async (bugId: string) => {
    if (!conn.workspaceId) return;
    try {
      const res = await apiRequest<{ created_task_ids: string[] }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/accept-drafts`,
        { method: "POST" },
      );
      showNotice("ok", `已采纳并创建 ${res.created_task_ids.length} 条带依赖关系的验证/修复 Todo`);
      await refreshCloudScopes(["tasks", "bugs"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "采纳草案失败");
    }
  };

  const handleCheckBugDuplicates = async (bugId: string) => {
    if (!conn.workspaceId) return;
    try {
      const res = await apiRequest<{ candidates: Array<{ bug_id: string; title: string; similarity_score: number; status: string }> }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/bugs/${bugId}/duplicates`,
      );
      setBugDuplicates((prev) => ({ ...prev, [bugId]: res.candidates }));
      showNotice("info", `检测到 ${res.candidates.length} 条疑似重复 Bug 候选`);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "重复检测失败");
    }
  };

  const handleCreateFeedbackLink = async (projectId: string) => {
    if (!conn.workspaceId) return;
    try {
      const res = await apiRequest<{ public_path: string }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/projects/${projectId}/feedback-endpoint`,
        { method: "POST", body: JSON.stringify({ enabled: true, daily_submission_limit: 50 }) },
      );
      const fullUrl = `${conn.backendUrl.replace(/\/+$/, "")}${res.public_path}`;
      setFeedbackLinks((prev) => ({ ...prev, [projectId]: fullUrl }));
      showNotice("ok", `公开反馈链接已创建：${fullUrl}`);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "创建反馈链接失败");
    }
  };

  const handleCreateInvite = async () => {
    if (!conn.workspaceId) return;
    try {
      const res = await apiRequest<{ invite_token: string; expires_at: string }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/invitations`,
        { method: "POST", body: JSON.stringify({ role: "developer", max_uses: 5, expires_in_hours: 72 }) },
      );
      setInviteOutput(res.invite_token);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "生成邀请码失败");
    }
  };

  const handleExportBackup = async () => {
    if (!conn.workspaceId) return;
    try {
      const data = await apiRequest<Record<string, unknown>>(conn, `/api/v1/workspaces/${conn.workspaceId}/export`);
      exportFile(`kumepo-backup-${conn.workspaceId}.json`, JSON.stringify(data, null, 2), "application/json");
      showNotice("ok", "工作空间 JSON 备份已导出（不包含明文 API Key）");
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "导出备份失败");
    }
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

  const handleSwitchToLocal = () => {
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
  };

  const handleAddTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newTaskTitle.trim()) return;
    const now = new Date().toISOString();
    const lastSort = tasks.length > 0 ? tasks[tasks.length - 1]!.sort_key : null;
    const sortKey = generateSortKeyBetween(lastSort, null);
    const title = newTaskTitle.trim();
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC";
    const taskId = makeLocalId("tsk");
    const createPayload = {
      id: taskId,
      title,
      priority: newTaskPriority,
      all_day_date: newTaskDueDate || null,
      timezone: tz,
      sort_key: sortKey,
    };

    if (conn.mode === "self_hosted" && conn.accessToken && conn.workspaceId && !isOffline) {
      try {
        const created = await apiRequest<Task>(conn, `/api/v1/workspaces/${conn.workspaceId}/tasks`, {
          method: "POST",
          body: JSON.stringify(createPayload),
        });
        setTasks((prev) => [created, ...prev.filter((t) => t.id !== created.id)]);
        setNewTaskTitle("");
        showNotice("ok", "Task saved & synced");
        return;
      } catch (err) {
        showNotice("error", `云端提交失败，已写入本地待同步队列：${err instanceof Error ? err.message : ""}`);
      }
    }

    const localTask: Task = {
      id: taskId,
      workspace_id: conn.workspaceId ?? "local_ws",
      project_id: null,
      list_id: null,
      parent_id: null,
      source_item_id: null,
      title,
      description: "",
      status: "open",
      priority: newTaskPriority,
      assignee_type: "unassigned",
      assignee_id: null,
      creator_id: "local_user",
      due_at: null,
      start_at: null,
      all_day_date: newTaskDueDate || null,
      timezone: tz,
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

    if (conn.mode === "self_hosted" && conn.workspaceId) {
      const entry: OutboxEntry = {
        id: makeLocalId("out"),
        kind: "task.create",
        local_task_id: taskId,
        payload: createPayload,
        optimistic_task: localTask,
        created_at: now,
      };
      const updatedQueue = enqueueOutboxEntry(conn.backendUrl, entry);
      setPendingOutboxCount(updatedQueue.length);
    }

    setTasks((prev) => [localTask, ...prev.filter((t) => t.id !== localTask.id)]);
    setNewTaskTitle("");
  };

  const handleSetTaskStatus = async (task: Task, nextStatus: TaskStatus) => {
    const completedAt = nextStatus === "done" ? new Date().toISOString() : null;
    setTasks((prev) =>
      prev.map((t) => (t.id === task.id ? { ...t, status: nextStatus, completed_at: completedAt } : t)),
    );
    if (conn.mode === "self_hosted" && conn.workspaceId) {
      if (conn.accessToken && !isOffline) {
        try {
          await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/tasks/${task.id}`, {
            method: "PATCH",
            body: JSON.stringify({ status: nextStatus }),
          });
          return;
        } catch {
          // Fall through to persistent outbox so the status edit is never lost on refresh
        }
      }
      const updatedQueue = enqueueOutboxEntry(conn.backendUrl, {
        id: makeLocalId("out"),
        kind: "task.patch",
        task_id: task.id,
        patch: { status: nextStatus, completed_at: completedAt },
        created_at: new Date().toISOString(),
      });
      setPendingOutboxCount(updatedQueue.length);
    }
  };

  const handleToggleTask = async (task: Task) => {
    const nextStatus: TaskStatus = task.status === "done" ? "open" : "done";
    await handleSetTaskStatus(task, nextStatus);
  };

  const handleSetInProgress = (task: Task, inProgress: boolean) => {
    void handleSetTaskStatus(task, inProgress ? "in_progress" : "open");
  };

  const handleCaptureFile = async (f: File | undefined | null) => {
    if (!f) return;
    if (!/^image\/(png|jpeg|webp)$/.test(f.type)) {
      showNotice("error", "仅支持 PNG / JPEG / WebP 截图");
      return;
    }
    try {
      const compressed = await compressImageAndStripExif(f);
      setCaptureScreenshot(compressed);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "截图处理失败");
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
        await refreshCloudScopes(captureKind === "bug" ? ["bugs"] : ["items"]);
        return;
      } catch (err) {
        showNotice("error", `上传失败，已连同截图存入离线待同步队列：${err instanceof Error ? err.message : ""}`);
      }
    }

    const localId = makeLocalId(captureKind === "bug" ? "bug" : "itm");
    let screenshotRef: { media_id: string; filename: string; mime_type: string; size_bytes: number } | null = null;
    if (captureScreenshot) {
      const mediaId = makeLocalId("med");
      await saveOfflineMedia(mediaId, captureScreenshot);
      screenshotRef = {
        media_id: mediaId,
        filename: captureScreenshot.filename,
        mime_type: captureScreenshot.mime_type,
        size_bytes: captureScreenshot.size_bytes,
      };
    }

    const localItem: CaptureItem = {
      id: localId,
      source_type: screenshotRef ? "image" : "text",
      intent_kind: captureKind,
      original_text: captureText.trim(),
      status: "inbox",
      created_at: now,
      attachment_ids: screenshotRef ? [screenshotRef.media_id] : undefined,
      pending_sync: conn.mode === "self_hosted",
      local_screenshot_name: screenshotRef?.filename,
    };

    const localBug: BugItem | undefined =
      captureKind === "bug"
        ? {
            id: localId,
            title: captureText.trim().slice(0, 90) || "Screenshot Bug Report",
            description: captureText.trim(),
            status: "open",
            created_at: now,
            pending_sync: conn.mode === "self_hosted",
          }
        : undefined;

    if (conn.mode === "self_hosted" && conn.workspaceId) {
      const updatedQueue = enqueueOutboxEntry(conn.backendUrl, {
        id: makeLocalId("out"),
        kind: "capture.create",
        local_item_id: localId,
        capture_kind: captureKind,
        project_id: captureProjectId || null,
        original_text: captureText.trim(),
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
        screenshot_ref: screenshotRef,
        optimistic_item: localItem,
        optimistic_bug: localBug,
        created_at: now,
      });
      setPendingOutboxCount(updatedQueue.length);
    }

    if (localBug) {
      setBugs((prev) => [localBug, ...prev]);
    } else {
      setItems((prev) => [localItem, ...prev]);
    }
    setCaptureText("");
    setCaptureScreenshot(null);
    setCaptureOpen(false);
    showNotice(
      "ok",
      screenshotRef
        ? "已离线保存文字与截图，恢复联网后将自动上传"
        : "已保存到本地待同步队列，恢复联网后自动同步",
    );
  };

  const handleCreateProject = async (e: React.FormEvent) => {
    e.preventDefault();
    const name = newProjectName.trim();
    if (!name) return;
    try {
      if (conn.mode === "self_hosted" && conn.workspaceId) {
        await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/projects`, {
          method: "POST",
          body: JSON.stringify({ name }),
        });
        await refreshCloudScopes(["projects"]);
      } else {
        setProjects((p) => [...p, { id: makeLocalId("prj"), name, description: "", color_token: "accent.blue" }]);
      }
      setNewProjectName("");
      showNotice("ok", `项目「${name}」已创建`);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "创建项目失败");
    }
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
    setBusyKey("dispatch");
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
      await refreshCloudScopes(["runs"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Dispatch failed");
    } finally {
      setBusyKey(null);
    }
  };

  const handleLoadRunEvents = async (runId: string) => {
    if (selectedRunId === runId) {
      // Toggle collapse
      setSelectedRunId(null);
      return;
    }
    setSelectedRunId(runId);
    setSelectedRunEvents([]);
    setRunEventsError(null);
    if (conn.mode !== "self_hosted" || !conn.workspaceId) return;
    setRunEventsLoading(true);
    try {
      const res = await apiRequest<{ events: RunEvent[] }>(conn, `/api/v1/workspaces/${conn.workspaceId}/runs/${runId}/events`);
      setSelectedRunEvents(res.events);
    } catch (err) {
      setRunEventsError(err instanceof Error ? err.message : "加载事件日志失败");
    } finally {
      setRunEventsLoading(false);
    }
  };

  const handleDecideApproval = async (approvalId: string, decision: "approve_once" | "approve_session" | "deny") => {
    if (!conn.workspaceId) return;
    setBusyKey(`approval:${approvalId}`);
    try {
      await apiRequest(conn, `/api/v1/workspaces/${conn.workspaceId}/approvals/${approvalId}/decide`, {
        method: "POST",
        body: JSON.stringify({ decision }),
      });
      showNotice("ok", `Approval marked '${decision}'`);
      await refreshCloudScopes(["approvals", "runs"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to submit approval decision");
    } finally {
      setBusyKey(null);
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
      await refreshCloudScopes(["providers"]);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "Failed to save provider");
    }
  };

  const handleRotateKeys = async () => {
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
  };

  const handleTestProvider = async (providerId: string) => {
    if (!conn.workspaceId) return;
    setBusyKey(`provider:${providerId}`);
    try {
      const r = await apiRequest<{ ok: boolean; model_used: string }>(
        conn,
        `/api/v1/workspaces/${conn.workspaceId}/providers/${providerId}/test`,
        { method: "POST" },
      );
      showNotice("ok", `连通性测试成功：${r.model_used}`);
    } catch (err) {
      showNotice("error", err instanceof Error ? err.message : "连通性测试失败");
    } finally {
      setBusyKey(null);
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
      setPairingOutput(`kumepo pair --url ${res.backend_url} --code ${res.pairing_code}  (expires ${res.expires_at})`);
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

  // Today view sections (search-aware, no task ever hidden)
  const todaySections = useMemo(() => {
    const filteredIds = new Set(filteredTasks.map((t) => t.id));
    const overdue = overdueTasks.filter((t) => filteredIds.has(t.id) && t.status !== "done");
    const overdueIds = new Set(overdue.map((t) => t.id));
    const today = todayTasks.filter((t) => filteredIds.has(t.id) && !overdueIds.has(t.id) && t.status !== "done");
    const todayIds = new Set(today.map((t) => t.id));
    const other = filteredTasks.filter((t) => t.status !== "done" && !overdueIds.has(t.id) && !todayIds.has(t.id));
    const done = filteredTasks.filter((t) => t.status === "done");
    return { overdue, today, other, done };
  }, [filteredTasks, overdueTasks, todayTasks]);

  const projectNameById = useMemo(() => {
    const m = new Map<string, string>();
    projects.forEach((p) => m.set(p.id, p.name));
    return m;
  }, [projects]);

  const pendingApprovals = approvals.filter((a) => a.status === "pending");
  const openTaskCount = tasks.filter((t) => t.status !== "done" && !t.deleted_at).length;
  const onlineDeviceCount = devices.filter((d) => d.status === "online").length;
  const cloudLoading = isCloud && !hasLoadedCloud && syncState !== "error";
  const permissionDenied = !!syncError && /\b403\b|forbidden|permission|denied|unauthori[sz]ed|\b401\b|无权限/i.test(syncError);

  const exportFile = (filename: string, content: string, mime: string) => {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const openCapture = (kind?: "auto" | "todo" | "idea" | "bug") => {
    if (kind) setCaptureKind(kind);
    setCaptureOpen(true);
    setMoreOpen(false);
  };

  const goTo = (id: TabId) => {
    setTab(id);
    setMoreOpen(false);
  };

  /* ------------------------------------------------------------------ */
  /* Navigation model                                                    */
  /* ------------------------------------------------------------------ */
  const navGroups: Array<{ label: string; items: Array<{ id: TabId; label: string; icon: React.ComponentType<{ size?: number }>; count?: number; alert?: boolean }> }> = [
    {
      label: "个人",
      items: [
        { id: "today", label: "今天", icon: Sparkles, count: todaySections.overdue.length + todaySections.today.length || undefined },
        { id: "inbox", label: "收件箱", icon: Inbox, count: items.length || undefined },
        { id: "tasks", label: "任务", icon: ListTodo, count: openTaskCount || undefined },
      ],
    },
    {
      label: "协作",
      items: [
        { id: "projects", label: "项目", icon: FolderKanban, count: projects.length || undefined },
        { id: "agents", label: "Agent Hub", icon: Cpu, count: pendingApprovals.length || undefined, alert: pendingApprovals.length > 0 },
        { id: "bugs", label: "Bug 中心", icon: Bug, count: bugs.length || undefined },
      ],
    },
    {
      label: "管理",
      items: [
        { id: "workspace", label: "工作空间", icon: Users },
        { id: "settings", label: "设置", icon: Settings },
      ],
    },
  ];

  const connectionLabel =
    conn.mode === "local"
      ? "本地模式"
      : wsStatus === "connected"
        ? "实时连接"
        : wsStatus === "connecting"
          ? "正在连接…"
          : "HTTP 同步";
  const connectionTone: "ok" | "warn" | "off" | "err" = isOffline
    ? "off"
    : conn.mode === "local"
      ? "off"
      : syncState === "error"
        ? "err"
        : wsStatus === "connected"
          ? "ok"
          : "warn";

  const workspaceName = conn.mode === "local" ? "本地空间" : conn.userName ? `${conn.userName} 的空间` : "Kumepo Space";

  const showSearch = tab === "today" || tab === "tasks";
  const pageMeta = PAGE_META[tab];

  /* ------------------------------------------------------------------ */
  /* Reusable fragments                                                  */
  /* ------------------------------------------------------------------ */
  const quickAddForm = (
    <form onSubmit={handleAddTask} className="row quick-add" aria-label="快速添加任务">
      <span className="quick-add-icon" aria-hidden>
        <Plus size={16} />
      </span>
      <input
        ref={quickAddRef}
        className="inline-input"
        placeholder="添加任务，回车保存"
        value={newTaskTitle}
        onChange={(e) => setNewTaskTitle(e.target.value)}
        aria-label="任务标题"
      />
      <div className="quick-add-controls">
        <select
          className="inline-select"
          value={newTaskPriority}
          onChange={(e) => setNewTaskPriority(e.target.value as TaskPriority)}
          aria-label="优先级"
        >
          <option value="none">无优先级</option>
          <option value="low">低</option>
          <option value="medium">中</option>
          <option value="high">高</option>
          <option value="urgent">紧急</option>
        </select>
        <input
          type="date"
          className="inline-select"
          value={newTaskDueDate}
          onChange={(e) => setNewTaskDueDate(e.target.value)}
          aria-label="截止日期"
        />
        <button type="submit" className="km-btn km-btn-primary km-btn-sm" disabled={!newTaskTitle.trim()}>
          添加
        </button>
      </div>
    </form>
  );

  const renderTaskGroup = (list: Task[], opts: { showStatus?: boolean } = {}) => (
    <div className={`list-group ${compactMode ? "is-compact" : ""}`}>
      {list.map((t) => (
        <TaskRow
          key={t.id}
          task={t}
          projectName={t.project_id ? projectNameById.get(t.project_id) ?? null : null}
          showStatus={opts.showStatus}
          onToggle={(task) => void handleToggleTask(task)}
          onSetInProgress={handleSetInProgress}
        />
      ))}
    </div>
  );

  const searchBox = (
    <label className="search-box">
      <Search size={14} aria-hidden />
      <input
        type="search"
        placeholder="搜索任务"
        value={taskSearch}
        onChange={(e) => setTaskSearch(e.target.value)}
        aria-label="搜索任务"
      />
      {taskSearch && (
        <button type="button" className="search-clear" onClick={() => setTaskSearch("")} aria-label="清除搜索">
          <X size={12} />
        </button>
      )}
    </label>
  );

  return (
    <div className="app-shell">
      <a href="#main-content" className="skip-link">
        跳到主要内容
      </a>

      {/* ============ Desktop Sidebar ============ */}
      <aside className="sidebar" aria-label="主导航">
        <div className="sidebar-brand">
          <span className="brand-mark">
            <KumepoAppIcon size={28} />
          </span>
          <span className="brand-wordmark">
            kumepo<span className="dot">.</span>
          </span>
        </div>

        <button type="button" className="ws-switcher" onClick={() => goTo("workspace")} title="工作空间与实例连接">
          <span className="ws-avatar" aria-hidden>
            {(conn.userName || "K").slice(0, 1).toUpperCase()}
          </span>
          <span className="ws-text">
            <span className="ws-name">{workspaceName}</span>
            <span className="ws-sub">{conn.mode === "local" ? "离线 · 仅此浏览器" : conn.backendUrl.replace(/^https?:\/\//, "")}</span>
          </span>
          <ChevronsUpDown size={14} aria-hidden className="ws-chevron" />
        </button>

        <button type="button" className="km-btn km-btn-primary sidebar-capture" onClick={() => openCapture()}>
          <Plus size={16} aria-hidden /> 快速记录
        </button>

        <nav className="sidebar-nav">
          {navGroups.map((g) => (
            <div key={g.label} className="nav-group">
              <div className="nav-group-label">{g.label}</div>
              {g.items.map(({ id, label, icon: Icon, count, alert }) => (
                <button
                  key={id}
                  type="button"
                  className={`nav-item ${tab === id ? "active" : ""}`}
                  onClick={() => goTo(id)}
                  aria-current={tab === id ? "page" : undefined}
                >
                  <Icon size={16} />
                  <span className="nav-label">{label}</span>
                  {count !== undefined && <span className={`nav-count ${alert ? "is-alert" : ""}`}>{count}</span>}
                </button>
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="sync-status" role="status" aria-live="polite">
            <span className={`status-dot is-${connectionTone}`} aria-hidden />
            <span className="sync-text">
              {isOffline ? "离线 · 本地保存" : connectionLabel}
              {isCloud && (
                <span className="sync-sub">
                  {pendingOutboxCount > 0
                    ? `待同步 ${pendingOutboxCount} 项`
                    : syncState === "loading"
                      ? "同步中…"
                      : syncState === "error"
                        ? "上次同步失败"
                        : `上次同步 ${formatRelative(lastSyncedAt)}`}
                </span>
              )}
            </span>
            {conn.mode === "self_hosted" && (
              <button
                type="button"
                className="icon-btn icon-btn-sm"
                onClick={() => void refreshCloudWorkspace()}
                aria-label="立即同步"
                title="立即同步"
                disabled={syncState === "loading"}
              >
                <RefreshCw size={14} className={syncState === "loading" ? "spin" : undefined} />
              </button>
            )}
          </div>
        </div>
      </aside>

      {/* ============ Main ============ */}
      <div className="app-main">
        <header className="topbar">
          <div className="topbar-brand-mobile">
            <KumepoAppIcon size={24} />
            <span className="brand-wordmark">
              kumepo<span className="dot">.</span>
            </span>
          </div>
          <h1 className="page-title">{pageMeta.title}</h1>
          <div className="topbar-actions">
            {showSearch && <div className="hide-mobile">{searchBox}</div>}
            {conn.mode === "self_hosted" && (
              <button
                type="button"
                className="icon-btn show-mobile-only"
                onClick={() => void refreshCloudWorkspace()}
                aria-label="立即同步"
                disabled={syncState === "loading"}
              >
                <RefreshCw size={16} className={syncState === "loading" ? "spin" : undefined} />
              </button>
            )}
            <button
              type="button"
              className="icon-btn"
              onClick={() => setDarkMode((d) => !d)}
              aria-label={darkMode ? "切换到浅色主题" : "切换到深色主题"}
              title={darkMode ? "浅色主题" : "深色主题"}
            >
              {darkMode ? <Sun size={16} /> : <Moon size={16} />}
            </button>
          </div>
        </header>

        <main id="main-content" className="content" tabIndex={-1}>
          {pageMeta.subtitle && <p className="page-intro">{pageMeta.subtitle}</p>}

          {showSearch && <div className="show-mobile-only mobile-search">{searchBox}</div>}

          {isOffline && (
            <div className="banner banner-warn" role="status">
              <WifiOff size={16} aria-hidden />
              <div className="banner-body">
                <strong>离线</strong>
                <span className="banner-text">任务与记录会保存在本地，恢复联网后再同步。</span>
              </div>
            </div>
          )}

          {syncError && !isOffline && (
            <ErrorState
              message={syncError}
              permissionDenied={permissionDenied}
              onRetry={() => void refreshCloudWorkspace()}
              extraAction={
                permissionDenied && tab !== "workspace" ? (
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => goTo("workspace")}>
                    检查连接
                  </button>
                ) : undefined
              }
            />
          )}

          {/* ---------------- TODAY ---------------- */}
          {tab === "today" && (
            <section aria-label="今天">
              <div className="page-toolbar">
                <span className="toolbar-text">
                  {new Date().toLocaleDateString("zh-CN", { weekday: "long", month: "long", day: "numeric" })}
                  <span className="toolbar-sep">·</span>
                  <span className="muted">{KUMEPO_BRAND.slogans.zhCN}</span>
                </span>
                <div className="toolbar-actions hide-mobile">
                  <button
                    type="button"
                    className="icon-btn"
                    onClick={() => setCompactMode((c) => !c)}
                    aria-pressed={compactMode}
                    aria-label={compactMode ? "切换为舒适密度" : "切换为紧凑密度"}
                    title={compactMode ? "舒适密度" : "紧凑密度"}
                  >
                    <Rows3 size={16} />
                  </button>
                  <button type="button" className="icon-btn" onClick={() => openCapture()} aria-label="速记 / 截图 Bug" title="速记 / 截图 Bug">
                    <Mic size={16} />
                  </button>
                </div>
              </div>

              {showPepoDecor && (
                <div className="status-strip" role="status">
                  <PepoAvatar state={pepoState} variant={pepoVariant} accessory={pepoAccessory} size={30} darkMode={darkMode} reducedMotion />
                  <span className="status-strip-label">Pepo · {PEPO_STATE_LABELS[pepoState].zhCN}</span>
                  <span className="status-strip-sep" aria-hidden />
                  <span className="muted">今日 {todayTasks.length} 项</span>
                  <span className={overdueTasks.length > 0 ? "text-danger" : "muted"}>逾期 {overdueTasks.length} 项</span>
                  {pendingApprovals.length > 0 && (
                    <button type="button" className="km-badge km-badge-yellow badge-btn" onClick={() => goTo("agents")}>
                      <ShieldAlert size={12} aria-hidden /> 待审批 {pendingApprovals.length}
                    </button>
                  )}
                </div>
              )}

              <div className="list-group">{quickAddForm}</div>

              {cloudLoading && tasks.length === 0 ? (
                <div className="list-group">
                  <SkeletonRows rows={4} label="正在加载任务…" />
                </div>
              ) : filteredTasks.length === 0 ? (
                <div className="list-group">
                  <EmptyState
                    title={taskSearch ? "没有匹配的任务" : "今天还没有待办"}
                    description={taskSearch ? `没有标题或描述包含「${taskSearch}」的任务。` : "在上方输入第一条任务，或用快速记录保存语音和截图。"}
                    pepoState="idle"
                    pepoVariant={pepoVariant}
                    showPepo={showPepoDecor}
                    darkMode={darkMode}
                    icon={<ListTodo size={20} />}
                    action={
                      taskSearch ? (
                        <button type="button" className="km-btn km-btn-sm" onClick={() => setTaskSearch("")}>
                          清除搜索
                        </button>
                      ) : (
                        <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => quickAddRef.current?.focus()}>
                          <Plus size={14} aria-hidden /> 添加任务
                        </button>
                      )
                    }
                  />
                </div>
              ) : (
                <>
                  {todaySections.overdue.length > 0 && (
                    <>
                      <SectionHeader title="已逾期" count={todaySections.overdue.length} tone="danger" />
                      {renderTaskGroup(todaySections.overdue)}
                    </>
                  )}
                  {todaySections.today.length > 0 && (
                    <>
                      <SectionHeader title="今天" count={todaySections.today.length} />
                      {renderTaskGroup(todaySections.today)}
                    </>
                  )}
                  {todaySections.other.length > 0 && (
                    <>
                      <SectionHeader title="其他待办" count={todaySections.other.length} />
                      {renderTaskGroup(todaySections.other)}
                    </>
                  )}
                  {todaySections.done.length > 0 && (
                    <>
                      <SectionHeader title="已完成" count={todaySections.done.length} />
                      {renderTaskGroup(todaySections.done)}
                    </>
                  )}
                  {tasksHasMore && (
                    <div style={{ display: "flex", justifyContent: "center", marginTop: 14 }}>
                      <button
                        type="button"
                        className="km-btn km-btn-sm"
                        onClick={() => void handleLoadMoreTasks()}
                        disabled={loadingMoreTasks}
                      >
                        {loadingMoreTasks ? "加载中…" : "加载更多任务"}
                      </button>
                    </div>
                  )}
                </>
              )}
            </section>
          )}

          {/* ---------------- INBOX ---------------- */}
          {tab === "inbox" && (
            <section aria-label="收件箱">
              <div className="page-toolbar">
                <span className="toolbar-text muted">{items.length} 条原始记录</span>
                <div className="toolbar-actions">
                  <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => openCapture()}>
                    <Plus size={14} aria-hidden /> 新建记录
                  </button>
                </div>
              </div>

              {cloudLoading && items.length === 0 ? (
                <div className="list-group">
                  <SkeletonRows rows={3} label="正在加载收件箱…" />
                </div>
              ) : items.length === 0 ? (
                <div className="list-group">
                  <EmptyState
                    title="收件箱是空的"
                    description="随时丢进文字、语音转写、截图或链接，稍后再整理。"
                    pepoState="organizing"
                    pepoVariant={pepoVariant}
                    showPepo={showPepoDecor}
                    darkMode={darkMode}
                    icon={<Inbox size={20} />}
                    action={
                      <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => openCapture()}>
                        <Plus size={14} aria-hidden /> 新建记录
                      </button>
                    }
                  />
                </div>
              ) : (
                <div className={`list-group ${compactMode ? "is-compact" : ""}`}>
                  {items.map((item) => {
                    const draft = aiDraftByItem[item.id];
                    const SourceIcon = item.source_type === "image" ? ImageIcon : FileText;
                    return (
                      <div key={item.id} className="row row-block">
                        <div className="row-line">
                          <span className="row-icon" aria-hidden>
                            <SourceIcon size={15} />
                          </span>
                          <div className="row-main">
                            <div className="row-text clamp-3">{item.original_text || <span className="muted">（仅截图）</span>}</div>
                            <div className="row-meta">
                              <span className="km-badge">{item.intent_kind}</span>
                              <span>{item.source_type}</span>
                              <span>{formatDateTime(item.created_at)}</span>
                              {item.attachment_ids && item.attachment_ids.length > 0 && (
                                <span>
                                  {item.local_screenshot_name ? `离线截图：${item.local_screenshot_name}` : `${item.attachment_ids.length} 个附件`}
                                </span>
                              )}
                              {item.pending_sync && <span className="km-badge km-badge-yellow">待同步</span>}
                            </div>
                          </div>
                          {conn.mode === "self_hosted" && (
                            <div className="row-actions is-visible">
                              <button
                                type="button"
                                className="km-btn km-btn-sm"
                                onClick={() => void handleOrganizeItem(item.id)}
                                disabled={busyKey === `organize:${item.id}`}
                              >
                                <Sparkles size={14} aria-hidden />
                                {busyKey === `organize:${item.id}` ? "整理中…" : "AI 整理"}
                              </button>
                            </div>
                          )}
                        </div>
                        {draft && (
                          <div className="draft-panel">
                            <div className="draft-head">
                              <span className="draft-title">AI 草案</span>
                              {draft.is_mock && <span className="km-badge km-badge-peach">MOCK_TEST</span>}
                              <span className="draft-summary">{draft.summary}</span>
                            </div>
                            {draft.suggestions.map((s, idx) => (
                              <div key={idx} className="draft-row">
                                <div className="row-main">
                                  <div className="row-title">{s.title}</div>
                                  {s.description && <div className="row-meta-text">{s.description}</div>}
                                  {(s.priority || s.tags.length > 0 || s.uncertainties.length > 0) && (
                                    <div className="row-meta">
                                      {s.priority && <span>{priorityLabel(s.priority)}优先级</span>}
                                      {s.tags.map((t) => (
                                        <span key={t} className="km-badge">
                                          #{t}
                                        </span>
                                      ))}
                                      {s.uncertainties.length > 0 && <span className="km-badge km-badge-yellow">待确认 {s.uncertainties.length}</span>}
                                    </div>
                                  )}
                                </div>
                                <button type="button" className="km-btn km-btn-sm" onClick={() => void handleAcceptSuggestion(item.id, s)}>
                                  <Check size={14} aria-hidden /> 采纳为 Todo
                                </button>
                              </div>
                            ))}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </section>
          )}

          {/* ---------------- TASKS ---------------- */}
          {tab === "tasks" && (
            <section aria-label="任务">
              <div className="page-toolbar">
                <div className="segmented" role="tablist" aria-label="视图">
                  <button type="button" role="tab" aria-selected={viewMode === "list"} className={viewMode === "list" ? "active" : ""} onClick={() => setViewMode("list")}>
                    列表
                  </button>
                  <button type="button" role="tab" aria-selected={viewMode === "kanban"} className={viewMode === "kanban" ? "active" : ""} onClick={() => setViewMode("kanban")}>
                    看板
                  </button>
                </div>
                <div className="toolbar-actions">
                  <span className="toolbar-label hide-sm">导出</span>
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => exportFile("kumepo-tasks.md", exportTasksToMarkdown(tasks), "text/markdown")}>
                    <Download size={14} aria-hidden /> MD
                  </button>
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => exportFile("kumepo-tasks.csv", exportTasksToCsv(tasks), "text/csv")}>
                    <Download size={14} aria-hidden /> CSV
                  </button>
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => exportFile("kumepo-tasks.ics", exportTasksToICalendar(tasks), "text/calendar")}>
                    <Download size={14} aria-hidden /> iCal
                  </button>
                </div>
              </div>

              {viewMode === "kanban" ? (
                <div className="kanban-grid">
                  {(["inbox", "open", "in_progress", "done"] as const).map((colStatus) => {
                    const colTasks = filteredTasks.filter((t) => t.status === colStatus);
                    return (
                      <div key={colStatus} className="kanban-col">
                        <div className="kanban-col-header">
                          <span>{taskStatusLabel(colStatus)}</span>
                          <span className="section-count">{colTasks.length}</span>
                        </div>
                        {colTasks.length === 0 ? (
                          <div className="kanban-empty">暂无</div>
                        ) : (
                          colTasks.map((t) => (
                            <div key={t.id} className={`kanban-card ${t.status === "done" ? "is-done" : ""}`}>
                              <div className="kanban-card-title">{t.title}</div>
                              <div className="row-meta">
                                {t.priority !== "none" && <span className={`prio-text-${t.priority}`}>{priorityLabel(t.priority)}优先级</span>}
                                {t.all_day_date && <span>{t.all_day_date}</span>}
                              </div>
                            </div>
                          ))
                        )}
                      </div>
                    );
                  })}
                </div>
              ) : (
                <>
                  <div className="list-group">{quickAddForm}</div>
                  {cloudLoading && tasks.length === 0 ? (
                    <div className="list-group">
                      <SkeletonRows rows={5} label="正在加载任务…" />
                    </div>
                  ) : filteredTasks.length === 0 ? (
                    <div className="list-group">
                      <EmptyState
                        title={taskSearch ? "没有匹配的任务" : "还没有任务"}
                        description={taskSearch ? `没有标题或描述包含「${taskSearch}」的任务。` : "在上方输入任务标题并回车即可创建。"}
                        pepoVariant={pepoVariant}
                        showPepo={showPepoDecor}
                        darkMode={darkMode}
                        icon={<ListTodo size={20} />}
                        action={
                          taskSearch ? (
                            <button type="button" className="km-btn km-btn-sm" onClick={() => setTaskSearch("")}>
                              清除搜索
                            </button>
                          ) : (
                            <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => quickAddRef.current?.focus()}>
                              <Plus size={14} aria-hidden /> 添加任务
                            </button>
                          )
                        }
                      />
                    </div>
                  ) : (
                    <>
                      <SectionHeader title="未完成" count={filteredTasks.filter((t) => t.status !== "done").length} />
                      {filteredTasks.some((t) => t.status !== "done") ? (
                        renderTaskGroup(filteredTasks.filter((t) => t.status !== "done"), { showStatus: true })
                      ) : (
                        <div className="list-group">
                          <div className="row row-empty muted">全部完成。</div>
                        </div>
                      )}
                      {filteredTasks.some((t) => t.status === "done") && (
                        <>
                          <SectionHeader title="已完成" count={filteredTasks.filter((t) => t.status === "done").length} />
                          {renderTaskGroup(filteredTasks.filter((t) => t.status === "done"))}
                        </>
                      )}
                      {tasksHasMore && (
                        <div style={{ display: "flex", justifyContent: "center", marginTop: 14 }}>
                          <button
                            type="button"
                            className="km-btn km-btn-sm"
                            onClick={() => void handleLoadMoreTasks()}
                            disabled={loadingMoreTasks}
                          >
                            {loadingMoreTasks ? "加载中…" : "加载更多任务"}
                          </button>
                        </div>
                      )}
                    </>
                  )}
                </>
              )}
            </section>
          )}

          {/* ---------------- PROJECTS ---------------- */}
          {tab === "projects" && (
            <section aria-label="项目">
              <div className="page-toolbar">
                <span className="toolbar-text muted">{projects.length} 个项目</span>
                <div className="toolbar-actions">
                  <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => projectInputRef.current?.focus()}>
                    <Plus size={14} aria-hidden /> 创建项目
                  </button>
                </div>
              </div>

              <div className="list-group">
                <form className="row quick-add" onSubmit={handleCreateProject} aria-label="创建项目">
                  <span className="quick-add-icon" aria-hidden>
                    <Plus size={16} />
                  </span>
                  <input
                    ref={projectInputRef}
                    className="inline-input"
                    placeholder="新项目名称，回车创建"
                    value={newProjectName}
                    onChange={(e) => setNewProjectName(e.target.value)}
                    aria-label="新项目名称"
                  />
                  <div className="quick-add-controls">
                    <button type="submit" className="km-btn km-btn-primary km-btn-sm" disabled={!newProjectName.trim()}>
                      创建
                    </button>
                  </div>
                </form>
              </div>

              {cloudLoading && projects.length === 0 ? (
                <div className="list-group">
                  <SkeletonRows rows={3} label="正在加载项目…" />
                </div>
              ) : projects.length === 0 ? (
                <div className="list-group">
                  <EmptyState
                    title="还没有项目"
                    description="项目用于归组任务、绑定代码仓库，并可开启公开 Bug 反馈页。"
                    pepoVariant={pepoVariant}
                    showPepo={showPepoDecor}
                    darkMode={darkMode}
                    icon={<FolderKanban size={20} />}
                    action={
                      <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => projectInputRef.current?.focus()}>
                        <Plus size={14} aria-hidden /> 创建项目
                      </button>
                    }
                  />
                </div>
              ) : (
                <div className={`list-group ${compactMode ? "is-compact" : ""}`}>
                  {projects.map((p) => {
                    const openCount = tasks.filter((t) => t.project_id === p.id && t.status !== "done" && !t.deleted_at).length;
                    return (
                      <div key={p.id} className="row row-block">
                        <div className="row-line">
                          <span className="project-dot" aria-hidden />
                          <div className="row-main">
                            <div className="row-title">{p.name}</div>
                            <div className="row-meta">
                              <span>{p.description || "无描述"}</span>
                              <span>{openCount} 项未完成</span>
                              {p.repo_ref && <code className="code-inline">{p.repo_ref}</code>}
                              <code className="code-inline">{p.id}</code>
                            </div>
                          </div>
                          {conn.mode === "self_hosted" && (
                            <div className="row-actions">
                              <button type="button" className="km-btn km-btn-sm" onClick={() => void handleCreateFeedbackLink(p.id)}>
                                生成公开反馈页
                              </button>
                            </div>
                          )}
                        </div>
                        {feedbackLinks[p.id] && (
                          <div className="inline-output">
                            <span className="muted">公开反馈地址</span>
                            <code className="code-inline">{feedbackLinks[p.id]}</code>
                            <button type="button" className="icon-btn icon-btn-sm" onClick={() => void copyText(feedbackLinks[p.id]!)} aria-label="复制反馈地址">
                              <Copy size={13} />
                            </button>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </section>
          )}

          {/* ---------------- AGENT HUB ---------------- */}
          {tab === "agents" && (
            <section aria-label="Agent Hub">
              <div className="page-toolbar">
                <div className="toolbar-text">
                  <StatusBadge tone={onlineDeviceCount > 0 ? "green" : "neutral"} dot>
                    {onlineDeviceCount} / {devices.length} Runner 在线
                  </StatusBadge>
                  {pendingApprovals.length > 0 && (
                    <StatusBadge tone="yellow" dot>
                      {pendingApprovals.length} 个待审批
                    </StatusBadge>
                  )}
                </div>
                <div className="toolbar-actions">
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => setHighDensityLogs((v) => !v)} aria-pressed={highDensityLogs}>
                    <Terminal size={14} aria-hidden /> {highDensityLogs ? "标准日志" : "高密度日志"}
                  </button>
                  <button type="button" className="km-btn km-btn-sm" onClick={() => void handleGeneratePairing()}>
                    生成 Runner 配对码
                  </button>
                </div>
              </div>

              {conn.mode !== "self_hosted" && (
                <div className="banner banner-info" role="note">
                  <Cpu size={16} aria-hidden />
                  <div className="banner-body">
                    <strong>需要连接自托管 Relay</strong>
                    <span className="banner-text">当前为本地模式。配对 Runner、派发 Agent 与审批需要先连接你自己的 Kumepo Relay。</span>
                  </div>
                  <div className="banner-actions">
                    <button type="button" className="km-btn km-btn-sm" onClick={() => goTo("workspace")}>
                      去连接
                    </button>
                  </div>
                </div>
              )}

              {pairingOutput && (
                <div className="km-card panel">
                  <div className="panel-header">
                    <h3 className="panel-title">在你的电脑终端运行以配对 Runner</h3>
                    <span className="muted small">单次有效 · 5 分钟过期</span>
                  </div>
                  <div className="terminal-with-copy">
                    <pre className="km-terminal">{pairingOutput}</pre>
                    <button type="button" className="km-btn km-btn-sm" onClick={() => void copyText(pairingOutput.split("  (expires")[0] ?? pairingOutput, "配对命令已复制")}>
                      <Copy size={13} aria-hidden /> 复制
                    </button>
                  </div>
                </div>
              )}

              <DesktopRunnerPanel
                relayUrl={conn.mode === "self_hosted" ? conn.backendUrl : null}
                pairingCode={pairingOutput ? (pairingOutput.match(/--code\s+(\S+)/)?.[1] ?? null) : null}
                workspaceProjects={projects.map((p) => ({ id: p.id, name: p.name }))}
                onPairedOrChanged={() => {
                  if (conn.mode === "self_hosted") void refreshCloudWorkspace(conn);
                }}
                onNotice={(kind, text) => showNotice(kind, text)}
              />

              {/* Pending approvals */}
              {pendingApprovals.length > 0 && (
                <>
                  <SectionHeader title="待审批的工具调用" count={pendingApprovals.length} tone="danger" />
                  <div className="list-group approvals-group">
                    {pendingApprovals.map((a) => (
                      <div key={a.id} className="row row-block">
                        <div className="row-line">
                          <span className="row-icon is-warn" aria-hidden>
                            <ShieldAlert size={15} />
                          </span>
                          <div className="row-main">
                            <div className="row-title mono">{a.tool_name}</div>
                            <div className="row-meta">
                              <StatusBadge tone={riskTone(a.risk_level)}>风险 {a.risk_level}</StatusBadge>
                              <span>
                                Run <code className="code-inline">{a.run_id}</code>
                              </span>
                              <span>过期 {formatDateTime(a.expires_at)}</span>
                            </div>
                            {a.reason && <div className="row-meta-text">{a.reason}</div>}
                          </div>
                        </div>
                        <pre className="km-terminal approval-cmd">{a.command_or_scope}</pre>
                        <div className="approval-actions">
                          <button
                            type="button"
                            className="km-btn km-btn-primary km-btn-sm"
                            disabled={busyKey === `approval:${a.id}`}
                            onClick={() => void handleDecideApproval(a.id, "approve_once")}
                          >
                            <Check size={14} aria-hidden /> 批准本次
                          </button>
                          <button
                            type="button"
                            className="km-btn km-btn-sm"
                            disabled={busyKey === `approval:${a.id}`}
                            onClick={() => void handleDecideApproval(a.id, "approve_session")}
                          >
                            本会话内批准
                          </button>
                          <button
                            type="button"
                            className="km-btn km-btn-danger km-btn-sm"
                            disabled={busyKey === `approval:${a.id}`}
                            onClick={() => void handleDecideApproval(a.id, "deny")}
                          >
                            <X size={14} aria-hidden /> 拒绝
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                </>
              )}

              <div className="grid-2 agents-grid">
                {/* Runners */}
                <div>
                  <SectionHeader title="已配对 Runner" count={devices.length} />
                  <div className="list-group">
                    {cloudLoading ? (
                      <SkeletonRows rows={2} label="正在加载设备…" />
                    ) : devices.length === 0 ? (
                      <EmptyState
                        title="暂无配对设备"
                        description="生成配对码，并在你的电脑上运行 kumepo pair。"
                        showPepo={false}
                        icon={<Cpu size={20} />}
                        action={
                          <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => void handleGeneratePairing()}>
                            生成配对码
                          </button>
                        }
                      />
                    ) : (
                      devices.map((d) => (
                        <div key={d.id} className="row row-block">
                          <div className="row-line">
                            <span className={`status-dot is-${d.status === "online" ? "ok" : d.status === "revoked" ? "err" : "off"}`} aria-hidden />
                            <div className="row-main">
                              <div className="row-title">
                                {d.name}
                                {d.shared && <span className="km-badge">共享</span>}
                              </div>
                              <div className="row-meta">
                                <span>{d.platform}</span>
                                <code className="code-inline">{d.device_fingerprint}</code>
                                <span>最近在线 {formatRelative(d.last_seen_at)}</span>
                              </div>
                              {d.agents.length > 0 && (
                                <div className="row-meta">
                                  {d.agents.map((ag) => (
                                    <span key={ag.adapter_id} className="km-badge" title={ag.models.map((m) => m.display_name).join(", ")}>
                                      {ag.name}
                                      {ag.version ? ` ${ag.version}` : ""}
                                      {ag.is_test_adapter && <span className="test-tag">TEST</span>}
                                    </span>
                                  ))}
                                </div>
                              )}
                            </div>
                            <StatusBadge tone={deviceTone(d.status)}>{d.status}</StatusBadge>
                          </div>
                        </div>
                      ))
                    )}
                  </div>
                </div>

                {/* Dispatch */}
                <div>
                  <SectionHeader title="派发 Agent 任务" />
                  <div className="km-card panel">
                    <div className="form-stack">
                      <Field label="项目" htmlFor="dispatch-project">
                        <select id="dispatch-project" className="km-select" value={dispatchProjectId} onChange={(e) => setDispatchProjectId(e.target.value)}>
                          <option value="">选择已授权项目…</option>
                          {projects.map((p) => (
                            <option key={p.id} value={p.id}>
                              {p.name}
                            </option>
                          ))}
                        </select>
                      </Field>
                      <Field label="Agent" htmlFor="dispatch-adapter">
                        <select id="dispatch-adapter" className="km-select" value={dispatchAdapterId} onChange={(e) => setDispatchAdapterId(e.target.value)}>
                          <option value="codex">OpenAI Codex CLI</option>
                          <option value="claude_code">Claude Code CLI</option>
                          <option value="opencode">OpenCode (ACP)</option>
                          <option value="gemini_cli">Gemini CLI (ACP)</option>
                          <option value="acp_test">Kumepo ACP Test Agent [TEST]</option>
                        </select>
                      </Field>
                      <Field label="指令" htmlFor="dispatch-prompt" hint="Agent 会在你电脑上的隔离 Git Worktree 中执行。">
                        <textarea
                          id="dispatch-prompt"
                          ref={dispatchPromptRef}
                          className="km-textarea mono-input"
                          rows={4}
                          placeholder="例如：修复登录页在折叠屏上按钮遮挡输入框的问题，并补充单元测试"
                          value={dispatchPrompt}
                          onChange={(e) => setDispatchPrompt(e.target.value)}
                        />
                      </Field>
                      <div className="form-actions">
                        <button type="button" className="km-btn km-btn-primary" onClick={() => void handleDispatchRun()} disabled={busyKey === "dispatch"}>
                          {busyKey === "dispatch" ? "派发中…" : "派发到 Runner"}
                        </button>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              {/* Runs */}
              <SectionHeader title="执行记录" count={runs.length} />
              <div className="list-group">
                {cloudLoading ? (
                  <SkeletonRows rows={3} label="正在加载执行记录…" />
                ) : runs.length === 0 ? (
                  <EmptyState
                    title="还没有执行记录"
                    description="派发的任务会在这里显示状态、事件日志与代码 Diff。"
                    showPepo={false}
                    icon={<Terminal size={20} />}
                    action={
                      <button type="button" className="km-btn km-btn-sm" onClick={() => dispatchPromptRef.current?.focus()}>
                        派发第一个任务
                      </button>
                    }
                  />
                ) : (
                  <div className="table-wrap">
                    <table className={`data-table ${highDensityLogs ? "is-dense" : ""}`}>
                      <thead>
                        <tr>
                          <th scope="col">状态</th>
                          <th scope="col">Agent</th>
                          <th scope="col">指令</th>
                          <th scope="col" className="hide-sm">项目</th>
                          <th scope="col" className="hide-sm">创建时间</th>
                          <th scope="col" className="col-actions">
                            <span className="sr-only">操作</span>
                          </th>
                        </tr>
                      </thead>
                      <tbody>
                        {runs.map((r) => {
                          const open = selectedRunId === r.id;
                          const diffs = open ? selectedRunEvents.filter((ev) => ev.diff_unified) : [];
                          return (
                            <React.Fragment key={r.id}>
                              <tr className={open ? "is-open" : undefined}>
                                <td>
                                  <StatusBadge tone={runStatusTone(r.status)} dot>
                                    {r.status}
                                  </StatusBadge>
                                </td>
                                <td className="mono nowrap">
                                  {r.adapter_id}
                                  {r.adapter_id === "acp_test" && <span className="test-tag">TEST</span>}
                                  {r.model_id && <div className="muted small">{r.model_id}</div>}
                                </td>
                                <td className="cell-prompt">
                                  <div className="clamp-2">{r.prompt}</div>
                                  {r.diff_summary && <div className="muted small mono">{r.diff_summary}</div>}
                                </td>
                                <td className="hide-sm">{projectNameById.get(r.project_id) ?? <code className="code-inline">{r.project_id}</code>}</td>
                                <td className="hide-sm nowrap muted">{formatDateTime(r.created_at)}</td>
                                <td className="col-actions">
                                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => void handleLoadRunEvents(r.id)} aria-expanded={open}>
                                    {open ? "收起" : "日志 & Diff"}
                                  </button>
                                </td>
                              </tr>
                              {open && (
                                <tr className="run-detail-row">
                                  <td colSpan={6}>
                                    {runEventsLoading ? (
                                      <div className="muted small">正在加载事件日志…</div>
                                    ) : runEventsError ? (
                                      <div className="inline-error">
                                        <span>{runEventsError}</span>
                                        <button
                                          type="button"
                                          className="km-btn km-btn-sm"
                                          onClick={() => {
                                            setSelectedRunId(null);
                                            void handleLoadRunEvents(r.id);
                                          }}
                                        >
                                          重试
                                        </button>
                                      </div>
                                    ) : (
                                      <>
                                        <div className={`km-terminal run-log ${highDensityLogs ? "is-dense" : ""}`} role="log" aria-label="Agent 事件日志">
                                          {selectedRunEvents.length === 0 ? (
                                            <div className="log-empty">暂无事件日志</div>
                                          ) : (
                                            selectedRunEvents.map((ev) => (
                                              <div key={ev.sequence} className="log-line">
                                                <span className="log-seq">{ev.sequence}</span>
                                                <span className={`log-kind kind-${ev.kind.replace(/[^a-z_]/gi, "")}`}>{ev.kind}</span>
                                                <span className="log-text">{ev.text ?? (ev.diff_unified ? "（代码 Diff，见下方）" : "")}</span>
                                              </div>
                                            ))
                                          )}
                                        </div>
                                        {diffs.map((ev) => (
                                          <div key={`diff-${ev.sequence}`} className="diff-view">
                                            <div className="diff-view-header">
                                              <span className="mono">Diff · 事件 #{ev.sequence}</span>
                                            </div>
                                            <pre className="diff-view-body">
                                              {ev.diff_unified!.split("\n").map((line, i) => (
                                                <span
                                                  key={i}
                                                  className={
                                                    line.startsWith("+") && !line.startsWith("+++")
                                                      ? "km-diff-add"
                                                      : line.startsWith("-") && !line.startsWith("---")
                                                        ? "km-diff-del"
                                                        : line.startsWith("@@")
                                                          ? "diff-hunk"
                                                          : "diff-ctx"
                                                  }
                                                >
                                                  {line}
                                                  {"\n"}
                                                </span>
                                              ))}
                                            </pre>
                                          </div>
                                        ))}
                                      </>
                                    )}
                                  </td>
                                </tr>
                              )}
                            </React.Fragment>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </section>
          )}

          {/* ---------------- BUG CENTER ---------------- */}
          {tab === "bugs" && (
            <section aria-label="Bug 中心">
              <div className="page-toolbar">
                <span className="toolbar-text muted">{bugs.length} 条反馈</span>
                <div className="toolbar-actions">
                  <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => openCapture("bug")}>
                    <Bug size={14} aria-hidden /> 截图报告 Bug
                  </button>
                </div>
              </div>
              {cloudLoading && bugs.length === 0 ? (
                <div className="list-group">
                  <SkeletonRows rows={3} label="正在加载 Bug…" />
                </div>
              ) : bugs.length === 0 ? (
                <div className="list-group">
                  <EmptyState
                    title="暂无 Bug 反馈"
                    description={
                      <>
                        可截图上报，或在项目中开启公开反馈页 <code className="code-inline">/f/:slug</code>。
                      </>
                    }
                    pepoState="verifying"
                    pepoVariant={pepoVariant}
                    showPepo={showPepoDecor}
                    darkMode={darkMode}
                    icon={<Bug size={20} />}
                    action={
                      <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => openCapture("bug")}>
                        <Bug size={14} aria-hidden /> 报告 Bug
                      </button>
                    }
                  />
                </div>
              ) : (
                <div className={`list-group ${compactMode ? "is-compact" : ""}`}>
                  {bugs.map((b) => {
                    const dups = bugDuplicates[b.id];
                    return (
                      <div key={b.id} className="row row-block">
                        <div className="row-line">
                          <span className="row-icon" aria-hidden>
                            <Bug size={15} />
                          </span>
                          <div className="row-main">
                            <div className="row-title">{b.title}</div>
                            {b.description && <div className="row-meta-text clamp-2 pre-wrap">{b.description}</div>}
                            <div className="row-meta">
                              <StatusBadge tone={bugStatusTone(b.status)}>{b.status}</StatusBadge>
                              <span>{formatDateTime(b.created_at)}</span>
                              {b.analysis_json && <span className="km-badge km-badge-brand">已分析</span>}
                            </div>
                          </div>
                        </div>
                        {conn.mode === "self_hosted" && (
                          <div className="row-toolbar">
                            <button type="button" className="km-btn km-btn-sm" onClick={() => void handleAnalyzeBug(b.id)} disabled={busyKey === `analyze:${b.id}`}>
                              <Sparkles size={14} aria-hidden /> {busyKey === `analyze:${b.id}` ? "分析中…" : "多模态 AI 分析"}
                            </button>
                            {b.analysis_json && (
                              <button type="button" className="km-btn km-btn-primary km-btn-sm" onClick={() => void handleAcceptBugDrafts(b.id)}>
                                <Check size={14} aria-hidden /> 采纳验证优先 Todo 链
                              </button>
                            )}
                            <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => void handleCheckBugDuplicates(b.id)}>
                              检查重复
                            </button>
                          </div>
                        )}
                        {dups && (
                          <div className="inline-output">
                            {dups.length === 0 ? (
                              <span className="muted">未发现疑似重复。</span>
                            ) : (
                              <>
                                <span className="muted">疑似重复</span>
                                {dups.map((d) => (
                                  <span key={d.bug_id} className="km-badge">
                                    {d.title} · {Math.round(d.similarity_score * 100)}%
                                  </span>
                                ))}
                              </>
                            )}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </section>
          )}

          {/* ---------------- WORKSPACE ---------------- */}
          {tab === "workspace" && (
            <section aria-label="工作空间">
              <div className="grid-2">
                <div className="km-card panel">
                  <div className="panel-header">
                    <h3 className="panel-title">实例连接</h3>
                    <StatusBadge tone={conn.mode === "local" ? "neutral" : syncState === "error" ? "danger" : wsStatus === "connected" ? "green" : "yellow"} dot>
                      {conn.mode === "local" ? "本地模式" : syncState === "error" ? "同步失败" : connectionLabel}
                    </StatusBadge>
                  </div>
                  <dl className="kv-list">
                    <div>
                      <dt>模式</dt>
                      <dd>{conn.mode === "local" ? "本地（离线，仅此浏览器）" : "自托管 Cloudflare Relay"}</dd>
                    </div>
                    <div>
                      <dt>Backend</dt>
                      <dd className="mono">{conn.backendUrl}</dd>
                    </div>
                    <div>
                      <dt>用户</dt>
                      <dd>{conn.userName}</dd>
                    </div>
                    <div>
                      <dt>Workspace</dt>
                      <dd className="mono">{conn.workspaceId ?? "—"}</dd>
                    </div>
                  </dl>

                  <div className="panel-divider" />
                  <h4 className="panel-subtitle">连接自托管 Relay</h4>
                  <p className="panel-text">支持本地模式，或部署到你自己的 Cloudflare 免费套餐。</p>
                  <div className="form-stack">
                    <Field label="Backend URL" htmlFor="setup-url">
                      <input id="setup-url" className="km-input" placeholder="https://kumepo.xxx.workers.dev" value={setupUrl} onChange={(e) => setSetupUrl(e.target.value)} />
                    </Field>
                    <Field label="Bootstrap Token" htmlFor="setup-token" hint="首次部署时生成的一次性令牌，使用后即失效。">
                      <input id="setup-token" className="km-input" type="password" autoComplete="off" value={bootstrapToken} onChange={(e) => setBootstrapToken(e.target.value)} />
                    </Field>
                    <Field label="Owner 显示名" htmlFor="setup-owner">
                      <input id="setup-owner" className="km-input" placeholder="Owner" value={ownerName} onChange={(e) => setOwnerName(e.target.value)} />
                    </Field>
                    <div className="form-actions">
                      <button type="button" className="km-btn km-btn-primary" onClick={() => void handleBootstrapClaim()}>
                        初始化 Owner 并连接
                      </button>
                      <button type="button" className="km-btn km-btn-ghost" onClick={handleSwitchToLocal}>
                        切回纯本地模式
                      </button>
                    </div>
                  </div>
                </div>

                <div className="km-card panel">
                  <div className="panel-header">
                    <h3 className="panel-title">团队协作与配额</h3>
                  </div>
                  {conn.mode === "self_hosted" ? (
                    <div className="form-actions">
                      <button type="button" className="km-btn" onClick={() => void handleCreateInvite()}>
                        <Users size={14} aria-hidden /> 生成团队邀请码
                      </button>
                      <button type="button" className="km-btn km-btn-ghost" onClick={() => void handleExportBackup()}>
                        <Download size={14} aria-hidden /> 导出 JSON 备份
                      </button>
                    </div>
                  ) : (
                    <p className="panel-text">连接自托管 Relay 后可邀请成员、导出完整备份。</p>
                  )}
                  {inviteOutput && (
                    <div className="inline-output is-block">
                      <span className="muted small">邀请码（Developer，最多 5 次，72h 有效）</span>
                      <div className="terminal-with-copy">
                        <code className="code-inline code-wrap">{inviteOutput}</code>
                        <button type="button" className="icon-btn icon-btn-sm" onClick={() => void copyText(inviteOutput, "邀请码已复制")} aria-label="复制邀请码">
                          <Copy size={13} />
                        </button>
                      </div>
                    </div>
                  )}
                  <div className="panel-divider" />
                  <h4 className="panel-subtitle">Cloudflare Free Plan 用量</h4>
                  {usageSummary ? null : (
                    <p className="panel-text">
                      {conn.mode === "self_hosted" ? "暂未获取到用量数据，以下为免费套餐参考上限：" : "本地模式不消耗 Cloudflare 配额。免费套餐参考上限："}
                    </p>
                  )}
                  <pre className="km-terminal">
                    {JSON.stringify(usageSummary ?? { mode: conn.mode, free_tier: "Workers 100k/day, D1 5M reads / 100k writes" }, null, 2)}
                  </pre>
                </div>
              </div>
            </section>
          )}

          {/* ---------------- SETTINGS ---------------- */}
          {tab === "settings" && (
            <section aria-label="设置">
              <div className="grid-2">
                <div>
                  <form className="km-card panel" onSubmit={handleCreateProvider}>
                    <div className="panel-header">
                      <h3 className="panel-title">AI Provider</h3>
                    </div>
                    <p className="panel-text">
                      Cloud Gateway 模式下 API Key 在 D1 中以 AES-256-GCM 密文保存，并在你的 Worker 中解密转发（非零知识 E2EE）。
                    </p>
                    <div className="form-stack">
                      <Field label="显示名称" htmlFor="prov-name">
                        <input id="prov-name" className="km-input" placeholder="OpenAI / Anthropic / DeepSeek" value={provName} onChange={(e) => setProvName(e.target.value)} />
                      </Field>
                      <div className="field-row">
                        <Field label="密钥位置" htmlFor="prov-location">
                          <select id="prov-location" className="km-select" value={provLocation} onChange={(e) => setProvLocation(e.target.value as "cloud_gateway" | "device_only" | "runner_only")}>
                            <option value="cloud_gateway">Cloud Gateway（加密转发）</option>
                            <option value="device_only">Device Only（仅本机）</option>
                            <option value="runner_only">Runner Only（本地电脑 / Ollama）</option>
                          </select>
                        </Field>
                        <Field label="协议" htmlFor="prov-protocol">
                          <select id="prov-protocol" className="km-select" value={provProtocol} onChange={(e) => setProvProtocol(e.target.value)}>
                            <option value="openai_chat">OpenAI Chat Completions</option>
                            <option value="openai_responses">OpenAI Responses</option>
                            <option value="anthropic_messages">Anthropic Messages</option>
                            <option value="gemini_generate">Google Gemini</option>
                            <option value="openai_compatible">OpenAI-Compatible 中转</option>
                            <option value="mock_test">Mock Test Provider [TEST ONLY]</option>
                          </select>
                        </Field>
                      </div>
                      <Field label="Base URL" htmlFor="prov-base">
                        <input id="prov-base" className="km-input mono-input" placeholder="https://" value={provBaseUrl} onChange={(e) => setProvBaseUrl(e.target.value)} />
                      </Field>
                      <Field label="默认模型" htmlFor="prov-model">
                        <input id="prov-model" className="km-input mono-input" value={provModel} onChange={(e) => setProvModel(e.target.value)} />
                      </Field>
                      <Field label="API Key" htmlFor="prov-key" hint="保存后仅显示掩码，明文绝不回传。">
                        <input id="prov-key" className="km-input" type="password" autoComplete="off" value={provApiKey} onChange={(e) => setProvApiKey(e.target.value)} />
                      </Field>
                      <label className="check-label">
                        <input type="checkbox" checked={provVision} onChange={(e) => setProvVision(e.target.checked)} />
                        支持图片视觉分析（Vision）
                      </label>
                      <div className="form-actions">
                        <button type="submit" className="km-btn km-btn-primary">
                          保存 Provider
                        </button>
                      </div>
                    </div>
                  </form>

                  <SectionHeader
                    title="已配置 Provider"
                    count={providers.length}
                    actions={
                      providers.length > 0 ? (
                        <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => void handleRotateKeys()}>
                          轮换加密主密钥
                        </button>
                      ) : undefined
                    }
                  />
                  <div className="list-group">
                    {providers.length === 0 ? (
                      <div className="row row-empty muted">
                        {conn.mode === "self_hosted" ? "还没有 Provider。保存一个后即可使用 AI 整理与 Bug 分析。" : "连接自托管 Relay 后可保存加密 Provider。"}
                      </div>
                    ) : (
                      providers.map((p) => (
                        <label key={p.id} className="row provider-row">
                          <input
                            type="radio"
                            name="active_provider"
                            checked={(selectedProviderId || providers[0]?.id) === p.id}
                            onChange={() => setSelectedProviderId(p.id)}
                            aria-label={`使用 ${p.display_name}`}
                          />
                          <div className="row-main">
                            <div className="row-title">
                              {p.display_name}
                              {p.protocol === "mock_test" && <span className="test-tag">TEST</span>}
                              {!p.enabled && <span className="km-badge">已停用</span>}
                            </div>
                            <div className="row-meta">
                              <span className="mono">{p.protocol}</span>
                              <span className="mono">{p.default_model}</span>
                              <span>{p.credential_location}</span>
                              <span>
                                Key <code className="code-inline">{p.key_hint ?? "none"}</code>
                              </span>
                            </div>
                          </div>
                          <button
                            type="button"
                            className="km-btn km-btn-ghost km-btn-sm"
                            disabled={busyKey === `provider:${p.id}`}
                            onClick={(e) => {
                              e.preventDefault();
                              void handleTestProvider(p.id);
                            }}
                          >
                            {busyKey === `provider:${p.id}` ? "测试中…" : "测试连接"}
                          </button>
                        </label>
                      ))
                    )}
                  </div>
                </div>

                <div>
                  <div className="km-card panel">
                    <div className="panel-header">
                      <h3 className="panel-title">外观</h3>
                    </div>
                    <div className="form-stack">
                      <div className="setting-row">
                        <div>
                          <div className="setting-label">主题</div>
                          <div className="field-hint">浅色 / 深色</div>
                        </div>
                        <div className="segmented" role="radiogroup" aria-label="主题">
                          <button type="button" role="radio" aria-checked={!darkMode} className={!darkMode ? "active" : ""} onClick={() => setDarkMode(false)}>
                            <Sun size={13} aria-hidden /> 浅色
                          </button>
                          <button type="button" role="radio" aria-checked={darkMode} className={darkMode ? "active" : ""} onClick={() => setDarkMode(true)}>
                            <Moon size={13} aria-hidden /> 深色
                          </button>
                        </div>
                      </div>
                      <label className="setting-row">
                        <div>
                          <div className="setting-label">紧凑列表</div>
                          <div className="field-hint">减少行高，一屏显示更多任务。</div>
                        </div>
                        <input type="checkbox" className="switch" checked={compactMode} onChange={(e) => setCompactMode(e.target.checked)} />
                      </label>
                      <label className="setting-row">
                        <div>
                          <div className="setting-label">高密度 Agent 日志</div>
                          <div className="field-hint">更小字号的事件日志与执行表格。</div>
                        </div>
                        <input type="checkbox" className="switch" checked={highDensityLogs} onChange={(e) => setHighDensityLogs(e.target.checked)} />
                      </label>
                    </div>
                  </div>

                  <div className="km-card panel">
                    <div className="panel-header">
                      <h3 className="panel-title">Pepo</h3>
                      <PepoAvatar state="idle" variant={pepoVariant} accessory={pepoAccessory} size={40} darkMode={darkMode} reducedMotion />
                    </div>
                    <div className="form-stack">
                      <label className="setting-row">
                        <div>
                          <div className="setting-label">显示 Pepo</div>
                          <div className="field-hint">在「今天」状态行与空状态中显示小熊插画。</div>
                        </div>
                        <input type="checkbox" className="switch" checked={showPepoDecor} onChange={(e) => setShowPepoDecor(e.target.checked)} />
                      </label>
                      <div className="field-row">
                        <Field label="配色" htmlFor="pepo-variant">
                          <select id="pepo-variant" className="km-select" value={pepoVariant} onChange={(e) => setPepoVariant(e.target.value as PepoVariant)}>
                            <option value="cream">珊瑚橘 Coral（默认）</option>
                            <option value="lavender">蜂蜜焦糖 Honey</option>
                            <option value="mint">陶土暖红 Terracotta</option>
                            <option value="sky">暖可可 Cocoa</option>
                            <option value="peach">蜜桃珊瑚 Peach</option>
                            <option value="monochrome">单色轮廓 Mono</option>
                          </select>
                        </Field>
                        <Field label="配饰" htmlFor="pepo-accessory">
                          <select
                            id="pepo-accessory"
                            className="km-select"
                            value={pepoAccessory}
                            onChange={(e) => setPepoAccessory(e.target.value as "none" | "scarf" | "glasses" | "beret")}
                          >
                            <option value="none">无</option>
                            <option value="scarf">小围巾</option>
                            <option value="glasses">圆框眼镜</option>
                            <option value="beret">贝雷帽</option>
                          </select>
                        </Field>
                      </div>
                    </div>
                  </div>

                  <div className="km-card panel">
                    <div className="panel-header">
                      <h3 className="panel-title">关于</h3>
                    </div>
                    <dl className="kv-list">
                      <div>
                        <dt>版本</dt>
                        <dd className="mono">0.1.0</dd>
                      </div>
                      <div>
                        <dt>License</dt>
                        <dd>PolyForm-Noncommercial-1.0.0（非商业免费，源码开放）</dd>
                      </div>
                    </dl>
                  </div>
                </div>
              </div>
            </section>
          )}
        </main>
      </div>

      {/* ============ Mobile Bottom Navigation ============ */}
      <nav className="mobile-bottom-nav" aria-label="移动端导航">
        <button type="button" className={`mobile-nav-btn ${tab === "today" ? "active" : ""}`} onClick={() => goTo("today")} aria-current={tab === "today" ? "page" : undefined}>
          <Sparkles size={20} aria-hidden />
          <span>今天</span>
        </button>
        <button type="button" className={`mobile-nav-btn ${tab === "inbox" ? "active" : ""}`} onClick={() => goTo("inbox")} aria-current={tab === "inbox" ? "page" : undefined}>
          <Inbox size={20} aria-hidden />
          <span>收件箱</span>
        </button>
        <button type="button" className="mobile-capture-btn" onClick={() => openCapture()} aria-label="快速记录">
          <Plus size={22} aria-hidden />
        </button>
        <button type="button" className={`mobile-nav-btn ${tab === "agents" ? "active" : ""}`} onClick={() => goTo("agents")} aria-current={tab === "agents" ? "page" : undefined}>
          <Cpu size={20} aria-hidden />
          <span>Agent</span>
          {pendingApprovals.length > 0 && <span className="mobile-nav-dot" aria-label={`${pendingApprovals.length} 个待审批`} />}
        </button>
        <button
          type="button"
          className={`mobile-nav-btn ${["tasks", "projects", "bugs", "workspace", "settings"].includes(tab) ? "active" : ""}`}
          onClick={() => setMoreOpen(true)}
          aria-haspopup="dialog"
        >
          <Ellipsis size={20} aria-hidden />
          <span>更多</span>
        </button>
      </nav>

      {/* ============ Mobile "More" sheet ============ */}
      {moreOpen && (
        <div className="modal-backdrop is-sheet" onClick={() => setMoreOpen(false)}>
          <div className="modal-sheet more-sheet" onClick={(e) => e.stopPropagation()} role="dialog" aria-modal="true" aria-label="全部页面">
            <div className="modal-header">
              <h2 className="modal-title">全部页面</h2>
              <button type="button" className="icon-btn" onClick={() => setMoreOpen(false)} aria-label="关闭">
                <X size={16} />
              </button>
            </div>
            <div className="list-group">
              {navGroups.flatMap((g) => g.items).map(({ id, label, icon: Icon, count, alert }) => (
                <button key={id} type="button" className={`row more-row ${tab === id ? "active" : ""}`} onClick={() => goTo(id)}>
                  <Icon size={16} />
                  <span className="row-main">{label}</span>
                  {count !== undefined && <span className={`nav-count ${alert ? "is-alert" : ""}`}>{count}</span>}
                </button>
              ))}
            </div>
            <div className="sync-status more-sync">
              <span className={`status-dot is-${connectionTone}`} aria-hidden />
              <span className="sync-text">
                {isOffline ? "离线 · 本地保存" : connectionLabel}
                {isCloud && <span className="sync-sub">上次同步 {formatRelative(lastSyncedAt)}</span>}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* ============ Quick Capture / Multimodal Bug Sheet ============ */}
      {captureOpen && (
        <div className="modal-backdrop" onClick={() => setCaptureOpen(false)}>
          <div className="modal-sheet" onClick={(e) => e.stopPropagation()} role="dialog" aria-modal="true" aria-labelledby="capture-title">
            <div className="modal-header">
              <div>
                <h2 id="capture-title" className="modal-title">
                  快速记录
                </h2>
                <p className="modal-subtitle">原始记录会先安全保存，离线也不丢；截图自动压缩并移除 EXIF。</p>
              </div>
              <button type="button" className="icon-btn" onClick={() => setCaptureOpen(false)} aria-label="关闭">
                <X size={16} />
              </button>
            </div>

            <div className="segmented capture-kinds" role="radiogroup" aria-label="记录类型">
              {(
                [
                  ["auto", "自动分类"],
                  ["todo", "待办"],
                  ["idea", "灵感"],
                  ["bug", "Bug"],
                ] as const
              ).map(([k, lbl]) => (
                <button key={k} type="button" role="radio" aria-checked={captureKind === k} className={captureKind === k ? "active" : ""} onClick={() => setCaptureKind(k)}>
                  {lbl}
                </button>
              ))}
            </div>

            <textarea
              className="km-textarea"
              rows={5}
              autoFocus
              placeholder={
                captureKind === "bug"
                  ? "描述 Bug：发生了什么、期望是什么（例如：折叠屏展开后按钮挡住输入框）"
                  : "随手写下灵感或待办…"
              }
              value={captureText}
              onChange={(e) => setCaptureText(e.target.value)}
              onPaste={(e) => {
                const file = Array.from(e.clipboardData.files).find((f) => f.type.startsWith("image/"));
                if (file) {
                  e.preventDefault();
                  void handleCaptureFile(file);
                }
              }}
              onKeyDown={(e) => {
                if (e.key === "Enter" && (e.metaKey || e.ctrlKey)) {
                  e.preventDefault();
                  void handleSaveCapture();
                }
              }}
              aria-label="记录内容"
            />

            {captureScreenshot ? (
              <div className="attachment-chip">
                <ImageIcon size={14} aria-hidden />
                <span className="attachment-name">{captureScreenshot.filename}</span>
                <span className="muted small">{Math.round(captureScreenshot.size_bytes / 1024)} KiB · EXIF 已清除</span>
                <button type="button" className="icon-btn icon-btn-sm" onClick={() => setCaptureScreenshot(null)} aria-label="移除截图">
                  <X size={13} />
                </button>
              </div>
            ) : (
              <label
                className={`dropzone ${captureDragOver ? "is-over" : ""}`}
                onDragOver={(e) => {
                  e.preventDefault();
                  setCaptureDragOver(true);
                }}
                onDragLeave={() => setCaptureDragOver(false)}
                onDrop={(e) => {
                  e.preventDefault();
                  setCaptureDragOver(false);
                  void handleCaptureFile(e.dataTransfer.files?.[0]);
                }}
              >
                <Upload size={16} aria-hidden />
                <span>
                  拖入、粘贴或<span className="link-text">选择截图</span>
                </span>
                <span className="muted small">PNG / JPEG / WebP，自动压缩并去除 EXIF</span>
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  className="sr-only"
                  onChange={(e) => void handleCaptureFile(e.target.files?.[0])}
                />
              </label>
            )}

            <div className="capture-options">
              <button
                type="button"
                className={`km-btn km-btn-sm ${isRecording ? "km-btn-danger" : ""}`}
                onClick={() => setIsRecording((r) => !r)}
                aria-pressed={isRecording}
              >
                <Mic size={14} aria-hidden /> {isRecording ? "停止录音指示" : "语音记录"}
              </button>
              <select className="km-select capture-project" value={captureProjectId} onChange={(e) => setCaptureProjectId(e.target.value)} aria-label="归属项目">
                <option value="">个人收件箱（稍后选项目）</option>
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="modal-footer">
              <span className="muted small hide-sm">Ctrl / ⌘ + Enter 保存</span>
              <button type="button" className="km-btn km-btn-ghost" onClick={() => setCaptureOpen(false)}>
                取消
              </button>
              <button type="button" className="km-btn km-btn-primary" onClick={() => void handleSaveCapture()} disabled={!captureText.trim() && !captureScreenshot}>
                {captureKind === "bug" ? "保存 Bug" : "保存记录"}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ============ Toast ============ */}
      {notice && (
        <div className={`toast toast-${notice.kind}`} role={notice.kind === "error" ? "alert" : "status"}>
          <span className={`status-dot is-${notice.kind === "error" ? "err" : notice.kind === "ok" ? "ok" : "warn"}`} aria-hidden />
          <span className="toast-text">{notice.text}</span>
          <button type="button" className="icon-btn icon-btn-sm" onClick={() => setNotice(null)} aria-label="关闭提示">
            <X size={13} />
          </button>
        </div>
      )}
    </div>
  );
};

