import type { Task, TaskPriority, TaskStatus } from "@kumepo/schemas";
import { ApiHttpError, apiRequest, getInstanceCacheKey, type InstanceConnection } from "./api.js";

/**
 * Persistent Offline Outbox & Screenshot Media Store for Kumepo Web (P1 Offline-First Fix)
 *
 * - Keeps offline-created tasks, status patches, and captures (including full compressed screenshots
 *   stored in IndexedDB with fallback) in a durable per-instance queue until confirmed by the server.
 * - Cloud workspace refreshes ALWAYS overlay still-pending outbox entries so local edits are never wiped.
 * - Automatically flushes FIFO when connectivity returns or before/during cloud sync.
 */

export interface OfflineScreenshotPayload {
  filename: string;
  mime_type: string;
  data_base64: string;
  size_bytes: number;
}

export interface OfflineScreenshotRef {
  media_id: string;
  filename: string;
  mime_type: string;
  size_bytes: number;
}

export interface OfflineCapturePreview {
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

export interface OfflineBugPreview {
  id: string;
  title: string;
  description: string;
  status: string;
  analysis_json?: string | null;
  created_at: string;
  pending_sync?: boolean;
}

export type OutboxEntry =
  | {
      id: string;
      kind: "task.create";
      local_task_id: string;
      payload: {
        id: string;
        title: string;
        priority: TaskPriority;
        all_day_date: string | null;
        timezone: string;
        sort_key: string;
        project_id?: string | null;
      };
      optimistic_task: Task;
      created_at: string;
    }
  | {
      id: string;
      kind: "task.patch";
      task_id: string;
      patch: {
        status?: TaskStatus;
        completed_at?: string | null;
      };
      created_at: string;
    }
  | {
      id: string;
      kind: "capture.create";
      local_item_id: string;
      capture_kind: "auto" | "todo" | "idea" | "bug";
      project_id: string | null;
      original_text: string;
      timezone: string;
      screenshot_ref: OfflineScreenshotRef | null;
      optimistic_item: OfflineCapturePreview;
      optimistic_bug?: OfflineBugPreview;
      created_at: string;
    };

const MEDIA_DB_NAME = "kumepo_offline_media_v1";
const MEDIA_STORE_NAME = "screenshots";
const MEDIA_LS_PREFIX = "kumepo:offline_media:";
const memoryMediaStore = new Map<string, OfflineScreenshotPayload>();

function getStorage(): Storage | null {
  try {
    return typeof localStorage !== "undefined" ? localStorage : null;
  } catch {
    return null;
  }
}

function openMediaDb(): Promise<IDBDatabase | null> {
  if (typeof indexedDB === "undefined") {
    return Promise.resolve(null);
  }
  return new Promise((resolve) => {
    try {
      const req = indexedDB.open(MEDIA_DB_NAME, 1);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains(MEDIA_STORE_NAME)) {
          db.createObjectStore(MEDIA_STORE_NAME, { keyPath: "media_id" });
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => resolve(null);
    } catch {
      resolve(null);
    }
  });
}

export async function saveOfflineMedia(mediaId: string, payload: OfflineScreenshotPayload): Promise<void> {
  memoryMediaStore.set(mediaId, payload);
  const db = await openMediaDb();
  if (db) {
    try {
      await new Promise<void>((resolve, reject) => {
        const tx = db.transaction(MEDIA_STORE_NAME, "readwrite");
        tx.objectStore(MEDIA_STORE_NAME).put({ media_id: mediaId, ...payload });
        tx.oncomplete = () => resolve();
        tx.onerror = () => reject(tx.error ?? new Error("IndexedDB write failed"));
      });
      return;
    } catch {
      // Fall through to localStorage fallback
    } finally {
      db.close();
    }
  }
  try {
    getStorage()?.setItem(`${MEDIA_LS_PREFIX}${mediaId}`, JSON.stringify(payload));
  } catch {
    // Kept in memoryMediaStore at minimum
  }
}

export async function loadOfflineMedia(mediaId: string): Promise<OfflineScreenshotPayload | null> {
  const mem = memoryMediaStore.get(mediaId);
  if (mem) return mem;

  const db = await openMediaDb();
  if (db) {
    try {
      const rec = await new Promise<(OfflineScreenshotPayload & { media_id: string }) | undefined>((resolve, reject) => {
        const tx = db.transaction(MEDIA_STORE_NAME, "readonly");
        const req = tx.objectStore(MEDIA_STORE_NAME).get(mediaId);
        req.onsuccess = () => resolve(req.result as (OfflineScreenshotPayload & { media_id: string }) | undefined);
        req.onerror = () => reject(req.error ?? new Error("IndexedDB read failed"));
      });
      if (rec) {
        const payload: OfflineScreenshotPayload = {
          filename: rec.filename,
          mime_type: rec.mime_type,
          data_base64: rec.data_base64,
          size_bytes: rec.size_bytes,
        };
        memoryMediaStore.set(mediaId, payload);
        return payload;
      }
    } catch {
      // Fall through to localStorage fallback
    } finally {
      db.close();
    }
  }

  try {
    const raw = getStorage()?.getItem(`${MEDIA_LS_PREFIX}${mediaId}`);
    if (raw) {
      const parsed = JSON.parse(raw) as OfflineScreenshotPayload;
      memoryMediaStore.set(mediaId, parsed);
      return parsed;
    }
  } catch {
    // ignore
  }
  return null;
}

export async function deleteOfflineMedia(mediaId: string): Promise<void> {
  memoryMediaStore.delete(mediaId);
  const db = await openMediaDb();
  if (db) {
    try {
      await new Promise<void>((resolve) => {
        const tx = db.transaction(MEDIA_STORE_NAME, "readwrite");
        tx.objectStore(MEDIA_STORE_NAME).delete(mediaId);
        tx.oncomplete = () => resolve();
        tx.onerror = () => resolve();
      });
    } catch {
      // ignore
    } finally {
      db.close();
    }
  }
  try {
    getStorage()?.removeItem(`${MEDIA_LS_PREFIX}${mediaId}`);
  } catch {
    // ignore
  }
}

export function getOutboxStorageKey(backendUrl: string): string {
  return getInstanceCacheKey(backendUrl, "outbox_v1");
}

export function loadOutbox(backendUrl: string): OutboxEntry[] {
  try {
    const raw = getStorage()?.getItem(getOutboxStorageKey(backendUrl));
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as OutboxEntry[]) : [];
  } catch {
    return [];
  }
}

