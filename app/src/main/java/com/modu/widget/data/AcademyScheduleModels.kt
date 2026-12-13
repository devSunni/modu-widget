package com.modu.widget.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class AcademyDay(
    val code: Int,
    val shortLabel: String,
    val fullLabel: String,
    val calendarDayOfWeek: Int
) {
    MON(1, "월", "월요일", Calendar.MONDAY),
    TUE(2, "화", "화요일", Calendar.TUESDAY),
    WED(3, "수", "수요일", Calendar.WEDNESDAY),
    THU(4, "목", "목요일", Calendar.THURSDAY),
    FRI(5, "금", "금요일", Calendar.FRIDAY),
    SAT(6, "토", "토요일", Calendar.SATURDAY);

    companion object {
        val allDays: List<AcademyDay> = entries

        fun fromCode(code: Int): AcademyDay? = entries.firstOrNull { it.code == code }

        fun fromCalendarDayOfWeek(calendarDayOfWeek: Int): AcademyDay {
            return entries.firstOrNull { it.calendarDayOfWeek == calendarDayOfWeek } ?: MON
        }

        fun isSunday(calendarDayOfWeek: Int): Boolean = calendarDayOfWeek == Calendar.SUNDAY
    }
}

data class ChildColorPalette(
    val name: String,
    val accentLight: Long,
    val accentDark: Long,
    val badgeBgLight: Long,
    val badgeBgDark: Long,
    val badgeFgLight: Long,
    val badgeFgDark: Long
)

object ChildColorPalettes {
    val palettes: List<ChildColorPalette> = listOf(
        ChildColorPalette(
            name = "블루",
            accentLight = 0xFF3182F6,
            accentDark = 0xFF60A5FA,
            badgeBgLight = 0xFFEBF3FE,
            badgeBgDark = 0xFF172A45,
            badgeFgLight = 0xFF1B64DA,
            badgeFgDark = 0xFF93C5FD
        ),
        ChildColorPalette(
            name = "코랄",
            accentLight = 0xFFF04452,
            accentDark = 0xFFFB7185,
            badgeBgLight = 0xFFFEECEE,
            badgeBgDark = 0xFF3B1519,
            badgeFgLight = 0xFFD92D3E,
            badgeFgDark = 0xFFFDA4AF
        ),
        ChildColorPalette(
            name = "민트",
            accentLight = 0xFF10B981,
            accentDark = 0xFF34D399,
            badgeBgLight = 0xFFE6F9F2,
            badgeBgDark = 0xFF0F3326,
            badgeFgLight = 0xFF059669,
            badgeFgDark = 0xFF6EE7B7
        ),
        ChildColorPalette(
            name = "앰버",
            accentLight = 0xFFF59E0B,
            accentDark = 0xFFFBBF24,
            badgeBgLight = 0xFFFEF6E4,
            badgeBgDark = 0xFF38260E,
            badgeFgLight = 0xFFB45309,
            badgeFgDark = 0xFFFDE68A
        ),
        ChildColorPalette(
            name = "퍼플",
            accentLight = 0xFF8B5CF6,
            accentDark = 0xFFA78BFA,
            badgeBgLight = 0xFFF2EDFE,
            badgeBgDark = 0xFF281C45,
            badgeFgLight = 0xFF6D28D9,
            badgeFgDark = 0xFFC4B5FD
        ),
        ChildColorPalette(
            name = "틸",
            accentLight = 0xFF14B8A6,
            accentDark = 0xFF2DD4BF,
            badgeBgLight = 0xFFE6FAF8,
            badgeBgDark = 0xFF0F3330,
            badgeFgLight = 0xFF0F766E,
            badgeFgDark = 0xFF5EEAD4
        )
    )

    fun get(index: Int): ChildColorPalette {
        if (palettes.isEmpty()) error("No color palettes configured")
        val safeIdx = ((index % palettes.size) + palettes.size) % palettes.size
        return palettes[safeIdx]
    }
}

data class ChildProfile(
    val id: String,
    val name: String,
    val colorIndex: Int = 0
)

data class AcademyEntry(
    val id: String,
    val childId: String,
    val academyName: String,
    val days: Set<AcademyDay>,
    val startTime: String,
    val endTime: String,
    val memo: String = "",
    val alarmMinutesBefore: Int? = null,
    val endAlarmMinutesBefore: Int? = null
)

enum class ScheduleStatus {
    IN_PROGRESS,
    UPCOMING_SOON,
    UPCOMING,
    DONE,
    OTHER_DAY
}

data class ResolvedAcademyItem(
    val entry: AcademyEntry,
    val child: ChildProfile,
    val startMinutes: Int,
    val endMinutes: Int,
    val status: ScheduleStatus,
    val statusBadge: String
)

object AcademyScheduleLogic {

