package com.ojousama.ittgtb.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserProfileDto(
    val id: String,
    val username: String,
    @SerialName("username_confirmed") val usernameConfirmed: Boolean,
    val timezone: String,
    @SerialName("bedtime_start") val bedtimeStart: String,
    @SerialName("bedtime_end") val bedtimeEnd: String,
    @SerialName("grace_minutes") val graceMinutes: Int,
    @SerialName("current_streak") val currentStreak: Int,
    @SerialName("longest_streak") val longestStreak: Int,
    @SerialName("share_stats_with_friends") val shareStatsWithFriends: Boolean = true,
    @SerialName("private_packages") val privatePackages: List<String> = emptyList(),
)

@Serializable
data class AuthSessionRequest(
    val username: String? = null,
    @SerialName("fcm_token") val fcmToken: String? = null,
    val timezone: String? = null,
    @SerialName("bedtime_start") val bedtimeStart: String? = null,
    @SerialName("bedtime_end") val bedtimeEnd: String? = null,
    @SerialName("grace_minutes") val graceMinutes: Int? = null,
)

@Serializable
data class AuthSessionResponse(
    val user: UserProfileDto,
    @SerialName("server_now") val serverNow: String,
)

@Serializable
data class UpdateSettingsRequest(
    val username: String? = null,
    val timezone: String? = null,
    @SerialName("bedtime_start") val bedtimeStart: String? = null,
    @SerialName("bedtime_end") val bedtimeEnd: String? = null,
    @SerialName("grace_minutes") val graceMinutes: Int? = null,
    @SerialName("fcm_token") val fcmToken: String? = null,
    @SerialName("share_stats_with_friends") val shareStatsWithFriends: Boolean? = null,
    @SerialName("private_packages") val privatePackages: List<String>? = null,
)

@Serializable
data class UserSearchItem(
    val id: String,
    val username: String,
    @SerialName("friendship_status") val friendshipStatus: String? = null,
)

@Serializable
data class FriendRequestPayload(
    val username: String,
)

@Serializable
data class FriendshipItemDto(
    @SerialName("friendship_id") val friendshipId: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    val status: String,
    val direction: String,
    @SerialName("current_streak") val currentStreak: Int,
)

@Serializable
data class FriendsListResponse(
    val accepted: List<FriendshipItemDto> = emptyList(),
    val incoming: List<FriendshipItemDto> = emptyList(),
    val outgoing: List<FriendshipItemDto> = emptyList(),
)

@Serializable
data class FriendLiveStateDto(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("current_streak") val currentStreak: Int,
    @SerialName("bedtime_start") val bedtimeStart: String,
    @SerialName("bedtime_end") val bedtimeEnd: String,
    val timezone: String,
    @SerialName("is_in_bedtime") val isInBedtime: Boolean,
    @SerialName("is_screen_on") val isScreenOn: Boolean,
    @SerialName("app_label") val appLabel: String? = null,
    @SerialName("state_started_at") val stateStartedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("stale_after") val staleAfter: String? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("tracking_health") val trackingHealth: String = "offline",
    @SerialName("share_stats_with_friends") val shareStatsWithFriends: Boolean = true,
)

@Serializable
data class FriendsLiveResponse(
    @SerialName("server_now") val serverNow: String,
    val friends: List<FriendLiveStateDto> = emptyList(),
)

@Serializable
data class TelemetryStateRequest(
    @SerialName("installation_id") val installationId: String,
    val seq: Long,
    @SerialName("is_screen_on") val isScreenOn: Boolean,
    @SerialName("app_package") val appPackage: String? = null,
    @SerialName("app_label") val appLabel: String? = null,
    @SerialName("elapsed_ms") val elapsedMs: Long = 0L,
    @SerialName("tracking_health") val trackingHealth: String = "ok",
)

@Serializable
data class TelemetryStateResponse(
    val accepted: Boolean,
    @SerialName("state_started_at") val stateStartedAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("stale_after") val staleAfter: String? = null,
)

@Serializable
data class TelemetryHeartbeatRequest(
    @SerialName("is_screen_on") val isScreenOn: Boolean,
    @SerialName("tracking_health") val trackingHealth: String = "ok",
)

@Serializable
data class TelemetrySessionInput(
    @SerialName("client_session_id") val clientSessionId: String,
    val source: String,
    @SerialName("app_package") val appPackage: String,
    @SerialName("app_label") val appLabel: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String,
)

@Serializable
data class TelemetrySessionsBatchRequest(
    val sessions: List<TelemetrySessionInput>,
)

@Serializable
data class TelemetrySessionsBatchResponse(
    @SerialName("inserted_rows") val insertedRows: Int,
    @SerialName("received_sessions") val receivedSessions: Int,
)

