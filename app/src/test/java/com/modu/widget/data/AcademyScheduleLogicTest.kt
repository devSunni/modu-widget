package com.modu.widget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AcademyScheduleLogicTest {

    @Test
    fun `academy days cover Monday through Saturday and Sunday falls back to Monday`() {
        assertEquals(6, AcademyDay.allDays.size)
        assertEquals(listOf("월", "화", "수", "목", "금", "토"), AcademyDay.allDays.map { it.shortLabel })
        assertEquals(AcademyDay.MON, AcademyDay.fromCalendarDayOfWeek(Calendar.MONDAY))
        assertEquals(AcademyDay.SAT, AcademyDay.fromCalendarDayOfWeek(Calendar.SATURDAY))
        assertEquals(AcademyDay.MON, AcademyDay.fromCalendarDayOfWeek(Calendar.SUNDAY))
        assertTrue(AcademyDay.isSunday(Calendar.SUNDAY))
        assertFalse(AcademyDay.isSunday(Calendar.SATURDAY))
    }

    @Test
    fun `parseTimeToMinutes and normalizeTime validate HH mm strictly`() {
        assertEquals(930, AcademyScheduleLogic.parseTimeToMinutes("15:30"))
        assertEquals("09:05", AcademyScheduleLogic.normalizeTime("9:5"))
        assertNull(AcademyScheduleLogic.parseTimeToMinutes("24:00"))
        assertNull(AcademyScheduleLogic.parseTimeToMinutes("12:60"))
        assertNull(AcademyScheduleLogic.parseTimeToMinutes("abc"))
        assertEquals("15:50", AcademyScheduleLogic.addMinutesToTime("15:00", 50))
        assertEquals("16:30", AcademyScheduleLogic.addMinutesToTime("15:00", 90))
        assertEquals("23:59", AcademyScheduleLogic.addMinutesToTime("23:30", 60))
    }

    @Test
    fun `resolveForDay filters by day and child and sorts by start time`() {
        val child1 = ChildProfile(id = "c1", name = "첫째", colorIndex = 0)
        val child2 = ChildProfile(id = "c2", name = "둘째", colorIndex = 1)
        val entries = listOf(
            AcademyEntry(
                id = "e1",
                childId = "c1",
                academyName = "영어",
                days = setOf(AcademyDay.MON, AcademyDay.WED, AcademyDay.FRI),
                startTime = "16:30",
                endTime = "17:30",
                memo = "셔틀 16:15"
            ),
            AcademyEntry(
                id = "e2",
                childId = "c2",
                academyName = "태권도",
                days = setOf(AcademyDay.MON, AcademyDay.TUE, AcademyDay.THU),
                startTime = "15:00",
                endTime = "16:00"
            ),
            AcademyEntry(
                id = "e3",
                childId = "c1",
                academyName = "수영",
                days = setOf(AcademyDay.SAT),
                startTime = "10:00",
                endTime = "11:00"
            )
        )

        val mondayAll = AcademyScheduleLogic.resolveForDay(
            children = listOf(child1, child2),
            entries = entries,
            day = AcademyDay.MON,
            isToday = true,
            nowMinutes = 15 * 60 + 15 // 15:15
        )
        assertEquals(2, mondayAll.size)
        assertEquals("태권도", mondayAll[0].entry.academyName)
        assertEquals(ScheduleStatus.IN_PROGRESS, mondayAll[0].status)
        assertEquals("진행 중", mondayAll[0].statusBadge)

        assertEquals("영어", mondayAll[1].entry.academyName)
        assertEquals(ScheduleStatus.UPCOMING, mondayAll[1].status)
        assertEquals("1시간 15분", mondayAll[1].statusBadge)

        val mondayChild1Only = AcademyScheduleLogic.resolveForDay(
            children = listOf(child1, child2),
            entries = entries,
            day = AcademyDay.MON,
            childFilterId = "c1"
        )
        assertEquals(1, mondayChild1Only.size)
        assertEquals("영어", mondayChild1Only[0].entry.academyName)
        assertEquals(ScheduleStatus.OTHER_DAY, mondayChild1Only[0].status)
        assertEquals("", mondayChild1Only[0].statusBadge)
    }

    @Test
    fun `computeStatusAndBadge handles upcoming soon and done`() {
        val soon = AcademyScheduleLogic.computeStatusAndBadge(
            startMinutes = 15 * 60,
            endMinutes = 16 * 60,
            isToday = true,
            nowMinutes = 14 * 60 + 40
        )
        assertEquals(ScheduleStatus.UPCOMING_SOON, soon.first)
        assertEquals("20분 후", soon.second)

        val exactHour = AcademyScheduleLogic.computeStatusAndBadge(
            startMinutes = 16 * 60,
            endMinutes = 17 * 60,
            isToday = true,
            nowMinutes = 14 * 60
        )
        assertEquals(ScheduleStatus.UPCOMING, exactHour.first)
        assertEquals("2시간 후", exactHour.second)

        val done = AcademyScheduleLogic.computeStatusAndBadge(
            startMinutes = 15 * 60,
            endMinutes = 16 * 60,
            isToday = true,
            nowMinutes = 16 * 60
        )
        assertEquals(ScheduleStatus.DONE, done.first)
        assertEquals("완료", done.second)
    }

    @Test
    fun `json encode and decode round-trips children and entries safely`() {
        val children = listOf(
            ChildProfile("c1", "민수", 0),
            ChildProfile("c2", "지유", 2)
        )
        val entries = listOf(
            AcademyEntry(
                id = "e1",
                childId = "c1",
                academyName = "피아노",
                days = setOf(AcademyDay.TUE, AcademyDay.THU, AcademyDay.SAT),
                startTime = "14:00",
                endTime = "15:00",
                memo = "악보 챙기기"
            )
        )

        val decodedChildren = AcademyScheduleLogic.decodeChildren(AcademyScheduleLogic.encodeChildren(children))
        val decodedEntries = AcademyScheduleLogic.decodeEntries(AcademyScheduleLogic.encodeEntries(entries))

        assertEquals(children, decodedChildren)
        assertEquals(entries, decodedEntries)
        assertTrue(AcademyScheduleLogic.decodeChildren("not-json").isEmpty())
        assertTrue(AcademyScheduleLogic.decodeEntries(null).isEmpty())
    }

    @Test
    fun `backup json export and import preserves all children and entries and rejects invalid input`() {
        val children = listOf(
            ChildProfile("c1", "지민", 0),
            ChildProfile("c2", "서준", 1)
        )
        val entries = listOf(
            AcademyEntry(
                id = "e1",
                childId = "c1",
                academyName = "영어",
                days = setOf(AcademyDay.MON, AcademyDay.WED, AcademyDay.FRI),
                startTime = "15:00",
                endTime = "16:00",
                memo = "셔틀 14:45"
            ),
            AcademyEntry(
                id = "e2",
                childId = "c2",
                academyName = "태권도",
                days = setOf(AcademyDay.TUE, AcademyDay.THU, AcademyDay.SAT),
                startTime = "16:30",
                endTime = "17:30"
            )
        )

        val backup = AcademyScheduleLogic.exportBackupJson(children, entries)
        val restored = AcademyScheduleLogic.importBackupJson(backup)
        assertEquals(children to entries, restored)
        assertNull(AcademyScheduleLogic.importBackupJson(""))
        assertNull(AcademyScheduleLogic.importBackupJson("{bad json"))
        assertNull(AcademyScheduleLogic.importBackupJson("""{"version":1}"""))
    }
}

