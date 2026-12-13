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
                OjousamaRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OjousamaRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val trackerState by viewModel.trackerState.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val schedule by viewModel.schedule.collectAsState()
    val recentSessions by viewModel.recentSessions.collectAsState()
    val unsyncedCount by viewModel.unsyncedCount.collectAsState()
    val recentLogs by viewModel.recentLogs.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val privatePackages by viewModel.privatePackages.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // Refresh permission statuses every time user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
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
                    icon = { Text("🌙") },
                    label = { Text("Monitor") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text(if (permissions.allCoreGranted) "✓" else "!") },
                    label = { Text("Setup") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("⚙") },
                    label = { Text("Settings") },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> MonitorScreen(
                    trackerState = trackerState,
                    permissions = permissions,
                    schedule = schedule,
                    recentSessions = recentSessions,
                    unsyncedCount = unsyncedCount,
                    statusBanner = statusBanner,
                    onStartService = { viewModel.startMonitoring() },
                    onStopService = { viewModel.stopMonitoring() },
                    onRunBackfill = { viewModel.runManualBackfill() },
                    onOpenSetupTab = { selectedTab = 1 },
                )

                1 -> SetupChecklistScreen(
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

                2 -> SettingsAndLogsScreen(
                    schedule = schedule,
                    installedApps = installedApps,
                    privatePackages = privatePackages,
                    recentLogs = recentLogs,
                    onSaveSchedule = { sh, sm, eh, em, g ->
                        viewModel.updateSchedule(sh, sm, eh, em, g)
                    },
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
