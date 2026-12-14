package com.ojousama.ittgtb.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ojousama.ittgtb.auth.AuthProviderKind
import com.ojousama.ittgtb.tracking.PermissionChecker
import com.ojousama.ittgtb.ui.components.FloatingBottomNavBar
import com.ojousama.ittgtb.ui.components.FloatingToastHost
import com.ojousama.ittgtb.ui.components.NightBackground
import com.ojousama.ittgtb.ui.screens.AddFriendSheet
import com.ojousama.ittgtb.ui.screens.AnalyticsScreen
import com.ojousama.ittgtb.ui.screens.AuthScreen
import com.ojousama.ittgtb.ui.screens.ClearDataSheet
import com.ojousama.ittgtb.ui.screens.ConfirmActionSheet
import com.ojousama.ittgtb.ui.screens.FriendsDashboardScreen
import com.ojousama.ittgtb.ui.screens.LocalMonitorSheet
import com.ojousama.ittgtb.ui.screens.NightDetailSheet
import com.ojousama.ittgtb.ui.screens.PrivateAppsSheet
import com.ojousama.ittgtb.ui.screens.ProfileSettingsScreen
import com.ojousama.ittgtb.ui.screens.SetupSurvivalSheet
import com.ojousama.ittgtb.ui.screens.UpgradeGuestSheet
import com.ojousama.ittgtb.ui.screens.effectiveFriendHealth
import com.ojousama.ittgtb.ui.theme.OjousamaTheme

