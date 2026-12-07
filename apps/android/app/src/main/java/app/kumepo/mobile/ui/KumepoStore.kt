package app.kumepo.mobile.ui

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.KumepoLocalDb
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalProject
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.SyncScheduler
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * UI-facing local-first store. Every mutation is written to SQLite + outbox first,
 * then a network-constrained sync is requested if the user connected an instance.
 */
class KumepoStore(private val context: Context, private val settings: AppSettings) {
    var db: KumepoLocalDb = KumepoLocalDb(context, settings.dbNamespace)
        private set

    val projects = mutableStateListOf<LocalProject>()
    val tasks = mutableStateListOf<LocalTask>()
    val items = mutableStateListOf<LocalCaptureItem>()

    init { reload() }

    fun reload() {
        db = KumepoLocalDb(context, settings.dbNamespace)
        projects.clear()
        projects.addAll(db.listProjects())
        tasks.clear()
        tasks.addAll(db.listActiveTasks().map(::normalizeLegacyDate))
        items.clear()
        items.addAll(db.listItems())
        ensureDefaultLocalProject()
        purgeExpiredCompletedTasks(settings.completedAutoDeleteDays)
    }

    /**
     * Creates a friendly default local project ONLY on first initialization (never resurrects
     * after the user explicitly deletes their projects).
     */
    private fun ensureDefaultLocalProject() {
        if (projects.isNotEmpty()) {
            settings.markDefaultProjectInitialized()
            return
        }
        if (settings.hasInitializedDefaultProject) return
        val hasSampleOnly = tasks.isNotEmpty() && tasks.all { it.title.startsWith("示例") }
        val defaultProj = LocalProject(
            id = "prj_local_main",
            workspaceId = settings.workspaceId ?: "local_ws",
            name = if (hasSampleOnly || tasks.isEmpty()) "示例 · Kumepo 迭代" else "默认项目",
            description = if (hasSampleOnly || tasks.isEmpty()) "本地示例项目，可随时修改名称或删除" else "",
            deadlineDate = Dates.today().plusDays(5).toString(),
            sortOrder = 0,
        )
        db.upsertProject(defaultProj)
        projects.add(defaultProj)
        settings.markDefaultProjectInitialized()
        // Bind orphan tasks/items cleanly on first v2 -> v3 upgrade so Project-first mode is never stranded empty
        tasks.toList().filter { it.projectId.isNullOrBlank() }.forEach { t ->
            val bound = t.copy(projectId = defaultProj.id)
            db.upsertTaskAndEnqueueOutbox(bound, "update")
            val idx = tasks.indexOfFirst { it.id == bound.id }
            if (idx >= 0) tasks[idx] = bound
        }
        items.toList().filter { it.projectId.isNullOrBlank() }.forEach { item ->
            val bound = item.copy(projectId = defaultProj.id)
            db.saveCaptureItem(bound)
            val idx = items.indexOfFirst { it.id == bound.id }
            if (idx >= 0) items[idx] = bound
        }
    }

    private fun normalizeLegacyDate(t: LocalTask): LocalTask {
        val d = t.allDayDate ?: return t
        return if (Dates.parse(d) == null) t.copy(allDayDate = if (d == "今天") Dates.today().toString() else null) else t
    }

    private fun afterWrite() {
        if (settings.isConnected) SyncScheduler.requestSync(context)
    }

    fun addProject(name: String, deadlineDate: LocalDate? = null, description: String = ""): LocalProject {
        val p = LocalProject(
            workspaceId = settings.workspaceId ?: "local_ws",
            name = name.trim(),
            description = description.trim(),
            deadlineDate = deadlineDate?.toString(),
            sortOrder = projects.size,
        )
        db.upsertProject(p)
        projects.add(p)
        return p
    }

    fun updateProject(updated: LocalProject) {
        val next = updated.copy(updatedAt = Instant.now().toString())
        db.upsertProject(next)
        val idx = projects.indexOfFirst { it.id == next.id }
        if (idx >= 0) projects[idx] = next else projects.add(next)
    }

    /** Sets or clears DDL on any local or synced remote project (persisted locally by projectId). */
    fun setProjectDeadline(projectId: String, fallbackName: String, deadlineDate: LocalDate?) {
        val existing = projects.firstOrNull { it.id == projectId }
        val next = (existing ?: LocalProject(
            id = projectId,
            workspaceId = settings.workspaceId ?: "local_ws",
            name = fallbackName,
            sortOrder = projects.size,
        )).copy(
            deadlineDate = deadlineDate?.toString(),
            updatedAt = Instant.now().toString(),
        )
        updateProject(next)
    }

