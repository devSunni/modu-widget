package com.modu.widget.worker

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryRefreshPolicyTest {

    @Test
    fun `quiet hours span 23 00 through 05 59`() {
        assertTrue(BatteryRefreshPolicy.isQuietHours(23))
        assertTrue(BatteryRefreshPolicy.isQuietHours(0))
        assertTrue(BatteryRefreshPolicy.isQuietHours(3))
        assertTrue(BatteryRefreshPolicy.isQuietHours(5))
        assertFalse(BatteryRefreshPolicy.isQuietHours(6))
        assertFalse(BatteryRefreshPolicy.isQuietHours(12))
        assertFalse(BatteryRefreshPolicy.isQuietHours(22))
    }

    @Test
    fun `refresh only runs when widget is placed and outside quiet hours`() {
        assertTrue(BatteryRefreshPolicy.shouldRefreshCommute(hourOfDay = 8, hasCommuteWidget = true))
        assertFalse(BatteryRefreshPolicy.shouldRefreshCommute(hourOfDay = 8, hasCommuteWidget = false))
        assertFalse(BatteryRefreshPolicy.shouldRefreshCommute(hourOfDay = 2, hasCommuteWidget = true))

        assertTrue(BatteryRefreshPolicy.shouldRefreshAcademy(hourOfDay = 15, hasAcademyWidget = true))
        assertFalse(BatteryRefreshPolicy.shouldRefreshAcademy(hourOfDay = 15, hasAcademyWidget = false))
        assertFalse(BatteryRefreshPolicy.shouldRefreshAcademy(hourOfDay = 23, hasAcademyWidget = true))
    }
}

