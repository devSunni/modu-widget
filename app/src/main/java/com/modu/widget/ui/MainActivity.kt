package com.modu.widget.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import com.modu.widget.data.AcademyDay
import com.modu.widget.data.AcademyScheduleLogic
import com.modu.widget.data.AcademyScheduleStore
import com.modu.widget.data.ChildColorPalettes
import com.modu.widget.data.CommuteConfig
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.widget.AcademyScheduleWidget
import com.modu.widget.widget.ModuWidget
import com.modu.widget.worker.WidgetUpdateWorker
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WidgetUpdateWorker.schedule(this)
        val initialTab = if (intent?.getStringExtra(EXTRA_INITIAL_TAB) == TAB_ACADEMY) 1 else 0
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                ModuSettingsRoot(initialTab = initialTab)
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "initial_tab"
        const val TAB_COMMUTE = "commute"
        const val TAB_ACADEMY = "academy"
    }
}

@Composable
private fun ModuSettingsRoot(initialTab: Int) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf("🚗 출퇴근 위젯", "🎒 학원 스케줄")

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Modu Widget",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "홈 화면에서 출퇴근 · 학원 스케줄 위젯을 각각 추가할 수 있습니다",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> CommuteSettingsTab()
                else -> AcademyScheduleTab()
            }
        }
    }
}

