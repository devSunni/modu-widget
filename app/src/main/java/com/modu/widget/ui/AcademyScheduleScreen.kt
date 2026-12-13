package com.modu.widget.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.modu.widget.alarm.AcademyAlarmLogic
import com.modu.widget.data.AcademyDay
import com.modu.widget.data.AcademyEntry
import com.modu.widget.data.AcademyScheduleLogic
import com.modu.widget.data.AcademyScheduleStore
import com.modu.widget.data.ChildColorPalettes
import com.modu.widget.data.ChildProfile
import com.modu.widget.widget.AcademyScheduleWidget
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademyScheduleScreen(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()

    val todayCal = remember { Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }
    val todayDay = remember { AcademyDay.fromCalendarDayOfWeek(todayCal) }

    var children by remember { mutableStateOf(AcademyScheduleStore.getChildren(context)) }
    var entries by remember { mutableStateOf(AcademyScheduleStore.getEntries(context)) }

    var selectedChildFilter by remember { mutableStateOf<String?>(null) }
    var selectedDay by remember { mutableStateOf<AcademyDay?>(todayDay) }

    // Dialog / BottomSheet states
    var showChildDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildProfile?>(null) }
    var openEntryAfterChildCreate by remember { mutableStateOf(false) }
    var deletingChild by remember { mutableStateOf<ChildProfile?>(null) }

    var showEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<AcademyEntry?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }

    fun reloadAndSyncWidget(message: String? = null) {
        children = AcademyScheduleStore.getChildren(context)
        entries = AcademyScheduleStore.getEntries(context)
        if (selectedChildFilter != null && children.none { it.id == selectedChildFilter }) {
            selectedChildFilter = null
        }
        scope.launch {
            AcademyScheduleWidget.syncAll(context)
        }
        if (message != null) onShowMessage(message)
    }

    val childMap = remember(children) { children.associateBy { it.id } }

    val filteredEntries = remember(entries, selectedChildFilter, selectedDay) {
        entries
            .filter { entry -> selectedChildFilter == null || entry.childId == selectedChildFilter }
            .filter { entry -> selectedDay == null || selectedDay in entry.days }
            .sortedWith(
                compareBy<AcademyEntry> { AcademyScheduleLogic.parseTimeToMinutes(it.startTime) ?: 0 }
                    .thenBy { childMap[it.childId]?.name ?: "" }
                    .thenBy { it.academyName }
            )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 아이 필터 & 관리 바
            item {
                ChildFilterBar(
                    children = children,
                    entries = entries,
                    selectedChildId = selectedChildFilter,
                    isDark = isDark,
                    onSelectChild = { selectedChildFilter = it },
                    onAddChild = {
                        editingChild = null
                        openEntryAfterChildCreate = false
                        showChildDialog = true
                    },
                    onEditChild = { child ->
                        editingChild = child
                        openEntryAfterChildCreate = false
                        showChildDialog = true
                    }
                )
            }

            // 2. 주간 요일 캡슐 바 (월~토)
            item {
                DaySelectorSection(
                    selectedDay = selectedDay,
                    todayDay = todayDay,
                    entries = entries.filter { selectedChildFilter == null || it.childId == selectedChildFilter },
                    onSelectDay = { selectedDay = it },
                    onOpenBackup = { showBackupDialog = true }
                )
            }

            // 3. 빈 상태 또는 타임라인 일정 카드
            if (children.isEmpty()) {
                item {
                    EmptyScheduleCard(
                        title = "아이를 먼저 등록해볼까요?",
                        subtitle = "아이별 색상으로 월~토 학원 시간표를 한눈에 구분할 수 있어요",
                        buttonLabel = "아이 추가하기",
                        onClick = {
                            editingChild = null
                            openEntryAfterChildCreate = true
                            showChildDialog = true
                        }
                    )
                }
            } else if (filteredEntries.isEmpty()) {
                item {
                    val emptyTitle = if (selectedDay == null) {
                        "등록된 학원 일정이 없어요"
                    } else {
                        "${selectedDay!!.fullLabel}엔 등록된 학원이 없어요"
                    }
                    EmptyScheduleCard(
                        title = emptyTitle,
                        subtitle = "오른쪽 아래 + 버튼으로 학원 일정을 추가해보세요",
                        buttonLabel = "학원 일정 추가",
                        onClick = {
                            editingEntry = null
                            showEntrySheet = true
                        }
                    )
                }
            } else {
                items(items = filteredEntries, key = { it.id }) { entry ->
                    val child = childMap[entry.childId]
                    if (child != null) {
                        ScheduleTimelineCard(
                            entry = entry,
                            child = child,
                            isDark = isDark,
                            showDaysBadge = selectedDay == null || entry.days.size > 1,
                            onClick = {
                                editingEntry = entry
                                showEntrySheet = true
                            }
                        )
                    }
                }
            }
        }

        // 우측 하단 FAB
        ExtendedFloatingActionButton(
            onClick = {
                if (children.isEmpty()) {
                    editingChild = null
                    openEntryAfterChildCreate = true
                    showChildDialog = true
                } else {
                    editingEntry = null
                    showEntrySheet = true
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Text(
                text = "+ 학원 추가",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }

    // 아이 추가 / 수정 다이얼로그
    if (showChildDialog) {
        ChildManageDialog(
            initialChild = editingChild,
            defaultColorIndex = children.size % ChildColorPalettes.palettes.size,
            onDismiss = { showChildDialog = false },
            onSave = { name, colorIndex ->
                val target = editingChild
                if (target == null) {
                    val added = AcademyScheduleStore.addChild(context, name, colorIndex)
                    showChildDialog = false
                    reloadAndSyncWidget("${added.name} 아이가 등록되었어요")
                    if (openEntryAfterChildCreate) {
                        openEntryAfterChildCreate = false
                        editingEntry = null
                        showEntrySheet = true
                    }
                } else {
                    AcademyScheduleStore.updateChild(context, target.id, name, colorIndex)
                    showChildDialog = false
                    reloadAndSyncWidget("${name} 정보가 수정되었어요")
                }
            },
            onRequestDelete = { child ->
                showChildDialog = false
                deletingChild = child
            }
        )
    }

    // 아이 삭제 확인 다이얼로그
    deletingChild?.let { child ->
        val entryCount = entries.count { it.childId == child.id }
        AlertDialog(
            onDismissRequest = { deletingChild = null },
            title = { Text("${child.name} 삭제", fontWeight = FontWeight.Bold) },
            text = {
                val desc = if (entryCount > 0) {
                    "${child.name}의 학원 일정 ${entryCount}개도 함께 삭제할까요?"
                } else {
                    "${child.name} 프로필을 삭제할까요?"
                }
                Text(desc)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AcademyScheduleStore.deleteChild(context, child.id)
                        deletingChild = null
                        reloadAndSyncWidget("${child.name} 삭제 완료")
                    }
                ) {
                    Text("삭제", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingChild = null }) {
                    Text("취소")
                }
            }
        )
    }

    // 백업 / 복원 다이얼로그
    if (showBackupDialog) {
        val clipboardManager = LocalClipboardManager.current
        BackupRestoreDialog(
            childCount = children.size,
            entryCount = entries.size,
            onDismiss = { showBackupDialog = false },
            onCopyBackup = {
                val json = AcademyScheduleStore.exportBackup(context)
                clipboardManager.setText(AnnotatedString(json))
                showBackupDialog = false
                onShowMessage("백업 데이터가 클립보드에 복사되었어요. 메모장·카톡에 보관하세요.")
            },
            onRestore = { rawJson ->
                val result = AcademyScheduleStore.restoreBackup(context, rawJson)
                if (result == null) {
                    false
                } else {
                    showBackupDialog = false
                    reloadAndSyncWidget("복원 완료! 아이 ${result.first}명, 학원 일정 ${result.second}개")
                    true
                }
            }
        )
    }

    // 학원 일정 추가 / 수정 ModalBottomSheet
    if (showEntrySheet && children.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEntrySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            AcademyEntryBottomSheetContent(
                children = children,
                initialEntry = editingEntry,
                defaultChildId = selectedChildFilter ?: children.first().id,
                defaultDay = selectedDay ?: todayDay,
                onSave = { childId, academyName, days, startTime, endTime, memo, alarmMinutesBefore, endAlarmMinutesBefore ->
                    val existing = editingEntry
                    if (existing == null) {
                        AcademyScheduleStore.addEntry(
                            context = context,
                            childId = childId,
                            academyName = academyName,
                            days = days,
                            startTime = startTime,
                            endTime = endTime,
                            memo = memo,
                            alarmMinutesBefore = alarmMinutesBefore,
                            endAlarmMinutesBefore = endAlarmMinutesBefore
                        )
                        showEntrySheet = false
                        reloadAndSyncWidget("학원 일정이 위젯에 반영되었어요")
                    } else {
                        AcademyScheduleStore.updateEntry(
                            context = context,
                            updatedEntry = existing.copy(
                                childId = childId,
                                academyName = academyName,
                                days = days,
                                startTime = startTime,
                                endTime = endTime,
                                memo = memo,
                                alarmMinutesBefore = alarmMinutesBefore,
                                endAlarmMinutesBefore = endAlarmMinutesBefore
                            )
                        )
                        showEntrySheet = false
                        reloadAndSyncWidget("학원 일정이 수정되었어요")
                    }
                },
                onDelete = { entry ->
                    AcademyScheduleStore.deleteEntry(context, entry.id)
                    showEntrySheet = false
                    reloadAndSyncWidget("${entry.academyName} 일정이 삭제되었어요")
                },
                onError = onShowMessage
            )
        }
    }
}