private sealed interface ActiveSheet {
    data object AddFriend : ActiveSheet
    data object Monitor : ActiveSheet
    data object Setup : ActiveSheet
    data object PrivateApps : ActiveSheet
    data object ConfirmSignOut : ActiveSheet
    data object UpgradeGuest : ActiveSheet
    data object ClearData : ActiveSheet
    data class ConfirmRemoveFriend(val friendshipId: String, val username: String) : ActiveSheet
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            OjousamaTheme {
                OjousamaRoot(
                    activityContext = this,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun OjousamaRoot(
    activityContext: Context,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isSignedIn by viewModel.isSignedIn.collectAsState()
    val authProviderKind by viewModel.authProviderKind.collectAsState()
    val authEmail by viewModel.authEmail.collectAsState()
    val remotePhotoUrl by viewModel.remotePhotoUrl.collectAsState()
    val localAvatarPath by viewModel.localAvatarPath.collectAsState()
    val avatarVersion by viewModel.avatarVersion.collectAsState()
    val authLoading by viewModel.authLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()

    val liveFriends by viewModel.liveFriends.collectAsState()
    val friendsList by viewModel.friendsList.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val wsState by viewModel.wsState.collectAsState()
    val clockOffsetMs by viewModel.clockOffsetMs.collectAsState()
    val isRefreshingFriends by viewModel.isRefreshingFriends.collectAsState()

    val analyticsDays by viewModel.analyticsDays.collectAsState()
    val analyticsTarget by viewModel.analyticsTarget.collectAsState()
    val analyticsSummary by viewModel.analyticsSummary.collectAsState()
    val analyticsBlockedReason by viewModel.analyticsBlockedReason.collectAsState()
    val selectedNightDetail by viewModel.selectedNightDetail.collectAsState()
    val isLoadingAnalytics by viewModel.isLoadingAnalytics.collectAsState()

    val trackerState by viewModel.trackerState.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val schedule by viewModel.schedule.collectAsState()
    val recentSessions by viewModel.recentSessions.collectAsState()
    val unsyncedCount by viewModel.unsyncedCount.collectAsState()
    val recentLogs by viewModel.recentLogs.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val privatePackages by viewModel.privatePackages.collectAsState()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsState()
    val toast by viewModel.toast.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    // Foreground-only WebSocket lifecycle + permission refresh on resume (spec §7.2)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_RESUME -> viewModel.refreshPermissions()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions()
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.saveLocalAvatar(uri)
        }
    }

    val needsUsername = isSignedIn && userProfile?.usernameConfirmed == false

    NightBackground {
        if (!isSignedIn || needsUsername) {
            AuthScreen(
                isLoading = authLoading,
                needsUsername = needsUsername,
                initialSchedule = schedule,
                errorMessage = authError,
                onClearError = { viewModel.clearAuthError() },
                onEmailSignIn = { email, pw -> viewModel.signInWithEmail(email, pw) },
                onEmailSignUp = { email, pw -> viewModel.signUpWithEmail(email, pw) },
                onGoogleSignIn = { viewModel.signInWithGoogle(activityContext) },
                onGuestSignIn = { viewModel.signInAsGuest() },
                onConfirmOnboarding = { uname, sh, sm, eh, em, grace ->
                    viewModel.confirmOnboarding(uname, sh, sm, eh, em, grace)
                },
                onSignOut = { viewModel.signOut() },
            )
        } else {
            val serverNowMs = System.currentTimeMillis() + clockOffsetMs
            val hasBreachingFriend = liveFriends.any { f ->
                effectiveFriendHealth(f, serverNowMs) == "ok" && f.isScreenOn && f.isInBedtime
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> FriendsDashboardScreen(
                        myProfile = userProfile,
                        providerKind = authProviderKind,
                        localAvatarPath = localAvatarPath,
                        avatarVersion = avatarVersion,
                        remotePhotoUrl = remotePhotoUrl,
                        liveFriends = liveFriends,
                        friendsList = friendsList,
                        wsState = wsState,
                        clockOffsetMs = clockOffsetMs,
                        isRefreshing = isRefreshingFriends,
                        trackerState = trackerState,
                        schedule = schedule,
                        permissions = permissions,
                        privatePackages = privatePackages,
                        unsyncedCount = unsyncedCount,
                        onRefresh = { viewModel.refreshFriendsDashboard() },
                        onOpenAddFriend = { activeSheet = ActiveSheet.AddFriend },
                        onOpenMonitorSheet = { activeSheet = ActiveSheet.Monitor },
                        onOpenSetupSheet = { activeSheet = ActiveSheet.Setup },
                        onAcceptRequest = { id, uname -> viewModel.acceptFriendRequest(id, uname) },
                        onDeclineRequest = { id -> viewModel.declineFriendRequest(id) },
                        onViewFriendStats = { uid, uname ->
                            selectedTab = 1
                            viewModel.selectAnalyticsTarget(AnalyticsFriendTarget(uid, uname))
                        },
                        onRequestRemoveFriend = { id, uname ->
                            activeSheet = ActiveSheet.ConfirmRemoveFriend(id, uname)
                        },
                        onNudgeFriend = { uid, uname, app, customMsg ->
                            viewModel.sendNudge(uid, uname, app, customMsg)
                        },
                    )

                    1 -> AnalyticsScreen(
                        summary = analyticsSummary,
                        selectedDays = analyticsDays,
                        friends = liveFriends,
                        selectedTarget = analyticsTarget,
                        blockedReason = analyticsBlockedReason,
                        isLoading = isLoadingAnalytics,
                        onSelectTarget = { target -> viewModel.selectAnalyticsTarget(target) },
                        onSelectDays = { days -> viewModel.loadAnalytics(days) },
                        onRefresh = { viewModel.loadAnalytics(showSuccessToast = true) },
                        onSelectNight = { nightDate -> viewModel.loadNightDetail(nightDate) },
                        onOpenClearData = { activeSheet = ActiveSheet.ClearData },
                    )

                    2 -> ProfileSettingsScreen(
                        userProfile = userProfile,
                        providerKind = authProviderKind,
                        authEmail = authEmail,
                        localAvatarPath = localAvatarPath,
                        avatarVersion = avatarVersion,
                        remotePhotoUrl = remotePhotoUrl,
                        apiBaseUrl = apiBaseUrl,
                        schedule = schedule,
                        permissions = permissions,
                        trackerState = trackerState,
                        privatePackagesCount = privatePackages.size,
                        recentLogs = recentLogs,
                        onPickAvatarPhoto = {
                            avatarPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearAvatarPhoto = { viewModel.clearLocalAvatar() },
                        onOpenUpgradeGuest = {
                            viewModel.clearAuthError()
                            activeSheet = ActiveSheet.UpgradeGuest
                        },
                        onRequestSignOut = { activeSheet = ActiveSheet.ConfirmSignOut },
                        onSaveSchedule = { sh, sm, eh, em, g ->
                            viewModel.updateSchedule(sh, sm, eh, em, g)
                        },
                        onOpenSetupSheet = { activeSheet = ActiveSheet.Setup },
                        onOpenPrivateAppsSheet = { activeSheet = ActiveSheet.PrivateApps },
                        onOpenMonitorSheet = { activeSheet = ActiveSheet.Monitor },
                        onToggleShareStats = { enabled -> viewModel.setShareStatsWithFriends(enabled) },
                        onSaveApiUrl = { url -> viewModel.updateApiBaseUrl(url) },
                        onCopyDiagnostics = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("Ojousama Diagnostics", viewModel.buildDiagnosticsText())
                            )
                            viewModel.showToast("Diagnostics copied to clipboard.", ToastTone.SUCCESS)
                        },
                        onClearLogs = { viewModel.clearLogs() },
                    )
                }

                // Floating 3-Tab Glass Bottom Navigation Bar
                FloatingBottomNavBar(
                    selectedTab = selectedTab,
                    hasBreachingFriend = hasBreachingFriend,
                    setupIncomplete = !permissions.allCoreGranted,
                    onSelectTab = { idx ->
                        selectedTab = idx
                        if (idx == 1) viewModel.loadAnalytics()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // Bottom Sheets
            when (val sheet = activeSheet) {
                ActiveSheet.AddFriend -> AddFriendSheet(
                    searchResults = searchResults,
                    friendsList = friendsList,
                    onSearchUsers = { q -> viewModel.searchUsers(q) },
                    onSendFriendRequest = { uname -> viewModel.sendFriendRequest(uname) },
                    onCancelOutgoing = { id -> viewModel.declineFriendRequest(id) },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.Monitor -> LocalMonitorSheet(
                    trackerState = trackerState,
                    schedule = schedule,
                    recentSessions = recentSessions,
                    privatePackages = privatePackages,
                    unsyncedCount = unsyncedCount,
                    onStartService = { viewModel.startMonitoring() },
                    onStopService = { viewModel.stopMonitoring() },
                    onRunBackfill = { viewModel.runManualBackfill() },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.Setup -> SetupSurvivalSheet(
                    permissions = permissions,
                    oemProfile = viewModel.oemProfile,
                    onRequestUsageAccess = {
                        try {
                            context.startActivity(PermissionChecker.usageAccessSettingsIntent(context))
                        } catch (_: Exception) {
                            context.startActivity(PermissionChecker.fallbackUsageAccessSettingsIntent())
                        }
                    },
                    onRequestBatteryExemption = {
                        try {
                            context.startActivity(PermissionChecker.batteryOptimizationExemptionIntent(context))
                        } catch (_: Exception) {
                            context.startActivity(PermissionChecker.appDetailsSettingsIntent(context))
                        }
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(PermissionChecker.appDetailsSettingsIntent(context))
                        }
                    },
                    onOpenOemSettings = { PermissionChecker.launchBestOemSettings(context) },
                    onRefreshStatus = { viewModel.refreshPermissions(showFeedback = true) },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.PrivateApps -> PrivateAppsSheet(
                    installedApps = installedApps,
                    privatePackages = privatePackages,
                    onTogglePrivateApp = { pkg, label -> viewModel.togglePrivateApp(pkg, label) },
                    onSetPrivateAppsBatch = { pkgs, masked -> viewModel.setPrivateAppsBatch(pkgs, masked) },
                    onDismiss = { activeSheet = null },
                )

                is ActiveSheet.ConfirmRemoveFriend -> ConfirmActionSheet(
                    title = "Remove @${sheet.username}?",
                    body = "You'll no longer see each other's live bedtime status or be able to send nudges.",
                    confirmLabel = "Remove",
                    onConfirm = {
                        viewModel.removeFriend(sheet.friendshipId, sheet.username)
                        activeSheet = null
                    },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.ConfirmSignOut -> ConfirmActionSheet(
                    title = "Sign out of Ojousama?",
                    body = if (authProviderKind == AuthProviderKind.GUEST) {
                        "You are currently signed in as a Cloud Guest. Signing out without linking Email or Google will lose access to this guest profile."
                    } else {
                        "Overnight live sync will pause until you sign back in."
                    },
                    confirmLabel = "Sign Out",
                    onConfirm = {
                        activeSheet = null
                        viewModel.signOut()
                    },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.UpgradeGuest -> UpgradeGuestSheet(
                    isLoading = authLoading,
                    errorMessage = authError,
                    onClearError = { viewModel.clearAuthError() },
                    onUpgradeWithEmail = { email, pw ->
                        viewModel.upgradeGuestWithEmail(email, pw) {
                            activeSheet = null
                        }
                    },
                    onUpgradeWithGoogle = {
                        viewModel.upgradeGuestWithGoogle(activityContext) {
                            activeSheet = null
                        }
                    },
                    onDismiss = { activeSheet = null },
                )

                ActiveSheet.ClearData -> ClearDataSheet(
                    isLoading = isLoadingAnalytics,
                    onConfirmClear = { fromDate, toDate ->
                        viewModel.clearAnalyticsRange(fromDate, toDate) {
                            activeSheet = null
                        }
                    },
                    onDismiss = { activeSheet = null },
                )

                null -> {}
            }

            // Single-Night Timeline Bottom Sheet (driven by selectedNightDetail)
            selectedNightDetail?.let { detail ->
                NightDetailSheet(
                    detail = detail,
                    bedtimeStartLabel = analyticsSummary?.bedtimeStart ?: userProfile?.bedtimeStart ?: schedule.bedtimeStart.toString(),
                    bedtimeEndLabel = analyticsSummary?.bedtimeEnd ?: userProfile?.bedtimeEnd ?: schedule.bedtimeEnd.toString(),
                    graceMinutes = analyticsSummary?.graceMinutes ?: userProfile?.graceMinutes ?: schedule.graceMinutes,
                    onDismiss = { viewModel.clearNightDetail() },
                )
            }
        }

        // Global Floating Auto-Dismiss Toast Overlay
        FloatingToastHost(
            toast = toast,
            onDismiss = { id -> viewModel.dismissToast(id) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
