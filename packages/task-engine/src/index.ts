import type { Task, TaskPriority, TaskStatus } from "@kumepo/schemas";

/**
 * Kumepo Todo Engine (Section 5)
 *
 * Completely independent of AI providers or Runner availability.
 * Includes:
 * - Fractional sort keys for concurrent manual drag-and-drop ordering
 * - Directed task dependency cycle detection & blocking reasons
 * - RFC 5545 RRULE subset occurrence engine with DST-safe timezone handling & deterministic occurrence IDs
 * - Smart lists & custom multi-field filtering
 * - Markdown, JSON, CSV, and iCalendar (VTODO) import/export
 */

const ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
const BASE = ALPHABET.length;

/**
 * Generates a lexicographically ordered key strictly between `prev` and `next`.
 */
export function generateSortKeyBetween(prev: string | null | undefined, next: string | null | undefined): string {
  const a = prev ?? "";
  const b = next ?? "";
  if (a && b && a >= b) {
    throw new Error(`Invalid sort key bounds: prev (${a}) must be < next (${b})`);
  }
  if (!a && !b) return "V";

  let result = "";
  let i = 0;
  while (true) {
    const aIdx = i < a.length ? ALPHABET.indexOf(a[i]!) : 0;
    const bIdx = i < b.length ? ALPHABET.indexOf(b[i]!) : BASE;
    if (aIdx === -1 || (i < b.length && bIdx === -1)) {
      throw new Error("Sort key contains characters outside base-62 alphabet");
    }
    if (bIdx - aIdx > 1) {
      const mid = Math.floor((aIdx + bIdx) / 2);
      result += ALPHABET[mid]!;
      return result;
    }
    result += ALPHABET[aIdx]!;
    i++;
    if (i > 64) {
      return `${a}V`;
    }
  }
}

export interface TaskDependencyEdge {
  task_id: string;
  depends_on_task_id: string;
}

/**
 * Detects whether adding edge (taskId depends on dependsOnTaskId) introduces a cycle.
 */
export function wouldCreateDependencyCycle(
  existingEdges: readonly TaskDependencyEdge[],
  taskId: string,
  dependsOnTaskId: string,
): boolean {
  if (taskId === dependsOnTaskId) return true;

  const adj = new Map<string, string[]>();
  for (const edge of existingEdges) {
    const list = adj.get(edge.task_id) ?? [];
    list.push(edge.depends_on_task_id);
    adj.set(edge.task_id, list);
  }
  const currentDeps = adj.get(taskId) ?? [];
  currentDeps.push(dependsOnTaskId);
  adj.set(taskId, currentDeps);

  // DFS from dependsOnTaskId to see if we can reach taskId
  const visited = new Set<string>();
  const stack = [dependsOnTaskId];
  while (stack.length > 0) {
    const node = stack.pop()!;
    if (node === taskId) return true;
    if (visited.has(node)) continue;
    visited.add(node);
    const neighbors = adj.get(node);
    if (neighbors) {
      for (const n of neighbors) {
        if (!visited.has(n)) stack.push(n);
      }
    }
  }
  return false;
}

export function getBlockingDependencies(
  taskId: string,
  edges: readonly TaskDependencyEdge[],
  taskMap: ReadonlyMap<string, Task>,
): Task[] {
  const blockers: Task[] = [];
  for (const edge of edges) {
    if (edge.task_id === taskId) {
      const dep = taskMap.get(edge.depends_on_task_id);
      if (dep && dep.status !== "done" && !dep.deleted_at) {
        blockers.push(dep);
      }
    }
  }
  return blockers;
}

/**
 * RFC 5545 RRULE subset parser & occurrence generator.
 * Uses calendar-date arithmetic in the user's IANA timezone so DST transitions never drift local dates,
 * and computes deterministic `occurrence_id` so concurrent devices never duplicate instances.
 */
export interface ParsedRRule {
  freq: "DAILY" | "WEEKLY" | "MONTHLY" | "YEARLY";
  interval: number;
  count?: number;
  untilDate?: string; // YYYY-MM-DD
  byDay?: string[]; // MO, TU, WE, TH, FR, SA, SU
  byMonthDay?: number;
}

