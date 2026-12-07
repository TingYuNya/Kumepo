import crypto from "node:crypto";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { createWsEnvelope } from "@kumepo/protocol";
import type { Task } from "@kumepo/schemas";
import { createWorkerApp } from "../cloud/worker/src/app.js";
import type { WorkerEnv } from "../cloud/worker/src/env.js";
import {
  _resetInflightRefreshForTests,
  apiRequest,
  loadConnection,
  onConnectionChange,
  saveConnection,
  type InstanceConnection,
} from "../apps/web/src/lib/api.js";
import {
  enqueueOutboxEntry,
  flushOfflineOutbox,
  loadOfflineMedia,
  loadOutbox,
  mergeItemsWithOutbox,
  mergeTasksWithOutbox,
  saveOfflineMedia,
} from "../apps/web/src/lib/offline-queue.js";
import {
  ScopedRefreshCoalescer,
  applyApprovalRequestEnvelope,
  applyPresenceEnvelope,
  applyRunEventBatchEnvelope,
  applyTaskClaimedEnvelope,
  scopesForSyncChangedEnvelope,
  type RefreshScope,
} from "../apps/web/src/lib/realtime-sync.js";
import { createTestD1Database } from "./helpers/sqlite-d1.js";

function createMemoryLocalStorage(): Storage {
  const map = new Map<string, string>();
  return {
    get length() {
      return map.size;
    },
    clear() {
      map.clear();
    },
    getItem(key: string) {
      return map.has(key) ? map.get(key)! : null;
    },
    key(index: number) {
      return Array.from(map.keys())[index] ?? null;
    },
    removeItem(key: string) {
      map.delete(key);
    },
    setItem(key: string, value: string) {
      map.set(key, String(value));
    },
  };
}

