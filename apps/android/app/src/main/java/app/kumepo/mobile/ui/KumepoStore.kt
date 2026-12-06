package app.kumepo.mobile.ui

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.KumepoLocalDb
import app.kumepo.mobile.data.LocalCaptureItem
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

    val tasks = mutableStateListOf<LocalTask>()
    val items = mutableStateListOf<LocalCaptureItem>()

    init { reload() }

    fun reload() {
        db = KumepoLocalDb(context, settings.dbNamespace)
        tasks.clear()
        tasks.addAll(db.listActiveTasks().map(::normalizeLegacyDate))
        items.clear()
        items.addAll(db.listItems())
    }

    private fun normalizeLegacyDate(t: LocalTask): LocalTask {
        val d = t.allDayDate ?: return t
        return if (Dates.parse(d) == null) t.copy(allDayDate = if (d == "今天") Dates.today().toString() else null) else t
    }

    private fun afterWrite() {
        if (settings.isConnected) SyncScheduler.requestSync(context)
    }

    fun addTask(title: String, date: LocalDate? = Dates.today(), priority: String = "none", description: String = ""): LocalTask {
        val t = LocalTask(
            title = title.trim(),
            description = description,
            priority = priority,
            allDayDate = date?.toString(),
            timezone = ZoneId.systemDefault().id,
            workspaceId = settings.workspaceId ?: "local_ws",
        )
        db.upsertTaskAndEnqueueOutbox(t, "create")
        tasks.add(0, t)
        afterWrite()
        return t
    }

    fun updateTask(updated: LocalTask) {
        val next = updated.copy(version = updated.version + 1, updatedAt = Instant.now().toString())
        db.upsertTaskAndEnqueueOutbox(next, "update")
        val idx = tasks.indexOfFirst { it.id == next.id }
        if (idx >= 0) tasks[idx] = next else tasks.add(0, next)
        afterWrite()
    }

    fun toggleDone(task: LocalTask) {
        updateTask(task.copy(status = if (task.status == "done") "open" else "done"))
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

object Dates {
    private val zh = java.util.Locale.SIMPLIFIED_CHINESE
    private val weekday = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun today(): LocalDate = LocalDate.now()

    fun parse(s: String?): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()

    fun weekdayLabel(d: LocalDate): String = weekday[d.dayOfWeek.value - 1]

    fun headerLabel(d: LocalDate = today()): String =
        "${d.monthValue}月${d.dayOfMonth}日 · ${weekdayLabel(d)}"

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
