package app.kumepo.mobile.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.kumepo.mobile.asr.ApiWhisperTranscriber
import app.kumepo.mobile.asr.LocalWhisperTranscriber
import app.kumepo.mobile.asr.PcmWavRecorder
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.media.ImageSanitizer
import app.kumepo.mobile.ui.Dates
import app.kumepo.mobile.ui.KumepoStore
import app.kumepo.mobile.ui.components.DateChips
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoChip
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.LocalKumepoColors
import app.kumepo.mobile.ui.theme.SegmentedControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

private const val DRAFT_PREFS = "kumepo_capture_draft"

/**
 * Quick capture: one screen for text, real 16 kHz voice recording, screenshots and clipboard.
 * Everything is saved locally first; the text draft is persisted so leaving never loses input.
 */
@Composable
fun CaptureScreen(
    store: KumepoStore,
    settings: AppSettings,
    appScope: CoroutineScope,
    initialText: String?,
    initialKind: String?,
    defaultProjectId: String? = null,
    autoRecord: Boolean,
    autoPickImage: Boolean = false,
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val c = LocalKumepoColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val draftPrefs = remember { context.getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE) }

    var text by rememberSaveable { mutableStateOf(initialText ?: draftPrefs.getString("text", "") ?: "") }
    var kind by rememberSaveable { mutableStateOf(initialKind ?: draftPrefs.getString("kind", "todo") ?: "todo") }
    var dateIso by rememberSaveable { mutableStateOf<String?>(Dates.today().toString()) }
    var chosenProjectId by rememberSaveable(defaultProjectId) {
        mutableStateOf(defaultProjectId?.takeIf { it.isNotBlank() && it != "__unassigned__" } ?: store.projects.firstOrNull()?.id)
    }
    var imagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var imageInfo by rememberSaveable { mutableStateOf<String?>(null) }
    var audioPath by rememberSaveable { mutableStateOf<String?>(null) }
    var audioSeconds by rememberSaveable { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    var recordingJob by remember { mutableStateOf<Job?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var amplitude by remember { mutableFloatStateOf(0f) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var confirmLeave by remember { mutableStateOf(false) }
    val isRecording = recordingJob != null

    LaunchedEffect(text, kind) {
        draftPrefs.edit().putString("text", text).putString("kind", kind).apply()
    }
    LaunchedEffect(isRecording) {
        while (isRecording) {
            elapsed = System.currentTimeMillis() - startedAt
            delay(200)
        }
    }

    fun startRecording() {
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val f = File(dir, "rec_${System.currentTimeMillis()}.wav")
        recordingFile = f
        startedAt = System.currentTimeMillis()
        elapsed = 0
        error = null
        recordingJob = scope.launch {
            runCatching { PcmWavRecorder.recordUntilStopped(f, onAmplitude = { amplitude = it }) }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) error = "录音失败：${it.message}" }
        }
    }

    fun stopRecording(keep: Boolean = true) {
        val job = recordingJob ?: return
        val f = recordingFile
        scope.launch {
            job.cancelAndJoin()
            recordingJob = null
            amplitude = 0f
            if (keep && f != null && f.exists() && f.length() > 44) {
                audioPath?.let { File(it).delete() }
                audioPath = f.absolutePath
                audioSeconds = ((f.length() - 44) / (PcmWavRecorder.SAMPLE_RATE_HZ * 2)).toInt()
            } else {
                f?.delete()
            }
        }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else error = "需要麦克风权限才能录音。可在系统设置中开启。"
    }

    fun toggleRecording() {
        if (isRecording) { stopRecording(); return }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(autoRecord) { if (autoRecord && !isRecording && audioPath == null) toggleRecording() }
    DisposableEffect(Unit) { onDispose { recordingJob?.cancel() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val s = ImageSanitizer.compressAndStripExif(context, uri)
            if (s == null) {
                error = "图片过大或无法读取，请裁剪后重试。"
            } else {
                val dir = File(context.filesDir, "attachments").apply { mkdirs() }
                val f = File(dir, "img_${System.currentTimeMillis()}.webp").apply { writeBytes(s.bytes) }
                imagePath?.let { File(it).delete() }
                imagePath = f.absolutePath
                imageInfo = "${s.width}×${s.height} · ${s.bytes.size / 1024} KB · 已移除 EXIF"
                if (kind == "todo" || kind == "note") kind = "bug"
            }
        }
    }
    var launchedAutoPicker by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoPickImage) {
        if (autoPickImage && !launchedAutoPicker && imagePath == null) {
            launchedAutoPicker = true
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    val canSave = !isRecording && (text.isNotBlank() || audioPath != null || imagePath != null)

    fun save() {
        val trimmed = text.trim()
        val date: LocalDate? = Dates.parse(dateIso)
        val message: String
        if (kind == "todo" && trimmed.isNotEmpty()) {
            val firstLine = trimmed.lineSequence().first().take(120)
            val rest = trimmed.removePrefix(firstLine).trim()
            store.addTask(firstLine, date, description = rest, projectId = chosenProjectId)
            val projName = store.projects.firstOrNull { it.id == chosenProjectId }?.name
            message = if (projName != null) "已添加到「$projName」" else if (date != null) "已添加到${Dates.relativeLabel(date)}" else "已添加到待办"
        } else {
            message = "已保存灵感卡片"
        }
        if (kind != "todo" || audioPath != null || imagePath != null) {
            val item = LocalCaptureItem(
                sourceType = when {
                    audioPath != null -> "voice"
                    imagePath != null -> "image"
                    else -> "text"
                },
                intentKind = if (kind == "note") "auto" else kind,
                originalText = trimmed,
                audioFilePath = audioPath,
                attachmentPath = imagePath,
                asrStatus = if (audioPath != null) "saved" else null,
                projectId = chosenProjectId,
            )
            store.saveItem(item)
            val wav = audioPath
            if (wav != null) {
                val transcriber = if (settings.asrMode == "api") {
                    ApiWhisperTranscriber(settings)
                } else {
                    LocalWhisperTranscriber()
                }
                if (transcriber.isReady(context)) {
                    store.saveItem(item.copy(asrStatus = "transcribing"))
                    appScope.launch {
                        val updated = runCatching { transcriber.transcribeWav(context, File(wav)) }
                            .fold(
                                onSuccess = { r -> item.copy(machineTranscript = r.text, asrStatus = "transcribed") },
                                onFailure = { item.copy(asrStatus = "failed") },
                            )
                        store.saveItem(updated)
                    }
                }
            }
        }
        draftPrefs.edit().clear().apply()
        onSaved(message)
    }

    BackHandler(enabled = isRecording) { confirmLeave = true }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!autoRecord && !autoPickImage) runCatching { focus.requestFocus() } }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.canvas)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        ) {
            IconButton(onClick = { if (isRecording) confirmLeave = true else onClose() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回（草稿会保留）", tint = c.inkPrimary)
            }
            Text("新记录", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            Spacer(Modifier.weight(1f))
            KumepoButton("保存", onClick = ::save, enabled = canSave, compact = true)
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            SegmentedControl(
                options = listOf("todo" to "待办", "note" to "记录", "idea" to "灵感", "bug" to "Bug", "requirement" to "需求"),
                selected = kind,
                onSelect = { kind = it },
            )
            if (kind == "todo") {
                Spacer(Modifier.height(12.dp))
                DateChips(selected = Dates.parse(dateIso), onSelect = { dateIso = it?.toString() })
            }
            if (store.projects.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    store.projects.forEach { proj ->
                        KumepoChip(
                            label = proj.name,
                            icon = Icons.Outlined.Folder,
                            selected = chosenProjectId == proj.id,
                            onClick = { chosenProjectId = proj.id },
                        )
                    }
                    KumepoChip(
                        label = "不归类",
                        selected = chosenProjectId == null,
                        onClick = { chosenProjectId = null },
                    )
                }
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            if (text.isEmpty()) {
                Text(
                    when (kind) {
                        "todo" -> "要做什么？第一行作为标题，其余作为备注"
                        "bug" -> "描述现象、复现步骤和期望结果。可以附上截图。"
                        "idea" -> "随手写下想法，之后可以整理成任务"
                        "requirement" -> "描述需求背景、目标和验收标准"
                        else -> "写点什么…"
                    },
                    fontSize = 18.5.sp,
                    lineHeight = 27.sp,
                    color = c.inkTertiary,
                )
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(fontSize = 18.5.sp, lineHeight = 27.sp, color = c.inkPrimary),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxSize().focusRequester(focus),
            )
        }

        // Attachments
        if (imagePath != null || audioPath != null || error != null) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                imagePath?.let { path ->
                    AttachmentRow(
                        leading = { Thumbnail(path) },
                        title = "截图",
                        subtitle = imageInfo ?: "",
                        onRemove = { File(path).delete(); imagePath = null; imageInfo = null },
                    )
                }
                audioPath?.let { path ->
                    AttachmentRow(
                        leading = {
                            Box(Modifier.size(40.dp).clip(KumepoShapes.chip).background(c.accentSoft), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.GraphicEq, null, tint = c.accent, modifier = Modifier.size(20.dp))
                            }
                        },
                        title = "录音 ${formatDuration(audioSeconds * 1000L)}",
                        subtitle = when {
                            settings.asrMode == "api" && settings.isAsrApiConfigured -> "保存后通过已配置 API（${settings.asrApiProfile.defaultModel}）转写"
                            settings.asrMode == "api" -> "已选 API 转写，但尚未在设置中填写密钥与模型；原始音频会保留在本机"
                            LocalWhisperTranscriber().isReady(context) -> "保存后在本机离线转写"
                            else -> "原始音频已保存在本机；可在设置中安装端侧模型或切换 API 转写"
                        },
                        onRemove = { File(path).delete(); audioPath = null; audioSeconds = 0 },
                    )
                }
                error?.let { Text(it, fontSize = 13.sp, color = c.danger) }
            }
        }

        if (isRecording) {
            RecordingPanel(elapsed = elapsed, amplitude = amplitude, onStop = { stopRecording() })
        }

        HorizontalDivider(color = c.hairline)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
        ) {
            IconButton(onClick = ::toggleRecording) {
                Icon(
                    if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = if (isRecording) "停止录音" else "录音",
                    tint = if (isRecording) c.danger else c.inkSecondary,
                )
            }
            IconButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Outlined.Image, contentDescription = "添加截图", tint = c.inkSecondary)
            }
            IconButton(onClick = {
                clipboard.getText()?.text?.takeIf { it.isNotBlank() }?.let { clip ->
                    text = if (text.isBlank()) clip else text.trimEnd() + "\n" + clip
                }
            }) {
                Icon(Icons.Outlined.ContentPaste, contentDescription = "粘贴剪贴板", tint = c.inkSecondary)
            }
            Spacer(Modifier.weight(1f))
            Text("仅保存在本机，联网后同步", fontSize = 12.sp, color = c.inkTertiary, modifier = Modifier.padding(end = 8.dp))
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("正在录音") },
            text = { Text("要停止并保留这段录音，还是放弃？") },
            confirmButton = {
                TextButton(onClick = { confirmLeave = false; stopRecording(keep = true) }) { Text("停止并保留") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmLeave = false; stopRecording(keep = false); onClose() }) { Text("放弃", color = c.danger) }
                    TextButton(onClick = { confirmLeave = false }) { Text("继续录音") }
                }
            },
        )
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun RecordingPanel(elapsed: Long, amplitude: Float, onStop: () -> Unit) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(KumepoShapes.control)
            .background(c.dangerSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c.danger))
        Spacer(Modifier.width(10.dp))
        Text("录音中", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.danger)
        Spacer(Modifier.width(8.dp))
        Text(formatDuration(elapsed), fontSize = 14.sp, fontFamily = FontFamily.Monospace, color = c.danger)
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(c.danger.copy(alpha = 0.15f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(amplitude.coerceIn(0.02f, 1f))
                    .clip(CircleShape)
                    .background(c.danger),
            )
        }
        Spacer(Modifier.width(12.dp))
        KumepoButton("停止", onClick = onStop, variant = ButtonVariant.Secondary, compact = true, icon = Icons.Outlined.Stop)
    }
}

@Composable
private fun AttachmentRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onRemove: () -> Unit,
) {
    val c = LocalKumepoColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(KumepoShapes.control)
            .border(1.dp, c.hairline, KumepoShapes.control)
            .padding(8.dp),
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.inkPrimary)
            Text(subtitle, fontSize = 12.sp, color = c.inkTertiary)
        }
        IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, contentDescription = "移除", tint = c.inkTertiary, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
fun Thumbnail(path: String, size: Int = 40) {
    val c = LocalKumepoColors.current
    val bmp = remember(path) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
        }.getOrNull()
    }
    Box(Modifier.size(size.dp).clip(KumepoShapes.chip).background(c.surfaceMuted)) {
        if (bmp != null) Image(bmp, contentDescription = "截图预览", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}
