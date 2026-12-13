package com.ojousama.ittgtb.data

import android.content.Context
import android.content.SharedPreferences
import com.ojousama.ittgtb.BuildConfig
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class TrackerPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val installationId: String
        get() {
            val existing = prefs.getString(KEY_INSTALLATION_ID, null)
            if (existing != null) return existing
            val created = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_INSTALLATION_ID, created).apply()
            return created
        }

    @Synchronized
    fun nextSeq(): Long {
        val next = prefs.getLong(KEY_SEQ, 0L) + 1L
        prefs.edit().putLong(KEY_SEQ, next).apply()
        return next
    }

    var monitoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONITORING_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_MONITORING_ENABLED, value).apply()

    var bedtimeStartHour: Int
        get() = prefs.getInt(KEY_BEDTIME_START_HOUR, 23)
        set(value) = prefs.edit().putInt(KEY_BEDTIME_START_HOUR, value.coerceIn(0, 23)).apply()

    var bedtimeStartMinute: Int
        get() = prefs.getInt(KEY_BEDTIME_START_MINUTE, 30)
        set(value) = prefs.edit().putInt(KEY_BEDTIME_START_MINUTE, value.coerceIn(0, 59)).apply()

    var bedtimeEndHour: Int
        get() = prefs.getInt(KEY_BEDTIME_END_HOUR, 7)
        set(value) = prefs.edit().putInt(KEY_BEDTIME_END_HOUR, value.coerceIn(0, 23)).apply()

    var bedtimeEndMinute: Int
        get() = prefs.getInt(KEY_BEDTIME_END_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_BEDTIME_END_MINUTE, value.coerceIn(0, 59)).apply()

    var graceMinutes: Int
        get() = prefs.getInt(KEY_GRACE_MINUTES, 5)
        set(value) = prefs.edit().putInt(KEY_GRACE_MINUTES, value.coerceIn(0, 60)).apply()

    var privatePackages: Set<String>
        get() = prefs.getStringSet(KEY_PRIVATE_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_PRIVATE_PACKAGES, value.toSet()).apply()

    var lastBackfilledNightDate: String?
        get() = prefs.getString(KEY_LAST_BACKFILLED_NIGHT, null)
        set(value) = prefs.edit().putString(KEY_LAST_BACKFILLED_NIGHT, value).apply()

    var lastHeartbeatEpochMs: Long
        get() = prefs.getLong(KEY_LAST_HEARTBEAT_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_HEARTBEAT_MS, value).apply()

    var apiBaseUrl: String
        get() = prefs.getString(KEY_API_BASE_URL, BuildConfig.API_BASE_URL)
            ?.takeIf { it.isNotBlank() } ?: BuildConfig.API_BASE_URL
        set(value) = prefs.edit().putString(KEY_API_BASE_URL, value.trim()).apply()

    var localAvatarPath: String?
        get() = prefs.getString(KEY_LOCAL_AVATAR_PATH, null)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value.isNullOrBlank()) {
                prefs.edit().remove(KEY_LOCAL_AVATAR_PATH).apply()
            } else {
                prefs.edit().putString(KEY_LOCAL_AVATAR_PATH, value).apply()
            }
        }

    fun getSchedule(): BedtimeSchedule = BedtimeSchedule(
        bedtimeStart = LocalTime.of(bedtimeStartHour, bedtimeStartMinute),
        bedtimeEnd = LocalTime.of(bedtimeEndHour, bedtimeEndMinute),
        graceMinutes = graceMinutes,
        zoneId = ZoneId.systemDefault(),
    )

    fun togglePrivatePackage(packageName: String): Set<String> {
        val updated = privatePackages.toMutableSet()
        if (!updated.add(packageName)) {
            updated.remove(packageName)
        }
        privatePackages = updated
        return updated
    }

    companion object {
        private const val PREFS_NAME = "ojousama_tracker_prefs"
        private const val KEY_INSTALLATION_ID = "installation_id"
        private const val KEY_SEQ = "telemetry_seq"
        private const val KEY_MONITORING_ENABLED = "monitoring_enabled"
        private const val KEY_BEDTIME_START_HOUR = "bedtime_start_hour"
        private const val KEY_BEDTIME_START_MINUTE = "bedtime_start_minute"
        private const val KEY_BEDTIME_END_HOUR = "bedtime_end_hour"
        private const val KEY_BEDTIME_END_MINUTE = "bedtime_end_minute"
        private const val KEY_GRACE_MINUTES = "grace_minutes"
        private const val KEY_PRIVATE_PACKAGES = "private_packages"
        private const val KEY_LAST_BACKFILLED_NIGHT = "last_backfilled_night_date"
        private const val KEY_LAST_HEARTBEAT_MS = "last_heartbeat_epoch_ms"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_LOCAL_AVATAR_PATH = "local_avatar_path"
    }
}
