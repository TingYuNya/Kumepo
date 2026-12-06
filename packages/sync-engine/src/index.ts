import type { SyncMutation } from "@kumepo/schemas";

/**
 * Kumepo Local-First Sync & Conflict Resolution Engine (Section 13.3)
 *
 * Guarantees:
 * 1. Never relies on client wall-clock timestamps for authoritative ordering.
 * 2. Non-overlapping field edits auto-merge cleanly when base_version < server_version.
 * 3. Sensitive fields (status completion, deletion/tombstone, assignee, permissions) NEVER
 *    silently overwrite via blind LWW — they produce explicit, recoverable ConflictRecord items.
 */

export const SENSITIVE_CONFLICT_FIELDS: ReadonlySet<string> = new Set([
  "status",
  "deleted_at",
  "completed_at",
  "assignee_id",
  "assignee_type",
  "role",
  "permissions",
]);

export interface FieldConflict {
  field: string;
  server_value: unknown;
  client_value: unknown;
  reason: "sensitive_field_conflict" | "same_field_concurrent_edit" | "deleted_on_server";
}

export interface MergeResult {
  outcome: "applied" | "merged" | "conflict";
  merged_record: Record<string, unknown>;
  next_version: number;
  conflicts: FieldConflict[];
}

export function mergeEntityMutation(params: {
  serverRecord: Record<string, unknown> | null;
  serverVersion: number;
  serverChangedFieldsSinceBase: ReadonlySet<string>;
  mutation: SyncMutation;
}): MergeResult {
  const { serverRecord, serverVersion, serverChangedFieldsSinceBase, mutation } = params;

  // Create operation
  if (mutation.operation === "create") {
    if (serverRecord) {
      // Idempotent or collision check
      return {
        outcome: "conflict",
        merged_record: serverRecord,
        next_version: serverVersion,
        conflicts: [
          {
            field: "id",
            server_value: serverRecord.id,
            client_value: mutation.entity_id,
            reason: "same_field_concurrent_edit",
          },
        ],
      };
    }
    return {
      outcome: "applied",
      merged_record: { ...mutation.changed_fields, id: mutation.entity_id, version: 1 },
      next_version: 1,
      conflicts: [],
    };
  }

  if (!serverRecord) {
    return {
      outcome: "conflict",
      merged_record: {},
      next_version: 0,
      conflicts: [
        {
          field: "deleted_at",
          server_value: "missing_or_purged",
          client_value: mutation.changed_fields,
          reason: "deleted_on_server",
        },
      ],
    };
  }

  // Tombstone vs stale update protection (Section 13.3 & Section 23)
  if (serverRecord.deleted_at && mutation.operation === "update" && mutation.base_version < serverVersion) {
    return {
      outcome: "conflict",
      merged_record: serverRecord,
      next_version: serverVersion,
      conflicts: [
        {
          field: "deleted_at",
          server_value: serverRecord.deleted_at,
          client_value: mutation.changed_fields,
          reason: "deleted_on_server",
        },
      ],
    };
  }

  // Fast path: client is up to date with server version
  if (mutation.base_version === serverVersion) {
    const nextVersion = serverVersion + 1;
    const merged =
      mutation.operation === "delete"
        ? { ...serverRecord, deleted_at: new Date().toISOString(), version: nextVersion }
        : { ...serverRecord, ...mutation.changed_fields, version: nextVersion };
    return {
      outcome: "applied",
      merged_record: merged,
      next_version: nextVersion,
      conflicts: [],
    };
  }

  // Concurrent edit path: base_version < serverVersion
  if (mutation.operation === "delete") {
    return {
      outcome: "conflict",
      merged_record: serverRecord,
      next_version: serverVersion,
      conflicts: [
        {
          field: "deleted_at",
          server_value: serverRecord.updated_at ?? serverVersion,
          client_value: "delete_requested",
          reason: "sensitive_field_conflict",
        },
      ],
    };
  }

  const conflicts: FieldConflict[] = [];
  const merged: Record<string, unknown> = { ...serverRecord };

  for (const [field, clientValue] of Object.entries(mutation.changed_fields)) {
    const serverValue = serverRecord[field];
    const equalValues = JSON.stringify(serverValue) === JSON.stringify(clientValue);
    if (equalValues) continue;

    const serverModifiedField = serverChangedFieldsSinceBase.has(field);
    if (serverModifiedField) {
      conflicts.push({
        field,
        server_value: serverValue,
        client_value: clientValue,
        reason: SENSITIVE_CONFLICT_FIELDS.has(field)
          ? "sensitive_field_conflict"
          : "same_field_concurrent_edit",
      });
    } else {
      merged[field] = clientValue;
    }
  }

  if (conflicts.length > 0) {
    // Preserve server state + attach recoverable conflict list; never silent-overwrite!
    return {
      outcome: "conflict",
      merged_record: serverRecord,
      next_version: serverVersion,
      conflicts,
    };
  }

  const nextVersion = serverVersion + 1;
  merged.version = nextVersion;
  return {
    outcome: "merged",
    merged_record: merged,
    next_version: nextVersion,
    conflicts: [],
  };
}

/**
 * Client-side Local Outbox Queue (works in Web IndexedDB/Memory, Runner SQLite, or Tests)
 */
export interface OutboxEntry {
  mutation: SyncMutation;
  attempts: number;
  last_error?: string;
  enqueued_at: string;
}

export class LocalSyncOutbox {
  private entries: OutboxEntry[] = [];

  constructor(initial: OutboxEntry[] = []) {
    this.entries = [...initial];
  }

  enqueue(mutation: SyncMutation): OutboxEntry {
    const existing = this.entries.find((e) => e.mutation.mutation_id === mutation.mutation_id);
    if (existing) return existing;
    const entry: OutboxEntry = {
      mutation,
      attempts: 0,
      enqueued_at: new Date().toISOString(),
    };
    this.entries.push(entry);
    return entry;
  }

  pending(limit = 50): OutboxEntry[] {
    return this.entries.slice(0, limit);
  }

  acknowledge(mutationIds: readonly string[]): void {
    const acked = new Set(mutationIds);
    this.entries = this.entries.filter((e) => !acked.has(e.mutation.mutation_id));
  }

  markFailed(mutationId: string, error: string): void {
    const entry = this.entries.find((e) => e.mutation.mutation_id === mutationId);
    if (entry) {
      entry.attempts += 1;
      entry.last_error = error;
    }
  }

  size(): number {
    return this.entries.length;
  }

  serialize(): OutboxEntry[] {
    return [...this.entries];
  }
}
