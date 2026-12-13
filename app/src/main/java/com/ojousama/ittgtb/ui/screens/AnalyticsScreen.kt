package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.network.AnalyticsSummaryResponse
import com.ojousama.ittgtb.network.CulpritAppDto
import com.ojousama.ittgtb.network.HeatmapDayDto
import com.ojousama.ittgtb.network.NightDetailResponse
import com.ojousama.ittgtb.network.NightlySummaryDto
import com.ojousama.ittgtb.ui.theme.AmberWarn
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.MidnightSurfaceVariant
import com.ojousama.ittgtb.ui.theme.MintOk
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AnalyticsScreen(
    summary: AnalyticsSummaryResponse?,
    selectedDays: Int,
    nightDetail: NightDetailResponse?,
    isLoading: Boolean,
    onSelectDays: (Int) -> Unit,
    onRefresh: () -> Unit,
    onSelectNight: (String) -> Unit,
    onCloseNightDetail: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (summary == null) onRefresh()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + 7D / 30D toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Streaks & Analytics",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RangeChip("7D", selectedDays == 7) { onSelectDays(7) }
                    RangeChip("30D", selectedDays == 30) { onSelectDays(30) }
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(if (isLoading) "..." else "↻")
                    }
                }
            }
        }

        if (summary == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isLoading) "Loading nightly analytics..." else "Tap ↻ to load your streak and nightly trends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            return@LazyColumn
        }

        // 1. Streak Hero Card
        item {
            val passedCount = summary.nights.count { it.outcome == "passed" }
            val passRate = if (summary.nights.isNotEmpty()) {
                (passedCount * 100) / summary.nights.size
            } else 0

            Card(
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatColumn("Current Streak", "🔥 ${summary.currentStreak}d", MintOk)
                    StatColumn("Longest Streak", "🏆 ${summary.longestStreak}d", AmberWarn)
                    StatColumn("${selectedDays}d Pass Rate", "$passRate%", LavenderAccent)
                }
            }
        }

        // 2. 90-Day Streak Heatmap
        item {
            StreakHeatmapCard(
                heatmap = summary.heatmap,
                onSelectNight = onSelectNight,
            )
        }

        // 3. Single-Night Timeline (shown when user taps a day in the heatmap or trend)
        if (nightDetail != null) {
            item {
                SingleNightTimelineCard(
                    detail = nightDetail,
                    onClose = onCloseNightDetail,
                )
            }
        }

        // 4. Late-Night Screen Time Trend (Bar Chart)
        item {
            ScreenTimeTrendCard(
                nights = summary.nights,
                graceMinutes = summary.graceMinutes,
                days = selectedDays,
            )
        }

        // 5. Actual Sleep Time Drift Trend (Last Active vs Bedtime Target)
        item {
            SleepDriftTrendCard(
                nights = summary.nights,
                bedtimeStartLabel = summary.bedtimeStart,
            )
        }

        // 6. Top Culprit Apps
        item {
            TopCulpritAppsCard(
                apps = summary.topCulpritApps,
                days = selectedDays,
            )
        }
    }
}

