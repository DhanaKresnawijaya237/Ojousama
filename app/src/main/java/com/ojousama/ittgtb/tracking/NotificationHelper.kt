package com.ojousama.ittgtb.tracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.ojousama.ittgtb.R
import com.ojousama.ittgtb.push.NudgeActionReceiver
import com.ojousama.ittgtb.ui.MainActivity

object NotificationHelper {
    const val CHANNEL_TRACKING = "tracking_status_channel"
    const val CHANNEL_ALERTS = "tracking_alert_channel"
    const val CHANNEL_NUDGES = "bedtime_nudge_channel"
    const val CHANNEL_BREACH = "bedtime_breach_channel"

    const val NOTIFICATION_ID_FGS = 1001
    const val NOTIFICATION_ID_DEGRADED = 1002

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val trackingChannel = NotificationChannel(
            CHANNEL_TRACKING,
            context.getString(R.string.tracking_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.tracking_channel_desc)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.alert_channel_desc)
        }

        val breachChannel = NotificationChannel(
            CHANNEL_BREACH,
            context.getString(R.string.breach_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.breach_channel_desc)
        }

        val nudgeChannel = NotificationChannel(
            CHANNEL_NUDGES,
            context.getString(R.string.nudge_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.nudge_channel_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 150, 250, 150, 400)
        }

        nm.createNotificationChannels(
            listOf(trackingChannel, alertChannel, breachChannel, nudgeChannel)
        )
    }

    fun buildTrackingNotification(
        context: Context,
        statusText: String = "Bedtime accountability active",
    ): Notification {
        val pendingIntent = openAppPendingIntent(context, 0)

        return NotificationCompat.Builder(context, CHANNEL_TRACKING)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle("Ojousama")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun postDegradedAlert(context: Context, reason: String) {
        if (!PermissionChecker.hasNotificationPermission(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle("Ojousama tracking paused")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, 1))
            .build()

        nm.notify(NOTIFICATION_ID_DEGRADED, notification)
    }

    fun clearDegradedAlert(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIFICATION_ID_DEGRADED)
    }

    /**
     * Posts a bedtime breach alert notification with a one-tap "Nudge to Sleep" shade action (spec §2.3 & §7.3).
     */
    fun postBedtimeBreachNotification(
        context: Context,
        breacherUserId: String,
        breacherUsername: String,
        appLabel: String,
        title: String,
        body: String,
    ) {
        if (!PermissionChecker.hasNotificationPermission(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val notifId = 2000 + (breacherUserId.hashCode() and 0x7FFF) % 5000

        val nudgeIntent = Intent(context, NudgeActionReceiver::class.java).apply {
            action = NudgeActionReceiver.ACTION_NUDGE_FROM_SHADE
            putExtra(NudgeActionReceiver.EXTRA_RECEIVER_ID, breacherUserId)
            putExtra(NudgeActionReceiver.EXTRA_RECEIVER_USERNAME, breacherUsername)
            putExtra(NudgeActionReceiver.EXTRA_APP_CONTEXT, appLabel)
            putExtra(NudgeActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val nudgePendingIntent = PendingIntent.getBroadcast(
            context,
            notifId,
            nudgeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BREACH)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, notifId))
            .addAction(
                R.drawable.ic_notification_moon,
                "Nudge to Sleep",
                nudgePendingIntent,
            )
            .build()

        nm.notify(notifId, notification)
    }

    /** Posts a high-priority incoming social nudge with distinct vibration pattern (spec §7.3). */
    fun postSocialNudgeNotification(
        context: Context,
        nudgeId: String,
        title: String,
        body: String,
    ) {
        if (!PermissionChecker.hasNotificationPermission(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val notifId = 8000 + (nudgeId.hashCode() and 0x7FFF) % 5000

        val notification = NotificationCompat.Builder(context, CHANNEL_NUDGES)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(0, 250, 150, 250, 150, 400))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, notifId))
            .build()

        nm.notify(notifId, notification)
    }

    fun updateShadeNudgeResult(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
    ) {
        if (!PermissionChecker.hasNotificationPermission(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val notification = NotificationCompat.Builder(context, CHANNEL_BREACH)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle(title)
            .setContentText(body)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, notifId))
            .build()

        nm.notify(notifId, notification)
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        return PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
