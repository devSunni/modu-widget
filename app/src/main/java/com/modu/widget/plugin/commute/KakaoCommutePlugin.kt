package com.modu.widget.plugin.commute

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.modu.widget.data.CommuteConfig
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.PluginCardState
import com.modu.widget.plugin.PluginMetricItem
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.plugin.WidgetPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.round

private data class RouteResult(
    val durationSec: Int,
    val distanceMeters: Int
)

class KakaoCommutePlugin : WidgetPlugin {
    override val id: String = "kakao_commute"
    override val displayName: String = "카카오내비 출퇴근"
    override val description: String = "집 ↔ 회사 실시간 자동차 소요시간 및 예상 도착 시각"

    private val client: OkHttpClient get() = sharedClient

    override suspend fun refresh(context: Context): PluginCardState = withContext(Dispatchers.IO) {
        val config = WidgetPrefs.getCommuteConfig(context)
        if (!config.isReady) return@withContext unconfiguredState()

        try {
            val toWork = fetchDirections(
                apiKey = config.kakaoRestApiKey,
                originLng = config.homeLng,
                originLat = config.homeLat,
                destLng = config.workLng,
                destLat = config.workLat
            )
            val toHome = fetchDirections(
                apiKey = config.kakaoRestApiKey,
                originLng = config.workLng,
                originLat = config.workLat,
                destLng = config.homeLng,
                destLat = config.homeLat
            )

            val cache = JSONObject().apply {
                put("toWorkSec", toWork.durationSec)
                put("toWorkMeters", toWork.distanceMeters)
                put("toHomeSec", toHome.durationSec)
                put("toHomeMeters", toHome.distanceMeters)
                put("updatedAt", System.currentTimeMillis())
            }
            WidgetPrefs.savePluginCache(context, id, cache)
            buildStateFromCache(config, cache)
        } catch (e: Exception) {
            val cached = WidgetPrefs.getPluginCache(context, id)
            if (cached != null) {
                buildStateFromCache(config, cached).copy(errorMessage = "갱신 실패 · 캐시 표시")
            } else {
                PluginCardState(
                    pluginId = id,
                    headerTitle = "출퇴근",
                    errorMessage = e.message ?: "네트워크 오류",
                    items = listOf(
                        PluginMetricItem(
                            label = "${config.homeName} ↔ ${config.workName}",
                            value = "--분",
                            subText = e.message ?: "네트워크 오류",
                            badgeText = "오류"
                        )
                    )
                )
            }
        }
    }

    override fun loadCachedState(context: Context): PluginCardState {
        val config = WidgetPrefs.getCommuteConfig(context)
        if (!config.isReady) return unconfiguredState()
        val cached = WidgetPrefs.getPluginCache(context, id) ?: return PluginCardState(
            pluginId = id,
            headerTitle = "출퇴근",
            items = listOf(
                PluginMetricItem(
                    label = "${config.homeName} ↔ ${config.workName}",
                    value = "--분",
                    subText = "새로고침을 눌러 조회하세요",
                    badgeText = "대기"
                )
            )
        )
        return buildStateFromCache(config, cached)
    }

