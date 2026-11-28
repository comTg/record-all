package com.vetoer.recordall.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vetoer.recordall.RecordAllApplication
import java.util.concurrent.TimeUnit

/**
 * 后台 WebDAV 同步。两种触发方式:
 * - 一次性:打开、离开 App 时安排,有网络时执行;
 * - 定时:每 [PERIODIC_INTERVAL_HOURS] 小时一次,拉取其他设备的改动。
 *
 * 「自动同步」关闭时 [SyncCoordinator.syncInBackground] 会直接跳过。
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? RecordAllApplication ?: return Result.success()
        return when (val outcome = app.container.syncCoordinator.syncInBackground()) {
            is SyncOutcome.Failure -> when {
                outcome.retryable && runAttemptCount < MAX_RETRIES -> Result.retry()
                else -> Result.failure()
            }
            else -> Result.success()
        }
    }

    companion object {
        private const val ONE_TIME_WORK_NAME = "webdav_sync_once"
        private const val PERIODIC_WORK_NAME = "webdav_sync_periodic"
        private const val PERIODIC_INTERVAL_HOURS = 6L
        private const val MAX_RETRIES = 3

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /**
         * 安排一次同步。已有排队或正在运行的同步时保留原任务:
         * 它执行时读取的是那一刻的本地数据,排队期间的改动都会包含在内。
         */
        fun requestSync(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun updatePeriodicSync(context: Context, enabled: Boolean) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<SyncWorker>(PERIODIC_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
