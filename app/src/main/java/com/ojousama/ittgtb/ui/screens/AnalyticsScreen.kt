package com.ojousama.ittgtb.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojousama.ittgtb.network.AnalyticsSummaryResponse
import com.ojousama.ittgtb.network.CulpritAppDto
import com.ojousama.ittgtb.network.FriendLiveStateDto
import com.ojousama.ittgtb.network.HeatmapDayDto
import com.ojousama.ittgtb.network.NightlySummaryDto
import com.ojousama.ittgtb.ui.AnalyticsFriendTarget
import com.ojousama.ittgtb.ui.components.NightCard
import com.ojousama.ittgtb.ui.components.formatCompactMin
import com.ojousama.ittgtb.ui.theme.Amber400
import com.ojousama.ittgtb.ui.theme.Champagne300
import com.ojousama.ittgtb.ui.theme.Champagne400
import com.ojousama.ittgtb.ui.theme.Coral400
import com.ojousama.ittgtb.ui.theme.Mint400
import com.ojousama.ittgtb.ui.theme.Moon300
import com.ojousama.ittgtb.ui.theme.Moon400
import com.ojousama.ittgtb.ui.theme.Moon500
import com.ojousama.ittgtb.ui.theme.Obsidian800
import com.ojousama.ittgtb.ui.theme.Obsidian850
import com.ojousama.ittgtb.ui.theme.Obsidian900
import com.ojousama.ittgtb.ui.theme.Slate300
import com.ojousama.ittgtb.ui.theme.Slate400
import com.ojousama.ittgtb.ui.theme.Slate500
import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    summary: AnalyticsSummaryResponse?,
    selectedDays: Int,
    friends: List<FriendLiveStateDto>,
    selectedTarget: AnalyticsFriendTarget?,
    blockedReason: String?,
    isLoading: Boolean,
    onSelectTarget: (AnalyticsFriendTarget?) -> Unit,
    onSelectDays: (Int) -> Unit,
    onRefresh: () -> Unit,
    onSelectNight: (String) -> Unit,
) {
    LaunchedEffect(selectedTarget) {
        if (summary == null && blockedReason == null) onRefresh()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + 7D/30D Segmented Control + Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedTarget == null) "Sleep Analytics" else "@${selectedTarget.username}'s Stats",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = if (selectedTarget == null) {
                            "Tap any heatmap day to inspect its timeline"
                        } else {
                            "Friend's bedtime history · tap a day for timeline"
                        },
                        color = Slate400,
                        fontSize = 11.sp,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Obsidian900)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                            .padding(3.dp),
                    ) {
                        DaysTogglePill("7D", selectedDays == 7) { onSelectDays(7) }
                        DaysTogglePill("30D", selectedDays == 30) { onSelectDays(30) }
                    }

                    val spin = rememberInfiniteTransition(label = "statsSpin")
                    val angle by spin.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
                        label = "angle",
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Obsidian850)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(11.dp))
                            .clickable(enabled = !isLoading, onClick = onRefresh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh analytics",
                            tint = if (isLoading) Moon300 else Slate300,
                            modifier = Modifier
                                .size(15.dp)
                                .rotate(if (isLoading) angle else 0f),
                        )
                    }
                }
            }
        }

        // Friend Stats Switcher Strip (You | @friend1 | @friend2...)
        if (friends.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatsTargetChip(
                        label = "You",
                        selected = selectedTarget == null,
                        locked = false,
                        onClick = { onSelectTarget(null) },
                    )
                    friends.forEach { f ->
                        StatsTargetChip(
                            label = "@${f.username}",
                            selected = selectedTarget?.userId == f.userId,
                            locked = !f.shareStatsWithFriends,
                            onClick = {
                                onSelectTarget(AnalyticsFriendTarget(f.userId, f.username))
                            },
                        )
                    }
                }
            }
        }

        if (!blockedReason.isNullOrBlank()) {
            item {
                NightCard(
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Obsidian800)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Slate400,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Text(
                            text = "Stats Sharing Off",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = blockedReason,
                            color = Slate400,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        if (summary == null) {
            item {
                NightCard(
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isLoading) "Loading nightly analytics…" else "Tap refresh to load streaks and nightly trends.",
                        color = Slate400,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
            return@LazyColumn
        }

        // 1. Streak Hero Bento (3 equal tiles)
        item {
            val passedCount = summary.nights.count { it.outcome == "passed" }
            val passRate = if (summary.nights.isNotEmpty()) {
                ((passedCount.toFloat() / summary.nights.size) * 100f).roundToInt()
            } else 0

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroBentoCard(
                    title = "CURRENT",
                    value = "${summary.currentStreak}d",
                    subtitle = "Active streak",
                    valueColor = Champagne300,
                    modifier = Modifier.weight(1f),
                )
                HeroBentoCard(
                    title = "LONGEST",
                    value = "${summary.longestStreak}d",
                    subtitle = "Personal best",
                    valueColor = Moon300,
                    modifier = Modifier.weight(1f),
                )
                HeroBentoCard(
                    title = "PASS RATE",
                    value = "$passRate%",
                    subtitle = "Last ${selectedDays} nights",
                    valueColor = Mint400,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. 90-Day Bedtime Heatmap
        item {
            StreakHeatmapCard(
                heatmap = summary.heatmap,
                onSelectNight = onSelectNight,
            )
        }

        // 3. Late-Night Screen Time Bar Chart
        item {
            ScreenTimeTrendCard(
                nights = summary.nights,
                graceMinutes = summary.graceMinutes,
            )
        }

        // 4. Sleep Time Drift Area Chart
        item {
            SleepDriftTrendCard(
                nights = summary.nights,
                bedtimeStartLabel = summary.bedtimeStart,
            )
        }

        // 5. Top Bedtime Culprit Apps
        item {
            TopCulpritAppsCard(
                apps = summary.topCulpritApps,
                days = selectedDays,
            )
        }
    }
}

@Composable
private fun StatsTargetChip(
    label: String,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Moon500.copy(alpha = 0.24f) else Obsidian850)
            .border(
                1.dp,
                if (selected) Moon400.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Moon300 else Slate300,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
        if (locked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Private",
                tint = Slate500,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@Composable
private fun DaysTogglePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Moon500.copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Moon300 else Slate400,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HeroBentoCard(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    NightCard(
        cornerRadius = 18.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = Slate400,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = valueColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Slate500,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun StreakHeatmapCard(
    heatmap: List<HeatmapDayDto>,
    onSelectNight: (String) -> Unit,
) {
    val byDate = remember(heatmap) { heatmap.associateBy { it.nightDate } }
    val today = remember { LocalDate.now() }
    val days91 = remember(today) {
        (90 downTo 0).map { offset -> today.minusDays(offset.toLong()) }
    }
    val weeks = remember(days91) { days91.chunked(7) }

    NightCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "90-Day Bedtime Heatmap",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeatmapLegendDot("Pass", Mint400)
                    HeatmapLegendDot("Fail", Coral400)
                    HeatmapLegendDot("Unver.", Amber400)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEach { date ->
                            val key = date.toString()
                            val outcome = byDate[key]?.outcome
                            val color = when (outcome) {
                                "passed" -> Mint400.copy(alpha = 0.85f)
                                "failed" -> Coral400.copy(alpha = 0.88f)
                                "unverified" -> Amber400.copy(alpha = 0.78f)
                                else -> Obsidian800.copy(alpha = 0.90f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color)
                                    .clickable { onSelectNight(key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(text = label, color = Slate400, fontSize = 10.sp)
    }
}

@Composable
private fun ScreenTimeTrendCard(
    nights: List<NightlySummaryDto>,
    graceMinutes: Int,
) {
    val avgUsageMin = remember(nights) {
        if (nights.isEmpty()) 0
        else (nights.map { it.totalBedtimeUsageSec }.average() / 60.0).roundToInt()
    }

    NightCard(
        cornerRadius = 24.dp,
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
                Text(
                    text = "Late-Night Screen Time",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Avg ${avgUsageMin}m / night",
                    color = Slate400,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }

            if (nights.isEmpty()) {
                Text(
                    text = "No finalized nights yet.",
                    color = Slate500,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                val graceSec = (graceMinutes * 60).coerceAtLeast(60)
                val maxSec = maxOf(
                    nights.maxOf { it.totalBedtimeUsageSec },
                    (graceMinutes + 8) * 60,
                    25 * 60,
                )
                val maxMin = (maxSec / 60).coerceAtLeast(1)

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Left Y-axis ticks
                        Column(
                            modifier = Modifier
                                .height(152.dp)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text("${maxMin}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text("${maxMin / 2}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Text("0m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    // Subtle horizontal gridlines
                                    listOf(0f, 0.5f, 1f).forEach { frac ->
                                        val gy = size.height * frac
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.05f),
                                            start = Offset(0f, gy),
                                            end = Offset(size.width, gy),
                                            strokeWidth = 1f,
                                        )
                                    }

                                    val count = nights.size.coerceAtLeast(1)
                                    val gap = if (count <= 10) 8.dp.toPx() else 3.dp.toPx()
                                    val rawBarW = ((size.width - gap * (count - 1)) / count)
                                    val barW = rawBarW.coerceIn(4f, 24.dp.toPx())
                                    val totalUsedW = count * barW + (count - 1) * gap
                                    val startX = ((size.width - totalUsedW) / 2f).coerceAtLeast(0f)

                                    nights.forEachIndexed { idx, night ->
                                        val ratio = (night.totalBedtimeUsageSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f)
                                        val barH = (size.height * ratio).coerceAtLeast(4f)
                                        val x = startX + idx * (barW + gap)
                                        val y = size.height - barH
                                        val barColor = when (night.outcome) {
                                            "passed" -> Mint400.copy(alpha = 0.85f)
                                            "failed" -> Coral400.copy(alpha = 0.88f)
                                            else -> Amber400.copy(alpha = 0.72f)
                                        }
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset(x, y),
                                            size = Size(barW, barH),
                                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                        )
                                    }

                                    // Champagne dashed grace threshold line
                                    val graceY = size.height * (1f - (graceSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f))
                                    drawLine(
                                        color = Champagne400.copy(alpha = 0.85f),
                                        start = Offset(0f, graceY),
                                        end = Offset(size.width, graceY),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                    )
                                }

                                // Grace badge aligned cleanly at top-right
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Obsidian900.copy(alpha = 0.82f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Grace ${graceMinutes}m",
                                        color = Champagne400,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val firstLabel = nights.first().nightDate.takeLast(5)
                                val midLabel = nights[nights.size / 2].nightDate.takeLast(5)
                                val lastLabel = nights.last().nightDate.takeLast(5)
                                Text(firstLabel, color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                if (nights.size > 2) {
                                    Text(midLabel, color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                                if (nights.size > 1) {
                                    Text(lastLabel, color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepDriftTrendCard(
    nights: List<NightlySummaryDto>,
    bedtimeStartLabel: String,
) {
    val driftPoints = remember(nights) {
        nights.mapNotNull { n ->
            val targetMs = parseIsoEpoch(n.bedtimeTargetStart) ?: return@mapNotNull null
            val lastMs = parseIsoEpoch(n.lastActiveAt) ?: targetMs
            val driftMin = ((lastMs - targetMs) / 60_000L).toFloat().coerceAtLeast(0f)
            n.nightDate to driftMin
        }
    }

    val avgDrift = remember(driftPoints) {
        if (driftPoints.isEmpty()) 0 else driftPoints.map { it.second }.average().roundToInt()
    }

    NightCard(
        cornerRadius = 24.dp,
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
                Text(
                    text = "Sleep Time Drift",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Avg past $bedtimeStartLabel: +${avgDrift}m",
                    color = Moon300,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }

            if (driftPoints.isEmpty()) {
                Text(
                    text = "No sleep onset data yet.",
                    color = Slate500,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                val maxDrift = maxOf(driftPoints.maxOf { it.second }, 45f)
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .height(136.dp)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text("+${maxDrift.roundToInt()}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("+${(maxDrift / 2f).roundToInt()}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("+0m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp),
                        ) {
                            listOf(0f, 0.5f, 1f).forEach { frac ->
                                val gy = size.height * frac
                                drawLine(
                                    color = Color.White.copy(alpha = 0.05f),
                                    start = Offset(0f, gy),
                                    end = Offset(size.width, gy),
                                    strokeWidth = 1f,
                                )
                            }

                            val n = driftPoints.size
                            val stepX = if (n > 1) size.width / (n - 1) else size.width / 2f
                            val pts = driftPoints.mapIndexed { i, (_, min) ->
                                val x = if (n > 1) i * stepX else size.width / 2f
                                val y = size.height * (1f - (min / maxDrift).coerceIn(0f, 1f))
                                Offset(x, y.coerceIn(8f, size.height - 8f))
                            }

                            if (pts.size >= 2) {
                                val linePath = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.size - 1) {
                                        val p0 = pts[i]
                                        val p1 = pts[i + 1]
                                        val cx = (p0.x + p1.x) / 2f
                                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                    }
                                }
                                val fillPath = Path().apply {
                                    addPath(linePath)
                                    lineTo(pts.last().x, size.height)
                                    lineTo(pts.first().x, size.height)
                                    close()
                                }
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Moon400.copy(alpha = 0.32f), Color.Transparent),
                                    ),
                                )
                                drawPath(
                                    path = linePath,
                                    color = Moon400,
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }

                            val dotRadius = if (n <= 10) 3.5.dp.toPx() else 2.dp.toPx()
                            pts.forEach { pt ->
                                drawCircle(
                                    color = Champagne400,
                                    radius = dotRadius,
                                    center = pt,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(driftPoints.first().first.takeLast(5), color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            if (driftPoints.size > 1) {
                                Text(driftPoints.last().first.takeLast(5), color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopCulpritAppsCard(
    apps: List<CulpritAppDto>,
    days: Int,
) {
    NightCard(
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Top Bedtime Culprit Apps",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Last ${days}d",
                    color = Slate400,
                    fontSize = 11.sp,
                )
            }

            if (apps.isEmpty()) {
                Text(
                    text = "Clean record — no late-night culprit apps recorded yet!",
                    color = Mint400,
                    fontSize = 12.sp,
                )
            } else {
                val maxDur = apps.maxOf { it.totalDurationSec }.coerceAtLeast(1L)
                apps.forEachIndexed { idx, app ->
                    val isPrivate = app.appLabel.equals("Private App", ignoreCase = true)
                    val pct = (app.totalDurationSec.toFloat() / maxDur.toFloat()).coerceIn(0.08f, 1f)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "%02d".format(idx + 1),
                                    color = Slate500,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                )
                                Text(
                                    text = app.appLabel,
                                    color = if (isPrivate) Moon300 else Color(0xFFF1F5F9),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontStyle = if (isPrivate) FontStyle.Italic else FontStyle.Normal,
                                )
                                if (isPrivate) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Private App",
                                        tint = Moon400,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${formatCompactMin(app.totalDurationSec)} · ${app.sessionCount}x",
                                color = Slate400,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Obsidian800),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pct)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) Coral400 else Moon400.copy(alpha = 0.80f)),
                            )
                        }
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
