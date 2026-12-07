package app.kumepo.mobile.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Minimal typed client for the user's own Kumepo Relay (Cloudflare Worker) — /api/v1.
 * Only talks to the URL the user configured; refreshes the access token once on 401.
 * Never logs Authorization headers or tokens.
 */
class RelayClient(private val settings: AppSettings) {

    data class Workspace(val id: String, val name: String, val role: String)
    data class Me(val displayName: String, val workspaces: List<Workspace>)
    data class Project(val id: String, val name: String, val description: String, val repoRef: String?)
    data class Provider(
        val id: String,
        val displayName: String,
        val protocol: String,
        val defaultModel: String,
        val credentialLocation: String,
    )
    data class AgentInfo(val adapterId: String, val name: String, val isTest: Boolean, val models: List<String>)
    data class Runner(
        val id: String,
        val name: String,
        val platform: String,
        val status: String,
        val lastSeenAt: String?,
        val revoked: Boolean,
        val agents: List<AgentInfo>,
    )
    data class Run(
        val id: String,
        val projectId: String,
        val status: String,
        val prompt: String,
        val adapterId: String,
        val modelId: String?,
        val runnerId: String?,
        val intensity: String,
        val diffSummary: String?,
        val testSummary: String?,
        val errorMessage: String?,
        val createdAt: String,
        val updatedAt: String,
    )
    data class Approval(
        val id: String,
        val runId: String,
        val agentName: String,
        val toolName: String,
        val commandOrScope: String,
        val riskLevel: String,
        val reason: String,
        val status: String,
        val expiresAt: String,
    )
    data class RunEvent(val type: String, val text: String)
    data class SuggestedTask(
        val title: String,
        val rationale: String,
        val priority: String,
        val category: String = "todo",
    )
    data class TaskClassification(
        val id: String,
        val category: String,
        val priority: String,
    )
    data class ProjectReviewResult(
        val suggestedTasks: List<SuggestedTask>,
        val obsoleteItemIds: List<String>,
        val taskClassifications: List<TaskClassification> = emptyList(),
        val isMock: Boolean,
    )

    class ApiException(val code: Int, message: String) : Exception(message)

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json".toMediaType()

    private fun base(url: String? = settings.backendUrl): String =
        (url ?: throw ApiException(0, "尚未配置实例地址")).trimEnd('/')

