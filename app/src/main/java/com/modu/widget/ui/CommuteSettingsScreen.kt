package com.modu.widget.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.modu.widget.data.CommuteConfig
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.PluginCardState
import com.modu.widget.plugin.PluginMetricItem
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.ui.theme.ModuColors
import com.modu.widget.widget.ModuWidget
import kotlinx.coroutines.launch

@Composable
fun CommuteSettingsScreen(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = remember { WidgetPrefs.getCommuteConfig(context) }

    var apiKey by remember { mutableStateOf(saved.kakaoRestApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var homeName by remember { mutableStateOf(saved.homeName) }
    var homeLat by remember { mutableStateOf(saved.homeLat) }
    var homeLng by remember { mutableStateOf(saved.homeLng) }
    var workName by remember { mutableStateOf(saved.workName) }
    var workLat by remember { mutableStateOf(saved.workLat) }
    var workLng by remember { mutableStateOf(saved.workLng) }

    val commutePlugin = PluginRegistry.allPlugins.firstOrNull()
    var pluginEnabled by remember {
        mutableStateOf(
            if (commutePlugin != null) WidgetPrefs.isPluginEnabled(context, commutePlugin.id, true) else true
        )
    }
    var previewState by remember {
        mutableStateOf(PluginRegistry.loadAllCached(context).firstOrNull())
    }
    var isLoading by remember { mutableStateOf(false) }

    val isConfigReady = remember(apiKey, homeLat, homeLng, workLat, workLng) {
        CommuteConfig(
            kakaoRestApiKey = apiKey,
            homeName = homeName,
            homeLat = homeLat,
            homeLng = homeLng,
            workName = workName,
            workLat = workLat,
            workLng = workLng
        ).isReady
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 위젯 라이브 미리보기 카드
        CommuteLivePreviewCard(
            state = previewState,
            isConfigured = isConfigReady,
            homeName = homeName.ifBlank { "집" },
            workName = workName.ifBlank { "회사" }
        )

        // 2. 출발 / 도착지 설정 (2줄 구조)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "출발 · 도착지 좌표",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "집",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = homeName,
                    onValueChange = { homeName = it },
                    label = { Text("장소 이름") },
                    placeholder = { Text("집") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = homeLat,
                        onValueChange = { homeLat = it },
                        label = { Text("위도 (Lat)") },
                        placeholder = { Text("37.5665") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = homeLng,
                        onValueChange = { homeLng = it },
                        label = { Text("경도 (Lng)") },
                        placeholder = { Text("126.9780") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = "회사",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = workName,
                    onValueChange = { workName = it },
                    label = { Text("장소 이름") },
                    placeholder = { Text("회사") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = workLat,
                        onValueChange = { workLat = it },
                        label = { Text("위도 (Lat)") },
                        placeholder = { Text("37.4020") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = workLng,
                        onValueChange = { workLng = it },
                        label = { Text("경도 (Lng)") },
                        placeholder = { Text("127.1086") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "카카오맵·구글맵에서 장소를 길게 눌러 위도·경도를 복사해 붙여넣으세요.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. API 연동 및 위젯 활성화
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "카카오모빌리티 API 연동",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Kakao REST API Key") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showApiKey = !showApiKey }) {
                            Text(
                                text = if (showApiKey) "숨김" else "보기",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (commutePlugin != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "출퇴근 위젯 활성화",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "30분마다 자동 갱신 (심야 23시~06시 · 저배터리 절전 적용)",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pluginEnabled,
                            onCheckedChange = { checked ->
                                pluginEnabled = checked
                                WidgetPrefs.setPluginEnabled(context, commutePlugin.id, checked)
                                scope.launch {
                                    ModuWidget.syncAll(context)
                                    previewState = PluginRegistry.loadAllCached(context).firstOrNull()
                                }
                            }
                        )
                    }
                }
            }
        }

        // 4. 저장 및 즉시 조회 CTA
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
                scope.launch {
                    val results = PluginRegistry.refreshAll(context)
                    ModuWidget.syncAll(context)
                    previewState = PluginRegistry.loadAllCached(context).firstOrNull()
                    isLoading = false
                    val first = results.firstOrNull()
                    val msg = when {
                        first?.errorMessage != null -> "조회 오류: ${first.errorMessage}"
                        first != null -> "저장 완료! ${first.headerLabel} ${first.primaryValue}"
                        else -> "설정이 저장되었어요. 홈 화면에 Modu 출퇴근 위젯을 추가하세요."
                    }
                    onShowMessage(msg)
                }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Text("실시간 경로 조회 중...", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("저장 및 경로 즉시 조회", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CommuteLivePreviewCard(
    state: PluginCardState?,
    isConfigured: Boolean,
    homeName: String,
    workName: String
) {
    val isDark = isSystemInDarkTheme()
    val statusBg = if (isConfigured) {
        if (isDark) ModuColors.SuccessBgDark else ModuColors.SuccessBgLight
    } else {
        if (isDark) ModuColors.WarnBgDark else ModuColors.WarnBgLight
    }
    val statusFg = if (isConfigured) {
        if (isDark) ModuColors.SuccessFgDark else ModuColors.SuccessFgLight
    } else {
        if (isDark) ModuColors.WarnFgDark else ModuColors.WarnFgLight
    }

    val previewItems = if (state != null && state.items.size == 2) {
        state.items
    } else {
        listOf(
            PluginMetricItem(
                label = "$homeName → $workName",
                value = "--분",
                subText = "조회 전",
                badgeText = "대기",
                trafficLevel = TrafficLevel.UNKNOWN
            ),
            PluginMetricItem(
                label = "$workName → $homeName",
                value = "--분",
                subText = "조회 전",
                badgeText = "대기",
                trafficLevel = TrafficLevel.UNKNOWN
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "위젯 미리보기",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!state?.updatedAtText.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = state?.updatedAtText.orEmpty(),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isConfigured) "연동됨" else "설정 필요",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusFg
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                previewItems.forEach { item ->
                    val barColor = when (item.trafficLevel) {
                        TrafficLevel.SMOOTH -> if (isDark) ModuColors.SuccessFgDark else ModuColors.SuccessFgLight
                        TrafficLevel.MODERATE -> if (isDark) ModuColors.WarnFgDark else ModuColors.WarnFgLight
                        TrafficLevel.HEAVY -> if (isDark) ModuColors.DangerFgDark else ModuColors.DangerFgLight
                        TrafficLevel.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = item.badgeText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            Text(
                                text = item.value,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.subText,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

