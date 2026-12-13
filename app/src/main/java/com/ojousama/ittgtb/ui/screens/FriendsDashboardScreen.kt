package com.ojousama.ittgtb.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojousama.ittgtb.auth.AuthProviderKind
import com.ojousama.ittgtb.network.FriendLiveStateDto
import com.ojousama.ittgtb.network.FriendsListResponse
import com.ojousama.ittgtb.network.UserProfileDto
import com.ojousama.ittgtb.network.WsConnectionState
import com.ojousama.ittgtb.tracking.BedtimeSchedule
import com.ojousama.ittgtb.tracking.LiveTrackerState
import com.ojousama.ittgtb.tracking.NightDateCalculator
import com.ojousama.ittgtb.tracking.PermissionSnapshot
import com.ojousama.ittgtb.ui.components.FriendInitialsAvatar
import com.ojousama.ittgtb.ui.components.NightCard
import com.ojousama.ittgtb.ui.components.NightCardVariant
import com.ojousama.ittgtb.ui.components.PulsingDot
import com.ojousama.ittgtb.ui.components.UserAvatar
import com.ojousama.ittgtb.ui.components.formatDuration
import com.ojousama.ittgtb.ui.theme.Amber300
import com.ojousama.ittgtb.ui.theme.Amber400
import com.ojousama.ittgtb.ui.theme.Champagne300
import com.ojousama.ittgtb.ui.theme.Champagne400
import com.ojousama.ittgtb.ui.theme.Coral300
import com.ojousama.ittgtb.ui.theme.Coral400
import com.ojousama.ittgtb.ui.theme.Coral500
import com.ojousama.ittgtb.ui.theme.Mint300
import com.ojousama.ittgtb.ui.theme.Mint400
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
import com.ojousama.ittgtb.ui.theme.Slate600
import kotlinx.coroutines.delay
import java.time.Instant

private val quickNudgePresets = listOf(
    "Go to sleep! 🌙",
    "Put the phone down 📵",
    "Protect your streak 🔥",
)