export function saveOutbox(backendUrl: string, entries: OutboxEntry[]): void {
  try {
    getStorage()?.setItem(getOutboxStorageKey(backendUrl), JSON.stringify(entries));
  } catch {
    // ignore quota errors
  }
}

export function enqueueOutboxEntry(backendUrl: string, entry: OutboxEntry): OutboxEntry[] {
  const current = loadOutbox(backendUrl);
  let next: OutboxEntry[];
  if (entry.kind === "task.patch") {
    // Coalesce pending patch for the same task_id so rapid offline toggles stay compact
    const idx = current.findIndex((e) => e.kind === "task.patch" && e.task_id === entry.task_id);
    if (idx >= 0) {
      const existing = current[idx]!;
      if (existing.kind === "task.patch") {
        next = [...current];
        next[idx] = {
          ...existing,
          patch: { ...existing.patch, ...entry.patch },
          created_at: entry.created_at,
        };
      } else {
        next = [...current, entry];
      }
    } else {
      next = [...current, entry];
    }
  } else {
    next = [...current, entry];
  }
  saveOutbox(backendUrl, next);
  return next;
}

export function removeOutboxEntry(backendUrl: string, entryId: string): OutboxEntry[] {
  const next = loadOutbox(backendUrl).filter((e) => e.id !== entryId);
  saveOutbox(backendUrl, next);
  return next;
}

