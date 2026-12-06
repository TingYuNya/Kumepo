import React from "react";
import { CalendarDays, Check, Pause, Play } from "lucide-react";
import type { Task } from "@kumepo/schemas";

const PRIORITY_LABEL: Record<string, string> = {
  none: "",
  low: "低",
  medium: "中",
  high: "高",
  urgent: "紧急",
};

const STATUS_LABEL: Record<string, string> = {
  inbox: "收件箱",
  open: "待办",
  in_progress: "进行中",
  blocked: "受阻",
  done: "已完成",
  canceled: "已取消",
  archived: "已归档",
};

export function taskStatusLabel(status: string): string {
  return STATUS_LABEL[status] ?? status;
}

export function priorityLabel(priority: string): string {
  return PRIORITY_LABEL[priority] ?? priority;
}

function localDateKey(d: Date): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

/** Returns a human label for the task due date plus whether it is overdue. */
export function describeDue(task: Task): { label: string; overdue: boolean; today: boolean } | null {
  const now = new Date();
  const todayKey = localDateKey(now);
  let key: string | null = null;
  let timeLabel = "";
  if (task.all_day_date) {
    key = task.all_day_date.slice(0, 10);
  } else if (task.due_at) {
    const d = new Date(task.due_at);
    if (!Number.isNaN(d.getTime())) {
      key = localDateKey(d);
      timeLabel = ` ${d.toLocaleTimeString("zh-CN", { hour: "2-digit", minute: "2-digit" })}`;
    }
  }
  if (!key) return null;
  const isDone = task.status === "done" || task.status === "canceled" || task.status === "archived";
  const tomorrow = new Date(now);
  tomorrow.setDate(now.getDate() + 1);
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  let label: string;
  if (key === todayKey) label = "今天";
  else if (key === localDateKey(tomorrow)) label = "明天";
  else if (key === localDateKey(yesterday)) label = "昨天";
  else {
    const [y, m, d] = key.split("-");
    label = y === String(now.getFullYear()) ? `${Number(m)}月${Number(d)}日` : `${y}-${m}-${d}`;
  }
  const overdue =
    !isDone && (key < todayKey || (task.due_at != null && !task.all_day_date && new Date(task.due_at).getTime() < now.getTime()));
  return { label: label + timeLabel, overdue, today: key === todayKey };
}

interface TaskRowProps {
  task: Task;
  projectName?: string | null;
  showStatus?: boolean;
  onToggle: (task: Task) => void;
  onSetInProgress?: (task: Task, inProgress: boolean) => void;
}

export const TaskRow: React.FC<TaskRowProps> = ({ task, projectName, showStatus = false, onToggle, onSetInProgress }) => {
  const done = task.status === "done";
  const due = describeDue(task);
  const prio = task.priority ?? "none";
  const inProgress = task.status === "in_progress";
  return (
    <div className={`row task-row prio-${prio} ${done ? "is-done" : ""}`}>
      <button
        type="button"
        className={`task-check ${done ? "checked" : ""}`}
        onClick={() => onToggle(task)}
        aria-label={done ? `标记为未完成：${task.title}` : `标记为完成：${task.title}`}
        aria-pressed={done}
      >
        <span className="task-check-ring">{done && <Check size={12} strokeWidth={3} aria-hidden />}</span>
      </button>
      <div className="row-main">
        <div className="row-title">{task.title}</div>
        {(due || prio !== "none" || projectName || task.tags.length > 0 || showStatus || inProgress) && (
          <div className="row-meta">
            {due && (
              <span className={`meta-due ${due.overdue ? "is-overdue" : ""} ${due.today && !due.overdue ? "is-today" : ""}`}>
                <CalendarDays size={12} aria-hidden />
                {due.overdue ? `已逾期 · ${due.label}` : due.label}
              </span>
            )}
            {prio !== "none" && <span className={`meta-prio prio-text-${prio}`}>{priorityLabel(prio)}优先级</span>}
            {(showStatus || inProgress) && !done && <span className="km-badge">{taskStatusLabel(task.status)}</span>}
            {projectName && <span className="km-badge km-badge-brand">{projectName}</span>}
            {task.tags.map((tag) => (
              <span key={tag} className="km-badge">
                #{tag}
              </span>
            ))}
          </div>
        )}
      </div>
      {onSetInProgress && !done && (
        <div className="row-actions">
          <button
            type="button"
            className="km-btn km-btn-ghost km-btn-sm"
            onClick={() => onSetInProgress(task, !inProgress)}
            aria-label={inProgress ? "移回待办" : "开始处理"}
            title={inProgress ? "移回待办" : "开始处理"}
          >
            {inProgress ? <Pause size={14} aria-hidden /> : <Play size={14} aria-hidden />}
            <span className="hide-sm">{inProgress ? "暂停" : "开始"}</span>
          </button>
        </div>
      )}
    </div>
  );
};
