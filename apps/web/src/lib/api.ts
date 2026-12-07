/**
 * Kumepo Web API Client & Multi-Instance Storage Isolation (Section 2.1)
 *
 * - Strictly isolates tokens, workspaces, and caches per backend instance URL.
 * - Supports 100% offline Local Mode as well as Self-Hosted Cloudflare Relay mode.
 * - Automatically refreshes expired 1-hour access tokens via POST /api/v1/auth/session/refresh,
 *   coalescing concurrent refresh requests so rotated single-use refresh tokens are never double-spent,
 *   persisting the new token pair, and retrying the failed request once.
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

type ConnectionListener = (updated: InstanceConnection) => void;
const connectionListeners = new Set<ConnectionListener>();

// Coalesces concurrent refresh calls per backend instance URL so parallel 401s share one refresh rotation.
const inflightRefreshByBackend = new Map<string, Promise<InstanceConnection>>();

function normalizeBackendUrl(url: string): string {
  return url.trim().replace(/\/+$/, "");
}

function getStorage(): Storage | null {
  try {
    return typeof localStorage !== "undefined" ? localStorage : null;
  } catch {
    return null;
  }
}

export function onConnectionChange(listener: ConnectionListener): () => void {
  connectionListeners.add(listener);
  return () => {
    connectionListeners.delete(listener);
  };
}

function emitConnectionChange(conn: InstanceConnection): void {
  for (const listener of connectionListeners) {
    try {
      listener(conn);
    } catch {
      // Never allow listener failure to break API calls
    }
  }
}

export function loadConnection(): InstanceConnection {
  try {
    const raw = getStorage()?.getItem(INSTANCE_KEY);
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
  getStorage()?.setItem(INSTANCE_KEY, JSON.stringify(conn));
  emitConnectionChange(conn);
}

export function getInstanceCacheKey(backendUrl: string, suffix: string): string {
  const origin = backendUrl.replace(/[^a-zA-Z0-9]/g, "_");
  return `kumepo:inst:${origin}:${suffix}`;
}

export class ApiHttpError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string | undefined,
    message: string,
  ) {
    super(message);
    this.name = "ApiHttpError";
  }
}

/**
 * Resolves the freshest persisted credentials for the same backend URL so callers holding an
 * older React closure automatically pick up newly rotated access/refresh tokens.
 */
function resolveLatestConnection(conn: InstanceConnection): InstanceConnection {
  const stored = loadConnection();
  if (
    stored.mode === "self_hosted" &&
    conn.mode === "self_hosted" &&
    normalizeBackendUrl(stored.backendUrl) === normalizeBackendUrl(conn.backendUrl) &&
    stored.accessToken
  ) {
    return {
      ...conn,
      accessToken: stored.accessToken,
      refreshToken: stored.refreshToken ?? conn.refreshToken,
    };
  }
  return conn;
}

