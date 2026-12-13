package com.ojousama.ittgtb.widget

import android.content.Context
import android.os.SystemClock
import com.ojousama.ittgtb.network.FriendLiveStateDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant

object WidgetStore {

    private const val PREFS_NAME = "ojousama_widget_cache"
    private const val KEY_FRIENDS_JSON = "friends_json"
    private const val KEY_CLOCK_OFFSET_MS = "clock_offset_ms"
    private const val KEY_UPDATED_AT_MS = "updated_at_ms"
    private const val KEY_COMPACT_PAGE_PREFIX = "compact_page_"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun saveSnapshot(
        context: Context,
        friends: List<FriendLiveStateDto>,
        clockOffsetMs: Long,
    ) {
        val encoded = runCatching {
            json.encodeToString(ListSerializer(FriendLiveStateDto.serializer()), friends)
        }.getOrNull() ?: return

        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FRIENDS_JSON, encoded)
            .putLong(KEY_CLOCK_OFFSET_MS, clockOffsetMs)
            .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun loadFriends(context: Context): List<FriendLiveStateDto> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FRIENDS_JSON, null)
            ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(FriendLiveStateDto.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun loadClockOffsetMs(context: Context): Long {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_CLOCK_OFFSET_MS, 0L)
    }

    fun getCompactPage(context: Context, appWidgetId: Int): Int {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_COMPACT_PAGE_PREFIX + appWidgetId, 0)
    }

    fun setCompactPage(context: Context, appWidgetId: Int, page: Int) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_COMPACT_PAGE_PREFIX + appWidgetId, page.coerceAtLeast(0))
            .apply()
    }

    fun effectiveHealth(friend: FriendLiveStateDto, serverNowMs: Long): String {
        val staleMs = parseIsoMs(friend.staleAfter)
        if (friend.isScreenOn && friend.trackingHealth == "ok" && staleMs != null && serverNowMs > staleMs) {
            return "offline"
        }
        return friend.trackingHealth
    }

    fun sortedFriends(friends: List<FriendLiveStateDto>, serverNowMs: Long): List<FriendLiveStateDto> {
        return friends.sortedWith(
            compareBy<FriendLiveStateDto> { f ->
                val h = effectiveHealth(f, serverNowMs)
                when {
                    h == "ok" && f.isScreenOn && f.isInBedtime -> 0 // Breaching past bedtime first
                    h == "ok" && f.isScreenOn -> 1                  // Active daytime
                    h == "ok" && !f.isScreenOn -> 2                 // Resting
                    h == "degraded" -> 3
                    else -> 4                                       // Offline / revoked
                }
            }.thenBy { it.username.lowercase() }
        )
    }

    fun initialsFor(username: String): String {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) return "OJ"
        val parts = clean.split('_', '-', '.', ' ').filter { it.isNotEmpty() }
        return if (parts.size >= 2) {
            "${parts[0][0]}${parts[1][0]}".uppercase()
        } else {
            clean.take(2).uppercase()
        }
    }

    /**
     * Computes a native Android Chronometer base (`SystemClock.elapsedRealtime() - elapsedMs`)
     * anchored to the server timestamp so the widget ticks live at zero battery cost.
     */
    fun chronometerBaseMs(friend: FriendLiveStateDto, serverNowMs: Long): Long? {
        val startedMs = parseIsoMs(friend.stateStartedAt) ?: parseIsoMs(friend.updatedAt) ?: return null
        val elapsedMs = (serverNowMs - startedMs).coerceAtLeast(0L)
        return SystemClock.elapsedRealtime() - elapsedMs
    }

    fun parseIsoMs(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
    }
}
