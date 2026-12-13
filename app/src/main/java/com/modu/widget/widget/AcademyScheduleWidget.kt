package com.modu.widget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
import com.modu.widget.data.AcademyDay
import com.modu.widget.data.AcademyScheduleLogic
import com.modu.widget.data.AcademyScheduleStore
import com.modu.widget.data.ChildColorPalettes
import com.modu.widget.data.ChildProfile
import com.modu.widget.data.ResolvedAcademyItem
import com.modu.widget.data.ScheduleStatus
import com.modu.widget.ui.MainActivity
import com.modu.widget.ui.theme.ModuColors
import java.util.Calendar

private val DayCodeParamKey = ActionParameters.Key<Int>("academy_day_code")
private val ChildIdParamKey = ActionParameters.Key<String>("academy_child_id")

private val AcademyRefreshTickKey = longPreferencesKey("academy_refresh_tick")
private val AcademySelectedDayKey = intPreferencesKey("academy_selected_day_code")
private val AcademySelectedDateKey = intPreferencesKey("academy_selected_date_ymd")
private val AcademySelectedChildKey = stringPreferencesKey("academy_selected_child_id")

private fun currentYmd(cal: Calendar): Int {
    return cal.get(Calendar.YEAR) * 10000 +
        (cal.get(Calendar.MONTH) + 1) * 100 +
        cal.get(Calendar.DAY_OF_MONTH)
}

class AcademyScheduleWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settingsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_INITIAL_TAB, MainActivity.TAB_ACADEMY)
        }

        provideContent {
            val prefs = currentState<Preferences>()
            // Read tick so Glance recomposes whenever syncAll() or actions update state
            val refreshTick = prefs[AcademyRefreshTickKey] ?: 0L
            val savedOverrideDate = prefs[AcademySelectedDateKey]
            val rawChildFilter = prefs[AcademySelectedChildKey]?.takeIf { it.isNotBlank() }

            val cal = Calendar.getInstance()
            val todayYmd = currentYmd(cal)
            val month = cal.get(Calendar.MONTH) + 1
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val calDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val isSunday = AcademyDay.isSunday(calDayOfWeek)
            val autoDay = AcademyDay.fromCalendarDayOfWeek(calDayOfWeek)
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            // 날짜가 바뀌면 이전 날에 눌러뒀던 요일 오버라이드는 자동으로 해제
            val dayOverrideCode = if (savedOverrideDate == null || savedOverrideDate == todayYmd) {
                prefs[AcademySelectedDayKey]
            } else {
                null
            }

            val children = AcademyScheduleStore.getChildren(context)
            val entries = AcademyScheduleStore.getEntries(context)
            val dayOverride = dayOverrideCode?.let { AcademyDay.fromCode(it) }
            val activeDay = dayOverride ?: autoDay
            val isShowingToday = !isSunday && activeDay == autoDay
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

            AcademyWidgetShell(
                month = month,
                dayOfMonth = dayOfMonth,
                children = children,
                items = items,
                activeDay = activeDay,
                autoDay = autoDay,
                isSunday = isSunday,
                isCustomDaySelected = dayOverride != null && dayOverride != autoDay,
                activeChildFilter = activeChildFilter,
                settingsIntent = settingsIntent,
                refreshTick = refreshTick
            )
        }
    }

    companion object {
        suspend fun syncAll(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(AcademyScheduleWidget::class.java)
            val now = System.currentTimeMillis()
            val widget = AcademyScheduleWidget()
            ids.forEach { glanceId ->
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[AcademyRefreshTickKey] = now
                    }
                }
                widget.update(context, glanceId)
            }
        }
    }
}