describe("Web Session Refresh, Offline Outbox, Recurrence Atomicity, Cursor Pagination & Realtime Optimization", () => {
  let closeDb: () => void;
  let env: WorkerEnv;
  let app: ReturnType<typeof createWorkerApp>;
  let originalFetch: typeof globalThis.fetch;
  let originalLocalStorage: Storage | undefined;

  beforeEach(() => {
    const testDb = createTestD1Database();
    closeDb = testDb.close;
    env = {
      DB: testDb.db,
      KUMEPO_APP_NAME: "Kumepo",
      KUMEPO_PUBLIC_URL: "https://kumepo.test.workers.dev",
      KUMEPO_FREE_MODE: "true",
      KUMEPO_MASTER_KEY: crypto.randomBytes(32).toString("base64"),
      KUMEPO_KEY_VERSION: "v1",
      KUMEPO_SESSION_SECRET: crypto.randomBytes(32).toString("base64"),
      KUMEPO_BOOTSTRAP_TOKEN: "kumepo_one_time_bootstrap_secret_2026",
    };
    app = createWorkerApp();
    originalFetch = globalThis.fetch;
    originalLocalStorage = (globalThis as { localStorage?: Storage }).localStorage;
    Object.defineProperty(globalThis, "localStorage", {
      value: createMemoryLocalStorage(),
      configurable: true,
      writable: true,
    });
    _resetInflightRefreshForTests();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    if (originalLocalStorage !== undefined) {
      Object.defineProperty(globalThis, "localStorage", {
        value: originalLocalStorage,
        configurable: true,
        writable: true,
      });
    }
    vi.useRealTimers();
    closeDb();
  });

  async function req(path: string, init: RequestInit = {}, token?: string) {
    const headers = new Headers(init.headers);
    if (init.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
    if (token) headers.set("Authorization", `Bearer ${token}`);
    const res = await app.fetch(new Request(`https://kumepo.test.workers.dev${path}`, { ...init, headers }), env);
    const json = await res.json().catch(() => null);
    return { status: res.status, json };
  }

  async function bootstrapOwner() {
    const claim = await req("/api/v1/setup/claim", {
      method: "POST",
      body: JSON.stringify({
        bootstrap_token: env.KUMEPO_BOOTSTRAP_TOKEN,
        display_name: "Test Owner",
        workspace_name: "Test Space",
      }),
    });
    expect(claim.status).toBe(201);
    return {
      accessToken: claim.json.access_token as string,
      refreshToken: claim.json.refresh_token as string,
      wsId: claim.json.workspace.id as string,
    };
  }

  it("P1: coalesces concurrent 401 token refreshes into ONE session refresh, persists rotated tokens, and retries all callers", async () => {
    const { refreshToken, wsId } = await bootstrapOwner();

    let refreshHits = 0;
    globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      if (url.endsWith("/api/v1/auth/session/refresh")) {
        refreshHits++;
        // Small async delay to guarantee concurrent callers hit the same in-flight promise
        await new Promise((r) => setTimeout(r, 20));
      }
      return app.fetch(new Request(url, init), env);
    }) as typeof fetch;

    const expiredConn: InstanceConnection = {
      mode: "self_hosted",
      backendUrl: "https://kumepo.test.workers.dev",
      accessToken: "expired.invalid.token",
      refreshToken,
      workspaceId: wsId,
      userName: "Test Owner",
    };
    saveConnection(expiredConn);

    const updatedEvents: InstanceConnection[] = [];
    const unsubscribe = onConnectionChange((u) => updatedEvents.push(u));

    // Fire 5 concurrent authenticated requests with the expired access token
    const results = await Promise.all([
      apiRequest<{ tasks: Task[] }>(expiredConn, `/api/v1/workspaces/${wsId}/tasks`),
      apiRequest<{ projects: unknown[] }>(expiredConn, `/api/v1/workspaces/${wsId}/projects`),
      apiRequest<{ items: unknown[] }>(expiredConn, `/api/v1/workspaces/${wsId}/items`),
      apiRequest<{ devices: unknown[] }>(expiredConn, `/api/v1/workspaces/${wsId}/devices`),
      apiRequest<{ runs: unknown[] }>(expiredConn, `/api/v1/workspaces/${wsId}/runs`),
    ]);

    unsubscribe();

    expect(refreshHits).toBe(1);
    expect(results[0].tasks).toEqual([]);
    expect(results[1].projects).toEqual([]);
    expect(results[2].items).toEqual([]);

    const persisted = loadConnection();
    expect(persisted.accessToken).not.toBe("expired.invalid.token");
    expect(persisted.accessToken).toBeTruthy();
    expect(persisted.refreshToken).not.toBe(refreshToken);
    expect(updatedEvents.some((c) => c.accessToken === persisted.accessToken)).toBe(true);
  });

  it("P1: preserves offline tasks, status patches, and screenshots across cloud refreshes until server confirms flush", async () => {
    const { accessToken, refreshToken, wsId } = await bootstrapOwner();
    const conn: InstanceConnection = {
      mode: "self_hosted",
      backendUrl: "https://kumepo.test.workers.dev",
      accessToken,
      refreshToken,
      workspaceId: wsId,
      userName: "Test Owner",
    };
    saveConnection(conn);

    // 1. Simulate offline task creation + offline status edit + offline screenshot capture
    const now = new Date().toISOString();
    const offlineTask: Task = {
      id: "tsk_offline_001",
      workspace_id: wsId,
      project_id: null,
      list_id: null,
      parent_id: null,
      source_item_id: null,
      title: "Offline Created Todo",
      description: "",
      status: "open",
      priority: "high",
      assignee_type: "unassigned",
      assignee_id: null,
      creator_id: "local_user",
      due_at: null,
      start_at: null,
      all_day_date: "2026-12-08",
      timezone: "UTC",
      estimate_minutes: null,
      sort_key: "V",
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

    enqueueOutboxEntry(conn.backendUrl, {
      id: "out_task_1",
      kind: "task.create",
      local_task_id: offlineTask.id,
      payload: {
        id: offlineTask.id,
        title: offlineTask.title,
        priority: "high",
        all_day_date: "2026-12-08",
        timezone: "UTC",
        sort_key: "V",
      },
      optimistic_task: offlineTask,
      created_at: now,
    });

    enqueueOutboxEntry(conn.backendUrl, {
      id: "out_patch_1",
      kind: "task.patch",
      task_id: offlineTask.id,
      patch: { status: "in_progress", completed_at: null },
      created_at: now,
    });

    const pngBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=";
    await saveOfflineMedia("med_offline_shot_1", {
      filename: "offline_bug.png",
      mime_type: "image/png",
      data_base64: pngBase64,
      size_bytes: 68,
    });

    enqueueOutboxEntry(conn.backendUrl, {
      id: "out_cap_1",
      kind: "capture.create",
      local_item_id: "itm_offline_001",
      capture_kind: "idea",
      project_id: null,
      original_text: "Offline screenshot note",
      timezone: "UTC",
      screenshot_ref: {
        media_id: "med_offline_shot_1",
        filename: "offline_bug.png",
        mime_type: "image/png",
        size_bytes: 68,
      },
      optimistic_item: {
        id: "itm_offline_001",
        source_type: "image",
        intent_kind: "idea",
        original_text: "Offline screenshot note",
        status: "inbox",
        created_at: now,
        attachment_ids: ["med_offline_shot_1"],
        pending_sync: true,
        local_screenshot_name: "offline_bug.png",
      },
      created_at: now,
    });

    // 2. Cloud refresh returning an empty list MUST NOT wipe pending offline task, status patch, or screenshot item!
    const mergedTasks = mergeTasksWithOutbox([], loadOutbox(conn.backendUrl));
    expect(mergedTasks).toHaveLength(1);
    expect(mergedTasks[0]!.id).toBe("tsk_offline_001");
    expect(mergedTasks[0]!.status).toBe("in_progress");

    const mergedItems = mergeItemsWithOutbox([], loadOutbox(conn.backendUrl));
    expect(mergedItems).toHaveLength(1);
    expect(mergedItems[0]!.id).toBe("itm_offline_001");
    expect(mergedItems[0]!.local_screenshot_name).toBe("offline_bug.png");

    // 3. Reconnect to real Worker and flush outbox -> task, status patch, attachment, and item all land in D1!
    globalThis.fetch = ((input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      return app.fetch(new Request(url, init), env);
    }) as typeof fetch;

    const flushRes = await flushOfflineOutbox(conn);
    expect(flushRes.lastError).toBeNull();
    expect(flushRes.flushedCount).toBe(3);
    expect(flushRes.remainingCount).toBe(0);
    expect(loadOutbox(conn.backendUrl)).toHaveLength(0);
    expect(await loadOfflineMedia("med_offline_shot_1")).toBeNull();

    const cloudTasks = await req(`/api/v1/workspaces/${wsId}/tasks`, {}, accessToken);
    expect(cloudTasks.status).toBe(200);
    expect(cloudTasks.json.tasks).toHaveLength(1);
    expect(cloudTasks.json.tasks[0].id).toBe("tsk_offline_001");
    expect(cloudTasks.json.tasks[0].status).toBe("in_progress");

    const cloudItems = await req(`/api/v1/workspaces/${wsId}/items`, {}, accessToken);
    expect(cloudItems.status).toBe(200);
    expect(cloudItems.json.items).toHaveLength(1);
    const attachedIds = JSON.parse(String(cloudItems.json.items[0].attachment_ids_json ?? "[]")) as string[];
    expect(attachedIds.length).toBe(1);
    expect(attachedIds[0]).toMatch(/^att_/);
  });

  it("P2: enforces RRULE validation before save, stops exactly at COUNT=2, and avoids partial writes on legacy invalid rules", async () => {
    const { accessToken, wsId } = await bootstrapOwner();

    // 1. Invalid FREQ=HOURLY rejected immediately at creation (400, not 201 + later 500)
    const badCreate = await req(
      `/api/v1/workspaces/${wsId}/tasks`,
      {
        method: "POST",
        body: JSON.stringify({
          title: "Hourly Invalid Task",
          all_day_date: "2026-12-08",
          recurrence_rule: "FREQ=HOURLY",
        }),
      },
      accessToken,
    );
    expect(badCreate.status).toBe(400);
    expect(badCreate.json.error.code).toBe("INVALID_RECURRENCE_RULE");

    // 2. Legacy corrupt FREQ=HOURLY row in DB: completing returns 400 AND keeps status = 'open' (atomic, no partial write!)
    const now = new Date().toISOString();
    await env.DB.prepare(
      `INSERT INTO tasks (id, workspace_id, title, description, status, priority, assignee_type, creator_id, all_day_date, timezone, sort_key, recurrence_rule, created_at, updated_at, version)
       VALUES ('tsk_legacy_bad', ?, 'Legacy Bad RRULE', '', 'open', 'none', 'unassigned', 'usr_legacy', '2026-12-08', 'UTC', 'V', 'FREQ=HOURLY', ?, ?, 1)`,
    )
      .bind(wsId, now, now)
      .run();

    const failComplete = await req(
      `/api/v1/workspaces/${wsId}/tasks/tsk_legacy_bad`,
      { method: "PATCH", body: JSON.stringify({ status: "done" }) },
      accessToken,
    );
    expect(failComplete.status).toBe(400);
    expect(failComplete.json.error.code).toBe("INVALID_RECURRENCE_RULE");

    const rowAfterFail = await env.DB.prepare(`SELECT status FROM tasks WHERE id = 'tsk_legacy_bad'`).first<{ status: string }>();
    expect(rowAfterFail?.status).toBe("open");

    // 3. FREQ=DAILY;COUNT=2 completed twice produces EXACTLY 2 tasks total (NO 3rd task!)
    const t1 = await req(
      `/api/v1/workspaces/${wsId}/tasks`,
      {
        method: "POST",
        body: JSON.stringify({
          title: "Daily Twice Only",
          all_day_date: "2026-12-08",
          recurrence_rule: "FREQ=DAILY;COUNT=2",
        }),
      },
      accessToken,
    );
    expect(t1.status).toBe(201);

    const done1 = await req(
      `/api/v1/workspaces/${wsId}/tasks/${t1.json.id}`,
      { method: "PATCH", body: JSON.stringify({ status: "done" }) },
      accessToken,
    );
    expect(done1.status).toBe(200);
    expect(done1.json.next_recurrence_task_id).toBeTruthy();

    const t2Id = done1.json.next_recurrence_task_id as string;
    const done2 = await req(
      `/api/v1/workspaces/${wsId}/tasks/${t2Id}`,
      { method: "PATCH", body: JSON.stringify({ status: "done" }) },
      accessToken,
    );
    expect(done2.status).toBe(200);
    expect(done2.json.next_recurrence_task_id).toBeNull();

    const seriesRows = await env.DB.prepare(
      `SELECT id, all_day_date, status FROM tasks WHERE workspace_id = ? AND (id = ? OR parent_id = ?) ORDER BY all_day_date ASC`,
    )
      .bind(wsId, t1.json.id, t1.json.id)
      .all<{ id: string; all_day_date: string; status: string }>();
    expect(seriesRows.results).toHaveLength(2);
    expect(seriesRows.results.map((r) => r.all_day_date)).toEqual(["2026-12-08", "2026-12-09"]);
  });

  it("P2: paginates >250 tasks with stable keyset cursor without missing or duplicating rows", async () => {
    const { accessToken, wsId } = await bootstrapOwner();

    // Insert 255 tasks (including identical sort_key & created_at to stress tie-breaking!)
    const sameTs = "2026-12-08T00:00:00.000Z";
    const stmts = [];
    for (let i = 1; i <= 255; i++) {
      const id = `tsk_page_${String(i).padStart(3, "0")}`;
      const sortKey = i <= 20 ? "V" : `V${String(i).padStart(3, "0")}`;
      stmts.push(
        env.DB.prepare(
          `INSERT INTO tasks (id, workspace_id, title, description, status, priority, assignee_type, creator_id, timezone, sort_key, created_at, updated_at, version)
           VALUES (?, ?, ?, '', 'open', 'none', 'unassigned', 'usr_seed', 'UTC', ?, ?, ?, 1)`,
        ).bind(id, wsId, `Task #${i}`, sortKey, sameTs, sameTs),
      );
    }
    await env.DB.batch(stmts);

    // Page 1 (default limit 250)
    const p1 = await req(`/api/v1/workspaces/${wsId}/tasks`, {}, accessToken);
    expect(p1.status).toBe(200);
    expect(p1.json.tasks).toHaveLength(250);
    expect(p1.json.has_more).toBe(true);
    expect(typeof p1.json.next_cursor).toBe("string");

    // Page 2 using next_cursor
    const p2 = await req(
      `/api/v1/workspaces/${wsId}/tasks?cursor=${encodeURIComponent(p1.json.next_cursor as string)}`,
      {},
      accessToken,
    );
    expect(p2.status).toBe(200);
    expect(p2.json.tasks).toHaveLength(5);
    expect(p2.json.has_more).toBe(false);
    expect(p2.json.next_cursor).toBeNull();

    const allIds = [...(p1.json.tasks as Array<{ id: string }>), ...(p2.json.tasks as Array<{ id: string }>)].map(
      (t) => t.id,
    );
    expect(allIds).toHaveLength(255);
    expect(new Set(allIds).size).toBe(255);

    // Invalid cursor returns 400
    const badCursor = await req(`/api/v1/workspaces/${wsId}/tasks?cursor=not_valid_base64!!!`, {}, accessToken);
    expect(badCursor.status).toBe(400);
    expect(badCursor.json.error.code).toBe("INVALID_CURSOR");
  });

  it("Optimization: updates WS events in-memory and coalesces bursty refreshes to targeted scopes only", async () => {
    vi.useFakeTimers();

    // 1. Streaming run.event.batch while running triggers ZERO API refreshes
    const runs = [{ id: "run_1", status: "running", diff_summary: null as string | null }];
    let events: Array<{ sequence: number; kind: string; text?: string }> = [];
    for (let seq = 1; seq <= 20; seq++) {
      const envBatch = createWsEnvelope(
        "run.event.batch",
        "ws_1",
        { run_id: "run_1", status: "running", events: [{ sequence: seq, kind: "log", text: `line ${seq}` }] },
        { runId: "run_1" },
      );
      const res = applyRunEventBatchEnvelope(runs, "run_1", events, envBatch);
      events = res.selectedRunEvents;
      expect(res.scopesToRefresh).toEqual([]);
    }
    expect(events).toHaveLength(20);

    // 2. Presence update for known runner updates in-memory with ZERO API refreshes
    const devices = [{ id: "dev_1", status: "offline" as const, last_seen_at: null as string | null }];
    const presRes = applyPresenceEnvelope(
      devices,
      createWsEnvelope("presence", "ws_1", { principal_type: "runner", principal_id: "dev_1", status: "online" }),
    );
    expect(presRes.devices[0]!.status).toBe("online");
    expect(presRes.scopesToRefresh).toEqual([]);

    // 3. task.claimed updates known run in-memory with ZERO API refreshes
    const claimed = applyTaskClaimedEnvelope(
      [{ id: "run_1", status: "queued" }],
      createWsEnvelope("task.claimed", "ws_1", { run_id: "run_1" }, { runId: "run_1" }),
    );
    expect(claimed.runs[0]!.status).toBe("leased");
    expect(claimed.scopesToRefresh).toEqual([]);

    // 4. Coalescer merges burst of sync.changed + approval.request into ONE single targeted flush (NOT 9 endpoints!)
    const flushedBatches: RefreshScope[][] = [];
    const coalescer = new ScopedRefreshCoalescer(async (scopes) => {
      flushedBatches.push(Array.from(scopes).sort());
    }, 800);

    for (let i = 0; i < 5; i++) {
      coalescer.schedule(
        scopesForSyncChangedEnvelope(createWsEnvelope("sync.changed", "ws_1", { entity_type: "task" })),
      );
    }
    const aprRes = applyApprovalRequestEnvelope(
      [],
      createWsEnvelope(
        "approval.request",
        "ws_1",
        { approval_id: "apr_1", run_id: "run_1", tool_name: "shell", command_or_scope: "npm test", risk_level: "medium" },
        { runId: "run_1" },
      ),
    );
    expect(aprRes.approvals).toHaveLength(1);
    coalescer.schedule(aprRes.scopesToRefresh);

    await vi.advanceTimersByTimeAsync(900);
    coalescer.dispose();

    expect(flushedBatches).toHaveLength(1);
    expect(flushedBatches[0]).toEqual(["approvals", "runs", "tasks"]);
  });
});
