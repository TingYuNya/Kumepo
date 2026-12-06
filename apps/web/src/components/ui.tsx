import React from "react";
import { CircleAlert, Lock, RefreshCw } from "lucide-react";
import type { PepoState, PepoVariant } from "@kumepo/mascot";
import { PepoAvatar } from "./PepoAvatar.js";

/* ------------------------------------------------------------------ */
/* Status → badge tone mapping (always text + tint, never colour only) */
/* ------------------------------------------------------------------ */

export type BadgeTone = "neutral" | "blue" | "green" | "peach" | "yellow" | "danger" | "brand";

export function badgeClass(tone: BadgeTone): string {
  return tone === "neutral" ? "km-badge" : `km-badge km-badge-${tone}`;
}

export function runStatusTone(status: string): BadgeTone {
  const s = status.toLowerCase();
  if (["running", "starting", "leased", "streaming"].includes(s)) return "blue";
  if (["succeeded", "success", "completed", "passed", "done", "merged"].includes(s)) return "green";
  if (["failed", "error", "errored", "timed_out", "timeout", "rejected"].includes(s)) return "danger";
  if (["waiting_approval", "awaiting_approval", "pending", "needs_review", "review"].includes(s)) return "yellow";
  if (["canceled", "cancelled", "aborted"].includes(s)) return "neutral";
  return "neutral";
}

export function bugStatusTone(status: string): BadgeTone {
  const s = status.toLowerCase();
  if (["resolved", "fixed", "closed", "verified", "done"].includes(s)) return "green";
  if (["verifying", "analyzing", "in_progress", "triaged"].includes(s)) return "blue";
  if (["duplicate", "wont_fix", "invalid", "archived"].includes(s)) return "neutral";
  return "peach";
}

export function riskTone(level: string): BadgeTone {
  const s = level.toLowerCase();
  if (["high", "critical", "destructive"].includes(s)) return "danger";
  if (["medium", "moderate"].includes(s)) return "yellow";
  return "neutral";
}

export function deviceTone(status: string): BadgeTone {
  if (status === "online") return "green";
  if (status === "revoked") return "danger";
  return "neutral";
}

export const StatusBadge: React.FC<{ tone: BadgeTone; children: React.ReactNode; dot?: boolean; title?: string }> = ({
  tone,
  children,
  dot = false,
  title,
}) => (
  <span className={badgeClass(tone)} title={title}>
    {dot && <span className={`badge-dot tone-${tone}`} aria-hidden />}
    {children}
  </span>
);

/* ------------------------------------------------------------------ */
/* States                                                              */
/* ------------------------------------------------------------------ */

export const EmptyState: React.FC<{
  title: string;
  description?: React.ReactNode;
  action?: React.ReactNode;
  pepoState?: PepoState;
  pepoVariant?: PepoVariant;
  showPepo?: boolean;
  darkMode?: boolean;
  icon?: React.ReactNode;
}> = ({ title, description, action, pepoState = "idle", pepoVariant = "cream", showPepo = true, darkMode = false, icon }) => (
  <div className="empty-state">
    {showPepo ? (
      <PepoAvatar state={pepoState} variant={pepoVariant} size={44} darkMode={darkMode} reducedMotion />
    ) : (
      icon && <span className="empty-icon">{icon}</span>
    )}
    <div className="empty-title">{title}</div>
    {description && <div className="empty-desc">{description}</div>}
    {action && <div className="empty-action">{action}</div>}
  </div>
);

export const SkeletonRows: React.FC<{ rows?: number; label?: string }> = ({ rows = 3, label = "正在加载…" }) => (
  <div className="skeleton-list" role="status" aria-live="polite">
    <span className="sr-only">{label}</span>
    {Array.from({ length: rows }).map((_, i) => (
      <div className="row skeleton-row" key={i} aria-hidden>
        <span className="skeleton skeleton-circle" />
        <div className="row-main">
          <span className="skeleton skeleton-line" style={{ width: `${62 - i * 9}%` }} />
          <span className="skeleton skeleton-line skeleton-line-sm" style={{ width: `${34 - i * 4}%` }} />
        </div>
      </div>
    ))}
  </div>
);

export const ErrorState: React.FC<{
  message: string;
  permissionDenied?: boolean;
  onRetry?: () => void;
  extraAction?: React.ReactNode;
}> = ({ message, permissionDenied = false, onRetry, extraAction }) => (
  <div className="banner banner-error" role="alert">
    {permissionDenied ? <Lock size={16} aria-hidden /> : <CircleAlert size={16} aria-hidden />}
    <div className="banner-body">
      <strong>{permissionDenied ? "没有访问权限" : "同步失败"}</strong>
      <span className="banner-text">
        {permissionDenied ? "当前账号无权访问此工作空间或资源。" : null}
        {message}
      </span>
    </div>
    <div className="banner-actions">
      {extraAction}
      {onRetry && (
        <button type="button" className="km-btn km-btn-sm" onClick={onRetry}>
          <RefreshCw size={14} aria-hidden /> 重试
        </button>
      )}
    </div>
  </div>
);

export const SectionHeader: React.FC<{ title: string; count?: number; actions?: React.ReactNode; tone?: "default" | "danger" }> = ({
  title,
  count,
  actions,
  tone = "default",
}) => (
  <div className={`section-header ${tone === "danger" ? "is-danger" : ""}`}>
    <h2 className="section-title">
      {title}
      {typeof count === "number" && <span className="section-count">{count}</span>}
    </h2>
    {actions && <div className="section-actions">{actions}</div>}
  </div>
);

export const Field: React.FC<{ label: string; hint?: React.ReactNode; htmlFor?: string; children: React.ReactNode }> = ({
  label,
  hint,
  htmlFor,
  children,
}) => (
  <div className="field">
    <label className="field-label" htmlFor={htmlFor}>
      {label}
    </label>
    {children}
    {hint && <div className="field-hint">{hint}</div>}
  </div>
);
