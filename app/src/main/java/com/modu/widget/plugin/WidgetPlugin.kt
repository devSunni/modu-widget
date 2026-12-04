package com.modu.widget.plugin

import android.content.Context
import android.content.Intent

enum class TrafficLevel(val label: String) {
    SMOOTH("원활"),
    MODERATE("서행"),
    HEAVY("정체"),
    UNKNOWN("대기")
}

data class PluginCardState(
    val pluginId: String,
    val headerLabel: String,
    val primaryValue: String,
    val primarySubText: String,
    val badgeText: String,
    val trafficLevel: TrafficLevel = TrafficLevel.UNKNOWN,
    val secondaryLabel: String? = null,
    val secondaryValue: String? = null,
    val updatedAtText: String = "",
    val errorMessage: String? = null,
    val clickIntent: Intent? = null
)

/**
 * 새로운 위젯 기능을 추가할 때 이 인터페이스를 구현하고
 * PluginRegistry에 1줄만 등록하면 위젯 호스트 셸에 자동 연동됩니다.
 */
interface WidgetPlugin {
    val id: String
    val displayName: String
    val description: String

    /** 네트워크/로컬에서 최신 데이터를 조회해 캐시에 저장 */
    suspend fun refresh(context: Context): PluginCardState

    /** 위젯 렌더링 시 캐시된 최신 상태를 즉시 반환 */
    fun loadCachedState(context: Context): PluginCardState
}
