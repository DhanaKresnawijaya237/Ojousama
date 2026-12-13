use crate::auth::{AuthUser, AuthenticatedFirebase};
use crate::error::AppError;
use crate::models::{
    AuthSessionRequest, AuthSessionResponse, UpdateSettingsRequest, UserProfileDto, UserRow,
    UserSearchItem,
};
use crate::schedule::{is_in_bedtime, BedtimeSchedule};
use crate::state::AppState;
use axum::extract::{Query, State};
use axum::Json;
use chrono::{NaiveTime, Utc};
use chrono_tz::Tz;
use serde::Deserialize;
use uuid::Uuid;

fn validate_username(raw: &str) -> Result<String, AppError> {
    let trimmed = raw.trim().to_lowercase();
    if trimmed.len() < 3 || trimmed.len() > 24 {
        return Err(AppError::BadRequest(
            "username must be 3–24 characters".into(),
        ));
    }
    if !trimmed
        .chars()
        .all(|c| c.is_ascii_lowercase() || c.is_ascii_digit() || c == '_')
    {
        return Err(AppError::BadRequest(
            "username may only contain lowercase letters, digits, and underscores".into(),
        ));
    }
    Ok(trimmed)
}

fn parse_time(raw: &str) -> Result<NaiveTime, AppError> {
    NaiveTime::parse_from_str(raw.trim(), "%H:%M")
        .or_else(|_| NaiveTime::parse_from_str(raw.trim(), "%H:%M:%S"))
        .map_err(|_| AppError::BadRequest(format!("invalid time '{raw}', expected HH:MM")))
}

fn validate_timezone(raw: &str) -> Result<String, AppError> {
    let trimmed = raw.trim();
    trimmed
        .parse::<Tz>()
        .map_err(|_| AppError::BadRequest(format!("invalid IANA timezone '{trimmed}'")))?;
    Ok(trimmed.to_string())
}

