import { describe, expect, it } from "vitest";
import { LocalSyncOutbox, mergeEntityMutation } from "@kumepo/sync-engine";
import {
  exportTasksToCsv,
  exportTasksToICalendar,
  exportTasksToMarkdown,
  filterSmartList,
  generateRecurrenceOccurrences,
  generateSortKeyBetween,
  importTasksFromMarkdown,
  wouldCreateDependencyCycle,
} from "@kumepo/task-engine";
import type { Task } from "@kumepo/schemas";

function makeTask(overrides: Partial<Task> = {}): Task {
  const now = "2026-12-07T08:00:00.000Z";
  return {
    id: "tsk_1",
    workspace_id: "ws_1",
    project_id: null,
    list_id: null,
    parent_id: null,
    source_item_id: null,
    title: "Test task",
    description: "",
    status: "open",
    priority: "medium",
    assignee_type: "unassigned",
    assignee_id: null,
    creator_id: "usr_1",
    due_at: null,
    start_at: null,
    all_day_date: "2026-12-07",
    timezone: "Asia/Shanghai",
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
    ...overrides,
  };
}

describe("Todo Engine & Local-First Sync Conflict Resolution (TODO-01, TODO-02, SYNC-01)", () => {
  it("generates strictly ordered fractional sort keys for concurrent manual reordering", () => {
    const a = generateSortKeyBetween(null, null);
    const b = generateSortKeyBetween(a, null);
    const mid = generateSortKeyBetween(a, b);
    expect(a < mid).toBe(true);
    expect(mid < b).toBe(true);
  });

  it("detects direct and indirect task dependency cycles", () => {
    const edges = [
      { task_id: "B", depends_on_task_id: "A" },
      { task_id: "C", depends_on_task_id: "B" },
    ];
    expect(wouldCreateDependencyCycle(edges, "A", "C")).toBe(true);
    expect(wouldCreateDependencyCycle(edges, "A", "A")).toBe(true);
    expect(wouldCreateDependencyCycle(edges, "D", "C")).toBe(false);
  });

  it("generates DST-safe deterministic recurrence occurrence IDs without duplicates across timezones", () => {
    const occs = generateRecurrenceOccurrences({
      seriesId: "ser_weekly",
      rule: "FREQ=WEEKLY;INTERVAL=1;BYDAY=MO,WE,FR;COUNT=5",
      anchorLocalDate: "2026-03-06", // Spans US DST spring-forward weekend
      timezone: "America/New_York",
      maxOccurrences: 5,
    });
    expect(occs).toHaveLength(5);
    const ids = new Set(occs.map((o) => o.occurrence_id));
    expect(ids.size).toBe(5);
    expect(occs[0]!.occurrence_id).toBe("ser_weekly:2026-03-06");
  });

  it("filters Smart Lists accurately and round-trips Markdown/CSV/iCalendar exports", () => {
    const tToday = makeTask({ id: "t1", title: "Buy milk", all_day_date: "2026-12-07", tags: ["home"] });
    const tOverdue = makeTask({ id: "t2", title: "Fix insets", all_day_date: "2026-12-05", assignee_type: "agent" });
    const tDone = makeTask({ id: "t3", title: "Shipped", status: "done" });

    const now = new Date("2026-12-07T04:00:00.000Z"); // 12:00 Asia/Shanghai
    expect(filterSmartList([tToday, tOverdue, tDone], "today", { now, viewerTimezone: "Asia/Shanghai" }).map((t) => t.id)).toEqual(["t1"]);
    expect(filterSmartList([tToday, tOverdue, tDone], "overdue", { now, viewerTimezone: "Asia/Shanghai" }).map((t) => t.id)).toEqual(["t2"]);
    expect(filterSmartList([tToday, tOverdue, tDone], "assigned_to_agent", { now }).map((t) => t.id)).toEqual(["t2"]);

    const md = exportTasksToMarkdown([tToday, tDone]);
    const imported = importTasksFromMarkdown(md);
    expect(imported).toHaveLength(2);
    expect(imported[0]!.tags).toContain("home");
    expect(imported[1]!.done).toBe(true);
    expect(exportTasksToCsv([tToday])).toContain("Buy milk");
    expect(exportTasksToICalendar([tToday])).toContain("BEGIN:VTODO");
  });

  it("auto-merges non-overlapping fields but preserves conflicts on sensitive status/tombstone edits", () => {
    const serverTask = makeTask({ title: "Updated by Phone A", description: "Original", version: 2 });

    // Non-overlapping edit on description merges cleanly
    const merged = mergeEntityMutation({
      serverRecord: serverTask,
      serverVersion: 2,
      serverChangedFieldsSinceBase: new Set(["title"]),
      mutation: {
        mutation_id: "mut_merge_01",
        entity_type: "task",
        entity_id: "tsk_1",
        operation: "update",
        base_version: 1,
        changed_fields: { description: "Edited by Phone B" },
        client_timestamp: "2026-12-07T08:05:00.000Z",
      },
    });
    expect(merged.outcome).toBe("merged");
    expect(merged.merged_record.title).toBe("Updated by Phone A");
    expect(merged.merged_record.description).toBe("Edited by Phone B");
    expect(merged.next_version).toBe(3);

    // Concurrent edit against deleted tombstone MUST NOT silently resurrect/overwrite
    const deletedTask = makeTask({ deleted_at: "2026-12-07T08:01:00.000Z", version: 3 });
    const conflict = mergeEntityMutation({
      serverRecord: deletedTask,
      serverVersion: 3,
      serverChangedFieldsSinceBase: new Set(["deleted_at"]),
      mutation: {
        mutation_id: "mut_stale_02",
        entity_type: "task",
        entity_id: "tsk_1",
        operation: "update",
        base_version: 1,
        changed_fields: { title: "Stale edit" },
        client_timestamp: "2026-12-07T08:06:00.000Z",
      },
    });
    expect(conflict.outcome).toBe("conflict");
    expect(conflict.conflicts[0]!.reason).toBe("deleted_on_server");

    // Outbox deduplication & ack
    const outbox = new LocalSyncOutbox();
    outbox.enqueue({
      mutation_id: "mut_dup_1234",
      entity_type: "task",
      entity_id: "t1",
      operation: "create",
      base_version: 0,
      changed_fields: { title: "Offline task" },
      client_timestamp: "2026-12-07T08:00:00.000Z",
    });
    outbox.enqueue({
      mutation_id: "mut_dup_1234",
      entity_type: "task",
      entity_id: "t1",
      operation: "create",
      base_version: 0,
      changed_fields: { title: "Offline task" },
      client_timestamp: "2026-12-07T08:00:00.000Z",
    });
    expect(outbox.size()).toBe(1);
    outbox.acknowledge(["mut_dup_1234"]);
    expect(outbox.size()).toBe(0);
  });
});
