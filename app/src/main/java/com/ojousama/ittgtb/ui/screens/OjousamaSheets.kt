package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.network.FriendsListResponse
import com.ojousama.ittgtb.network.NightDetailResponse
import com.ojousama.ittgtb.network.NightSessionDto
import com.ojousama.ittgtb.network.UserSearchItem
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.InstalledAppInfo
import com.ojousama.ittgtb.tracking.LiveTrackerState
import com.ojousama.ittgtb.tracking.NightDateCalculator
import com.ojousama.ittgtb.tracking.OemSurvivalProfile
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.tracking.coalesceUsageSessions
import com.ojousama.ittgtb.ui.components.InstalledAppIcon
import com.ojousama.ittgtb.ui.components.OjousamaBottomSheet
import com.ojousama.ittgtb.ui.components.SheetHeader
import com.ojousama.ittgtb.ui.components.formatCompactMin
import com.ojousama.ittgtb.ui.components.formatDuration
import com.ojousama.ittgtb.ui.theme.Amber300
import com.ojousama.ittgtb.ui.theme.Amber400
import com.ojousama.ittgtb.ui.theme.Champagne300
import com.ojousama.ittgtb.ui.theme.Champagne400
import com.ojousama.ittgtb.ui.theme.Coral300
import com.ojousama.ittgtb.ui.theme.Coral400
import com.ojousama.ittgtb.ui.theme.Coral500
import com.ojousama.ittgtb.ui.theme.Mint400
import com.ojousama.ittgtb.ui.theme.Mint500
import com.ojousama.ittgtb.ui.theme.Moon300
import com.ojousama.ittgtb.ui.theme.Moon400
import com.ojousama.ittgtb.ui.theme.Moon500
import com.ojousama.ittgtb.ui.theme.Obsidian700
import com.ojousama.ittgtb.ui.theme.Obsidian800
import com.ojousama.ittgtb.ui.theme.Obsidian850
import com.ojousama.ittgtb.ui.theme.Obsidian950
import com.ojousama.ittgtb.ui.theme.Slate200
import com.ojousama.ittgtb.ui.theme.Slate300
import com.ojousama.ittgtb.ui.theme.Slate400
import com.ojousama.ittgtb.ui.theme.Slate500
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// =========================================================================
// 1. ADD FRIEND SHEET
// =========================================================================
@Composable
fun AddFriendSheet(
    searchResults: List<UserSearchItem>,
    friendsList: FriendsListResponse,
    onSearchUsers: (String) -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onCancelOutgoing: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(title = "Add Friend", onClose = onDismiss)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Obsidian950)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("@", color = Moon300, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search username…",
                                color = Slate500,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { raw ->
                                query = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
                                onSearchUsers(query)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                            ),
                            cursorBrush = SolidColor(Moon400),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val canAdd = query.length >= 3
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (canAdd) Moon500 else Obsidian800)
                        .alpha(if (canAdd) 1f else 0.5f)
                        .clickable(enabled = canAdd) {
                            onSendFriendRequest(query)
                            query = ""
                            onSearchUsers("")
                        }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    Text("Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (query.length >= 2) {
                Text(
                    text = "SEARCH RESULTS",
                    color = Slate400,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                )
                if (searchResults.isEmpty()) {
                    Text(
                        text = "No users matching @$query",
                        color = Slate500,
                        fontSize = 12.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        searchResults.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Obsidian950.copy(alpha = 0.75f))
                                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "@${item.username}",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                )
                                when (item.friendshipStatus) {
                                    "accepted" -> SmallStatusBadge("Friends", Mint400.copy(alpha = 0.16f), Mint400)
                                    "pending" -> SmallStatusBadge("Pending", Amber400.copy(alpha = 0.16f), Amber300)
                                    else -> Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Moon500.copy(alpha = 0.25f))
                                            .clickable { onSendFriendRequest(item.username) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = "Send Request",
                                            color = Moon300,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Type at least 2 characters to search live handles.",
                    color = Slate500,
                    fontSize = 11.sp,
                )
            }

            if (friendsList.outgoing.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Text(
                    text = "OUTGOING REQUESTS",
                    color = Slate400,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    friendsList.outgoing.forEach { out ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Obsidian950.copy(alpha = 0.75f))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "@${out.username}",
                                color = Slate200,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Obsidian800)
                                    .clickable { onCancelOutgoing(out.friendshipId) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text("Cancel", color = Slate300, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. LOCAL MONITOR & SESSION BUFFER SHEET
// =========================================================================
@Composable
fun LocalMonitorSheet(
    trackerState: LiveTrackerState,
    schedule: BedtimeSchedule,
    recentSessions: List<UsageSessionEntity>,
    privatePackages: Set<String>,
    unsyncedCount: Int,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onRunBackfill: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val isBedtime = NightDateCalculator.isInsideBedtime(Instant.ofEpochMilli(nowMs), schedule)
    val elapsedSec = ((nowMs - trackerState.stateStartedAtMs).coerceAtLeast(0L)) / 1000L
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault()) }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Local Tracker & Buffer",
                subtitle = "On-device BedtimeTrackerService & Room queue",
                onClose = onDismiss,
            )

            // Live Service Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallStatusBadge(
                        text = if (trackerState.isServiceRunning) "TRACKING ACTIVE · ${trackerState.trackingHealth}" else "SERVICE STOPPED",
                        bg = if (trackerState.isServiceRunning) Mint400.copy(alpha = 0.16f) else Obsidian700,
                        textColor = if (trackerState.isServiceRunning) Mint400 else Slate300,
                    )
                    SmallStatusBadge(
                        text = if (isBedtime) "BEDTIME WINDOW" else "DAYTIME",
                        bg = if (isBedtime) Moon500.copy(alpha = 0.20f) else Obsidian800,
                        textColor = if (isBedtime) Moon300 else Slate400,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val isCurrentMasked = trackerState.currentAppRedacted ||
                        (trackerState.currentAppPackage != null && trackerState.currentAppPackage in privatePackages)
                    val readout = if (trackerState.isServiceRunning) {
                        val label = when {
                            isCurrentMasked -> "Private App"
                            trackerState.currentAppLabel != null -> trackerState.currentAppLabel
                            trackerState.isScreenUnlocked -> "Screen unlocked"
                            else -> "Screen locked"
                        }
                        "$label · ${formatDuration(elapsedSec)}"
                    } else {
                        "Background tracker offline"
                    }
                    Text(
                        text = readout,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Bedtime ${schedule.bedtimeStart} → ${schedule.bedtimeEnd} (grace ${schedule.graceMinutes}m) · seq #${trackerState.lastSeq}",
                        color = Slate400,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                }

                if (trackerState.currentAppRedacted ||
                    (trackerState.currentAppPackage != null && trackerState.currentAppPackage in privatePackages)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Moon500.copy(alpha = 0.16f))
                            .border(1.dp, Moon400.copy(alpha = 0.30f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = Moon300,
                            modifier = Modifier.size(12.dp),
                        )
                        Text("Private App redaction active", color = Moon300, fontSize = 10.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (trackerState.isServiceRunning) Obsidian800 else Mint500)
                            .border(
                                1.dp,
                                if (trackerState.isServiceRunning) Color.White.copy(alpha = 0.10f) else Color.Transparent,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable(onClick = if (trackerState.isServiceRunning) onStopService else onStartService)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (trackerState.isServiceRunning) "Pause Service" else "Start Tracker",
                            color = if (trackerState.isServiceRunning) Slate200 else Obsidian950,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Moon500.copy(alpha = 0.20f))
                            .border(1.dp, Moon400.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onRunBackfill)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Test Backfill",
                            color = Moon300,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Room Buffer List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Room Session Buffer", color = Slate200, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SmallStatusBadge(
                    text = if (unsyncedCount > 0) "$unsyncedCount pending sync" else "All synced",
                    bg = if (unsyncedCount > 0) Amber400.copy(alpha = 0.16f) else Mint400.copy(alpha = 0.16f),
                    textColor = if (unsyncedCount > 0) Amber300 else Mint400,
                )
            }

            val mergedSessions = remember(recentSessions, privatePackages) {
                val masked = recentSessions.map { s ->
                    if (s.appPackage in privatePackages) s.copy(appLabel = "Private App") else s
                }
                coalesceUsageSessions(masked)
            }

            if (mergedSessions.isEmpty()) {
                Text(
                    text = "No completed app sessions buffered yet.",
                    color = Slate500,
                    fontSize = 12.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mergedSessions.take(20).forEach { s ->
                        val startStr = timeFmt.format(Instant.ofEpochMilli(s.startedAtMs))
                        val endStr = timeFmt.format(Instant.ofEpochMilli(s.endedAtMs))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Obsidian950.copy(alpha = 0.85f))
                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(s.appLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    SmallTag(s.source.uppercase(), Obsidian800, Slate300)
                                    if (s.duringBedtime) {
                                        SmallTag("BEDTIME", Coral500.copy(alpha = 0.20f), Coral300)
                                    }
                                }
                                Text(
                                    text = "${s.nightDate} · $startStr – $endStr",
                                    color = Slate400,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Text(
                                text = formatDuration(s.durationSec.toLong()),
                                color = Slate200,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. PERMISSIONS & OEM SURVIVAL SHEET
// =========================================================================
@Composable
fun SetupSurvivalSheet(
    permissions: PermissionSnapshot,
    oemProfile: OemSurvivalProfile,
    onRequestUsageAccess: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenOemSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    onDismiss: () -> Unit,
) {
    val grantedCount = listOf(
        permissions.hasUsageAccess,
        permissions.isIgnoringBatteryOptimizations,
        permissions.hasNotificationsPermission,
    ).count { it }

    val (riskBg, riskText) = when (oemProfile.riskLevel) {
        "High" -> Coral500.copy(alpha = 0.20f) to Coral300
        "Medium" -> Amber400.copy(alpha = 0.20f) to Amber300
        else -> Mint400.copy(alpha = 0.16f) to Mint400
    }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(
                title = "Permissions & OEM Survival",
                subtitle = "$grantedCount of 3 core permissions granted",
                onClose = onDismiss,
            )

            PermissionSheetRow(
                title = "Usage Access",
                desc = "Detects foreground apps during bedtime",
                granted = permissions.hasUsageAccess,
                cta = "Grant",
                onClick = onRequestUsageAccess,
            )
            PermissionSheetRow(
                title = "Battery Exemption",
                desc = "Prevents overnight Doze kill",
                granted = permissions.isIgnoringBatteryOptimizations,
                cta = "Disable Opt.",
                onClick = onRequestBatteryExemption,
            )
            PermissionSheetRow(
                title = "Notifications",
                desc = "Delivers friend nudges & breach alerts",
                granted = permissions.hasNotificationsPermission,
                cta = "Allow",
                onClick = onRequestNotifications,
            )

            // OEM Survival Checklist Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = oemProfile.manufacturerDisplay,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    SmallStatusBadge("${oemProfile.riskLevel} Risk", riskBg, riskText)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    oemProfile.checklistSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            color = Slate300,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Obsidian800)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenOemSettings)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Open Manufacturer / App Info Settings",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Moon500)
                    .clickable(onClick = onRefreshStatus)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Re-check Permissions", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PermissionSheetRow(
    title: String,
    desc: String,
    granted: Boolean,
    cta: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Obsidian950)
            .border(
                1.dp,
                if (granted) Mint400.copy(alpha = 0.26f) else Amber400.copy(alpha = 0.36f),
                RoundedCornerShape(16.dp),
            )
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SmallTag(
                    text = if (granted) "GRANTED" else "ACTION NEEDED",
                    bg = if (granted) Mint400.copy(alpha = 0.16f) else Amber400.copy(alpha = 0.16f),
                    textColor = if (granted) Mint400 else Amber300,
                )
            }
            Text(desc, color = Slate400, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(if (granted) Obsidian800 else Amber400)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = if (granted) "Granted ✓" else cta,
                color = if (granted) Slate300 else Obsidian950,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// =========================================================================
// 4. PRIVATE APP REDACTION SHEET (✓ = Visible, ✕ = Masked, plus Select All buttons)
// =========================================================================
@Composable
fun PrivateAppsSheet(
    installedApps: List<InstalledAppInfo>,
    privatePackages: Set<String>,
    onTogglePrivateApp: (packageName: String, label: String) -> Unit,
    onSetPrivateAppsBatch: (packageNames: Collection<String>, masked: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Snapshot initial masked set on open so toggling an app keeps it right under the user's thumb
    val initialMasked = remember { privatePackages }
    val filtered = remember(installedApps, query, initialMasked) {
        val list = if (query.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
        list.sortedWith(compareByDescending<InstalledAppInfo> { it.packageName in initialMasked }.thenBy { it.label.lowercase() })
    }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader(
                title = "Private App Redaction",
                subtitle = "${privatePackages.size} masked · Replaced locally with \"Private App\"",
                onClose = onDismiss,
            )

            // Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Slate500,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Filter installed apps…", color = Slate500, fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                        cursorBrush = SolidColor(Moon400),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Select All action buttons: ✓ All Visible | ✕ Mask All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Mint400.copy(alpha = 0.12f))
                        .border(1.dp, Mint400.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                        .clickable(enabled = filtered.isNotEmpty()) {
                            onSetPrivateAppsBatch(filtered.map { it.packageName }, false)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Mint400, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "All Visible",
                        color = Mint400,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Coral500.copy(alpha = 0.12f))
                        .border(1.dp, Coral400.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                        .clickable(enabled = filtered.isNotEmpty()) {
                            onSetPrivateAppsBatch(filtered.map { it.packageName }, true)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Close, null, tint = Coral300, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Mask All",
                        color = Coral300,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Scrollable apps list with real Android launcher icons (✓ = Visible, ✕ = Masked)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val isMasked = app.packageName in privatePackages
                    val isVisible = !isMasked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Obsidian950.copy(alpha = 0.85f))
                            .border(
                                1.dp,
                                if (isVisible) Mint400.copy(alpha = 0.22f) else Coral400.copy(alpha = 0.26f),
                                RoundedCornerShape(16.dp),
                            )
                            .clickable { onTogglePrivateApp(app.packageName, app.label) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            InstalledAppIcon(packageName = app.packageName, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isMasked) "Masked as \"Private App\"" else app.packageName,
                                    color = if (isMasked) Coral300.copy(alpha = 0.85f) else Slate500,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (isVisible) Mint400.copy(alpha = 0.20f) else Coral500.copy(alpha = 0.16f))
                                .border(
                                    1.dp,
                                    if (isVisible) Mint400.copy(alpha = 0.45f) else Coral400.copy(alpha = 0.40f),
                                    RoundedCornerShape(11.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isVisible) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = if (isVisible) "Visible" else "Masked",
                                tint = if (isVisible) Mint400 else Coral300,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 5. SINGLE-NIGHT TIMELINE DRILL-DOWN SHEET
// =========================================================================
@Composable
fun NightDetailSheet(
    detail: NightDetailResponse,
    bedtimeStartLabel: String,
    bedtimeEndLabel: String,
    graceMinutes: Int = 0,
    onDismiss: () -> Unit,
) {
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }
    val coalescedSessions = remember(detail.sessions) { coalesceNightSessions(detail.sessions) }
    var minSessionMinutes by remember(detail.nightDate) { mutableIntStateOf(0) }
    val outcome = detail.summary?.outcome ?: "unverified"
    val (badgeBg, badgeText) = when (outcome) {
        "passed" -> Mint400.copy(alpha = 0.16f) to Mint400
        "failed" -> Coral500.copy(alpha = 0.20f) to Coral300
        else -> Amber400.copy(alpha = 0.20f) to Amber300
    }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = detail.nightDate,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        SmallStatusBadge(outcome.uppercase(), badgeBg, badgeText)
                    }
                    val usageText = detail.summary?.let {
                        "${formatCompactMin(it.totalBedtimeUsageSec.toLong())} bedtime usage · ${it.unlockCount} unlocks"
                    } ?: "No finalized summary"
                    Text(
                        text = usageText,
                        color = Slate400,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Obsidian800)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = Slate300, modifier = Modifier.size(16.dp))
                }
            }

            // Visual Bedtime Window Timeline Bar
            val winStart = parseIsoEpochSheet(detail.summary?.bedtimeTargetStart)
            val winEnd = parseIsoEpochSheet(detail.summary?.bedtimeTargetEnd)
            val axisStartLabel = winStart?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: bedtimeStartLabel
            val axisEndLabel = winEnd?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: bedtimeEndLabel
            val effectiveEdgeMs = remember(winStart, winEnd, graceMinutes) {
                if (winStart != null && winEnd != null && winEnd > winStart && graceMinutes > 0) {
                    val windowMs = winEnd - winStart
                    minOf(graceMinutes.toLong() * 60_000L, windowMs / 4L)
                } else {
                    0L
                }
            }
            val coreStartMs = if (winStart != null && effectiveEdgeMs > 0L) winStart + effectiveEdgeMs else null
            val coreEndMs = if (winEnd != null && effectiveEdgeMs > 0L) winEnd - effectiveEdgeMs else null

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(axisStartLabel, color = Slate400, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("Bedtime Window", color = Moon300, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Text(axisEndLabel, color = Slate400, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Obsidian850)
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp)),
                ) {
                    if (winStart != null && winEnd != null && winEnd > winStart) {
                        val totalMs = (winEnd - winStart).toFloat()
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Shaded wind-down & early-wake edge buffers
                            if (coreStartMs != null && coreEndMs != null) {
                                val csX = ((coreStartMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                val ceX = ((coreEndMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                drawRect(
                                    color = Champagne400.copy(alpha = 0.14f),
                                    topLeft = Offset(0f, 0f),
                                    size = Size(csX, size.height),
                                )
                                drawRect(
                                    color = Champagne400.copy(alpha = 0.14f),
                                    topLeft = Offset(ceX, 0f),
                                    size = Size(size.width - ceX, size.height),
                                )
                            }

                            coalescedSessions.filter { it.duringBedtime }.forEach { s ->
                                val sMs = parseIsoEpochSheet(s.startedAt) ?: return@forEach
                                val eMs = parseIsoEpochSheet(s.endedAt) ?: return@forEach
                                val left = ((sMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                val right = ((eMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                drawRect(
                                    color = Coral400.copy(alpha = 0.85f),
                                    topLeft = Offset(left, 0f),
                                    size = Size((right - left).coerceAtLeast(3.dp.toPx()), size.height),
                                )
                            }

                            // Dashed buffer boundary lines
                            if (coreStartMs != null && coreEndMs != null) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                                val csX = ((coreStartMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                val ceX = ((coreEndMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                drawLine(
                                    color = Champagne400.copy(alpha = 0.85f),
                                    start = Offset(csX, 0f),
                                    end = Offset(csX, size.height),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = dash,
                                )
                                drawLine(
                                    color = Champagne400.copy(alpha = 0.85f),
                                    start = Offset(ceX, 0f),
                                    end = Offset(ceX, size.height),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = dash,
                                )
                            }

                            detail.nudges.forEach { n ->
                                val nMs = parseIsoEpochSheet(n.createdAt) ?: return@forEach
                                val x = ((nMs - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                drawLine(
                                    color = Champagne300,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(Coral400))
                        Text("Screen on", color = Slate400, fontSize = 10.sp)
                    }
                    if (coreStartMs != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(Champagne400.copy(alpha = 0.55f)))
                            Text("Edge buffer", color = Slate400, fontSize = 10.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.width(2.dp).height(10.dp).background(Champagne300))
                        Text("Nudge received", color = Slate400, fontSize = 10.sp)
                    }
                }
            }

            if (coalescedSessions.isEmpty() && detail.nudges.isEmpty()) {
                Text(
                    text = "No phone sessions or nudges recorded for this night.",
                    color = Slate400,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                if (coalescedSessions.isNotEmpty()) {
                    val filteredSessions = remember(coalescedSessions, minSessionMinutes) {
                        val minSec = minSessionMinutes * 60
                        if (minSec <= 0) coalescedSessions else coalescedSessions.filter { it.durationSec >= minSec }
                    }
                    val hiddenCount = coalescedSessions.size - filteredSessions.size

                    // Build deterministic distinct colors for each app across all coalesced sessions
                    val appPalette = remember {
                        listOf(
                            Color(0xFFFB7185), // Rose/Coral
                            Color(0xFF38BDF8), // Sky Cyan
                            Color(0xFF34D399), // Mint Emerald
                            Color(0xFFFBBF24), // Amber Gold
                            Color(0xFFA78BFA), // Lavender Violet
                            Color(0xFFF472B6), // Pink
                            Color(0xFF2DD4BF), // Teal
                            Color(0xFFFB923C), // Orange
                            Color(0xFFA3E635), // Lime
                            Color(0xFF818CF8), // Indigo
                        )
                    }
                    val allAppsOrdered = remember(coalescedSessions) {
                        coalescedSessions
                            .groupBy { it.appLabel }
                            .map { (label, list) -> label to list.sumOf { it.durationSec.toLong() } }
                            .sortedByDescending { it.second }
                    }
                    val appColorMap = remember(allAppsOrdered) {
                        allAppsOrdered.mapIndexed { idx, (label, _) ->
                            label to appPalette[idx % appPalette.size]
                        }.toMap()
                    }
                    val visibleAppTotals = remember(filteredSessions) {
                        filteredSessions
                            .groupBy { it.appLabel }
                            .map { (label, list) -> label to list.sumOf { it.durationSec.toLong() } }
                            .sortedByDescending { it.second }
                    }

                    // Color-coded App Sessions Timeline Bar
                    val sessionStartMs = remember(coalescedSessions, winStart) {
                        val earliest = coalescedSessions.mapNotNull { parseIsoEpochSheet(it.startedAt) }.minOrNull()
                        when {
                            winStart != null && earliest != null -> minOf(winStart, earliest)
                            else -> winStart ?: earliest
                        }
                    }
                    val sessionEndMs = remember(coalescedSessions, winEnd) {
                        val latest = coalescedSessions.mapNotNull { parseIsoEpochSheet(it.endedAt) }.maxOrNull()
                        when {
                            winEnd != null && latest != null -> maxOf(winEnd, latest)
                            else -> winEnd ?: latest
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "SESSIONS (${filteredSessions.size})",
                            color = Slate400,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp,
                        )
                        if (hiddenCount > 0) {
                            Text(
                                text = "$hiddenCount hidden (<${minSessionMinutes}m)",
                                color = Slate500,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    // Minimum duration filter pills (All | ≥1m | ≥2m | ≥5m | ≥10m)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Min:", color = Slate500, fontSize = 10.sp)
                        listOf(0 to "All", 1 to "≥1m", 2 to "≥2m", 5 to "≥5m", 10 to "≥10m").forEach { (mins, label) ->
                            val selected = minSessionMinutes == mins
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Moon500.copy(alpha = 0.25f) else Obsidian850)
                                    .border(
                                        1.dp,
                                        if (selected) Moon400.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { minSessionMinutes = mins }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Moon300 else Slate400,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }

                    if (sessionStartMs != null && sessionEndMs != null && sessionEndMs > sessionStartMs) {
                        val appAxisStart = timeFmt.format(Instant.ofEpochMilli(sessionStartMs))
                        val appAxisEnd = timeFmt.format(Instant.ofEpochMilli(sessionEndMs))
                        val spanTotalMs = (sessionEndMs - sessionStartMs).toFloat()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Obsidian950)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(appAxisStart, color = Slate400, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                Text("App Sessions Timeline", color = Moon300, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                Text(appAxisEnd, color = Slate400, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Obsidian850)
                                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp)),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    // Shaded wind-down & early-wake edge buffers
                                    if (winStart != null && winEnd != null && coreStartMs != null && coreEndMs != null) {
                                        val wsX = ((winStart - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        val csX = ((coreStartMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        val ceX = ((coreEndMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        val weX = ((winEnd - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        if (csX > wsX) {
                                            drawRect(
                                                color = Champagne400.copy(alpha = 0.14f),
                                                topLeft = Offset(wsX, 0f),
                                                size = Size(csX - wsX, size.height),
                                            )
                                        }
                                        if (weX > ceX) {
                                            drawRect(
                                                color = Champagne400.copy(alpha = 0.14f),
                                                topLeft = Offset(ceX, 0f),
                                                size = Size(weX - ceX, size.height),
                                            )
                                        }
                                    }

                                    filteredSessions.forEach { s ->
                                        val sMs = parseIsoEpochSheet(s.startedAt) ?: return@forEach
                                        val eMs = parseIsoEpochSheet(s.endedAt) ?: return@forEach
                                        val left = ((sMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        val right = ((eMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        val appColor = appColorMap[s.appLabel] ?: Coral400
                                        drawRect(
                                            color = appColor.copy(alpha = 0.90f),
                                            topLeft = Offset(left, 0f),
                                            size = Size((right - left).coerceAtLeast(3.dp.toPx()), size.height),
                                        )
                                    }

                                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                                    // Dashed bedtime start/end markers if sessions extend outside bedtime
                                    if (winStart != null && winStart > sessionStartMs && winStart < sessionEndMs) {
                                        val x = ((winStart - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.45f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.dp.toPx(),
                                            pathEffect = dash,
                                        )
                                    }
                                    if (winEnd != null && winEnd > sessionStartMs && winEnd < sessionEndMs) {
                                        val x = ((winEnd - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.45f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.dp.toPx(),
                                            pathEffect = dash,
                                        )
                                    }
                                    // Dashed champagne edge-buffer / strict-core lines
                                    if (coreStartMs != null && coreStartMs in sessionStartMs..sessionEndMs) {
                                        val x = ((coreStartMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        drawLine(
                                            color = Champagne400.copy(alpha = 0.85f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.2.dp.toPx(),
                                            pathEffect = dash,
                                        )
                                    }
                                    if (coreEndMs != null && coreEndMs in sessionStartMs..sessionEndMs) {
                                        val x = ((coreEndMs - sessionStartMs) / spanTotalMs).coerceIn(0f, 1f) * size.width
                                        drawLine(
                                            color = Champagne400.copy(alpha = 0.85f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.2.dp.toPx(),
                                            pathEffect = dash,
                                        )
                                    }
                                }
                            }

                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                visibleAppTotals.forEach { (label, durSec) ->
                                    val c = appColorMap[label] ?: Coral400
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(c),
                                        )
                                        Text(
                                            text = "$label (${formatCompactMin(durSec)})",
                                            color = Slate300,
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredSessions.isEmpty()) {
                        Text(
                            text = "No sessions ≥${minSessionMinutes}m on this night.",
                            color = Slate500,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredSessions.take(30).forEach { s ->
                                val sStr = parseIsoEpochSheet(s.startedAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                                val eStr = parseIsoEpochSheet(s.endedAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                                val appColor = appColorMap[s.appLabel] ?: Coral400
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Obsidian950.copy(alpha = 0.85f))
                                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(appColor),
                                            )
                                            Text(s.appLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            SmallTag(s.source.uppercase(), Obsidian800, Slate400)
                                        }
                                        Text(
                                            text = "$sStr – $eStr",
                                            color = Slate500,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                        )
                                    }
                                    Text(
                                        text = formatDuration(s.durationSec.toLong()),
                                        color = if (s.duringBedtime) Coral300 else Slate400,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                if (detail.nudges.isNotEmpty()) {
                    Text(
                        text = "NUDGES RECEIVED",
                        color = Slate400,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detail.nudges.forEach { n ->
                            val tStr = parseIsoEpochSheet(n.createdAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Champagne400.copy(alpha = 0.10f))
                                    .border(1.dp, Champagne400.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("@${n.senderUsername}", color = Champagne300, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(tStr, color = Slate400, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                }
                                Text(
                                    text = n.message ?: "Nudged by @${n.senderUsername}",
                                    color = Slate200,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 6 & 7. CONFIRMATION SHEETS (Remove Friend / Sign Out)
// =========================================================================
@Composable
fun ConfirmActionSheet(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = Slate400, fontSize = 12.sp, lineHeight = 18.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian800)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", color = Slate200, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Coral500)
                        .clickable(onClick = onConfirm)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(confirmLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// =========================================================================
// 8. CLOUD GUEST UPGRADE SHEET (Link Email or Google, keeping UID & streak)
// =========================================================================
@Composable
fun UpgradeGuestSheet(
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onUpgradeWithEmail: (String, String) -> Unit,
    onUpgradeWithGoogle: () -> Unit,
    onDismiss: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(
                title = "Save Your Guest Account",
                subtitle = "Link Email or Google to keep your @handle, friends & streak forever",
                onClose = onDismiss,
            )

            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Coral500.copy(alpha = 0.13f))
                        .border(1.dp, Coral400.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = Coral400, modifier = Modifier.size(16.dp))
                    Text(errorMessage, color = Color(0xFFFECDD3), fontSize = 12.sp)
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (errorMessage != null) onClearError()
                },
                label = { Text("Email", color = Slate400, fontSize = 12.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = nightTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    if (errorMessage != null) onClearError()
                },
                label = { Text("Password (min. 6 chars)", color = Slate400, fontSize = 12.sp) },
                singleLine = true,
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(
                            imageVector = if (showPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = nightTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            GradientPrimaryButton(
                label = "Link Email & Password",
                enabled = email.isNotBlank() && password.length >= 6,
                loading = isLoading,
                loadingLabel = "Linking account…",
                onClick = { onUpgradeWithEmail(email, password) },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.08f))
                Text("or", color = Slate500, fontSize = 11.sp)
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.08f))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian850)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .clickable(enabled = !isLoading, onClick = onUpgradeWithGoogle)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GoogleGMark(modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Link Google Account", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun SmallStatusBadge(text: String, bg: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SmallTag(text: String, bg: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// =========================================================================
// 9. CLEAR ANALYTICS DATA BY DATE / DATE RANGE SHEET
// =========================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearDataSheet(
    isLoading: Boolean,
    onConfirmClear: (fromDate: String, toDate: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    var isRangeMode by remember { mutableStateOf(false) }
    var fromDate by remember { mutableStateOf(today) }
    var toDate by remember { mutableStateOf(today) }
    var pickingTarget by remember { mutableStateOf<String?>(null) } // "from" | "to"

    val effectiveFrom = if (isRangeMode && fromDate.isAfter(toDate)) toDate else fromDate
    val effectiveTo = if (!isRangeMode) effectiveFrom else if (fromDate.isAfter(toDate)) fromDate else toDate

    OjousamaBottomSheet(onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetHeader(
                title = "Clear Sleep Data",
                subtitle = "Delete sessions, nightly summaries & streaks for selected dates",
                onClose = onDismiss,
            )

            // Mode toggle: Single Date | Date Range
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (!isRangeMode) Moon500.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { isRangeMode = false }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Single Date",
                        color = if (!isRangeMode) Moon300 else Slate400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isRangeMode) Moon500.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { isRangeMode = true }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Date Range",
                        color = if (isRangeMode) Moon300 else Slate400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Quick presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val presets = listOf(
                    "Yesterday" to (today.minusDays(1) to today.minusDays(1)),
                    "Last 7d" to (today.minusDays(6) to today),
                    "Last 30d" to (today.minusDays(29) to today),
                )
                presets.forEach { (label, range) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Obsidian850)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            .clickable {
                                fromDate = range.first
                                toDate = range.second
                                isRangeMode = range.first != range.second
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = Slate300, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Date selector cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DatePickerFieldCard(
                    label = if (isRangeMode) "FROM DATE" else "DATE",
                    dateText = effectiveFrom.toString(),
                    onClick = { pickingTarget = "from" },
                    modifier = Modifier.weight(1f),
                )
                if (isRangeMode) {
                    DatePickerFieldCard(
                        label = "TO DATE",
                        dateText = effectiveTo.toString(),
                        onClick = { pickingTarget = "to" },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = if (effectiveFrom == effectiveTo) {
                    "This will permanently remove all sessions, summaries, and nudges for $effectiveFrom and recalculate your streak."
                } else {
                    "This will permanently remove all sessions, summaries, and nudges from $effectiveFrom through $effectiveTo and recalculate your streak."
                },
                color = Slate400,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian800)
                        .clickable(enabled = !isLoading, onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", color = Slate200, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isLoading) Coral500.copy(alpha = 0.5f) else Coral500)
                        .clickable(enabled = !isLoading) {
                            onConfirmClear(effectiveFrom.toString(), effectiveTo.toString())
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isLoading) "Clearing…" else "Clear Data",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    pickingTarget?.let { target ->
        val initialDate = if (target == "from") fromDate else toDate
        val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            if (target == "from") {
                                fromDate = picked
                                if (!isRangeMode) toDate = picked
                            } else {
                                toDate = picked
                            }
                        }
                        pickingTarget = null
                    },
                ) {
                    Text("OK", color = Moon300)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingTarget = null }) {
                    Text("Cancel", color = Slate400)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DatePickerFieldCard(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Obsidian950)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            color = Slate500,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = Moon300,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = dateText,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Merges consecutive or overlapping same-app backend sessions (such as 5-minute periodic
 * checkpoints or overlapping live + backfill rows) into single clean display sessions.
 */
private fun coalesceNightSessions(
    sessions: List<NightSessionDto>,
    maxGapMs: Long = 20_000L,
): List<NightSessionDto> {
    if (sessions.size <= 1) return sessions
    data class Parsed(val dto: NightSessionDto, val startMs: Long, val endMs: Long)

    val sorted = sessions.mapNotNull { dto ->
        val s = parseIsoEpochSheet(dto.startedAt) ?: return@mapNotNull null
        val e = parseIsoEpochSheet(dto.endedAt) ?: return@mapNotNull null
        if (e <= s) return@mapNotNull null
        Parsed(dto, s, e)
    }.sortedBy { it.startMs }

    if (sorted.isEmpty()) return sessions

    val merged = ArrayList<Parsed>(sorted.size)
    for (next in sorted) {
        val prev = merged.lastOrNull()
        val canMerge = prev != null &&
            prev.dto.appLabel == next.dto.appLabel &&
            next.startMs <= prev.endMs + maxGapMs

        if (canMerge && prev != null) {
            val combinedEnd = maxOf(prev.endMs, next.endMs)
            val combinedDurSec = ((combinedEnd - prev.startMs) / 1000L).toInt().coerceAtLeast(1)
            val combinedSource = if (prev.dto.source == next.dto.source) prev.dto.source else "merged"
            merged[merged.lastIndex] = Parsed(
                dto = prev.dto.copy(
                    endedAt = Instant.ofEpochMilli(combinedEnd).toString(),
                    durationSec = combinedDurSec,
                    duringBedtime = prev.dto.duringBedtime || next.dto.duringBedtime,
                    source = combinedSource,
                ),
                startMs = prev.startMs,
                endMs = combinedEnd,
            )
        } else {
            merged.add(next)
        }
    }

    return merged.map { it.dto }
}

private fun parseIsoEpochSheet(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return try {
        Instant.parse(iso).toEpochMilli()
    } catch (_: Exception) {
        null
    }
}