    private fun fetchDirections(
        apiKey: String,
        originLng: String,
        originLat: String,
        destLng: String,
        destLat: String
    ): RouteResult {
        val url = "https://apis-navi.kakaomobility.com/v1/directions" +
            "?origin=$originLng,$originLat" +
            "&destination=$destLng,$destLat" +
            "&priority=RECOMMEND"

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "KakaoAK $apiKey")
            .addHeader("Content-Type", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("API 오류 (${response.code})")
            val routes = JSONObject(body).getJSONArray("routes")
            if (routes.length() == 0) throw IllegalStateException("경로를 찾을 수 없음")
            val firstRoute = routes.getJSONObject(0)
            if (firstRoute.optInt("result_code", 0) != 0) {
                throw IllegalStateException(firstRoute.optString("result_msg", "경로 탐색 실패"))
            }
            val summary = firstRoute.getJSONObject("summary")
            return RouteResult(
                durationSec = summary.getInt("duration"),
                distanceMeters = summary.getInt("distance")
            )
        }
    }

    private fun buildStateFromCache(config: CommuteConfig, cache: JSONObject): PluginCardState {
        val updatedAt = cache.optLong("updatedAt", System.currentTimeMillis())
        val timeFmt = SimpleDateFormat("HH:mm", Locale.KOREA)

        val toWorkItem = buildRouteItem(
            label = "${config.homeName} → ${config.workName}",
            durationSec = cache.optInt("toWorkSec", 0),
            distanceMeters = cache.optInt("toWorkMeters", 0),
            updatedAt = updatedAt,
            destName = config.workName,
            destLat = config.workLat,
            destLng = config.workLng,
            timeFmt = timeFmt
        )

        val toHomeItem = buildRouteItem(
            label = "${config.workName} → ${config.homeName}",
            durationSec = cache.optInt("toHomeSec", 0),
            distanceMeters = cache.optInt("toHomeMeters", 0),
            updatedAt = updatedAt,
            destName = config.homeName,
            destLat = config.homeLat,
            destLng = config.homeLng,
            timeFmt = timeFmt
        )

        return PluginCardState(
            pluginId = id,
            headerTitle = "출퇴근",
            updatedAtText = "${timeFmt.format(Date(updatedAt))} 기준",
            items = listOf(toWorkItem, toHomeItem)
        )
    }

    private fun buildRouteItem(
        label: String,
        durationSec: Int,
        distanceMeters: Int,
        updatedAt: Long,
        destName: String,
        destLat: String,
        destLng: String,
        timeFmt: SimpleDateFormat
    ): PluginMetricItem {
        val durationText = formatDuration(durationSec)
        val km = String.format(Locale.KOREA, "%.1fkm", distanceMeters / 1000.0)
        val etaText = timeFmt.format(Date(updatedAt + durationSec * 1000L))
        val trafficLevel = classifyTraffic(durationSec, distanceMeters)

        val naviIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("kakaonavi://navigate?name=${Uri.encode(destName)}&x=$destLng&y=$destLat&coord_type=wgs84")
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        return PluginMetricItem(
            label = label,
            value = durationText,
            subText = "$etaText 도착 · $km",
            badgeText = trafficLevel.label,
            trafficLevel = trafficLevel,
            actionHint = "내비 ↗",
            clickIntent = naviIntent
        )
    }

    companion object {
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }

        fun formatDuration(durationSec: Int): String {
            val mins = round(durationSec / 60.0).toInt().coerceAtLeast(1)
            return if (mins >= 60) {
                val hours = mins / 60
                val rem = mins % 60
                if (rem == 0) "${hours}시간" else "${hours}시간 ${rem}분"
            } else {
                "${mins}분"
            }
        }

        fun classifyTraffic(durationSec: Int, distanceMeters: Int): TrafficLevel {
            if (durationSec <= 0 || distanceMeters <= 0) return TrafficLevel.UNKNOWN
            val avgSpeedKmh = (distanceMeters / 1000.0) / (durationSec / 3600.0)
            return when {
                avgSpeedKmh >= 35.0 -> TrafficLevel.SMOOTH
                avgSpeedKmh >= 20.0 -> TrafficLevel.MODERATE
                else -> TrafficLevel.HEAVY
            }
        }
    }

    private fun unconfiguredState() = PluginCardState(
        pluginId = id,
        headerTitle = "출퇴근",
        items = listOf(
            PluginMetricItem(
                label = "카카오내비 출퇴근",
                value = "설정 필요",
                subText = "우측 상단 ⚙를 눌러 API 키와 좌표를 입력하세요",
                badgeText = "미설정"
            )
        )
    )
}
