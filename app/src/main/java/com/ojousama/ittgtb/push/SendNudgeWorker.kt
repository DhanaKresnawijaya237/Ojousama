package com.ojousama.ittgtb.push

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.network.OjousamaApiClient
import com.ojousama.ittgtb.network.SendNudgeRequest
import com.ojousama.ittgtb.tracking.NotificationHelper

class SendNudgeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val receiverId = inputData.getString(NudgeActionReceiver.EXTRA_RECEIVER_ID)
            ?: return Result.failure()
        val receiverUsername = inputData.getString(NudgeActionReceiver.EXTRA_RECEIVER_USERNAME)
            ?: "friend"
        val appContext = inputData.getString(NudgeActionReceiver.EXTRA_APP_CONTEXT)
        val notifId = inputData.getInt(NudgeActionReceiver.EXTRA_NOTIFICATION_ID, 2001)

        val api = OjousamaApiClient(TrackerPreferences(applicationContext), AuthManager())
        return try {
            api.sendNudge(
                SendNudgeRequest(
                    receiverId = receiverId,
                    appContext = appContext,
                )
            )
            NotificationHelper.updateShadeNudgeResult(
                context = applicationContext,
                notifId = notifId,
                title = "🌙 Nudged @$receiverUsername!",
                body = "Sent a high-priority bedtime nudge.",
            )
            Result.success()
        } catch (e: Exception) {
            NotificationHelper.updateShadeNudgeResult(
                context = applicationContext,
                notifId = notifId,
                title = "Could not nudge @$receiverUsername",
                body = e.message ?: "Network error",
            )
            Result.failure()
        }
    }
}
