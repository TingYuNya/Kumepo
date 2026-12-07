package app.kumepo.mobile.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.kumepo.mobile.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * One-tap Todo Exporter:
 *  1. High-resolution Warm Apricot-Coral & Honey Macaron PNG image card sheet (Gallery + Share).
 *  2. Excel/WPS-compatible UTF-8 BOM CSV spreadsheet (Downloads + Share).
 */
object TodoExporter {
    private val stampFmt = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    private val displayTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun categoryLabelZh(category: String): String = when (category) {
        "bug" -> "Bug"
        "requirement" -> "需求"
        else -> "待办"
    }

    fun statusLabelZh(status: String): String = when (status) {
        "done" -> "已完成"
        "in_progress" -> "进行中"
        "ai_suggested" -> "AI建议"
        else -> "待办"
    }

    fun priorityLabelZh(priority: String): String = when (priority) {
        "urgent" -> "紧急"
        "high" -> "高"
        "medium" -> "中"
        "low" -> "低"
        else -> "常规"
    }

    /** RFC-4180 CSV escaping. */
    fun escapeCsvField(raw: String): String {
        val clean = raw.replace("\r\n", "\n").replace("\r", "\n")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
            "\"" + clean.replace("\"", "\"\"") + "\""
        } else {
            clean
        }
    }

    /**
     * Generates a UTF-8 BOM CSV spreadsheet compatible with Excel, WPS, Numbers, and Google Sheets.
     */
    fun buildCsv(
        projectName: String,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem> = emptyList(),
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM so Excel opens Chinese with zero garbled text
        sb.appendLine("项目,类型,状态,优先级,标题,执行思路,日期,更新时间")
        tasks.forEach { t ->
            sb.appendLine(
                listOf(
                    projectName,
                    categoryLabelZh(t.category),
                    statusLabelZh(t.status),
                    priorityLabelZh(t.priority),
                    t.title,
                    t.description,
                    t.allDayDate.orEmpty(),
                    t.updatedAt,
                ).joinToString(",") { escapeCsvField(it) },
            )
        }
        inspirations.forEach { item ->
            val body = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim()
            val title = body.lineSequence().firstOrNull()?.take(80).orEmpty().ifBlank { "灵感记录" }
            val rest = body.removePrefix(title).trim()
            sb.appendLine(
                listOf(
                    projectName,
                    "灵感",
                    "置顶灵感",
                    "常规",
                    title,
                    rest,
                    "",
                    item.createdAt,
                ).joinToString(",") { escapeCsvField(it) },
            )
        }
        return sb.toString()
    }

    private fun safeFileName(prefix: String, projectName: String, ext: String): String {
        val sanitized = projectName.replace(Regex("[^\\p{L}\\p{N}_-]"), "_").take(24).ifBlank { "kumepo" }
        val ts = LocalDateTime.now().format(stampFmt)
        return "${prefix}_${sanitized}_$ts.$ext"
    }

    private fun exportCacheDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    /** Renders a crisp Warm Apricot-Coral & Honey Macaron long-image Bitmap of the current project cards. */
    fun renderPngBitmap(
        context: Context,
        projectName: String,
        ddlLabel: String?,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): Bitmap {
        val width = 1080
        val pad = 48f
        val contentW = (width - pad * 2).toInt()
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.chill_round_regular) }.getOrNull() ?: Typeface.DEFAULT
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.chill_round_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val bgColor = Color.parseColor("#FFFBF6")
        val coralColor = Color.parseColor("#DD7554")
        val coralLip = Color.parseColor("#B85537")
        val surfaceColor = Color.parseColor("#FFFFFF")
        val hairlineColor = Color.parseColor("#EAE0D5")
        val inkPrimary = Color.parseColor("#2B221E")
        val inkSecondary = Color.parseColor("#665952")
        val inkTertiary = Color.parseColor("#9C8E85")
        val honeyBg = Color.parseColor("#FFF9E4")
        val honeyBorder = Color.parseColor("#D9A33A")
        val honeyInk = Color.parseColor("#8C5D00")
        val urgentBg = Color.parseColor("#FFF1EE")
        val urgentBorder = Color.parseColor("#E0644E")
        val aiBg = Color.parseColor("#FFF2E4")
        val aiBorder = Color.parseColor("#E06E48")

        fun textPaint(sizePx: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            typeface = if (bold) fontBold else fontReg
        }

        fun layout(text: String, paint: TextPaint, maxW: Int): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, maxW.coerceAtLeast(100))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(8f, 1f)
                .setIncludePad(false)
                .build()

        val titleTp = textPaint(38f, inkPrimary, bold = true)
        val descTp = textPaint(29f, inkSecondary, bold = false)
        val metaTp = textPaint(25f, inkTertiary, bold = true)
        val inspTitleTp = textPaint(34f, inkPrimary, bold = true)

        val doneCount = tasks.count { it.status == "done" }
        val activeTasks = tasks.filter { it.status != "done" }
        val doneTasks = tasks.filter { it.status == "done" }

        data class CardBlock(
            val bg: Int,
            val border: Int,
            val dashed: Boolean,
            val alpha: Int,
            val tagText: String,
            val tagColor: Int,
            val titleLayout: StaticLayout,
            val descLayout: StaticLayout?,
            val totalHeight: Float,
        )

        val cardInnerW = (contentW - 64).coerceAtLeast(200)
        val blocks = mutableListOf<CardBlock>()

        inspirations.forEach { item ->
            val raw = (item.editedTranscript ?: item.machineTranscript ?: item.originalText).trim().ifBlank { "语音/灵感记录" }
            val tl = layout(raw, inspTitleTp, cardInnerW)
            val h = 32f + 36f + 14f + tl.height + 32f
            blocks.add(CardBlock(honeyBg, honeyBorder, true, 255, "灵感", honeyInk, tl, null, h))
        }

        activeTasks.forEach { t ->
            val isAi = t.status == "ai_suggested"
            val isUrg = !isAi && (t.priority == "high" || t.priority == "urgent" || t.category == "bug")
            val bg = when {
                isAi -> aiBg
                isUrg -> urgentBg
                else -> surfaceColor
            }
            val bd = when {
                isAi -> aiBorder
                isUrg -> urgentBorder
                else -> hairlineColor
            }
            val tag = buildString {
                if (isAi) append("AI 建议 · ")
                append(categoryLabelZh(t.category))
                if (t.priority == "urgent" || t.priority == "high") append(" · 高优")
                t.allDayDate?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
            }
            val tagColor = when {
                isAi -> Color.parseColor("#C24A2B")
                isUrg -> Color.parseColor("#C93852")
                else -> inkTertiary
            }
            val tl = layout(t.title, titleTp, cardInnerW)
            val dl = t.description.trim().takeIf { it.isNotEmpty() }?.let { layout(it, descTp, cardInnerW) }
            val h = 32f + 34f + 14f + tl.height + (if (dl != null) 14f + dl.height else 0f) + 32f
            blocks.add(CardBlock(bg, bd, isAi, 255, tag, tagColor, tl, dl, h))
        }

        doneTasks.forEach { t ->
            val tl = layout("✓ ${t.title}", textPaint(34f, inkTertiary, bold = true), cardInnerW)
            val h = 28f + 30f + 10f + tl.height + 28f
            blocks.add(CardBlock(Color.parseColor("#F6EFE6"), hairlineColor, false, 210, "已完成 · ${categoryLabelZh(t.category)}", inkTertiary, tl, null, h))
        }

        val bannerH = 228f
        val cardsGap = 24f
        val footerH = 104f
        val totalCardsH = if (blocks.isEmpty()) 140f else blocks.sumOf { it.totalHeight.toDouble() }.toFloat() + (blocks.size - 1) * cardsGap
        val totalHeight = (pad + bannerH + 34f + totalCardsH + footerH + pad).toInt().coerceIn(540, 14_000)

        val bmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(bgColor)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // Top Coral Banner with tactile bottom lip
        val bannerRect = RectF(pad, pad, width - pad, pad + bannerH - 8f)
        fillPaint.color = coralLip
        canvas.drawRoundRect(RectF(pad, pad + 8f, width - pad, pad + bannerH), 34f, 34f, fillPaint)
        fillPaint.color = coralColor
        canvas.drawRoundRect(bannerRect, 34f, 34f, fillPaint)

        canvas.drawText("kumepo. · 项目清单导出", pad + 36f, pad + 56f, textPaint(26f, Color.argb(220, 255, 255, 255), bold = true))
        canvas.drawText(projectName.take(26), pad + 36f, pad + 118f, textPaint(52f, Color.WHITE, bold = true))
        val sub = buildString {
            append("待办 ${activeTasks.size} · 已完成 $doneCount")
            if (inspirations.isNotEmpty()) append(" · 灵感 ${inspirations.size}")
            if (!ddlLabel.isNullOrBlank()) append(" · $ddlLabel")
        }
        canvas.drawText(sub, pad + 36f, pad + 168f, textPaint(28f, Color.argb(235, 255, 255, 255), bold = false))

        // Progress bar inside banner
        val barLeft = pad + 36f
        val barRight = width - pad - 36f
        val barTop = pad + 190f
        fillPaint.color = Color.argb(70, 255, 255, 255)
        canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barTop + 12f), 6f, 6f, fillPaint)
        val ratio = if (tasks.isNotEmpty()) doneCount.toFloat() / tasks.size.toFloat() else 0f
        if (ratio > 0f) {
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + (barRight - barLeft) * ratio, barTop + 12f), 6f, 6f, fillPaint)
        }

        var cursorY = pad + bannerH + 34f
        if (blocks.isEmpty()) {
            canvas.drawText("当前筛选条件下暂无卡片", pad + 24f, cursorY + 60f, textPaint(34f, inkTertiary, bold = false))
            cursorY += 120f
        } else {
            blocks.forEach { b ->
                val rect = RectF(pad, cursorY, width - pad, cursorY + b.totalHeight)
                fillPaint.color = b.bg
                fillPaint.alpha = b.alpha
                canvas.drawRoundRect(rect, 30f, 30f, fillPaint)
                fillPaint.alpha = 255

                strokePaint.color = b.border
                strokePaint.strokeWidth = 3f
                strokePaint.pathEffect = if (b.dashed) DashPathEffect(floatArrayOf(22f, 14f), 0f) else null
                canvas.drawRoundRect(rect, 30f, 30f, strokePaint)
                strokePaint.pathEffect = null

                val tagPaint = textPaint(25f, b.tagColor, bold = true)
                canvas.drawText(b.tagText, pad + 32f, cursorY + 52f, tagPaint)

                canvas.save()
                canvas.translate(pad + 32f, cursorY + 74f)
                b.titleLayout.draw(canvas)
                if (b.descLayout != null) {
                    canvas.translate(0f, b.titleLayout.height + 14f)
                    b.descLayout.draw(canvas)
                }
                canvas.restore()

                cursorY += b.totalHeight + cardsGap
            }
        }

        // Crisp footer
        val footerText = "导出自 Kumepo · ${LocalDateTime.now().format(displayTimeFmt)}"
        canvas.drawText(footerText, pad + 8f, cursorY + 46f, metaTp)

        return bmp
    }

    suspend fun savePngToGallery(
        context: Context,
        projectName: String,
        ddlLabel: String?,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderPngBitmap(context, projectName, ddlLabel, tasks, inspirations)
            val filename = safeFileName("kumepo_todo", projectName, "png")
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kumepo")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("无法写入系统相册")
                    resolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("无法打开相册输出流")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "已保存长图到相册 Pictures/Kumepo/$filename"
                } else {
                    val out = File(exportCacheDir(context), filename)
                    FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    "已生成长图：${out.name}"
                }
            } finally {
                bmp.recycle()
            }
        }
    }

    suspend fun createPngShareUri(
        context: Context,
        projectName: String,
        ddlLabel: String?,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderPngBitmap(context, projectName, ddlLabel, tasks, inspirations)
            val file = File(exportCacheDir(context), safeFileName("kumepo_todo", projectName, "png"))
            try {
                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bmp.recycle()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    suspend fun saveCsvToDownloads(
        context: Context,
        projectName: String,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildCsv(projectName, tasks, inspirations)
            val filename = safeFileName("kumepo_todo", projectName, "csv")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Kumepo")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("无法写入系统下载目录")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("无法打开下载输出流")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "已保存表格到下载 Download/Kumepo/$filename"
            } else {
                val out = File(exportCacheDir(context), filename)
                out.writeText(csv, Charsets.UTF_8)
                "已生成表格：${out.name}"
            }
        }
    }

    suspend fun createCsvShareUri(
        context: Context,
        projectName: String,
        tasks: List<LocalTask>,
        inspirations: List<LocalCaptureItem>,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildCsv(projectName, tasks, inspirations)
            val file = File(exportCacheDir(context), safeFileName("kumepo_todo", projectName, "csv"))
            file.writeText(csv, Charsets.UTF_8)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    fun launchShareIntent(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
