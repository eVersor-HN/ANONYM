package io.github.findanonymity.fa.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.findanonymity.fa.ui.MainActivity
import android.app.PendingIntent
import io.github.findanonymity.fa.R

object NotificationHelper {
    const val CHANNEL_ID = "fa_automation_status"
    const val ALERTS_CHANNEL_ID = "fa_alerts"
    const val NOTIFICATION_ID = 1
    const val PANIC_REARM_FAILED_ID = 2

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(ALERTS_CHANNEL_ID) == null) {
            val alerts = NotificationChannel(
                ALERTS_CHANNEL_ID,
                context.getString(R.string.notification_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            )
            manager.createNotificationChannel(alerts)
        }
    }

    /**
     * High-priority, non-dismissable-by-swipe-only alert: the panic-lock could not be re-armed
     * after a reboot and has been disarmed. Fail-visible — silently losing armed protection is
     * the one outcome this feature must never have.
     */
    fun notifyPanicRearmFailed(context: Context) {
        ensureChannel(context)
        val openAppIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 2, openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, ALERTS_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.notification_panic_rearm_failed_title))
            .setContentText(context.getString(R.string.notification_panic_rearm_failed_body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.notification_panic_rearm_failed_body)))
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.notify(PANIC_REARM_FAILED_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS revoked — nothing more we can do from a boot receiver.
        }
    }

    fun buildStatusNotification(context: Context, statusText: String): Notification {
        ensureChannel(context)
        val openAppIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(NotificationActionReceiver.ACTION_STOP)
        val stopPendingIntent = PendingIntent.getBroadcast(
            context, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(statusText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_notification, context.getString(R.string.notification_stop), stopPendingIntent)
            .build()
    }
}
