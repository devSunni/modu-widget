package com.modu.widget.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import com.modu.widget.data.CommuteConfig
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.widget.ModuWidget
import com.modu.widget.worker.WidgetUpdateWorker
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WidgetUpdateWorker.schedule(this)
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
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

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Modu Widget",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "플러그인 기반 홈 화면 위젯 설정",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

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
                            "저장 완료! 홈 화면에서 Modu Widget을 추가하세요."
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
}