    fun deleteProject(project: LocalProject) {
        deleteProjectById(project.id)
    }

    fun deleteProjectById(projectId: String) {
        db.deleteProject(projectId)
        projects.removeAll { it.id == projectId }
        settings.markDefaultProjectInitialized()
        // Keep tasks safe as unassigned instead of destroying user tasks
        tasks.toList().filter { it.projectId == projectId }.forEach { t ->
            updateTask(t.copy(projectId = null))
        }
        items.toList().filter { it.projectId == projectId }.forEach { item ->
            saveItem(item.copy(projectId = null))
        }
    }

    fun addTask(
        title: String,
        date: LocalDate? = Dates.today(),
        priority: String = "none",
        description: String = "",
        projectId: String? = null,
        status: String = "open",
        category: String = "todo",
    ): LocalTask {
        val cleanCat = if (category in setOf("todo", "requirement", "bug")) category else "todo"
        val t = LocalTask(
            projectId = projectId?.takeIf { it.isNotBlank() },
            title = title.trim(),
            description = description,
            status = status,
            category = cleanCat,
            priority = priority,
            allDayDate = date?.toString(),
            timezone = ZoneId.systemDefault().id,
            workspaceId = settings.workspaceId ?: "local_ws",
            completedAt = if (status == "done") Instant.now().toString() else null,
        )
        db.upsertTaskAndEnqueueOutbox(t, "create")
        tasks.add(0, t)
        afterWrite()
        return t
    }

    fun updateTask(updated: LocalTask) {
        val resolvedCompletedAt = when {
            updated.status == "done" -> updated.completedAt ?: Instant.now().toString()
            else -> null
        }
        val next = updated.copy(
            version = updated.version + 1,
            updatedAt = Instant.now().toString(),
            completedAt = resolvedCompletedAt,
        )
        db.upsertTaskAndEnqueueOutbox(next, "update")
        val idx = tasks.indexOfFirst { it.id == next.id }
        if (idx >= 0) tasks[idx] = next else tasks.add(0, next)
        afterWrite()
    }

    fun toggleDone(task: LocalTask) {
        val nextStatus = if (task.status == "done") "open" else "done"
        updateTask(
            task.copy(
                status = nextStatus,
                completedAt = if (nextStatus == "done") Instant.now().toString() else null,
            ),
        )
    }

    /** Soft-deletes all completed tasks older than [retentionDays] (0 = disabled). */
    fun purgeExpiredCompletedTasks(retentionDays: Int): Int {
        val expired = CompletedTaskCleaner.findExpired(tasks.toList(), retentionDays)
        expired.forEach { deleteTask(it) }
        return expired.size
    }

    /** Batch soft-delete of completed tasks, returning them for one-tap Undo. */
    fun clearCompletedTasks(targets: List<LocalTask>): List<LocalTask> {
        val doneTargets = targets.filter { it.status == "done" }
        doneTargets.forEach { deleteTask(it) }
        return doneTargets
    }

    fun restoreTasks(removed: List<LocalTask>) {
        removed.forEach { restoreTask(it) }
    }

    /** Promotes a dashed AI-suggested card (`ai_suggested`) into a confirmed solid Todo (`open`). */
    fun acceptAiSuggestion(task: LocalTask) {
        updateTask(task.copy(status = "open"))
    }

    /** Soft delete (synced as deleted_at). Returns the removed task for undo. */
    fun deleteTask(task: LocalTask): LocalTask {
        val next = task.copy(deletedAt = Instant.now().toString(), version = task.version + 1, updatedAt = Instant.now().toString())
        db.upsertTaskAndEnqueueOutbox(next, "delete")
        tasks.removeAll { it.id == task.id }
        afterWrite()
        return task
    }

    fun restoreTask(task: LocalTask) {
        updateTask(task.copy(deletedAt = null))
    }

    fun saveItem(item: LocalCaptureItem) {
        db.saveCaptureItem(item)
        items.removeAll { it.id == item.id }
        items.add(0, item)
    }

    fun deleteItem(item: LocalCaptureItem) {
        db.deleteItem(item.id)
        items.removeAll { it.id == item.id }
    }

