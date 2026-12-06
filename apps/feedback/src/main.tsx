import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "@kumepo/design-system/styles.css";
import "./feedback.css";
import { renderPepoSvg } from "@kumepo/mascot";

/**
 * Kumepo Public Bug Feedback & Status Tracking Page (/f/:slug) (Section 10.1)
 * Zero access to private Workspace projects, tasks, members, or other reporters' bugs.
 */

function initialTheme(): "light" | "dark" {
  try {
    const saved = localStorage.getItem("kumepo:theme");
    if (saved === "dark" || saved === "light") return saved;
  } catch {
    // ignore
  }
  return typeof window !== "undefined" && window.matchMedia?.("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

const STATUS_LABELS: Record<string, string> = {
  new: "已收到",
  received: "已收到",
  open: "待处理",
  triaged: "已分诊",
  analyzing: "分析中",
  in_progress: "处理中",
  verifying: "验证中",
  resolved: "已解决",
  fixed: "已修复",
  closed: "已关闭",
  duplicate: "重复反馈",
  wont_fix: "暂不修复",
};

function statusTone(status: string): string {
  const s = status.toLowerCase();
  if (["resolved", "fixed", "closed", "verified"].includes(s)) return "km-badge km-badge-green";
  if (["in_progress", "verifying", "analyzing", "triaged"].includes(s)) return "km-badge km-badge-blue";
  if (["duplicate", "wont_fix"].includes(s)) return "km-badge";
  return "km-badge km-badge-peach";
}

const IconSun = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden>
    <circle cx="12" cy="12" r="4" />
    <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41" />
  </svg>
);
const IconMoon = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
    <path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z" />
  </svg>
);
const IconUpload = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
    <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
    <path d="m17 8-5-5-5 5" />
    <path d="M12 3v12" />
  </svg>
);
const IconCheck = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
    <path d="M20 6 9 17l-5-5" />
  </svg>
);

