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
        assertEquals("15분 전", AcademyAlarmLogic.formatAlarmLabel(15))
        assertEquals("1시간 전", AcademyAlarmLogic.formatAlarmLabel(60))
    }

    @Test
    fun `computeNextTriggerMillis schedules upcoming same-day or next-matching-day alarm`() {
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
            alarmMinutesBefore = 15
        )

        val triggerSameDay = AcademyAlarmLogic.computeNextTriggerMillis(entry, monday1400, tz)
        assertNotNull(triggerSameDay)
        val cal1 = Calendar.getInstance(tz).apply { timeInMillis = triggerSameDay!! }
        assertEquals(Calendar.MONDAY, cal1.get(Calendar.DAY_OF_WEEK))
        assertEquals(14, cal1.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal1.get(Calendar.MINUTE))

        // At 14:50 Monday, Monday 14:45 alarm already passed -> should schedule Wednesday 14:45
        val monday1450 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 14, 14, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val triggerNext = AcademyAlarmLogic.computeNextTriggerMillis(entry, monday1450, tz)
        assertNotNull(triggerNext)
        val cal2 = Calendar.getInstance(tz).apply { timeInMillis = triggerNext!! }
        assertEquals(Calendar.WEDNESDAY, cal2.get(Calendar.DAY_OF_WEEK))
        assertEquals(14, cal2.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal2.get(Calendar.MINUTE))

        // Disabled alarm returns null
        assertNull(AcademyAlarmLogic.computeNextTriggerMillis(entry.copy(alarmMinutesBefore = null), monday1400, tz))
    }
}

