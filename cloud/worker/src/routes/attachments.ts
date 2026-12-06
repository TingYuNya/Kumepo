import { Hono } from "hono";
import { requireWorkspacePermission, sha256Hex } from "../auth.js";
import { jsonError, newId, nowIso, type WorkerEnv, type WorkerVariables } from "../env.js";

/**
 * Free-Tier D1 Chunked Attachment Routes (Section 9.3)
 *
 * Security invariants:
 * - Strict MIME allowlist; actively REJECTS SVG, HTML, JS, executables (no active content XSS)
 * - Enforces Free-tier byte limit (default 512 KiB per attachment) — no mandatory R2 required
 * - Workspace-scoped download authorization (cross-workspace access strictly blocked)
 */

const attachmentRoutes = new Hono<{ Bindings: WorkerEnv; Variables: WorkerVariables }>();

const ALLOWED_ATTACHMENT_MIMES = new Set([
  "image/png",
  "image/jpeg",
  "image/webp",
  "text/plain",
  "application/json",
  "audio/wav",
  "audio/webm",
  "audio/mp4",
]);

const CHUNK_CHARS = 65_536; // Safe D1 row chunking

function decodeBase64ByteLength(b64: string): number {
  const cleaned = b64.replace(/\s+/g, "");
  const padding = cleaned.endsWith("==") ? 2 : cleaned.endsWith("=") ? 1 : 0;
  return Math.floor((cleaned.length * 3) / 4) - padding;
}

attachmentRoutes.post("/workspaces/:wsId/attachments", async (c) => {
  const wsId = c.req.param("wsId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  const body = (await c.req.json().catch(() => null)) as {
    filename?: string;
    mime_type?: string;
    data_base64?: string;
    retention_days?: number;
  } | null;

  if (!body?.filename || !body?.mime_type || !body?.data_base64) {
    return jsonError(c, 400, "INVALID_INPUT", "filename, mime_type, and data_base64 are required");
  }

  const mime = body.mime_type.toLowerCase().trim();
  if (!ALLOWED_ATTACHMENT_MIMES.has(mime)) {
    return jsonError(
      c,
      400,
      "DISALLOWED_MIME_TYPE",
      `Attachment MIME type '${mime}' is rejected. Active formats (SVG/HTML/scripts) are prohibited.`,
    );
  }

  const maxBytes = Number.parseInt(c.env.KUMEPO_MAX_ATTACHMENT_BYTES ?? "524288", 10);
  const sizeBytes = decodeBase64ByteLength(body.data_base64);
  if (sizeBytes <= 0 || sizeBytes > maxBytes) {
    return jsonError(
      c,
      413,
      "ATTACHMENT_TOO_LARGE",
      `Attachment size (${sizeBytes} bytes) exceeds Free-tier limit of ${maxBytes} bytes. Compress on client or keep original locally on device/Runner.`,
    );
  }

  const cleanB64 = body.data_base64.replace(/\s+/g, "");
  const hash = await sha256Hex(cleanB64);
  const id = newId("att");
  const now = nowIso();
  const safeName = body.filename.replace(/[^A-Za-z0-9._\-\u4e00-\u9fff]/g, "_").slice(0, 120);

  const stmts: D1PreparedStatement[] = [
    c.env.DB.prepare(
      `INSERT INTO attachments (id, workspace_id, owner_id, filename, mime_type, size_bytes, sha256_hex, storage_kind, retention_days, created_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, 'd1_chunked', ?, ?)`,
    ).bind(id, wsId, perm.user.user_id, safeName, mime, sizeBytes, hash, body.retention_days ?? 90, now),
  ];

  for (let offset = 0, idx = 0; offset < cleanB64.length; offset += CHUNK_CHARS, idx++) {
    stmts.push(
      c.env.DB.prepare(
        `INSERT INTO attachment_chunks (attachment_id, chunk_index, data_b64) VALUES (?, ?, ?)`,
      ).bind(id, idx, cleanB64.slice(offset, offset + CHUNK_CHARS)),
    );
  }

  await c.env.DB.batch(stmts);

  return c.json(
    {
      id,
      workspace_id: wsId,
      filename: safeName,
      mime_type: mime,
      size_bytes: sizeBytes,
      sha256_hex: hash,
      storage_kind: "d1_chunked",
      created_at: now,
    },
    201,
  );
});

attachmentRoutes.get("/workspaces/:wsId/attachments/:attId", async (c) => {
  const wsId = c.req.param("wsId");
  const attId = c.req.param("attId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.read");
  if (!perm.ok) return perm.response;

  const meta = await c.env.DB.prepare(
    `SELECT * FROM attachments WHERE id = ? AND workspace_id = ? AND deleted_at IS NULL`,
  )
    .bind(attId, wsId)
    .first<{
      id: string;
      filename: string;
      mime_type: string;
      size_bytes: number;
      sha256_hex: string;
    }>();

  if (!meta) return jsonError(c, 404, "NOT_FOUND", "Attachment not found");

  const chunks = await c.env.DB.prepare(
    `SELECT data_b64 FROM attachment_chunks WHERE attachment_id = ? ORDER BY chunk_index ASC`,
  )
    .bind(attId)
    .all<{ data_b64: string }>();

  const combinedB64 = chunks.results.map((r) => r.data_b64).join("");
  if (c.req.query("format") === "json") {
    return c.json({ ...meta, data_base64: combinedB64 });
  }

  const binStr = atob(combinedB64);
  const bytes = new Uint8Array(binStr.length);
  for (let i = 0; i < binStr.length; i++) bytes[i] = binStr.charCodeAt(i);

  return new Response(bytes, {
    headers: {
      "Content-Type": meta.mime_type,
      "Content-Disposition": `inline; filename="${meta.filename}"`,
      "X-Content-Type-Options": "nosniff",
      "Cache-Control": "private, max-age=300",
    },
  });
});

attachmentRoutes.delete("/workspaces/:wsId/attachments/:attId", async (c) => {
  const wsId = c.req.param("wsId");
  const attId = c.req.param("attId");
  const perm = await requireWorkspacePermission(c, wsId, "tasks.write");
  if (!perm.ok) return perm.response;

  await c.env.DB.batch([
    c.env.DB.prepare(`DELETE FROM attachment_chunks WHERE attachment_id = ?`).bind(attId),
    c.env.DB.prepare(
      `UPDATE attachments SET deleted_at = ? WHERE id = ? AND workspace_id = ?`,
    ).bind(nowIso(), attId, wsId),
  ]);

  return c.json({ ok: true });
});

export { attachmentRoutes };
