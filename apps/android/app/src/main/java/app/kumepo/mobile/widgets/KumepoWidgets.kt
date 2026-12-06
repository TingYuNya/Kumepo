package app.kumepo.mobile.widgets

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.kumepo.mobile.MainActivity
import app.kumepo.mobile.data.KumepoLocalDb

/**
 * Jetpack Glance Home Screen Widgets (SYS-01, Section 17.4)
 *
 * Displays cached local SQLite data cleanly; never holds long-lived WebSocket connections in widgets.
 * Launches explicit foreground Activity with visible recording indicators when voice capture is tapped.
 */

class QuickCaptureWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val voiceIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("kumepo://intent/capture_voice?source=widget&record=1"),
                context,
                MainActivity::class.java,
            )
            val textIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("kumepo://intent/capture_idea?source=widget"),
                context,
                MainActivity::class.java,
            )
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFFFBF7F2))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "kumepo.",
                    style = TextStyle(color = ColorProvider(Color(0xFF367452)), fontWeight = FontWeight.Bold, fontSize = 16.sp),
                )
                Spacer(GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "🎙 语音",
                        modifier = GlanceModifier
                            .background(Color(0xFFFCECE4))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable(actionStartActivity(voiceIntent)),
                        style = TextStyle(color = ColorProvider(Color(0xFFB45032)), fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "  ✏️ 速记",
                        modifier = GlanceModifier
                            .background(Color(0xFFE5F2E8))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable(actionStartActivity(textIntent)),
                        style = TextStyle(color = ColorProvider(Color(0xFF295C40)), fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

class TodayTodoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val tasks = KumepoLocalDb(context, app.kumepo.mobile.data.AppSettings(context).dbNamespace)
            .listActiveTasks()
            .filter { it.status != "done" }
            .sortedBy { it.allDayDate ?: "9999" }
            .take(4)
        provideContent {
            val openIntent = Intent(context, MainActivity::class.java)
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFFFBF7F2))
                    .padding(14.dp)
                    .clickable(actionStartActivity(openIntent)),
            ) {
                Text(
                    text = "Kumepo · 今日待办 (${tasks.size})",
                    style = TextStyle(color = ColorProvider(Color(0xFF2C2420)), fontWeight = FontWeight.Bold, fontSize = 15.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                if (tasks.isEmpty()) {
                    Text(
                        text = "暂无待办 · 点击快速记录",
                        style = TextStyle(color = ColorProvider(Color(0xFF665B54)), fontSize = 13.sp),
                    )
                } else {
                    tasks.forEach { t ->
                        Text(
                            text = "${if (t.status == "done") "✓" else "○"} ${t.title}",
                            style = TextStyle(color = ColorProvider(Color(0xFF2C2420)), fontSize = 13.sp),
                            modifier = GlanceModifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

class AgentMonitorWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("kumepo_instance", Context.MODE_PRIVATE)
        val cachedSummary = prefs.getString("cached_agent_summary", "未连接 Runner · 本地待机") ?: ""
        provideContent {
            val openIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("kumepo://intent/query_agent?source=widget"),
                context,
                MainActivity::class.java,
            )
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF171412))
                    .padding(14.dp)
                    .clickable(actionStartActivity(openIntent)),
            ) {
                Text(
                    text = "Kumepo Hub · Agent 状态",
                    style = TextStyle(color = ColorProvider(Color(0xFF7CC498)), fontWeight = FontWeight.Bold, fontSize = 14.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = cachedSummary,
                    style = TextStyle(color = ColorProvider(Color(0xFFF5EFEA)), fontSize = 13.sp),
                )
            }
        }
    }
}

class QuickCaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureWidget()
}

class TodayTodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayTodoWidget()
}

class AgentMonitorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AgentMonitorWidget()
}
