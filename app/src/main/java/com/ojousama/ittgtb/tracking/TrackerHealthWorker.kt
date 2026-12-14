package com.ojousama.ittgtb.tracking

import android.content.Context
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.network.TelemetryUploader
import java.util.concurrent.TimeUnit

/**
 * Periodic 15-minute self-healing & permission verification worker (spec §4.3):
 * 1. Verifies Foreground Service liveness; attempts restart if an OEM killed it.
 * 2. Verifies PACKAGE_USAGE_STATS via AppOpsManager.
 * 3. Respects Doze by skipping active heartbeats while the screen is off.
 */
class TrackerHealthWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = TrackerPreferences(applicationContext)
        val db = TrackingDatabase.getInstance(applicationContext)
        val uploader = TelemetryUploader(applicationContext)
        val now = System.currentTimeMillis()

        val pm = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isInteractive = pm?.isInteractive ?: false
        val hasUsageAccess = PermissionChecker.hasUsageStatsPermission(applicationContext)
        val serviceAlive = BedtimeTrackerService.isRunning

        if (!hasUsageAccess) {
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = now,
                    category = "WORKER",
                    message = "15m check: PACKAGE_USAGE_STATS revoked (interactive=$isInteractive)",
                )
            )
            NotificationHelper.postDegradedAlert(
                applicationContext,
                "Usage Access permission was revoked. Tap to restore bedtime monitoring.",
            )
            uploader.uploadHeartbeat(isScreenOn = isInteractive, health = TrackingHealth.PERMISSION_REVOKED)
            return Result.success()
        }

        if (prefs.monitoringEnabled && !serviceAlive) {
            val restarted = BedtimeTrackerService.startSafely(applicationContext, "WorkManager-15m")
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = now,
                    category = "WORKER",
                    message = if (restarted) {
                        "15m self-heal: Foreground Service was dead (OEM kill?) -> restarted successfully"
                    } else {
                        "15m self-heal: Foreground Service dead & background start blocked by OS -> posted alert"
                    },
                )
            )
            if (!restarted) {
                uploader.uploadHeartbeat(isScreenOn = isInteractive, health = TrackingHealth.DEGRADED)
            }
        } else if (isInteractive) {
            if (serviceAlive && !BedtimeTrackerService.state.value.isScreenUnlocked) {
                BedtimeTrackerService.syncScreenStateIfRunning(applicationContext)
            }
            prefs.lastHeartbeatEpochMs = now
            uploader.uploadHeartbeat(isScreenOn = true, health = TrackingHealth.OK)
            uploader.flushPendingSessions()
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = now,
                    category = "WORKER",
                    message = "15m active heartbeat OK (serviceAlive=$serviceAlive, batteryExempt=${PermissionChecker.isIgnoringBatteryOptimizations(applicationContext)})",
                )
            )
        } else {
            // Doze-aware: screen is off, skip active heartbeat telemetry
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = now,
                    category = "WORKER",
                    message = "15m check (screen off / sleeping): serviceAlive=$serviceAlive — heartbeat skipped",
                )
            )
        }

        db.trackerLogDao().trimOldLogs()
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "ojousama_tracker_health_15m"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TrackerHealthWorker>(
                15L,
                TimeUnit.MINUTES,
            ).build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
