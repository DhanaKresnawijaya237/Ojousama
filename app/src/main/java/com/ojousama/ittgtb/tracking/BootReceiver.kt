package com.ojousama.ittgtb.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restarts the Foreground Service and re-schedules WorkManager after device reboot or app update.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val appContext = context.applicationContext
        val prefs = TrackerPreferences(appContext)
        TrackerHealthWorker.schedule(appContext)

        if (!prefs.monitoringEnabled) return

        val started = BedtimeTrackerService.startSafely(appContext, action)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TrackingDatabase.getInstance(appContext).trackerLogDao().insert(
                    TrackerLogEntity(
                        timestampMs = System.currentTimeMillis(),
                        category = "SERVICE",
                        message = "BootReceiver ($action): startSafely=$started",
                    )
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
