package com.ojousama.ittgtb.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.ojousama.ittgtb.tracking.NotificationHelper

/**
 * Handles tapping the one-tap "Nudge to Sleep" button directly from the Android notification shade
 * by dispatching an expedited WorkManager job (spec §2.3 & §7.3).
 */
class NudgeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NUDGE_FROM_SHADE) return
        val receiverId = intent.getStringExtra(EXTRA_RECEIVER_ID) ?: return
        val receiverUsername = intent.getStringExtra(EXTRA_RECEIVER_USERNAME) ?: "friend"
        val appContext = intent.getStringExtra(EXTRA_APP_CONTEXT)
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 2001)

        NotificationHelper.updateShadeNudgeResult(
            context = context,
            notifId = notifId,
            title = "Sending nudge...",
            body = "Nudging @$receiverUsername to go to sleep",
        )

        val input = Data.Builder()
            .putString(EXTRA_RECEIVER_ID, receiverId)
            .putString(EXTRA_RECEIVER_USERNAME, receiverUsername)
            .putString(EXTRA_APP_CONTEXT, appContext)
            .putInt(EXTRA_NOTIFICATION_ID, notifId)
            .build()

        val request = OneTimeWorkRequestBuilder<SendNudgeWorker>()
            .setInputData(input)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    companion object {
        const val ACTION_NUDGE_FROM_SHADE = "com.ojousama.ittgtb.action.NUDGE_FROM_SHADE"
        const val EXTRA_RECEIVER_ID = "receiver_id"
        const val EXTRA_RECEIVER_USERNAME = "receiver_username"
        const val EXTRA_APP_CONTEXT = "app_context"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }
}
