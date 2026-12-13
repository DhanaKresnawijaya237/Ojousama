package com.ojousama.ittgtb.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ojousama.ittgtb.tracking.PermissionChecker
import com.ojousama.ittgtb.ui.screens.AnalyticsScreen
import com.ojousama.ittgtb.ui.screens.AuthScreen
import com.ojousama.ittgtb.ui.screens.FriendsDashboardScreen
import com.ojousama.ittgtb.ui.screens.MonitorScreen
import com.ojousama.ittgtb.ui.screens.SettingsAndLogsScreen
import com.ojousama.ittgtb.ui.screens.SetupChecklistScreen
import com.ojousama.ittgtb.ui.theme.MidnightBg
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.OjousamaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OjousamaRoot(
    activityContext: Context,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isSignedIn by viewModel.isSignedIn.collectAsState()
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
    val analyticsSummary by viewModel.analyticsSummary.collectAsState()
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
    val statusBanner by viewModel.statusBanner.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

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

    val needsUsername = isSignedIn && userProfile?.usernameConfirmed == false
    if (!isSignedIn || needsUsername) {
        Surface(color = MidnightBg) {
            AuthScreen(
                isLoading = authLoading,
                needsUsername = needsUsername,
                errorMessage = authError,
                onEmailSignIn = { email, pw -> viewModel.signInWithEmail(email, pw) },
                onEmailSignUp = { email, pw -> viewModel.signUpWithEmail(email, pw) },
                onGoogleSignIn = { viewModel.signInWithGoogle(activityContext) },
                onConfirmUsername = { uname -> viewModel.confirmUsername(uname) },
                onSignOut = { viewModel.signOut() },
            )
        }
        return
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions()
    }

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ojousama",
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MidnightBg,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MidnightSurface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("👥") },
                    label = { Text("Friends") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.loadAnalytics()
                    },
                    icon = { Text("📊") },
                    label = { Text("Stats") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("🌙") },
                    label = { Text("Monitor") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Text(if (permissions.allCoreGranted) "✓" else "!") },
                    label = { Text("Setup") },
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Text("⚙") },
                    label = { Text("Settings") },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> FriendsDashboardScreen(
                    myProfile = userProfile,
                    liveFriends = liveFriends,
                    friendsList = friendsList,
                    searchResults = searchResults,
                    wsState = wsState,
                    clockOffsetMs = clockOffsetMs,
                    isRefreshing = isRefreshingFriends,
                    statusBanner = statusBanner,
                    onRefresh = { viewModel.refreshFriendsDashboard() },
                    onSearchUsers = { q -> viewModel.searchUsers(q) },
                    onSendFriendRequest = { uname -> viewModel.sendFriendRequest(uname) },
                    onAcceptRequest = { id -> viewModel.acceptFriendRequest(id) },
                    onDeclineRequest = { id -> viewModel.declineFriendRequest(id) },
                    onRemoveFriend = { id -> viewModel.removeFriend(id) },
                    onNudgeFriend = { uid, uname, app -> viewModel.sendNudge(uid, uname, app) },
                )

                1 -> AnalyticsScreen(
                    summary = analyticsSummary,
                    selectedDays = analyticsDays,
                    nightDetail = selectedNightDetail,
                    isLoading = isLoadingAnalytics,
                    onSelectDays = { days -> viewModel.loadAnalytics(days) },
                    onRefresh = { viewModel.loadAnalytics() },
                    onSelectNight = { nightDate -> viewModel.loadNightDetail(nightDate) },
                    onCloseNightDetail = { viewModel.clearNightDetail() },
                )

                2 -> MonitorScreen(
                    trackerState = trackerState,
                    permissions = permissions,
                    schedule = schedule,
                    recentSessions = recentSessions,
                    unsyncedCount = unsyncedCount,
                    statusBanner = statusBanner,
                    onStartService = { viewModel.startMonitoring() },
                    onStopService = { viewModel.stopMonitoring() },
                    onRunBackfill = { viewModel.runManualBackfill() },
                    onOpenSetupTab = { selectedTab = 3 },
                )

                3 -> SetupChecklistScreen(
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
                    onOpenOemSettings = {
                        PermissionChecker.launchBestOemSettings(context)
                    },
                    onRefreshStatus = { viewModel.refreshPermissions() },
                )

                4 -> SettingsAndLogsScreen(
                    userProfile = userProfile,
                    apiBaseUrl = apiBaseUrl,
                    schedule = schedule,
                    installedApps = installedApps,
                    privatePackages = privatePackages,
                    recentLogs = recentLogs,
                    onSaveSchedule = { sh, sm, eh, em, g ->
                        viewModel.updateSchedule(sh, sm, eh, em, g)
                    },
                    onSaveApiUrl = { url -> viewModel.updateApiBaseUrl(url) },
                    onSignOut = { viewModel.signOut() },
                    onTogglePrivateApp = { pkg -> viewModel.togglePrivateApp(pkg) },
                    onCopyDiagnostics = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(
                            ClipData.newPlainText("Ojousama Diagnostics", viewModel.buildDiagnosticsText())
                        )
                        Toast.makeText(context, "Diagnostics copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    onClearLogs = { viewModel.clearLogs() },
                )
            }
        }
    }
}
