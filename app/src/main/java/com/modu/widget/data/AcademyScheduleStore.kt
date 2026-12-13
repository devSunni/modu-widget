package com.modu.widget.data

import android.content.Context
import java.util.UUID

object AcademyScheduleStore {
    private const val PREF_NAME = "modu_academy_schedule_prefs"
    private const val KEY_CHILDREN = "children_json"
    private const val KEY_ENTRIES = "entries_json"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getChildren(context: Context): List<ChildProfile> {
        return AcademyScheduleLogic.decodeChildren(prefs(context).getString(KEY_CHILDREN, null))
    }

    fun saveChildren(context: Context, children: List<ChildProfile>) {
        prefs(context).edit()
            .putString(KEY_CHILDREN, AcademyScheduleLogic.encodeChildren(children))
            .commit()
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

    fun updateChild(context: Context, childId: String, name: String, colorIndex: Int) {
        val updated = getChildren(context).map { child ->
            if (child.id == childId) {
                child.copy(name = name.trim(), colorIndex = colorIndex)
            } else {
                child
            }
        }
        saveChildren(context, updated)
    }

    fun deleteChild(context: Context, childId: String) {
        val remainingChildren = getChildren(context).filterNot { it.id == childId }
        val remainingEntries = getEntries(context).filterNot { it.childId == childId }
        saveChildren(context, remainingChildren)
        saveEntries(context, remainingEntries)
    }

    fun getEntries(context: Context): List<AcademyEntry> {
        return AcademyScheduleLogic.decodeEntries(prefs(context).getString(KEY_ENTRIES, null))
    }

    fun saveEntries(context: Context, entries: List<AcademyEntry>) {
        prefs(context).edit()
            .putString(KEY_ENTRIES, AcademyScheduleLogic.encodeEntries(entries))
            .commit()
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

    fun updateEntry(context: Context, updatedEntry: AcademyEntry) {
        val updated = getEntries(context).map { existing ->
            if (existing.id == updatedEntry.id) {
                updatedEntry.copy(
                    academyName = updatedEntry.academyName.trim(),
                    startTime = updatedEntry.startTime.trim(),
                    endTime = updatedEntry.endTime.trim(),
                    memo = updatedEntry.memo.trim()
                )
            } else {
                existing
            }
        }
        saveEntries(context, updated)
    }

    fun deleteEntry(context: Context, entryId: String) {
        val remaining = getEntries(context).filterNot { it.id == entryId }
        saveEntries(context, remaining)
    }

    fun exportBackup(context: Context): String {
        return AcademyScheduleLogic.exportBackupJson(getChildren(context), getEntries(context))
    }

    fun restoreBackup(context: Context, rawJson: String): Pair<Int, Int>? {
        val parsed = AcademyScheduleLogic.importBackupJson(rawJson) ?: return null
        val (children, entries) = parsed
        saveChildren(context, children)
        saveEntries(context, entries)
        return children.size to entries.size
    }
}