    fun seedSampleProjectsAndCards(): Int {
        val today = Dates.today()
        val p1 = projects.firstOrNull { it.id == "prj_local_main" }
            ?: LocalProject(
                id = "prj_local_main",
                workspaceId = settings.workspaceId ?: "local_ws",
                name = "示例 · Kumepo 迭代",
                description = "移动端卡片体验与 Agent 协同优化",
                deadlineDate = today.plusDays(5).toString(),
                sortOrder = 0,
            ).also { updateProject(it) }
        val p2 = projects.firstOrNull { it.id == "prj_sample_release" }
            ?: LocalProject(
                id = "prj_sample_release",
                workspaceId = settings.workspaceId ?: "local_ws",
                name = "示例 · 周五发布",
                description = "版本发布前验收清单",
                deadlineDate = today.plusDays(2).toString(),
                sortOrder = 1,
            ).also { updateProject(it) }

        addTask("示例 · 整理本周会议纪要并发给团队", today, priority = "high", description = "1. 汇总关键结论与负责人\n2. 同步给设计开发并确认下周节奏", projectId = p1.id)
        addTask("示例 · 给折叠屏展开态补充双栏布局截图", today, priority = "medium", description = "检查键盘弹出时底部按钮是否被遮挡", projectId = p1.id)
        addTask("示例 · 核对发布说明与隐私权限清单", today.plusDays(1), priority = "high", description = "确认无多余权限声明并更新版本号", projectId = p2.id)
        saveItem(
            LocalCaptureItem(
                sourceType = "text",
                intentKind = "idea",
                originalText = "示例灵感 · 给项目卡片增加自定义颜色标签，方便区分工作与副业",
                projectId = p1.id,
            ),
        )
        return 4
    }

    fun pendingSyncCount(): Int = db.pendingOutboxCount()

    /** Copies local-mode tasks into the newly connected instance database (user-confirmed). */
    fun importLocalTasksIntoCurrent(): Int {
        val local = KumepoLocalDb(context, "default").listActiveTasks().map(::normalizeLegacyDate)
        local.forEach { t ->
            db.upsertTaskAndEnqueueOutbox(t.copy(workspaceId = settings.workspaceId ?: t.workspaceId, version = 1), "create")
        }
        reload()
        afterWrite()
        return local.size
    }

    fun localModeTaskCount(): Int = KumepoLocalDb(context, "default").listActiveTasks().size
}

object CompletedTaskCleaner {
    /**
     * Pure helper selecting completed tasks eligible for scheduled auto-deletion.
     * Uses `completedAt` when available, falling back to `updatedAt` for legacy rows.
     */
    fun findExpired(
        tasks: List<LocalTask>,
        retentionDays: Int,
        now: Instant = Instant.now(),
    ): List<LocalTask> {
        if (retentionDays <= 0) return emptyList()
        val cutoff = now.minus(retentionDays.toLong(), ChronoUnit.DAYS)
        return tasks.filter { task ->
            if (task.status != "done" || task.deletedAt != null) return@filter false
            val stamp = runCatching { Instant.parse(task.completedAt ?: task.updatedAt) }.getOrNull()
                ?: return@filter false
            !stamp.isAfter(cutoff)
        }
    }
}

object Dates {
    private val zh = java.util.Locale.SIMPLIFIED_CHINESE
    private val weekday = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun today(): LocalDate = LocalDate.now()

    fun parse(s: String?): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()

    fun weekdayLabel(d: LocalDate): String = weekday[d.dayOfWeek.value - 1]

    fun headerLabel(d: LocalDate = today()): String =
        "${d.monthValue}月${d.dayOfMonth}日 · ${weekdayLabel(d)}"

    fun daysUntil(d: LocalDate): Long = ChronoUnit.DAYS.between(today(), d)

    fun relativeLabel(d: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today(), d)
        return when {
            diff == 0L -> "今天"
            diff == 1L -> "明天"
            diff == -1L -> "昨天"
            diff in 2..6 -> weekdayLabel(d)
            d.year == today().year -> "${d.monthValue}月${d.dayOfMonth}日"
            else -> d.format(DateTimeFormatter.ofPattern("yyyy年M月d日", zh))
        }
    }

    fun nextMonday(): LocalDate = today().with(TemporalAdjusters.next(DayOfWeek.MONDAY))

    fun isOverdue(t: LocalTask): Boolean {
        val d = parse(t.allDayDate) ?: return false
        return t.status != "done" && d.isBefore(today())
    }

    fun relativeTime(iso: String?): String {
        val inst = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
        val mins = ChronoUnit.MINUTES.between(inst, Instant.now())
        return when {
            mins < 1 -> "刚刚"
            mins < 60 -> "${mins} 分钟前"
            mins < 60 * 24 -> "${mins / 60} 小时前"
            mins < 60 * 24 * 7 -> "${mins / (60 * 24)} 天前"
            else -> inst.atZone(ZoneId.systemDefault()).toLocalDate().let { "${it.monthValue}月${it.dayOfMonth}日" }
        }
    }

    fun isSameLocalDay(iso: String?, day: LocalDate = today()): Boolean =
        runCatching { Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate() == day }.getOrDefault(false)
}