@Composable
private fun CommuteSettingsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = remember { WidgetPrefs.getCommuteConfig(context) }

    var apiKey by remember { mutableStateOf(saved.kakaoRestApiKey) }
    var homeName by remember { mutableStateOf(saved.homeName) }
    var homeLat by remember { mutableStateOf(saved.homeLat) }
    var homeLng by remember { mutableStateOf(saved.homeLng) }
    var workName by remember { mutableStateOf(saved.workName) }
    var workLat by remember { mutableStateOf(saved.workLat) }
    var workLng by remember { mutableStateOf(saved.workLng) }
    var statusMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 플러그인 관리 섹션
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("설치된 플러그인", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                PluginRegistry.allPlugins.forEach { plugin ->
                    var enabled by remember {
                        mutableStateOf(WidgetPrefs.isPluginEnabled(context, plugin.id, true))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plugin.displayName, fontWeight = FontWeight.Medium)
                            Text(
                                plugin.description,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                enabled = checked
                                WidgetPrefs.setPluginEnabled(context, plugin.id, checked)
                                scope.launch { ModuWidget().updateAll(context) }
                            }
                        )
                    }
                }
            }
        }

        // 카카오내비 출퇴근 설정
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("카카오내비 출퇴근 설정", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Kakao REST API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("집 좌표 (카카오맵/구글맵에서 위도·경도 복사)", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = homeName,
                        onValueChange = { homeName = it },
                        label = { Text("이름") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = homeLat,
                        onValueChange = { homeLat = it },
                        label = { Text("위도(Lat)") },
                        placeholder = { Text("37.5665") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = homeLng,
                        onValueChange = { homeLng = it },
                        label = { Text("경도(Lng)") },
                        placeholder = { Text("126.9780") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("회사 좌표", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = workName,
                        onValueChange = { workName = it },
                        label = { Text("이름") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = workLat,
                        onValueChange = { workLat = it },
                        label = { Text("위도(Lat)") },
                        placeholder = { Text("37.4020") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = workLng,
                        onValueChange = { workLng = it },
                        label = { Text("경도(Lng)") },
                        placeholder = { Text("127.1086") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Button(
            onClick = {
                val config = CommuteConfig(
                    kakaoRestApiKey = apiKey,
                    homeName = homeName,
                    homeLat = homeLat,
                    homeLng = homeLng,
                    workName = workName,
                    workLat = workLat,
                    workLng = workLng
                )
                WidgetPrefs.saveCommuteConfig(context, config)
                isLoading = true
                statusMsg = "카카오내비 경로 조회 중..."
                scope.launch {
                    val results = PluginRegistry.refreshAll(context)
                    ModuWidget().updateAll(context)
                    isLoading = false
                    val first = results.firstOrNull()
                    statusMsg = if (first?.errorMessage != null) {
                        "조회 오류: ${first.errorMessage}"
                    } else if (first != null) {
                        "저장 완료! ${first.headerLabel}: ${first.primaryValue} (${first.primarySubText})"
                    } else {
                        "저장 완료! 홈 화면에서 Modu 출퇴근 위젯을 추가하세요."
                    }
                }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(if (isLoading) "갱신 중..." else "저장 및 위젯 즉시 갱신", fontSize = 15.sp)
        }

        if (statusMsg.isNotBlank()) {
            Text(
                text = statusMsg,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AcademyScheduleTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var children by remember { mutableStateOf(AcademyScheduleStore.getChildren(context)) }
    var entries by remember { mutableStateOf(AcademyScheduleStore.getEntries(context)) }

    // 아이 추가 폼 상태
    var newChildName by remember { mutableStateOf("") }
    var newChildColorIndex by remember { mutableIntStateOf(children.size % ChildColorPalettes.palettes.size) }

    // 학원 일정 추가 폼 상태
    var selectedChildId by remember { mutableStateOf(children.firstOrNull()?.id ?: "") }
    var academyName by remember { mutableStateOf("") }
    var selectedDays by remember { mutableStateOf(setOf(AcademyDay.MON, AcademyDay.WED, AcademyDay.FRI)) }
    var startTime by remember { mutableStateOf("15:00") }
    var endTime by remember { mutableStateOf("16:00") }
    var memo by remember { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf("") }

    // 목록 필터 (null = 전체)
    var listDayFilter by remember { mutableStateOf<AcademyDay?>(null) }

    fun refreshStateAndWidget() {
        children = AcademyScheduleStore.getChildren(context)
        entries = AcademyScheduleStore.getEntries(context)
        if (children.none { it.id == selectedChildId }) {
            selectedChildId = children.firstOrNull()?.id ?: ""
        }
        scope.launch {
            AcademyScheduleWidget().updateAll(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 아이 관리 카드
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("아이 관리", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                if (children.isEmpty()) {
                    Text(
                        text = "아직 등록된 아이가 없습니다. 아래에서 아이를 먼저 추가해주세요.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        children.forEach { child ->
                            val palette = ChildColorPalettes.get(child.colorIndex)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(palette.accentLight))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = child.name,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                val count = entries.count { it.childId == child.id }
                                Text(
                                    text = "학원 ${count}개",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        AcademyScheduleStore.deleteChild(context, child.id)
                                        refreshStateAndWidget()
                                        feedbackMsg = "${child.name} 삭제 완료"
                                    }
                                ) {
                                    Text("삭제", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // 색상 선택
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("색상", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChildColorPalettes.palettes.forEachIndexed { idx, palette ->
                        val isSelected = newChildColorIndex == idx
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(palette.accentLight))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { newChildColorIndex = idx }
                        )
                    }
                }

                // 아이 이름 입력 + 추가 버튼
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newChildName,
                        onValueChange = { newChildName = it },
                        label = { Text("아이 이름 (예: 첫째, 지민)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val trimmed = newChildName.trim()
                            if (trimmed.isEmpty()) {
                                feedbackMsg = "아이 이름을 입력해주세요."
                                return@Button
                            }
                            val added = AcademyScheduleStore.addChild(context, trimmed, newChildColorIndex)
                            newChildName = ""
                            newChildColorIndex = (newChildColorIndex + 1) % ChildColorPalettes.palettes.size
                            selectedChildId = added.id
                            refreshStateAndWidget()
                            feedbackMsg = "${added.name} 추가 완료!"
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("추가")
                    }
                }
            }
        }

        // 2. 학원 일정 추가 카드
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("학원 일정 추가 (월~토)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                if (children.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        children.forEach { child ->
                            FilterChip(
                                selected = selectedChildId == child.id,
                                onClick = { selectedChildId = child.id },
                                label = { Text(child.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = academyName,
                    onValueChange = { academyName = it },
                    label = { Text("학원명 (예: 영어, 태권도, 피아노)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("요일 선택 (복수 선택 가능)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AcademyDay.allDays.forEach { day ->
                        val checked = day in selectedDays
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (checked) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    selectedDays = if (checked) selectedDays - day else selectedDays + day
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.shortLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (checked) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("시작 (HH:mm)") },
                        placeholder = { Text("15:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("종료 (HH:mm)") },
                        placeholder = { Text("16:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("메모 (선택 · 예: 셔틀 14:45, 도복)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (children.isEmpty() || selectedChildId.isBlank()) {
                            feedbackMsg = "먼저 위에서 아이를 추가하고 선택해주세요."
                            return@Button
                        }
                        if (academyName.isBlank()) {
                            feedbackMsg = "학원명을 입력해주세요."
                            return@Button
                        }
                        if (selectedDays.isEmpty()) {
                            feedbackMsg = "월~토 중 최소 1개 요일을 선택해주세요."
                            return@Button
                        }
                        val normStart = AcademyScheduleLogic.normalizeTime(startTime)
                        val normEnd = AcademyScheduleLogic.normalizeTime(endTime)
                        if (normStart == null || normEnd == null) {
                            feedbackMsg = "시간 형식을 HH:mm으로 입력해주세요 (예: 15:30)."
                            return@Button
                        }
                        val startMin = AcademyScheduleLogic.parseTimeToMinutes(normStart) ?: 0
                        val endMin = AcademyScheduleLogic.parseTimeToMinutes(normEnd) ?: 0
                        if (endMin <= startMin) {
                            feedbackMsg = "종료 시간은 시작 시간보다 뒤여야 합니다."
                            return@Button
                        }
                        AcademyScheduleStore.addEntry(
                            context = context,
                            childId = selectedChildId,
                            academyName = academyName,
                            days = selectedDays,
                            startTime = normStart,
                            endTime = normEnd,
                            memo = memo
                        )
                        academyName = ""
                        memo = ""
                        refreshStateAndWidget()
                        feedbackMsg = "일정이 추가되었고 위젯에 즉시 반영되었습니다!"
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("일정 추가 및 위젯 반영", fontSize = 15.sp)
                }
            }
        }

        if (feedbackMsg.isNotBlank()) {
            Text(
                text = feedbackMsg,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // 3. 등록된 스케줄 목록
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("등록된 학원 스케줄 (${entries.size})", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = listDayFilter == null,
                        onClick = { listDayFilter = null },
                        label = { Text("전체") }
                    )
                    AcademyDay.allDays.forEach { day ->
                        FilterChip(
                            selected = listDayFilter == day,
                            onClick = { listDayFilter = day },
                            label = { Text(day.shortLabel) }
                        )
                    }
                }

                val childMap = children.associateBy { it.id }
                val visibleEntries = entries
                    .filter { entry -> listDayFilter == null || listDayFilter in entry.days }
                    .sortedBy { AcademyScheduleLogic.parseTimeToMinutes(it.startTime) ?: 0 }

                if (visibleEntries.isEmpty()) {
                    Text(
                        text = "표시할 학원 일정이 없습니다.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    visibleEntries.forEach { entry ->
                        val child = childMap[entry.childId]
                        val palette = ChildColorPalettes.get(child?.colorIndex ?: 0)
                        val daysLabel = entry.days.sortedBy { it.code }.joinToString("·") { it.shortLabel }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(palette.accentLight))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${child?.name ?: "아이"} · ${entry.academyName}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "$daysLabel  |  ${entry.startTime}~${entry.endTime}" +
                                        if (entry.memo.isNotBlank()) " · ${entry.memo}" else "",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    AcademyScheduleStore.deleteEntry(context, entry.id)
                                    refreshStateAndWidget()
                                    feedbackMsg = "${entry.academyName} 삭제 완료"
                                }
                            ) {
                                Text("삭제", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