@Composable
private fun AcademyWidgetShell(
    month: Int,
    dayOfMonth: Int,
    children: List<ChildProfile>,
    items: List<ResolvedAcademyItem>,
    activeDay: AcademyDay,
    autoDay: AcademyDay,
    isSunday: Boolean,
    isCustomDaySelected: Boolean,
    activeChildFilter: String?,
    settingsIntent: Intent,
    @Suppress("UNUSED_PARAMETER") refreshTick: Long
) {
    val surfaceBg = ColorProvider(ModuColors.SurfaceCardLight, ModuColors.SurfaceCardDark)
    val subtleBg = ColorProvider(ModuColors.SurfaceSubtleLight, ModuColors.SurfaceSubtleDark)
    val brandPrimary = ColorProvider(ModuColors.BrandPrimaryLight, ModuColors.BrandPrimaryDark)
    val brandTint = ColorProvider(ModuColors.BrandPrimaryTintLight, ModuColors.BrandPrimaryTintDark)
    val whiteText = ColorProvider(Color.White, Color.White)
    val primaryText = ColorProvider(ModuColors.TextPrimaryLight, ModuColors.TextPrimaryDark)
    val secondaryText = ColorProvider(ModuColors.TextSecondaryLight, ModuColors.TextSecondaryDark)
    val mutedText = ColorProvider(ModuColors.TextMutedLight, ModuColors.TextMutedDark)

    val headerMain = when {
        !isSunday && activeDay == autoDay -> "${month}.${dayOfMonth} (${activeDay.shortLabel})"
        else -> activeDay.fullLabel
    }
    val headerTag = when {
        isSunday && !isCustomDaySelected -> "내일 미리보기"
        !isSunday && activeDay == autoDay -> "오늘"
        else -> "일정"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(surfaceBg)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // 1. 상단 날짜 헤더
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text(
                text = headerMain,
                style = TextStyle(
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = headerTag,
                style = TextStyle(
                    color = if (!isSunday && activeDay == autoDay) brandPrimary else mutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (isCustomDaySelected) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(brandTint)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable(actionRunCallback<ResetTodayActionCallback>())
                ) {
                    Text(
                        text = "오늘",
                        style = TextStyle(
                            color = brandPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(5.dp))
            }

            Box(
                modifier = GlanceModifier
                    .cornerRadius(9.dp)
                    .background(subtleBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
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
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 2. 통합 캡슐 요일 선택 바 (월~토)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(12.dp)
                .background(subtleBg)
                .padding(3.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            AcademyDay.allDays.forEach { day ->
                val isSelected = day == activeDay
                val isToday = !isSunday && day == autoDay
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(9.dp)
                        .background(if (isSelected) brandPrimary else subtleBg)
                        .padding(vertical = 5.dp)
                        .clickable(
                            actionRunCallback<SelectDayActionCallback>(
                                actionParametersOf(DayCodeParamKey to day.code)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = day.shortLabel,
                        style = TextStyle(
                            color = when {
                                isSelected -> whiteText
                                isToday -> brandPrimary
                                else -> secondaryText
                            },
                            fontSize = 11.sp,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        // 3. 아이 필터 바 (2명 이상 등록 시)
        if (children.size >= 2) {
            Spacer(modifier = GlanceModifier.height(7.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                val allSelected = activeChildFilter == null
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(if (allSelected) brandPrimary else subtleBg)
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
                            color = if (allSelected) whiteText else secondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                children.take(4).forEach { child ->
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    val selected = activeChildFilter == child.id
                    val palette = ChildColorPalettes.get(child.colorIndex)
                    val chipBg = if (selected) {
                        ColorProvider(Color(palette.accentLight), Color(palette.accentDark))
                    } else {
                        ColorProvider(Color(palette.badgeBgLight), Color(palette.badgeBgDark))
                    }
                    val chipFg = if (selected) {
                        whiteText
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

        // 4. 스케줄 타임라인 또는 빈 상태
        when {
            children.isEmpty() -> {
                EmptyStateCard(
                    title = "아이를 먼저 등록해보세요",
                    subtitle = "아이별 색상으로 월~토 학원 시간표를 정리할 수 있어요",
                    ctaText = "아이 등록하기",
                    subtleBg = subtleBg,
                    brandTint = brandTint,
                    brandPrimary = brandPrimary,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    settingsIntent = settingsIntent
                )
            }
            items.isEmpty() -> {
                EmptyStateCard(
                    title = "${activeDay.fullLabel}엔 학원이 없어요",
                    subtitle = "일정을 추가하거나 다른 요일을 확인해보세요",
                    ctaText = "일정 추가하기",
                    subtleBg = subtleBg,
                    brandTint = brandTint,
                    brandPrimary = brandPrimary,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    settingsIntent = settingsIntent
                )
            }
            else -> {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(
                        items = items,
                        itemId = { "${activeDay.code}_${it.entry.id}_${it.status.ordinal}".hashCode().toLong() }
                    ) { item ->
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            AcademyItemRow(
                                item = item,
                                subtleBg = subtleBg,
                                highlightBg = brandTint,
                                surfaceBg = surfaceBg,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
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
    subtleBg: ColorProvider,
    highlightBg: ColorProvider,
    surfaceBg: ColorProvider,
    primaryText: ColorProvider,
    secondaryText: ColorProvider,
    mutedText: ColorProvider,
    settingsIntent: Intent
) {
    val palette = ChildColorPalettes.get(item.child.colorIndex)
    val isDone = item.status == ScheduleStatus.DONE
    val isHighlighted = item.status == ScheduleStatus.IN_PROGRESS || item.status == ScheduleStatus.UPCOMING_SOON

    val rowBg = if (isHighlighted) highlightBg else subtleBg
    val accentBarColor = if (isDone) {
        mutedText
    } else {
        ColorProvider(Color(palette.accentLight), Color(palette.accentDark))
    }
    val childBadgeBg = ColorProvider(Color(palette.badgeBgLight), Color(palette.badgeBgDark))
    val childBadgeFg = ColorProvider(Color(palette.badgeFgLight), Color(palette.badgeFgDark))
    val titleColor = if (isDone) mutedText else primaryText

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(14.dp)
            .background(rowBg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(actionStartActivity(settingsIntent)),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // 좌측 아이 컬러 바
        Box(
            modifier = GlanceModifier
                .width(4.dp)
                .height(32.dp)
                .cornerRadius(2.dp)
                .background(accentBarColor)
        ) {}

        Spacer(modifier = GlanceModifier.width(9.dp))

        // 시간 컬럼 (50dp 여유 확보)
        Column(modifier = GlanceModifier.width(50.dp)) {
            Text(
                text = item.entry.startTime,
                style = TextStyle(
                    color = titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = "~${item.entry.endTime}",
                style = TextStyle(
                    color = mutedText,
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        // 아이 배지 + 학원명 + 메모
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(6.dp)
                        .background(childBadgeBg)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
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
                Spacer(modifier = GlanceModifier.width(5.dp))
                val hasAlarm = item.entry.alarmMinutesBefore != null || item.entry.endAlarmMinutesBefore != null
                Text(
                    text = if (hasAlarm) {
                        "${item.entry.academyName} 🔔"
                    } else {
                        item.entry.academyName
                    },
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
                    style = TextStyle(color = secondaryText, fontSize = 10.sp),
                    maxLines = 1
                )
            }
        }

        // 우측 상태 배지
        if (item.statusBadge.isNotBlank()) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            when (item.status) {
                ScheduleStatus.IN_PROGRESS -> {
                    StatusPill(
                        text = item.statusBadge,
                        bg = ColorProvider(ModuColors.SuccessBgLight, ModuColors.SuccessBgDark),
                        fg = ColorProvider(ModuColors.SuccessFgLight, ModuColors.SuccessFgDark)
                    )
                }
                ScheduleStatus.UPCOMING_SOON -> {
                    StatusPill(
                        text = item.statusBadge,
                        bg = ColorProvider(ModuColors.WarnBgLight, ModuColors.WarnBgDark),
                        fg = ColorProvider(ModuColors.WarnFgLight, ModuColors.WarnFgDark)
                    )
                }
                ScheduleStatus.UPCOMING -> {
                    StatusPill(
                        text = item.statusBadge,
                        bg = surfaceBg,
                        fg = secondaryText
                    )
                }
                ScheduleStatus.DONE -> {
                    Text(
                        text = item.statusBadge,
                        style = TextStyle(
                            color = mutedText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                ScheduleStatus.OTHER_DAY -> Unit
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, bg: ColorProvider, fg: ColorProvider) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(7.dp)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = fg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyStateCard(
    title: String,
    subtitle: String,
    ctaText: String,
    subtleBg: ColorProvider,
    brandTint: ColorProvider,
    brandPrimary: ColorProvider,
    primaryText: ColorProvider,
    mutedText: ColorProvider,
    settingsIntent: Intent
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(subtleBg)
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
        Spacer(modifier = GlanceModifier.height(3.dp))
        Text(
            text = subtitle,
            style = TextStyle(color = mutedText, fontSize = 11.sp)
        )
        Spacer(modifier = GlanceModifier.height(10.dp))
        Box(
            modifier = GlanceModifier
                .cornerRadius(9.dp)
                .background(brandTint)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = ctaText,
                style = TextStyle(
                    color = brandPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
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
        val cal = Calendar.getInstance()
        val isSunday = AcademyDay.isSunday(cal.get(Calendar.DAY_OF_WEEK))
        val autoDay = AcademyDay.fromCalendarDayOfWeek(cal.get(Calendar.DAY_OF_WEEK))
        val todayYmd = currentYmd(cal)

        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (!isSunday && day == autoDay) {
                    remove(AcademySelectedDayKey)
                    remove(AcademySelectedDateKey)
                } else {
                    this[AcademySelectedDayKey] = day.code
                    this[AcademySelectedDateKey] = todayYmd
                }
                this[AcademyRefreshTickKey] = System.currentTimeMillis()
            }
        }
        AcademyScheduleWidget().update(context, glanceId)
    }
}

class ResetTodayActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                remove(AcademySelectedDayKey)
                remove(AcademySelectedDateKey)
                this[AcademyRefreshTickKey] = System.currentTimeMillis()
            }
        }
        AcademyScheduleWidget().update(context, glanceId)
    }
}

class SelectChildActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val childId = parameters[ChildIdParamKey].orEmpty()
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (childId.isBlank()) {
                    remove(AcademySelectedChildKey)
                } else {
                    this[AcademySelectedChildKey] = childId
                }
                this[AcademyRefreshTickKey] = System.currentTimeMillis()
            }
        }
        AcademyScheduleWidget().update(context, glanceId)
    }
}