pub async fn create_or_sync_session(
    State(state): State<AppState>,
    auth: AuthenticatedFirebase,
    Json(payload): Json<AuthSessionRequest>,
) -> Result<Json<AuthSessionResponse>, AppError> {
    let tz = match payload.timezone.as_deref() {
        Some(raw) if !raw.trim().is_empty() => Some(validate_timezone(raw)?),
        _ => None,
    };

    let requested_username = match payload.username.as_deref() {
        Some(raw) if !raw.trim().is_empty() => Some(validate_username(raw)?),
        _ => None,
    };

    let requested_start = match payload.bedtime_start.as_deref() {
        Some(raw) if !raw.trim().is_empty() => Some(parse_time(raw)?),
        _ => None,
    };
    let requested_end = match payload.bedtime_end.as_deref() {
        Some(raw) if !raw.trim().is_empty() => Some(parse_time(raw)?),
        _ => None,
    };
    let requested_grace = match payload.grace_minutes {
        Some(g) if (0..=60).contains(&g) => Some(g),
        Some(_) => {
            return Err(AppError::BadRequest(
                "grace_minutes must be between 0 and 60".into(),
            ))
        }
        None => None,
    };

    let existing = sqlx::query_as::<_, UserRow>(
        "SELECT id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                share_stats_with_friends, private_packages, created_at
         FROM users WHERE firebase_uid = $1",
    )
    .bind(&auth.firebase_uid)
    .fetch_optional(&state.db)
    .await?;

    let user = if let Some(existing_user) = existing {
        let new_username = requested_username.unwrap_or(existing_user.username.clone());
        let new_confirmed = existing_user.username_confirmed || payload.username.is_some();
        let new_fcm = payload.fcm_token.or(existing_user.fcm_token);
        let new_tz = tz.unwrap_or(existing_user.timezone);
        // Only apply schedule fields from /auth/session during initial onboarding (before confirmation)
        let (new_start, new_end, new_grace) = if !existing_user.username_confirmed {
            (
                requested_start.unwrap_or(existing_user.bedtime_start),
                requested_end.unwrap_or(existing_user.bedtime_end),
                requested_grace.unwrap_or(existing_user.grace_minutes),
            )
        } else {
            (
                existing_user.bedtime_start,
                existing_user.bedtime_end,
                existing_user.grace_minutes,
            )
        };

        sqlx::query_as::<_, UserRow>(
            "UPDATE users
             SET username = $1, username_confirmed = $2, fcm_token = $3, timezone = $4,
                 bedtime_start = $5, bedtime_end = $6, grace_minutes = $7
             WHERE id = $8
             RETURNING id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                       bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                       share_stats_with_friends, private_packages, created_at",
        )
        .bind(&new_username)
        .bind(new_confirmed)
        .bind(&new_fcm)
        .bind(&new_tz)
        .bind(new_start)
        .bind(new_end)
        .bind(new_grace)
        .bind(existing_user.id)
        .fetch_one(&state.db)
        .await
        .map_err(map_unique_username_err)?
    } else {
        let (initial_username, confirmed) = match requested_username {
            Some(u) => (u, true),
            None => {
                let short = Uuid::new_v4().simple().to_string();
                (format!("user_{}", &short[..8]), false)
            }
        };
        let initial_tz = tz.unwrap_or_else(|| "UTC".to_string());
        let initial_start = requested_start
            .unwrap_or_else(|| NaiveTime::from_hms_opt(23, 30, 0).expect("valid default time"));
        let initial_end = requested_end
            .unwrap_or_else(|| NaiveTime::from_hms_opt(7, 0, 0).expect("valid default time"));
        let initial_grace = requested_grace.unwrap_or(5);

        sqlx::query_as::<_, UserRow>(
            "INSERT INTO users (firebase_uid, username, username_confirmed, fcm_token, timezone, bedtime_start, bedtime_end, grace_minutes)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
             RETURNING id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                       bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                       share_stats_with_friends, private_packages, created_at",
        )
        .bind(&auth.firebase_uid)
        .bind(&initial_username)
        .bind(confirmed)
        .bind(&payload.fcm_token)
        .bind(&initial_tz)
        .bind(initial_start)
        .bind(initial_end)
        .bind(initial_grace)
        .fetch_one(&state.db)
        .await
        .map_err(map_unique_username_err)?
    };

    // Unbind this physical device's FCM token from any other account on the same phone
    if let Some(ref token) = user.fcm_token {
        if !token.trim().is_empty() {
            let _ = sqlx::query(
                "UPDATE users SET fcm_token = NULL WHERE fcm_token = $1 AND id <> $2",
            )
            .bind(token)
            .bind(user.id)
            .execute(&state.db)
            .await;
        }
    }

    Ok(Json(AuthSessionResponse {
        user: UserProfileDto::from(&user),
        server_now: Utc::now(),
    }))
}

