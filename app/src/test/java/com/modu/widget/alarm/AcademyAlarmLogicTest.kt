package com.modu.widget.alarm

import com.modu.widget.data.AcademyDay
import com.modu.widget.data.AcademyEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AcademyAlarmLogicTest {

    @Test
    fun `formatAlarmLabel formats presets cleanly`() {
        assertEquals("꺼짐", AcademyAlarmLogic.formatAlarmLabel(null))
        assertEquals("정각", AcademyAlarmLogic.formatAlarmLabel(0))
        assertEquals("5분 전", AcademyAlarmLogic.formatAlarmLabel(5))
        assertEquals("15분 전", AcademyAlarmLogic.formatAlarmLabel(15))
        assertEquals("1시간 전", AcademyAlarmLogic.formatAlarmLabel(60))
    }

    @Test
    fun `computeNextTriggerMillis schedules start and end pickup alarms independently`() {
        val tz = TimeZone.getTimeZone("Asia/Seoul")
        // 2026-12-14 is Monday
        val monday1400 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 14, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val entry = AcademyEntry(
            id = "e1",
            childId = "c1",
            academyName = "영어",
            days = setOf(AcademyDay.MON, AcademyDay.WED),
            startTime = "15:00",
            endTime = "16:00",
            alarmMinutesBefore = 15,
            endAlarmMinutesBefore = 10
        )

        // Start alarm: Monday 14:45
        val startTrigger = AcademyAlarmLogic.computeNextTriggerMillis(entry, AcademyAlarmType.START, monday1400, tz)
        assertNotNull(startTrigger)
        val calStart = Calendar.getInstance(tz).apply { timeInMillis = startTrigger!! }
        assertEquals(Calendar.MONDAY, calStart.get(Calendar.DAY_OF_WEEK))
        assertEquals(14, calStart.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, calStart.get(Calendar.MINUTE))

        // End pickup alarm: Monday 15:50 (10 minutes before 16:00)
        val endTrigger = AcademyAlarmLogic.computeNextTriggerMillis(entry, AcademyAlarmType.END, monday1400, tz)
        assertNotNull(endTrigger)
        val calEnd = Calendar.getInstance(tz).apply { timeInMillis = endTrigger!! }
        assertEquals(Calendar.MONDAY, calEnd.get(Calendar.DAY_OF_WEEK))
        assertEquals(15, calEnd.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, calEnd.get(Calendar.MINUTE))

        // At 15:55 Monday, Monday pickup alarm already passed -> schedules Wednesday 15:50
        val monday1555 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 14, 15, 55, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextEnd = AcademyAlarmLogic.computeNextTriggerMillis(entry, AcademyAlarmType.END, monday1555, tz)
        assertNotNull(nextEnd)
        val calNextEnd = Calendar.getInstance(tz).apply { timeInMillis = nextEnd!! }
        assertEquals(Calendar.WEDNESDAY, calNextEnd.get(Calendar.DAY_OF_WEEK))
        assertEquals(15, calNextEnd.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, calNextEnd.get(Calendar.MINUTE))

        // Disabled alarms return null
        assertNull(
            AcademyAlarmLogic.computeNextTriggerMillis(
                entry.copy(alarmMinutesBefore = null),
                AcademyAlarmType.START,
                monday1400,
                tz
            )
        )
        assertNull(
            AcademyAlarmLogic.computeNextTriggerMillis(
                entry.copy(endAlarmMinutesBefore = null),
                AcademyAlarmType.END,
                monday1400,
                tz
            )
        )
    }
}
