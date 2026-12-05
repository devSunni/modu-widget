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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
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
import com.modu.widget.plugin.PluginMetricItem
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.ui.MainActivity

class ModuWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = PluginRegistry.loadAllCached(context)
        val settingsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        provideContent {
            val cardState = states.firstOrNull() ?: PluginCardState(
                pluginId = "empty",
                headerTitle = "Modu Widget",
                items = listOf(
                    PluginMetricItem(
                        label = "활성 플러그인 없음",
                        value = "OFF",
                        subText = "앱에서 플러그인을 활성화하세요",
                        badgeText = "대기"
                    )
                )
            )
            ModuWidgetShell(state = cardState, settingsIntent = settingsIntent)
        }
    }
}

@Composable
private fun ModuWidgetShell(state: PluginCardState, settingsIntent: Intent) {
    val surfaceBg = ColorProvider(day = Color(0xFFFDFDFE), night = Color(0xFF12161F))
    val subCardBg = ColorProvider(day = Color(0xFFF1F5F9), night = Color(0xFF1C2230))
    val primaryText = ColorProvider(day = Color(0xFF0F172A), night = Color(0xFFF8FAFC))
    val mutedText = ColorProvider(day = Color(0xFF64748B), night = Color(0xFF94A3B8))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(surfaceBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // 상단 헤더: 타이틀 + 갱신시각 + 설정/새로고침 버튼
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = state.headerTitle,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val metaText = state.errorMessage ?: state.updatedAtText
            if (metaText.isNotBlank()) {
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = metaText,
                    style = TextStyle(color = mutedText, fontSize = 11.sp)
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(subCardBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(settingsIntent))
            ) {
                Text(
                    text = "⚙",
                    style = TextStyle(color = mutedText, fontSize = 12.sp)
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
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

        Spacer(modifier = GlanceModifier.height(10.dp))

        // 양방향(또는 다중 항목) 동일 크기 카드
        state.items.forEachIndexed { index, item ->
            if (index > 0) {
                Spacer(modifier = GlanceModifier.height(10.dp))
            }
            MetricCard(
                item = item,
                fallbackIntent = settingsIntent,
                cardBg = subCardBg,
                primaryText = primaryText,
                mutedText = mutedText,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            )
        }
    }
}

@Composable
private fun MetricCard(
    item: PluginMetricItem,
    fallbackIntent: Intent,
    cardBg: ColorProvider,
    primaryText: ColorProvider,
    mutedText: ColorProvider,
    modifier: GlanceModifier
) {
    val badgeColors: Pair<ColorProvider, ColorProvider> = when (item.trafficLevel) {
        TrafficLevel.SMOOTH -> Pair(
            ColorProvider(Color(0xFFDCFCE7), Color(0xFF14532D)),
            ColorProvider(Color(0xFF15803D), Color(0xFF86EFAC))
        )
        TrafficLevel.MODERATE -> Pair(
            ColorProvider(Color(0xFFFEF3C7), Color(0xFF78350F)),
            ColorProvider(Color(0xFFB45309), Color(0xFFFDE68A))
        )
        TrafficLevel.HEAVY -> Pair(
            ColorProvider(Color(0xFFFEE2E2), Color(0xFF7F1D1D)),
            ColorProvider(Color(0xFFB91C1C), Color(0xFFFCA5A5))
        )
        TrafficLevel.UNKNOWN -> Pair(cardBg, mutedText)
    }
    val badgeBg = badgeColors.first
    val badgeFg = badgeColors.second

    val targetIntent = item.clickIntent ?: fallbackIntent

    Column(
        modifier = modifier
            .cornerRadius(18.dp)
            .background(cardBg)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clickable(actionStartActivity(targetIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = item.label,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.badgeText,
                    style = TextStyle(
                        color = badgeFg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (!item.actionHint.isNullOrBlank()) {
                Text(
                    text = item.actionHint,
                    style = TextStyle(color = mutedText, fontSize = 11.sp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.Bottom
        ) {
            Text(
                text = item.value,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            Text(
                text = item.subText,
                modifier = GlanceModifier.padding(bottom = 3.dp),
                style = TextStyle(color = mutedText, fontSize = 12.sp)
            )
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
