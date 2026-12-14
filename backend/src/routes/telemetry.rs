use crate::auth::AuthUser;
use crate::error::AppError;
use crate::fcm::FcmMessageTarget;
use crate::finalizer::{finalize_night_for_user, merge_spans_duration_sec};
use crate::models::{
    mask_app_label, TelemetryHeartbeatRequest, TelemetryHeartbeatResponse,
    TelemetrySessionsBatchRequest, TelemetrySessionsBatchResponse, TelemetryStateRequest,
    TelemetryStateResponse, UserRow, WsServerEvent,
};
use crate::presence::TTL_ACTIVE_SEC;
use crate::qstash::{FcmDispatchJob, FcmRecipientJob};
use crate::routes::friends::get_accepted_friend_ids;
use crate::routes::jobs::dispatch_or_enqueue_fcm;
use crate::schedule::{
    clip_span, is_in_bedtime, night_date_for, split_for_storage, strict_core_bounds,
    window_for_night, BedtimeSchedule, CORE_TOLERANCE_SEC,
};
use crate::state::AppState;
use axum::extract::State;
use axum::Json;
use chrono::{DateTime, Duration, NaiveDate, NaiveTime, Timelike, Utc};
use std::collections::{BTreeSet, HashMap};
use uuid::Uuid;

#[derive(sqlx::FromRow)]
struct FriendAlertTargetRow {
    id: Uuid,
    fcm_token: Option<String>,
    timezone: String,
    bedtime_start: NaiveTime,
    bedtime_end: NaiveTime,
}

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

        // Mask app_label for friends/alerts using user's reversible private_packages list
        let public_app_label = mask_app_label(
            payload.app_package.as_deref(),
            payload.app_label.as_deref(),
            &user.private_packages,
        );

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
                    app_label: public_app_label.clone(),
                    state_started_at,
                    updated_at: now,
                    stale_after,
                    tracking_health: payload.tracking_health.clone(),
                    is_in_bedtime: in_bedtime,
                }
            };
            state.event_bus.publish_to_users(&friend_ids, event);
        }

        // Evaluate automatic bedtime breach alert (grace threshold + 30-min cooldown, spec §2.3 & §7.3)
        if in_bedtime && payload.is_screen_on && payload.tracking_health == "ok" {
            let app_label = public_app_label.as_deref().unwrap_or("their phone");
            let elapsed_sec = (clamped_elapsed / 1000) as i64;
            let _ = maybe_dispatch_breach_alert(&state, &user, &sched, now, app_label, elapsed_sec)
                .await;
        } else if in_bedtime && !payload.is_screen_on && payload.tracking_health == "ok" {
            // Silent data-only widget refresh when a breaching friend locks their phone to sleep
            let _ = maybe_dispatch_silent_widget_sync(&state, &user).await;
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
    } else if is_in_bedtime(now, &sched) && payload.is_screen_on && payload.tracking_health == "ok" {
        // Also evaluate breach alert on 15-minute active heartbeat in case user stayed in a single app past grace
        let _ = maybe_dispatch_breach_alert(&state, &user, &sched, now, "their phone", 60).await;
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
    let mut touched_nights: BTreeSet<NaiveDate> = BTreeSet::new();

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

            if res.rows_affected() > 0 {
                inserted_rows += res.rows_affected() as usize;
                touched_nights.insert(seg.night_date);
            }
        }
    }

    // Retroactive Airplane Mode / late backfill recompute (spec §5.5 & §8.2)
    for night_date in touched_nights {
        let _ = finalize_night_for_user(&state, &user, night_date, true, true).await;
    }

    Ok(Json(TelemetrySessionsBatchResponse {
        inserted_rows,
        received_sessions: payload.sessions.len(),
    }))
}

