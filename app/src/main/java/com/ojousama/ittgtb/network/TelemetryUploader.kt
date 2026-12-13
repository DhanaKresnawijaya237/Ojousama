package com.ojousama.ittgtb.network

import android.content.Context
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.tracking.TrackingHealth
import java.time.Instant

/**
 * Coordinates cold-start-resilient telemetry uploads from the Android tracking engine
 * to the stateless Ojousama Rust API (spec §4.2, §5.4, §7.1).
 */
class TelemetryUploader(context: Context) {

    private val prefs = TrackerPreferences(context)
    private val db = TrackingDatabase.getInstance(context)
    private val authManager = AuthManager()
    private val apiClient = OjousamaApiClient(prefs, authManager)

    suspend fun uploadLiveState(
        seq: Long,
        isScreenOn: Boolean,
        appPackage: String?,
        appLabel: String?,
        elapsedMs: Long,
        health: TrackingHealth,
    ) {
        if (!authManager.isSignedIn) return
        try {
            apiClient.sendTelemetryState(
                TelemetryStateRequest(
                    installationId = prefs.installationId,
                    seq = seq,
                    isScreenOn = isScreenOn,
                    appPackage = appPackage,
                    appLabel = appLabel,
                    elapsedMs = elapsedMs.coerceAtLeast(0L),
                    trackingHealth = healthToWire(health),
                )
            )
        } catch (e: Exception) {
            logSyncError("Telemetry state upload failed (seq=$seq): ${e.message}")
        }
    }

    suspend fun uploadHeartbeat(isScreenOn: Boolean, health: TrackingHealth) {
        if (!authManager.isSignedIn) return
        try {
            apiClient.sendHeartbeat(
                TelemetryHeartbeatRequest(
                    isScreenOn = isScreenOn,
                    trackingHealth = healthToWire(health),
                )
            )
        } catch (e: Exception) {
            logSyncError("Heartbeat upload failed: ${e.message}")
        }
    }

    /** Flushes pending Room sessions in batches of 100 and marks them synced on success. */
    suspend fun flushPendingSessions(): Int {
        if (!authManager.isSignedIn) return 0
        var totalUploaded = 0
        try {
            while (true) {
                val batch = db.usageSessionDao().getUnsyncedBatch(limit = 100)
                if (batch.isEmpty()) break

                val payload = TelemetrySessionsBatchRequest(
                    sessions = batch.map { row ->
                        TelemetrySessionInput(
                            clientSessionId = row.clientSessionId,
                            source = row.source,
                            appPackage = row.appPackage,
                            appLabel = row.appLabel,
                            startedAt = Instant.ofEpochMilli(row.startedAtMs).toString(),
                            endedAt = Instant.ofEpochMilli(row.endedAtMs).toString(),
                        )
                    }
                )
                apiClient.uploadSessionsBatch(payload)
                db.usageSessionDao().markSynced(batch.map { it.id })
                totalUploaded += batch.size
                if (batch.size < 100) break
            }
        } catch (e: Exception) {
            logSyncError("Session batch flush failed (buffered safely in Room): ${e.message}")
        }
        return totalUploaded
    }

    private suspend fun logSyncError(msg: String) {
        db.trackerLogDao().insert(
            TrackerLogEntity(
                timestampMs = System.currentTimeMillis(),
                category = "SYNC",
                message = msg,
            )
        )
    }

    companion object {
        fun healthToWire(health: TrackingHealth): String = when (health) {
            TrackingHealth.OK -> "ok"
            TrackingHealth.PERMISSION_REVOKED -> "permission_revoked"
            TrackingHealth.DEGRADED -> "degraded"
        }
    }
}