    fun parseTimeToMinutes(raw: String): Int? {
        val trimmed = raw.trim()
        val parts = trimmed.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun formatMinutesToTime(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    fun normalizeTime(raw: String): String? {
        val mins = parseTimeToMinutes(raw) ?: return null
        return formatMinutesToTime(mins)
    }

    fun addMinutesToTime(raw: String, deltaMinutes: Int): String {
        val base = parseTimeToMinutes(raw) ?: (15 * 60)
        return formatMinutesToTime((base + deltaMinutes).coerceAtMost(23 * 60 + 59))
    }

    fun resolveForDay(
        children: List<ChildProfile>,
        entries: List<AcademyEntry>,
        day: AcademyDay,
        childFilterId: String? = null,
        isToday: Boolean = false,
        nowMinutes: Int = 0
    ): List<ResolvedAcademyItem> {
        val childMap = children.associateBy { it.id }
        return entries.asSequence()
            .filter { day in it.days }
            .filter { childFilterId == null || it.childId == childFilterId }
            .mapNotNull { entry ->
                val child = childMap[entry.childId] ?: return@mapNotNull null
                val startMins = parseTimeToMinutes(entry.startTime) ?: 0
                val parsedEnd = parseTimeToMinutes(entry.endTime)
                val endMins = if (parsedEnd != null && parsedEnd > startMins) parsedEnd else startMins + 60
                val (status, badge) = computeStatusAndBadge(startMins, endMins, isToday, nowMinutes)
                ResolvedAcademyItem(
                    entry = entry,
                    child = child,
                    startMinutes = startMins,
                    endMinutes = endMins,
                    status = status,
                    statusBadge = badge
                )
            }
            .sortedWith(
                compareBy<ResolvedAcademyItem> { it.startMinutes }
                    .thenBy { it.endMinutes }
                    .thenBy { it.child.name }
                    .thenBy { it.entry.academyName }
            )
            .toList()
    }

    fun computeStatusAndBadge(
        startMinutes: Int,
        endMinutes: Int,
        isToday: Boolean,
        nowMinutes: Int
    ): Pair<ScheduleStatus, String> {
        if (!isToday) return ScheduleStatus.OTHER_DAY to ""
        return when {
            nowMinutes in startMinutes until endMinutes -> {
                ScheduleStatus.IN_PROGRESS to "진행 중"
            }
            nowMinutes < startMinutes -> {
                val diff = startMinutes - nowMinutes
                val label = when {
                    diff < 60 -> "${diff}분 후"
                    diff % 60 == 0 -> "${diff / 60}시간 후"
                    else -> "${diff / 60}시간 ${diff % 60}분"
                }
                val status = if (diff <= 60) ScheduleStatus.UPCOMING_SOON else ScheduleStatus.UPCOMING
                status to label
            }
            else -> ScheduleStatus.DONE to "완료"
        }
    }

    fun encodeChildren(children: List<ChildProfile>): String {
        val arr = JSONArray()
        children.forEach { child ->
            arr.put(
                JSONObject().apply {
                    put("id", child.id)
                    put("name", child.name)
                    put("colorIndex", child.colorIndex)
                }
            )
        }
        return arr.toString()
    }

    fun decodeChildren(raw: String?): List<ChildProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            ChildProfile(
                                id = id,
                                name = name,
                                colorIndex = obj.optInt("colorIndex", i)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeEntries(entries: List<AcademyEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            val daysArr = JSONArray()
            entry.days.sortedBy { it.code }.forEach { daysArr.put(it.code) }
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("childId", entry.childId)
                    put("academyName", entry.academyName)
                    put("days", daysArr)
                    put("startTime", entry.startTime)
                    put("endTime", entry.endTime)
                    put("memo", entry.memo)
                    if (entry.alarmMinutesBefore != null) {
                        put("alarmMinutesBefore", entry.alarmMinutesBefore)
                    }
                    if (entry.endAlarmMinutesBefore != null) {
                        put("endAlarmMinutesBefore", entry.endAlarmMinutesBefore)
                    }
                }
            )
        }
        return arr.toString()
    }

    fun decodeEntries(raw: String?): List<AcademyEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val childId = obj.optString("childId").trim()
                    val academyName = obj.optString("academyName").trim()
                    val daysArr = obj.optJSONArray("days") ?: JSONArray()
                    val days = buildSet {
                        for (j in 0 until daysArr.length()) {
                            AcademyDay.fromCode(daysArr.optInt(j))?.let { add(it) }
                        }
                    }
                    val startTime = obj.optString("startTime").trim()
                    val endTime = obj.optString("endTime").trim()
                    val memo = obj.optString("memo").trim()
                    val alarmMinutesBefore = if (obj.has("alarmMinutesBefore") && !obj.isNull("alarmMinutesBefore")) {
                        obj.optInt("alarmMinutesBefore", -1).takeIf { it >= 0 }
                    } else {
                        null
                    }
                    val endAlarmMinutesBefore = if (obj.has("endAlarmMinutesBefore") && !obj.isNull("endAlarmMinutesBefore")) {
                        obj.optInt("endAlarmMinutesBefore", -1).takeIf { it >= 0 }
                    } else {
                        null
                    }
                    if (id.isNotEmpty() && childId.isNotEmpty() && academyName.isNotEmpty() && days.isNotEmpty()) {
                        add(
                            AcademyEntry(
                                id = id,
                                childId = childId,
                                academyName = academyName,
                                days = days,
                                startTime = startTime,
                                endTime = endTime,
                                memo = memo,
                                alarmMinutesBefore = alarmMinutesBefore,
                                endAlarmMinutesBefore = endAlarmMinutesBefore
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun exportBackupJson(
        children: List<ChildProfile>,
        entries: List<AcademyEntry>
    ): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("children", JSONArray(encodeChildren(children)))
            put("entries", JSONArray(encodeEntries(entries)))
        }
        return root.toString(2)
    }

    fun importBackupJson(raw: String?): Pair<List<ChildProfile>, List<AcademyEntry>>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(raw.trim())
            if (!root.has("children") || !root.has("entries")) return null
            val childrenArr = root.optJSONArray("children") ?: return null
            val entriesArr = root.optJSONArray("entries") ?: return null
            val children = decodeChildren(childrenArr.toString())
            val childIds = children.map { it.id }.toSet()
            val entries = decodeEntries(entriesArr.toString()).filter { it.childId in childIds }
            children to entries
        }.getOrNull()
    }
}
