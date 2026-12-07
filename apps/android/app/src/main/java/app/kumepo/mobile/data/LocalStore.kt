package app.kumepo.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local-First SQLite Database, Outbox Sync Queue, Android Keystore Vault & Relay HTTP Client
 * Covers TODO-01, SYNC-01, SEC-01, and multi-instance isolation (Section 2.1).
 */

@Serializable
data class LocalTask(
    val id: String = "tsk_${UUID.randomUUID().toString().replace("-", "")}",
    val workspaceId: String = "local_ws",
    val projectId: String? = null,
    val title: String,
    val description: String = "",
    val status: String = "open",
    val category: String = "todo",
    val priority: String = "none",
    val allDayDate: String? = null,
    val dueAt: String? = null,
    val timezone: String = "UTC",
    val recurrenceRule: String? = null,
    val sortKey: String = "V",
    val version: Int = 1,
    val updatedAt: String = Instant.now().toString(),
    val completedAt: String? = null,
    val deletedAt: String? = null,
)

@Serializable
data class LocalProject(
    val id: String = "prj_${UUID.randomUUID().toString().replace("-", "")}",
    val workspaceId: String = "local_ws",
    val name: String,
    val description: String = "",
    val deadlineDate: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: String = Instant.now().toString(),
    val deletedAt: String? = null,
)

@Serializable
data class LocalCaptureItem(
    val id: String = "itm_${UUID.randomUUID().toString().replace("-", "")}",
    val sourceType: String = "text",
    val intentKind: String = "auto",
    val originalText: String = "",
    val machineTranscript: String? = null,
    val editedTranscript: String? = null,
    val asrStatus: String? = null,
    val audioFilePath: String? = null,
    val createdAt: String = Instant.now().toString(),
    val attachmentPath: String? = null,
    val projectId: String? = null,
)

@Serializable
data class OutboxMutation(
    val mutationId: String = "mut_${UUID.randomUUID().toString().replace("-", "")}",
    val entityType: String,
    val entityId: String,
    val operation: String,
    val baseVersion: Int,
    val changedFieldsJson: String,
    val clientTimestamp: String = Instant.now().toString(),
)

