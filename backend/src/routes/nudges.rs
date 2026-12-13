use crate::auth::AuthUser;
use crate::error::AppError;
use crate::fcm::FcmMessageTarget;
use crate::models::{SendNudgeRequest, SendNudgeResponse};
use crate::presence::TTL_NUDGE_COOLDOWN_SEC;
use crate::qstash::{FcmDispatchJob, FcmRecipientJob};
use crate::routes::jobs::dispatch_or_enqueue_fcm;
use crate::schedule::{night_date_for, BedtimeSchedule};
use crate::state::AppState;
use axum::extract::State;
use axum::Json;
use chrono::{NaiveTime, Utc};
use std::collections::HashMap;
use uuid::Uuid;

#[derive(sqlx::FromRow)]
struct ReceiverRow {
    id: Uuid,
    username: String,
    fcm_token: Option<String>,
    timezone: String,
    bedtime_start: NaiveTime,
    bedtime_end: NaiveTime,
}

/// One-tap high-priority social nudge to a mutually accepted friend (spec §2.3, §7.1, §7.3).
pub async fn send_nudge(
    State(state): State<AppState>,
    AuthUser(sender): AuthUser,
    Json(payload): Json<SendNudgeRequest>,
) -> Result<Json<SendNudgeResponse>, AppError> {
    if payload.receiver_id == sender.id {
        return Err(AppError::BadRequest("cannot nudge yourself".into()));
    }

    // Verify mutual accepted friendship
    let is_friend: Option<Uuid> = sqlx::query_scalar(
        "SELECT id FROM friendships
         WHERE LEAST(requester_id, addressee_id) = LEAST($1, $2)
           AND GREATEST(requester_id, addressee_id) = GREATEST($1, $2)
           AND status = 'accepted'",
    )
    .bind(sender.id)
    .bind(payload.receiver_id)
    .fetch_optional(&state.db)
    .await?;

    if is_friend.is_none() {
        return Err(AppError::Forbidden(
            "nudges are strictly limited to mutually accepted friends".into(),
        ));
    }

    // Enforce 3-minute per-(sender, receiver) Redis cooldown
    let acquired = state
        .presence
        .try_acquire_nudge_cooldown(sender.id, payload.receiver_id)
        .await?;
    if !acquired {
        return Err(AppError::TooManyRequests(
            "You nudged this friend recently — wait a couple minutes before nudging again.".into(),
        ));
    }

    let receiver = sqlx::query_as::<_, ReceiverRow>(
        "SELECT id, username, fcm_token, timezone, bedtime_start, bedtime_end
         FROM users WHERE id = $1",
    )
    .bind(payload.receiver_id)
    .fetch_optional(&state.db)
    .await?
    .ok_or_else(|| AppError::NotFound("friend not found".into()))?;

    let now = Utc::now();
    let recv_sched = BedtimeSchedule::parse(
        receiver.bedtime_start,
        receiver.bedtime_end,
        &receiver.timezone,
    );
    let night_date = night_date_for(now, &recv_sched);

    let custom_msg = payload
        .message
        .as_deref()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(|s| s.chars().take(140).collect::<String>());

    let body_text = match (&custom_msg, payload.app_context.as_deref().filter(|s| !s.is_empty())) {
        (Some(msg), _) => format!("{msg} — nudged by @{}", sender.username),
        (None, Some(app)) => format!("Get off {app} and go to sleep — nudged by @{}", sender.username),
        (None, None) => format!("Go to sleep — nudged by @{}", sender.username),
    };

    let nudge_id: i64 = sqlx::query_scalar(
        "INSERT INTO nudges (sender_id, receiver_id, night_date, app_context, message)
         VALUES ($1, $2, $3, $4, $5)
         RETURNING id",
    )
    .bind(sender.id)
    .bind(receiver.id)
    .bind(night_date)
    .bind(&payload.app_context)
    .bind(&body_text)
    .fetch_one(&state.db)
    .await?;

    let mut queued = false;
    if let Some(fcm_token) = receiver.fcm_token.filter(|t| !t.trim().is_empty()) {
        let mut data = HashMap::new();
        data.insert("type".into(), "social_nudge".into());
        data.insert("nudge_id".into(), nudge_id.to_string());
        data.insert("sender_id".into(), sender.id.to_string());
        data.insert("sender_username".into(), sender.username.clone());
        data.insert("receiver_username".into(), receiver.username.clone());
        if let Some(app) = &payload.app_context {
            data.insert("app_context".into(), app.clone());
        }

        let job = FcmDispatchJob {
            kind: "social_nudge".into(),
            targets: vec![FcmRecipientJob {
                receiver_user_id: receiver.id,
                message: FcmMessageTarget {
                    fcm_token,
                    high_priority: true, // Always HIGH priority for direct nudges (spec §7.3)
                    collapse_key: None,
                    channel_id: "bedtime_nudge_channel".into(),
                    title: format!("🌙 Nudge from @{}", sender.username),
                    body: body_text,
                    data,
                },
            }],
        };
        queued = dispatch_or_enqueue_fcm(&state, job, None).await;
    }

    Ok(Json(SendNudgeResponse {
        nudge_id,
        queued,
        cooldown_sec: TTL_NUDGE_COOLDOWN_SEC,
    }))
}