/// Evaluates whether a bedtime breach alert should be broadcast to friends:
/// - Skips immediately if 30-minute `alert_cd:{user_id}` cooldown is active in Redis.
/// - Checks cumulative bedtime usage for `night_date` (recorded sessions + current live `elapsed_sec`)
///   against `max(grace_minutes * 60, 60)` (spec §2.3).
/// - Acquires `alert_cd:{user_id}` atomically via `SET ... EX 1800 NX`.
/// - Sets awake-aware FCM priority (`HIGH` if friend is outside their own bedtime, `NORMAL` otherwise)
///   and `collapse_key: "breach_{user_id}"` (spec §7.3), with 0–30s jitter on `:00`/`:30` boundaries (spec §8.3).
async fn maybe_dispatch_breach_alert(
    state: &AppState,
    user: &UserRow,
    sched: &BedtimeSchedule,
    now: DateTime<Utc>,
    app_label: &str,
    live_elapsed_sec: i64,
) -> Result<bool, AppError> {
    if state.presence.is_breach_on_cooldown(user.id).await? {
        return Ok(false);
    }

    let night_date = night_date_for(now, sched);
    let window = window_for_night(night_date, sched);
    let (core_start, core_end) = strict_core_bounds(&window, user.grace_minutes);

    // Only alert when active inside the strict sleep core [bedtime_start + grace, bedtime_end - grace]
    if now < core_start || now >= core_end {
        return Ok(false);
    }

    let recorded_rows: Vec<(DateTime<Utc>, DateTime<Utc>)> = sqlx::query_as(
        "SELECT started_at, ended_at
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2 AND during_bedtime = TRUE",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?;

    let mut core_spans: Vec<(DateTime<Utc>, DateTime<Utc>)> = recorded_rows
        .into_iter()
        .filter_map(|(s, e)| clip_span(s, e, core_start, core_end))
        .collect();

    if live_elapsed_sec > 0 {
        let live_start = now - Duration::seconds(live_elapsed_sec);
        if let Some(clipped_live) = clip_span(live_start, now, core_start, core_end) {
            core_spans.push(clipped_live);
        }
    }

    let core_usage_sec = merge_spans_duration_sec(&core_spans);
    if core_usage_sec < CORE_TOLERANCE_SEC {
        return Ok(false);
    }

    // Atomically acquire 30-minute cooldown so concurrent requests cannot double-broadcast
    if !state.presence.try_acquire_breach_cooldown(user.id).await? {
        return Ok(false);
    }

    let friends = sqlx::query_as::<_, FriendAlertTargetRow>(
        "SELECT u.id, u.fcm_token, u.timezone, u.bedtime_start, u.bedtime_end
         FROM friendships f
         JOIN users u ON u.id = CASE WHEN f.requester_id = $1 THEN f.addressee_id ELSE f.requester_id END
         WHERE (f.requester_id = $1 OR f.addressee_id = $1)
           AND f.status = 'accepted'
           AND u.fcm_token IS NOT NULL
           AND u.fcm_token <> ''",
    )
    .bind(user.id)
    .fetch_all(&state.db)
    .await?;

    if friends.is_empty() {
        return Ok(false);
    }

    let local_time_str = now
        .with_timezone(&sched.tz)
        .format("%-I:%M %p")
        .to_string();
    let title = format!("🌙 @{} is up past bedtime", user.username);
    let body = format!("@{} is on {} at {}", user.username, app_label, local_time_str);
    let collapse_key = format!("breach_{}", user.id);

    let targets: Vec<FcmRecipientJob> = friends
        .into_iter()
        .filter_map(|f| {
            let token = f.fcm_token?;
            let friend_sched = BedtimeSchedule::parse(f.bedtime_start, f.bedtime_end, &f.timezone);
            // Awake-aware priority: HIGH if friend is outside their own bedtime window (spec §7.3)
            let friend_is_awake = !is_in_bedtime(now, &friend_sched);

            let mut data = HashMap::new();
            data.insert("type".into(), "bedtime_breach".into());
            data.insert("breacher_user_id".into(), user.id.to_string());
            data.insert("breacher_username".into(), user.username.clone());
            data.insert("app_label".into(), app_label.to_string());
            data.insert("night_date".into(), night_date.format("%Y-%m-%d").to_string());
            data.insert("local_time".into(), local_time_str.clone());

            Some(FcmRecipientJob {
                receiver_user_id: f.id,
                message: FcmMessageTarget {
                    fcm_token: token,
                    high_priority: friend_is_awake,
                    collapse_key: Some(collapse_key.clone()),
                    channel_id: "bedtime_breach_channel".into(),
                    title: title.clone(),
                    body: body.clone(),
                    data,
                },
            })
        })
        .collect();

    if targets.is_empty() {
        return Ok(false);
    }

    // Boundary smoothing jitter (0–30s) near :00 and :30 clock boundaries (spec §8.3)
    let delay_sec = if now.minute() % 30 == 0 {
        Some((user.id.as_bytes()[0] as u32) % 31)
    } else {
        None
    };

    let job = FcmDispatchJob {
        kind: "bedtime_breach".into(),
        targets,
    };
    dispatch_or_enqueue_fcm(state, job, delay_sec).await;
    Ok(true)
}

/// Sends a silent data-only FCM ping (`type = "widget_sync"`, NORMAL priority, no notification)
/// to accepted friends when a user who recently triggered a bedtime breach locks their phone,
/// so home screen widgets flip back to "All Asleep" automatically.
async fn maybe_dispatch_silent_widget_sync(
    state: &AppState,
    user: &UserRow,
) -> Result<bool, AppError> {
    if !state.presence.is_breach_on_cooldown(user.id).await? {
        return Ok(false);
    }

    let friends = sqlx::query_as::<_, FriendAlertTargetRow>(
        "SELECT u.id, u.fcm_token, u.timezone, u.bedtime_start, u.bedtime_end
         FROM friendships f
         JOIN users u ON u.id = CASE WHEN f.requester_id = $1 THEN f.addressee_id ELSE f.requester_id END
         WHERE (f.requester_id = $1 OR f.addressee_id = $1)
           AND f.status = 'accepted'
           AND u.fcm_token IS NOT NULL
           AND u.fcm_token <> ''",
    )
    .bind(user.id)
    .fetch_all(&state.db)
    .await?;

    if friends.is_empty() {
        return Ok(false);
    }

    let collapse_key = format!("widget_sync_{}", user.id);
    let targets: Vec<FcmRecipientJob> = friends
        .into_iter()
        .filter_map(|f| {
            let token = f.fcm_token?;
            let mut data = HashMap::new();
            data.insert("type".into(), "widget_sync".into());
            data.insert("user_id".into(), user.id.to_string());

            Some(FcmRecipientJob {
                receiver_user_id: f.id,
                message: FcmMessageTarget {
                    fcm_token: token,
                    high_priority: false,
                    collapse_key: Some(collapse_key.clone()),
                    channel_id: String::new(),
                    title: String::new(),
                    body: String::new(),
                    data,
                },
            })
        })
        .collect();

    if targets.is_empty() {
        return Ok(false);
    }

    let job = FcmDispatchJob {
        kind: "widget_sync".into(),
        targets,
    };
    dispatch_or_enqueue_fcm(state, job, None).await;
    Ok(true)
}
