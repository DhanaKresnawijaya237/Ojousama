package com.ojousama.ittgtb.tracking

import android.app.KeyguardManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.network.TelemetryUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

enum class TrackingHealth {
    OK,
    PERMISSION_REVOKED,
    DEGRADED,
}

data class LiveTrackerState(
    val isServiceRunning: Boolean = false,
    val isScreenUnlocked: Boolean = false,
    val currentAppPackage: String? = null,
    val currentAppLabel: String? = null,
    val currentAppRedacted: Boolean = false,
    val stateStartedAtMs: Long = System.currentTimeMillis(),
    val trackingHealth: TrackingHealth = TrackingHealth.OK,
    val lastSeq: Long = 0L,
    val lastPollAtMs: Long = 0L,
)

/**
 * Always-on Foreground Service (`specialUse`) implementing spec §4.1–§4.3:
 * - Dynamic Screen Receiver for ACTION_SCREEN_ON, ACTION_SCREEN_OFF, ACTION_USER_PRESENT
 * - Smart 4-second polling loop that runs ONLY while the screen is unlocked
 * - 5-second debounce before promoting transient app switches to live presence
 * - Local Room buffering of completed usage intervals (flushed on screen off and every 5 minutes)
 * - Automatic Morning OS Backfill on first unlock after bedtime_end
 */
class BedtimeTrackerService : LifecycleService() {

    private lateinit var prefs: TrackerPreferences
    private lateinit var db: TrackingDatabase
    private lateinit var appResolver: AppResolver
    private lateinit var backfillRunner: MorningBackfillRunner
    private lateinit var uploader: TelemetryUploader

    private var pollingJob: Job? = null
    private var keyguardWatchJob: Job? = null
    private var isReceiverRegistered = false

    // Active debounced foreground session tracking
    private var candidatePackage: String? = null
    private var candidateFirstSeenMs: Long = 0L

    private var activeRawPackage: String? = null
    private var activeResolved: ResolvedApp? = null
    private var activeStartedAtMs: Long = 0L
    private var lastPeriodicFlushMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> handleScreenOff()
                Intent.ACTION_USER_PRESENT -> handleScreenUnlocked()
                Intent.ACTION_SCREEN_ON -> handleScreenOn()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = TrackerPreferences(this)
        db = TrackingDatabase.getInstance(this)
        appResolver = AppResolver(this)
        backfillRunner = MorningBackfillRunner(this, prefs, db, appResolver)
        uploader = TelemetryUploader(this)

        NotificationHelper.createChannels(this)
        NotificationHelper.clearDegradedAlert(this)

        startForegroundCompat("Bedtime accountability active")
        registerScreenReceiver()

        isRunning = true
        val unlockedNow = isScreenInteractive() && !isKeyguardLocked()
        val health = evaluateHealth()
        _state.value = LiveTrackerState(
            isServiceRunning = true,
            isScreenUnlocked = unlockedNow,
            stateStartedAtMs = System.currentTimeMillis(),
            trackingHealth = health,
        )

        logAsync("SERVICE", "BedtimeTrackerService started (unlocked=$unlockedNow, health=$health)")

        if (unlockedNow) {
            startSmartPolling()
            triggerMorningBackfillIfDue()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                prefs.monitoringEnabled = false
                logAsync("SERVICE", "Monitoring paused by user")
                flushActiveSession(System.currentTimeMillis())
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_RUN_BACKFILL -> {
                lifecycleScope.launch(Dispatchers.IO) {
                    backfillRunner.runForCompletedNight(force = true)
                }
            }

            ACTION_START, ACTION_SYNC_SCREEN_STATE -> {
                reconcileScreenState("onStartCommand:${intent.action}")
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        flushActiveSession(System.currentTimeMillis())
        pollingJob?.cancel()
        pollingJob = null
        keyguardWatchJob?.cancel()
        keyguardWatchJob = null
        unregisterScreenReceiver()
        isRunning = false
        _state.value = _state.value.copy(
            isServiceRunning = false,
            isScreenUnlocked = false,
        )
        logAsync("SERVICE", "BedtimeTrackerService destroyed")
        super.onDestroy()
    }

    private fun startForegroundCompat(statusText: String) {
        val notification = NotificationHelper.buildTrackingNotification(this, statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.NOTIFICATION_ID_FGS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID_FGS, notification)
        }
    }

