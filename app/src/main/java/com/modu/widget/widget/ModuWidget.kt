package com.modu.widget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.modu.widget.plugin.PluginCardState
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.ui.MainActivity

class ModuWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = PluginRegistry.loadAllCached(context)
        provideContent {
            val cardState = states.firstOrNull() ?: PluginCardState(
                pluginId = "empty",
                headerLabel = "Modu Widget",
                primaryValue = "플러그인 없음",
                primarySubText = "앱에서 플러그인을 활성화하세요",
                badgeText = "OFF"
            )
            ModuWidgetCard(state = cardState)
        }
    }
}

@Composable
private fun ModuWidgetCard(state: PluginCardState) {
    val surfaceBg = ColorProvider(
        day = Color(0xFFFDFDFE),
        night = Color(0xFF14171F)
    )
    val subCardBg = ColorProvider(
        day = Color(0xFFF1F5F9),
        night = Color(0xFF1E2330)
    )
    val primaryText = ColorProvider(
        day = Color(0xFF0F172A),
        night = Color(0xFFF8FAFC)
    )
    val mutedText = ColorProvider(
        day = Color(0xFF64748B),
        night = Color(0xFF94A3B8)
    )
    val (badgeBg, badgeFg) = when (state.trafficLevel) {
        TrafficLevel.SMOOTH -> ColorProvider(Color(0xFFDCFCE7), Color(0xFF14532D)) to
            ColorProvider(Color(0xFF15803D), Color(0xFF86EFAC))
        TrafficLevel.MODERATE -> ColorProvider(Color(0xFFFEF3C7), Color(0xFF78350F)) to
            ColorProvider(Color(0xFFB45309), Color(0xFFFDE68A))
        TrafficLevel.HEAVY -> ColorProvider(Color(0xFFFEE2E2), Color(0xFF7F1D1D)) to
            ColorProvider(Color(0xFFB91C1C), Color(0xFFFCA5A5))
        TrafficLevel.UNKNOWN -> subCardBg to mutedText
    }

    val openSettingsAction = actionStartActivity<MainActivity>()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(surfaceBg)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .clickable(openSettingsAction),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // 상단 헤더: 방향 라벨 + 혼잡도 배지 + 새로고침 버튼
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = state.headerLabel,
                style = TextStyle(
                    color = mutedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = state.badgeText,
                    style = TextStyle(
                        color = badgeFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .cornerRadius(12.dp)
                    .background(subCardBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<RefreshActionCallback>())
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // 메인 소요시간 타이포그래피
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.Bottom
        ) {
            Text(
                text = state.primaryValue,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.padding(bottom = 4.dp)) {
                Text(
                    text = state.primarySubText,
                    style = TextStyle(
                        color = mutedText,
                        fontSize = 12.sp
                    )
                )
                if (state.updatedAtText.isNotBlank()) {
                    Text(
                        text = state.errorMessage ?: state.updatedAtText,
                        style = TextStyle(
                            color = mutedText,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }

        // 하단 반대 방향 미니 카드
        if (state.secondaryLabel != null && state.secondaryValue != null) {
            Spacer(modifier = GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(14.dp)
                    .background(subCardBg)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Text(
                    text = state.secondaryLabel,
                    style = TextStyle(
                        color = mutedText,
                        fontSize = 12.sp
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = state.secondaryValue,
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

class RefreshActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        PluginRegistry.refreshAll(context)
        ModuWidget().update(context, glanceId)
    }
}
