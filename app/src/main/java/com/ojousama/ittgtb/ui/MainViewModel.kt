package com.ojousama.ittgtb.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.tracking.AppResolver
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.BedtimeTrackerService
import com.ojousama.ittgtb.tracking.InstalledAppInfo
import com.ojousama.ittgtb.tracking.LiveTrackerState
import com.ojousama.ittgtb.tracking.MorningBackfillRunner
import com.ojousama.ittgtb.tracking.OemSurvivalProfile
import com.ojousama.ittgtb.tracking.PermissionChecker
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.tracking.TrackerHealthWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = TrackerPreferences(appContext)
    private val db = TrackingDatabase.getInstance(appContext)
    private val appResolver = AppResolver(appContext)
    private val backfillRunner = MorningBackfillRunner(appContext, prefs, db, appResolver)

    val trackerState: StateFlow<LiveTrackerState> = BedtimeTrackerService.state

    val recentSessions: StateFlow<List<UsageSessionEntity>> = db.usageSessionDao()
        .observeRecentSessions(limit = 40)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unsyncedCount: StateFlow<Int> = db.usageSessionDao()
        .observeUnsyncedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val recentLogs: StateFlow<List<TrackerLogEntity>> = db.trackerLogDao()
        .observeRecentLogs(limit = 100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _permissions = MutableStateFlow(PermissionChecker.snapshot(appContext))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    val oemProfile: OemSurvivalProfile = PermissionChecker.detectOemProfile()

    private val _schedule = MutableStateFlow(prefs.getSchedule())
    val schedule: StateFlow<BedtimeSchedule> = _schedule.asStateFlow()

    private val _privatePackages = MutableStateFlow(prefs.privatePackages)
    val privatePackages: StateFlow<Set<String>> = _privatePackages.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _monitoringEnabled = MutableStateFlow(prefs.monitoringEnabled)
    val monitoringEnabled: StateFlow<Boolean> = _monitoringEnabled.asStateFlow()

    val installationId: String = prefs.installationId

    init {
        loadInstalledApps()
        refreshPermissions()
    }

    fun refreshPermissions() {
        val snap = PermissionChecker.snapshot(appContext)
        _permissions.value = snap
        if (prefs.monitoringEnabled && snap.hasUsageAccess && !BedtimeTrackerService.isRunning) {
            BedtimeTrackerService.startSafely(appContext, "ActivityResume")
            TrackerHealthWorker.schedule(appContext)
        }
    }

    fun startMonitoring() {
        prefs.monitoringEnabled = true
        _monitoringEnabled.value = true
        TrackerHealthWorker.schedule(appContext)
        val started = BedtimeTrackerService.startSafely(appContext, "UserTap")
        _statusBanner.value = if (started) {
            "Foreground tracking service started."
        } else {
            "Could not start service — check notification & battery permissions."
        }
    }

    fun stopMonitoring() {
        prefs.monitoringEnabled = false
        _monitoringEnabled.value = false
        BedtimeTrackerService.stop(appContext)
        _statusBanner.value = "Monitoring paused locally (Phase 1 testing control)."
    }

    fun runManualBackfill() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = backfillRunner.runForCompletedNight(force = true)
            _statusBanner.value = if (result.skippedReason != null) {
                "Backfill skipped: ${result.skippedReason}"
            } else {
                "Backfill for ${result.nightDate}: ${result.sessionsRecorded} intervals (${result.bedtimeUsageSec}s bedtime)."
            }
        }
    }

    fun updateSchedule(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        graceMinutes: Int,
    ) {
        prefs.bedtimeStartHour = startHour
        prefs.bedtimeStartMinute = startMinute
        prefs.bedtimeEndHour = endHour
        prefs.bedtimeEndMinute = endMinute
        prefs.graceMinutes = graceMinutes
        _schedule.value = prefs.getSchedule()
        _statusBanner.value = "Bedtime schedule saved."
    }

    fun togglePrivateApp(packageName: String) {
        _privatePackages.value = prefs.togglePrivatePackage(packageName)
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            db.trackerLogDao().clearAll()
        }
    }

    fun buildDiagnosticsText(): String {
        val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())
        val snap = _permissions.value
        val s = _schedule.value
        val header = buildString {
            appendLine("=== Ojousama Phase 1 Survival Diagnostics ===")
            appendLine("Device: ${oemProfile.manufacturerDisplay} (Risk: ${oemProfile.riskLevel})")
            appendLine("Install ID: $installationId")
            appendLine("Service running: ${trackerState.value.isServiceRunning}, Health: ${trackerState.value.trackingHealth}")
            appendLine("UsageAccess=${snap.hasUsageAccess}, BatteryExempt=${snap.isIgnoringBatteryOptimizations}, Notif=${snap.hasNotificationsPermission}")
            appendLine("Schedule: ${s.bedtimeStart} -> ${s.bedtimeEnd} (grace ${s.graceMinutes}m, tz=${s.zoneId})")
            appendLine("Buffered Room sessions: ${recentSessions.value.size} (unsynced=${unsyncedCount.value})")
            appendLine("--- Recent Logs ---")
        }
        val logLines = recentLogs.value.take(60).joinToString("\n") { log ->
            "[${fmt.format(Instant.ofEpochMilli(log.timestampMs))}] [${log.category}] ${log.message}"
        }
        return header + logLines
    }

    private fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = appResolver.listUserLaunchableApps()
        }
    }
}