@Serializable
data class SendNudgeRequest(
    @SerialName("receiver_id") val receiverId: String,
    @SerialName("app_context") val appContext: String? = null,
    val message: String? = null,
)

@Serializable
data class SendNudgeResponse(
    @SerialName("nudge_id") val nudgeId: Long,
    val queued: Boolean,
    @SerialName("cooldown_sec") val cooldownSec: Long,
)

@Serializable
data class HeatmapDayDto(
    @SerialName("night_date") val nightDate: String,
    val outcome: String, // "passed" | "failed" | "unverified"
    @SerialName("total_bedtime_usage_sec") val totalBedtimeUsageSec: Int,
    @SerialName("streak_after_night") val streakAfterNight: Int,
)

@Serializable
data class ActiveSpanDto(
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String,
)

@Serializable
data class NightlySummaryDto(
    @SerialName("night_date") val nightDate: String,
    @SerialName("bedtime_target_start") val bedtimeTargetStart: String,
    @SerialName("bedtime_target_end") val bedtimeTargetEnd: String,
    @SerialName("total_bedtime_usage_sec") val totalBedtimeUsageSec: Int,
    @SerialName("unlock_count") val unlockCount: Int,
    @SerialName("last_active_at") val lastActiveAt: String? = null,
    @SerialName("top_app_label") val topAppLabel: String? = null,
    val outcome: String,
    @SerialName("streak_after_night") val streakAfterNight: Int,
    @SerialName("active_spans") val activeSpans: List<ActiveSpanDto> = emptyList(),
)

@Serializable
data class ClearAnalyticsResponse(
    @SerialName("deleted_sessions") val deletedSessions: Long = 0L,
    @SerialName("deleted_summaries") val deletedSummaries: Long = 0L,
    @SerialName("deleted_nudges") val deletedNudges: Long = 0L,
    @SerialName("current_streak") val currentStreak: Int = 0,
    @SerialName("longest_streak") val longestStreak: Int = 0,
)

@Serializable
data class CulpritAppDto(
    @SerialName("app_label") val appLabel: String,
    @SerialName("total_duration_sec") val totalDurationSec: Long,
    @SerialName("session_count") val sessionCount: Long,
)

@Serializable
data class TonightLiveDto(
    @SerialName("night_date") val nightDate: String,
    @SerialName("total_bedtime_usage_sec") val totalBedtimeUsageSec: Int,
    @SerialName("unlock_count") val unlockCount: Int,
    @SerialName("top_app_label") val topAppLabel: String? = null,
    @SerialName("grace_exceeded") val graceExceeded: Boolean = false,
)

@Serializable
data class AnalyticsSummaryResponse(
    @SerialName("current_streak") val currentStreak: Int,
    @SerialName("longest_streak") val longestStreak: Int,
    @SerialName("bedtime_start") val bedtimeStart: String,
    @SerialName("bedtime_end") val bedtimeEnd: String,
    @SerialName("grace_minutes") val graceMinutes: Int,
    val timezone: String,
    val days: Int,
    val heatmap: List<HeatmapDayDto> = emptyList(),
    val nights: List<NightlySummaryDto> = emptyList(),
    @SerialName("top_culprit_apps") val topCulpritApps: List<CulpritAppDto> = emptyList(),
    val tonight: TonightLiveDto? = null,
)

@Serializable
data class NightSessionDto(
    val id: Long,
    @SerialName("app_label") val appLabel: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("ended_at") val endedAt: String,
    @SerialName("duration_sec") val durationSec: Int,
    @SerialName("during_bedtime") val duringBedtime: Boolean,
    val source: String,
)

@Serializable
data class NightNudgeDto(
    val id: Long,
    @SerialName("sender_username") val senderUsername: String,
    @SerialName("app_context") val appContext: String? = null,
    val message: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class NightDetailResponse(
    @SerialName("night_date") val nightDate: String,
    val summary: NightlySummaryDto? = null,
    val sessions: List<NightSessionDto> = emptyList(),
    val nudges: List<NightNudgeDto> = emptyList(),
    @SerialName("top_apps") val topApps: List<CulpritAppDto> = emptyList(),
)

@Serializable
data class WsIncomingMessage(
    val type: String,
    @SerialName("server_now") val serverNow: String? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("is_screen_on") val isScreenOn: Boolean? = null,
    @SerialName("app_label") val appLabel: String? = null,
    @SerialName("state_started_at") val stateStartedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("stale_after") val staleAfter: String? = null,
    @SerialName("tracking_health") val trackingHealth: String? = null,
    @SerialName("is_in_bedtime") val isInBedtime: Boolean? = null,
)

@Serializable
data class ApiErrorResponse(
    val error: String? = null,
)
