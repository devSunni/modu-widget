package com.modu.widget.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.modu.widget.R
import com.modu.widget.data.AcademyEntry
import com.modu.widget.data.AcademyScheduleLogic
import com.modu.widget.data.AcademyScheduleStore
import com.modu.widget.ui.MainActivity
import java.util.Calendar
import java.util.TimeZone

object AcademyAlarmLogic {
    val alarmPresetMinutes: List<Int?> = listOf(null, 0, 10, 15, 30, 60)

    fun formatAlarmLabel(minutesBefore: Int?): String = when (minutesBefore) {
        null -> "꺼짐"
        0 -> "정각"
        60 -> "1시간 전"
        else -> "${minutesBefore}분 전"
    }

    /**
     * 주어진 일정의 다음 알람 시각(epoch ms)을 계산합니다.
     * 알람이 꺼져 있거나 유효한 시간이 없으면 null을 반환합니다.
     */
    fun computeNextTriggerMillis(
        entry: AcademyEntry,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val beforeMins = entry.alarmMinutesBefore ?: return null
        if (entry.days.isEmpty()) return null
        val startMins = AcademyScheduleLogic.parseTimeToMinutes(entry.startTime) ?: return null
        val startHour = startMins / 60
        val startMinute = startMins % 60

        var bestTrigger: Long? = null
        for (dayOffset in 0..7) {
            val candidate = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, startHour)
                set(Calendar.MINUTE, startMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dow = candidate.get(Calendar.DAY_OF_WEEK)
            val matchesDay = entry.days.any { it.calendarDayOfWeek == dow }
            if (!matchesDay) continue

            val triggerMillis = candidate.timeInMillis - beforeMins * 60_000L
            if (triggerMillis > nowMillis + 1_000L) {
                if (bestTrigger == null || triggerMillis < bestTrigger) {
                    bestTrigger = triggerMillis
                }
            }
        }
        return bestTrigger
    }
}

object AcademyAlarmScheduler {
    const val CHANNEL_ID = "academy_schedule_alarms"
    const val EXTRA_ENTRY_ID = "academy_alarm_entry_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "학원 스케줄 알람",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "등록된 아이 학원 시작 전 알림"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun syncAll(context: Context) {
        val entries = AcademyScheduleStore.getEntries(context)
        entries.forEach { entry ->
            if (entry.alarmMinutesBefore != null) {
                scheduleEntry(context, entry)
            } else {
                cancelEntry(context, entry.id)
            }
        }
    }

    fun scheduleEntry(context: Context, entry: AcademyEntry) {
        val triggerAt = AcademyAlarmLogic.computeNextTriggerMillis(entry, System.currentTimeMillis())
        if (triggerAt == null) {
            cancelEntry(context, entry.id)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, entry.id)

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancelEntry(context: Context, entryId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, entryId))
    }

    private fun buildPendingIntent(context: Context, entryId: String): PendingIntent {
        val intent = Intent(context, AcademyAlarmReceiver::class.java).apply {
            action = "com.modu.widget.ACTION_ACADEMY_ALARM"
            putExtra(EXTRA_ENTRY_ID, entryId)
        }
        return PendingIntent.getBroadcast(
            context,
            entryId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class AcademyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entryId = intent.getStringExtra(AcademyAlarmScheduler.EXTRA_ENTRY_ID) ?: return
        val entries = AcademyScheduleStore.getEntries(context)
        val entry = entries.firstOrNull { it.id == entryId } ?: return
        if (entry.alarmMinutesBefore == null) return

        val child = AcademyScheduleStore.getChildren(context).firstOrNull { it.id == entry.childId }
        val childPrefix = if (child != null) "${child.name} · " else ""
        val alarmLabel = AcademyAlarmLogic.formatAlarmLabel(entry.alarmMinutesBefore)
        val body = buildString {
            append("${entry.startTime} 시작 ($alarmLabel)")
            if (entry.memo.isNotBlank()) {
                append(" · ${entry.memo}")
            }
        }

        AcademyAlarmScheduler.ensureChannel(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_INITIAL_TAB, MainActivity.TAB_ACADEMY)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            entry.id.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, AcademyAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$childPrefix${entry.academyName}")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(entry.id.hashCode(), notification)

        // 다음 주/다음 요일 알람 자동 재예약
        AcademyAlarmScheduler.scheduleEntry(context, entry)
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            AcademyAlarmScheduler.syncAll(context)
        }
    }
}

