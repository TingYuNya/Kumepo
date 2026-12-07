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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.kumepo.mobile.asr.KumepoAsrDispatcher
import app.kumepo.mobile.asr.OsOnDeviceCapabilityChecker
import app.kumepo.mobile.asr.PcmWavRecorder
import app.kumepo.mobile.asr.SystemSpeechRecognizerController
import app.kumepo.mobile.data.AppSettings
import app.kumepo.mobile.data.DeviceAiClient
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

private fun normalizeCaptureKind(raw: String?): String = when (raw) {
    "todo", "requirement", "bug", "idea" -> raw
    "note" -> "idea"
    else -> "todo"
}

/**
 * Quick capture screen with crystal-clear 4-way classification (`待办 / 需求 / Bug / 灵感`)
 * and automatic speech transcription (API Whisper / Local Whisper / Android native SpeechRecognizer).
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

    val hasFileAsr = remember(settings.asrMode, settings.asrApiProfile, settings.localAiProfile) {
        KumepoAsrDispatcher.hasFileTranscriber(context, settings)
    }
    val hasSystemSpeech = remember {
        OsOnDeviceCapabilityChecker().isAnySystemRecognitionAvailable(context)
    }
    val systemRecognizer = remember { SystemSpeechRecognizerController(context) }

    var text by rememberSaveable { mutableStateOf(initialText ?: draftPrefs.getString("text", "") ?: "") }
    var kind by rememberSaveable {
        mutableStateOf(
            normalizeCaptureKind(initialKind ?: draftPrefs.getString("kind", "todo")),
        )
    }
    var dateIso by rememberSaveable { mutableStateOf<String?>(null) }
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

    // Automatic transcription & live dictation state
    var isDictating by remember { mutableStateOf(false) }
    var partialDictation by remember { mutableStateOf("") }
    var isTranscribingAudio by remember { mutableStateOf(false) }
    var transcribedAudioPath by remember { mutableStateOf<String?>(null) }
    var transcribeStatusText by remember { mutableStateOf<String?>(null) }
    var pendingMicAction by remember { mutableStateOf("record") }

    val isRecording = recordingJob != null

    LaunchedEffect(text, kind) {
        draftPrefs.edit().putString("text", text).putString("kind", kind).apply()
    }
    LaunchedEffect(isRecording, isDictating) {
        while (isRecording || isDictating) {
            elapsed = System.currentTimeMillis() - startedAt
            delay(200)
        }
    }

    fun transcribeWavFileNow(wavPath: String) {
        if (!KumepoAsrDispatcher.hasFileTranscriber(context, settings)) return
        isTranscribingAudio = true
        transcribeStatusText = "正在自动语音转写…"
        error = null
        scope.launch {
            runCatching { KumepoAsrDispatcher.transcribeWav(context, settings, File(wavPath)) }
                .onSuccess { res ->
                    transcribedAudioPath = wavPath
                    if (res.text.isNotBlank()) {
                        text = if (text.isBlank()) res.text else text.trimEnd() + "\n" + res.text
                        transcribeStatusText = "已完成自动转写（${res.elapsedMs} ms）"
                    } else {
                        transcribeStatusText = "转写完成，但未识别到有效语音"
                    }
                }
                .onFailure { err ->
                    transcribeStatusText = null
                    error = "自动转写失败：${err.message ?: "请检查 API 配置"}"
                }
            isTranscribingAudio = false
        }
    }

    fun startRecording() {
        systemRecognizer.stop()
        isDictating = false
        partialDictation = ""
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val f = File(dir, "rec_${System.currentTimeMillis()}.wav")
        recordingFile = f
        startedAt = System.currentTimeMillis()
        elapsed = 0
        error = null
        transcribeStatusText = null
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
                transcribedAudioPath = null
                audioSeconds = ((f.length() - 44) / (PcmWavRecorder.SAMPLE_RATE_HZ * 2)).toInt().coerceAtLeast(1)
                // Automatically transcribe right away when API or native Whisper is ready!
                if (KumepoAsrDispatcher.hasFileTranscriber(context, settings)) {
                    transcribeWavFileNow(f.absolutePath)
                }
            } else {
                f?.delete()
            }
        }
    }

    fun startSystemDictation() {
        if (isRecording) stopRecording(keep = true)
        startedAt = System.currentTimeMillis()
        elapsed = 0
        error = null
        partialDictation = ""
        val ok = systemRecognizer.start(
            onPartial = { p -> partialDictation = p },
            onFinal = { finalText ->
                partialDictation = ""
                if (finalText.isNotBlank()) {
                    text = if (text.isBlank()) finalText else text.trimEnd() + "\n" + finalText
                    transcribeStatusText = if (systemRecognizer.isOnDevice) "已完成端侧离线语音识别" else "已完成系统语音识别"
                }
            },
            onAmplitude = { amp -> amplitude = amp },
            onError = { msg -> error = msg },
            onEnded = {
                isDictating = false
                amplitude = 0f
                partialDictation = ""
            },
        )
        isDictating = ok
    }

    fun stopSystemDictation() {
        systemRecognizer.stop()
        if (partialDictation.isNotBlank()) {
            text = if (text.isBlank()) partialDictation else text.trimEnd() + "\n" + partialDictation
        }
        partialDictation = ""
        isDictating = false
        amplitude = 0f
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (pendingMicAction == "dictate") startSystemDictation() else startRecording()
        } else {
            error = "需要麦克风权限才能录音或语音听写，可在系统设置中开启。"
        }
    }

    fun requestMic(mode: String) {
        pendingMicAction = mode
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (mode == "dictate") startSystemDictation() else startRecording()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun toggleRecording() {
        if (isRecording) {
            stopRecording()
            return
        }
        if (isDictating) {
            stopSystemDictation()
            return
        }
        // Smart default: if API/Whisper file ASR is ready, record WAV + auto-transcribe;
        // otherwise if system live speech recognition is available, start live dictation directly!
        if (hasFileAsr || !hasSystemSpeech) {
            requestMic("record")
        } else {
            requestMic("dictate")
        }
    }

    LaunchedEffect(autoRecord) {
        if (autoRecord && !isRecording && !isDictating && audioPath == null) {
            toggleRecording()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            recordingJob?.cancel()
            systemRecognizer.stop()
        }
    }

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
                if (kind == "idea") kind = "bug"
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

    val isTaskKind = kind in setOf("todo", "requirement", "bug")
    val canSave = !isRecording && !isDictating && (text.isNotBlank() || audioPath != null || imagePath != null)

    fun save() {
        val trimmed = text.trim()
        val date: LocalDate? = Dates.parse(dateIso)
        val projName = store.projects.firstOrNull { it.id == chosenProjectId }?.name

        val message: String
        if (isTaskKind && (trimmed.isNotEmpty() || audioPath == null)) {
            val titleFallback = when (kind) {
                "bug" -> "截图 Bug 记录"
                "requirement" -> "新需求"
                else -> "新待办"
            }
            val firstLine = trimmed.lineSequence().firstOrNull()?.take(120)?.ifBlank { null } ?: titleFallback
            val bodyRest = buildString {
                val rest = trimmed.removePrefix(firstLine).trim()
                if (rest.isNotBlank()) append(rest)
                if (imagePath != null) {
                    if (isNotEmpty()) append("\n")
                    append("[已附截图] ${imageInfo.orEmpty()}")
                }
            }
            val initialPriority = if (kind == "bug") "high" else "none"
            val createdTask = store.addTask(
                title = firstLine,
                date = date,
                priority = initialPriority,
                description = bodyRest,
                projectId = chosenProjectId,
                category = kind,
            )

            // When local AI API is configured and user created a plain todo, let the lightweight summary model
            // auto-refine category (todo/requirement/bug) & urgency priority in the background!
            if (settings.isLocalAiConfigured && kind == "todo" && trimmed.length >= 4) {
                appScope.launch {
                    runCatching { DeviceAiClient.classifyTaskRouted(settings, createdTask.title, createdTask.description) }
                        .onSuccess { cls ->
                            val latest = store.tasks.firstOrNull { it.id == createdTask.id } ?: return@onSuccess
                            if (latest.category != cls.category || (latest.priority == "none" && cls.priority != "none")) {
                                store.updateTask(
                                    latest.copy(
                                        category = cls.category,
                                        priority = if (latest.priority == "none") cls.priority else latest.priority,
                                    ),
                                )
                            }
                        }
                }
            }

            val kindLabel = when (kind) {
                "requirement" -> "需求"
                "bug" -> "Bug"
                else -> "待办"
            }
            message = if (projName != null) "已添加${kindLabel}到「$projName」" else "已添加${kindLabel}"
        } else {
            val wav = audioPath
            val needsBgAsr = wav != null && transcribedAudioPath != wav && KumepoAsrDispatcher.hasFileTranscriber(context, settings)
            val item = LocalCaptureItem(
                sourceType = when {
                    wav != null -> "voice"
                    imagePath != null -> "image"
                    else -> "text"
                },
                intentKind = kind,
                originalText = trimmed,
                machineTranscript = if (wav != null && transcribedAudioPath == wav && trimmed.isNotBlank()) trimmed else null,
                audioFilePath = wav,
                attachmentPath = imagePath,
                asrStatus = when {
                    wav == null -> null
                    transcribedAudioPath == wav -> "transcribed"
                    needsBgAsr -> "transcribing"
                    else -> "saved"
                },
                projectId = chosenProjectId,
            )
            store.saveItem(item)
            if (wav != null && needsBgAsr) {
                appScope.launch {
                    val updated = runCatching { KumepoAsrDispatcher.transcribeWav(context, settings, File(wav)) }
                        .fold(
                            onSuccess = { r -> item.copy(machineTranscript = r.text, asrStatus = "transcribed") },
                            onFailure = { err ->
                                val reason = (err.message ?: "转写失败").take(60)
                                item.copy(asrStatus = "failed:$reason")
                            },
                        )
                    store.saveItem(updated)
                }
            }
            message = if (wav != null && needsBgAsr) "已保存语音灵感，正在后台自动转写…" else "已保存灵感卡片"
        }

        draftPrefs.edit().clear().apply()
        onSaved(message)
    }

    BackHandler(enabled = isRecording || isDictating) {
        if (isDictating) stopSystemDictation() else confirmLeave = true
    }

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
            IconButton(onClick = {
                when {
                    isRecording -> confirmLeave = true
                    isDictating -> { stopSystemDictation(); onClose() }
                    else -> onClose()
                }
            }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回（草稿会保留）", tint = c.inkPrimary)
            }
            Text("新记录", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            Spacer(Modifier.weight(1f))
            KumepoButton("保存", onClick = ::save, enabled = canSave, compact = true)
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            SegmentedControl(
                options = listOf("todo" to "待办", "requirement" to "需求", "bug" to "Bug", "idea" to "灵感"),
                selected = kind,
                onSelect = { kind = it },
            )
            if (isTaskKind) {
                Spacer(Modifier.height(10.dp))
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
            if (settings.isLocalAiConfigured && kind == "todo") {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = c.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "已接入 AI 分流：保存后自动研判待办/需求/Bug 与紧急优先级",
                        fontSize = 11.5.sp,
                        color = c.inkTertiary,
                    )
                }
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            if (text.isEmpty() && partialDictation.isEmpty()) {
                Text(
                    when (kind) {
                        "todo" -> "要做什么？第一行作为标题，其余作为执行思路…"
                        "bug" -> "描述 Bug 现象、复现步骤和期望结果（保存为高优项目卡）"
                        "requirement" -> "描述需求目标与细节（直接进入项目列表，不再归为灵感）"
                        else -> "随手记录灵感、语音或想法（将置顶显示，方便速理）"
                    },
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    color = c.inkTertiary,
                )
            }
            Column(Modifier.fillMaxSize()) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, color = c.inkPrimary),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focus),
                )
                if (partialDictation.isNotBlank()) {
                    Text(
                        text = "正在识别：$partialDictation",
                        fontSize = 14.sp,
                        color = c.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KumepoShapes.chip)
                            .background(c.accentSoft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Attachments & live ASR status
        if (imagePath != null || audioPath != null || transcribeStatusText != null || error != null) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                if (isTranscribingAudio) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = c.accent, modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Outlined.GraphicEq, null, tint = c.accent, modifier = Modifier.size(20.dp))
                                }
                            }
                        },
                        title = "录音 ${formatDuration(audioSeconds * 1000L)}",
                        subtitle = transcribeStatusText ?: KumepoAsrDispatcher.activeRouteHint(context, settings),
                        actionLabel = if (!isTranscribingAudio && hasFileAsr) "重新转写" else null,
                        onAction = { transcribeWavFileNow(path) },
                        onRemove = {
                            File(path).delete()
                            audioPath = null
                            transcribedAudioPath = null
                            transcribeStatusText = null
                            audioSeconds = 0
                        },
                    )
                }
                if (audioPath == null && transcribeStatusText != null) {
                    Text(transcribeStatusText!!, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = c.success)
                }
                error?.let { Text(it, fontSize = 13.sp, color = c.danger) }
            }
        }

        if (isRecording) {
            RecordingPanel(label = "录音中", elapsed = elapsed, amplitude = amplitude, onStop = { stopRecording() })
        } else if (isDictating) {
            RecordingPanel(
                label = if (systemRecognizer.isOnDevice) "离线听写中" else "语音听写中",
                elapsed = elapsed,
                amplitude = amplitude,
                onStop = { stopSystemDictation() },
            )
        }

        HorizontalDivider(color = c.hairline)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
        ) {
            IconButton(onClick = { if (isRecording) stopRecording() else requestMic("record") }) {
                Icon(
                    if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = if (isRecording) "停止录音" else "录音并自动转写",
                    tint = if (isRecording) c.danger else c.inkSecondary,
                )
            }
            if (hasSystemSpeech) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isDictating) c.dangerSoft else c.surfaceMuted)
                        .clickable(role = Role.Button) {
                            if (isDictating) stopSystemDictation() else requestMic("dictate")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        if (isDictating) Icons.Outlined.Stop else Icons.Outlined.RecordVoiceOver,
                        contentDescription = "系统语音听写",
                        tint = if (isDictating) c.danger else c.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isDictating) "停止听写" else "语音听写",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDictating) c.danger else c.accent,
                    )
                }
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
            Text("本机优先", fontSize = 12.sp, color = c.inkTertiary, modifier = Modifier.padding(end = 8.dp))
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
private fun RecordingPanel(label: String, elapsed: Long, amplitude: Float, onStop: () -> Unit) {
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
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.danger)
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
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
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
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = c.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.accentSoft)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
            Spacer(Modifier.width(4.dp))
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
