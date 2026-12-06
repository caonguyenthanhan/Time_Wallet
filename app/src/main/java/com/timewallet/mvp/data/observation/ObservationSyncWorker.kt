package com.timewallet.mvp.data.observation

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.timewallet.mvp.data.local.TimerAndSettingsStore
import java.util.concurrent.TimeUnit

/**
 * Worker nhẹ chạy nền bằng WorkManager (chu kỳ 6 giờ, tiết kiệm pin, không dùng Foreground Service).
 * Kết hợp với đồng bộ bù ngay khi mở app (ON_RESUME) để giữ đầy đủ lịch sử ngay cả khi không mở Wally 7 ngày.
 */
class ObservationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            AndroidUsageObservationCollector.syncNow(applicationContext)
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        } catch (_: Throwable) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}

object ObservationSyncScheduler {
    const val UNIQUE_WORK_NAME = "wally_zero_input_observation_sync"
    private const val SYNC_INTERVAL_HOURS = 6L

    fun syncSchedule(context: Context) {
        val appContext = context.applicationContext
        val enabled = runCatching { TimerAndSettingsStore(appContext).isAutoObservationEnabled() }.getOrDefault(true)
        if (enabled) {
            schedulePeriodic(appContext)
        } else {
            cancel(appContext)
        }
    }

    fun schedulePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<ObservationSyncWorker>(
            SYNC_INTERVAL_HOURS,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun cancel(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
