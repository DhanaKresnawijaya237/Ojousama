package com.ojousama.ittgtb.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.ojousama.ittgtb.auth.AuthManager
import com.ojousama.ittgtb.auth.AuthProviderKind
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.network.AnalyticsSummaryResponse
import com.ojousama.ittgtb.network.ApiException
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
import com.ojousama.ittgtb.tracking.NightDateCalculator
import com.ojousama.ittgtb.tracking.OemSurvivalProfile
import com.ojousama.ittgtb.tracking.PermissionChecker
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.tracking.TrackerHealthWorker
import com.ojousama.ittgtb.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong

enum class ToastTone {
    DEFAULT,
    SUCCESS,
    WARN,
    ERROR,
}

data class ToastMessage(
    val id: Long,
    val text: String,
    val tone: ToastTone = ToastTone.DEFAULT,
)

data class AnalyticsFriendTarget(
    val userId: String,
    val username: String,
)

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
    private val toastSeq = AtomicLong(0L)

    // Phase 1 tracker state
    val trackerState: StateFlow<LiveTrackerState> = BedtimeTrackerService.state

    val recentSessions: StateFlow<List<UsageSessionEntity>> = db.usageSessionDao()
        .observeRecentSessions(limit = 120)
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

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    val installationId: String = prefs.installationId

    // Auth, Guest, Avatar & Live WebSocket state
    private val _isSignedIn = MutableStateFlow(authManager.isSignedIn)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _authProviderKind = MutableStateFlow(authManager.providerKind)
    val authProviderKind: StateFlow<AuthProviderKind> = _authProviderKind.asStateFlow()

    private val _authEmail = MutableStateFlow(authManager.email)
    val authEmail: StateFlow<String?> = _authEmail.asStateFlow()

    private val _remotePhotoUrl = MutableStateFlow(authManager.photoUrl)
    val remotePhotoUrl: StateFlow<String?> = _remotePhotoUrl.asStateFlow()

    private val _localAvatarPath = MutableStateFlow(prefs.localAvatarPath)
    val localAvatarPath: StateFlow<String?> = _localAvatarPath.asStateFlow()

    private val _avatarVersion = MutableStateFlow(0L)
    val avatarVersion: StateFlow<Long> = _avatarVersion.asStateFlow()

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

    // Analytics & Streaks state (null target = viewing own stats)
    private val _analyticsDays = MutableStateFlow(7)
    val analyticsDays: StateFlow<Int> = _analyticsDays.asStateFlow()

    private val _analyticsTarget = MutableStateFlow<AnalyticsFriendTarget?>(null)
    val analyticsTarget: StateFlow<AnalyticsFriendTarget?> = _analyticsTarget.asStateFlow()

    private val _analyticsSummary = MutableStateFlow<AnalyticsSummaryResponse?>(null)
    val analyticsSummary: StateFlow<AnalyticsSummaryResponse?> = _analyticsSummary.asStateFlow()

    private val _analyticsBlockedReason = MutableStateFlow<String?>(null)
    val analyticsBlockedReason: StateFlow<String?> = _analyticsBlockedReason.asStateFlow()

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

    fun showToast(text: String, tone: ToastTone = ToastTone.DEFAULT) {
        _toast.value = ToastMessage(
            id = toastSeq.incrementAndGet(),
            text = text,
            tone = tone,
        )
    }

    fun dismissToast(id: Long) {
        if (_toast.value?.id == id) {
            _toast.value = null
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    private fun refreshAuthIdentityState() {
        _isSignedIn.value = authManager.isSignedIn
        _authProviderKind.value = authManager.providerKind
        _authEmail.value = authManager.email
        _remotePhotoUrl.value = authManager.photoUrl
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
                refreshFriendsDashboard(silent = true)
            }
        }
    }

    /** Called in Activity ON_START: connects foreground-only WebSocket & refreshes snapshot. */
    fun onAppForegrounded() {
        refreshPermissions()
        if (_isSignedIn.value && _userProfile.value?.usernameConfirmed == true) {
            liveWs.connect()
            refreshFriendsDashboard(silent = true)
            if (_analyticsSummary.value != null) {
                loadAnalytics(days = _analyticsDays.value, showSuccessToast = false)
            } else {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { backfillRunner.runForCompletedNight(force = false) }
                    runCatching { uploader.flushPendingSessions() }
                }
            }
        } else if (_isSignedIn.value && _userProfile.value == null && !_authLoading.value) {
            syncBackendSession()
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
                refreshAuthIdentityState()
                syncBackendSessionInternal(null)
                showToast("Signed in as ${email.trim()}", ToastTone.SUCCESS)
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
                refreshAuthIdentityState()
                syncBackendSessionInternal(null)
                showToast("Account created! Pick your @handle.", ToastTone.SUCCESS)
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
                refreshAuthIdentityState()
                syncBackendSessionInternal(null)
                showToast("Signed in with Google.", ToastTone.SUCCESS)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Google sign-in failed"
            } finally {
                _authLoading.value = false
            }
        }
    }

    /** Cloud Guest via Firebase Anonymous Auth — full cloud sync & friends, upgradeable later. */
    fun signInAsGuest() {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.signInAnonymously()
                refreshAuthIdentityState()
                syncBackendSessionInternal(null)
                showToast("Signed in as Cloud Guest — pick your @handle!", ToastTone.SUCCESS)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Guest sign-in failed"
            } finally {
                _authLoading.value = false
            }
        }
    }

    /** Links Email/Password to an active Cloud Guest account without losing UID, friends, or streak. */
    fun upgradeGuestWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.linkGuestWithEmail(email, password)
                refreshAuthIdentityState()
                showToast("Guest account upgraded to ${email.trim()}!", ToastTone.SUCCESS)
                onSuccess()
            } catch (e: FirebaseAuthUserCollisionException) {
                _authError.value = "That email already has an account. Sign out of guest to sign into it."
            } catch (e: Exception) {
                _authError.value = e.message ?: "Could not upgrade guest account"
            } finally {
                _authLoading.value = false
            }
        }
    }

    /** Links Google to an active Cloud Guest account without losing UID, friends, or streak. */
    fun upgradeGuestWithGoogle(activityContext: Context, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                authManager.linkGuestWithGoogle(activityContext)
                refreshAuthIdentityState()
                showToast("Guest account linked with Google!", ToastTone.SUCCESS)
                onSuccess()
            } catch (e: FirebaseAuthUserCollisionException) {
                _authError.value = "That Google account is already registered. Sign out of guest to sign into it."
            } catch (e: Exception) {
                _authError.value = e.message ?: "Could not link Google account"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun confirmOnboarding(
        username: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        graceMinutes: Int,
    ) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            try {
                val clean = username.trim().lowercase()
                val startStr = "%02d:%02d".format(startHour, startMinute)
                val endStr = "%02d:%02d".format(endHour, endMinute)
                syncBackendSessionInternal(
                    chosenUsername = clean,
                    bedtimeStart = startStr,
                    bedtimeEnd = endStr,
                    graceMinutes = graceMinutes,
                )
                // Verify the backend persisted the onboarding schedule; fallback to PATCH if needed
                val currentProfile = _userProfile.value
                if (currentProfile != null &&
                    (currentProfile.bedtimeStart != startStr ||
                        currentProfile.bedtimeEnd != endStr ||
                        currentProfile.graceMinutes != graceMinutes)
                ) {
                    val patched = apiClient.updateSettings(
                        UpdateSettingsRequest(
                            timezone = ZoneId.systemDefault().id,
                            bedtimeStart = startStr,
                            bedtimeEnd = endStr,
                            graceMinutes = graceMinutes,
                        )
                    )
                    _userProfile.value = patched
                    applyRemoteScheduleLocally(patched)
                }
                showToast("Welcome to Ojousama, @$clean!", ToastTone.SUCCESS)
            } catch (e: Exception) {
                _authError.value = e.message ?: "Could not complete setup"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun signOut() {
        liveWs.disconnect()
        viewModelScope.launch {
            // Best-effort: clear this device's FCM token on the backend before dropping Firebase auth
            if (_isSignedIn.value) {
                withTimeoutOrNull(3_000L) {
                    runCatching {
                        apiClient.updateSettings(UpdateSettingsRequest(fcmToken = ""))
                    }
                }
            }
            authManager.signOut()
            refreshAuthIdentityState()
            _userProfile.value = null
            _liveFriends.value = emptyList()
            _friendsList.value = FriendsListResponse()
            _searchResults.value = emptyList()
            _analyticsTarget.value = null
            _analyticsSummary.value = null
            _analyticsBlockedReason.value = null
            _selectedNightDetail.value = null
            _authError.value = null
            WidgetUpdater.clearAndUpdate(appContext)
            showToast("Signed out.")
        }
    }

    fun saveLocalAvatar(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: throw IllegalStateException("Could not read selected image")

                val maxDim = 256
                val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also { decoded.recycle() }
                } else {
                    decoded
                }

                val outFile = File(appContext.filesDir, "profile_avatar.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                scaled.recycle()

                prefs.localAvatarPath = outFile.absolutePath
                withContext(Dispatchers.Main) {
                    _localAvatarPath.value = outFile.absolutePath
                    _avatarVersion.value = System.currentTimeMillis()
                    showToast("Profile photo updated.", ToastTone.SUCCESS)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showToast("Could not save photo: ${e.message}", ToastTone.ERROR)
                }
            }
        }
    }

    fun clearLocalAvatar() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.localAvatarPath?.let { runCatching { File(it).delete() } }
            prefs.localAvatarPath = null
            withContext(Dispatchers.Main) {
                _localAvatarPath.value = null
                _avatarVersion.value = System.currentTimeMillis()
                showToast("Custom profile photo removed.")
            }
        }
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

    private suspend fun syncBackendSessionInternal(
        chosenUsername: String?,
        bedtimeStart: String? = null,
        bedtimeEnd: String? = null,
        graceMinutes: Int? = null,
    ) {
        val fcmToken = authManager.getFcmTokenOrNull()
        val resp = apiClient.syncSession(
            AuthSessionRequest(
                username = chosenUsername,
                fcmToken = fcmToken,
                timezone = ZoneId.systemDefault().id,
                bedtimeStart = bedtimeStart,
                bedtimeEnd = bedtimeEnd,
                graceMinutes = graceMinutes,
            )
        )
        _userProfile.value = resp.user
        parseIsoMs(resp.serverNow)?.let { serverMs ->
            _clockOffsetMs.value = serverMs - System.currentTimeMillis()
        }
        applyRemoteScheduleLocally(resp.user)
        syncPrivatePackagesFromProfile(resp.user)

        if (resp.user.usernameConfirmed) {
            liveWs.connect()
            refreshFriendsDashboard(silent = true)
            viewModelScope.launch(Dispatchers.IO) { uploader.flushPendingSessions() }
        }
    }

    private fun syncPrivatePackagesFromProfile(profile: UserProfileDto) {
        val remote = profile.privatePackages.toSet()
        val local = prefs.privatePackages
        if (remote.isNotEmpty()) {
            prefs.privatePackages = remote
            _privatePackages.value = remote
        } else if (local.isNotEmpty()) {
            // Preserve previously masked local apps by syncing them up to the server
            syncPrivatePackagesToServer(local)
        }
    }

    private fun syncPrivatePackagesToServer(packages: Set<String>) {
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            try {
                val updated = apiClient.updateSettings(
                    UpdateSettingsRequest(privatePackages = packages.sorted())
                )
                _userProfile.value = updated
                // Immediately refresh own Stats if loaded so masked/unmasked apps update live
                if (_analyticsTarget.value == null && _analyticsSummary.value != null) {
                    loadAnalytics(days = _analyticsDays.value, showSuccessToast = false)
                }
            } catch (_: Exception) {
                // Local prefs already saved; will retry on next toggle or session sync
            }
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

    fun refreshFriendsDashboard(silent: Boolean = false) {
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            _isRefreshingFriends.value = true
            try {
                if (_userProfile.value == null) {
                    syncBackendSessionInternal(null)
                }
                val liveResp = apiClient.getFriendsLive()
                parseIsoMs(liveResp.serverNow)?.let { serverMs ->
                    _clockOffsetMs.value = serverMs - System.currentTimeMillis()
                }
                _liveFriends.value = liveResp.friends
                _friendsList.value = apiClient.listFriends()
                WidgetUpdater.pushSnapshotAndUpdate(appContext, liveResp.friends, _clockOffsetMs.value)
                if (!silent) showToast("Live presence synced.", ToastTone.SUCCESS)
            } catch (e: Exception) {
                if (!silent) showToast("Refresh failed: ${e.message}", ToastTone.ERROR)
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
                showToast("Friend request sent to @$username", ToastTone.SUCCESS)
                refreshFriendsDashboard(silent = true)
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to send request", ToastTone.WARN)
            }
        }
    }

    fun acceptFriendRequest(friendshipId: String, username: String? = null) {
        viewModelScope.launch {
            try {
                apiClient.acceptFriendRequest(friendshipId)
                val msg = if (username != null) "You and @$username are now friends!" else "Friend request accepted!"
                showToast(msg, ToastTone.SUCCESS)
                refreshFriendsDashboard(silent = true)
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to accept request", ToastTone.ERROR)
            }
        }
    }

    fun declineFriendRequest(friendshipId: String) {
        viewModelScope.launch {
            try {
                apiClient.declineFriendRequest(friendshipId)
                showToast("Request removed.")
                refreshFriendsDashboard(silent = true)
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to update request", ToastTone.ERROR)
            }
        }
    }

    fun removeFriend(friendshipId: String, username: String? = null) {
        viewModelScope.launch {
            try {
                apiClient.removeFriend(friendshipId)
                showToast(if (username != null) "Removed @$username." else "Friend removed.")
                refreshFriendsDashboard(silent = true)
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to remove friend", ToastTone.ERROR)
            }
        }
    }

    fun sendNudge(
        receiverId: String,
        username: String,
        appContext: String?,
        customMessage: String? = null,
    ) {
        val cleanMsg = customMessage?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
        viewModelScope.launch {
            try {
                apiClient.sendNudge(
                    SendNudgeRequest(
                        receiverId = receiverId,
                        appContext = appContext,
                        message = cleanMsg,
                    )
                )
                val feedback = if (cleanMsg != null) {
                    "🌙 Sent \"$cleanMsg\" to @$username"
                } else {
                    "🌙 Nudged @$username to go to sleep!"
                }
                showToast(feedback, ToastTone.SUCCESS)
            } catch (e: Exception) {
                showToast(e.message ?: "Could not nudge @$username", ToastTone.WARN)
            }
        }
    }

    fun selectAnalyticsTarget(target: AnalyticsFriendTarget?) {
        _analyticsTarget.value = target
        _analyticsSummary.value = null
        _analyticsBlockedReason.value = null
        _selectedNightDetail.value = null
        loadAnalytics(days = _analyticsDays.value, showSuccessToast = false)
    }

    fun loadAnalytics(days: Int = _analyticsDays.value, showSuccessToast: Boolean = false) {
        if (!_isSignedIn.value) return
        _analyticsDays.value = days
        val target = _analyticsTarget.value
        viewModelScope.launch {
            _isLoadingAnalytics.value = true
            _analyticsBlockedReason.value = null
            try {
                if (target == null) {
                    // Reconcile any newly completed night & flush local Room sessions before fetching stats
                    withContext(Dispatchers.IO) {
                        runCatching { backfillRunner.runForCompletedNight(force = false) }
                        runCatching { uploader.flushPendingSessions() }
                    }
                }
                val summary = if (target == null) {
                    apiClient.getAnalyticsSummary(days)
                } else {
                    apiClient.getFriendAnalyticsSummary(target.userId, days)
                }
                _analyticsSummary.value = summary
                if (target == null) {
                    _userProfile.value = _userProfile.value?.copy(
                        currentStreak = summary.currentStreak,
                        longestStreak = summary.longestStreak,
                    )
                }
                if (showSuccessToast) showToast("Analytics refreshed.", ToastTone.SUCCESS)
            } catch (e: ApiException) {
                if (e.code == 403 && target != null) {
                    _analyticsSummary.value = null
                    _analyticsBlockedReason.value = e.message ?: "@${target.username} has turned off stats sharing."
                } else {
                    showToast("Analytics load failed: ${e.message}", ToastTone.ERROR)
                }
            } catch (e: Exception) {
                showToast("Analytics load failed: ${e.message}", ToastTone.ERROR)
            } finally {
                _isLoadingAnalytics.value = false
            }
        }
    }

    fun loadNightDetail(nightDate: String) {
        if (!_isSignedIn.value) return
        val target = _analyticsTarget.value
        viewModelScope.launch {
            _isLoadingAnalytics.value = true
            try {
                _selectedNightDetail.value = if (target == null) {
                    apiClient.getNightDetail(nightDate)
                } else {
                    apiClient.getFriendNightDetail(target.userId, nightDate)
                }
            } catch (e: Exception) {
                showToast("Could not load night $nightDate: ${e.message}", ToastTone.ERROR)
            } finally {
                _isLoadingAnalytics.value = false
            }
        }
    }

    fun setShareStatsWithFriends(enabled: Boolean) {
        val current = _userProfile.value
        if (current != null) {
            _userProfile.value = current.copy(shareStatsWithFriends = enabled)
        }
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            try {
                val updated = apiClient.updateSettings(
                    UpdateSettingsRequest(shareStatsWithFriends = enabled)
                )
                _userProfile.value = updated
                showToast(
                    if (enabled) "Friends can now view your sleep stats."
                    else "Sleep stats sharing turned off.",
                    ToastTone.SUCCESS,
                )
            } catch (e: Exception) {
                if (current != null) {
                    _userProfile.value = current
                }
                showToast("Could not update privacy setting: ${e.message}", ToastTone.ERROR)
            }
        }
    }

    fun clearNightDetail() {
        _selectedNightDetail.value = null
    }

    fun clearAnalyticsRange(
        fromDate: String,
        toDate: String,
        onComplete: () -> Unit = {},
    ) {
        if (!_isSignedIn.value) return
        viewModelScope.launch {
            _isLoadingAnalytics.value = true
            try {
                val res = apiClient.clearAnalyticsRange(fromDate, toDate)
                withContext(Dispatchers.IO) {
                    db.usageSessionDao().deleteDateRange(fromDate, toDate)
                    // Prevent MorningBackfillRunner from immediately re-importing a night the user just cleared
                    val latestNight = NightDateCalculator.latestCompletedNightDate(
                        Instant.now(),
                        prefs.getSchedule(),
                    ).toString()
                    if (latestNight >= fromDate && latestNight <= toDate) {
                        prefs.lastBackfilledNightDate = latestNight
                    }
                }
                _userProfile.value = _userProfile.value?.copy(
                    currentStreak = res.currentStreak,
                    longestStreak = res.longestStreak,
                )
                val rangeLabel = if (fromDate == toDate) fromDate else "$fromDate to $toDate"
                showToast(
                    "Cleared data for $rangeLabel (${res.deletedSummaries} nights, ${res.deletedSessions} sessions).",
                    ToastTone.SUCCESS,
                )
                onComplete()
                loadAnalytics(days = _analyticsDays.value, showSuccessToast = false)
            } catch (e: Exception) {
                showToast("Could not clear data: ${e.message}", ToastTone.ERROR)
                _isLoadingAnalytics.value = false
            }
        }
    }

    private fun applyWsDelta(msg: WsIncomingMessage) {
        val uid = msg.userId ?: return
        val current = _liveFriends.value
        val idx = current.indexOfFirst { it.userId == uid }
        if (idx == -1) {
            refreshFriendsDashboard(silent = true)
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
        WidgetUpdater.pushSnapshotAndUpdate(appContext, next, _clockOffsetMs.value)
    }

    // --- Phase 1 Tracking & Settings Controls ---

    fun refreshPermissions(showFeedback: Boolean = false) {
        val snap = PermissionChecker.snapshot(appContext)
        _permissions.value = snap
        if (prefs.monitoringEnabled && snap.hasUsageAccess) {
            if (!BedtimeTrackerService.isRunning) {
                BedtimeTrackerService.startSafely(appContext, "ActivityResume")
                TrackerHealthWorker.schedule(appContext)
            } else {
                BedtimeTrackerService.syncScreenStateIfRunning(appContext)
            }
        }
        if (showFeedback) {
            if (snap.allCoreGranted) {
                showToast("All 3 core permissions verified ✓", ToastTone.SUCCESS)
            } else {
                showToast("Some permissions still need attention.", ToastTone.WARN)
            }
        }
    }

    fun startMonitoring() {
        prefs.monitoringEnabled = true
        TrackerHealthWorker.schedule(appContext)
        val started = BedtimeTrackerService.startSafely(appContext, "UserTap")
        if (started) {
            showToast("Tracker service resumed.", ToastTone.SUCCESS)
        } else {
            showToast("Could not start service — check notification & battery permissions.", ToastTone.WARN)
        }
    }

    fun stopMonitoring() {
        prefs.monitoringEnabled = false
        BedtimeTrackerService.stop(appContext)
        showToast("Tracker service paused.")
    }

    fun runManualBackfill() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = backfillRunner.runForCompletedNight(force = true)
            val uploaded = if (result.sessionsRecorded > 0) uploader.flushPendingSessions() else 0
            withContext(Dispatchers.Main) {
                if (result.skippedReason != null) {
                    showToast("Backfill skipped: ${result.skippedReason}", ToastTone.WARN)
                } else {
                    showToast(
                        "Backfill (${result.nightDate}): ${result.sessionsRecorded} intervals, synced $uploaded.",
                        ToastTone.SUCCESS,
                    )
                }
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
        val current = _schedule.value
        val now = Instant.ofEpochMilli(System.currentTimeMillis() + _clockOffsetMs.value)
        if (NightDateCalculator.isInsideBedtime(now, current)) {
            val unlockAt = "%02d:%02d".format(current.bedtimeEnd.hour, current.bedtimeEnd.minute)
            showToast(
                "Bedtime schedule is locked during active bedtime (unlocks at $unlockAt).",
                ToastTone.WARN,
            )
            return
        }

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
                    applyRemoteScheduleLocally(updated)
                    showToast("Bedtime schedule saved & synced.", ToastTone.SUCCESS)
                } catch (e: ApiException) {
                    if (e.code == 409) {
                        showToast(e.message ?: "Bedtime schedule is locked during active bedtime.", ToastTone.WARN)
                    } else {
                        showToast("Could not save schedule: ${e.message}", ToastTone.WARN)
                    }
                } catch (e: Exception) {
                    showToast("Could not save schedule: ${e.message}", ToastTone.WARN)
                }
            }
        } else {
            prefs.bedtimeStartHour = startHour
            prefs.bedtimeStartMinute = startMinute
            prefs.bedtimeEndHour = endHour
            prefs.bedtimeEndMinute = endMinute
            prefs.graceMinutes = graceMinutes
            _schedule.value = prefs.getSchedule()
            showToast("Bedtime schedule saved locally.", ToastTone.SUCCESS)
        }
    }

    fun updateApiBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            prefs.apiBaseUrl = clean
            _apiBaseUrl.value = clean
            showToast("Backend API URL updated.", ToastTone.SUCCESS)
            if (_isSignedIn.value) {
                liveWs.disconnect()
                syncBackendSession()
            }
        } else {
            showToast("URL must start with https:// or http://", ToastTone.WARN)
        }
    }

    fun togglePrivateApp(packageName: String, appLabel: String? = null) {
        val updated = prefs.togglePrivatePackage(packageName)
        _privatePackages.value = updated
        val isNowPrivate = packageName in updated
        val name = appLabel ?: packageName
        showToast(
            if (isNowPrivate) "$name masked as \"Private App\"." else "$name set to Visible.",
            ToastTone.DEFAULT,
        )
        syncPrivatePackagesToServer(updated)
    }

    fun setPrivateAppsBatch(packageNames: Collection<String>, masked: Boolean) {
        if (packageNames.isEmpty()) return
        val updated = prefs.privatePackages.toMutableSet()
        if (masked) {
            updated.addAll(packageNames)
        } else {
            updated.removeAll(packageNames.toSet())
        }
        prefs.privatePackages = updated
        _privatePackages.value = updated
        showToast(
            if (masked) "Masked ${packageNames.size} apps as \"Private App\"."
            else "Set ${packageNames.size} apps to Visible.",
            ToastTone.SUCCESS,
        )
        syncPrivatePackagesToServer(updated)
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            db.trackerLogDao().clearAll()
            withContext(Dispatchers.Main) {
                showToast("Diagnostics log cleared.")
            }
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
            appendLine("User: ${_userProfile.value?.username ?: "(signed out)"} (${authProviderKind.value}) | WS: ${wsState.value}")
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
