package com.vetoer.recordall.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vetoer.recordall.RecordAllApplication
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * 周期性检查“超过提醒阈值仍未记录”的事项并发通知。
 * 关注状态由 [com.vetoer.recordall.core.model.ItemOverview.attentionRequired] 计算,
 * 已归档/软删除/未开启提醒的事项不会触发(查询层已过滤),新增事件后阈值自然重置。
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? RecordAllApplication ?: return Result.success()
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val overviews = app.container.recordRepository
            .observeItemOverviews(today = today, zoneId = zoneId)
            .first()
        val pendingNames = overviews.filter { it.attentionRequired }.map { it.item.name }
        ReminderNotifier.notifyPendingItems(applicationContext, pendingNames)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "record_reminder_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
