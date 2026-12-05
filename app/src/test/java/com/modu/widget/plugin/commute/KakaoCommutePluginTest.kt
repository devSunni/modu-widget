package com.modu.widget.plugin.commute

import com.modu.widget.plugin.TrafficLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class KakaoCommutePluginTest {

    @Test
    fun `formatDuration formats minutes and hours cleanly`() {
        assertEquals("1분", KakaoCommutePlugin.formatDuration(20))
        assertEquals("28분", KakaoCommutePlugin.formatDuration(28 * 60))
        assertEquals("1시간", KakaoCommutePlugin.formatDuration(60 * 60))
        assertEquals("1시간 15분", KakaoCommutePlugin.formatDuration(75 * 60))
    }

    @Test
    fun `classifyTraffic determines traffic level from average speed`() {
        // 40 km in 1 hour -> 40 km/h -> SMOOTH
        assertEquals(TrafficLevel.SMOOTH, KakaoCommutePlugin.classifyTraffic(3600, 40_000))
        // 25 km in 1 hour -> 25 km/h -> MODERATE
        assertEquals(TrafficLevel.MODERATE, KakaoCommutePlugin.classifyTraffic(3600, 25_000))
        // 12 km in 1 hour -> 12 km/h -> HEAVY
        assertEquals(TrafficLevel.HEAVY, KakaoCommutePlugin.classifyTraffic(3600, 12_000))
        // Invalid values -> UNKNOWN
        assertEquals(TrafficLevel.UNKNOWN, KakaoCommutePlugin.classifyTraffic(0, 10_000))
    }
}