@Composable
private fun RangeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) LavenderAccent else MidnightSurfaceVariant,
            contentColor = if (selected) Color(0xFF140D26) else MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatColumn(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun StreakHeatmapCard(
    heatmap: List<HeatmapDayDto>,
    onSelectNight: (String) -> Unit,
) {
    val byDate = remember(heatmap) { heatmap.associateBy { it.nightDate } }
    val today = remember { LocalDate.now() }
    val days90 = remember(today) {
        (89 downTo 0).map { offset -> today.minusDays(offset.toLong()) }
    }
    // 13 columns x 7 rows (91 slots; last slot is today)
    val weeks = remember(days90) { days90.chunked(7) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "90-Day Streak Heatmap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Tap a day for timeline",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { date ->
                            val key = date.toString()
                            val cell = byDate[key]
                            val color = when (cell?.outcome) {
                                "passed" -> MintOk
                                "failed" -> RoseAlert
                                "unverified" -> AmberWarn
                                else -> MidnightSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color)
                                    .clickable { onSelectNight(key) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot("Passed", MintOk)
                LegendDot("Failed", RoseAlert)
                LegendDot("Unverified", AmberWarn)
                LegendDot("No data", MidnightSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun ScreenTimeTrendCard(
    nights: List<NightlySummaryDto>,
    graceMinutes: Int,
    days: Int,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Late-Night Screen Time (${days}d)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Dashed line marks your ${graceMinutes}m grace buffer.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (nights.isEmpty()) {
                Text("No finalized nights yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else {
                val graceSec = (graceMinutes * 60).coerceAtLeast(60)
                val maxSec = maxOf(
                    nights.maxOf { it.totalBedtimeUsageSec },
                    graceSec * 2,
                    300,
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    val count = nights.size.coerceAtLeast(1)
                    val gap = 4.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)

                    // Grace threshold dashed line
                    val graceY = size.height * (1f - (graceSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f))
                    drawLine(
                        color = AmberWarn.copy(alpha = 0.7f),
                        start = Offset(0f, graceY),
                        end = Offset(size.width, graceY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    )

                    nights.forEachIndexed { idx, night ->
                        val ratio = (night.totalBedtimeUsageSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f)
                        val barH = (size.height * ratio).coerceAtLeast(3f)
                        val x = idx * (barW + gap)
                        val y = size.height - barH
                        val barColor = when (night.outcome) {
                            "passed" -> MintOk
                            "failed" -> RoseAlert
                            else -> AmberWarn
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val avgSec = nights.map { it.totalBedtimeUsageSec }.average().toLong()
                Text(
                    text = "Average bedtime usage: ${formatDuration(avgSec)} / night",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun SleepDriftTrendCard(
    nights: List<NightlySummaryDto>,
    bedtimeStartLabel: String,
) {
    // Compute minutes after bedtime_target_start for each night's last_active_at
    val driftPoints = remember(nights) {
        nights.mapNotNull { n ->
            val targetMs = parseIsoEpoch(n.bedtimeTargetStart) ?: return@mapNotNull null
            val lastMs = parseIsoEpoch(n.lastActiveAt) ?: targetMs
            val driftMin = ((lastMs - targetMs) / 60_000L).toFloat().coerceAtLeast(0f)
            n.nightDate to driftMin
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Actual Sleep Time Drift",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Minutes past your $bedtimeStartLabel target when phone activity finally stopped.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (driftPoints.isEmpty()) {
                Text("No sleep onset data yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else {
                val maxDrift = maxOf(driftPoints.maxOf { it.second }, 60f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val n = driftPoints.size
                    val stepX = if (n > 1) size.width / (n - 1) else size.width / 2f
                    val pts = driftPoints.mapIndexed { i, (_, min) ->
                        val x = if (n > 1) i * stepX else size.width / 2f
                        val y = size.height * (1f - (min / maxDrift).coerceIn(0f, 1f))
                        Offset(x, y.coerceIn(6f, size.height - 6f))
                    }
                    for (i in 0 until pts.size - 1) {
                        drawLine(
                            color = LavenderAccent,
                            start = pts[i],
                            end = pts[i + 1],
                            strokeWidth = 3f,
                        )
                    }
                    pts.forEachIndexed { i, pt ->
                        val dotColor = if (driftPoints[i].second <= 5f) MintOk else RoseAlert
                        drawCircle(color = dotColor, radius = 5.dp.toPx(), center = pt)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val avgDrift = driftPoints.map { it.second }.average().toInt()
                Text(
                    text = "Average drift past $bedtimeStartLabel: +${avgDrift}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun TopCulpritAppsCard(
    apps: List<CulpritAppDto>,
    days: Int,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Top Bedtime Culprit Apps (${days}d)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (apps.isEmpty()) {
                Text(
                    text = "Clean record — no late-night culprit apps recorded yet!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MintOk,
                )
            } else {
                val maxDur = apps.maxOf { it.totalDurationSec }.coerceAtLeast(1L)
                apps.forEach { app ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(app.appLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${formatDuration(app.totalDurationSec)} (${app.sessionCount}x)",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoseAlert,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (app.totalDurationSec.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = RoseAlert,
                            trackColor = MidnightSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleNightTimelineCard(
    detail: NightDetailResponse,
    onClose: () -> Unit,
) {
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Night Timeline · ${detail.nightDate}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    detail.summary?.let { s ->
                        val outcomeColor = when (s.outcome) {
                            "passed" -> MintOk
                            "failed" -> RoseAlert
                            else -> AmberWarn
                        }
                        Text(
                            text = "${s.outcome.uppercase()} · ${formatDuration(s.totalBedtimeUsageSec.toLong())} · ${s.unlockCount} unlocks",
                            style = MaterialTheme.typography.labelSmall,
                            color = outcomeColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                TextButton(onClick = onClose) { Text("Close") }
            }

            // Horizontal timeline bar across bedtime window
            val winStart = parseIsoEpoch(detail.summary?.bedtimeTargetStart)
            val winEnd = parseIsoEpoch(detail.summary?.bedtimeTargetEnd)
            if (winStart != null && winEnd != null && winEnd > winStart) {
                val totalWinMs = (winEnd - winStart).toFloat()
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MidnightSurfaceVariant)
                ) {
                    detail.sessions.filter { it.duringBedtime }.forEach { sess ->
                        val sMs = parseIsoEpoch(sess.startedAt) ?: return@forEach
                        val eMs = parseIsoEpoch(sess.endedAt) ?: return@forEach
                        val left = ((sMs - winStart) / totalWinMs).coerceIn(0f, 1f) * size.width
                        val right = ((eMs - winStart) / totalWinMs).coerceIn(0f, 1f) * size.width
                        drawRect(
                            color = RoseAlert,
                            topLeft = Offset(left, 0f),
                            size = Size((right - left).coerceAtLeast(3f), size.height),
                        )
                    }
                    detail.nudges.forEach { nudge ->
                        val nMs = parseIsoEpoch(nudge.createdAt) ?: return@forEach
                        val x = ((nMs - winStart) / totalWinMs).coerceIn(0f, 1f) * size.width
                        drawLine(
                            color = AmberWarn,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 3f,
                        )
                    }
                }
            }

            if (detail.sessions.isEmpty() && detail.nudges.isEmpty()) {
                Text(
                    text = "No phone sessions or nudges recorded for this night.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                detail.sessions.take(15).forEach { sess ->
                    val startStr = parseIsoEpoch(sess.startedAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                    val endStr = parseIsoEpoch(sess.endedAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$startStr–$endStr · ${sess.appLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sess.duringBedtime) MaterialTheme.colorScheme.onSurface else TextSecondary,
                        )
                        Text(
                            text = formatDuration(sess.durationSec.toLong()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sess.duringBedtime) RoseAlert else TextSecondary,
                        )
                    }
                }

                if (detail.nudges.isNotEmpty()) {
                    Text(
                        text = "Nudges Received (${detail.nudges.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarn,
                        fontWeight = FontWeight.SemiBold,
                    )
                    detail.nudges.forEach { n ->
                        val atStr = parseIsoEpoch(n.createdAt)?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: ""
                        Text(
                            text = "$atStr · ${n.message ?: "Nudged by @${n.senderUsername}"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

private fun parseIsoEpoch(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return try {
        Instant.parse(iso).toEpochMilli()
    } catch (_: Exception) {
        null
    }
}
