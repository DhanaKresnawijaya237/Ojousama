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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ojousama.ittgtb.network.TonightLiveDto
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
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
    onOpenClearData: () -> Unit = {},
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

                    if (selectedTarget == null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Obsidian850)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(11.dp))
                                .clickable(enabled = !isLoading, onClick = onOpenClearData),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear date range data",
                                tint = Slate300,
                                modifier = Modifier.size(15.dp),
                            )
                        }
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

        // 0. Live "Tonight So Far" Card (shown only while inside active sleep window)
        summary.tonight?.let { tonight ->
            item {
                TonightLiveCard(
                    tonight = tonight,
                    bedtimeStart = summary.bedtimeStart,
                    bedtimeEnd = summary.bedtimeEnd,
                    graceMinutes = summary.graceMinutes,
                    onClick = { onSelectNight(tonight.nightDate) },
                )
            }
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
                selectedDays = selectedDays,
                onSelectNight = onSelectNight,
            )
        }

        // 4. Sleep Core & Edge Buffers Timeline
        item {
            SleepCoreTimelineCard(
                nights = summary.nights,
                bedtimeStart = summary.bedtimeStart,
                bedtimeEnd = summary.bedtimeEnd,
                graceMinutes = summary.graceMinutes,
                selectedDays = selectedDays,
                onSelectNight = onSelectNight,
            )
        }

        // 5. Sleep Time Drift Area Chart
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
private fun TonightLiveCard(
    tonight: TonightLiveDto,
    bedtimeStart: String,
    bedtimeEnd: String,
    graceMinutes: Int,
    onClick: () -> Unit,
) {
    val accent = if (tonight.graceExceeded) Coral400 else Mint400
    val statusLabel = if (tonight.graceExceeded) "BREACHED" else "IN PROGRESS"
    val usageLabel = if (tonight.totalBedtimeUsageSec <= 0) {
        "0m"
    } else if (tonight.totalBedtimeUsageSec < 60) {
        "${tonight.totalBedtimeUsageSec}s"
    } else {
        formatCompactMin(tonight.totalBedtimeUsageSec.toLong())
    }
    val coreRange = remember(bedtimeStart, bedtimeEnd, graceMinutes) {
        val sp = bedtimeStart.split(":")
        val ep = bedtimeEnd.split(":")
        if (sp.size >= 2 && ep.size >= 2) {
            com.ojousama.ittgtb.tracking.NightDateCalculator.formatStrictCoreRange(
                sp[0].toIntOrNull() ?: 23,
                sp[1].toIntOrNull() ?: 30,
                ep[0].toIntOrNull() ?: 7,
                ep[1].toIntOrNull() ?: 0,
                graceMinutes,
            )
        } else {
            "$bedtimeStart – $bedtimeEnd"
        }
    }

    NightCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Text(
                        text = "TONIGHT · $statusLabel",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    )
                }
                Text(
                    text = "Finalizes at $bedtimeEnd",
                    color = Slate400,
                    fontSize = 11.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = usageLabel,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "Strict core ($coreRange) · 5m limit",
                        color = Slate400,
                        fontSize = 11.sp,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${tonight.unlockCount} ${if (tonight.unlockCount == 1) "unlock" else "unlocks"}",
                        color = Slate300,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tonight.topAppLabel?.let { "Top: $it" } ?: "No apps opened yet",
                        color = Slate400,
                        fontSize = 11.sp,
                    )
                }
            }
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

    var showCalendar by remember { mutableStateOf(false) }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }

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
                    text = if (showCalendar) "Sleep Calendar" else "90-Day Heatmap",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Obsidian900)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .padding(2.dp),
                ) {
                    DaysTogglePill("Heatmap", !showCalendar) { showCalendar = false }
                    DaysTogglePill("Calendar", showCalendar) { showCalendar = true }
                }
            }

            if (!showCalendar) {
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
            } else {
                // Month navigation bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Obsidian850)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                            .clickable { visibleMonth = visibleMonth.minusMonths(1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = Slate300,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    Text(
                        text = visibleMonth.format(monthFormatter),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )

                    val canGoNext = visibleMonth.isBefore(YearMonth.from(today))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Obsidian850.copy(alpha = if (canGoNext) 1f else 0.45f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                            .clickable(enabled = canGoNext) { visibleMonth = visibleMonth.plusMonths(1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next month",
                            tint = if (canGoNext) Slate300 else Slate500,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Weekday headers (Mon..Sun)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { wd ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = wd,
                                color = Slate500,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Calendar grid cells
                val firstOfMonth = visibleMonth.atDay(1)
                val leadingBlanks = firstOfMonth.dayOfWeek.value - 1 // Monday = 1 -> 0 blanks
                val daysInMonth = visibleMonth.lengthOfMonth()
                val totalCells = leadingBlanks + daysInMonth
                val rowCount = (totalCells + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val date = visibleMonth.atDay(dayNum)
                                    val key = date.toString()
                                    val dayData = byDate[key]
                                    val isToday = date == today
                                    val isFuture = date.isAfter(today)
                                    val cellBg = when (dayData?.outcome) {
                                        "passed" -> Mint400.copy(alpha = 0.22f)
                                        "failed" -> Coral400.copy(alpha = 0.24f)
                                        "unverified" -> Amber400.copy(alpha = 0.20f)
                                        else -> Obsidian850.copy(alpha = if (isFuture) 0.35f else 0.78f)
                                    }
                                    val cellBorder = when {
                                        isToday -> Moon400.copy(alpha = 0.85f)
                                        dayData?.outcome == "passed" -> Mint400.copy(alpha = 0.45f)
                                        dayData?.outcome == "failed" -> Coral400.copy(alpha = 0.50f)
                                        dayData?.outcome == "unverified" -> Amber400.copy(alpha = 0.45f)
                                        else -> Color.White.copy(alpha = 0.05f)
                                    }
                                    val textColor = when {
                                        isFuture -> Slate500.copy(alpha = 0.5f)
                                        dayData != null -> Color.White
                                        else -> Slate300
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(cellBg)
                                            .border(1.dp, cellBorder, RoundedCornerShape(9.dp))
                                            .clickable(enabled = !isFuture) { onSelectNight(key) }
                                            .padding(horizontal = 2.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            color = textColor,
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            fontWeight = if (isToday || dayData != null) FontWeight.SemiBold else FontWeight.Normal,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier.height(11.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (dayData != null) {
                                                val mins = (dayData.totalBedtimeUsageSec / 60.0).roundToInt()
                                                val badgeText = when {
                                                    mins <= 0 -> "✓"
                                                    mins >= 60 -> "${mins / 60}h"
                                                    else -> "${mins}m"
                                                }
                                                Text(
                                                    text = badgeText,
                                                    color = when (dayData.outcome) {
                                                        "passed" -> Mint400
                                                        "failed" -> Coral400
                                                        else -> Amber400
                                                    },
                                                    fontSize = 8.sp,
                                                    lineHeight = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    fontFamily = FontFamily.Monospace,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeatmapLegendDot("Pass", Mint400)
                HeatmapLegendDot("Fail", Coral400)
                HeatmapLegendDot("Unverified", Amber400)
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
    selectedDays: Int,
    onSelectNight: (String) -> Unit,
) {
    val avgUsageMin = remember(nights) {
        if (nights.isEmpty()) 0
        else (nights.map { it.totalBedtimeUsageSec }.average() / 60.0).roundToInt()
    }
    val byDate = remember(nights) { nights.associateBy { it.nightDate } }
    val today = remember { LocalDate.now() }
    val slotDates = remember(today, selectedDays) {
        val count = selectedDays.coerceIn(7, 30)
        (count - 1 downTo 0).map { offset -> today.minusDays(offset.toLong()) }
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
                Column {
                    Text(
                        text = "Late-Night Screen Time",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Strict sleep core usage · dashed = 5m limit",
                        color = Slate500,
                        fontSize = 10.sp,
                    )
                }
                Text(
                    text = "Avg ${avgUsageMin}m",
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
                val graceSec = 300
                val maxSec = maxOf(
                    nights.maxOf { it.totalBedtimeUsageSec },
                    15 * 60,
                )
                val maxMin = (maxSec / 60).coerceAtLeast(1)
                val graceFrac = (graceSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f)
                val chartHeight = 152.dp

                Row(modifier = Modifier.fillMaxWidth()) {
                    // Left Y-axis ticks
                    Column(
                        modifier = Modifier
                            .height(chartHeight)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text("${maxMin}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("${maxMin / 2}m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("0m", color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chartHeight),
                        ) {
                            val totalH = maxHeight
                            val graceLineOffsetY = totalH * (1f - graceFrac)

                            // Background gridlines + champagne dashed grace threshold line
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                listOf(0f, 0.5f, 1f).forEach { frac ->
                                    val gy = size.height * frac
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.05f),
                                        start = Offset(0f, gy),
                                        end = Offset(size.width, gy),
                                        strokeWidth = 1f,
                                    )
                                }
                                val graceY = size.height * (1f - graceFrac)
                                drawLine(
                                    color = Champagne400.copy(alpha = 0.85f),
                                    start = Offset(0f, graceY),
                                    end = Offset(size.width, graceY),
                                    strokeWidth = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                )
                            }

                            // Bars aligned to full 7D / 30D calendar slots
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(if (selectedDays <= 7) 6.dp else 2.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                slotDates.forEach { date ->
                                    val key = date.toString()
                                    val night = byDate[key]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .let { mod ->
                                                if (night != null) mod.clickable { onSelectNight(key) } else mod
                                            },
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        if (night != null) {
                                            val ratio = (night.totalBedtimeUsageSec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f)
                                            val mins = (night.totalBedtimeUsageSec / 60.0).roundToInt()
                                            val barColor = when (night.outcome) {
                                                "passed" -> Mint400.copy(alpha = 0.88f)
                                                "failed" -> Coral400.copy(alpha = 0.90f)
                                                else -> Amber400.copy(alpha = 0.78f)
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Bottom,
                                                modifier = Modifier.fillMaxHeight(),
                                            ) {
                                                if (selectedDays <= 7) {
                                                    Text(
                                                        text = "${mins}m",
                                                        color = barColor,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(bottom = 2.dp),
                                                    )
                                                }
                                                val barHeightDp = (totalH * ratio).coerceAtLeast(4.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(if (selectedDays <= 7) 0.72f else 0.92f)
                                                        .height(barHeightDp)
                                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                                        .background(barColor),
                                                )
                                            }
                                        } else {
                                            // Subtle placeholder dot for days without recorded data
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(if (selectedDays <= 7) 0.55f else 0.8f)
                                                    .height(2.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.08f)),
                                            )
                                        }
                                    }
                                }
                            }

                            // Grace badge anchored directly above the dashed grace line
                            val badgeY = (graceLineOffsetY - 18.dp).coerceIn(0.dp, totalH - 18.dp)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = badgeY)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Obsidian900.copy(alpha = 0.88f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "5m limit",
                                    color = Champagne400,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // X-axis date labels aligned directly beneath each bar
                        if (selectedDays <= 7) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                slotDates.forEach { date ->
                                    val isRecorded = byDate.containsKey(date.toString())
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "%02d/%02d".format(date.monthValue, date.dayOfMonth),
                                            color = if (isRecorded) Slate300 else Slate500,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val first = slotDates.first()
                                val mid = slotDates[slotDates.size / 2]
                                val last = slotDates.last()
                                Text("%02d/%02d".format(first.monthValue, first.dayOfMonth), color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                Text("%02d/%02d".format(mid.monthValue, mid.dayOfMonth), color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                Text("%02d/%02d".format(last.monthValue, last.dayOfMonth), color = Slate500, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepCoreTimelineCard(
    nights: List<NightlySummaryDto>,
    bedtimeStart: String,
    bedtimeEnd: String,
    graceMinutes: Int,
    selectedDays: Int,
    onSelectNight: (String) -> Unit,
) {
    val startMinOfDay = remember(bedtimeStart) { parseHmToMinutes(bedtimeStart, 23 * 60 + 30) }
    val endMinOfDay = remember(bedtimeEnd) { parseHmToMinutes(bedtimeEnd, 7 * 60) }
    val windowDurationMin = remember(startMinOfDay, endMinOfDay) {
        val diff = if (endMinOfDay > startMinOfDay) {
            endMinOfDay - startMinOfDay
        } else {
            (24 * 60 - startMinOfDay) + endMinOfDay
        }
        diff.coerceAtLeast(30)
    }
    val effectiveEdgeMin = remember(windowDurationMin, graceMinutes) {
        graceMinutes.coerceAtLeast(0).coerceAtMost(windowDurationMin / 4)
    }
    val edgeFrac = (effectiveEdgeMin.toFloat() / windowDurationMin.toFloat()).coerceIn(0f, 0.25f)
    val coreStartLabel = remember(startMinOfDay, effectiveEdgeMin) {
        formatMinutesOfDay(startMinOfDay + effectiveEdgeMin)
    }
    val coreEndLabel = remember(endMinOfDay, effectiveEdgeMin) {
        formatMinutesOfDay(endMinOfDay - effectiveEdgeMin)
    }

    val byDate = remember(nights) { nights.associateBy { it.nightDate } }
    val rowCount = if (selectedDays <= 7) 7 else 14
    val slotDates = remember(rowCount, nights) {
        val endDate = nights
            .mapNotNull { runCatching { LocalDate.parse(it.nightDate) }.getOrNull() }
            .maxOrNull() ?: LocalDate.now().minusDays(1)
        (0 until rowCount).map { i -> endDate.minusDays(i.toLong()) }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sleep Core & Edge Buffers",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (effectiveEdgeMin > 0) {
                            "Core $coreStartLabel–$coreEndLabel · ±${effectiveEdgeMin}m wind-down & wake buffer"
                        } else {
                            "Strict window $bedtimeStart–$bedtimeEnd · no edge buffer"
                        },
                        color = Slate500,
                        fontSize = 10.sp,
                    )
                }
                Text(
                    text = if (effectiveEdgeMin > 0) "±${effectiveEdgeMin}m" else "Strict",
                    color = Champagne300,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Horizontal X-axis time header: bedtimeStart | coreStart ... coreEnd | bedtimeEnd
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(bedtimeStart, color = Slate500, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                if (effectiveEdgeMin > 0) {
                    Text(coreStartLabel, color = Champagne400, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Text(coreEndLabel, color = Champagne400, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                }
                Text(bedtimeEnd, color = Slate500, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }

            // Horizontal rows (one per night, most recent at top)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                slotDates.forEach { date ->
                    val key = date.toString()
                    val night = byDate[key]
                    val dateColor = when (night?.outcome) {
                        "passed" -> Mint400
                        "failed" -> Coral400
                        "unverified" -> Amber400
                        else -> Slate500
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                if (night != null) mod.clickable { onSelectNight(key) } else mod
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "%02d/%02d".format(date.monthValue, date.dayOfMonth),
                            color = dateColor,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (night != null) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.width(36.dp),
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Obsidian900.copy(alpha = 0.75f))
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(6.dp)),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val leftBufW = size.width * edgeFrac
                                val rightBufX = size.width * (1f - edgeFrac)
                                val coreW = (rightBufX - leftBufW).coerceAtLeast(0f)

                                // Shaded wind-down & early-wake buffer zones
                                if (effectiveEdgeMin > 0) {
                                    drawRect(
                                        color = Champagne400.copy(alpha = 0.14f),
                                        topLeft = Offset(0f, 0f),
                                        size = Size(leftBufW, size.height),
                                    )
                                    drawRect(
                                        color = Champagne400.copy(alpha = 0.14f),
                                        topLeft = Offset(rightBufX, 0f),
                                        size = Size(size.width - rightBufX, size.height),
                                    )
                                }

                                // Strict sleep core zone
                                val coreBg = when (night?.outcome) {
                                    "passed" -> Mint400.copy(alpha = 0.22f)
                                    "failed" -> Moon500.copy(alpha = 0.14f)
                                    "unverified" -> Amber400.copy(alpha = 0.14f)
                                    else -> Moon500.copy(alpha = 0.08f)
                                }
                                drawRect(
                                    color = coreBg,
                                    topLeft = Offset(leftBufW, 0f),
                                    size = Size(coreW, size.height),
                                )

                                // Actual phone-use blocks from activeSpans (no early-wake bug!)
                                if (night != null) {
                                    val winStart = parseIsoEpoch(night.bedtimeTargetStart)
                                    val winEnd = parseIsoEpoch(night.bedtimeTargetEnd)
                                    if (winStart != null && winEnd != null && winEnd > winStart) {
                                        val totalMs = (winEnd - winStart).toFloat()
                                        val coreStartMs = winStart + effectiveEdgeMin * 60_000L
                                        val coreEndMs = winEnd - effectiveEdgeMin * 60_000L

                                        night.activeSpans.forEach { span ->
                                            val sMs = parseIsoEpoch(span.startedAt) ?: return@forEach
                                            val eMs = parseIsoEpoch(span.endedAt) ?: return@forEach
                                            val clampedS = sMs.coerceIn(winStart, winEnd)
                                            val clampedE = eMs.coerceIn(winStart, winEnd)
                                            if (clampedE <= clampedS) return@forEach

                                            // Split visually if a span crosses buffer/core boundary
                                            val pts = listOf(clampedS, coreStartMs, coreEndMs, clampedE)
                                                .filter { it in clampedS..clampedE }
                                                .distinct()
                                                .sorted()
                                            for (idx in 0 until pts.size - 1) {
                                                val segS = pts[idx]
                                                val segE = pts[idx + 1]
                                                if (segE <= segS) continue
                                                val mid = (segS + segE) / 2L
                                                val inCore = mid in coreStartMs until coreEndMs
                                                val leftPx = ((segS - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                                val rightPx = ((segE - winStart) / totalMs).coerceIn(0f, 1f) * size.width
                                                val blockW = (rightPx - leftPx).coerceAtLeast(3.dp.toPx())
                                                drawRoundRect(
                                                    color = if (inCore) Coral400.copy(alpha = 0.92f) else Champagne400.copy(alpha = 0.85f),
                                                    topLeft = Offset(leftPx, 2.dp.toPx()),
                                                    size = Size(blockW, size.height - 4.dp.toPx()),
                                                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Dashed buffer/core boundary dividers
                                if (effectiveEdgeMin > 0) {
                                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                                    drawLine(
                                        color = Champagne400.copy(alpha = 0.70f),
                                        start = Offset(leftBufW, 0f),
                                        end = Offset(leftBufW, size.height),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = dash,
                                    )
                                    drawLine(
                                        color = Champagne400.copy(alpha = 0.70f),
                                        start = Offset(rightBufX, 0f),
                                        end = Offset(rightBufX, size.height),
                                        strokeWidth = 1.dp.toPx(),
                                        pathEffect = dash,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimelineLegendItem(color = Mint400.copy(alpha = 0.45f), label = "Clean Core")
                if (effectiveEdgeMin > 0) {
                    TimelineLegendItem(color = Champagne400.copy(alpha = 0.85f), label = "Buffer Use")
                }
                TimelineLegendItem(color = Coral400, label = "Core Use")
            }
        }
    }
}

@Composable
private fun TimelineLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(
            text = label,
            color = Slate400,
            fontSize = 10.sp,
        )
    }
}

private fun parseHmToMinutes(hm: String, fallback: Int): Int {
    val parts = hm.split(":")
    if (parts.size < 2) return fallback
    val h = parts[0].toIntOrNull() ?: return fallback
    val m = parts[1].toIntOrNull() ?: return fallback
    return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
}

private fun formatMinutesOfDay(totalMinutes: Int): String {
    val norm = ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
    return "%02d:%02d".format(norm / 60, norm % 60)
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
