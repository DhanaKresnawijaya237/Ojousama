package com.ojousama.ittgtb.tracking

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionSnapshot(
    val hasUsageAccess: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val hasNotificationsPermission: Boolean,
) {
    val allCoreGranted: Boolean
        get() = hasUsageAccess && isIgnoringBatteryOptimizations && hasNotificationsPermission
}

data class OemSurvivalProfile(
    val manufacturerDisplay: String,
    val riskLevel: String, // High, Medium, Standard
    val checklistSteps: List<String>,
    val deepLinkIntents: List<Intent>,
)

object PermissionChecker {

    fun snapshot(context: Context): PermissionSnapshot = PermissionSnapshot(
        hasUsageAccess = hasUsageStatsPermission(context),
        isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
        hasNotificationsPermission = hasNotificationPermission(context),
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun usageAccessSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun fallbackUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun batteryOptimizationExemptionIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun appDetailsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun detectOemProfile(): OemSurvivalProfile {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        val display = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }

        return when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> OemSurvivalProfile(
                manufacturerDisplay = "$display (MIUI / HyperOS)",
                riskLevel = "High",
                checklistSteps = listOf(
                    "Enable Autostart: Settings → Apps → Permissions → Background autostart → Ojousama.",
                    "Set Battery Saver to 'No restrictions' for Ojousama.",
                    "Open Recents, long-press Ojousama, and tap the Lock icon so the system won't swipe-kill it.",
                ),
                deepLinkIntents = listOf(
                    componentIntent("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                    componentIntent("com.miui.securitycenter", "com.miui.powercenter.PowerSettings"),
                ),
            )

            brand.contains("vivo") || brand.contains("iqoo") -> OemSurvivalProfile(
                manufacturerDisplay = "$display (FuntouchOS / OriginOS)",
                riskLevel = "High",
                checklistSteps = listOf(
                    "Allow High background power consumption: Settings → Battery → Background power consumption management → Ojousama.",
                    "Enable Autostart in iManager → App manager → Autostart manager.",
                    "Lock Ojousama in the Recents switcher.",
                ),
                deepLinkIntents = listOf(
                    componentIntent("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                    componentIntent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                ),
            )

            brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") -> OemSurvivalProfile(
                manufacturerDisplay = "$display (ColorOS / OxygenOS)",
                riskLevel = "High",
                checklistSteps = listOf(
                    "App info → Battery usage → enable 'Allow foreground activity', 'Allow background activity', and 'Allow auto launch'.",
                    "Lock Ojousama in the Recents switcher.",
                ),
                deepLinkIntents = listOf(
                    componentIntent("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                    componentIntent("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
                ),
            )

            brand.contains("samsung") -> OemSurvivalProfile(
                manufacturerDisplay = "$display (One UI)",
                riskLevel = "Medium",
                checklistSteps = listOf(
                    "App info → Battery → choose 'Unrestricted'.",
                    "Settings → Battery → Background usage limits → add Ojousama to 'Never auto sleeping apps'.",
                ),
                deepLinkIntents = listOf(
                    componentIntent("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                ),
            )

            brand.contains("huawei") || brand.contains("honor") -> OemSurvivalProfile(
                manufacturerDisplay = "$display (EMUI / MagicOS)",
                riskLevel = "High",
                checklistSteps = listOf(
                    "Settings → Battery → App launch → disable 'Manage automatically' for Ojousama and enable Auto-launch, Secondary launch, and Run in background.",
                    "Lock Ojousama in the Recents switcher.",
                ),
                deepLinkIntents = listOf(
                    componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                ),
            )

            else -> OemSurvivalProfile(
                manufacturerDisplay = "$display (Standard Android)",
                riskLevel = "Standard",
                checklistSteps = listOf(
                    "Ensure Battery usage is set to Unrestricted in App Info.",
                    "Keep the persistent Ojousama tracking notification enabled so Android treats it as an active Foreground Service.",
                ),
                deepLinkIntents = emptyList(),
            )
        }
    }

    fun launchBestOemSettings(context: Context): Boolean {
        val profile = detectOemProfile()
        for (intent in profile.deepLinkIntents) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // Try next OEM activity
            }
        }
        return try {
            context.startActivity(appDetailsSettingsIntent(context))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun componentIntent(pkg: String, cls: String): Intent = Intent().apply {
        component = ComponentName(pkg, cls)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
