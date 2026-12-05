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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.modu.widget.data.AcademyDay
import com.modu.widget.data.AcademyScheduleLogic
import com.modu.widget.data.AcademyScheduleStore
import com.modu.widget.data.ChildColorPalettes
import com.modu.widget.data.ChildProfile
import com.modu.widget.data.ResolvedAcademyItem
import com.modu.widget.data.ScheduleStatus
import com.modu.widget.ui.MainActivity
import java.util.Calendar

private val DayCodeParamKey = ActionParameters.Key<Int>("academy_day_code")
private val ChildIdParamKey = ActionParameters.Key<String>("academy_child_id")

class AcademyScheduleWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cal = Calendar.getInstance()
        val calDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isSunday = AcademyDay.isSunday(calDayOfWeek)
        val autoDay = AcademyDay.fromCalendarDayOfWeek(calDayOfWeek)
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val children = AcademyScheduleStore.getChildren(context)
        val entries = AcademyScheduleStore.getEntries(context)
        val dayOverride = AcademyScheduleStore.getSelectedDayOverride(context)
        val activeDay = dayOverride ?: autoDay
        val isShowingToday = !isSunday && activeDay == autoDay

        val rawChildFilter = AcademyScheduleStore.getSelectedChildFilter(context)
        val activeChildFilter = rawChildFilter?.takeIf { filterId ->
            children.any { it.id == filterId }
        }

        val items = AcademyScheduleLogic.resolveForDay(
            children = children,
            entries = entries,
            day = activeDay,
            childFilterId = activeChildFilter,
            isToday = isShowingToday,
            nowMinutes = nowMinutes
        )

        val settingsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(MainActivity.EXTRA_INITIAL_TAB, MainActivity.TAB_ACADEMY)
        }

        provideContent {
            AcademyWidgetShell(
                children = children,
                items = items,
                activeDay = activeDay,
                autoDay = autoDay,
                isSunday = isSunday,
                isCustomDaySelected = dayOverride != null && dayOverride != autoDay,
                activeChildFilter = activeChildFilter,
                settingsIntent = settingsIntent
            )
        }
    }
}