const WEEKDAY_CODES = ["SU", "MO", "TU", "WE", "TH", "FR", "SA"] as const;
const SUPPORTED_RRULE_KEYS = new Set(["FREQ", "INTERVAL", "COUNT", "UNTIL", "BYDAY", "BYMONTHDAY"]);

function isValidCalendarYmd(ymd: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return false;
  const [y, m, d] = ymd.split("-").map(Number) as [number, number, number];
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  const dt = new Date(Date.UTC(y, m - 1, d));
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}

export function parseRRule(rule: string): ParsedRRule {
  const normalized = rule.replace(/^RRULE:/i, "").trim();
  if (!normalized) {
    throw new Error("RRULE must not be empty");
  }
  const parts = new Map<string, string>();
  for (const rawSeg of normalized.split(";")) {
    const segment = rawSeg.trim();
    if (!segment) continue;
    const eqIdx = segment.indexOf("=");
    if (eqIdx <= 0 || eqIdx === segment.length - 1) {
      throw new Error(`Malformed RRULE segment: ${segment}`);
    }
    const k = segment.slice(0, eqIdx).toUpperCase().trim();
    const v = segment.slice(eqIdx + 1).toUpperCase().trim();
    if (!SUPPORTED_RRULE_KEYS.has(k)) {
      throw new Error(`Unsupported RRULE parameter: ${k}`);
    }
    parts.set(k, v);
  }
  const freq = parts.get("FREQ");
  if (freq !== "DAILY" && freq !== "WEEKLY" && freq !== "MONTHLY" && freq !== "YEARLY") {
    throw new Error(`Unsupported RRULE FREQ: ${freq ?? "missing"} (allowed: DAILY, WEEKLY, MONTHLY, YEARLY)`);
  }

  let interval = 1;
  if (parts.has("INTERVAL")) {
    const rawInterval = parts.get("INTERVAL")!;
    if (!/^\d+$/.test(rawInterval)) {
      throw new Error(`Invalid RRULE INTERVAL: ${rawInterval}`);
    }
    interval = Number.parseInt(rawInterval, 10);
    if (!Number.isFinite(interval) || interval < 1 || interval > 366) {
      throw new Error(`Invalid RRULE INTERVAL: ${rawInterval} (allowed: 1..366)`);
    }
  }

  let count: number | undefined;
  if (parts.has("COUNT")) {
    const rawCount = parts.get("COUNT")!;
    if (!/^\d+$/.test(rawCount)) {
      throw new Error(`Invalid RRULE COUNT: ${rawCount}`);
    }
    count = Number.parseInt(rawCount, 10);
    if (!Number.isFinite(count) || count < 1 || count > 1000) {
      throw new Error(`Invalid RRULE COUNT: ${rawCount} (allowed: 1..1000)`);
    }
  }

  let untilDate: string | undefined;
  if (parts.has("UNTIL")) {
    const rawUntil = parts.get("UNTIL")!;
    const digits = rawUntil.replace(/[^0-9]/g, "");
    const candidate = digits.length >= 8 ? `${digits.slice(0, 4)}-${digits.slice(4, 6)}-${digits.slice(6, 8)}` : "";
    if (!isValidCalendarYmd(candidate)) {
      throw new Error(`Invalid RRULE UNTIL date: ${rawUntil}`);
    }
    untilDate = candidate;
  }

  let byDay: string[] | undefined;
  if (parts.has("BYDAY")) {
    const tokens = parts.get("BYDAY")!.split(",").map((d) => d.trim()).filter(Boolean);
    if (tokens.length === 0 || tokens.some((d) => !(WEEKDAY_CODES as readonly string[]).includes(d))) {
      throw new Error(`Invalid RRULE BYDAY: ${parts.get("BYDAY")}`);
    }
    byDay = tokens;
  }

  let byMonthDay: number | undefined;
  if (parts.has("BYMONTHDAY")) {
    const rawMd = parts.get("BYMONTHDAY")!;
    if (!/^\d+$/.test(rawMd)) {
      throw new Error(`Invalid RRULE BYMONTHDAY: ${rawMd}`);
    }
    byMonthDay = Number.parseInt(rawMd, 10);
    if (!Number.isFinite(byMonthDay) || byMonthDay < 1 || byMonthDay > 31) {
      throw new Error(`Invalid RRULE BYMONTHDAY: ${rawMd} (allowed: 1..31)`);
    }
  }

  return { freq, interval, count, untilDate, byDay, byMonthDay };
}