@Composable
fun FriendsDashboardScreen(
    myProfile: UserProfileDto?,
    providerKind: AuthProviderKind,
    localAvatarPath: String?,
    avatarVersion: Long,
    remotePhotoUrl: String?,
    liveFriends: List<FriendLiveStateDto>,
    friendsList: FriendsListResponse,
    wsState: WsConnectionState,
    clockOffsetMs: Long,
    isRefreshing: Boolean,
    trackerState: LiveTrackerState,
    schedule: BedtimeSchedule,
    permissions: PermissionSnapshot,
    privatePackages: Set<String>,
    unsyncedCount: Int,
    onRefresh: () -> Unit,
    onOpenAddFriend: () -> Unit,
    onOpenMonitorSheet: () -> Unit,
    onOpenSetupSheet: () -> Unit,
    onAcceptRequest: (friendshipId: String, username: String) -> Unit,
    onDeclineRequest: (friendshipId: String) -> Unit,
    onViewFriendStats: (userId: String, username: String) -> Unit,
    onRequestRemoveFriend: (friendshipId: String, username: String) -> Unit,
    onNudgeFriend: (userId: String, username: String, appContext: String?, customMessage: String?) -> Unit,
) {
    var localNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            localNowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val serverNowMs = localNowMs + clockOffsetMs
    val inBedtimeNow = NightDateCalculator.isInsideBedtime(Instant.ofEpochMilli(localNowMs), schedule)
    var setupBannerDismissed by remember { mutableStateOf(false) }
    var expandedNudgeFriendId by remember { mutableStateOf<String?>(null) }

    val sortedFriends = remember(liveFriends, serverNowMs) {
        liveFriends.sortedWith(
            compareBy<FriendLiveStateDto> { friendSortRank(it, serverNowMs) }
                .thenBy { it.username.lowercase() }
        )
    }
    val breachingCount = sortedFriends.count {
        effectiveFriendHealth(it, serverNowMs) == "ok" && it.isScreenOn && it.isInBedtime
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Hero Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    UserAvatar(
                        username = myProfile?.username,
                        providerKind = providerKind,
                        localAvatarPath = localAvatarPath,
                        avatarVersion = avatarVersion,
                        remotePhotoUrl = remotePhotoUrl,
                        size = 38.dp,
                        cornerRadius = 12.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = myProfile?.let { "@${it.username}" } ?: "Ojousama",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (providerKind == AuthProviderKind.GUEST) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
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
                            } else if (myProfile != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Champagne400.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "🔥 ${myProfile.currentStreak}d",
                                        color = Champagne300,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val (dotColor, wsLabel, shouldPulse) = when (wsState) {
                                WsConnectionState.LIVE -> Triple(Mint400, "Live", true)
                                WsConnectionState.CONNECTING -> Triple(Moon400, "Connecting…", true)
                                WsConnectionState.RECONNECTING -> Triple(Amber400, "Reconnecting…", true)
                                WsConnectionState.DISCONNECTED -> Triple(Slate500, "Offline", false)
                            }
                            PulsingDot(color = dotColor, size = 6.dp, pulsing = shouldPulse)
                            Text(
                                text = wsLabel,
                                color = dotColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text("·", color = Slate600, fontSize = 11.sp)
                            val schedLabel = myProfile?.let { "${it.bedtimeStart}–${it.bedtimeEnd}" }
                                ?: "${schedule.bedtimeStart}–${schedule.bedtimeEnd}"
                            Text(
                                text = schedLabel,
                                color = Slate400,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                // Right action buttons: Refresh & + Add
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val spinTransition = rememberInfiniteTransition(label = "refreshSpin")
                    val angle by spinTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
                        label = "angle",
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Obsidian850)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                            .clickable(enabled = !isRefreshing, onClick = onRefresh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = if (isRefreshing) Moon300 else Slate300,
                            modifier = Modifier
                                .size(17.dp)
                                .rotate(if (isRefreshing) angle else 0f),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Moon500.copy(alpha = 0.20f))
                            .border(1.dp, Moon400.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAddFriend)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "Add Friend",
                            tint = Moon300,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Add",
                            color = Moon300,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // 2. Compact Setup Incomplete Banner
        if (!permissions.allCoreGranted && !setupBannerDismissed) {
            item {
                val bannerShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(bannerShape)
                        .background(Amber400.copy(alpha = 0.10f))
                        .border(1.dp, Amber400.copy(alpha = 0.30f), bannerShape)
                        .clickable(onClick = onOpenSetupSheet)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Amber400.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Amber300,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Overnight survival incomplete",
                            color = Color(0xFFFDE68A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Grant missing permissions so Android won't kill tracking",
                            color = Color(0xFFFDE68A).copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = Amber300.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { setupBannerDismissed = true },
                    )
                }
            }
        }

        // 3. Compact Self Tracker Status Pill (Opens Local Monitor Sheet)
        item {
            val selfElapsedSec = ((localNowMs - trackerState.stateStartedAtMs).coerceAtLeast(0L)) / 1000L
            NightCard(
                cornerRadius = 16.dp,
                onClick = onOpenMonitorSheet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        PulsingDot(
                            color = if (trackerState.isServiceRunning) Mint400 else Slate500,
                            size = 8.dp,
                            pulsing = trackerState.isServiceRunning,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val selfAppDisplay = when {
                                    trackerState.currentAppPackage != null && trackerState.currentAppPackage in privatePackages -> "Private App"
                                    trackerState.currentAppLabel != null -> trackerState.currentAppLabel
                                    trackerState.isScreenUnlocked -> "Active"
                                    else -> "Locked"
                                }
                                val label = if (trackerState.isServiceRunning) {
                                    "YOU · $selfAppDisplay"
                                } else {
                                    "TRACKER PAUSED"
                                }
                                Text(
                                    text = label.uppercase(),
                                    color = if (trackerState.isServiceRunning) Slate200 else Slate400,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (inBedtimeNow) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Moon500.copy(alpha = 0.20f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = "BEDTIME",
                                            color = Moon300,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (trackerState.isServiceRunning) {
                                    "${formatDuration(selfElapsedSec)} · seq #${trackerState.lastSeq}"
                                } else {
                                    "Tap to resume local tracking"
                                },
                                color = Slate400,
                                fontFamily = FontFamily.Monospace,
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
                        if (unsyncedCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Moon500.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "$unsyncedCount sync",
                                    color = Moon300,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // 4. Incoming Friend Requests
        if (friendsList.incoming.isNotEmpty()) {
            item {
                NightCard(
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Moon300,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "FRIEND REQUESTS (${friendsList.incoming.size})",
                                color = Moon300,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                            )
                        }

                        friendsList.incoming.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    FriendInitialsAvatar(
                                        username = req.username,
                                        size = 34.dp,
                                        cornerRadius = 17.dp,
                                    )
                                    Column {
                                        Text(
                                            text = "@${req.username}",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "🔥 ${req.currentStreak}d streak",
                                            color = Slate400,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Moon500)
                                            .clickable { onAcceptRequest(req.friendshipId, req.username) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = "Accept",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Obsidian800)
                                            .clickable { onDeclineRequest(req.friendshipId) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Decline",
                                            tint = Slate400,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Section Header: LIVE CIRCLE
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sortedFriends.isNotEmpty()) "LIVE CIRCLE · ${sortedFriends.size}" else "LIVE CIRCLE",
                    color = Slate400,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                if (breachingCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PulsingDot(color = Coral400, size = 6.dp)
                        Text(
                            text = "$breachingCount past bedtime",
                            color = Coral400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // 6. Empty State OR Live Friend Cards
        if (sortedFriends.isEmpty()) {
            item {
                NightCard(
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Moon500.copy(alpha = 0.16f))
                                .border(1.dp, Moon400.copy(alpha = 0.26f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = Moon300,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = "Your night circle is quiet",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Add friends to see who's still scrolling past bedtime and send a gentle nudge.",
                            color = Slate400,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Moon500)
                                .clickable(onClick = onOpenAddFriend)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Add Your First Friend",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        } else {
            items(sortedFriends, key = { it.userId }) { friend ->
                val friendshipId = friendsList.accepted.firstOrNull { it.userId == friend.userId }?.friendshipId
                LiveFriendCard(
                    friend = friend,
                    serverNowMs = serverNowMs,
                    isQuickNudgeOpen = expandedNudgeFriendId == friend.userId,
                    onToggleQuickNudge = {
                        expandedNudgeFriendId = if (expandedNudgeFriendId == friend.userId) null else friend.userId
                    },
                    onNudge = { customMsg ->
                        expandedNudgeFriendId = null
                        onNudgeFriend(friend.userId, friend.username, friend.appLabel, customMsg)
                    },
                    onViewStats = { onViewFriendStats(friend.userId, friend.username) },
                    onRemove = friendshipId?.let { id ->
                        { onRequestRemoveFriend(id, friend.username) }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveFriendCard(
    friend: FriendLiveStateDto,
    serverNowMs: Long,
    isQuickNudgeOpen: Boolean,
    onToggleQuickNudge: () -> Unit,
    onNudge: (customMessage: String?) -> Unit,
    onViewStats: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    val health = effectiveFriendHealth(friend, serverNowMs)
    val isBreaching = health == "ok" && friend.isScreenOn && friend.isInBedtime
    val isDayActive = health == "ok" && friend.isScreenOn && !friend.isInBedtime
    val isSleeping = health == "ok" && !friend.isScreenOn
    val isDegraded = health == "degraded"
    val isOffline = health == "offline"
    val isRevoked = health == "permission_revoked"

    val variant = when {
        isBreaching -> NightCardVariant.BREACH
        isSleeping -> NightCardVariant.SLEEP
        isDegraded -> NightCardVariant.DEGRADED
        isRevoked -> NightCardVariant.REVOKED
        else -> NightCardVariant.GLASS
    }

    val stateStartMs = parseIsoMs(friend.stateStartedAt) ?: parseIsoMs(friend.lastSeenAt)
    val elapsedSec = stateStartMs?.let { ((serverNowMs - it).coerceAtLeast(0L)) / 1000L }
    val lastSeenSec = parseIsoMs(friend.lastSeenAt)?.let { ((serverNowMs - it).coerceAtLeast(0L)) / 1000L }

    var menuExpanded by remember { mutableStateOf(false) }
    var customDraft by remember(friend.userId) { mutableStateOf("") }

    NightCard(
        variant = variant,
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Row: Avatar + Username/Streak/Schedule + Status Badge + Overflow menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    FriendInitialsAvatar(
                        username = friend.username,
                        size = 44.dp,
                        cornerRadius = 15.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "@${friend.username}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "🔥${friend.currentStreak}d",
                                color = Champagne300.copy(alpha = 0.92f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${friend.bedtimeStart}–${friend.bedtimeEnd}",
                            color = Slate400,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        isBreaching -> StatusPill(
                            text = "PAST BEDTIME",
                            bg = Coral500.copy(alpha = 0.20f),
                            border = Coral400.copy(alpha = 0.42f),
                            textColor = Coral300,
                            bold = true,
                        )
                        isSleeping -> StatusPill(
                            text = "Resting",
                            bg = Mint400.copy(alpha = 0.15f),
                            border = null,
                            textColor = Mint400,
                        )
                        isDegraded -> StatusPill(
                            text = "Degraded",
                            bg = Amber400.copy(alpha = 0.15f),
                            border = null,
                            textColor = Amber300,
                        )
                        isRevoked -> StatusPill(
                            text = "Revoked",
                            bg = Coral500.copy(alpha = 0.15f),
                            border = null,
                            textColor = Coral300,
                        )
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = Slate400,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = Obsidian800,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BarChart,
                                            contentDescription = null,
                                            tint = Moon300,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "View Stats",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    onViewStats()
                                },
                            )
                            if (onRemove != null) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonRemove,
                                                contentDescription = null,
                                                tint = Coral400,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = "Remove Friend",
                                                color = Coral400,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRemove()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Row: Live Status + Nudge Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    when {
                        isBreaching -> {
                            PulsingDot(color = Coral400, size = 8.dp)
                            Text(
                                text = friend.appLabel ?: "Active",
                                color = Color(0xFFFECDD3),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (elapsedSec != null) {
                                Text("·", color = Coral400.copy(alpha = 0.6f), fontSize = 12.sp)
                                Text(
                                    text = formatDuration(elapsedSec),
                                    color = Coral400,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        isDayActive -> {
                            PulsingDot(color = Moon400, size = 8.dp, pulsing = false)
                            Text(
                                text = friend.appLabel ?: "Screen on",
                                color = Slate200,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (elapsedSec != null) {
                                Text("·", color = Slate600, fontSize = 12.sp)
                                Text(
                                    text = formatDuration(elapsedSec),
                                    color = Slate300,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        isSleeping -> {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = Mint400,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Screen off",
                                color = Mint300.copy(alpha = 0.90f),
                                fontSize = 12.sp,
                            )
                            if (elapsedSec != null) {
                                Text("·", color = Mint400.copy(alpha = 0.5f), fontSize = 12.sp)
                                Text(
                                    text = formatDuration(elapsedSec),
                                    color = Mint300.copy(alpha = 0.90f),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        isDegraded -> {
                            Icon(
                                imageVector = Icons.Rounded.BatteryAlert,
                                contentDescription = null,
                                tint = Amber300,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Tracking Degraded · Battery restricted",
                                color = Amber300,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        isOffline -> {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = Slate400,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (lastSeenSec != null) {
                                    "Tracking Offline · ${formatDuration(lastSeenSec)}"
                                } else {
                                    "Tracking Offline"
                                },
                                color = Slate400,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        isRevoked -> {
                            Icon(
                                imageVector = Icons.Rounded.GppBad,
                                contentDescription = null,
                                tint = Coral300,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Permission Revoked · Usage Access off",
                                color = Coral300,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (isBreaching || isDayActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (isQuickNudgeOpen) Moon500.copy(alpha = 0.26f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .clickable(onClick = onToggleQuickNudge),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Custom nudge message",
                                tint = if (isQuickNudgeOpen) Moon300 else Slate300,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        val nudgeShape = RoundedCornerShape(11.dp)
                        Row(
                            modifier = Modifier
                                .clip(nudgeShape)
                                .then(
                                    if (isBreaching) {
                                        Modifier.background(
                                            Brush.horizontalGradient(listOf(Coral500, Color(0xFFE11D48))),
                                            nudgeShape,
                                        )
                                    } else {
                                        Modifier
                                            .background(Obsidian800, nudgeShape)
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), nudgeShape)
                                    }
                                )
                                .clickable { onNudge(null) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (isBreaching) Color.White else Slate200,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Nudge",
                                color = if (isBreaching) Color.White else Slate200,
                                fontSize = 12.sp,
                                fontWeight = if (isBreaching) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Expandable Quick-Pick Nudge Chips & Custom Message Composer
            AnimatedVisibility(visible = isQuickNudgeOpen && (isBreaching || isDayActive)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickNudgePresets.forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Obsidian800)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                    .clickable { onNudge(preset) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = preset,
                                    color = Slate200,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Obsidian950.copy(alpha = 0.92f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (customDraft.isEmpty()) {
                                Text(
                                    text = "Write your own nudge to @${friend.username}…",
                                    color = Slate500,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = customDraft,
                                onValueChange = { customDraft = it.take(80) },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                                cursorBrush = SolidColor(Moon400),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (customDraft.isNotBlank()) Moon500 else Obsidian700)
                                .clickable(enabled = customDraft.isNotBlank()) {
                                    val msg = customDraft.trim()
                                    if (msg.isNotEmpty()) {
                                        customDraft = ""
                                        onNudge(msg)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Send custom nudge",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Send",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    bg: Color,
    border: Color?,
    textColor: Color,
    bold: Boolean = false,
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg, shape)
            .let { if (border != null) it.border(1.dp, border, shape) else it }
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            letterSpacing = if (bold) 0.4.sp else 0.sp,
        )
    }
}

fun effectiveFriendHealth(friend: FriendLiveStateDto, serverNowMs: Long): String {
    val staleAfterMs = parseIsoMs(friend.staleAfter)
    val isLocallyStale = friend.isScreenOn && staleAfterMs != null && serverNowMs > staleAfterMs
    return when {
        friend.trackingHealth == "permission_revoked" -> "permission_revoked"
        friend.trackingHealth == "degraded" -> "degraded"
        friend.trackingHealth == "offline" || isLocallyStale -> "offline"
        else -> "ok"
    }
}

private fun friendSortRank(friend: FriendLiveStateDto, serverNowMs: Long): Int {
    val h = effectiveFriendHealth(friend, serverNowMs)
    return when {
        h == "ok" && friend.isScreenOn && friend.isInBedtime -> 0
        h == "ok" && friend.isScreenOn && !friend.isInBedtime -> 1
        h == "ok" && !friend.isScreenOn -> 2
        h == "degraded" -> 3
        h == "offline" -> 4
        else -> 5
    }
}

private fun parseIsoMs(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return try {
        Instant.parse(iso).toEpochMilli()
    } catch (_: Exception) {
        null
    }
}