/**
 * Overlays still-pending offline task creations & status patches onto server-fetched tasks
 * so cloud workspace refreshes NEVER overwrite or delete unsynced local work.
 */
export function mergeTasksWithOutbox(serverTasks: readonly Task[], outbox: readonly OutboxEntry[]): Task[] {
  const byId = new Map<string, Task>();
  const orderedIds: string[] = [];

  // Keep unsynced local creations right at the top until confirmed on server
  for (const entry of outbox) {
    if (entry.kind === "task.create" && !byId.has(entry.optimistic_task.id)) {
      byId.set(entry.optimistic_task.id, entry.optimistic_task);
      orderedIds.push(entry.optimistic_task.id);
    }
  }

  for (const t of serverTasks) {
    if (!byId.has(t.id)) {
      orderedIds.push(t.id);
    }
    byId.set(t.id, t);
  }

  // Re-apply pending status patches on top of merged records
  for (const entry of outbox) {
    if (entry.kind === "task.patch") {
      const cur = byId.get(entry.task_id);
      if (cur) {
        byId.set(entry.task_id, {
          ...cur,
          ...(entry.patch.status !== undefined ? { status: entry.patch.status } : {}),
          ...(entry.patch.completed_at !== undefined ? { completed_at: entry.patch.completed_at } : {}),
        });
      }
    }
  }

  return orderedIds.map((id) => byId.get(id)!).filter(Boolean);
}

/**
 * Overlays pending offline capture items (non-bug) onto cloud inbox items.
 */
export function mergeItemsWithOutbox<T extends { id: string }>(
  serverItems: readonly T[],
  outbox: readonly OutboxEntry[],
): T[] {
  const seen = new Set<string>();
  const out: T[] = [];

  for (const entry of outbox) {
    if (entry.kind === "capture.create" && entry.capture_kind !== "bug" && !seen.has(entry.optimistic_item.id)) {
      seen.add(entry.optimistic_item.id);
      out.push(entry.optimistic_item as unknown as T);
    }
  }
  for (const item of serverItems) {
    if (!seen.has(item.id)) {
      seen.add(item.id);
      out.push(item);
    }
  }
  return out;
}

/**
 * Overlays pending offline bug reports onto cloud bugs list.
 */
export function mergeBugsWithOutbox<T extends { id: string }>(
  serverBugs: readonly T[],
  outbox: readonly OutboxEntry[],
): T[] {
  const seen = new Set<string>();
  const out: T[] = [];

  for (const entry of outbox) {
    if (entry.kind === "capture.create" && entry.capture_kind === "bug" && entry.optimistic_bug && !seen.has(entry.optimistic_bug.id)) {
      seen.add(entry.optimistic_bug.id);
      out.push(entry.optimistic_bug as unknown as T);
    }
  }
  for (const bug of serverBugs) {
    if (!seen.has(bug.id)) {
      seen.add(bug.id);
      out.push(bug);
    }
  }
  return out;
}

export interface OutboxFlushResult {
  flushedCount: number;
  remainingCount: number;
  flushedTaskIds: string[];
  flushedCaptures: number;
  lastError: string | null;
}

const inflightFlushByBackend = new Map<string, Promise<OutboxFlushResult>>();

/**
 * Flushes pending offline mutations sequentially in FIFO order.
 * Only removes an entry after the server confirms it (or reports permanent 404/409).
 */
