import React, { useState } from "react";
import { createRoot } from "react-dom/client";
import "@kumepo/design-system/styles.css";
import { renderPepoSvg } from "@kumepo/mascot";

/**
 * Kumepo Public Bug Feedback & Status Tracking Page (/f/:slug) (Section 10.1)
 * Zero access to private Workspace projects, tasks, members, or other reporters' bugs.
 */

const FeedbackApp: React.FC = () => {
  const pathParts = window.location.pathname.split("/").filter(Boolean);
  const initialSlug = pathParts[0] === "f" && pathParts[1] ? pathParts[1] : "";

  const [slug, setSlug] = useState(initialSlug);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [appVersion, setAppVersion] = useState("");
  const [deviceInfo, setDeviceInfo] = useState("");
  const [reproSteps, setReproSteps] = useState("");
  const [screenshot, setScreenshot] = useState<{ base64: string; mime: string; kb: number } | null>(null);
  const [submitted, setSubmitted] = useState<{ feedback_id: string; status_token: string } | null>(null);
  const [lookupToken, setLookupToken] = useState("");
  const [lookupResult, setLookupResult] = useState<Record<string, unknown> | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleFile = async (file: File) => {
    const bmp = await createImageBitmap(file);
    const scale = Math.min(1, 1280 / Math.max(bmp.width, bmp.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(bmp.width * scale));
    canvas.height = Math.max(1, Math.round(bmp.height * scale));
    canvas.getContext("2d")!.drawImage(bmp, 0, 0, canvas.width, canvas.height);
    bmp.close();
    const dataUrl = canvas.toDataURL("image/webp", 0.8);
    const base64 = dataUrl.split(",")[1] ?? "";
    setScreenshot({ base64, mime: "image/webp", kb: Math.round((base64.length * 3) / 4 / 1024) });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!slug.trim()) {
      setError("Missing feedback form slug");
      return;
    }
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
    }
  };

  const handleLookup = async () => {
    setError(null);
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
      setError(err instanceof Error ? err.message : "Lookup failed");
    }
  };

  return (
    <div style={{ maxWidth: 680, margin: "32px auto", padding: "0 16px" }}>
      <div className="km-card" style={{ marginBottom: 20, display: "flex", alignItems: "center", gap: 16 }}>
        <span dangerouslySetInnerHTML={{ __html: renderPepoSvg({ state: "verifying", size: 72 }) }} />
        <div>
          <h1 style={{ margin: 0, fontSize: "1.4rem" }}>kumepo. · 公开问题反馈</h1>
          <p style={{ margin: "4px 0 0", color: "var(--km-text-secondary)", fontSize: "0.88rem" }}>
            请勿上传包含密码、Token 或个人敏感信息的截图。截图会在提交前于本地压缩并自动清除 EXIF 元数据。
          </p>
        </div>
      </div>

      {error && (
        <div className="km-card km-card-compact" style={{ background: "var(--km-danger-surface)", color: "var(--km-danger-text)", marginBottom: 14, fontWeight: 700 }}>
          {error}
        </div>
      )}

      {submitted ? (
        <div className="km-card" style={{ background: "var(--km-accent-green)", marginBottom: 20 }}>
          <h2 style={{ marginTop: 0 }}>反馈已收到！</h2>
          <p>反馈编号：<code>{submitted.feedback_id}</code></p>
          <p>请妥善保存你的查询凭证（仅凭此凭证可查看本条反馈进度）：</p>
          <pre className="km-terminal">{submitted.status_token}</pre>
        </div>
      ) : (
        <form className="km-card" onSubmit={handleSubmit} style={{ display: "flex", flexDirection: "column", gap: 12, marginBottom: 20 }}>
          {!initialSlug && (
            <input className="km-input" placeholder="反馈表单 Slug" value={slug} onChange={(e) => setSlug(e.target.value)} required />
          )}
          <input className="km-input" placeholder="问题标题（必填）" value={title} onChange={(e) => setTitle(e.target.value)} required />
          <textarea className="km-textarea" rows={4} placeholder="详细描述你遇到的现象（必填）" value={description} onChange={(e) => setDescription(e.target.value)} required />
          <textarea className="km-textarea" rows={2} placeholder="复现步骤（选填）" value={reproSteps} onChange={(e) => setReproSteps(e.target.value)} />
          <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 10 }}>
            <input className="km-input" placeholder="软件版本（选填）" value={appVersion} onChange={(e) => setAppVersion(e.target.value)} />
            <input className="km-input" placeholder="设备 / 系统（选填）" value={deviceInfo} onChange={(e) => setDeviceInfo(e.target.value)} />
          </div>
          <label className="km-btn" style={{ width: "fit-content" }}>
            附加截图（自动压缩 & 去 EXIF）
            <input
              type="file"
              accept="image/png,image/jpeg,image/webp"
              style={{ display: "none" }}
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) void handleFile(f);
              }}
            />
          </label>
          {screenshot && <span className="km-badge km-badge-blue">已附带压缩截图 ({screenshot.kb} KiB)</span>}
          <button type="submit" className="km-btn km-btn-primary">提交 Bug 反馈</button>
        </form>
      )}

      <div className="km-card">
        <h3 style={{ marginTop: 0 }}>查询我的反馈进度</h3>
        <div style={{ display: "flex", gap: 8 }}>
          <input className="km-input" placeholder="粘贴你的 status_token (kmfb_...)" value={lookupToken} onChange={(e) => setLookupToken(e.target.value)} />
          <button className="km-btn km-btn-lavender" onClick={() => void handleLookup()}>查询</button>
        </div>
        {lookupResult && <pre className="km-terminal" style={{ marginTop: 12 }}>{JSON.stringify(lookupResult, null, 2)}</pre>}
      </div>
    </div>
  );
};

createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <FeedbackApp />
  </React.StrictMode>,
);
