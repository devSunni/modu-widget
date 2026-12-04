package com.modu.widget.plugin

import android.content.Context
import android.content.Intent

enum class TrafficLevel(val label: String) {
    SMOOTH("원활"),
    MODERATE("서행"),
    HEAVY("정체"),
    UNKNOWN("대기")
}

data class PluginMetricItem(
    val label: String,
    val value: String,
    val subText: String,
    val badgeText: String,
    val trafficLevel: TrafficLevel = TrafficLevel.UNKNOWN,
    val actionHint: String? = null,
    val clickIntent: Intent? = null
)

data class PluginCardState(
    val pluginId: String,
    val headerTitle: String,
    val updatedAtText: String = "",
    val errorMessage: String? = null,
    val items: List<PluginMetricItem> = emptyList()
) {
    val headerLabel: String get() = items.firstOrNull()?.label ?: headerTitle
    val primaryValue: String get() = items.firstOrNull()?.value ?: "--"
    val primarySubText: String get() = items.firstOrNull()?.subText ?: ""
}

interface WidgetPlugin {
    val id: String
    val displayName: String
    val description: String

    suspend fun refresh(context: Context): PluginCardState
    fun loadCachedState(context: Context): PluginCardState
}
