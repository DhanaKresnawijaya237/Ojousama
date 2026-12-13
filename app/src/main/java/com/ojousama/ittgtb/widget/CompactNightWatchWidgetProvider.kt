package com.ojousama.ittgtb.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.ojousama.ittgtb.R
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.ui.MainActivity

class CompactNightWatchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            renderWidget(context, appWidgetManager, appWidgetId)
        }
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

            ACTION_PREV_FRIEND, ACTION_NEXT_FRIEND -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val friends = WidgetStore.loadFriends(context)
                if (friends.isNotEmpty()) {
                    val current = WidgetStore.getCompactPage(context, appWidgetId)
                    val delta = if (intent.action == ACTION_NEXT_FRIEND) 1 else -1
                    val next = ((current + delta) % friends.size + friends.size) % friends.size
                    WidgetStore.setCompactPage(context, appWidgetId, next)
                    renderWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV_FRIEND = "com.ojousama.ittgtb.widget.ACTION_PREV_FRIEND"
        const val ACTION_NEXT_FRIEND = "com.ojousama.ittgtb.widget.ACTION_NEXT_FRIEND"

        fun renderWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val rv = RemoteViews(context.packageName, R.layout.widget_compact_night_watch)
            val isSignedIn = AuthManager().isSignedIn
            val offset = WidgetStore.loadClockOffsetMs(context)
            val serverNowMs = System.currentTimeMillis() + offset
            val friends = if (isSignedIn) {
                WidgetStore.sortedFriends(WidgetStore.loadFriends(context), serverNowMs)
            } else {
                emptyList()
            }

            val openAppPi = PendingIntent.getActivity(
                context,
                appWidgetId * 20 + 1,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.compact_open_app, openAppPi)

            val refreshPi = PendingIntent.getBroadcast(
                context,
                appWidgetId * 20 + 2,
                Intent(context, CompactNightWatchWidgetProvider::class.java).apply {
                    action = WidgetUpdater.ACTION_REFRESH
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.compact_refresh_btn, refreshPi)

            if (!isSignedIn || friends.isEmpty()) {
                rv.setInt(R.id.compact_root, "setBackgroundResource", R.drawable.bg_widget_card_calm)
                rv.setTextViewText(R.id.compact_username, if (!isSignedIn) "Sign in" else "All asleep 🌙")
                rv.setTextViewText(R.id.compact_app, if (!isSignedIn) "Open Ojousama" else "No friends yet")
                rv.setTextColor(R.id.compact_app, Color.parseColor("#FF94A3B8"))
                rv.setViewVisibility(R.id.compact_chronometer, View.GONE)
                rv.setViewVisibility(R.id.compact_pager_row, View.GONE)
                rv.setInt(R.id.compact_action_btn, "setBackgroundResource", R.drawable.bg_widget_nudge_slate)
                rv.setTextViewText(R.id.compact_action_btn, "Open App")
                rv.setTextColor(R.id.compact_action_btn, Color.parseColor("#FFA5B4FC"))
                rv.setOnClickPendingIntent(R.id.compact_action_btn, openAppPi)
                appWidgetManager.updateAppWidget(appWidgetId, rv)
                return
            }

            val page = WidgetStore.getCompactPage(context, appWidgetId).coerceIn(0, friends.lastIndex)
            val friend = friends[page]
            val health = WidgetStore.effectiveHealth(friend, serverNowMs)
            val isBreaching = health == "ok" && friend.isScreenOn && friend.isInBedtime
            val isActive = health == "ok" && friend.isScreenOn
            val isResting = health == "ok" && !friend.isScreenOn

            rv.setInt(
                R.id.compact_root,
                "setBackgroundResource",
                when {
                    isBreaching -> R.drawable.bg_widget_card_breach
                    isResting -> R.drawable.bg_widget_card_calm
                    else -> R.drawable.bg_widget_card_neutral
                },
            )

            rv.setTextViewText(R.id.compact_username, "@${friend.username}")
            val appText = when {
                isActive -> friend.appLabel?.takeIf { it.isNotBlank() } ?: "Active"
                isResting -> "Resting 🌙"
                health == "degraded" -> "Tracker paused"
                else -> "Offline"
            }
            val appColor = when {
                isBreaching -> Color.parseColor("#FFFDA4AF")
                isResting -> Color.parseColor("#FF34D399")
                else -> Color.parseColor("#FF94A3B8")
            }
            rv.setTextViewText(R.id.compact_app, appText)
            rv.setTextColor(R.id.compact_app, appColor)

            val baseMs = if (health == "ok") WidgetStore.chronometerBaseMs(friend, serverNowMs) else null
            if (baseMs != null) {
                rv.setViewVisibility(R.id.compact_chronometer, View.VISIBLE)
                rv.setChronometer(R.id.compact_chronometer, baseMs, null, true)
                rv.setTextColor(
                    R.id.compact_chronometer,
                    if (isBreaching) Color.WHITE else Color.parseColor("#FFCBD5E1"),
                )
            } else {
                rv.setViewVisibility(R.id.compact_chronometer, View.GONE)
            }

            // Pager controls when there are multiple friends
            if (friends.size > 1) {
                rv.setViewVisibility(R.id.compact_pager_row, View.VISIBLE)
                rv.setTextViewText(R.id.compact_page_label, "${page + 1}/${friends.size}")

                val prevPi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 20 + 3,
                    Intent(context, CompactNightWatchWidgetProvider::class.java).apply {
                        action = ACTION_PREV_FRIEND
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val nextPi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 20 + 4,
                    Intent(context, CompactNightWatchWidgetProvider::class.java).apply {
                        action = ACTION_NEXT_FRIEND
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                rv.setOnClickPendingIntent(R.id.compact_prev_btn, prevPi)
                rv.setOnClickPendingIntent(R.id.compact_next_btn, nextPi)
            } else {
                rv.setViewVisibility(R.id.compact_pager_row, View.GONE)
            }

            // Bottom action: Nudge if active, Open App otherwise
            if (isActive) {
                rv.setInt(
                    R.id.compact_action_btn,
                    "setBackgroundResource",
                    if (isBreaching) R.drawable.bg_widget_nudge_coral else R.drawable.bg_widget_nudge_slate,
                )
                rv.setTextViewText(R.id.compact_action_btn, "🔔 Nudge")
                rv.setTextColor(R.id.compact_action_btn, Color.WHITE)
                val nudgePi = PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 20 + 5,
                    Intent(context, CompactNightWatchWidgetProvider::class.java).apply {
                        action = WidgetUpdater.ACTION_NUDGE
                        putExtra(WidgetUpdater.EXTRA_RECEIVER_ID, friend.userId)
                        putExtra(WidgetUpdater.EXTRA_RECEIVER_USERNAME, friend.username)
                        putExtra(WidgetUpdater.EXTRA_APP_CONTEXT, friend.appLabel)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                rv.setOnClickPendingIntent(R.id.compact_action_btn, nudgePi)
            } else {
                rv.setInt(R.id.compact_action_btn, "setBackgroundResource", R.drawable.bg_widget_nudge_slate)
                rv.setTextViewText(R.id.compact_action_btn, "Open App")
                rv.setTextColor(R.id.compact_action_btn, Color.parseColor("#FFA5B4FC"))
                rv.setOnClickPendingIntent(R.id.compact_action_btn, openAppPi)
            }

            appWidgetManager.updateAppWidget(appWidgetId, rv)
        }
    }
}
