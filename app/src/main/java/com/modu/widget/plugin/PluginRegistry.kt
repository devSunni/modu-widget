package com.modu.widget.plugin

import android.content.Context
import com.modu.widget.data.WidgetPrefs
import com.modu.widget.plugin.commute.KakaoCommutePlugin

object PluginRegistry {
    /**
     * 플러그인 목록: 날씨, 일정, 주식 등 새 플러그인을 만든 뒤 여기에 추가하세요.
     */
    val allPlugins: List<WidgetPlugin> = listOf(
        KakaoCommutePlugin()
    )

    fun enabledPlugins(context: Context): List<WidgetPlugin> {
        return allPlugins.filter { WidgetPrefs.isPluginEnabled(context, it.id, true) }
    }

    suspend fun refreshAll(context: Context): List<PluginCardState> {
        return enabledPlugins(context).map { it.refresh(context) }
    }

    fun loadAllCached(context: Context): List<PluginCardState> {
        return enabledPlugins(context).map { it.loadCachedState(context) }
    }
}