@Composable
private fun AcademyWidgetShell(
    children: List<ChildProfile>,
    items: List<ResolvedAcademyItem>,
    activeDay: AcademyDay,
    autoDay: AcademyDay,
    isSunday: Boolean,
    isCustomDaySelected: Boolean,
    activeChildFilter: String?,
    settingsIntent: Intent
) {
    val surfaceBg = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF0F172A))
    val cardBg = ColorProvider(day = Color(0xFFF4F6FA), night = Color(0xFF1E293B))
    val pillIdleBg = ColorProvider(day = Color(0xFFEFF3F8), night = Color(0xFF1E293B))
    val pillActiveBg = ColorProvider(day = Color(0xFF2563EB), night = Color(0xFF3B82F6))
    val pillActiveFg = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFFFFFFFF))
    val primaryText = ColorProvider(day = Color(0xFF0F172A), night = Color(0xFFF8FAFC))
    val mutedText = ColorProvider(day = Color(0xFF64748B), night = Color(0xFF94A3B8))

    val subtitleText = when {
        isSunday && !isCustomDaySelected -> "일요일 · 내일(월) 미리보기"
        !isSunday && activeDay == autoDay -> "오늘 · ${activeDay.fullLabel}"
        else -> "${activeDay.fullLabel} 일정"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(surfaceBg)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // 상단 헤더
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = "🎒 학원 스케줄",
                style = TextStyle(
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = subtitleText,
                style = TextStyle(color = mutedText, fontSize = 11.sp)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (isCustomDaySelected) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(9.dp)
                        .background(pillIdleBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable(actionRunCallback<ResetTodayActionCallback>())
                ) {
                    Text(
                        text = "오늘",
                        style = TextStyle(
                            color = primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
            }

            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(pillIdleBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(settingsIntent))
            ) {
                Text(
                    text = "⚙",
                    style = TextStyle(color = mutedText, fontSize = 12.sp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 월~토 요일 탭
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            AcademyDay.allDays.forEachIndexed { index, day ->
                if (index > 0) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }
                val isSelected = day == activeDay
                val isTodayMarker = !isSunday && day == autoDay
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(10.dp)
                        .background(if (isSelected) pillActiveBg else pillIdleBg)
                        .padding(vertical = 5.dp)
                        .clickable(
                            actionRunCallback<SelectDayActionCallback>(
                                actionParametersOf(DayCodeParamKey to day.code)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isTodayMarker && !isSelected) "${day.shortLabel}•" else day.shortLabel,
                        style = TextStyle(
                            color = if (isSelected) pillActiveFg else primaryText,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected || isTodayMarker) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        // 아이 필터 (2명 이상 등록 시 표시)
        if (children.size >= 2) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                val allSelected = activeChildFilter == null
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(if (allSelected) pillActiveBg else pillIdleBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .clickable(
                            actionRunCallback<SelectChildActionCallback>(
                                actionParametersOf(ChildIdParamKey to "")
                            )
                        )
                ) {
                    Text(
                        text = "전체",
                        style = TextStyle(
                            color = if (allSelected) pillActiveFg else mutedText,
                            fontSize = 10.sp,
                            fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }

                children.take(4).forEach { child ->
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    val selected = activeChildFilter == child.id
                    val palette = ChildColorPalettes.get(child.colorIndex)
                    val chipBg = if (selected) {
                        ColorProvider(Color(palette.accentLight), Color(palette.accentDark))
                    } else {
                        ColorProvider(Color(palette.badgeBgLight), Color(palette.badgeBgDark))
                    }
                    val chipFg = if (selected) {
                        pillActiveFg
                    } else {
                        ColorProvider(Color(palette.badgeFgLight), Color(palette.badgeFgDark))
                    }

                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(8.dp)
                            .background(chipBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .clickable(
                                actionRunCallback<SelectChildActionCallback>(
                                    actionParametersOf(ChildIdParamKey to child.id)
                                )
                            )
                    ) {
                        Text(
                            text = child.name,
                            style = TextStyle(
                                color = chipFg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 본문: 스케줄 리스트 또는 빈 상태
        when {
            children.isEmpty() -> {
                EmptyStateCard(
                    title = "아이를 먼저 추가해보세요",
                    subtitle = "우측 상단 ⚙를 눌러 아이와 월~토 학원 시간표를 등록하세요",
                    cardBg = cardBg,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    settingsIntent = settingsIntent
                )
            }
            items.isEmpty() -> {
                EmptyStateCard(
                    title = "${activeDay.fullLabel} 등록된 학원이 없어요",
                    subtitle = "일정을 추가하려면 여기를 탭하세요",
                    cardBg = cardBg,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    settingsIntent = settingsIntent
                )
            }
            else -> {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(items = items, itemId = { it.entry.id.hashCode().toLong() }) { item ->
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            AcademyItemRow(
                                item = item,
                                cardBg = cardBg,
                                primaryText = primaryText,
                                mutedText = mutedText,
                                settingsIntent = settingsIntent
                            )
                            Spacer(modifier = GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademyItemRow(
    item: ResolvedAcademyItem,
    cardBg: ColorProvider,
    primaryText: ColorProvider,
    mutedText: ColorProvider,
    settingsIntent: Intent
) {
    val palette = ChildColorPalettes.get(item.child.colorIndex)
    val accentBarColor = ColorProvider(Color(palette.accentLight), Color(palette.accentDark))
    val childBadgeBg = ColorProvider(Color(palette.badgeBgLight), Color(palette.badgeBgDark))
    val childBadgeFg = ColorProvider(Color(palette.badgeFgLight), Color(palette.badgeFgDark))

    val statusBadgeColors: Pair<ColorProvider, ColorProvider>? = when (item.status) {
        ScheduleStatus.IN_PROGRESS -> Pair(
            ColorProvider(Color(0xFFDCFCE7), Color(0xFF14532D)),
            ColorProvider(Color(0xFF15803D), Color(0xFF86EFAC))
        )
        ScheduleStatus.UPCOMING_SOON -> Pair(
            ColorProvider(Color(0xFFFEF3C7), Color(0xFF78350F)),
            ColorProvider(Color(0xFFB45309), Color(0xFFFDE68A))
        )
        ScheduleStatus.UPCOMING -> Pair(
            ColorProvider(Color(0xFFE2E8F0), Color(0xFF334155)),
            ColorProvider(Color(0xFF475569), Color(0xFFCBD5E1))
        )
        ScheduleStatus.DONE -> Pair(
            ColorProvider(Color(0xFFE2E8F0), Color(0xFF1E293B)),
            mutedText
        )
        ScheduleStatus.OTHER_DAY -> null
    }

    val titleColor = if (item.status == ScheduleStatus.DONE) mutedText else primaryText

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(14.dp)
            .background(cardBg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(actionStartActivity(settingsIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // 좌측 아이 컬러 바
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(34.dp)
                .cornerRadius(2.dp)
                .background(accentBarColor)
        ) {}

        Spacer(modifier = GlanceModifier.width(9.dp))

        // 시간 영역
        Column(modifier = GlanceModifier.width(46.dp)) {
            Text(
                text = item.entry.startTime,
                style = TextStyle(
                    color = titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "~${item.entry.endTime}",
                style = TextStyle(
                    color = mutedText,
                    fontSize = 10.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // 아이 이름 배지 + 학원명 + 메모
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(6.dp)
                        .background(childBadgeBg)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = item.child.name,
                        style = TextStyle(
                            color = childBadgeFg,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = item.entry.academyName,
                    style = TextStyle(
                        color = titleColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            if (item.entry.memo.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = item.entry.memo,
                    style = TextStyle(color = mutedText, fontSize = 10.sp),
                    maxLines = 1
                )
            }
        }

        // 우측 상태 배지
        if (statusBadgeColors != null && item.statusBadge.isNotBlank()) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(statusBadgeColors.first)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.statusBadge,
                    style = TextStyle(
                        color = statusBadgeColors.second,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    title: String,
    subtitle: String,
    cardBg: ColorProvider,
    primaryText: ColorProvider,
    mutedText: ColorProvider,
    settingsIntent: Intent
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(cardBg)
            .padding(14.dp)
            .clickable(actionStartActivity(settingsIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically,
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = subtitle,
            style = TextStyle(color = mutedText, fontSize = 11.sp)
        )
    }
}

class SelectDayActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val code = parameters[DayCodeParamKey] ?: return
        val day = AcademyDay.fromCode(code) ?: return
        AcademyScheduleStore.setSelectedDayOverride(context, day)
        AcademyScheduleWidget().updateAll(context)
    }
}

class ResetTodayActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        AcademyScheduleStore.setSelectedDayOverride(context, null)
        AcademyScheduleWidget().updateAll(context)
    }
}

class SelectChildActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val childId = parameters[ChildIdParamKey].orEmpty()
        AcademyScheduleStore.setSelectedChildFilter(context, childId.ifBlank { null })
        AcademyScheduleWidget().updateAll(context)
    }
}

