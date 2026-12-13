package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.data.UsageSessionEntity
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.LiveTrackerState
import com.ojousama.ittgtb.tracking.NightDateCalculator
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.tracking.TrackingHealth
import com.ojousama.ittgtb.ui.theme.AmberWarn
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.MidnightSurfaceVariant
import com.ojousama.ittgtb.ui.theme.MintOk
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MonitorScreen(
    trackerState: LiveTrackerState,
    permissions: PermissionSnapshot,
    schedule: BedtimeSchedule,
    recentSessions: List<UsageSessionEntity>,
    unsyncedCount: Int,
    statusBanner: String?,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onRunBackfill: () -> Unit,
    onOpenSetupTab: () -> Unit,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val isBedtimeNow = NightDateCalculator.isInsideBedtime(Instant.ofEpochMilli(nowMs), schedule)
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!permissions.allCoreGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberWarn.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Setup incomplete",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberWarn,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Grant Usage Access, Battery Exemption & Notifications so tracking survives overnight.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onOpenSetupTab) {
                            Text("Fix")
                        }
                    }
                }
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LavenderAccent.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // Live presence card
        item {
            val healthColor = when {
                !trackerState.isServiceRunning -> RoseAlert
                trackerState.trackingHealth == TrackingHealth.PERMISSION_REVOKED -> RoseAlert
                trackerState.trackingHealth == TrackingHealth.DEGRADED -> AmberWarn
                isBedtimeNow && trackerState.isScreenUnlocked -> RoseAlert
                else -> MintOk
            }
            val elapsedSec = ((nowMs - trackerState.stateStartedAtMs).coerceAtLeast(0L) / 1000L)

            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(healthColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (trackerState.isServiceRunning) "TRACKING ACTIVE" else "SERVICE STOPPED",
                                style = MaterialTheme.typography.labelMedium,
                                color = healthColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = if (isBedtimeNow) "BEDTIME WINDOW" else "DAYTIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBedtimeNow) RoseAlert else TextSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val primaryHeadline = when {
                        !trackerState.isServiceRunning -> "Background tracker offline"
                        trackerState.trackingHealth == TrackingHealth.PERMISSION_REVOKED -> "Usage permission revoked"
                        !trackerState.isScreenUnlocked -> "Screen locked · ${formatDuration(elapsedSec)}"
                        trackerState.currentAppLabel != null -> "${trackerState.currentAppLabel} · ${formatDuration(elapsedSec)}"
                        else -> "Screen unlocked · observing..."
                    }

                    Text(
                        text = primaryHeadline,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = buildString {
                            append("Bedtime: ${schedule.bedtimeStart} → ${schedule.bedtimeEnd}")
                            append(" (grace ${schedule.graceMinutes}m)")
                            append(" · seq #${trackerState.lastSeq}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    if (trackerState.currentAppRedacted) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Private App redaction active (package masked locally)",
                            style = MaterialTheme.typography.labelSmall,
                            color = LavenderAccent,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (trackerState.isServiceRunning) {
                            OutlinedButton(
                                onClick = onStopService,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Pause Service")
                            }
                        } else {
                            Button(
                                onClick = onStartService,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Start Tracker")
                            }
                        }
                        Button(
                            onClick = onRunBackfill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MidnightSurfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Test Backfill")
                        }
                    }
                }
            }
        }

        // Room buffer summary
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Local Room Session Buffer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "$unsyncedCount pending sync",
                    style = MaterialTheme.typography.labelMedium,
                    color = LavenderAccent,
                )
            }
        }

        if (recentSessions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No completed app sessions buffered yet. Switch between apps for >5 seconds or tap 'Test Backfill' to query Android's UsageStatsManager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(recentSessions, key = { it.id }) { session ->
                SessionRowCard(session = session, timeFmt = timeFmt)
            }
        }
    }
}

@Composable
private fun SessionRowCard(
    session: UsageSessionEntity,
    timeFmt: DateTimeFormatter,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = session.appLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BadgePill(
                        text = session.source.uppercase(),
                        color = if (session.source == "backfill") LavenderAccent else MintOk,
                    )
                    if (session.duringBedtime) {
                        Spacer(modifier = Modifier.width(6.dp))
                        BadgePill(text = "BEDTIME", color = RoseAlert)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val startStr = timeFmt.format(Instant.ofEpochMilli(session.startedAtMs))
                val endStr = timeFmt.format(Instant.ofEpochMilli(session.endedAtMs))
                Text(
                    text = "${session.nightDate} · $startStr – $endStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Text(
                text = formatDuration(session.durationSec.toLong()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (session.duringBedtime) RoseAlert else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun formatDuration(totalSeconds: Long): String {
    val sec = totalSeconds.coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}
