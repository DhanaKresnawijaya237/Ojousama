package com.ojousama.ittgtb.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.network.OjousamaApiClient
import com.ojousama.ittgtb.network.UpdateSettingsRequest
import com.ojousama.ittgtb.tracking.NotificationHelper
import com.ojousama.ittgtb.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles incoming FCM pushes (bedtime breach alerts & high-priority social nudges)
 * and syncs refreshed FCM device tokens to the Ojousama backend (spec §7.3).
 */
class OjousamaMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val auth = AuthManager()
        if (!auth.isSignedIn) return

        val api = OjousamaApiClient(TrackerPreferences(this), auth)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                api.updateSettings(UpdateSettingsRequest(fcmToken = token))
            } catch (_: Exception) {
                // Will be synced on next POST /v1/auth/session
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationHelper.createChannels(this)

        val data = message.data
        val type = data["type"] ?: return
        val title = data["title"] ?: message.notification?.title ?: "Ojousama"
        val body = data["body"] ?: message.notification?.body ?: ""

        when (type) {
            "bedtime_breach" -> {
                val breacherId = data["breacher_user_id"] ?: return
                val breacherUsername = data["breacher_username"] ?: "friend"
                val appLabel = data["app_label"] ?: "their phone"
                NotificationHelper.postBedtimeBreachNotification(
                    context = this,
                    breacherUserId = breacherId,
                    breacherUsername = breacherUsername,
                    appLabel = appLabel,
                    title = title,
                    body = body,
                )
                WidgetUpdater.refreshFromNetworkAsync(this)
            }

            "social_nudge" -> {
                val nudgeId = data["nudge_id"] ?: System.currentTimeMillis().toString()
                NotificationHelper.postSocialNudgeNotification(
                    context = this,
                    nudgeId = nudgeId,
                    title = title,
                    body = body,
                )
                WidgetUpdater.refreshFromNetworkAsync(this)
            }

            "widget_sync" -> {
                // Silent data-only push when a breaching friend locks their phone to sleep
                WidgetUpdater.refreshFromNetworkAsync(this)
            }
        }
    }
}
