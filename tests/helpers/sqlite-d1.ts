import fs from "node:fs";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";

/**
 * Real SQLite-backed D1Database adapter using Node 22 built-in `node:sqlite`
 * so Worker E2E & Runner E2E tests execute actual `cloud/migrations/0001_initial_schema.sql`
 * with real foreign keys, UNIQUE indexes, RETURNING clauses, and atomic `changes` counts.
 */

class NodeD1PreparedStatement {
  private boundParams: unknown[] = [];

  constructor(
    private readonly db: DatabaseSync,
    private readonly sql: string,
  ) {}

  bind(...values: unknown[]): NodeD1PreparedStatement {
    const clone = new NodeD1PreparedStatement(this.db, this.sql);
    clone.boundParams = values.map((v) => (v === undefined ? null : v));
    return clone;
  }

  async first<T = Record<string, unknown>>(colName?: string): Promise<T | null> {
    const stmt = this.db.prepare(this.sql);
    const row = stmt.get(...(this.boundParams as never[])) as Record<string, unknown> | undefined;
    if (!row) return null;
    if (colName) return (row[colName] as T) ?? null;
    return row as T;
  }

  async all<T = Record<string, unknown>>(): Promise<{ results: T[]; success: true; meta: Record<string, unknown> }> {
    const stmt = this.db.prepare(this.sql);
    const rows = stmt.all(...(this.boundParams as never[])) as T[];
    return { results: rows, success: true, meta: { rows_read: rows.length } };
  }

  async run(): Promise<{ success: true; meta: { changes: number; last_row_id: number } }> {
    const stmt = this.db.prepare(this.sql);
    const res = stmt.run(...(this.boundParams as never[]));
    return {
      success: true,
      meta: {
        changes: Number(res.changes ?? 0),
        last_row_id: Number(res.lastInsertRowid ?? 0),
      },
    };
  }
}

export function createTestD1Database(): { db: D1Database; raw: DatabaseSync; close: () => void } {
  const raw = new DatabaseSync(":memory:");
  const migrationSql = fs.readFileSync(
    path.resolve(process.cwd(), "cloud/migrations/0001_initial_schema.sql"),
    "utf8",
  );
  raw.exec(migrationSql);

  const d1 = {
    prepare(sql: string) {
      return new NodeD1PreparedStatement(raw, sql);
    },
    async batch(statements: NodeD1PreparedStatement[]) {
      raw.exec("BEGIN IMMEDIATE");
      try {
        const results = [];
        for (const s of statements) {
          results.push(await s.run());
        }
        raw.exec("COMMIT");
        return results;
      } catch (err) {
        raw.exec("ROLLBACK");
        throw err;
      }
    },
    async exec(sql: string) {
      raw.exec(sql);
      return { count: 1, duration: 0 };
    },
  } as unknown as D1Database;

  return { db: d1, raw, close: () => raw.close() };
}
