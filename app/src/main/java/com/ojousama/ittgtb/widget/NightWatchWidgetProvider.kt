package com.ojousama.ittgtb.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.ojousama.ittgtb.R
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.ui.MainActivity

class NightWatchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            renderWidget(context, appWidgetManager, appWidgetId)
        }
        // Trigger a fresh background sync if signed in
        WidgetUpdater.refreshFromNetworkAsync(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetUpdater.ACTION_REFRESH -> {
                val pendingResult = goAsync()
                WidgetUpdater.refreshFromNetworkAsync(context, showToast = true, onDone = {
                    pendingResult.finish()
                })
            }

            WidgetUpdater.ACTION_NUDGE -> {
                val userId = intent.getStringExtra(WidgetUpdater.EXTRA_RECEIVER_ID) ?: return
                val username = intent.getStringExtra(WidgetUpdater.EXTRA_RECEIVER_USERNAME) ?: "friend"
                val appContext = intent.getStringExtra(WidgetUpdater.EXTRA_APP_CONTEXT)
                val pendingResult = goAsync()
                WidgetUpdater.sendNudgeFromWidget(
                    context = context,
                    receiverId = userId,
                    username = username,
                    appContext = appContext,
                    onDone = { pendingResult.finish() },
                )
            }
        }
    }

    companion object {
        fun renderWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val rv = RemoteViews(context.packageName, R.layout.widget_night_watch)
            val isSignedIn = AuthManager().isSignedIn
            val offset = WidgetStore.loadClockOffsetMs(context)
            val serverNowMs = System.currentTimeMillis() + offset
            val friends = if (isSignedIn) {
                WidgetStore.sortedFriends(WidgetStore.loadFriends(context), serverNowMs)
            } else {
                emptyList()
            }

            val breachingCount = friends.count { f ->
                WidgetStore.effectiveHealth(f, serverNowMs) == "ok" && f.isScreenOn && f.isInBedtime
            }
            val restingCount = friends.count { f ->
                WidgetStore.effectiveHealth(f, serverNowMs) == "ok" && !f.isScreenOn
            }
            val allAsleep = friends.isNotEmpty() && breachingCount == 0 && friends.none {
                WidgetStore.effectiveHealth(it, serverNowMs) == "ok" && it.isScreenOn
            }

            // Card background & status pill
            val cardBg = when {
                breachingCount > 0 -> R.drawable.bg_widget_card_breach
                allAsleep -> R.drawable.bg_widget_card_calm
                else -> R.drawable.bg_widget_card_neutral
            }
            rv.setInt(R.id.widget_root, "setBackgroundResource", cardBg)

            when {
                !isSignedIn -> {
                    rv.setTextViewText(R.id.widget_status_pill, "Sign in")
                    rv.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.bg_widget_pill_moon)
                    rv.setTextColor(R.id.widget_status_pill, Color.parseColor("#FFA5B4FC"))
                }
                breachingCount > 0 -> {
                    rv.setTextViewText(R.id.widget_status_pill, "● $breachingCount up late")
                    rv.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.bg_widget_pill_coral)
                    rv.setTextColor(R.id.widget_status_pill, Color.parseColor("#FFFDA4AF"))
                }
                allAsleep -> {
                    rv.setTextViewText(R.id.widget_status_pill, "All Asleep")
                    rv.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.bg_widget_pill_mint)
                    rv.setTextColor(R.id.widget_status_pill, Color.parseColor("#FF34D399"))
                }
                else -> {
                    rv.setTextViewText(R.id.widget_status_pill, "Live")
                    rv.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.bg_widget_pill_moon)
                    rv.setTextColor(R.id.widget_status_pill, Color.parseColor("#FFA5B4FC"))
                }
            }

            // Scrollable ListView or empty state
            if (friends.isEmpty()) {
                rv.setViewVisibility(R.id.widget_friends_list, View.GONE)
                rv.setViewVisibility(R.id.widget_empty_state, View.VISIBLE)
                rv.setTextViewText(
                    R.id.widget_empty_title,
                    if (!isSignedIn) "Sign in to Ojousama" else "No friends added yet",
                )
                rv.setTextViewText(
                    R.id.widget_empty_subtitle,
                    if (!isSignedIn) "Tap to open the app" else "Tap Open Ojousama to add friends",
                )
                rv.setTextViewText(R.id.widget_footer_left, "FCM sync · 0 polling")
            } else {
                rv.setViewVisibility(R.id.widget_friends_list, View.VISIBLE)
                rv.setViewVisibility(R.id.widget_empty_state, View.GONE)

                val serviceIntent = Intent(context, NightWatchListService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                rv.setRemoteAdapter(R.id.widget_friends_list, serviceIntent)

                val nudgeTemplate = Intent(context, NightWatchWidgetProvider::class.java).apply {
                    action = WidgetUpdater.ACTION_NUDGE
                }
                val nudgeTemplatePi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 10 + 1,
                    nudgeTemplate,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                rv.setPendingIntentTemplate(R.id.widget_friends_list, nudgeTemplatePi)

                rv.setTextViewText(
                    R.id.widget_footer_left,
                    if (friends.size > 2) "Swipe ↓ (${friends.size} friends) · $restingCount resting"
                    else "${friends.size} friend${if (friends.size == 1) "" else "s"} · $restingCount resting",
                )
            }

            // Open App intents
            val openAppPi = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 2,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.widget_header_open, openAppPi)
            rv.setOnClickPendingIntent(R.id.widget_open_app_btn, openAppPi)
            rv.setOnClickPendingIntent(R.id.widget_empty_state, openAppPi)

            // Refresh button
            val refreshPi = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 3,
                Intent(context, NightWatchWidgetProvider::class.java).apply {
                    action = WidgetUpdater.ACTION_REFRESH
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPi)

            appWidgetManager.updateAppWidget(appWidgetId, rv)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_friends_list)
        }
    }
}
