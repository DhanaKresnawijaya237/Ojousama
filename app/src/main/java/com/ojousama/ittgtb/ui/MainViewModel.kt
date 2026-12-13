package com.ojousama.ittgtb.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.network.AnalyticsSummaryResponse
import com.ojousama.ittgtb.network.AuthSessionRequest
import com.ojousama.ittgtb.network.FriendLiveStateDto
import com.ojousama.ittgtb.network.FriendsListResponse
import com.ojousama.ittgtb.network.LivePresenceWebSocket
import com.ojousama.ittgtb.network.NightDetailResponse
import com.ojousama.ittgtb.network.OjousamaApiClient
import com.ojousama.ittgtb.network.SendNudgeRequest
import com.ojousama.ittgtb.network.TelemetryUploader
import com.ojousama.ittgtb.network.UpdateSettingsRequest
import com.ojousama.ittgtb.network.UserProfileDto
import com.ojousama.ittgtb.network.UserSearchItem
import com.ojousama.ittgtb.network.WsConnectionState
import com.ojousama.ittgtb.network.WsIncomingMessage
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
    private val authManager = AuthManager()
    private val apiClient = OjousamaApiClient(prefs, authManager)
    private val uploader = TelemetryUploader(appContext)
    private val liveWs = LivePresenceWebSocket(apiClient, prefs, authManager, viewModelScope)

    // Phase 1 tracker state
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

    private val _apiBaseUrl = MutableStateFlow(prefs.apiBaseUrl)
    val apiBaseUrl: StateFlow<String> = _apiBaseUrl.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val installationId: String = prefs.installationId

    // Phase 2 Auth, Friends & Live WebSocket state
    private val _isSignedIn = MutableStateFlow(authManager.isSignedIn)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfileDto?>(null)
    val userProfile: StateFlow<UserProfileDto?> = _userProfile.asStateFlow()

    private val _liveFriends = MutableStateFlow<List<FriendLiveStateDto>>(emptyList())
    val liveFriends: StateFlow<List<FriendLiveStateDto>> = _liveFriends.asStateFlow()

    private val _friendsList = MutableStateFlow(FriendsListResponse())
    val friendsList: StateFlow<FriendsListResponse> = _friendsList.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UserSearchItem>>(emptyList())
    val searchResults: StateFlow<List<UserSearchItem>> = _searchResults.asStateFlow()

    private val _isRefreshingFriends = MutableStateFlow(false)
    val isRefreshingFriends: StateFlow<Boolean> = _isRefreshingFriends.asStateFlow()

    val wsState: StateFlow<WsConnectionState> = liveWs.connectionState

    private val _clockOffsetMs = MutableStateFlow(0L)
    val clockOffsetMs: StateFlow<Long> = _clockOffsetMs.asStateFlow()

    // Phase 4 Analytics & Streaks state
    private val _analyticsDays = MutableStateFlow(30)
    val analyticsDays: StateFlow<Int> = _analyticsDays.asStateFlow()

    private val _analyticsSummary = MutableStateFlow<AnalyticsSummaryResponse?>(null)
    val analyticsSummary: StateFlow<AnalyticsSummaryResponse?> = _analyticsSummary.asStateFlow()

    private val _selectedNightDetail = MutableStateFlow<NightDetailResponse?>(null)
    val selectedNightDetail: StateFlow<NightDetailResponse?> = _selectedNightDetail.asStateFlow()

    private val _isLoadingAnalytics = MutableStateFlow(false)
    val isLoadingAnalytics: StateFlow<Boolean> = _isLoadingAnalytics.asStateFlow()

    init {
        loadInstalledApps()
        refreshPermissions()
        observeWebSocketStreams()

        if (authManager.isSignedIn) {
            syncBackendSession()
        }
    }

    private fun observeWebSocketStreams() {
        viewModelScope.launch {
            liveWs.clockOffsetMs.collect { offset ->
                _clockOffsetMs.value = offset
            }
        }
        viewModelScope.launch {
            liveWs.events.collect { msg ->
                applyWsDelta(msg)
            }
        }
        viewModelScope.launch {
            liveWs.reconnected.collect {
                refreshFriendsDashboard()
            }
        }
    }

    /** Called in Activity ON_START: connects foreground-only WebSocket & refreshes snapshot. */
    fun onAppForegrounded() {
        refreshPermissions()
        if (_isSignedIn.value && _userProfile.value?.usernameConfirmed == true) {
            liveWs.connect()
            refreshFriendsDashboard()
        }
    }

    /** Called in Activity ON_STOP: closes WebSocket immediately (spec §7.2). */
    fun onAppBackgrounded() {
        liveWs.disconnect()
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.signInWithEmail(email, password)
                _isSignedIn.value = true
                syncBackendSessionInternal(null)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Sign-in failed"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun signUpWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.signUpWithEmail(email, password)
                _isSignedIn.value = true
                syncBackendSessionInternal(null)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Sign-up failed"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.signInWithGoogle(activityContext)
                _isSignedIn.value = true
                syncBackendSessionInternal(null)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Google sign-in failed"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun confirmUsername(username: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                syncBackendSessionInternal(username.trim().lowercase())
            } catch (e: Exception) {
                _authError.value = e.message ?: "Could not set username"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun signOut() {
        liveWs.disconnect()
        authManager.signOut()
        _isSignedIn.value = false
        _userProfile.value = null
        _liveFriends.value = emptyList()
        _friendsList.value = FriendsListResponse()
        _searchResults.value = emptyList()
        _authError.value = null
    }

    fun syncBackendSession() {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                syncBackendSessionInternal(null)
            } catch (e: Exception) {
                _authError.value = "Backend sync failed (may be waking up): ${e.message}"
            } finally {
                _authLoading.value = false
            }
        }
    }

    private suspend fun syncBackendSessionInternal(chosenUsername: String?) {
        val fcmToken = authManager.getFcmTokenOrNull()
        val resp = apiClient.syncSession(
            AuthSessionRequest(
                username = chosenUsername,
                fcmToken = fcmToken,
                timezone = ZoneId.systemDefault().id,
            )
        )
        _userProfile.value = resp.user
        parseIsoMs(resp.serverNow)?.let { serverMs ->
            _clockOffsetMs.value = serverMs - System.currentTimeMillis()
        }
        applyRemoteScheduleLocally(resp.user)

        if (resp.user.usernameConfirmed) {
            liveWs.connect()
            refreshFriendsDashboard()
            // Flush any buffered Room sessions now that we're authenticated
            viewModelScope.launch(Dispatchers.IO) { uploader.flushPendingSessions() }
        }
    }

    private fun applyRemoteScheduleLocally(profile: UserProfileDto) {
        val startParts = profile.bedtimeStart.split(":")
        val endParts = profile.bedtimeEnd.split(":")
        if (startParts.size >= 2 && endParts.size >= 2) {
            prefs.bedtimeStartHour = startParts[0].toIntOrNull() ?: prefs.bedtimeStartHour
            prefs.bedtimeStartMinute = startParts[1].toIntOrNull() ?: prefs.bedtimeStartMinute
            prefs.bedtimeEndHour = endParts[0].toIntOrNull() ?: prefs.bedtimeEndHour
            prefs.bedtimeEndMinute = endParts[1].toIntOrNull() ?: prefs.bedtimeEndMinute
        }
        prefs.graceMinutes = profile.graceMinutes
        _schedule.value = prefs.getSchedule()
    }

    fun refreshFriendsDashboard() {
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            _isRefreshingFriends.value = true
            try {
                val liveResp = apiClient.getFriendsLive()
                parseIsoMs(liveResp.serverNow)?.let { serverMs ->
                    _clockOffsetMs.value = serverMs - System.currentTimeMillis()
                }
                _liveFriends.value = liveResp.friends
                _friendsList.value = apiClient.listFriends()
            } catch (e: Exception) {
                _statusBanner.value = "Refresh failed: ${e.message}"
            } finally {
                _isRefreshingFriends.value = false
            }
        }
    }

    fun searchUsers(query: String) {
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                _searchResults.value = apiClient.searchUsers(query)
            } catch (_: Exception) {
                // Ignore transient search errors
            }
        }
    }

    fun sendFriendRequest(username: String) {
        viewModelScope.launch {
            try {
                apiClient.sendFriendRequest(username)
                _statusBanner.value = "Friend request sent to @$username"
                refreshFriendsDashboard()
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Failed to send request"
            }
        }
    }

    fun acceptFriendRequest(friendshipId: String) {
        viewModelScope.launch {
            try {
                apiClient.acceptFriendRequest(friendshipId)
                _statusBanner.value = "Friend request accepted!"
                refreshFriendsDashboard()
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Failed to accept request"
            }
        }
    }

    fun declineFriendRequest(friendshipId: String) {
        viewModelScope.launch {
            try {
                apiClient.declineFriendRequest(friendshipId)
                refreshFriendsDashboard()
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Failed to decline request"
            }
        }
    }

    fun removeFriend(friendshipId: String) {
        viewModelScope.launch {
            try {
                apiClient.removeFriend(friendshipId)
                _statusBanner.value = "Friend removed."
                refreshFriendsDashboard()
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Failed to remove friend"
            }
        }
    }

    fun sendNudge(receiverId: String, username: String, appContext: String?) {
        viewModelScope.launch {
            try {
                apiClient.sendNudge(
                    SendNudgeRequest(
                        receiverId = receiverId,
                        appContext = appContext,
                    )
                )
                _statusBanner.value = "🌙 Nudged @$username to go to sleep!"
            } catch (e: Exception) {
                _statusBanner.value = e.message ?: "Could not nudge @$username"
            }
        }
    }

    fun loadAnalytics(days: Int = _analyticsDays.value) {
        if (!_isSignedIn.value) return
        _analyticsDays.value = days
        viewModelScope.launch {
            _isLoadingAnalytics.value = true
            try {
                val summary = apiClient.getAnalyticsSummary(days)
                _analyticsSummary.value = summary
                // Keep cached profile streaks fresh
                _userProfile.value = _userProfile.value?.copy(
                    currentStreak = summary.currentStreak,
                    longestStreak = summary.longestStreak,
                )
            } catch (e: Exception) {
                _statusBanner.value = "Analytics load failed: ${e.message}"
            } finally {
                _isLoadingAnalytics.value = false
            }
        }
    }

    fun loadNightDetail(nightDate: String) {
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            _isLoadingAnalytics.value = true
            try {
                _selectedNightDetail.value = apiClient.getNightDetail(nightDate)
            } catch (e: Exception) {
                _statusBanner.value = "Could not load night $nightDate: ${e.message}"
            } finally {
                _isLoadingAnalytics.value = false
            }
        }
    }

    fun clearNightDetail() {
        _selectedNightDetail.value = null
    }

    private fun applyWsDelta(msg: WsIncomingMessage) {
        val uid = msg.userId ?: return
        val current = _liveFriends.value
        val idx = current.indexOfFirst { it.userId == uid }
        if (idx == -1) {
            // New friend accepted on another device — refresh full snapshot
            refreshFriendsDashboard()
            return
        }
        val old = current[idx]
        val updated = when (msg.type) {
            "friend_state_updated" -> old.copy(
                isScreenOn = msg.isScreenOn ?: old.isScreenOn,
                appLabel = msg.appLabel,
                stateStartedAt = msg.stateStartedAt ?: old.stateStartedAt,
                updatedAt = msg.updatedAt ?: old.updatedAt,
                staleAfter = msg.staleAfter,
                trackingHealth = msg.trackingHealth ?: "ok",
                isInBedtime = msg.isInBedtime ?: old.isInBedtime,
            )

            "friend_offline" -> old.copy(
                isScreenOn = false,
                trackingHealth = msg.trackingHealth ?: "offline",
                updatedAt = msg.updatedAt ?: old.updatedAt,
                staleAfter = null,
            )

            else -> old
        }
        val next = current.toMutableList()
        next[idx] = updated
        _liveFriends.value = next
    }

    // --- Phase 1 Tracking & Settings Controls ---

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
        BedtimeTrackerService.stop(appContext)
        _statusBanner.value = "Monitoring paused locally."
    }

    fun runManualBackfill() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = backfillRunner.runForCompletedNight(force = true)
            val uploaded = if (result.sessionsRecorded > 0) uploader.flushPendingSessions() else 0
            _statusBanner.value = if (result.skippedReason != null) {
                "Backfill skipped: ${result.skippedReason}"
            } else {
                "Backfill for ${result.nightDate}: ${result.sessionsRecorded} intervals (${result.bedtimeUsageSec}s bedtime, synced $uploaded)."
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

        if (_isSignedIn.value) {
            viewModelScope.launch {
                try {
                    val updated = apiClient.updateSettings(
                        UpdateSettingsRequest(
                            timezone = ZoneId.systemDefault().id,
                            bedtimeStart = "%02d:%02d".format(startHour, startMinute),
                            bedtimeEnd = "%02d:%02d".format(endHour, endMinute),
                            graceMinutes = graceMinutes,
                        )
                    )
                    _userProfile.value = updated
                    _statusBanner.value = "Bedtime schedule saved & synced."
                } catch (e: Exception) {
                    _statusBanner.value = "Saved locally; server sync failed: ${e.message}"
                }
            }
        } else {
            _statusBanner.value = "Bedtime schedule saved locally."
        }
    }

    fun updateApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            prefs.apiBaseUrl = clean
            _apiBaseUrl.value = clean
            _statusBanner.value = "API endpoint updated to $clean"
            if (_isSignedIn.value) {
                liveWs.disconnect()
                syncBackendSession()
            }
        } else {
            _statusBanner.value = "URL must start with https:// or http://"
        }
    }

    fun togglePrivateApp(packageName: String) {
        _privatePackages.value = prefs.togglePrivatePackage(packageName)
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
            appendLine("=== Ojousama Survival Diagnostics ===")
            appendLine("Device: ${oemProfile.manufacturerDisplay} (Risk: ${oemProfile.riskLevel})")
            appendLine("Install ID: $installationId | API: ${prefs.apiBaseUrl}")
            appendLine("User: ${_userProfile.value?.username ?: "(signed out)"} | WS: ${wsState.value}")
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

    private fun parseIsoMs(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}
