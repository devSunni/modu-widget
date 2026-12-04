package com.modu.widget.plugin.commute

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.modu.widget.data.CommuteConfig
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.PluginCardState
import com.modu.widget.plugin.TrafficLevel
import com.modu.widget.plugin.WidgetPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class RouteResult(
    val durationSec: Int,
    val distanceMeters: Int
)

class KakaoCommutePlugin : WidgetPlugin {
    override val id: String = "kakao_commute"
    override val displayName: String = "카카오내비 출퇴근"
    override val description: String = "집 ↔ 회사 실시간 자동차 소요시간 및 예상 도착 시각"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    override suspend fun refresh(context: Context): PluginCardState = withContext(Dispatchers.IO) {
        val config = WidgetPrefs.getCommuteConfig(context)
        if (!config.isReady) {
            return@withContext unconfiguredState()
        }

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

            val now = System.currentTimeMillis()
            val cache = JSONObject().apply {
                put("toWorkSec", toWork.durationSec)
                put("toWorkMeters", toWork.distanceMeters)
                put("toHomeSec", toHome.durationSec)
                put("toHomeMeters", toHome.distanceMeters)
                put("updatedAt", now)
            }
            WidgetPrefs.savePluginCache(context, id, cache)
            buildStateFromCache(config, cache)
        } catch (e: Exception) {
            val cached = WidgetPrefs.getPluginCache(context, id)
            if (cached != null) {
                buildStateFromCache(config, cached).copy(
                    errorMessage = "갱신 실패 · 캐시 표시"
                )
            } else {
                PluginCardState(
                    pluginId = id,
                    headerLabel = "${config.homeName} ↔ ${config.workName}",
                    primaryValue = "--분",
                    primarySubText = e.message ?: "네트워크 오류",
                    badgeText = "오류",
                    trafficLevel = TrafficLevel.UNKNOWN,
                    errorMessage = e.message
                )
            }
        }
    }

    override fun loadCachedState(context: Context): PluginCardState {
        val config = WidgetPrefs.getCommuteConfig(context)
        if (!config.isReady) return unconfiguredState()
        val cached = WidgetPrefs.getPluginCache(context, id) ?: return PluginCardState(
            pluginId = id,
            headerLabel = "${config.homeName} ↔ ${config.workName}",
            primaryValue = "--분",
            primarySubText = "새로고침을 눌러 조회하세요",
            badgeText = "대기",
            trafficLevel = TrafficLevel.UNKNOWN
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
            if (!response.isSuccessful) {
                throw IllegalStateException("API 오류 (${response.code})")
            }
            val json = JSONObject(body)
            val routes = json.getJSONArray("routes")
            if (routes.length() == 0) {
                throw IllegalStateException("경로를 찾을 수 없음")
            }
            val firstRoute = routes.getJSONObject(0)
            val resultCode = firstRoute.optInt("result_code", 0)
            if (resultCode != 0) {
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
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isMorning = hour in 4..13

        val toWorkSec = cache.optInt("toWorkSec", 0)
        val toWorkMeters = cache.optInt("toWorkMeters", 0)
        val toHomeSec = cache.optInt("toHomeSec", 0)
        val toHomeMeters = cache.optInt("toHomeMeters", 0)
        val updatedAt = cache.optLong("updatedAt", System.currentTimeMillis())

        val primarySec = if (isMorning) toWorkSec else toHomeSec
        val primaryMeters = if (isMorning) toWorkMeters else toHomeMeters
        val secondarySec = if (isMorning) toHomeSec else toWorkSec

        val primaryLabel = if (isMorning) {
            "${config.homeName} → ${config.workName}"
        } else {
            "${config.workName} → ${config.homeName}"
        }
        val secondaryLabel = if (isMorning) {
            "${config.workName} → ${config.homeName}"
        } else {
            "${config.homeName} → ${config.workName}"
        }

        val primaryMins = (primarySec / 60.0).let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
        val secondaryMins = (secondarySec / 60.0).let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
        val km = String.format(Locale.KOREA, "%.1fkm", primaryMeters / 1000.0)

        val timeFmt = SimpleDateFormat("HH:mm", Locale.KOREA)
        val etaText = timeFmt.format(Date(updatedAt + primarySec * 1000L))
        val updatedText = timeFmt.format(Date(updatedAt))

        // 평균 주행 속도(km/h) 기반 혼잡도 추정
        val avgSpeedKmh = if (primarySec > 0) (primaryMeters / 1000.0) / (primarySec / 3600.0) else 30.0
        val trafficLevel = when {
            avgSpeedKmh >= 35.0 -> TrafficLevel.SMOOTH
            avgSpeedKmh >= 20.0 -> TrafficLevel.MODERATE
            else -> TrafficLevel.HEAVY
        }

        val destName = if (isMorning) config.workName else config.homeName
        val destLat = if (isMorning) config.workLat else config.homeLat
        val destLng = if (isMorning) config.workLng else config.homeLng
        val naviIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("kakaonavi://navigate?name=${Uri.encode(destName)}&x=$destLng&y=$destLat&coord_type=wgs84")
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        return PluginCardState(
            pluginId = id,
            headerLabel = primaryLabel,
            primaryValue = "${primaryMins}분",
            primarySubText = "$etaText 도착 · $km",
            badgeText = trafficLevel.label,
            trafficLevel = trafficLevel,
            secondaryLabel = secondaryLabel,
            secondaryValue = "${secondaryMins}분",
            updatedAtText = "$updatedText 기준",
            clickIntent = naviIntent
        )
    }

    private fun unconfiguredState() = PluginCardState(
        pluginId = id,
        headerLabel = "카카오내비 출퇴근",
        primaryValue = "설정 필요",
        primarySubText = "앱을 열어 API 키와 좌표를 입력하세요",
        badgeText = "미설정",
        trafficLevel = TrafficLevel.UNKNOWN
    )
}
