package com.ojousama.ittgtb.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojousama.ittgtb.auth.AuthProviderKind
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.network.UserProfileDto
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.LiveTrackerState
import com.ojousama.ittgtb.tracking.NightDateCalculator
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.ui.components.NightCard
import com.ojousama.ittgtb.ui.components.UserAvatar
import com.ojousama.ittgtb.ui.theme.Amber300
import com.ojousama.ittgtb.ui.theme.Amber400
import com.ojousama.ittgtb.ui.theme.Champagne300
import com.ojousama.ittgtb.ui.theme.Coral300
import com.ojousama.ittgtb.ui.theme.Coral500
import com.ojousama.ittgtb.ui.theme.Mint400
import com.ojousama.ittgtb.ui.theme.Moon300
import com.ojousama.ittgtb.ui.theme.Moon400
import com.ojousama.ittgtb.ui.theme.Moon500
import com.ojousama.ittgtb.ui.theme.Obsidian700
import com.ojousama.ittgtb.ui.theme.Obsidian800
import com.ojousama.ittgtb.ui.theme.Obsidian900
import com.ojousama.ittgtb.ui.theme.Obsidian950
import com.ojousama.ittgtb.ui.theme.Slate200
import com.ojousama.ittgtb.ui.theme.Slate300
import com.ojousama.ittgtb.ui.theme.Slate400
import com.ojousama.ittgtb.ui.theme.Slate500
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    userProfile: UserProfileDto?,
    providerKind: AuthProviderKind,
    authEmail: String?,
    localAvatarPath: String?,
    avatarVersion: Long,
    remotePhotoUrl: String?,
    apiBaseUrl: String,
    schedule: BedtimeSchedule,
    permissions: PermissionSnapshot,
    trackerState: LiveTrackerState,
    privatePackagesCount: Int,
    recentLogs: List<TrackerLogEntity>,
    onPickAvatarPhoto: () -> Unit,
    onClearAvatarPhoto: () -> Unit,
    onOpenUpgradeGuest: () -> Unit,
    onRequestSignOut: () -> Unit,
    onSaveSchedule: (Int, Int, Int, Int, Int) -> Unit,
    onOpenSetupSheet: () -> Unit,
    onOpenPrivateAppsSheet: () -> Unit,
    onOpenMonitorSheet: () -> Unit,
    onToggleShareStats: (Boolean) -> Unit,
    onSaveApiUrl: (String) -> Unit,
    onCopyDiagnostics: () -> Unit,
    onClearLogs: () -> Unit,
) {
    var startHour by remember(schedule) { mutableIntStateOf(schedule.bedtimeStart.hour) }
    var startMinute by remember(schedule) { mutableIntStateOf(schedule.bedtimeStart.minute) }
    var endHour by remember(schedule) { mutableIntStateOf(schedule.bedtimeEnd.hour) }
    var endMinute by remember(schedule) { mutableIntStateOf(schedule.bedtimeEnd.minute) }
    var graceMin by remember(schedule) { mutableIntStateOf(schedule.graceMinutes.coerceIn(0, 30)) }

    var editingTimeTarget by remember { mutableStateOf<String?>(null) } // "start" | "end" | null
    var devExpanded by remember { mutableStateOf(false) }
    var urlInput by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var nowInstant by remember { mutableStateOf(Instant.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowInstant = Instant.now()
        }
    }

    val isScheduleLocked = remember(nowInstant, schedule) {
        NightDateCalculator.isInsideBedtime(nowInstant, schedule)
    }
    val unlockTimeText = remember(schedule) {
        "%02d:%02d".format(schedule.bedtimeEnd.hour, schedule.bedtimeEnd.minute)
    }

    val grantedCount = listOf(
        permissions.hasUsageAccess,
        permissions.isIgnoringBatteryOptimizations,
        permissions.hasNotificationsPermission,
    ).count { it }

    val logFmt = remember { DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Title
        item {
            Text(
                text = "Profile & Settings",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            )
        }

        // 1. Account Card with Avatar Photo Picker + Guest Upgrade / Sign Out
        item {
            NightCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(modifier = Modifier.clickable(onClick = onPickAvatarPhoto)) {
                            UserAvatar(
                                username = userProfile?.username,
                                providerKind = providerKind,
                                localAvatarPath = localAvatarPath,
                                avatarVersion = avatarVersion,
                                remotePhotoUrl = remotePhotoUrl,
                                size = 50.dp,
                                cornerRadius = 16.dp,
                                showOnlineDot = false,
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Obsidian950)
                                    .border(1.dp, Moon400.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "Change profile photo",
                                    tint = Moon300,
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = userProfile?.let { "@${it.username}" } ?: "Syncing profile…",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (providerKind == AuthProviderKind.GUEST) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "Guest",
                                            color = Slate300,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when {
                                    providerKind == AuthProviderKind.GUEST -> "Cloud Guest · Tap Sign In to save"
                                    !authEmail.isNullOrBlank() -> authEmail
                                    else -> "Signed in"
                                },
                                color = Slate400,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (userProfile != null) {
                                Text(
                                    text = "🔥 ${userProfile.currentStreak}d current · ${userProfile.longestStreak}d best",
                                    color = Slate500,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            if (!localAvatarPath.isNullOrBlank()) {
                                Text(
                                    text = "Reset custom photo",
                                    color = Moon300.copy(alpha = 0.8f),
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .clickable(onClick = onClearAvatarPhoto),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (providerKind == AuthProviderKind.GUEST) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Moon500)
                                    .clickable(onClick = onOpenUpgradeGuest)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "Sign In",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "Sign Out",
                                color = Slate500,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable(onClick = onRequestSignOut),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(Obsidian800)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(11.dp))
                                .clickable(onClick = onRequestSignOut)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Sign Out",
                                color = Slate300,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // 2. Bedtime Schedule Editor
        item {
            NightCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = Moon300,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "BEDTIME SCHEDULE",
                                color = Slate300,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                            )
                        }
                        Text(
                            text = userProfile?.timezone ?: schedule.zoneId.id,
                            color = Slate400,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                        )
                    }

                    if (isScheduleLocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Amber400.copy(alpha = 0.12f))
                                .border(1.dp, Amber400.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Amber300,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Locked during active bedtime · unlocks at $unlockTimeText",
                                color = Amber300,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ScheduleTimeTile(
                            label = "BEDTIME START",
                            timeText = "%02d:%02d".format(startHour, startMinute),
                            enabled = !isScheduleLocked,
                            onClick = { if (!isScheduleLocked) editingTimeTarget = "start" },
                            modifier = Modifier.weight(1f),
                        )
                        ScheduleTimeTile(
                            label = "WAKE TIME",
                            timeText = "%02d:%02d".format(endHour, endMinute),
                            enabled = !isScheduleLocked,
                            onClick = { if (!isScheduleLocked) editingTimeTarget = "end" },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Sleep Edge Buffer", color = Slate300, fontSize = 12.sp)
                            Text(
                                text = "±$graceMin min",
                                color = if (isScheduleLocked) Slate400 else Champagne300,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = graceMin.toFloat(),
                            onValueChange = { graceMin = it.roundToInt().coerceIn(0, 30) },
                            enabled = !isScheduleLocked,
                            valueRange = 0f..30f,
                            steps = 29,
                            colors = SliderDefaults.colors(
                                thumbColor = Moon400,
                                activeTrackColor = Moon500,
                                inactiveTrackColor = Obsidian800,
                                activeTickColor = Color.Transparent,
                                inactiveTickColor = Color.Transparent,
                                disabledThumbColor = Slate500,
                                disabledActiveTrackColor = Obsidian700,
                                disabledInactiveTrackColor = Obsidian800,
                                disabledActiveTickColor = Color.Transparent,
                                disabledInactiveTickColor = Color.Transparent,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("0m (Strict)", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            Text("15m", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            Text("30m", color = Slate500, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }
                        val strictCore = com.ojousama.ittgtb.tracking.NightDateCalculator.formatStrictCoreRange(
                            startHour, startMinute, endHour, endMinute, graceMin
                        )
                        Text(
                            text = if (graceMin > 0) {
                                "Strict sleep core: $strictCore (±${graceMin}m edge buffer · 1m core tolerance)"
                            } else {
                                "Strict sleep window: $strictCore (1m core tolerance)"
                            },
                            color = Slate400,
                            fontSize = 11.sp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isScheduleLocked) Obsidian800 else Moon500)
                            .then(
                                if (isScheduleLocked) {
                                    Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                } else {
                                    Modifier.clickable {
                                        onSaveSchedule(startHour, startMinute, endHour, endMinute, graceMin)
                                    }
                                }
                            )
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isScheduleLocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = Slate400,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = if (isScheduleLocked) "Locked until $unlockTimeText" else "Save Bedtime Schedule",
                                color = if (isScheduleLocked) Slate400 else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // 3. Consolidated Settings Rows (Setup / Private Apps / Monitor)
        item {
            NightCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ConsolidatedSettingRow(
                    icon = Icons.Rounded.Shield,
                    iconBg = if (grantedCount == 3) Mint400.copy(alpha = 0.16f) else Amber400.copy(alpha = 0.16f),
                    iconTint = if (grantedCount == 3) Mint400 else Amber300,
                    title = "Permissions & OEM Survival",
                    subtitle = "$grantedCount of 3 core permissions granted",
                    badgeText = "$grantedCount/3",
                    badgeBg = if (grantedCount == 3) Mint400.copy(alpha = 0.16f) else Amber400.copy(alpha = 0.16f),
                    badgeTextColor = if (grantedCount == 3) Mint400 else Amber300,
                    onClick = onOpenSetupSheet,
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                ConsolidatedSettingRow(
                    icon = Icons.Rounded.VisibilityOff,
                    iconBg = Moon500.copy(alpha = 0.16f),
                    iconTint = Moon300,
                    title = "Private App Redaction",
                    subtitle = "Masked locally as \"Private App\"",
                    badgeText = "$privatePackagesCount masked",
                    badgeBg = Moon500.copy(alpha = 0.16f),
                    badgeTextColor = Moon300,
                    onClick = onOpenPrivateAppsSheet,
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                val shareStats = userProfile?.shareStatsWithFriends ?: true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleShareStats(!shareStats) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (shareStats) Mint400.copy(alpha = 0.16f) else Obsidian800),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = if (shareStats) Mint400 else Slate400,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share Stats with Friends",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (shareStats) "Accepted friends can view your sleep analytics" else "Only you can view your sleep analytics",
                                color = Slate400,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = shareStats,
                        onCheckedChange = onToggleShareStats,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Mint400,
                            uncheckedThumbColor = Slate300,
                            uncheckedTrackColor = Obsidian800,
                            uncheckedBorderColor = Color.White.copy(alpha = 0.14f),
                        ),
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                ConsolidatedSettingRow(
                    icon = Icons.Rounded.MonitorHeart,
                    iconBg = Obsidian800,
                    iconTint = Slate200,
                    title = "Tracker & Session Buffer",
                    subtitle = "Live service health, backfill & Room queue",
                    badgeText = if (trackerState.isServiceRunning) "ACTIVE" else "PAUSED",
                    badgeBg = if (trackerState.isServiceRunning) Mint400.copy(alpha = 0.16f) else Obsidian700,
                    badgeTextColor = if (trackerState.isServiceRunning) Mint400 else Slate300,
                    onClick = onOpenMonitorSheet,
                )
            }
        }

        // 4. Collapsible Developer & Survival Diagnostics Accordion
        item {
            NightCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { devExpanded = !devExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Developer & Survival Diagnostics",
                            color = Slate300,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(
                        imageVector = if (devExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = Slate500,
                        modifier = Modifier.size(18.dp),
                    )
                }

                AnimatedVisibility(visible = devExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                        // Backend API Base URL
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Backend API Base URL",
                                color = Slate400,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Obsidian900)
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    BasicTextField(
                                        value = urlInput,
                                        onValueChange = { urlInput = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = Slate200,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                        ),
                                        cursorBrush = SolidColor(Moon400),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Obsidian800)
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                        .clickable { onSaveApiUrl(urlInput) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Text("Update", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        // Survival Log Console
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Survival Log (${recentLogs.size})",
                                    color = Slate400,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Obsidian800)
                                            .clickable(onClick = onCopyDiagnostics)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text("Copy", color = Slate200, fontSize = 11.sp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Coral500.copy(alpha = 0.14f))
                                            .clickable(onClick = onClearLogs)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text("Clear", color = Coral300, fontSize = 11.sp)
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Obsidian950)
                                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (recentLogs.isEmpty()) {
                                    Text(
                                        text = "No diagnostic entries recorded.",
                                        color = Slate500,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                    )
                                } else {
                                    recentLogs.take(40).forEach { log ->
                                        val ts = logFmt.format(Instant.ofEpochMilli(log.timestampMs))
                                        Text(
                                            text = "$ts [${log.category}] ${log.message}",
                                            color = Slate300,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Native Material 3 Time Picker Dialog for Bedtime Start & Wake Time
    editingTimeTarget?.let { target ->
        val initialHour = if (target == "start") startHour else endHour
        val initialMinute = if (target == "start") startMinute else endMinute
        val pickerState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { editingTimeTarget = null },
            containerColor = Obsidian900,
            title = {
                Text(
                    text = if (target == "start") "Select Bedtime Start" else "Select Wake Time",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                TimePicker(
                    state = pickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Obsidian800,
                        clockDialSelectedContentColor = Color.White,
                        clockDialContentColor = Slate300,
                        selectorColor = Moon500,
                        containerColor = Obsidian900,
                        timeSelectorSelectedContainerColor = Moon500.copy(alpha = 0.28f),
                        timeSelectorContainerColor = Obsidian800,
                        timeSelectorSelectedContentColor = Color.White,
                        timeSelectorContentColor = Slate300,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (target == "start") {
                            startHour = pickerState.hour
                            startMinute = pickerState.minute
                        } else {
                            endHour = pickerState.hour
                            endMinute = pickerState.minute
                        }
                        editingTimeTarget = null
                    },
                ) {
                    Text("Set", color = Moon300, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeTarget = null }) {
                    Text("Cancel", color = Slate400)
                }
            },
        )
    }
}

@Composable
private fun ScheduleTimeTile(
    label: String,
    timeText: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Obsidian900 else Obsidian900.copy(alpha = 0.55f))
            .border(
                1.dp,
                Color.White.copy(alpha = if (enabled) 0.10f else 0.05f),
                RoundedCornerShape(16.dp),
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
    ) {
        Text(
            text = label,
            color = if (enabled) Slate400 else Slate500,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = timeText,
            color = if (enabled) Color.White else Slate400,
            fontFamily = FontFamily.Monospace,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ConsolidatedSettingRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeTextColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = Slate400,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = badgeText,
                    color = badgeTextColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Slate500,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
