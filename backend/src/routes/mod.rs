pub mod analytics;
pub mod auth_users;
pub mod friends;
pub mod jobs;
pub mod nudges;
pub mod telemetry;
pub mod ws;

use crate::state::AppState;
use axum::routing::{delete, get, patch, post};
use axum::{Json, Router};
use serde_json::{json, Value};

pub fn build_router(state: AppState) -> Router {
    Router::new()
        .route("/healthz", get(healthz))
        // Auth & User Settings
        .route("/v1/auth/session", post(auth_users::create_or_sync_session))
        .route("/v1/users/me/settings", patch(auth_users::update_settings))
        .route("/v1/users/search", get(auth_users::search_users))
        // Friendships & Live Presence
        .route("/v1/friends", get(friends::list_friends))
        .route("/v1/friends/request", post(friends::send_friend_request))
        .route("/v1/friends/{id}/accept", post(friends::accept_friend_request))
        .route("/v1/friends/{id}/decline", post(friends::decline_friend_request))
        .route("/v1/friends/{id}", delete(friends::remove_friend))
        .route("/v1/friends/{id}/block", post(friends::block_user))
        .route("/v1/friends/live", get(friends::get_friends_live))
        // Telemetry Ingestion
        .route("/v1/telemetry/state", post(telemetry::ingest_state))
        .route("/v1/telemetry/heartbeat", post(telemetry::ingest_heartbeat))
        .route("/v1/telemetry/sessions", post(telemetry::ingest_sessions))
        // Social Nudges
        .route("/v1/nudges", post(nudges::send_nudge))
        // Streaks & Historical Analytics
        .route("/v1/analytics/summary", get(analytics::get_analytics_summary))
        .route("/v1/analytics/nights", delete(analytics::clear_analytics_range))
        .route("/v1/analytics/night/{night_date}", get(analytics::get_night_detail))
        .route(
            "/v1/friends/{user_id}/analytics/summary",
            get(analytics::get_friend_analytics_summary),
        )
        .route(
            "/v1/friends/{user_id}/analytics/night/{night_date}",
            get(analytics::get_friend_night_detail),
        )
        // Internal QStash Worker & Cron Endpoints
        .route("/internal/jobs/fcm", post(jobs::handle_fcm_job))
        .route("/internal/cron/finalize-nights", post(jobs::handle_finalize_nights_cron))
        .route("/internal/cron/maintain-partitions", post(jobs::handle_maintain_partitions_cron))
        // Foreground WebSocket
        .route("/v1/ws", get(ws::ws_handler))
        .with_state(state)
}

async fn healthz() -> Json<Value> {
    Json(json!({ "status": "ok", "service": "ojousama-backend" }))
}