pub async fn update_settings(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Json(payload): Json<UpdateSettingsRequest>,
) -> Result<Json<UserProfileDto>, AppError> {
    let new_username = match payload.username.as_deref() {
        Some(raw) if !raw.trim().is_empty() => validate_username(raw)?,
        _ => user.username.clone(),
    };
    let new_confirmed = user.username_confirmed || payload.username.is_some();

    let new_tz = match payload.timezone.as_deref() {
        Some(raw) => validate_timezone(raw)?,
        None => user.timezone.clone(),
    };

    let new_start = match payload.bedtime_start.as_deref() {
        Some(raw) => parse_time(raw)?,
        None => user.bedtime_start,
    };

    let new_end = match payload.bedtime_end.as_deref() {
        Some(raw) => parse_time(raw)?,
        None => user.bedtime_end,
    };

    let new_grace = match payload.grace_minutes {
        Some(g) if (0..=60).contains(&g) => g,
        Some(_) => {
            return Err(AppError::BadRequest(
                "grace_minutes must be between 0 and 60".into(),
            ))
        }
        None => user.grace_minutes,
    };

    let schedule_changed = new_start != user.bedtime_start
        || new_end != user.bedtime_end
        || new_grace != user.grace_minutes;
    if schedule_changed && user.username_confirmed {
        let current_schedule =
            BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
        if is_in_bedtime(Utc::now(), &current_schedule) {
            return Err(AppError::Conflict(format!(
                "Bedtime schedule is locked during active bedtime (unlocks at {})",
                user.bedtime_end.format("%H:%M")
            )));
        }
    }

    let new_fcm = match payload.fcm_token {
        Some(raw) if raw.trim().is_empty() => None, // explicit clear on sign-out
        Some(raw) => Some(raw),
        None => user.fcm_token,
    };
    let new_share_stats = payload
        .share_stats_with_friends
        .unwrap_or(user.share_stats_with_friends);
    let new_private_packages: Vec<String> = match payload.private_packages {
        Some(list) => {
            let mut clean: Vec<String> = list
                .into_iter()
                .map(|s| s.trim().to_string())
                .filter(|s| !s.is_empty() && s.len() <= 200)
                .take(500)
                .collect();
            clean.sort();
            clean.dedup();
            clean
        }
        None => user.private_packages,
    };

    let updated = sqlx::query_as::<_, UserRow>(
        "UPDATE users
         SET username = $1, username_confirmed = $2, timezone = $3,
             bedtime_start = $4, bedtime_end = $5, grace_minutes = $6, fcm_token = $7,
             share_stats_with_friends = $8, private_packages = $9
         WHERE id = $10
         RETURNING id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                   bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                   share_stats_with_friends, private_packages, created_at",
    )
    .bind(&new_username)
    .bind(new_confirmed)
    .bind(&new_tz)
    .bind(new_start)
    .bind(new_end)
    .bind(new_grace)
    .bind(&new_fcm)
    .bind(new_share_stats)
    .bind(&new_private_packages)
    .bind(user.id)
    .fetch_one(&state.db)
    .await
    .map_err(map_unique_username_err)?;

    if let Some(ref token) = updated.fcm_token {
        if !token.trim().is_empty() {
            let _ = sqlx::query(
                "UPDATE users SET fcm_token = NULL WHERE fcm_token = $1 AND id <> $2",
            )
            .bind(token)
            .bind(updated.id)
            .execute(&state.db)
            .await;
        }
    }

    Ok(Json(UserProfileDto::from(&updated)))
}

#[derive(Debug, Deserialize)]
pub struct SearchQuery {
    pub q: String,
}

#[derive(sqlx::FromRow)]
struct SearchRow {
    id: Uuid,
    username: String,
    friendship_status: Option<String>,
}

pub async fn search_users(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Query(query): Query<SearchQuery>,
) -> Result<Json<Vec<UserSearchItem>>, AppError> {
    let q = query.q.trim().to_lowercase();
    if q.len() < 2 {
        return Ok(Json(Vec::new()));
    }
    let pattern = format!("{q}%");

    let rows = sqlx::query_as::<_, SearchRow>(
        "SELECT u.id, u.username, f.status AS friendship_status
         FROM users u
         LEFT JOIN friendships f
           ON LEAST(f.requester_id, f.addressee_id) = LEAST($1, u.id)
          AND GREATEST(f.requester_id, f.addressee_id) = GREATEST($1, u.id)
         WHERE u.id <> $1
           AND u.username_confirmed = TRUE
           AND LOWER(u.username) LIKE $2
           AND (f.status IS NULL OR f.status <> 'blocked')
         ORDER BY LOWER(u.username) ASC
         LIMIT 20",
    )
    .bind(me.id)
    .bind(&pattern)
    .fetch_all(&state.db)
    .await?;

    Ok(Json(
        rows.into_iter()
            .map(|r| UserSearchItem {
                id: r.id,
                username: r.username,
                friendship_status: r.friendship_status,
            })
            .collect(),
    ))
}

fn map_unique_username_err(e: sqlx::Error) -> AppError {
    if let sqlx::Error::Database(db_err) = &e {
        if db_err.code().as_deref() == Some("23505") {
            return AppError::Conflict("username is already taken".into());
        }
    }
    AppError::Database(e)
}