class KumepoLocalDb(context: Context, instanceNamespace: String = "default") :
    SQLiteOpenHelper(context, "kumepo_${instanceNamespace.replace(Regex("[^a-zA-Z0-9_]"), "_")}.db", null, 4) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tasks (
                id TEXT PRIMARY KEY,
                workspace_id TEXT NOT NULL,
                project_id TEXT,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'open',
                category TEXT NOT NULL DEFAULT 'todo',
                priority TEXT NOT NULL DEFAULT 'none',
                all_day_date TEXT,
                due_at TEXT,
                timezone TEXT NOT NULL DEFAULT 'UTC',
                recurrence_rule TEXT,
                sort_key TEXT NOT NULL DEFAULT 'V',
                version INTEGER NOT NULL DEFAULT 1,
                updated_at TEXT NOT NULL,
                completed_at TEXT,
                deleted_at TEXT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS items (
                id TEXT PRIMARY KEY,
                source_type TEXT NOT NULL,
                intent_kind TEXT NOT NULL,
                original_text TEXT NOT NULL DEFAULT '',
                machine_transcript TEXT,
                edited_transcript TEXT,
                asr_status TEXT,
                audio_file_path TEXT,
                created_at TEXT NOT NULL,
                attachment_path TEXT,
                project_id TEXT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_projects (
                id TEXT PRIMARY KEY,
                workspace_id TEXT NOT NULL,
                name TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                deadline_date TEXT,
                sort_order INTEGER NOT NULL DEFAULT 0,
                updated_at TEXT NOT NULL,
                deleted_at TEXT
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS outbox_mutations (
                mutation_id TEXT PRIMARY KEY,
                entity_type TEXT NOT NULL,
                entity_id TEXT NOT NULL,
                operation TEXT NOT NULL,
                base_version INTEGER NOT NULL,
                changed_fields_json TEXT NOT NULL,
                client_timestamp TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sync_state (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN attachment_path TEXT") }
        }
        if (oldVersion < 3) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN project_id TEXT") }
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS local_projects (
                    id TEXT PRIMARY KEY,
                    workspace_id TEXT NOT NULL,
                    name TEXT NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    deadline_date TEXT,
                    sort_order INTEGER NOT NULL DEFAULT 0,
                    updated_at TEXT NOT NULL,
                    deleted_at TEXT
                )
                """.trimIndent(),
            )
        }
        if (oldVersion < 4) {
            runCatching { db.execSQL("ALTER TABLE tasks ADD COLUMN category TEXT NOT NULL DEFAULT 'todo'") }
            runCatching { db.execSQL("ALTER TABLE tasks ADD COLUMN completed_at TEXT") }
        }
    }

    fun listProjects(): List<LocalProject> {
        val out = mutableListOf<LocalProject>()
        readableDatabase.rawQuery(
            "SELECT id, workspace_id, name, description, deadline_date, sort_order, updated_at, deleted_at FROM local_projects WHERE deleted_at IS NULL ORDER BY sort_order ASC, updated_at DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    LocalProject(
                        id = c.getString(0),
                        workspaceId = c.getString(1),
                        name = c.getString(2),
                        description = c.getString(3),
                        deadlineDate = c.getString(4),
                        sortOrder = c.getInt(5),
                        updatedAt = c.getString(6),
                        deletedAt = c.getString(7),
                    ),
                )
            }
        }
        return out
    }

    fun upsertProject(project: LocalProject) {
        val cv = ContentValues().apply {
            put("id", project.id)
            put("workspace_id", project.workspaceId)
            put("name", project.name)
            put("description", project.description)
            put("deadline_date", project.deadlineDate)
            put("sort_order", project.sortOrder)
            put("updated_at", project.updatedAt)
            put("deleted_at", project.deletedAt)
        }
        writableDatabase.insertWithOnConflict("local_projects", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteProject(id: String) {
        val cv = ContentValues().apply {
            put("deleted_at", Instant.now().toString())
            put("updated_at", Instant.now().toString())
        }
        writableDatabase.update("local_projects", cv, "id = ?", arrayOf(id))
    }

    fun listActiveTasks(): List<LocalTask> {
        val out = mutableListOf<LocalTask>()
        readableDatabase.rawQuery(
            "SELECT id, workspace_id, project_id, title, description, status, category, priority, all_day_date, due_at, timezone, recurrence_rule, sort_key, version, updated_at, completed_at, deleted_at FROM tasks WHERE deleted_at IS NULL ORDER BY updated_at DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    LocalTask(
                        id = c.getString(0),
                        workspaceId = c.getString(1),
                        projectId = c.getString(2),
                        title = c.getString(3),
                        description = c.getString(4),
                        status = c.getString(5),
                        category = c.getString(6)?.takeIf { it.isNotBlank() } ?: "todo",
                        priority = c.getString(7),
                        allDayDate = c.getString(8),
                        dueAt = c.getString(9),
                        timezone = c.getString(10),
                        recurrenceRule = c.getString(11),
                        sortKey = c.getString(12),
                        version = c.getInt(13),
                        updatedAt = c.getString(14),
                        completedAt = c.getString(15),
                        deletedAt = c.getString(16),
                    ),
                )
            }
        }
        return out
    }

    fun upsertTaskAndEnqueueOutbox(task: LocalTask, operation: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("id", task.id)
                put("workspace_id", task.workspaceId)
                put("project_id", task.projectId)
                put("title", task.title)
                put("description", task.description)
                put("status", task.status)
                put("category", task.category)
                put("priority", task.priority)
                put("all_day_date", task.allDayDate)
                put("due_at", task.dueAt)
                put("timezone", task.timezone)
                put("recurrence_rule", task.recurrenceRule)
                put("sort_key", task.sortKey)
                put("version", task.version)
                put("updated_at", task.updatedAt)
                put("completed_at", task.completedAt)
                put("deleted_at", task.deletedAt)
            }
            db.insertWithOnConflict("tasks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)

            val mut = OutboxMutation(
                entityType = "task",
                entityId = task.id,
                operation = operation,
                baseVersion = if (operation == "create") 0 else task.version,
                changedFieldsJson = Json.encodeToString(
                    mapOf<String, String?>(
                        "project_id" to task.projectId,
                        "title" to task.title,
                        "description" to task.description,
                        "status" to task.status,
                        "priority" to task.priority,
                        "all_day_date" to task.allDayDate,
                        "due_at" to task.dueAt,
                        "deleted_at" to task.deletedAt,
                    ),
                ),
            )
            val mcv = ContentValues().apply {
                put("mutation_id", mut.mutationId)
                put("entity_type", mut.entityType)
                put("entity_id", mut.entityId)
                put("operation", mut.operation)
                put("base_version", mut.baseVersion)
                put("changed_fields_json", mut.changedFieldsJson)
                put("client_timestamp", mut.clientTimestamp)
            }
            db.insertWithOnConflict("outbox_mutations", null, mcv, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveCaptureItem(item: LocalCaptureItem) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("source_type", item.sourceType)
            put("intent_kind", item.intentKind)
            put("original_text", item.originalText)
            put("machine_transcript", item.machineTranscript)
            put("edited_transcript", item.editedTranscript)
            put("asr_status", item.asrStatus)
            put("audio_file_path", item.audioFilePath)
            put("created_at", item.createdAt)
            put("attachment_path", item.attachmentPath)
            put("project_id", item.projectId)
        }
        writableDatabase.insertWithOnConflict("items", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteItem(id: String) {
        writableDatabase.delete("items", "id = ?", arrayOf(id))
    }

    fun pendingOutboxCount(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM outbox_mutations", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

    fun listItems(): List<LocalCaptureItem> {
        val out = mutableListOf<LocalCaptureItem>()
        readableDatabase.rawQuery(
            "SELECT id, source_type, intent_kind, original_text, machine_transcript, edited_transcript, asr_status, audio_file_path, created_at, attachment_path, project_id FROM items ORDER BY created_at DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    LocalCaptureItem(
                        id = c.getString(0),
                        sourceType = c.getString(1),
                        intentKind = c.getString(2),
                        originalText = c.getString(3),
                        machineTranscript = c.getString(4),
                        editedTranscript = c.getString(5),
                        asrStatus = c.getString(6),
                        audioFilePath = c.getString(7),
                        createdAt = c.getString(8),
                        attachmentPath = c.getString(9),
                        projectId = c.getString(10),
                    ),
                )
            }
        }
        return out
    }

    fun pendingOutbox(limit: Int = 50): List<OutboxMutation> {
        val out = mutableListOf<OutboxMutation>()
        readableDatabase.rawQuery(
            "SELECT mutation_id, entity_type, entity_id, operation, base_version, changed_fields_json, client_timestamp FROM outbox_mutations LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    OutboxMutation(
                        mutationId = c.getString(0),
                        entityType = c.getString(1),
                        entityId = c.getString(2),
                        operation = c.getString(3),
                        baseVersion = c.getInt(4),
                        changedFieldsJson = c.getString(5),
                        clientTimestamp = c.getString(6),
                    ),
                )
            }
        }
        return out
    }

    fun ackOutbox(mutationIds: List<String>) {
        if (mutationIds.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in mutationIds) {
                db.delete("outbox_mutations", "mutation_id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

/**
 * Android Keystore AES-256-GCM Secret Vault for access/refresh tokens and Device-Only AI keys (SEC-01)
 */
object KeystoreVault {
    private const val KEY_ALIAS = "kumepo_device_vault_aes_v1"

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String? = runCatching {
        val all = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = all.copyOfRange(0, 12)
        val ct = all.copyOfRange(12, all.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()
}

class KumepoSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("kumepo_instance", Context.MODE_PRIVATE)
        val backendUrl = prefs.getString("backend_url", null)?.trimEnd('/') ?: return@withContext Result.success()
        val encToken = prefs.getString("encrypted_access_token", null) ?: return@withContext Result.success()
        val workspaceId = prefs.getString("workspace_id", null) ?: return@withContext Result.success()
        val token = KeystoreVault.decrypt(encToken) ?: return@withContext Result.failure()

        val db = KumepoLocalDb(applicationContext, backendUrl)
        val pending = db.pendingOutbox()
        if (pending.isEmpty()) return@withContext Result.success()

        val payload = buildString {
            append("""{"workspace_id":"$workspaceId","client_id":"android_client","mutations":[""")
            append(
                pending.joinToString(",") { m ->
                    """{"mutation_id":"${m.mutationId}","entity_type":"${m.entityType}","entity_id":"${m.entityId}","operation":"${m.operation}","base_version":${m.baseVersion},"changed_fields":${m.changedFieldsJson},"client_timestamp":"${m.clientTimestamp}"}"""
                },
            )
            append("]}")
        }

        val req = Request.Builder()
            .url("$backendUrl/api/v1/sync/push")
            .header("Authorization", "Bearer $token")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    db.ackOutbox(pending.map { it.mutationId })
                    Result.success()
                } else if (res.code == 429 || res.code >= 500) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        }.getOrElse { Result.retry() }
    }
}
