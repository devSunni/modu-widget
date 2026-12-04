package com.modu.widget.data

import android.content.Context
import org.json.JSONObject

data class CommuteConfig(
    val kakaoRestApiKey: String = "",
    val homeName: String = "집",
    val homeLat: String = "",
    val homeLng: String = "",
    val workName: String = "회사",
    val workLat: String = "",
    val workLng: String = ""
) {
    val isReady: Boolean
        get() = kakaoRestApiKey.isNotBlank() &&
            homeLat.toDoubleOrNull() != null &&
            homeLng.toDoubleOrNull() != null &&
            workLat.toDoubleOrNull() != null &&
            workLng.toDoubleOrNull() != null
}

object WidgetPrefs {
    private const val PREF_NAME = "modu_widget_prefs"
    private const val KEY_API = "kakao_rest_api_key"
    private const val KEY_HOME_NAME = "home_name"
    private const val KEY_HOME_LAT = "home_lat"
    private const val KEY_HOME_LNG = "home_lng"
    private const val KEY_WORK_NAME = "work_name"
    private const val KEY_WORK_LAT = "work_lat"
    private const val KEY_WORK_LNG = "work_lng"
    private const val KEY_PLUGIN_CACHE_PREFIX = "plugin_cache_"
    private const val KEY_PLUGIN_ENABLED_PREFIX = "plugin_enabled_"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun saveCommuteConfig(context: Context, config: CommuteConfig) {
        prefs(context).edit()
            .putString(KEY_API, config.kakaoRestApiKey.trim())
            .putString(KEY_HOME_NAME, config.homeName.trim().ifEmpty { "집" })
            .putString(KEY_HOME_LAT, config.homeLat.trim())
            .putString(KEY_HOME_LNG, config.homeLng.trim())
            .putString(KEY_WORK_NAME, config.workName.trim().ifEmpty { "회사" })
            .putString(KEY_WORK_LAT, config.workLat.trim())
            .putString(KEY_WORK_LNG, config.workLng.trim())
            .apply()
    }

    fun getCommuteConfig(context: Context): CommuteConfig {
        val p = prefs(context)
        return CommuteConfig(
            kakaoRestApiKey = p.getString(KEY_API, "") ?: "",
            homeName = p.getString(KEY_HOME_NAME, "집") ?: "집",
            homeLat = p.getString(KEY_HOME_LAT, "") ?: "",
            homeLng = p.getString(KEY_HOME_LNG, "") ?: "",
            workName = p.getString(KEY_WORK_NAME, "회사") ?: "회사",
            workLat = p.getString(KEY_WORK_LAT, "") ?: "",
            workLng = p.getString(KEY_WORK_LNG, "") ?: ""
        )
    }

    fun isPluginEnabled(context: Context, pluginId: String, defaultEnabled: Boolean = true): Boolean {
        return prefs(context).getBoolean(KEY_PLUGIN_ENABLED_PREFIX + pluginId, defaultEnabled)
    }

    fun setPluginEnabled(context: Context, pluginId: String, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PLUGIN_ENABLED_PREFIX + pluginId, enabled).apply()
    }

    fun savePluginCache(context: Context, pluginId: String, json: JSONObject) {
        prefs(context).edit().putString(KEY_PLUGIN_CACHE_PREFIX + pluginId, json.toString()).apply()
    }

    fun getPluginCache(context: Context, pluginId: String): JSONObject? {
        val raw = prefs(context).getString(KEY_PLUGIN_CACHE_PREFIX + pluginId, null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }
}