export function flushOfflineOutbox(conn: InstanceConnection): Promise<OutboxFlushResult> {
  if (conn.mode !== "self_hosted" || !conn.accessToken || !conn.workspaceId) {
    const remaining = loadOutbox(conn.backendUrl).length;
    return Promise.resolve({
      flushedCount: 0,
      remainingCount: remaining,
      flushedTaskIds: [],
      flushedCaptures: 0,
      lastError: null,
    });
  }

  const key = conn.backendUrl.trim().replace(/\/+$/, "");
  const existing = inflightFlushByBackend.get(key);
  if (existing) return existing;

  const job = (async (): Promise<OutboxFlushResult> => {
    const ws = conn.workspaceId!;
    const snapshot = loadOutbox(conn.backendUrl);
    let flushedCount = 0;
    const flushedTaskIds: string[] = [];
    let flushedCaptures = 0;
    let lastError: string | null = null;

    for (const entry of snapshot) {
      try {
        if (entry.kind === "task.create") {
          try {
            await apiRequest<Task>(conn, `/api/v1/workspaces/${ws}/tasks`, {
              method: "POST",
              body: JSON.stringify(entry.payload),
            });
          } catch (err) {
            // 409 Conflict means the client-generated ID already synced on a previous retry; treat as confirmed.
            if (!(err instanceof ApiHttpError && err.status === 409)) {
              throw err;
            }
          }
          removeOutboxEntry(conn.backendUrl, entry.id);
          flushedCount++;
          flushedTaskIds.push(entry.local_task_id);
        } else if (entry.kind === "task.patch") {
          try {
            await apiRequest(conn, `/api/v1/workspaces/${ws}/tasks/${entry.task_id}`, {
              method: "PATCH",
              body: JSON.stringify(entry.patch),
            });
          } catch (err) {
            // If task was deleted remotely (404), drop the obsolete patch rather than blocking the queue.
            if (!(err instanceof ApiHttpError && err.status === 404)) {
              throw err;
            }
          }
          removeOutboxEntry(conn.backendUrl, entry.id);
          flushedCount++;
          flushedTaskIds.push(entry.task_id);
        } else if (entry.kind === "capture.create") {
          const attIds: string[] = [];
          if (entry.screenshot_ref) {
            const media = await loadOfflineMedia(entry.screenshot_ref.media_id);
            if (media) {
              const att = await apiRequest<{ id: string }>(conn, `/api/v1/workspaces/${ws}/attachments`, {
                method: "POST",
                body: JSON.stringify(media),
              });
              attIds.push(att.id);
            }
          }
          if (entry.capture_kind === "bug") {
            await apiRequest(conn, `/api/v1/workspaces/${ws}/bugs`, {
              method: "POST",
              body: JSON.stringify({
                project_id: entry.project_id,
                title: entry.original_text.trim().slice(0, 90) || "Screenshot Bug Report",
                description: entry.original_text.trim(),
                attachment_ids: attIds,
              }),
            });
          } else {
            await apiRequest(conn, `/api/v1/workspaces/${ws}/items`, {
              method: "POST",
              body: JSON.stringify({
                project_id: entry.project_id,
                source_type: entry.screenshot_ref ? "image" : "text",
                intent_kind: entry.capture_kind,
                original_text: entry.original_text.trim(),
                attachment_ids: attIds,
                captured_timezone: entry.timezone,
              }),
            });
          }
          removeOutboxEntry(conn.backendUrl, entry.id);
          if (entry.screenshot_ref) {
            await deleteOfflineMedia(entry.screenshot_ref.media_id);
          }
          flushedCount++;
          flushedCaptures++;
        }
      } catch (err) {
        lastError = err instanceof Error ? err.message : "Offline queue sync failed";
        // Stop FIFO flush on transient/network/auth failure so dependent entries stay ordered
        break;
      }
    }

    return {
      flushedCount,
      remainingCount: loadOutbox(conn.backendUrl).length,
      flushedTaskIds,
      flushedCaptures,
      lastError,
    };
  })();

  inflightFlushByBackend.set(key, job);
  job.finally(() => {
    if (inflightFlushByBackend.get(key) === job) {
      inflightFlushByBackend.delete(key);
    }
  });
  return job;
}