@Composable
private fun ChildFilterBar(
    children: List<ChildProfile>,
    entries: List<AcademyEntry>,
    selectedChildId: String?,
    isDark: Boolean,
    onSelectChild: (String?) -> Unit,
    onAddChild: () -> Unit,
    onEditChild: (ChildProfile) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val allSelected = selectedChildId == null
        Surface(
            onClick = { onSelectChild(null) },
            shape = RoundedCornerShape(12.dp),
            color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (allSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = "전체",
                fontSize = 13.sp,
                fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (allSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }

        children.forEach { child ->
            val selected = selectedChildId == child.id
            val palette = ChildColorPalettes.get(child.colorIndex)
            val accentColor = Color(if (isDark) palette.accentDark else palette.accentLight)
            val count = entries.count { it.childId == child.id }

            Surface(
                onClick = {
                    if (selected) onEditChild(child) else onSelectChild(child.id)
                },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = child.name,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$count",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selected) {
                        Text(
                            text = "편집",
                            fontSize = 11.sp,
                            color = accentColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onAddChild,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "+ 아이",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun DaySelectorSection(
    selectedDay: AcademyDay?,
    todayDay: AcademyDay,
    entries: List<AcademyEntry>,
    onSelectDay: (AcademyDay?) -> Unit,
    onOpenBackup: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "주간 시간표",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(
                    onClick = onOpenBackup,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "백업·복원",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { onSelectDay(if (selectedDay == null) todayDay else null) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (selectedDay == null) "오늘(${todayDay.shortLabel}) 보기" else "전체 보기",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AcademyDay.allDays.forEach { day ->
                    val isSelected = selectedDay == day
                    val isToday = day == todayDay
                    val hasClasses = entries.any { day in it.days }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .clickable { onSelectDay(day) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = day.shortLabel,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> Color.White
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasClasses -> Color.Transparent
                                        isSelected -> Color.White.copy(alpha = 0.85f)
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleTimelineCard(
    entry: AcademyEntry,
    child: ChildProfile,
    isDark: Boolean,
    showDaysBadge: Boolean,
    onClick: () -> Unit
) {
    val palette = ChildColorPalettes.get(child.colorIndex)
    val accentColor = Color(if (isDark) palette.accentDark else palette.accentLight)
    val badgeBg = Color(if (isDark) palette.badgeBgDark else palette.badgeBgLight)
    val badgeFg = Color(if (isDark) palette.badgeFgDark else palette.badgeFgLight)
    val daysText = entry.days.sortedBy { it.code }.joinToString("·") { it.shortLabel }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 좌측 컬러 바
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )

            Spacer(Modifier.width(12.dp))

            // 시간 컬럼
            Column(modifier = Modifier.width(56.dp)) {
                Text(
                    text = entry.startTime,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "~${entry.endTime}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(10.dp))

            // 아이 배지 + 학원명 + 요일/메모
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = child.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                    Text(
                        text = entry.academyName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val subInfo = buildList {
                    if (showDaysBadge) add(daysText)
                    if (entry.alarmMinutesBefore != null) {
                        add("등원 ${AcademyAlarmLogic.formatAlarmLabel(entry.alarmMinutesBefore)}")
                    }
                    if (entry.endAlarmMinutesBefore != null) {
                        add("하원 ${AcademyAlarmLogic.formatAlarmLabel(entry.endAlarmMinutesBefore)}")
                    }
                    if (entry.memo.isNotBlank()) add(entry.memo)
                }.joinToString(" · ")

                if (subInfo.isNotBlank()) {
                    Text(
                        text = subInfo,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "›",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyScheduleCard(
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(buttonLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun ChildManageDialog(
    initialChild: ChildProfile?,
    defaultColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
    onRequestDelete: (ChildProfile) -> Unit
) {
    var name by remember { mutableStateOf(initialChild?.name ?: "") }
    var colorIndex by remember { mutableIntStateOf(initialChild?.colorIndex ?: defaultColorIndex) }
    var errorText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialChild == null) "아이 추가" else "아이 수정",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                if (initialChild != null) {
                    TextButton(onClick = { onRequestDelete(initialChild) }) {
                        Text("삭제", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = ""
                    },
                    label = { Text("아이 이름 (예: 지민, 서준)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "구분 색상",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ChildColorPalettes.palettes.forEachIndexed { idx, palette ->
                            val selected = colorIndex == idx
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(palette.accentLight))
                                    .then(
                                        if (selected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { colorIndex = idx }
                            )
                        }
                    }
                }

                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorText = "아이 이름을 입력해주세요."
                    } else {
                        onSave(trimmed, colorIndex)
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (initialChild == null) "추가" else "저장", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AcademyEntryBottomSheetContent(
    children: List<ChildProfile>,
    initialEntry: AcademyEntry?,
    defaultChildId: String,
    defaultDay: AcademyDay,
    onSave: (String, String, Set<AcademyDay>, String, String, String, Int?, Int?) -> Unit,
    onDelete: (AcademyEntry) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    var selectedChildId by remember { mutableStateOf(initialEntry?.childId ?: defaultChildId) }
    var academyName by remember { mutableStateOf(initialEntry?.academyName ?: "") }
    var selectedDays by remember { mutableStateOf(initialEntry?.days ?: setOf(defaultDay)) }
    var startTime by remember { mutableStateOf(initialEntry?.startTime ?: "15:00") }
    var endTime by remember { mutableStateOf(initialEntry?.endTime ?: "16:00") }
    var memo by remember { mutableStateOf(initialEntry?.memo ?: "") }
    var alarmMinutesBefore by remember { mutableStateOf(initialEntry?.alarmMinutesBefore) }
    var endAlarmMinutesBefore by remember { mutableStateOf(initialEntry?.endAlarmMinutesBefore) }
    var inlineError by remember { mutableStateOf("") }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            onError("알림 권한이 허용되지 않아 알람이 울리지 않을 수 있어요.")
        }
    }

    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 시트 헤더
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialEntry == null) "학원 일정 추가" else "학원 일정 수정",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (initialEntry != null) {
                TextButton(onClick = { onDelete(initialEntry) }) {
                    Text("삭제", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 1. 아이 선택
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("아이 선택", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                children.forEach { child ->
                    val selected = selectedChildId == child.id
                    val palette = ChildColorPalettes.get(child.colorIndex)
                    val accent = Color(if (isDark) palette.accentDark else palette.accentLight)
                    Surface(
                        onClick = { selectedChildId = child.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(1.5.dp, accent) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = child.name,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 2. 학원명
        OutlinedTextField(
            value = academyName,
            onValueChange = {
                academyName = it
                inlineError = ""
            },
            label = { Text("학원명") },
            placeholder = { Text("예: 영어, 태권도, 피아노") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // 3. 요일 선택 (월~토) + 원탭 프리셋
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("요일 선택 (월~토)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AcademyDay.allDays.forEach { day ->
                    val checked = day in selectedDays
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (checked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                selectedDays = if (checked) selectedDays - day else selectedDays + day
                                inlineError = ""
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.shortLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (checked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 빠른 요일 프리셋
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickPresetChip("월·수·금") {
                    selectedDays = setOf(AcademyDay.MON, AcademyDay.WED, AcademyDay.FRI)
                }
                QuickPresetChip("화·목") {
                    selectedDays = setOf(AcademyDay.TUE, AcademyDay.THU)
                }
                QuickPresetChip("평일 전체") {
                    selectedDays = setOf(AcademyDay.MON, AcademyDay.TUE, AcademyDay.WED, AcademyDay.THU, AcademyDay.FRI)
                }
            }
        }

        // 4. 시간 선택 (시각적 TimePicker + 수업 길이 프리셋)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("수업 시간", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimeSelectTile(
                    label = "시작 시간",
                    timeText = startTime,
                    onClick = { pickingStartTime = true },
                    modifier = Modifier.weight(1f)
                )
                TimeSelectTile(
                    label = "종료 시간",
                    timeText = endTime,
                    onClick = { pickingEndTime = true },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickPresetChip("+40분") {
                    endTime = AcademyScheduleLogic.addMinutesToTime(startTime, 40)
                }
                QuickPresetChip("+50분") {
                    endTime = AcademyScheduleLogic.addMinutesToTime(startTime, 50)
                }
                QuickPresetChip("+1시간") {
                    endTime = AcademyScheduleLogic.addMinutesToTime(startTime, 60)
                }
                QuickPresetChip("+1시간 30분") {
                    endTime = AcademyScheduleLogic.addMinutesToTime(startTime, 90)
                }
            }
        }

        // 5. 등원 / 하원 알림 설정
        val ensureNotifPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "등원 알림 (수업 시작 전)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AcademyAlarmLogic.alarmPresetMinutes.forEach { preset ->
                    val selected = alarmMinutesBefore == preset
                    Surface(
                        onClick = {
                            alarmMinutesBefore = preset
                            if (preset != null) ensureNotifPermission()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = AcademyAlarmLogic.formatAlarmLabel(preset),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "하원 알림 (수업 종료 전)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AcademyAlarmLogic.endAlarmPresetMinutes.forEach { preset ->
                    val selected = endAlarmMinutesBefore == preset
                    Surface(
                        onClick = {
                            endAlarmMinutesBefore = preset
                            if (preset != null) ensureNotifPermission()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = AcademyAlarmLogic.formatAlarmLabel(preset),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // 6. 메모
        OutlinedTextField(
            value = memo,
            onValueChange = { memo = it },
            label = { Text("메모 (선택)") },
            placeholder = { Text("예: 셔틀 14:45, 도복 챙기기") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (inlineError.isNotBlank()) {
            Text(
                text = inlineError,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }

        // 6. 하단 CTA 버튼
        Button(
            onClick = {
                val trimmedName = academyName.trim()
                if (trimmedName.isEmpty()) {
                    inlineError = "학원명을 입력해주세요."
                    return@Button
                }
                if (selectedDays.isEmpty()) {
                    inlineError = "월~토 중 최소 1개 요일을 선택해주세요."
                    return@Button
                }
                val startMins = AcademyScheduleLogic.parseTimeToMinutes(startTime)
                val endMins = AcademyScheduleLogic.parseTimeToMinutes(endTime)
                if (startMins == null || endMins == null) {
                    inlineError = "시간을 다시 선택해주세요."
                    return@Button
                }
                if (endMins <= startMins) {
                    inlineError = "종료 시간은 시작 시간보다 뒤여야 합니다."
                    onError(inlineError)
                    return@Button
                }
                onSave(
                    selectedChildId,
                    trimmedName,
                    selectedDays,
                    startTime,
                    endTime,
                    memo.trim(),
                    alarmMinutesBefore,
                    endAlarmMinutesBefore
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = if (initialEntry == null) "저장하고 위젯에 반영하기" else "수정하고 위젯에 반영하기",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (pickingStartTime) {
        val currentMins = AcademyScheduleLogic.parseTimeToMinutes(startTime) ?: (15 * 60)
        ModuTimePickerDialog(
            title = "시작 시간 선택",
            initialHour = currentMins / 60,
            initialMinute = currentMins % 60,
            onDismiss = { pickingStartTime = false },
            onConfirm = { h, m ->
                val oldStart = AcademyScheduleLogic.parseTimeToMinutes(startTime) ?: (15 * 60)
                val oldEnd = AcademyScheduleLogic.parseTimeToMinutes(endTime) ?: (16 * 60)
                val prevDuration = (oldEnd - oldStart).coerceIn(30, 180)
                val newStart = AcademyScheduleLogic.formatMinutesToTime(h * 60 + m)
                startTime = newStart
                endTime = AcademyScheduleLogic.addMinutesToTime(newStart, prevDuration)
                pickingStartTime = false
            }
        )
    }

    if (pickingEndTime) {
        val currentMins = AcademyScheduleLogic.parseTimeToMinutes(endTime) ?: (16 * 60)
        ModuTimePickerDialog(
            title = "종료 시간 선택",
            initialHour = currentMins / 60,
            initialMinute = currentMins % 60,
            onDismiss = { pickingEndTime = false },
            onConfirm = { h, m ->
                endTime = AcademyScheduleLogic.formatMinutesToTime(h * 60 + m)
                pickingEndTime = false
            }
        )
    }
}

@Composable
private fun TimeSelectTile(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = timeText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun QuickPresetChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModuTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(state.hour, state.minute) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("확인", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소")
            }
        }
    )
}

@Composable
private fun BackupRestoreDialog(
    childCount: Int,
    entryCount: Int,
    onDismiss: () -> Unit,
    onCopyBackup: () -> Unit,
    onRestore: (String) -> Boolean
) {
    var restoreInput by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("학원 스케줄 백업 · 복원", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "현재 등록됨: 아이 ${childCount}명 · 학원 일정 ${entryCount}개",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onCopyBackup,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("현재 스케줄 백업 복사", fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = restoreInput,
                    onValueChange = {
                        restoreInput = it
                        restoreError = ""
                    },
                    label = { Text("백업 JSON 붙여넣기") },
                    placeholder = { Text("복사해둔 백업 텍스트를 붙여넣으세요") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (restoreError.isNotBlank()) {
                    Text(
                        text = restoreError,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (restoreInput.isBlank()) {
                        restoreError = "복원할 백업 텍스트를 붙여넣어주세요."
                    } else if (!onRestore(restoreInput)) {
                        restoreError = "올바른 백업 형식이 아닙니다."
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("복원하기", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        }
    )
}

