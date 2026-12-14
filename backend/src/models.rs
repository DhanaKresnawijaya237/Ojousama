use chrono::{DateTime, NaiveTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

#[derive(Debug, Clone, sqlx::FromRow)]
#[allow(dead_code)]
pub struct UserRow {
    pub id: Uuid,
    pub firebase_uid: String,
    pub username: String,
    pub username_confirmed: bool,
    pub fcm_token: Option<String>,
    pub timezone: String,
    pub bedtime_start: NaiveTime,
    pub bedtime_end: NaiveTime,
    pub grace_minutes: i32,
    pub current_streak: i32,
    pub longest_streak: i32,
    pub share_stats_with_friends: bool,
    pub private_packages: Vec<String>,
    pub created_at: DateTime<Utc>,
}

#[derive(Debug, Clone, Serialize)]
pub struct UserProfileDto {
    pub id: Uuid,
    pub username: String,
    pub username_confirmed: bool,
    pub timezone: String,
    pub bedtime_start: String, // HH:MM
    pub bedtime_end: String,   // HH:MM
    pub grace_minutes: i32,
    pub current_streak: i32,
    pub longest_streak: i32,
    pub share_stats_with_friends: bool,
    pub private_packages: Vec<String>,
}

impl From<&UserRow> for UserProfileDto {
    fn from(u: &UserRow) -> Self {
        Self {
            id: u.id,
            username: u.username.clone(),
            username_confirmed: u.username_confirmed,
            timezone: u.timezone.clone(),
            bedtime_start: u.bedtime_start.format("%H:%M").to_string(),
            bedtime_end: u.bedtime_end.format("%H:%M").to_string(),
            grace_minutes: u.grace_minutes,
            current_streak: u.current_streak,
            longest_streak: u.longest_streak,
            share_stats_with_friends: u.share_stats_with_friends,
            private_packages: u.private_packages.clone(),
        }
    }
}

pub const REDACTED_APP_LABEL: &str = "Private App";

pub fn mask_app_label(
    app_package: Option<&str>,
    app_label: Option<&str>,
    private_packages: &[String],
) -> Option<String> {
    if let Some(pkg) = app_package {
        if !pkg.is_empty() && private_packages.iter().any(|p| p == pkg) {
            return Some(REDACTED_APP_LABEL.to_string());
        }
    }
    app_label.map(|s| s.to_string())
}

#[derive(Debug, Deserialize)]
pub struct AuthSessionRequest {
    pub username: Option<String>,
    pub fcm_token: Option<String>,
    pub timezone: Option<String>,
    pub bedtime_start: Option<String>, // HH:MM or HH:MM:SS (onboarding only)
    pub bedtime_end: Option<String>,   // HH:MM or HH:MM:SS (onboarding only)
    pub grace_minutes: Option<i32>,    // onboarding only
}

#[derive(Debug, Serialize)]
pub struct AuthSessionResponse {
    pub user: UserProfileDto,
    pub server_now: DateTime<Utc>,
}

#[derive(Debug, Deserialize)]
pub struct UpdateSettingsRequest {
    pub username: Option<String>,
    pub timezone: Option<String>,
    pub bedtime_start: Option<String>, // HH:MM or HH:MM:SS
    pub bedtime_end: Option<String>,   // HH:MM or HH:MM:SS
    pub grace_minutes: Option<i32>,
    pub fcm_token: Option<String>,
    pub share_stats_with_friends: Option<bool>,
    pub private_packages: Option<Vec<String>>,
}

#[derive(Debug, Serialize)]
pub struct UserSearchItem {
    pub id: Uuid,
    pub username: String,
    pub friendship_status: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct FriendRequestPayload {
    pub username: String,
}

#[derive(Debug, Serialize)]
pub struct FriendshipItemDto {
    pub friendship_id: Uuid,
    pub user_id: Uuid,
    pub username: String,
    pub status: String,
    pub direction: String, // "incoming" | "outgoing" | "mutual"
    pub current_streak: i32,
}

#[derive(Debug, Serialize)]
pub struct FriendsListResponse {
    pub accepted: Vec<FriendshipItemDto>,
    pub incoming: Vec<FriendshipItemDto>,
    pub outgoing: Vec<FriendshipItemDto>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FriendLiveStateDto {
    pub user_id: Uuid,
    pub username: String,
    pub current_streak: i32,
    pub bedtime_start: String,
    pub bedtime_end: String,
    pub timezone: String,
    pub is_in_bedtime: bool,
    pub is_screen_on: bool,
    pub app_label: Option<String>,
    pub state_started_at: Option<DateTime<Utc>>,
    pub updated_at: Option<DateTime<Utc>>,
    pub stale_after: Option<DateTime<Utc>>,
    pub last_seen_at: Option<DateTime<Utc>>,
    pub tracking_health: String, // "ok" | "permission_revoked" | "degraded" | "offline"
    pub share_stats_with_friends: bool,
}

#[derive(Debug, Serialize)]
pub struct FriendsLiveResponse {
    pub server_now: DateTime<Utc>,
    pub friends: Vec<FriendLiveStateDto>,
}

#[derive(Debug, Deserialize)]
pub struct TelemetryStateRequest {
    pub installation_id: String,
    pub seq: i64,
    pub is_screen_on: bool,
    pub app_package: Option<String>,
    pub app_label: Option<String>,
    #[serde(default)]
    pub elapsed_ms: i64,
    #[serde(default = "default_health_ok")]
    pub tracking_health: String,
}

fn default_health_ok() -> String {
    "ok".to_string()
}

#[derive(Debug, Serialize)]
pub struct TelemetryStateResponse {
    pub accepted: bool,
    pub state_started_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
    pub stale_after: Option<DateTime<Utc>>,
}

#[derive(Debug, Deserialize)]
pub struct TelemetryHeartbeatRequest {
    pub is_screen_on: bool,
    #[serde(default = "default_health_ok")]
    pub tracking_health: String,
}

#[derive(Debug, Serialize)]
pub struct TelemetryHeartbeatResponse {
    pub ok: bool,
    pub server_now: DateTime<Utc>,
}

#[derive(Debug, Deserialize)]
pub struct TelemetrySessionInput {
    pub client_session_id: Uuid,
    #[serde(default = "default_source_live")]
    pub source: String,
    pub app_package: String,
    pub app_label: String,
    pub started_at: DateTime<Utc>,
    pub ended_at: DateTime<Utc>,
}

fn default_source_live() -> String {
    "live".to_string()
}

#[derive(Debug, Deserialize)]
pub struct TelemetrySessionsBatchRequest {
    pub sessions: Vec<TelemetrySessionInput>,
}

#[derive(Debug, Serialize)]
pub struct TelemetrySessionsBatchResponse {
    pub inserted_rows: usize,
    pub received_sessions: usize,
}

#[derive(Debug, Deserialize)]
pub struct SendNudgeRequest {
    pub receiver_id: Uuid,
    pub app_context: Option<String>,
    pub message: Option<String>,
}

#[derive(Debug, Serialize)]
pub struct SendNudgeResponse {
    pub nudge_id: i64,
    pub queued: bool,
    pub cooldown_sec: i64,
}

#[derive(Debug, Serialize)]
pub struct HeatmapDayDto {
    pub night_date: String,
    pub outcome: String,
    pub total_bedtime_usage_sec: i32,
    pub streak_after_night: i32,
}

#[derive(Debug, Serialize)]
pub struct ActiveSpanDto {
    pub started_at: DateTime<Utc>,
    pub ended_at: DateTime<Utc>,
}

#[derive(Debug, Serialize)]
pub struct NightlySummaryDto {
    pub night_date: String,
    pub bedtime_target_start: DateTime<Utc>,
    pub bedtime_target_end: DateTime<Utc>,
    pub total_bedtime_usage_sec: i32,
    pub unlock_count: i32,
    pub last_active_at: Option<DateTime<Utc>>,
    pub top_app_label: Option<String>,
    pub outcome: String,
    pub streak_after_night: i32,
    pub active_spans: Vec<ActiveSpanDto>,
}

#[derive(Debug, Serialize)]
pub struct ClearAnalyticsResponse {
    pub deleted_sessions: u64,
    pub deleted_summaries: u64,
    pub deleted_nudges: u64,
    pub current_streak: i32,
    pub longest_streak: i32,
}

#[derive(Debug, Serialize)]
pub struct CulpritAppDto {
    pub app_label: String,
    pub total_duration_sec: i64,
    pub session_count: i64,
}

#[derive(Debug, Serialize)]
pub struct TonightLiveDto {
    pub night_date: String,
    pub total_bedtime_usage_sec: i32,
    pub unlock_count: i32,
    pub top_app_label: Option<String>,
    pub grace_exceeded: bool,
}

#[derive(Debug, Serialize)]
pub struct AnalyticsSummaryResponse {
    pub current_streak: i32,
    pub longest_streak: i32,
    pub bedtime_start: String,
    pub bedtime_end: String,
    pub grace_minutes: i32,
    pub timezone: String,
    pub days: i64,
    pub heatmap: Vec<HeatmapDayDto>,
    pub nights: Vec<NightlySummaryDto>,
    pub top_culprit_apps: Vec<CulpritAppDto>,
    pub tonight: Option<TonightLiveDto>,
}

#[derive(Debug, Serialize)]
pub struct NightSessionDto {
    pub id: i64,
    pub app_label: String,
    pub started_at: DateTime<Utc>,
    pub ended_at: DateTime<Utc>,
    pub duration_sec: i32,
    pub during_bedtime: bool,
    pub source: String,
}

#[derive(Debug, Serialize)]
pub struct NightNudgeDto {
    pub id: i64,
    pub sender_username: String,
    pub app_context: Option<String>,
    pub message: Option<String>,
    pub created_at: DateTime<Utc>,
}

#[derive(Debug, Serialize)]
pub struct NightDetailResponse {
    pub night_date: String,
    pub summary: Option<NightlySummaryDto>,
    pub sessions: Vec<NightSessionDto>,
    pub nudges: Vec<NightNudgeDto>,
    pub top_apps: Vec<CulpritAppDto>,
}

/// Real-time server -> client WebSocket protocol (spec §7.2)
#[derive(Debug, Clone, Serialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum WsServerEvent {
    Handshake {
        server_now: DateTime<Utc>,
    },
    FriendStateUpdated {
        user_id: Uuid,
        is_screen_on: bool,
        app_label: Option<String>,
        state_started_at: DateTime<Utc>,
        updated_at: DateTime<Utc>,
        stale_after: Option<DateTime<Utc>>,
        tracking_health: String,
        is_in_bedtime: bool,
    },
    FriendOffline {
        user_id: Uuid,
        tracking_health: String,
        updated_at: DateTime<Utc>,
    },
}