export function validateRRule(
  rule: string,
): { ok: true; parsed: ParsedRRule } | { ok: false; error: string } {
  try {
    return { ok: true, parsed: parseRRule(rule) };
  } catch (err) {
    return { ok: false, error: err instanceof Error ? err.message : "Invalid RRULE" };
  }
}

export interface RecurrenceOccurrence {
  occurrence_id: string;
  local_date: string; // YYYY-MM-DD
  timezone: string;
}

function addDaysToYmd(ymd: string, days: number): string {
  const [y, m, d] = ymd.split("-").map(Number) as [number, number, number];
  const dt = new Date(Date.UTC(y, m - 1, d + days));
  return dt.toISOString().slice(0, 10);
}

function addMonthsToYmd(ymd: string, months: number, targetDay?: number): string {
  const [y, m, d] = ymd.split("-").map(Number) as [number, number, number];
  const totalMonths = y * 12 + (m - 1) + months;
  const nextYear = Math.floor(totalMonths / 12);
  const nextMonth = totalMonths % 12;
  const maxDayInMonth = new Date(Date.UTC(nextYear, nextMonth + 1, 0)).getUTCDate();
  const clampedDay = Math.min(targetDay ?? d, maxDayInMonth);
  return new Date(Date.UTC(nextYear, nextMonth, clampedDay)).toISOString().slice(0, 10);
}

function weekdayCodeForYmd(ymd: string): string {
  const [y, m, d] = ymd.split("-").map(Number) as [number, number, number];
  const dow = new Date(Date.UTC(y, m - 1, d)).getUTCDay();
  return WEEKDAY_CODES[dow]!;
}

export function generateRecurrenceOccurrences(params: {
  seriesId: string;
  rule: string;
  anchorLocalDate: string; // YYYY-MM-DD
  timezone: string;
  maxOccurrences?: number;
  afterLocalDate?: string;
}): RecurrenceOccurrence[] {
  const parsed = parseRRule(params.rule);
  const limit = Math.min(params.maxOccurrences ?? 12, parsed.count ?? 500);
  const out: RecurrenceOccurrence[] = [];
  const seen = new Set<string>();

  const pushIfValid = (localDate: string): boolean => {
    if (parsed.untilDate && localDate > parsed.untilDate) return false;
    const occId = `${params.seriesId}:${localDate}`;
    if (seen.has(occId)) return true;
    seen.add(occId);
    if (!params.afterLocalDate || localDate > params.afterLocalDate) {
      out.push({ occurrence_id: occId, local_date: localDate, timezone: params.timezone });
    }
    return true;
  };

  if (parsed.freq === "DAILY") {
    let cur = params.anchorLocalDate;
    let totalGenerated = 0;
    while (out.length < limit && totalGenerated < 1000) {
      if (parsed.count && totalGenerated >= parsed.count) break;
      if (!pushIfValid(cur)) break;
      totalGenerated++;
      cur = addDaysToYmd(cur, parsed.interval);
    }
  } else if (parsed.freq === "WEEKLY") {
    const allowedDays =
      parsed.byDay && parsed.byDay.length > 0
        ? parsed.byDay
        : [weekdayCodeForYmd(params.anchorLocalDate)];
    let weekStart = params.anchorLocalDate;
    let totalGenerated = 0;
    let weekIterations = 0;
    while (out.length < limit && weekIterations < 500) {
      for (let offset = 0; offset < 7; offset++) {
        const candidate = addDaysToYmd(weekStart, offset);
        if (candidate < params.anchorLocalDate) continue;
        if (allowedDays.includes(weekdayCodeForYmd(candidate))) {
          if (parsed.count && totalGenerated >= parsed.count) return out;
          if (!pushIfValid(candidate)) return out;
          totalGenerated++;
          if (out.length >= limit) return out;
        }
      }
      weekStart = addDaysToYmd(weekStart, 7 * parsed.interval);
      weekIterations++;
    }
  } else if (parsed.freq === "MONTHLY") {
    let idx = 0;
    while (out.length < limit && idx < 500) {
      if (parsed.count && idx >= parsed.count) break;
      const candidate = addMonthsToYmd(
        params.anchorLocalDate,
        idx * parsed.interval,
        parsed.byMonthDay,
      );
      if (!pushIfValid(candidate)) break;
      idx++;
    }
  } else if (parsed.freq === "YEARLY") {
    let idx = 0;
    while (out.length < limit && idx < 200) {
      if (parsed.count && idx >= parsed.count) break;
      const candidate = addMonthsToYmd(params.anchorLocalDate, idx * 12 * parsed.interval);
      if (!pushIfValid(candidate)) break;
      idx++;
    }
  }

  return out;
}

