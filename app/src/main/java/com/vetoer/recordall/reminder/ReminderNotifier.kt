package com.vetoer.recordall.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object ReminderNotifier {
    private const val CHANNEL_ID = "record_reminders"
    private const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "记录提醒",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "提醒长时间未记录的事项"
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyPendingItems(context: Context, itemNames: List<String>) {
        if (itemNames.isEmpty()) return
        if (!hasPermission(context)) return

        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val title = "有 ${itemNames.size} 个事项该记录了"
        val body = itemNames.joinToString("、")
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
}
