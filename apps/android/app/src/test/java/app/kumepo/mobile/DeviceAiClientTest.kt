package app.kumepo.mobile

import app.kumepo.mobile.data.AiTaskWorkload
import app.kumepo.mobile.data.ApiModelRouter
import app.kumepo.mobile.data.DeviceAiClient
import app.kumepo.mobile.data.DeviceApiProfile
import app.kumepo.mobile.data.LocalCaptureItem
import app.kumepo.mobile.data.LocalTask
import app.kumepo.mobile.data.TodoExporter
import app.kumepo.mobile.ui.CompletedTaskCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class DeviceAiClientTest {
    @Test
    fun rejectsUnsafeAndSsrfUrls() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("http://api.openai.com/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://user:pass@api.openai.com/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://localhost/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://127.0.0.1/v1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://169.254.169.254/latest")
        }
        assertThrows(IllegalArgumentException::class.java) {
            DeviceAiClient.validateBaseUrl("https://192.168.1.5/v1")
        }
    }

    @Test
    fun acceptsValidHttpsApiEndpoint() {
        val cleaned = DeviceAiClient.validateBaseUrl("  https://api.openai.com/v1/  ")
        assertEquals("https://api.openai.com/v1", cleaned)
    }

    @Test
    fun smartModelRouterDispatchesVoiceSummaryAndDeepReview() {
        val unified = DeviceApiProfile(
            name = "Gateway",
            baseUrl = "https://api.example.com/v1",
            models = listOf("gpt-5.6-sol", "gpt-4o-mini", "FunAudioLLM/SenseVoiceSmall"),
            defaultModel = "gpt-5.6-sol",
            asrModel = "FunAudioLLM/SenseVoiceSmall",
            summaryModel = "gpt-4o-mini",
            smartRouting = true,
            hasApiKey = true,
        )
        val emptyAsr = DeviceApiProfile()

        val voiceRoute = ApiModelRouter.resolve(AiTaskWorkload.VOICE_ASR, unified, "sk-main", emptyAsr, null)
        assertNotNull(voiceRoute)
        assertEquals("FunAudioLLM/SenseVoiceSmall", voiceRoute?.model)

        val summaryRoute = ApiModelRouter.resolve(AiTaskWorkload.DAILY_SUMMARY, unified, "sk-main", emptyAsr, null)
        assertNotNull(summaryRoute)
        assertEquals("gpt-4o-mini", summaryRoute?.model)
        assertEquals("gpt-5.6-sol", summaryRoute?.fallbackModel)

        val deepRoute = ApiModelRouter.resolve(AiTaskWorkload.DEEP_REVIEW, unified, "sk-main", emptyAsr, null)
        assertNotNull(deepRoute)
        assertEquals("gpt-5.6-sol", deepRoute?.model)
        assertEquals("gpt-4o-mini", deepRoute?.fallbackModel)

        // Dedicated ASR profile overrides unified gateway for voice transcription
        val dedicatedAsr = DeviceApiProfile(
            name = "Dedicated Whisper",
            baseUrl = "https://asr.example.com/v1",
            defaultModel = "whisper-1",
            asrModel = "whisper-1",
            hasApiKey = true,
        )
        val dedicatedVoice = ApiModelRouter.resolve(AiTaskWorkload.VOICE_ASR, unified, "sk-main", dedicatedAsr, "sk-asr")
        assertEquals("https://asr.example.com/v1", dedicatedVoice?.baseUrl)
        assertEquals("whisper-1", dedicatedVoice?.model)

        // Turning off smart routing routes summary straight to defaultModel
        val noSmart = unified.copy(smartRouting = false)
        val fixedSummary = ApiModelRouter.resolve(AiTaskWorkload.DAILY_SUMMARY, noSmart, "sk-main", emptyAsr, null)
        assertEquals("gpt-5.6-sol", fixedSummary?.model)
        assertNull(ApiModelRouter.resolve(AiTaskWorkload.VOICE_ASR, noSmart.copy(asrModel = ""), "sk-main", emptyAsr, null))
    }

    @Test
    fun completedTaskCleanerHonorsRetentionWindows() {
        val now = Instant.parse("2026-12-07T10:00:00Z")
        val doneOld = LocalTask(
            id = "tsk_old",
            title = "旧已完成",
            status = "done",
            completedAt = now.minus(8, ChronoUnit.DAYS).toString(),
        )
        val doneRecent = LocalTask(
            id = "tsk_recent",
            title = "刚完成",
            status = "done",
            completedAt = now.minus(2, ChronoUnit.DAYS).toString(),
        )
        val openOld = LocalTask(
            id = "tsk_open",
            title = "未完成",
            status = "open",
            updatedAt = now.minus(30, ChronoUnit.DAYS).toString(),
        )
        val all = listOf(doneOld, doneRecent, openOld)

        assertTrue(CompletedTaskCleaner.findExpired(all, 0, now).isEmpty())
        assertEquals(listOf("tsk_old", "tsk_recent"), CompletedTaskCleaner.findExpired(all, 1, now).map { it.id })
        assertEquals(listOf("tsk_old"), CompletedTaskCleaner.findExpired(all, 7, now).map { it.id })
        assertTrue(CompletedTaskCleaner.findExpired(all, 30, now).isEmpty())
    }

    @Test
    fun todoExporterGeneratesUtf8BomCsvWithProperEscaping() {
        val tasks = listOf(
            LocalTask(
                id = "tsk_1",
                title = "修复 \"测速\" 按钮, 补充反馈",
                description = "第一行\n第二行",
                status = "open",
                category = "bug",
                priority = "high",
                allDayDate = "2026-12-08",
                updatedAt = "2026-12-07T10:00:00Z",
            ),
            LocalTask(
                id = "tsk_2",
                title = "支持导出表格",
                status = "done",
                category = "requirement",
                priority = "medium",
                updatedAt = "2026-12-07T10:05:00Z",
            ),
        )
        val items = listOf(
            LocalCaptureItem(
                id = "itm_1",
                sourceType = "voice",
                originalText = "折叠屏导航放右侧",
                createdAt = "2026-12-07T09:00:00Z",
            ),
        )

        val csv = TodoExporter.buildCsv("Kumepo 迭代", tasks, items)
        assertTrue(csv.startsWith("\uFEFF项目,类型,状态,优先级,标题,执行思路,日期,更新时间"))
        assertTrue(csv.contains("Kumepo 迭代,Bug,待办,高,\"修复 \"\"测速\"\" 按钮, 补充反馈\",\"第一行\n第二行\",2026-12-08"))
        assertTrue(csv.contains("Kumepo 迭代,需求,已完成,中,支持导出表格"))
        assertTrue(csv.contains("Kumepo 迭代,灵感,置顶灵感,常规,折叠屏导航放右侧"))
    }

    @Test
    fun parsesProjectReviewClassificationsAndSuggestions() {
        val raw = """
            ```json
            {
              "suggested_tasks": [
                {"title": "补齐导出测试", "rationale": "验证 CSV 转义", "priority": "high", "category": "requirement"}
              ],
              "task_classifications": [
                {"id": "tsk_valid", "category": "bug", "priority": "urgent"},
                {"id": "tsk_unknown", "category": "bug", "priority": "high"}
              ],
              "obsolete_item_ids": ["itm_1", "itm_fake"]
            }
            ```
        """.trimIndent()
        val parsed = DeviceAiClient.parseProjectReviewJson(
            rawContent = raw,
            validTaskIds = setOf("tsk_valid"),
            validInspIds = setOf("itm_1"),
        )
        assertEquals(1, parsed.suggestedTasks.size)
        assertEquals("requirement", parsed.suggestedTasks[0].category)
        assertEquals(1, parsed.taskClassifications.size)
        assertEquals("bug", parsed.taskClassifications[0].category)
        assertEquals("urgent", parsed.taskClassifications[0].priority)
        assertEquals(listOf("itm_1"), parsed.obsoleteItemIds)
    }
}
