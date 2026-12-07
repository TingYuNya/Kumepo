package app.kumepo.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kumepo.mobile.ui.mascot.PepoMascot
import app.kumepo.mobile.ui.mascot.PepoState
import app.kumepo.mobile.ui.theme.ButtonVariant
import app.kumepo.mobile.ui.theme.KumepoButton
import app.kumepo.mobile.ui.theme.KumepoShapes
import app.kumepo.mobile.ui.theme.LocalKumepoColors

/**
 * First-launch onboarding chooser letting the user pick Project-First (recommended)
 * or Time-First planning mode, with visual mini-previews and instant Settings switchability.
 */
@Composable
fun PlanOnboardingOverlay(
    initialMode: String = "project",
    onConfirm: (selectedMode: String) -> Unit,
) {
    val c = LocalKumepoColors.current
    var selected by rememberSaveable { mutableStateOf(initialMode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))

        PepoMascot(state = PepoState.IDLE, size = 92.dp)

        Spacer(Modifier.height(14.dp))

        Text(
            text = "你想怎么推进计划？",
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            color = c.inkPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "随时可在「我的 → 设置」里一键切换",
            fontSize = 14.sp,
            color = c.inkSecondary,
        )

        Spacer(Modifier.height(22.dp))

        ModeChoiceCard(
            title = "按项目推进",
            badge = "推荐",
            subtitle = "顶部横滑切换 Project，配项目 DDL 倒计时与进度条；卡片用颜色与虚实区分正式待办、灵感与 AI 建议。",
            selected = selected == "project",
            onClick = { selected = "project" },
            preview = {
                ProjectModeMiniPreview()
            },
        )

        Spacer(Modifier.height(14.dp))

        ModeChoiceCard(
            title = "按时间推进",
            badge = null,
            subtitle = "按今天与近期日程组织卡片流，同样用颜色与虚实直观呈现轻重缓急、灵感与已完成状态。",
            selected = selected == "time",
            onClick = { selected = "time" },
            preview = {
                TimeModeMiniPreview()
            },
        )

        Spacer(Modifier.height(26.dp))

        KumepoButton(
            text = "开始使用",
            variant = ButtonVariant.Primary,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onConfirm(selected) },
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ModeChoiceCard(
    title: String,
    badge: String?,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val c = LocalKumepoColors.current
    val bg = if (selected) {
        if (c.isDark) Color(0xFF31221B) else Color(0xFFFFF5EE)
    } else {
        c.surface
    }
    val borderColor = if (selected) c.accent else c.hairline

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KumepoShapes.card)
            .background(bg)
            .border(if (selected) 2.dp else 1.5.dp, borderColor, KumepoShapes.card)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = c.inkPrimary)
            if (badge != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    badge,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) c.accent else Color.Transparent)
                    .border(1.8.dp, if (selected) c.accent else c.hairlineStrong, CircleShape),
            ) {
                if (selected) {
                    Icon(Icons.Filled.Check, null, tint = c.onAccent, modifier = Modifier.size(14.dp))
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(subtitle, fontSize = 13.sp, lineHeight = 19.sp, color = c.inkSecondary)

        Spacer(Modifier.height(12.dp))
        preview()
    }
}

@Composable
private fun ProjectModeMiniPreview() {
    val c = LocalKumepoColors.current
    val honeyBg = if (c.isDark) Color(0xFF332B16) else Color(0xFFFFF9E4)
    val honeyBorder = if (c.isDark) Color(0xFFC29238) else Color(0xFFD9A33A)
    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(KumepoShapes.chip)
            .background(c.canvas)
            .border(1.dp, c.hairline, KumepoShapes.chip)
            .padding(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text("Kumepo", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.accent)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.surface)
                    .border(1.dp, c.hairline, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text("周五发布", fontSize = 11.sp, color = c.inkSecondary)
            }
        }
        // Mini DDL bar
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "DDL 剩 3 天",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = c.onAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFE46442))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.surfaceMuted),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(0.62f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFE46442)),
                )
            }
        }
        // Solid task + dashed honey inspiration preview
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface)
                    .border(1.2.dp, c.hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text("实心 · 正式待办", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(honeyBg)
                    .statusCardBorder(honeyBorder, 1.2.dp, 10.dp, dashed = true)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text("虚线 · 灵感卡片", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
        }
    }
}

@Composable
private fun TimeModeMiniPreview() {
    val c = LocalKumepoColors.current
    val urgentBg = if (c.isDark) Color(0xFF3A1E1D) else Color(0xFFFFF1EE)
    val urgentBorder = if (c.isDark) Color(0xFFFF8370) else Color(0xFFE0644E)
    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(KumepoShapes.chip)
            .background(c.canvas)
            .border(1.dp, c.hairline, KumepoShapes.chip)
            .padding(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text("今天", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.accent)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.surface)
                    .border(1.dp, c.hairline, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text("全部日程", fontSize = 11.sp, color = c.inkSecondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(urgentBg)
                    .border(1.2.dp, urgentBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text("珊瑚 · 紧急待办", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.inkPrimary)
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceMuted.copy(alpha = 0.6f))
                    .border(1.dp, c.hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text("虚化 · 已完成", fontSize = 11.sp, color = c.inkTertiary)
            }
        }
    }
}