export function getNextOccurrenceAfterCompletion(params: {
  seriesId: string;
  rule: string;
  anchorLocalDate: string;
  completedLocalDate: string;
  timezone: string;
}): RecurrenceOccurrence | null {
  const occurrences = generateRecurrenceOccurrences({
    seriesId: params.seriesId,
    rule: params.rule,
    anchorLocalDate: params.anchorLocalDate,
    timezone: params.timezone,
    afterLocalDate: params.completedLocalDate,
    maxOccurrences: 1,
  });
  return occurrences[0] ?? null;
}

export type SmartListKind =
  | "inbox"
  | "today"
  | "tomorrow"
  | "upcoming"
  | "no_date"
  | "overdue"
  | "done"
  | "assigned_to_me"
  | "assigned_to_agent"
  | "awaiting_approval";

export function formatLocalDateInTimezone(date: Date, timezone: string): string {
  try {
    const fmt = new Intl.DateTimeFormat("en-CA", {
      timeZone: timezone,
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
    });
    return fmt.format(date);
  } catch {
    return date.toISOString().slice(0, 10);
  }
}

export function getTaskEffectiveLocalDate(task: Task, viewerTimezone: string): string | null {
  if (task.all_day_date) return task.all_day_date;
  if (task.due_at) return formatLocalDateInTimezone(new Date(task.due_at), viewerTimezone);
  return null;
}

export function filterSmartList(
  tasks: readonly Task[],
  kind: SmartListKind,
  opts: {
    now?: Date;
    viewerTimezone?: string;
    currentUserId?: string;
    awaitingApprovalTaskIds?: ReadonlySet<string>;
  } = {},
): Task[] {
  const now = opts.now ?? new Date();
  const tz = opts.viewerTimezone ?? "UTC";
  const today = formatLocalDateInTimezone(now, tz);
  const tomorrow = addDaysToYmd(today, 1);

  return tasks
    .filter((t) => !t.deleted_at)
    .filter((task) => {
      const isActive = task.status !== "done" && task.status !== "canceled" && task.status !== "archived";
      const dueLocal = getTaskEffectiveLocalDate(task, tz);
      switch (kind) {
        case "inbox":
          return task.status === "inbox" || (isActive && !task.project_id && !task.list_id);
        case "today":
          return isActive && dueLocal === today;
        case "tomorrow":
          return isActive && dueLocal === tomorrow;
        case "upcoming":
          return isActive && dueLocal !== null && dueLocal > today;
        case "no_date":
          return isActive && dueLocal === null;
        case "overdue":
          return isActive && dueLocal !== null && dueLocal < today;
        case "done":
          return task.status === "done";
        case "assigned_to_me":
          return isActive && task.assignee_type === "human" && task.assignee_id === opts.currentUserId;
        case "assigned_to_agent":
          return isActive && task.assignee_type === "agent";
        case "awaiting_approval":
          return Boolean(opts.awaitingApprovalTaskIds?.has(task.id));
      }
    })
    .sort((a, b) => a.sort_key.localeCompare(b.sort_key));
}

export interface CustomTaskFilter {
  project_id?: string;
  tag?: string;
  priority?: TaskPriority;
  status?: TaskStatus;
  assignee_type?: Task["assignee_type"];
  search?: string;
}