async function performSessionRefresh(conn: InstanceConnection, failedAccessToken: string | null): Promise<InstanceConnection> {
  const base = normalizeBackendUrl(conn.backendUrl);
  const existing = inflightRefreshByBackend.get(base);
  if (existing) {
    return existing;
  }

  const refreshPromise = (async (): Promise<InstanceConnection> => {
    // If another concurrent refresh just completed and rotated the token before we started, reuse it directly!
    const latest = resolveLatestConnection(conn);
    if (latest.accessToken && latest.accessToken !== failedAccessToken) {
      return latest;
    }

    const refreshToken = latest.refreshToken ?? conn.refreshToken;
    if (!refreshToken) {
      throw new ApiHttpError(401, "NO_REFRESH_TOKEN", "Session expired and no refresh token is available");
    }

    const res = await fetch(`${base}/api/v1/auth/session/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refresh_token: refreshToken }),
    });
    const text = await res.text();
    const data = text ? (JSON.parse(text) as Record<string, unknown>) : {};
    if (!res.ok) {
      const errObj = data.error as { message?: string; code?: string } | undefined;
      if (res.status === 401 || res.status === 403) {
        // Refresh token is revoked/expired: clear stored credentials cleanly to prevent infinite loops.
        const cleared: InstanceConnection = {
          ...latest,
          accessToken: null,
          refreshToken: null,
        };
        const storedNow = loadConnection();
        if (normalizeBackendUrl(storedNow.backendUrl) === base) {
          saveConnection(cleared);
        }
      }
      throw new ApiHttpError(res.status, errObj?.code, errObj?.message ?? `Session refresh failed (HTTP ${res.status})`);
    }

    const nextAccess = typeof data.access_token === "string" ? data.access_token : null;
    const nextRefresh = typeof data.refresh_token === "string" ? data.refresh_token : refreshToken;
    if (!nextAccess) {
      throw new ApiHttpError(500, "INVALID_REFRESH_RESPONSE", "Refresh endpoint did not return an access token");
    }

    const updated: InstanceConnection = {
      ...latest,
      accessToken: nextAccess,
      refreshToken: nextRefresh,
    };
    saveConnection(updated);
    return updated;
  })();

  inflightRefreshByBackend.set(base, refreshPromise);
  try {
    return await refreshPromise;
  } finally {
    if (inflightRefreshByBackend.get(base) === refreshPromise) {
      inflightRefreshByBackend.delete(base);
    }
  }
}

async function rawFetchJson<T>(
  base: string,
  path: string,
  accessToken: string | null,
  init: RequestInit,
): Promise<{ ok: boolean; status: number; data: Record<string, unknown>; typed?: T }> {
  const headers = new Headers(init.headers);
  if (!headers.has("Content-Type") && init.body) {
    headers.set("Content-Type", "application/json");
  }
  if (accessToken) {
    headers.set("Authorization", `Bearer ${accessToken}`);
  } else {
    headers.delete("Authorization");
  }
  const res = await fetch(`${base}${path}`, { ...init, headers });
  const text = await res.text();
  let data: Record<string, unknown> = {};
  if (text) {
    try {
      data = JSON.parse(text) as Record<string, unknown>;
    } catch {
      data = { error: { message: text.slice(0, 200) } };
    }
  }
  return { ok: res.ok, status: res.status, data, typed: res.ok ? (data as T) : undefined };
}

export async function apiRequest<T>(
  conn: InstanceConnection,
  path: string,
  init: RequestInit = {},
): Promise<T> {
  const effective = resolveLatestConnection(conn);
  const base = normalizeBackendUrl(effective.backendUrl);
  const firstAttempt = await rawFetchJson<T>(base, path, effective.accessToken, init);

  if (firstAttempt.ok) {
    return firstAttempt.typed as T;
  }

  const isRefreshPath = path.startsWith("/api/v1/auth/session/refresh");
  const isSetupClaim = path.startsWith("/api/v1/setup/claim");
  const canRefresh =
    firstAttempt.status === 401 &&
    !isRefreshPath &&
    !isSetupClaim &&
    effective.mode === "self_hosted" &&
    Boolean(effective.refreshToken);

  if (canRefresh) {
    const refreshed = await performSessionRefresh(effective, effective.accessToken);
    const retryAttempt = await rawFetchJson<T>(base, path, refreshed.accessToken, init);
    if (retryAttempt.ok) {
      return retryAttempt.typed as T;
    }
    const retryErr = retryAttempt.data.error as { message?: string; code?: string } | undefined;
    throw new ApiHttpError(
      retryAttempt.status,
      retryErr?.code,
      retryErr?.message ?? `HTTP ${retryAttempt.status}: ${path}`,
    );
  }

  const errObj = firstAttempt.data.error as { message?: string; code?: string } | undefined;
  throw new ApiHttpError(
    firstAttempt.status,
    errObj?.code,
    errObj?.message ?? `HTTP ${firstAttempt.status}: ${path}`,
  );
}

/** Test utility to reset in-flight refresh coalescing map cleanly between test cases. */
export function _resetInflightRefreshForTests(): void {
  inflightRefreshByBackend.clear();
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
