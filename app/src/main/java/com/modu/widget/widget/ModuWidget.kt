package com.modu.widget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.modu.widget.plugin.PluginCardState
import com.modu.widget.plugin.PluginMetricItem
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.ui.MainActivity
import com.modu.widget.ui.theme.ModuColors

private val CommuteRefreshTickKey = longPreferencesKey("commute_refresh_tick")

class ModuWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settingsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_INITIAL_TAB, MainActivity.TAB_COMMUTE)
        }
        provideContent {
            val prefs = currentState<Preferences>()
            val refreshTick = prefs[CommuteRefreshTickKey] ?: 0L
            val states = PluginRegistry.loadAllCached(context)
            val cardState = states.firstOrNull() ?: PluginCardState(
                pluginId = "empty",
                headerTitle = "출퇴근",
                items = listOf(
                    PluginMetricItem(
                        label = "출퇴근 위젯 꺼짐",
                        value = "OFF",
                        subText = "앱에서 출퇴근 플러그인을 켜주세요",
                        badgeText = "대기"
                    )
                )
            )
            ModuWidgetShell(
                state = cardState,
                settingsIntent = settingsIntent,
                refreshTick = refreshTick
            )
        }
    }

    companion object {
        suspend fun syncAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(ModuWidget::class.java)
            val now = System.currentTimeMillis()
            val widget = ModuWidget()
            ids.forEach { glanceId ->
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[CommuteRefreshTickKey] = now
                    }
                }
                widget.update(context, glanceId)
            }
        }
    }
}

@Composable
private fun ModuWidgetShell(
    state: PluginCardState,
    settingsIntent: Intent,
    @Suppress("UNUSED_PARAMETER") refreshTick: Long
) {
    val surfaceBg = ColorProvider(ModuColors.SurfaceCardLight, ModuColors.SurfaceCardDark)
    val subtleBg = ColorProvider(ModuColors.SurfaceSubtleLight, ModuColors.SurfaceSubtleDark)
    val brandPrimary = ColorProvider(ModuColors.BrandPrimaryLight, ModuColors.BrandPrimaryDark)
    val primaryText = ColorProvider(ModuColors.TextPrimaryLight, ModuColors.TextPrimaryDark)
    val secondaryText = ColorProvider(ModuColors.TextSecondaryLight, ModuColors.TextSecondaryDark)
    val mutedText = ColorProvider(ModuColors.TextMutedLight, ModuColors.TextMutedDark)
    val errorBg = ColorProvider(ModuColors.DangerBgLight, ModuColors.DangerBgDark)
    val errorFg = ColorProvider(ModuColors.DangerFgLight, ModuColors.DangerFgDark)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(surfaceBg)
            .padding(14.dp)
    ) {
        // 상단 헤더: 브랜드 도트 + 타이틀 + 갱신시각 + 설정/새로고침
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(7.dp)
                    .height(7.dp)
                    .cornerRadius(4.dp)
                    .background(brandPrimary)
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = state.headerTitle,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            if (state.updatedAtText.isNotBlank()) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = state.updatedAtText,
                    style = TextStyle(color = mutedText, fontSize = 10.sp),
                    maxLines = 1
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .cornerRadius(9.dp)
                    .background(subtleBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(settingsIntent))
            ) {
                Text(
                    text = "설정",
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            Spacer(modifier = GlanceModifier.width(5.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(9.dp)
                    .background(subtleBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<RefreshActionCallback>())
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        // 오류 배너 (있을 때만 표시)
        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(9.dp)
                    .background(errorBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = state.errorMessage,
                    style = TextStyle(
                        color = errorFg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // 양방향(2개)일 때 2컬럼 대칭 카드 (4x2 홈 화면 최적화)
        if (state.items.size == 2) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                CommuteTileCard(
                    item = state.items[0],
                    fallbackIntent = settingsIntent,
                    cardBg = subtleBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    mutedText = mutedText,
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                CommuteTileCard(
                    item = state.items[1],
                    fallbackIntent = settingsIntent,
                    cardBg = subtleBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    mutedText = mutedText,
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                )
            }
        } else {
            state.items.forEachIndexed { index, item ->
                if (index > 0) Spacer(modifier = GlanceModifier.height(8.dp))
                CommuteTileCard(
                    item = item,
                    fallbackIntent = settingsIntent,
                    cardBg = subtleBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    mutedText = mutedText,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun CommuteTileCard(
    item: PluginMetricItem,
    fallbackIntent: Intent,
    cardBg: ColorProvider,
    primaryText: ColorProvider,
    secondaryText: ColorProvider,
    mutedText: ColorProvider,
    modifier: GlanceModifier
) {
    val accentBarColor: ColorProvider = when (item.trafficLevel) {
        TrafficLevel.SMOOTH -> ColorProvider(ModuColors.SuccessFgLight, ModuColors.SuccessFgDark)
        TrafficLevel.MODERATE -> ColorProvider(ModuColors.WarnFgLight, ModuColors.WarnFgDark)
        TrafficLevel.HEAVY -> ColorProvider(ModuColors.DangerFgLight, ModuColors.DangerFgDark)
        TrafficLevel.UNKNOWN -> mutedText
    }

    val badgeColors: Pair<ColorProvider, ColorProvider> = when (item.trafficLevel) {
        TrafficLevel.SMOOTH -> Pair(
            ColorProvider(ModuColors.SuccessBgLight, ModuColors.SuccessBgDark),
            ColorProvider(ModuColors.SuccessFgLight, ModuColors.SuccessFgDark)
        )
        TrafficLevel.MODERATE -> Pair(
            ColorProvider(ModuColors.WarnBgLight, ModuColors.WarnBgDark),
            ColorProvider(ModuColors.WarnFgLight, ModuColors.WarnFgDark)
        )
        TrafficLevel.HEAVY -> Pair(
            ColorProvider(ModuColors.DangerBgLight, ModuColors.DangerBgDark),
            ColorProvider(ModuColors.DangerFgLight, ModuColors.DangerFgDark)
        )
        TrafficLevel.UNKNOWN -> Pair(
            ColorProvider(ModuColors.SurfaceCardLight, ModuColors.SurfaceCardDark),
            mutedText
        )
    }

    val targetIntent = item.clickIntent ?: fallbackIntent

    Column(
        modifier = modifier
            .cornerRadius(16.dp)
            .background(cardBg)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clickable(actionStartActivity(targetIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // 상단: 경로명 + 혼잡도 배지
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = item.label,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(6.dp)
                    .background(badgeColors.first)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.badgeText,
                    style = TextStyle(
                        color = badgeColors.second,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // 중단: 핵심 소요시간
        Text(
            text = item.value,
            style = TextStyle(
                color = primaryText,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )

        Spacer(modifier = GlanceModifier.height(2.dp))

        // 하단: 도착 예정 · 거리
        Text(
            text = item.subText,
            style = TextStyle(color = mutedText, fontSize = 11.sp),
            maxLines = 1
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 최하단 3dp 교통 상태 컬러 바
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(3.dp)
                .cornerRadius(2.dp)
                .background(accentBarColor)
        ) {}
    }
}

class RefreshActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        PluginRegistry.refreshAll(context)
        ModuWidget.syncAll(context)
    }
}