export function filterTasksCustom(tasks: readonly Task[], filter: CustomTaskFilter): Task[] {
  const q = filter.search?.trim().toLowerCase();
  return tasks
    .filter((t) => !t.deleted_at)
    .filter((t) => {
      if (filter.project_id && t.project_id !== filter.project_id) return false;
      if (filter.tag && !t.tags.includes(filter.tag)) return false;
      if (filter.priority && t.priority !== filter.priority) return false;
      if (filter.status && t.status !== filter.status) return false;
      if (filter.assignee_type && t.assignee_type !== filter.assignee_type) return false;
      if (q && !t.title.toLowerCase().includes(q) && !t.description.toLowerCase().includes(q)) {
        return false;
      }
      return true;
    })
    .sort((a, b) => a.sort_key.localeCompare(b.sort_key));
}

/**
 * Import / Export utilities (Markdown, CSV, JSON, iCalendar VTODO)
 */
export function exportTasksToMarkdown(tasks: readonly Task[]): string {
  return tasks
    .filter((t) => !t.deleted_at)
    .map((t) => {
      const box = t.status === "done" ? "[x]" : "[ ]";
      const meta: string[] = [];
      if (t.priority !== "none") meta.push(`!${t.priority}`);
      if (t.all_day_date) meta.push(`@${t.all_day_date}`);
      else if (t.due_at) meta.push(`@${t.due_at}`);
      for (const tag of t.tags) meta.push(`#${tag}`);
      return `- ${box} ${t.title}${meta.length ? ` ${meta.join(" ")}` : ""}`;
    })
    .join("\n");
}

export function importTasksFromMarkdown(markdown: string): Array<{
  title: string;
  done: boolean;
  tags: string[];
  all_day_date: string | null;
}> {
  const lines = markdown.split(/\r?\n/);
  const out: Array<{ title: string; done: boolean; tags: string[]; all_day_date: string | null }> = [];
  for (const line of lines) {
    const match = line.match(/^\s*[-*]\s+\[([ xX])\]\s+(.+)$/);
    if (!match) continue;
    const done = match[1]!.toLowerCase() === "x";
    let rest = match[2]!.trim();
    const tags: string[] = [];
    rest = rest.replace(/#([A-Za-z0-9_\-\u4e00-\u9fff]+)/g, (_, tag: string) => {
      tags.push(tag);
      return "";
    });
    let allDayDate: string | null = null;
    rest = rest.replace(/@(\d{4}-\d{2}-\d{2})/g, (_, d: string) => {
      allDayDate = d;
      return "";
    });
    out.push({ title: rest.replace(/\s+/g, " ").trim(), done, tags, all_day_date: allDayDate });
  }
  return out;
}

export function exportTasksToCsv(tasks: readonly Task[]): string {
  const esc = (v: string) => `"${v.replace(/"/g, '""')}"`;
  const header = "id,title,status,priority,due_at,all_day_date,tags,assignee_type";
  const rows = tasks
    .filter((t) => !t.deleted_at)
    .map((t) =>
      [
        t.id,
        t.title,
        t.status,
        t.priority,
        t.due_at ?? "",
        t.all_day_date ?? "",
        t.tags.join("|"),
        t.assignee_type,
      ]
        .map(esc)
        .join(","),
    );
  return [header, ...rows].join("\n");
}

export function exportTasksToICalendar(tasks: readonly Task[]): string {
  const lines = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//Kumepo//Task Engine 1.0//EN",
  ];
  for (const t of tasks.filter((x) => !x.deleted_at)) {
    lines.push("BEGIN:VTODO");
    lines.push(`UID:${t.id}@kumepo`);
    lines.push(`SUMMARY:${t.title.replace(/[\r\n]/g, " ")}`);
    if (t.description) {
      lines.push(`DESCRIPTION:${t.description.replace(/\r?\n/g, "\\n")}`);
    }
    lines.push(`STATUS:${t.status === "done" ? "COMPLETED" : t.status === "canceled" ? "CANCELLED" : "NEEDS-ACTION"}`);
    if (t.all_day_date) {
      lines.push(`DUE;VALUE=DATE:${t.all_day_date.replace(/-/g, "")}`);
    } else if (t.due_at) {
      lines.push(`DUE:${t.due_at.replace(/[-:]/g, "").replace(/\.\d+Z$/, "Z")}`);
    }
    if (t.recurrence_rule) {
      lines.push(`RRULE:${t.recurrence_rule.replace(/^RRULE:/i, "")}`);
    }
    lines.push("END:VTODO");
  }
  lines.push("END:VCALENDAR");
  return lines.join("\r\n");
}
