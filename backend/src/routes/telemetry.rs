use crate::auth::AuthUser;
use crate::error::AppError;
use crate::models::{
    TelemetryHeartbeatRequest, TelemetryHeartbeatResponse, TelemetrySessionsBatchRequest,
    TelemetrySessionsBatchResponse, TelemetryStateRequest, TelemetryStateResponse, WsServerEvent,
};
use crate::presence::TTL_ACTIVE_SEC;
use crate::routes::friends::get_accepted_friend_ids;
use crate::schedule::{is_in_bedtime, night_date_for, split_for_storage, BedtimeSchedule};
use crate::state::AppState;
use axum::extract::State;
use axum::Json;
use chrono::{Duration, Utc};
use uuid::Uuid;

pub async fn ingest_state(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Json(payload): Json<TelemetryStateRequest>,
) -> Result<Json<TelemetryStateResponse>, AppError> {
    if payload.installation_id.trim().is_empty() {
        return Err(AppError::BadRequest("installation_id is required".into()));
    }

    let now = Utc::now();
    // Clamp elapsed_ms to [0, 24h] so skewed/corrupt values can't produce absurd timestamps
    let clamped_elapsed = payload.elapsed_ms.clamp(0, 86_400_000);
    let state_started_at = now - Duration::milliseconds(clamped_elapsed);
    let stale_after = if payload.is_screen_on {
        Some(now + Duration::seconds(TTL_ACTIVE_SEC))
    } else {
        None
    };

    let accepted = state
        .presence
        .update_live_state(
            user.id,
            payload.installation_id.trim(),
            payload.seq,
            payload.is_screen_on,
            payload.app_package.as_deref(),
            payload.app_label.as_deref(),
            state_started_at,
            &payload.tracking_health,
            now,
        )
        .await?;

    if accepted {
        let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
        let in_bedtime = is_in_bedtime(now, &sched);

        if in_bedtime && payload.tracking_health == "permission_revoked" {
            let nd = night_date_for(now, &sched).format("%Y-%m-%d").to_string();
            let _ = state.presence.mark_night_unverified(user.id, &nd).await;
        }

        // Fan out real-time update to accepted friends currently viewing the dashboard
        let friend_ids = get_accepted_friend_ids(&state.db, user.id).await?;
        if !friend_ids.is_empty() {
            let event = if payload.tracking_health == "permission_revoked"
                || payload.tracking_health == "degraded"
            {
                WsServerEvent::FriendOffline {
                    user_id: user.id,
                    tracking_health: payload.tracking_health.clone(),
                    updated_at: now,
                }
            } else {
                WsServerEvent::FriendStateUpdated {
                    user_id: user.id,
                    is_screen_on: payload.is_screen_on,
                    app_label: payload.app_label.clone(),
                    state_started_at,
                    updated_at: now,
                    stale_after,
                    tracking_health: payload.tracking_health.clone(),
                    is_in_bedtime: in_bedtime,
                }
            };
            state.event_bus.publish_to_users(&friend_ids, event);
        }
    }

    Ok(Json(TelemetryStateResponse {
        accepted,
        state_started_at,
        updated_at: now,
        stale_after,
    }))
}

pub async fn ingest_heartbeat(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Json(payload): Json<TelemetryHeartbeatRequest>,
) -> Result<Json<TelemetryHeartbeatResponse>, AppError> {
    let now = Utc::now();
    state
        .presence
        .record_heartbeat(user.id, payload.is_screen_on, &payload.tracking_health, now)
        .await?;

    let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
    if is_in_bedtime(now, &sched) && payload.tracking_health == "permission_revoked" {
        let nd = night_date_for(now, &sched).format("%Y-%m-%d").to_string();
        state.presence.mark_night_unverified(user.id, &nd).await?;
    }

    if payload.tracking_health == "permission_revoked" || payload.tracking_health == "degraded" {
        let friend_ids = get_accepted_friend_ids(&state.db, user.id).await?;
        if !friend_ids.is_empty() {
            state.event_bus.publish_to_users(
                &friend_ids,
                WsServerEvent::FriendOffline {
                    user_id: user.id,
                    tracking_health: payload.tracking_health,
                    updated_at: now,
                },
            );
        }
    }

    Ok(Json(TelemetryHeartbeatResponse {
        ok: true,
        server_now: now,
    }))
}

pub async fn ingest_sessions(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Json(payload): Json<TelemetrySessionsBatchRequest>,
) -> Result<Json<TelemetrySessionsBatchResponse>, AppError> {
    if payload.sessions.len() > 500 {
        return Err(AppError::BadRequest("batch limit is 500 sessions".into()));
    }

    let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
    let mut inserted_rows = 0usize;

    for session in &payload.sessions {
        if session.ended_at <= session.started_at {
            continue;
        }
        let source = if session.source == "backfill" {
            "backfill"
        } else {
            "live"
        };

        let segments = split_for_storage(session.started_at, session.ended_at, &sched);
        for (idx, seg) in segments.into_iter().enumerate() {
            // Preserve strict idempotency even when one session splits across bedtime_start
            let seg_client_id = if idx == 0 {
                session.client_session_id
            } else {
                let mut bytes = *session.client_session_id.as_bytes();
                bytes[15] = bytes[15].wrapping_add(idx as u8);
                Uuid::from_bytes(bytes)
            };

            let res = sqlx::query(
                "INSERT INTO usage_sessions
                 (user_id, night_date, client_session_id, source, app_package, app_label, started_at, ended_at, duration_sec, during_bedtime)
                 VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10)
                 ON CONFLICT (user_id, night_date, client_session_id) DO NOTHING",
            )
            .bind(user.id)
            .bind(seg.night_date)
            .bind(seg_client_id)
            .bind(source)
            .bind(&session.app_package)
            .bind(&session.app_label)
            .bind(seg.started_at)
            .bind(seg.ended_at)
            .bind(seg.duration_sec)
            .bind(seg.during_bedtime)
            .execute(&state.db)
            .await?;

            inserted_rows += res.rows_affected() as usize;
        }
    }

    Ok(Json(TelemetrySessionsBatchResponse {
        inserted_rows,
        received_sessions: payload.sessions.len(),
    }))
}
