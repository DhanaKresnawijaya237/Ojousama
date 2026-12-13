package com.ojousama.ittgtb.tracking

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.inputmethod.InputMethodManager
import java.util.concurrent.ConcurrentHashMap

data class ResolvedApp(
    val packageName: String,
    val label: String,
    val isRedacted: Boolean,
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
)

class AppResolver(private val context: Context) {

    private val labelCache = ConcurrentHashMap<String, String>()
    private val pm: PackageManager = context.packageManager

    @Volatile
    private var cachedNoisePackages: Set<String> = emptySet()

    @Volatile
    private var lastNoiseRefreshMs: Long = 0L

    /**
     * Resolves [rawPackageName] into a displayable [ResolvedApp], returning null if it should be filtered
     * out as system noise (launchers, SystemUI, keyguard, IMEs).
     * If [rawPackageName] is in [privatePackages], BOTH packageName and label are replaced locally
     * before storage or transmission (spec §2.5 & §4.1).
     */
    fun resolve(rawPackageName: String, privatePackages: Set<String>): ResolvedApp? {
        if (rawPackageName.isBlank()) return null
        if (isSystemNoise(rawPackageName)) return null

        if (rawPackageName in privatePackages) {
            return ResolvedApp(
                packageName = REDACTED_PACKAGE,
                label = REDACTED_LABEL,
                isRedacted = true,
            )
        }

        val label = resolveLabel(rawPackageName)
        return ResolvedApp(
            packageName = rawPackageName,
            label = label,
            isRedacted = false,
        )
    }

    fun resolveLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val resolved = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { fallbackName(packageName) }
        } catch (_: PackageManager.NameNotFoundException) {
            fallbackName(packageName)
        }
        labelCache[packageName] = resolved
        return resolved
    }

    fun isSystemNoise(packageName: String): Boolean {
        if (packageName in STATIC_NOISE_PACKAGES) return true
        if (packageName.startsWith("com.android.systemui")) return true
        if (packageName.contains("inputmethod", ignoreCase = true)) return true
        if (packageName.contains("launcher", ignoreCase = true) && packageName != context.packageName) {
            // Check dynamic launcher list to avoid false positives on games/apps containing "launcher"
            if (packageName in getDynamicNoisePackages()) return true
        }
        return packageName in getDynamicNoisePackages()
    }

    /** Lists user-facing launcher apps for the Private App Redaction settings screen. */
    fun listUserLaunchableApps(): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return activities
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName || isSystemNoise(pkg)) return@mapNotNull null
                val label = info.loadLabel(pm).toString().ifBlank { fallbackName(pkg) }
                labelCache[pkg] = label
                InstalledAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun getDynamicNoisePackages(): Set<String> {
        val now = System.currentTimeMillis()
        if (cachedNoisePackages.isNotEmpty() && now - lastNoiseRefreshMs < NOISE_CACHE_TTL_MS) {
            return cachedNoisePackages
        }
        val noise = mutableSetOf<String>()
        // Home launchers
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(homeIntent, 0)
        }
        homes.forEach { it.activityInfo?.packageName?.let(noise::add) }

        // Installed input methods (keyboards)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.enabledInputMethodList?.forEach { noise.add(it.packageName) }

        cachedNoisePackages = noise
        lastNoiseRefreshMs = now
        return noise
    }

    private fun fallbackName(packageName: String): String {
        val tail = packageName.substringAfterLast('.')
        return tail.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    companion object {
        const val REDACTED_PACKAGE = "private.app"
        const val REDACTED_LABEL = "Private App"
        private const val NOISE_CACHE_TTL_MS = 10 * 60 * 1000L

        private val STATIC_NOISE_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.miui.home",
            "com.bbk.launcher2",
            "com.oppo.launcher",
            "com.huawei.android.launcher",
            "com.oneplus.launcher",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
        )
    }
}
