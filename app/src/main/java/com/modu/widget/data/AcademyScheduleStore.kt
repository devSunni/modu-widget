package com.modu.widget.data

import android.content.Context
import java.util.UUID

object AcademyScheduleStore {
    private const val PREF_NAME = "modu_academy_schedule_prefs"
    private const val KEY_CHILDREN = "children_json"
    private const val KEY_ENTRIES = "entries_json"
    private const val KEY_SELECTED_DAY_CODE = "widget_selected_day_code"
    private const val KEY_SELECTED_CHILD_ID = "widget_selected_child_id"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getChildren(context: Context): List<ChildProfile> {
        return AcademyScheduleLogic.decodeChildren(prefs(context).getString(KEY_CHILDREN, null))
    }

    fun saveChildren(context: Context, children: List<ChildProfile>) {
        prefs(context).edit()
            .putString(KEY_CHILDREN, AcademyScheduleLogic.encodeChildren(children))
            .apply()
    }

    fun addChild(context: Context, name: String, colorIndex: Int): ChildProfile {
        val cleanName = name.trim()
        val current = getChildren(context)
        val child = ChildProfile(
            id = "child_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            colorIndex = colorIndex
        )
        saveChildren(context, current + child)
        return child
    }

    fun deleteChild(context: Context, childId: String) {
        val remainingChildren = getChildren(context).filterNot { it.id == childId }
        val remainingEntries = getEntries(context).filterNot { it.childId == childId }
        saveChildren(context, remainingChildren)
        saveEntries(context, remainingEntries)
        if (getSelectedChildFilter(context) == childId) {
            setSelectedChildFilter(context, null)
        }
    }

    fun getEntries(context: Context): List<AcademyEntry> {
        return AcademyScheduleLogic.decodeEntries(prefs(context).getString(KEY_ENTRIES, null))
    }

    fun saveEntries(context: Context, entries: List<AcademyEntry>) {
        prefs(context).edit()
            .putString(KEY_ENTRIES, AcademyScheduleLogic.encodeEntries(entries))
            .apply()
    }

    fun addEntry(
        context: Context,
        childId: String,
        academyName: String,
        days: Set<AcademyDay>,
        startTime: String,
        endTime: String,
        memo: String
    ): AcademyEntry {
        val entry = AcademyEntry(
            id = "entry_${UUID.randomUUID().toString().take(8)}",
            childId = childId,
            academyName = academyName.trim(),
            days = days,
            startTime = startTime.trim(),
            endTime = endTime.trim(),
            memo = memo.trim()
        )
        saveEntries(context, getEntries(context) + entry)
        return entry
    }

    fun deleteEntry(context: Context, entryId: String) {
        val remaining = getEntries(context).filterNot { it.id == entryId }
        saveEntries(context, remaining)
    }

    fun getSelectedDayOverride(context: Context): AcademyDay? {
        val code = prefs(context).getInt(KEY_SELECTED_DAY_CODE, -1)
        return if (code <= 0) null else AcademyDay.fromCode(code)
    }

    fun setSelectedDayOverride(context: Context, day: AcademyDay?) {
        val editor = prefs(context).edit()
        if (day == null) {
            editor.remove(KEY_SELECTED_DAY_CODE)
        } else {
            editor.putInt(KEY_SELECTED_DAY_CODE, day.code)
        }
        editor.apply()
    }

    fun getSelectedChildFilter(context: Context): String? {
        return prefs(context).getString(KEY_SELECTED_CHILD_ID, null)?.takeIf { it.isNotBlank() }
    }

    fun setSelectedChildFilter(context: Context, childId: String?) {
        val editor = prefs(context).edit()
        if (childId.isNullOrBlank()) {
            editor.remove(KEY_SELECTED_CHILD_ID)
        } else {
            editor.putString(KEY_SELECTED_CHILD_ID, childId)
        }
        editor.apply()
    }
}

