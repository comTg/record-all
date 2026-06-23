package com.vetoer.recordall

import android.app.Application
import android.content.pm.ApplicationInfo
import com.vetoer.recordall.reminder.ReminderNotifier
import com.vetoer.recordall.reminder.ReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RecordAllApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        ReminderNotifier.ensureChannel(this)
        ReminderWorker.schedule(this)
        // 仅在可调试构建中写入演示数据，避免污染 release 真实数据库。
        if (isDebuggable()) {
            applicationScope.launch {
                container.recordRepository.seedPreviewDataIfEmpty()
            }
        }
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
}
