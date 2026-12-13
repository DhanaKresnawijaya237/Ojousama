package com.ojousama.ittgtb.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.ojousama.ittgtb.R
import com.ojousama.ittgtb.network.FriendLiveStateDto

class NightWatchListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return NightWatchListFactory(applicationContext)
    }
}

private class NightWatchListFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<FriendLiveStateDto> = emptyList()
    private var serverNowMs: Long = System.currentTimeMillis()

    override fun onCreate() {
        loadData()
    }

    override fun onDataSetChanged() {
        loadData()
    }

    private fun loadData() {
        val offset = WidgetStore.loadClockOffsetMs(context)
        serverNowMs = System.currentTimeMillis() + offset
        items = WidgetStore.sortedFriends(WidgetStore.loadFriends(context), serverNowMs)
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_night_watch_row)
        val friend = items.getOrNull(position) ?: return rv

        val health = WidgetStore.effectiveHealth(friend, serverNowMs)
        val isBreaching = health == "ok" && friend.isScreenOn && friend.isInBedtime
        val isActive = health == "ok" && friend.isScreenOn
        val isResting = health == "ok" && !friend.isScreenOn

        rv.setInt(
            R.id.row_root,
            "setBackgroundResource",
            if (isBreaching) R.drawable.bg_widget_row_breach else R.drawable.bg_widget_row_normal,
        )
        rv.setTextViewText(R.id.row_avatar, WidgetStore.initialsFor(friend.username))
        rv.setTextViewText(R.id.row_username, "@${friend.username}")

        val statusText = when {
            isActive -> friend.appLabel?.takeIf { it.isNotBlank() } ?: "Active"
            isResting -> "Resting"
            health == "degraded" -> "Tracker paused"
            health == "revoked" -> "Permission revoked"
            else -> "Offline"
        }
        val statusColor = when {
            isBreaching -> Color.parseColor("#FFFDA4AF") // Coral 300
            isResting -> Color.parseColor("#FF34D399")   // Mint 400
            else -> Color.parseColor("#FF94A3B8")        // Slate 400
        }
        rv.setTextViewText(R.id.row_status, statusText)
        rv.setTextColor(R.id.row_status, statusColor)

        val baseMs = if (health == "ok") WidgetStore.chronometerBaseMs(friend, serverNowMs) else null
        if (baseMs != null) {
            rv.setViewVisibility(R.id.row_dot, View.VISIBLE)
            rv.setViewVisibility(R.id.row_chronometer, View.VISIBLE)
            rv.setChronometer(R.id.row_chronometer, baseMs, null, true)
            rv.setTextColor(R.id.row_chronometer, statusColor)
        } else {
            rv.setViewVisibility(R.id.row_dot, View.GONE)
            rv.setViewVisibility(R.id.row_chronometer, View.GONE)
        }

        if (isActive) {
            rv.setViewVisibility(R.id.row_nudge_btn, View.VISIBLE)
            rv.setViewVisibility(R.id.row_resting_badge, View.GONE)
            rv.setInt(
                R.id.row_nudge_btn,
                "setBackgroundResource",
                if (isBreaching) R.drawable.bg_widget_nudge_coral else R.drawable.bg_widget_nudge_slate,
            )
            val fillIntent = Intent().apply {
                putExtra(WidgetUpdater.EXTRA_RECEIVER_ID, friend.userId)
                putExtra(WidgetUpdater.EXTRA_RECEIVER_USERNAME, friend.username)
                putExtra(WidgetUpdater.EXTRA_APP_CONTEXT, friend.appLabel)
            }
            rv.setOnClickFillInIntent(R.id.row_nudge_btn, fillIntent)
        } else {
            rv.setViewVisibility(R.id.row_nudge_btn, View.GONE)
            rv.setViewVisibility(R.id.row_resting_badge, if (isResting) View.VISIBLE else View.GONE)
        }

        return rv
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.userId?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