    private fun registerScreenReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        // System broadcasts (ACTION_SCREEN_ON/OFF, ACTION_USER_PRESENT) require RECEIVER_EXPORTED
        // on Android 14+ (API 34+) so OEMs don't drop unlock events after sleep/Doze.
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        isReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        isReceiverRegistered = false
    }

    private fun handleScreenOff() {
        val now = System.currentTimeMillis()
        keyguardWatchJob?.cancel()
        keyguardWatchJob = null
        pollingJob?.cancel()
        pollingJob = null

        flushActiveSession(now, flushAfter = true)
        candidatePackage = null
        candidateFirstSeenMs = 0L

        val health = evaluateHealth()
        val seq = prefs.nextSeq()
        _state.value = _state.value.copy(
            isScreenUnlocked = false,
            currentAppPackage = null,
            currentAppLabel = null,
            currentAppRedacted = false,
            stateStartedAtMs = now,
            lastSeq = seq,
            trackingHealth = health,
        )
        logAsync("SCREEN", "Screen locked (seq=$seq) — polling paused")
        lifecycleScope.launch(Dispatchers.IO) {
            uploader.uploadLiveState(
                seq = seq,
                isScreenOn = false,
                appPackage = null,
                appLabel = null,
                elapsedMs = 0L,
                health = health,
            )
            uploader.flushPendingSessions()
        }
    }

    private fun handleScreenOn() {
        if (!isKeyguardLocked()) {
            handleScreenUnlocked()
            return
        }
        // Biometric/face unlock on many OEMs finishes 100-500ms after SCREEN_ON and may skip
        // ACTION_USER_PRESENT. Watch keyguard briefly while the screen is awake, then stop.
        keyguardWatchJob?.cancel()
        keyguardWatchJob = lifecycleScope.launch(Dispatchers.IO) {
            repeat(20) {
                delay(1_000L)
                if (!isScreenInteractive()) return@launch
                if (!isKeyguardLocked()) {
                    handleScreenUnlocked()
                    return@launch
                }
            }
        }
    }

    private fun reconcileScreenState(source: String) {
        val unlockedNow = isScreenInteractive() && !isKeyguardLocked()
        if (unlockedNow && (!_state.value.isScreenUnlocked || pollingJob?.isActive != true)) {
            logAsync("SCREEN", "Reconciled unlocked state ($source) — resuming polling")
            handleScreenUnlocked()
        } else if (!unlockedNow && _state.value.isScreenUnlocked) {
            handleScreenOff()
        }
    }

    private fun handleScreenUnlocked() {
        keyguardWatchJob?.cancel()
        keyguardWatchJob = null
        if (_state.value.isScreenUnlocked && pollingJob?.isActive == true) return
        val now = System.currentTimeMillis()
        val health = evaluateHealth()
        val seq = prefs.nextSeq()

        _state.value = _state.value.copy(
            isScreenUnlocked = true,
            stateStartedAtMs = now,
            lastSeq = seq,
            trackingHealth = health,
        )
        logAsync("SCREEN", "Screen unlocked (seq=$seq, health=$health) — resuming polling")
        startSmartPolling()
        triggerMorningBackfillIfDue()
    }

    private fun startSmartPolling() {
        if (pollingJob?.isActive == true) return
        lastPeriodicFlushMs = System.currentTimeMillis()

        pollingJob = lifecycleScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!isScreenInteractive() || isKeyguardLocked()) {
                    handleScreenOff()
                    break
                }
                pollForegroundApp()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun pollForegroundApp() {
        val now = System.currentTimeMillis()
        if (!PermissionChecker.hasUsageStatsPermission(this)) {
            if (_state.value.trackingHealth != TrackingHealth.PERMISSION_REVOKED) {
                val seq = prefs.nextSeq()
                _state.value = _state.value.copy(
                    trackingHealth = TrackingHealth.PERMISSION_REVOKED,
                    lastSeq = seq,
                    lastPollAtMs = now,
                )
                logAsync("PERMISSION", "PACKAGE_USAGE_STATS revoked during polling")
                lifecycleScope.launch(Dispatchers.IO) {
                    uploader.uploadLiveState(
                        seq = seq,
                        isScreenOn = true,
                        appPackage = null,
                        appLabel = null,
                        elapsedMs = 0L,
                        health = TrackingHealth.PERMISSION_REVOKED,
                    )
                }
            }
            return
        }

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val recentPackage = queryMostRecentForegroundPackage(usm, now)

        // Periodic 5-minute flush during continuous app use (spec §4.2)
        if (activeResolved != null && now - lastPeriodicFlushMs >= PERIODIC_FLUSH_MS) {
            checkpointActiveSession(now)
            lastPeriodicFlushMs = now
            lifecycleScope.launch(Dispatchers.IO) {
                uploader.flushPendingSessions()
            }
        }

        if (recentPackage == null) {
            _state.value = _state.value.copy(
                trackingHealth = TrackingHealth.OK,
                lastPollAtMs = now,
            )
            return
        }

        val resolved = appResolver.resolve(recentPackage, prefs.privatePackages)
        if (resolved == null) {
            // System UI / Launcher / IME — keep current candidate cleared so brief launcher passes don't spam
            _state.value = _state.value.copy(
                trackingHealth = TrackingHealth.OK,
                lastPollAtMs = now,
            )
            return
        }

        if (recentPackage == activeRawPackage) {
            // Re-evaluate redaction in case the user toggled privacy mid-session
            if (resolved != activeResolved) {
                activeResolved = resolved
                _state.value = _state.value.copy(
                    currentAppPackage = resolved.packageName,
                    currentAppLabel = resolved.label,
                    currentAppRedacted = resolved.isRedacted,
                )
            }
            candidatePackage = null
            candidateFirstSeenMs = 0L
            _state.value = _state.value.copy(
                trackingHealth = TrackingHealth.OK,
                lastPollAtMs = now,
            )
            return
        }

        // 5-second debounce before promoting a new foreground app (spec §4.2)
        if (candidatePackage != recentPackage) {
            candidatePackage = recentPackage
            candidateFirstSeenMs = now
            _state.value = _state.value.copy(
                trackingHealth = TrackingHealth.OK,
                lastPollAtMs = now,
            )
            return
        }

        val elapsedSinceFirstSeen = now - candidateFirstSeenMs
        if (elapsedSinceFirstSeen >= DEBOUNCE_MS) {
            // Promote candidate to active foreground app
            flushActiveSession(candidateFirstSeenMs, flushAfter = true)

            activeRawPackage = recentPackage
            activeResolved = resolved
            activeStartedAtMs = candidateFirstSeenMs
            lastPeriodicFlushMs = now
            candidatePackage = null
            candidateFirstSeenMs = 0L

            val seq = prefs.nextSeq()
            val elapsedMs = (now - activeStartedAtMs).coerceAtLeast(0L)
            _state.value = _state.value.copy(
                isScreenUnlocked = true,
                currentAppPackage = resolved.packageName,
                currentAppLabel = resolved.label,
                currentAppRedacted = resolved.isRedacted,
                stateStartedAtMs = activeStartedAtMs,
                trackingHealth = TrackingHealth.OK,
                lastSeq = seq,
                lastPollAtMs = now,
            )
            logAsync("APP", "Active app -> ${resolved.label} (seq=$seq, redacted=${resolved.isRedacted})")
            lifecycleScope.launch(Dispatchers.IO) {
                uploader.uploadLiveState(
                    seq = seq,
                    isScreenOn = true,
                    appPackage = resolved.packageName,
                    appLabel = resolved.label,
                    elapsedMs = elapsedMs,
                    health = TrackingHealth.OK,
                )
            }
        } else {
            _state.value = _state.value.copy(
                trackingHealth = TrackingHealth.OK,
                lastPollAtMs = now,
            )
        }
    }

    private fun queryMostRecentForegroundPackage(usm: UsageStatsManager, nowMs: Long): String? {
        // Look back 30 seconds first; if no transition happened (user stayed in same app), keep activeRawPackage.
        val events = MorningBackfillRunner.queryEventRecords(usm, nowMs - LOOKBACK_WINDOW_MS, nowMs)
        var latestResumed: String? = null
        var latestTs = 0L
        for (e in events) {
            if (e.kind == UsageEventKind.ACTIVITY_RESUMED && e.timestampMs >= latestTs) {
                latestTs = e.timestampMs
                latestResumed = e.packageName
            }
        }
        return latestResumed ?: activeRawPackage
    }

    /** Writes completed interval for the current active app to Room and resets active tracking. */
    private fun flushActiveSession(endMs: Long, flushAfter: Boolean = false) {
        val resolved = activeResolved ?: return
        val startMs = activeStartedAtMs
        activeRawPackage = null
        activeResolved = null
        activeStartedAtMs = 0L

        if (endMs - startMs < MIN_RECORDED_SESSION_MS) return
        persistSessionAsync(resolved, startMs, endMs, flushAfter = flushAfter)
    }

    /** Flushes elapsed slice during long continuous sessions while keeping active session open. */
    private fun checkpointActiveSession(nowMs: Long) {
        val resolved = activeResolved ?: return
        val startMs = activeStartedAtMs
        if (nowMs - startMs < MIN_RECORDED_SESSION_MS) return
        activeStartedAtMs = nowMs
        persistSessionAsync(resolved, startMs, nowMs, flushAfter = true)
    }

    private fun persistSessionAsync(
        resolved: ResolvedApp,
        startMs: Long,
        endMs: Long,
        flushAfter: Boolean = false,
    ) {
        val schedule = prefs.getSchedule()
        val segments = NightDateCalculator.splitInterval(
            startedAtMs = startMs,
            endedAtMs = endMs,
            schedule = schedule,
            retainAllSegments = true,
        )
        if (segments.isEmpty()) return

        lifecycleScope.launch(Dispatchers.IO) {
            val entities = segments.mapNotNull { seg ->
                if (seg.durationSec <= 0) return@mapNotNull null
                UsageSessionEntity(
                    clientSessionId = UUID.randomUUID().toString(),
                    nightDate = seg.nightDate.toString(),
                    source = "live",
                    appPackage = resolved.packageName,
                    appLabel = resolved.label,
                    startedAtMs = seg.startedAtMs,
                    endedAtMs = seg.endedAtMs,
                    durationSec = seg.durationSec,
                    duringBedtime = seg.duringBedtime,
                    synced = false,
                )
            }
            if (entities.isNotEmpty()) {
                db.usageSessionDao().insertAllIgnore(entities)
                if (flushAfter) {
                    uploader.flushPendingSessions()
                }
            }
        }
    }

    private fun triggerMorningBackfillIfDue() {
        lifecycleScope.launch(Dispatchers.IO) {
            val result = backfillRunner.runForCompletedNight(now = Instant.now(), force = false)
            if (result.sessionsRecorded > 0) {
                uploader.flushPendingSessions()
            }
        }
    }

    private fun evaluateHealth(): TrackingHealth {
        if (!PermissionChecker.hasUsageStatsPermission(this)) {
            return TrackingHealth.PERMISSION_REVOKED
        }
        return TrackingHealth.OK
    }

    private fun isScreenInteractive(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    private fun isKeyguardLocked(): Boolean {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isKeyguardLocked
    }

    private fun logAsync(category: String, message: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = System.currentTimeMillis(),
                    category = category,
                    message = message,
                )
            )
            db.trackerLogDao().trimOldLogs()
        }
    }

    companion object {
        private const val POLL_INTERVAL_MS = 4_000L
        private const val DEBOUNCE_MS = 5_000L
        private const val LOOKBACK_WINDOW_MS = 30_000L
        private const val PERIODIC_FLUSH_MS = 5 * 60 * 1000L
        private const val MIN_RECORDED_SESSION_MS = 2_000L

        const val ACTION_START = "com.ojousama.ittgtb.action.START"
        const val ACTION_STOP = "com.ojousama.ittgtb.action.STOP"
        const val ACTION_RUN_BACKFILL = "com.ojousama.ittgtb.action.RUN_BACKFILL"
        const val ACTION_SYNC_SCREEN_STATE = "com.ojousama.ittgtb.action.SYNC_SCREEN_STATE"

        @Volatile
        var isRunning: Boolean = false
            private set

        private val _state = MutableStateFlow(LiveTrackerState())
        val state: StateFlow<LiveTrackerState> = _state.asStateFlow()

        /**
         * Safely starts the Foreground Service, catching Android 12+ background start restrictions
         * and falling back to a local notification if battery optimization exemption isn't granted.
         */
        fun startSafely(context: Context, source: String): Boolean {
            val appContext = context.applicationContext
            val intent = Intent(appContext, BedtimeTrackerService::class.java).apply {
                action = ACTION_START
            }
            return try {
                ContextCompat.startForegroundService(appContext, intent)
                true
            } catch (e: Exception) {
                // Covers ForegroundServiceStartNotAllowedException on API 31+
                NotificationHelper.postDegradedAlert(
                    appContext,
                    "Android blocked background restart ($source). Tap to reopen Ojousama and enable Battery Optimization exemption.",
                )
                _state.value = _state.value.copy(
                    isServiceRunning = false,
                    trackingHealth = TrackingHealth.DEGRADED,
                )
                false
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            appContext.stopService(Intent(appContext, BedtimeTrackerService::class.java))
        }

        /** Nudge an already-running service to reconcile screen/keyguard state if an OEM dropped USER_PRESENT. */
        fun syncScreenStateIfRunning(context: Context) {
            if (!isRunning) return
            val appContext = context.applicationContext
            runCatching {
                appContext.startService(
                    Intent(appContext, BedtimeTrackerService::class.java).apply {
                        action = ACTION_SYNC_SCREEN_STATE
                    }
                )
            }
        }
    }
}
