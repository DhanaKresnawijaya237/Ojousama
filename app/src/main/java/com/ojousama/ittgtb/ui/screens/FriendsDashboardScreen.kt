package com.ojousama.ittgtb.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ojousama.ittgtb.network.FriendLiveStateDto
import com.ojousama.ittgtb.network.FriendsListResponse
import com.ojousama.ittgtb.network.UserProfileDto
import com.ojousama.ittgtb.network.UserSearchItem
import com.ojousama.ittgtb.network.WsConnectionState
import com.ojousama.ittgtb.ui.theme.AmberWarn
import com.ojousama.ittgtb.ui.theme.LavenderAccent
import com.ojousama.ittgtb.ui.theme.MidnightSurface
import com.ojousama.ittgtb.ui.theme.MintOk
import com.ojousama.ittgtb.ui.theme.RoseAlert
import com.ojousama.ittgtb.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.time.Instant

@Composable
fun FriendsDashboardScreen(
    myProfile: UserProfileDto?,
    liveFriends: List<FriendLiveStateDto>,
    friendsList: FriendsListResponse,
    searchResults: List<UserSearchItem>,
    wsState: WsConnectionState,
    clockOffsetMs: Long,
    isRefreshing: Boolean,
    statusBanner: String?,
    onRefresh: () -> Unit,
    onSearchUsers: (String) -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onNudgeFriend: (userId: String, username: String, appContext: String?) -> Unit,
) {
    var localNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            localNowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val serverNowMs = localNowMs + clockOffsetMs
    var showAddFriend by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header status strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = myProfile?.let { "@${it.username}" } ?: "Friends Live",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val (dotColor, label) = when (wsState) {
                            WsConnectionState.LIVE -> MintOk to "Live WebSocket connected"
                            WsConnectionState.CONNECTING -> LavenderAccent to "Connecting..."
                            WsConnectionState.RECONNECTING -> AmberWarn to "Reconnecting..."
                            WsConnectionState.DISCONNECTED -> TextSecondary to "Offline"
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = dotColor,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRefresh, enabled = !isRefreshing) {
                        Text(if (isRefreshing) "..." else "Refresh")
                    }
                    Button(onClick = { showAddFriend = !showAddFriend }) {
                        Text(if (showAddFriend) "Done" else "+ Friend")
                    }
                }
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LavenderAccent.copy(alpha = 0.16f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // Add Friend search box
        if (showAddFriend) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Add a friend by @username",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }
                                    onSearchUsers(searchQuery)
                                },
                                placeholder = { Text("username") },
                                prefix = { Text("@") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (searchQuery.length >= 3) {
                                        onSendFriendRequest(searchQuery)
                                        searchQuery = ""
                                    }
                                },
                                enabled = searchQuery.length >= 3,
                            ) {
                                Text("Add")
                            }
                        }

                        searchResults.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("@${item.username}", style = MaterialTheme.typography.bodyMedium)
                                when (item.friendshipStatus) {
                                    "accepted" -> Text("Friends", color = MintOk, style = MaterialTheme.typography.labelMedium)
                                    "pending" -> Text("Pending", color = AmberWarn, style = MaterialTheme.typography.labelMedium)
                                    else -> TextButton(onClick = { onSendFriendRequest(item.username) }) {
                                        Text("Send Request")
                                    }
                                }
                            }
                        }

                        if (friendsList.outgoing.isNotEmpty()) {
                            Text(
                                text = "Outgoing requests",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            friendsList.outgoing.forEach { req ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("@${req.username}", style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { onDeclineRequest(req.friendshipId) }) {
                                        Text("Cancel", color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Incoming friend requests
        if (friendsList.incoming.isNotEmpty()) {
            item {
                Text(
                    text = "Incoming Friend Requests (${friendsList.incoming.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = LavenderAccent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(friendsList.incoming, key = { it.friendshipId }) { req ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "@${req.username}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onDeclineRequest(req.friendshipId) }) {
                                Text("Decline")
                            }
                            Button(onClick = { onAcceptRequest(req.friendshipId) }) {
                                Text("Accept")
                            }
                        }
                    }
                }
            }
        }

        // Live Friends List
        if (liveFriends.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No friends added yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Tap '+ Friend' above and invite a trusted friend by their @username to see each other's live bedtime presence.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            val sortedFriends = liveFriends.sortedWith(
                compareByDescending<FriendLiveStateDto> { it.isInBedtime && it.isScreenOn }
                    .thenByDescending { it.isScreenOn }
                    .thenBy { it.username.lowercase() }
            )
            items(sortedFriends, key = { it.userId }) { friend ->
                val friendshipId = friendsList.accepted.firstOrNull { it.userId == friend.userId }?.friendshipId
                LiveFriendCard(
                    friend = friend,
                    serverNowMs = serverNowMs,
                    onNudge = { onNudgeFriend(friend.userId, friend.username, friend.appLabel) },
                    onRemove = friendshipId?.let { id -> { onRemoveFriend(id) } },
                )
            }
        }
    }
}

@Composable
private fun LiveFriendCard(
    friend: FriendLiveStateDto,
    serverNowMs: Long,
    onNudge: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    val staleAfterMs = parseIsoMs(friend.staleAfter)
    val isLocallyStale = friend.isScreenOn && staleAfterMs != null && serverNowMs > staleAfterMs

    val effectiveHealth = when {
        friend.trackingHealth == "permission_revoked" -> "permission_revoked"
        friend.trackingHealth == "degraded" -> "degraded"
        friend.trackingHealth == "offline" || isLocallyStale -> "offline"
        else -> "ok"
    }

    val isBreaching = effectiveHealth == "ok" && friend.isScreenOn && friend.isInBedtime

    val stateStartedMs = parseIsoMs(friend.stateStartedAt) ?: parseIsoMs(friend.lastSeenAt)
    val elapsedSec = if (stateStartedMs != null) {
        ((serverNowMs - stateStartedMs).coerceAtLeast(0L)) / 1000L
    } else {
        null
    }

    val statusText = when (effectiveHealth) {
        "permission_revoked" -> "Permission Revoked"
        "degraded" -> "Tracking Degraded"
        "offline" -> "Tracking Offline"
        else -> {
            val durStr = elapsedSec?.let { " · ${formatDuration(it)}" } ?: ""
            if (friend.isScreenOn) {
                "${friend.appLabel ?: "Active"}$durStr"
            } else {
                "Screen off$durStr"
            }
        }
    }

    val accentColor = when {
        isBreaching -> RoseAlert
        effectiveHealth == "permission_revoked" -> RoseAlert
        effectiveHealth == "degraded" -> AmberWarn
        effectiveHealth == "offline" -> TextSecondary
        friend.isScreenOn -> LavenderAccent
        else -> MintOk
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        border = if (isBreaching) BorderStroke(1.5.dp, RoseAlert.copy(alpha = 0.7f)) else null,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "@${friend.username}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (isBreaching) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(RoseAlert.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "PAST BEDTIME",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseAlert,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    text = "🔥 ${friend.currentStreak}d",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarn,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.headlineSmall,
                color = if (effectiveHealth != "ok") accentColor else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bedtime ${friend.bedtimeStart} – ${friend.bedtimeEnd} (${friend.timezone})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (friend.isScreenOn || isBreaching) {
                        Button(
                            onClick = onNudge,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isBreaching) RoseAlert else LavenderAccent,
                                contentColor = Color(0xFF120B1E),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Nudge",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (onRemove != null) {
                        TextButton(onClick = onRemove) {
                            Text("Remove", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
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
