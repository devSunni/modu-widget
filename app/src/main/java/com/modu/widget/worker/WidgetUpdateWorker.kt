package com.modu.widget.worker

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.modu.widget.plugin.PluginRegistry
import com.modu.widget.widget.AcademyScheduleWidget
import com.modu.widget.widget.ModuWidget
import java.util.Calendar
import java.util.concurrent.TimeUnit

object BatteryRefreshPolicy {
    // 심야 시간대(23:00 ~ 05:59)에는 자동 백그라운드 갱신을 건너뛰어 배터리·네트워크 소모를 최소화
    const val QUIET_START_HOUR = 23
    const val QUIET_END_HOUR = 6

    fun isQuietHours(hourOfDay: Int): Boolean {
        return hourOfDay >= QUIET_START_HOUR || hourOfDay < QUIET_END_HOUR
    }

    fun shouldRefreshCommute(hourOfDay: Int, hasCommuteWidget: Boolean): Boolean {
        return hasCommuteWidget && !isQuietHours(hourOfDay)
    }

    fun shouldRefreshAcademy(hourOfDay: Int, hasAcademyWidget: Boolean): Boolean {
        return hasAcademyWidget && !isQuietHours(hourOfDay)
    }
}

class WidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val manager = GlanceAppWidgetManager(applicationContext)
            val hasCommute = manager.getGlanceIds(ModuWidget::class.java).isNotEmpty()
            val hasAcademy = manager.getGlanceIds(AcademyScheduleWidget::class.java).isNotEmpty()

            // 홈 화면에 배치된 위젯이 하나도 없으면 주기 작업을 해제해 배터리 낭비 방지
            if (!hasCommute && !hasAcademy) {
                cancel(applicationContext)
                return Result.success()
            }

            val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

            if (BatteryRefreshPolicy.shouldRefreshCommute(currentHour, hasCommute)) {
                PluginRegistry.refreshAll(applicationContext)
                ModuWidget.syncAll(applicationContext)
            }

            if (BatteryRefreshPolicy.shouldRefreshAcademy(currentHour, hasAcademy)) {
                AcademyScheduleWidget.syncAll(applicationContext)
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "modu_widget_periodic_refresh"

        fun schedule(context: Context) {
            // 배터리 부족 시 자동 갱신 보류 + 30분 주기(10분 flex)로 Doze/배치 최적화
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(
                30, TimeUnit.MINUTES,
                10, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