const FeedbackApp: React.FC = () => {
  const pathParts = window.location.pathname.split("/").filter(Boolean);
  const initialSlug = pathParts[0] === "f" && pathParts[1] ? pathParts[1] : "";

  const [theme, setTheme] = useState<"light" | "dark">(initialTheme);
  const [slug, setSlug] = useState(initialSlug);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [appVersion, setAppVersion] = useState("");
  const [deviceInfo, setDeviceInfo] = useState("");
  const [reproSteps, setReproSteps] = useState("");
  const [screenshot, setScreenshot] = useState<{ base64: string; mime: string; kb: number; name: string } | null>(null);
  const [processingShot, setProcessingShot] = useState(false);
  const [dragOver, setDragOver] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitted, setSubmitted] = useState<{ feedback_id: string; status_token: string } | null>(null);
  const [copied, setCopied] = useState(false);
  const [lookupToken, setLookupToken] = useState("");
  const [lookingUp, setLookingUp] = useState(false);
  const [lookupResult, setLookupResult] = useState<Record<string, unknown> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [lookupError, setLookupError] = useState<string | null>(null);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
  }, [theme]);

  const handleFile = async (file: File | undefined | null) => {
    if (!file) return;
    if (!/^image\/(png|jpeg|webp)$/.test(file.type)) {
      setError("仅支持 PNG / JPEG / WebP 截图");
      return;
    }
    setProcessingShot(true);
    try {
      const bmp = await createImageBitmap(file);
      const scale = Math.min(1, 1280 / Math.max(bmp.width, bmp.height));
      const canvas = document.createElement("canvas");
      canvas.width = Math.max(1, Math.round(bmp.width * scale));
      canvas.height = Math.max(1, Math.round(bmp.height * scale));
      canvas.getContext("2d")!.drawImage(bmp, 0, 0, canvas.width, canvas.height);
      bmp.close();
      const dataUrl = canvas.toDataURL("image/webp", 0.8);
      const base64 = dataUrl.split(",")[1] ?? "";
      setScreenshot({ base64, mime: "image/webp", kb: Math.round((base64.length * 3) / 4 / 1024), name: file.name });
    } catch (err) {
      setError(err instanceof Error ? err.message : "截图处理失败");
    } finally {
      setProcessingShot(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!slug.trim()) {
      setError("Missing feedback form slug");
      return;
    }
    setSubmitting(true);
    try {
      const res = await fetch(`/api/v1/public/feedback/${encodeURIComponent(slug.trim())}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          title,
          description,
          app_version: appVersion || undefined,
          device_info: deviceInfo || undefined,
          repro_steps: reproSteps || undefined,
          screenshot_base64: screenshot?.base64,
          screenshot_mime: screenshot?.mime,
        }),
      });
      const json = (await res.json()) as { feedback_id?: string; status_token?: string; error?: { message?: string } };
      if (!res.ok || !json.feedback_id || !json.status_token) {
        throw new Error(json.error?.message ?? `HTTP ${res.status}`);
      }
      setSubmitted({ feedback_id: json.feedback_id, status_token: json.status_token });
      setLookupToken(json.status_token);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to submit feedback");
    } finally {
      setSubmitting(false);
    }
  };

  const handleLookup = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setLookupError(null);
    if (!lookupToken.trim()) return;
    setLookingUp(true);
    try {
      const res = await fetch("/api/v1/public/feedback/status", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ status_token: lookupToken.trim() }),
      });
      const json = (await res.json()) as Record<string, unknown>;
      if (!res.ok) {
        throw new Error((json.error as { message?: string } | undefined)?.message ?? "Not found");
      }
      setLookupResult(json);
    } catch (err) {
      setLookupResult(null);
      setLookupError(err instanceof Error ? err.message : "Lookup failed");
    } finally {
      setLookingUp(false);
    }
  };

  const copyToken = async () => {
    if (!submitted) return;
    try {
      await navigator.clipboard.writeText(submitted.status_token);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  };

  const resetForm = () => {
    setSubmitted(null);
    setTitle("");
    setDescription("");
    setReproSteps("");
    setScreenshot(null);
    setCopied(false);
  };

  const resultStatus = typeof lookupResult?.status === "string" ? (lookupResult.status as string) : null;
  const knownKeys: Array<[string, string]> = [
    ["title", "标题"],
    ["feedback_id", "反馈编号"],
    ["created_at", "提交时间"],
    ["updated_at", "最近更新"],
    ["public_note", "处理说明"],
    ["resolution", "处理结果"],
  ];

  return (
    <div className="fb-page">
      <header className="fb-header">
        <div className="fb-brand">
          <span className="fb-mark" aria-hidden dangerouslySetInnerHTML={{ __html: renderPepoSvg({ state: "idle", variant: "monochrome", size: 20, reducedMotion: true }) }} />
          <span className="fb-wordmark">
            kumepo<span className="dot">.</span>
          </span>
          <span className="fb-divider" aria-hidden />
          <span className="fb-context">问题反馈{initialSlug ? ` · ${initialSlug}` : ""}</span>
        </div>
        <button
          type="button"
          className="fb-icon-btn"
          onClick={() => setTheme((t) => (t === "dark" ? "light" : "dark"))}
          aria-label={theme === "dark" ? "切换到浅色主题" : "切换到深色主题"}
        >
          {theme === "dark" ? <IconSun /> : <IconMoon />}
        </button>
      </header>

      <main className="fb-main">
        {submitted ? (
          <section className="km-card fb-card" aria-live="polite">
            <div className="fb-success-head">
              <span className="fb-success-icon">
                <IconCheck />
              </span>
              <div>
                <h1 className="fb-title">反馈已收到</h1>
                <p className="fb-sub">感谢你的反馈。开发者处理后，你可以用下方凭证查询进度。</p>
              </div>
            </div>
            <dl className="fb-kv">
              <div>
                <dt>反馈编号</dt>
                <dd className="fb-mono">{submitted.feedback_id}</dd>
              </div>
            </dl>
            <div className="fb-field">
              <span className="fb-label">查询凭证</span>
              <div className="fb-token-row">
                <code className="fb-token">{submitted.status_token}</code>
                <button type="button" className="km-btn km-btn-sm" onClick={() => void copyToken()}>
                  {copied ? "已复制" : "复制"}
                </button>
              </div>
              <span className="fb-hint">请妥善保存，仅凭此凭证可查看本条反馈的进度。</span>
            </div>
            <div className="fb-actions">
              <button type="button" className="km-btn km-btn-ghost" onClick={resetForm}>
                再提交一条
              </button>
            </div>
          </section>
        ) : (
          <form className="km-card fb-card" onSubmit={handleSubmit} noValidate={false}>
            <div>
              <h1 className="fb-title">报告问题</h1>
              <p className="fb-sub">描述你遇到的问题，开发者会收到并跟进。请勿上传包含密码、Token 或个人敏感信息的截图。</p>
            </div>

            {error && (
              <div className="fb-error" role="alert">
                <strong>提交失败</strong>
                <span>{error}</span>
              </div>
            )}

            {!initialSlug && (
              <div className="fb-field">
                <label className="fb-label" htmlFor="fb-slug">
                  反馈表单 Slug <span className="fb-req">*</span>
                </label>
                <input id="fb-slug" className="km-input" value={slug} onChange={(e) => setSlug(e.target.value)} required />
                <span className="fb-hint">通常包含在开发者给你的链接中：/f/&lt;slug&gt;</span>
              </div>
            )}

            <div className="fb-field">
              <label className="fb-label" htmlFor="fb-title">
                问题标题 <span className="fb-req">*</span>
              </label>
              <input id="fb-title" className="km-input" placeholder="一句话概括问题" value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={200} />
            </div>

            <div className="fb-field">
              <label className="fb-label" htmlFor="fb-desc">
                详细描述 <span className="fb-req">*</span>
              </label>
              <textarea
                id="fb-desc"
                className="km-textarea"
                rows={5}
                placeholder="发生了什么？你期望的结果是什么？"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                required
              />
            </div>

            <div className="fb-field">
              <label className="fb-label" htmlFor="fb-repro">
                复现步骤 <span className="fb-opt">选填</span>
              </label>
              <textarea id="fb-repro" className="km-textarea" rows={3} placeholder={"1. 打开…\n2. 点击…\n3. 看到…"} value={reproSteps} onChange={(e) => setReproSteps(e.target.value)} />
            </div>

            <div className="fb-grid">
              <div className="fb-field">
                <label className="fb-label" htmlFor="fb-version">
                  软件版本 <span className="fb-opt">选填</span>
                </label>
                <input id="fb-version" className="km-input" placeholder="例如 1.2.0" value={appVersion} onChange={(e) => setAppVersion(e.target.value)} />
              </div>
              <div className="fb-field">
                <label className="fb-label" htmlFor="fb-device">
                  设备 / 系统 <span className="fb-opt">选填</span>
                </label>
                <input id="fb-device" className="km-input" placeholder="例如 Pixel 8 · Android 15" value={deviceInfo} onChange={(e) => setDeviceInfo(e.target.value)} />
              </div>
            </div>

            <div className="fb-field">
              <span className="fb-label">
                截图 <span className="fb-opt">选填</span>
              </span>
              {screenshot ? (
                <div className="fb-shot">
                  <img src={`data:${screenshot.mime};base64,${screenshot.base64}`} alt="已附加的截图预览" />
                  <div className="fb-shot-meta">
                    <span className="fb-shot-name">{screenshot.name}</span>
                    <span className="fb-hint">已压缩为 WebP · {screenshot.kb} KiB · EXIF 已清除</span>
                  </div>
                  <button type="button" className="km-btn km-btn-ghost km-btn-sm" onClick={() => setScreenshot(null)}>
                    移除
                  </button>
                </div>
              ) : (
                <label
                  className={`fb-dropzone ${dragOver ? "is-over" : ""}`}
                  onDragOver={(e) => {
                    e.preventDefault();
                    setDragOver(true);
                  }}
                  onDragLeave={() => setDragOver(false)}
                  onDrop={(e) => {
                    e.preventDefault();
                    setDragOver(false);
                    void handleFile(e.dataTransfer.files?.[0]);
                  }}
                >
                  <IconUpload />
                  <span>
                    {processingShot ? (
                      "正在压缩…"
                    ) : (
                      <>
                        拖入截图，或<span className="fb-link">点击选择</span>
                      </>
                    )}
                  </span>
                  <span className="fb-hint">PNG / JPEG / WebP · 提交前在本地压缩并自动清除 EXIF 元数据</span>
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    className="fb-sr-only"
                    onChange={(e) => void handleFile(e.target.files?.[0])}
                  />
                </label>
              )}
            </div>

            <button type="submit" className="km-btn km-btn-primary fb-submit" disabled={submitting || processingShot}>
              {submitting ? "正在提交…" : "提交反馈"}
            </button>
          </form>
        )}

        <section className="km-card fb-card">
          <div>
            <h2 className="fb-title fb-title-sm">查询反馈进度</h2>
            <p className="fb-sub">输入提交后获得的查询凭证（kmfb_…）。</p>
          </div>
          <form className="fb-lookup" onSubmit={(e) => void handleLookup(e)}>
            <input
              className="km-input fb-mono-input"
              placeholder="kmfb_..."
              value={lookupToken}
              onChange={(e) => setLookupToken(e.target.value)}
              aria-label="查询凭证"
            />
            <button type="submit" className="km-btn" disabled={lookingUp || !lookupToken.trim()}>
              {lookingUp ? "查询中…" : "查询"}
            </button>
          </form>
          {lookupError && (
            <div className="fb-error" role="alert">
              <strong>查询失败</strong>
              <span>{lookupError}</span>
            </div>
          )}
          {lookupResult && (
            <div className="fb-result">
              {resultStatus && (
                <div className="fb-result-status">
                  <span className="fb-label">当前状态</span>
                  <span className={statusTone(resultStatus)}>{STATUS_LABELS[resultStatus] ?? resultStatus}</span>
                </div>
              )}
              <dl className="fb-kv">
                {knownKeys
                  .filter(([k]) => lookupResult[k] !== undefined && lookupResult[k] !== null && lookupResult[k] !== "")
                  .map(([k, label]) => (
                    <div key={k}>
                      <dt>{label}</dt>
                      <dd className={k.endsWith("_id") ? "fb-mono" : undefined}>{String(lookupResult[k])}</dd>
                    </div>
                  ))}
              </dl>
              <details className="fb-raw">
                <summary>原始响应</summary>
                <pre className="km-terminal">{JSON.stringify(lookupResult, null, 2)}</pre>
              </details>
            </div>
          )}
        </section>

        <p className="fb-footer">由 Kumepo 提供 · 此页面无法访问开发者的私有项目、任务或其他人的反馈。</p>
      </main>
    </div>
  );
};

createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <FeedbackApp />
  </React.StrictMode>,
);
