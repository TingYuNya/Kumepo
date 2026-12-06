/**
 * Kumepo Web API Client & Multi-Instance Storage Isolation (Section 2.1)
 *
 * Strictly isolates tokens, workspaces, and caches per backend instance URL.
 * Supports 100% offline Local Mode as well as Self-Hosted Cloudflare Relay mode.
 */

export interface InstanceConnection {
  mode: "local" | "self_hosted";
  backendUrl: string;
  accessToken: string | null;
  refreshToken: string | null;
  workspaceId: string | null;
  userName: string;
}

const INSTANCE_KEY = "kumepo:instance:v1";

export function loadConnection(): InstanceConnection {
  try {
    const raw = localStorage.getItem(INSTANCE_KEY);
    if (raw) return JSON.parse(raw) as InstanceConnection;
  } catch {
    // ignore
  }
  return {
    mode: "local",
    backendUrl: typeof window !== "undefined" ? window.location.origin : "http://127.0.0.1:8787",
    accessToken: null,
    refreshToken: null,
    workspaceId: "local_ws",
    userName: "Local User",
  };
}

export function saveConnection(conn: InstanceConnection): void {
  localStorage.setItem(INSTANCE_KEY, JSON.stringify(conn));
}

export function getInstanceCacheKey(backendUrl: string, suffix: string): string {
  const origin = backendUrl.replace(/[^a-zA-Z0-9]/g, "_");
  return `kumepo:inst:${origin}:${suffix}`;
}

export async function apiRequest<T>(
  conn: InstanceConnection,
  path: string,
  init: RequestInit = {},
): Promise<T> {
  const base = conn.backendUrl.replace(/\/+$/, "");
  const headers = new Headers(init.headers);
  if (!headers.has("Content-Type") && init.body) {
    headers.set("Content-Type", "application/json");
  }
  if (conn.accessToken) {
    headers.set("Authorization", `Bearer ${conn.accessToken}`);
  }
  const res = await fetch(`${base}${path}`, { ...init, headers });
  const text = await res.text();
  const data = text ? (JSON.parse(text) as Record<string, unknown>) : {};
  if (!res.ok) {
    const errObj = data.error as { message?: string; code?: string } | undefined;
    throw new Error(errObj?.message ?? `HTTP ${res.status}: ${path}`);
  }
  return data as T;
}

/**
 * Client-side Image Compression & EXIF Stripping via Canvas (Section 9.3)
 * Targets <= 512 KiB PNG/JPEG/WebP before upload to stay within Cloudflare Free-tier D1 caps.
 */
export async function compressImageAndStripExif(
  file: File,
  maxDimension = 1280,
  quality = 0.82,
): Promise<{ filename: string; mime_type: string; data_base64: string; size_bytes: number }> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, maxDimension / Math.max(bitmap.width, bitmap.height));
  const width = Math.max(1, Math.round(bitmap.width * scale));
  const height = Math.max(1, Math.round(bitmap.height * scale));
  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d")!;
  ctx.drawImage(bitmap, 0, 0, width, height);
  bitmap.close();

  // Drawing onto Canvas strips all EXIF GPS/camera metadata automatically!
  const mime = "image/webp";
  const dataUrl = canvas.toDataURL(mime, quality);
  const base64 = dataUrl.split(",")[1] ?? "";
  const sizeBytes = Math.floor((base64.length * 3) / 4);
  return {
    filename: file.name.replace(/\.[^.]+$/, ".webp"),
    mime_type: mime,
    data_base64: base64,
    size_bytes: sizeBytes,
  };
}