    private suspend fun call(
        method: String,
        path: String,
        body: JSONObject? = null,
        baseUrl: String? = null,
        token: String? = null,
        allowRefresh: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        val access = token ?: settings.accessToken() ?: throw ApiException(401, "未登录")
        val req = Request.Builder()
            .url(base(baseUrl ?: settings.backendUrl) + "/api/v1" + path)
            .header("Authorization", "Bearer $access")
            .header("Accept", "application/json")
            .method(method, body?.toString()?.toRequestBody(jsonType) ?: if (method == "POST") "{}".toRequestBody(jsonType) else null)
            .build()
        val (code, text) = try {
            http.newCall(req).execute().use { it.code to (it.body?.string() ?: "") }
        } catch (e: Exception) {
            throw ApiException(-1, "无法连接到实例：${e.javaClass.simpleName}")
        }
        if (code == 401 && allowRefresh && token == null && refresh()) {
            return@withContext call(method, path, body, baseUrl, null, allowRefresh = false)
        }
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(text).optJSONObject("error")?.optString("message") }.getOrNull()
            throw ApiException(code, msg?.takeIf { it.isNotBlank() } ?: "请求失败 (HTTP $code)")
        }
        text
    }

    private suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        val rt = settings.refreshToken() ?: return@withContext false
        val req = Request.Builder()
            .url(base() + "/api/v1/auth/session/refresh")
            .post(JSONObject().put("refresh_token", rt).toString().toRequestBody(jsonType))
            .build()
        runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use false
                val o = JSONObject(res.body?.string() ?: "{}")
                val at = o.optString("access_token")
                if (at.isBlank()) return@use false
                settings.storeTokens(at, o.optString("refresh_token").ifBlank { null })
                true
            }
        }.getOrDefault(false)
    }

    /** Validates a URL + token before saving them. */
    suspend fun probe(url: String, accessToken: String): Me {
        val text = call("GET", "/auth/me", baseUrl = url, token = accessToken)
        return parseMe(text)
    }

    suspend fun me(): Me = parseMe(call("GET", "/auth/me"))

    private fun parseMe(text: String): Me {
        val o = JSONObject(text)
        val user = o.optJSONObject("user")
        val ws = o.optJSONArray("workspaces") ?: JSONArray()
        return Me(
            displayName = user?.optString("display_name").orEmpty(),
            workspaces = (0 until ws.length()).map { i ->
                val w = ws.getJSONObject(i)
                Workspace(w.optString("id"), w.optString("name"), w.optString("role"))
            },
        )
    }

    suspend fun projects(ws: String): List<Project> {
        val arr = JSONObject(call("GET", "/workspaces/$ws/projects")).optJSONArray("projects") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            Project(
                id = p.optString("id"),
                name = p.optString("name").ifBlank { p.optString("id") },
                description = p.optString("description"),
                repoRef = p.optStringOrNull("repo_ref"),
            )
        }
    }

    suspend fun deleteProject(ws: String, projectId: String) {
        call("DELETE", "/workspaces/$ws/projects/$projectId")
    }

    suspend fun providers(ws: String): List<Provider> {
        val arr = JSONObject(call("GET", "/workspaces/$ws/providers")).optJSONArray("providers") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            Provider(
                id = p.optString("id"),
                displayName = p.optString("display_name").ifBlank { p.optString("protocol") },
                protocol = p.optString("protocol"),
                defaultModel = p.optString("default_model"),
                credentialLocation = p.optString("credential_location"),
            )
        }
    }

    suspend fun runners(ws: String): List<Runner> {
        val arr = JSONObject(call("GET", "/workspaces/$ws/devices")).optJSONArray("devices") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val d = arr.getJSONObject(i)
            val agents = d.optJSONArray("agents") ?: JSONArray()
            Runner(
                id = d.optString("id"),
                name = d.optString("name"),
                platform = d.optString("platform"),
                status = d.optString("status"),
                lastSeenAt = d.optStringOrNull("last_seen_at"),
                revoked = d.optStringOrNull("revoked_at") != null,
                agents = (0 until agents.length()).map { j ->
                    val a = agents.getJSONObject(j)
                    val models = a.optJSONArray("models") ?: JSONArray()
                    AgentInfo(
                        adapterId = a.optString("adapter_id"),
                        name = a.optString("name"),
                        isTest = a.optBoolean("is_test_adapter"),
                        models = (0 until models.length()).mapNotNull { k ->
                            when (val m = models.get(k)) {
                                is String -> m
                                is JSONObject -> m.optString("id").ifBlank { m.optString("name") }
                                else -> null
                            }
                        },
                    )
                },
            )
        }
    }

    suspend fun runs(ws: String): List<Run> {
        val arr = JSONObject(call("GET", "/workspaces/$ws/runs")).optJSONArray("runs") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val r = arr.getJSONObject(i)
            Run(
                id = r.optString("id"),
                projectId = r.optString("project_id"),
                status = r.optString("status"),
                prompt = r.optString("prompt"),
                adapterId = r.optString("adapter_id"),
                modelId = r.optStringOrNull("model_id"),
                runnerId = r.optStringOrNull("runner_id"),
                intensity = r.optString("intensity"),
                diffSummary = r.optStringOrNull("diff_summary"),
                testSummary = r.optStringOrNull("test_summary"),
                errorMessage = r.optStringOrNull("error_message"),
                createdAt = r.optString("created_at"),
                updatedAt = r.optString("updated_at"),
            )
        }
    }

    suspend fun approvals(ws: String, status: String = "pending"): List<Approval> {
        val arr = JSONObject(call("GET", "/workspaces/$ws/approvals?status=$status")).optJSONArray("approvals") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            Approval(
                id = a.optString("id"),
                runId = a.optString("run_id"),
                agentName = a.optString("agent_name"),
                toolName = a.optString("tool_name"),
                commandOrScope = a.optString("command_or_scope"),
                riskLevel = a.optString("risk_level"),
                reason = a.optString("reason"),
                status = a.optString("status"),
                expiresAt = a.optString("expires_at"),
            )
        }
    }

    suspend fun decide(ws: String, approvalId: String, decision: String) {
        call("POST", "/workspaces/$ws/approvals/$approvalId/decide", JSONObject().put("decision", decision))
    }

    suspend fun cancelRun(ws: String, runId: String) {
        call("POST", "/workspaces/$ws/runs/$runId/cancel")
    }

    suspend fun createRun(
        ws: String,
        projectId: String,
        runnerId: String?,
        adapterId: String,
        modelId: String?,
        prompt: String,
        intensity: String,
    ): String {
        val body = JSONObject()
            .put("project_id", projectId)
            .put("adapter_id", adapterId)
            .put("prompt", prompt)
            .put("intensity", intensity)
        if (!runnerId.isNullOrBlank()) body.put("runner_id", runnerId)
        if (!modelId.isNullOrBlank()) body.put("model_id", modelId)
        return JSONObject(call("POST", "/workspaces/$ws/runs", body)).optString("id")
    }

    suspend fun runEvents(ws: String, runId: String): List<RunEvent> {
        val o = JSONObject(call("GET", "/workspaces/$ws/runs/$runId/events"))
        val batches = o.optJSONArray("events") ?: JSONArray()
        val out = mutableListOf<RunEvent>()
        for (i in 0 until batches.length()) {
            val b = batches.getJSONObject(i)
            val raw = b.opt("events_json")
            val events: JSONArray = when (raw) {
                is JSONArray -> raw
                is String -> runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
                else -> b.optJSONArray("events") ?: JSONArray()
            }
            for (j in 0 until events.length()) {
                val e = events.optJSONObject(j) ?: continue
                val type = e.optString("type", e.optString("kind", "event"))
                val payload = e.optJSONObject("payload") ?: e
                val text = listOf("text", "message", "content", "summary", "command", "title")
                    .firstNotNullOfOrNull { k -> payload.optStringOrNull(k) }
                    ?: payload.toString()
                out.add(RunEvent(type, text))
            }
        }
        return out
    }

    suspend fun reviewProject(
        ws: String,
        providerId: String,
        projectName: String,
        projectDescription: String,
        deadlineDate: String?,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): ProjectReviewResult {
        val tasksArr = JSONArray().apply {
            tasks.take(60).forEach { t ->
                put(
                    JSONObject()
                        .put("id", t.id)
                        .put("title", t.title)
                        .put("status", t.status)
                        .put("priority", t.priority),
                )
            }
        }
        val inspArr = JSONArray().apply {
            inspirations.take(40).forEach { item ->
                val text = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
                if (text.isNotEmpty()) {
                    put(JSONObject().put("id", item.id).put("text", text.take(1000)))
                }
            }
        }
        val body = JSONObject()
            .put("provider_id", providerId)
            .put("project_name", projectName)
            .put("project_description", projectDescription)
            .put("deadline_date", deadlineDate)
            .put("tasks", tasksArr)
            .put("inspirations", inspArr)
        val o = JSONObject(call("POST", "/workspaces/$ws/ai/project-review", body))
        val sugArr = o.optJSONArray("suggested_tasks") ?: JSONArray()
        val obsArr = o.optJSONArray("obsolete_item_ids") ?: JSONArray()
        val clsArr = o.optJSONArray("task_classifications") ?: JSONArray()
        return ProjectReviewResult(
            suggestedTasks = (0 until sugArr.length()).mapNotNull { i ->
                val s = sugArr.optJSONObject(i) ?: return@mapNotNull null
                val title = s.optString("title").trim()
                if (title.isEmpty()) return@mapNotNull null
                val cat = s.optString("category", "todo").takeIf { it in setOf("todo", "requirement", "bug") } ?: "todo"
                SuggestedTask(
                    title = title,
                    rationale = s.optString("rationale").trim(),
                    priority = s.optString("priority", "medium"),
                    category = cat,
                )
            },
            obsoleteItemIds = (0 until obsArr.length()).mapNotNull { i ->
                obsArr.optString(i).takeIf { it.isNotBlank() }
            },
            taskClassifications = (0 until clsArr.length()).mapNotNull { i ->
                val c = clsArr.optJSONObject(i) ?: return@mapNotNull null
                val id = c.optString("id").trim()
                if (id.isEmpty()) return@mapNotNull null
                val cat = c.optString("category", "todo").takeIf { it in setOf("todo", "requirement", "bug") } ?: "todo"
                val prio = c.optString("priority", "none").takeIf { it in setOf("urgent", "high", "medium", "low", "none") } ?: "none"
                TaskClassification(id = id, category = cat, priority = prio)
            },
            isMock = o.optBoolean("is_mock", false),
        )
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }
