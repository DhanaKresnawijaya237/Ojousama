package com.ojousama.ittgtb.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.network.FriendLiveStateDto
import com.ojousama.ittgtb.network.OjousamaApiClient
import com.ojousama.ittgtb.network.SendNudgeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetUpdater {

    const val ACTION_REFRESH = "com.ojousama.ittgtb.widget.ACTION_REFRESH"
    const val ACTION_NUDGE = "com.ojousama.ittgtb.widget.ACTION_NUDGE"
    const val EXTRA_RECEIVER_ID = "receiver_id"
    const val EXTRA_RECEIVER_USERNAME = "receiver_username"
    const val EXTRA_APP_CONTEXT = "app_context"

    fun hasActiveWidgets(context: Context): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        val largeIds = mgr.getAppWidgetIds(ComponentName(context, NightWatchWidgetProvider::class.java))
        val compactIds = mgr.getAppWidgetIds(ComponentName(context, CompactNightWatchWidgetProvider::class.java))
        return largeIds.isNotEmpty() || compactIds.isNotEmpty()
    }

    fun pushSnapshotAndUpdate(
        context: Context,
        friends: List<FriendLiveStateDto>,
        clockOffsetMs: Long,
    ) {
        WidgetStore.saveSnapshot(context, friends, clockOffsetMs)
        updateAllWidgets(context)
    }

    fun clearAndUpdate(context: Context) {
        WidgetStore.clear(context)
        updateAllWidgets(context)
    }

    fun updateAllWidgets(context: Context) {
        val appCtx = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appCtx)

        val largeIds = mgr.getAppWidgetIds(ComponentName(appCtx, NightWatchWidgetProvider::class.java))
        for (id in largeIds) {
            NightWatchWidgetProvider.renderWidget(appCtx, mgr, id)
        }

        val compactIds = mgr.getAppWidgetIds(ComponentName(appCtx, CompactNightWatchWidgetProvider::class.java))
        for (id in compactIds) {
            CompactNightWatchWidgetProvider.renderWidget(appCtx, mgr, id)
        }
    }

    fun refreshFromNetworkAsync(
        context: Context,
        showToast: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) {
        val appCtx = context.applicationContext
        val auth = AuthManager()
        if (!auth.isSignedIn || !hasActiveWidgets(appCtx)) {
            if (!auth.isSignedIn) updateAllWidgets(appCtx)
            onDone?.invoke()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val api = OjousamaApiClient(TrackerPreferences(appCtx), auth)
                val live = api.getFriendsLive()
                val offset = WidgetStore.parseIsoMs(live.serverNow)
                    ?.let { it - System.currentTimeMillis() }
                    ?: WidgetStore.loadClockOffsetMs(appCtx)
                pushSnapshotAndUpdate(appCtx, live.friends, offset)
                if (showToast) {
                    showMainToast(appCtx, "Night Watch synced")
                }
            } catch (e: Exception) {
                if (showToast) {
                    showMainToast(appCtx, "Sync failed: ${e.message ?: "offline"}")
                }
            } finally {
                onDone?.invoke()
            }
        }
    }

    fun sendNudgeFromWidget(
        context: Context,
        receiverId: String,
        username: String,
        appContext: String?,
        onDone: (() -> Unit)? = null,
    ) {
        val appCtx = context.applicationContext
        val auth = AuthManager()
        if (!auth.isSignedIn) {
            showMainToast(appCtx, "Sign in to Ojousama to nudge friends")
            onDone?.invoke()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val api = OjousamaApiClient(TrackerPreferences(appCtx), auth)
                api.sendNudge(
                    SendNudgeRequest(
                        receiverId = receiverId,
                        appContext = appContext,
                    )
                )
                showMainToast(appCtx, "🌙 Nudged @$username to go to sleep!")
            } catch (e: Exception) {
                showMainToast(appCtx, e.message ?: "Could not nudge @$username")
            } finally {
                onDone?.invoke()
            }
        }
    }

    private fun showMainToast(context: Context, message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
