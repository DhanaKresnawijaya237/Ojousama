use crate::auth::AuthUser;
use crate::error::AppError;
use crate::finalizer::{
    count_unlock_bursts, finalize_night_for_user, merge_spans, merge_spans_duration_sec,
    recompute_user_streaks,
};
use crate::models::{
    mask_app_label, ActiveSpanDto, AnalyticsSummaryResponse, ClearAnalyticsResponse, CulpritAppDto,
    HeatmapDayDto, NightDetailResponse, NightNudgeDto, NightSessionDto, NightlySummaryDto,
    TonightLiveDto, UserRow,
};
use crate::schedule::{
    clip_span, is_in_bedtime, latest_completed_night_date, night_date_for, strict_core_bounds,
    window_for_night, BedtimeSchedule, CORE_TOLERANCE_SEC,
};
use crate::state::AppState;
use axum::extract::{Path, Query, State};
use axum::Json;
use chrono::{DateTime, Duration, NaiveDate, Utc};
use serde::Deserialize;
use std::collections::HashMap;
use uuid::Uuid;

#[derive(Debug, Deserialize)]
pub struct SummaryQuery {
    pub days: Option<i64>,
}

#[derive(Debug, Deserialize)]
pub struct ClearRangeQuery {
    pub from: String,
    pub to: String,
}

#[derive(sqlx::FromRow)]
struct NightSpanRow {
    night_date: NaiveDate,
    started_at: DateTime<Utc>,
    ended_at: DateTime<Utc>,
}

#[derive(sqlx::FromRow)]
struct SummaryRow {
    night_date: NaiveDate,
    bedtime_target_start: DateTime<Utc>,
    bedtime_target_end: DateTime<Utc>,
    total_bedtime_usage_sec: i32,
    unlock_count: i32,
    last_active_at: Option<DateTime<Utc>>,
    top_app_label: Option<String>,
    outcome: String,
    streak_after_night: i32,
}

#[derive(sqlx::FromRow)]
struct CulpritRow {
    app_label: String,
    total_duration_sec: i64,
    session_count: i64,
}

#[derive(sqlx::FromRow)]
struct SessionDetailRow {
    id: i64,
    app_package: String,
    app_label: String,
    started_at: DateTime<Utc>,
    ended_at: DateTime<Utc>,
    duration_sec: i32,
    during_bedtime: bool,
    source: String,
}

#[derive(sqlx::FromRow)]
struct NudgeDetailRow {
    id: i64,
    sender_username: String,
    app_context: Option<String>,
    message: Option<String>,
    created_at: DateTime<Utc>,
}

/// Verifies mutual accepted friendship and that the friend has `share_stats_with_friends = TRUE`.
async fn load_authorized_friend(
    state: &AppState,
    viewer_id: Uuid,
    friend_user_id: Uuid,
) -> Result<UserRow, AppError> {
    let is_friend: Option<Uuid> = sqlx::query_scalar(
        "SELECT id FROM friendships
         WHERE LEAST(requester_id, addressee_id) = LEAST($1, $2)
           AND GREATEST(requester_id, addressee_id) = GREATEST($1, $2)
           AND status = 'accepted'",
    )
    .bind(viewer_id)
    .bind(friend_user_id)
    .fetch_optional(&state.db)
    .await?;

    if is_friend.is_none() {
        return Err(AppError::Forbidden(
            "stats are only visible to mutually accepted friends".into(),
        ));
    }

    let target = sqlx::query_as::<_, UserRow>(
        "SELECT id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                share_stats_with_friends, private_packages, created_at
         FROM users WHERE id = $1",
    )
    .bind(friend_user_id)
    .fetch_optional(&state.db)
    .await?
    .ok_or_else(|| AppError::NotFound("friend not found".into()))?;

    if !target.share_stats_with_friends {
        return Err(AppError::Forbidden(
            format!("@{} has turned off stats sharing.", target.username),
        ));
    }

    Ok(target)
}

/// `GET /v1/analytics/summary?days=30` (spec §7.1 & §8.1):
pub async fn get_analytics_summary(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Query(query): Query<SummaryQuery>,
) -> Result<Json<AnalyticsSummaryResponse>, AppError> {
    let days = query.days.unwrap_or(30).clamp(7, 90);
    let resp = build_analytics_summary(&state, &user, days, true).await?;
    Ok(Json(resp))
}

/// `GET /v1/friends/{user_id}/analytics/summary?days=30`:
pub async fn get_friend_analytics_summary(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path(friend_user_id): Path<Uuid>,
    Query(query): Query<SummaryQuery>,
) -> Result<Json<AnalyticsSummaryResponse>, AppError> {
    let days = query.days.unwrap_or(30).clamp(7, 90);
    if friend_user_id == me.id {
        let resp = build_analytics_summary(&state, &me, days, true).await?;
        return Ok(Json(resp));
    }
    let friend = load_authorized_friend(&state, me.id, friend_user_id).await?;
    let resp = build_analytics_summary(&state, &friend, days, false).await?;
    Ok(Json(resp))
}

/// `DELETE /v1/analytics/nights?from=YYYY-MM-DD&to=YYYY-MM-DD`:
/// Clears the authenticated user's usage sessions, nightly summaries, and received nudges
/// for the specified inclusive night_date range and recomputes streaks.
pub async fn clear_analytics_range(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Query(query): Query<ClearRangeQuery>,
) -> Result<Json<ClearAnalyticsResponse>, AppError> {
    let from = NaiveDate::parse_from_str(query.from.trim(), "%Y-%m-%d")
        .map_err(|_| AppError::BadRequest("invalid 'from' date, expected YYYY-MM-DD".into()))?;
    let to = NaiveDate::parse_from_str(query.to.trim(), "%Y-%m-%d")
        .map_err(|_| AppError::BadRequest("invalid 'to' date, expected YYYY-MM-DD".into()))?;
    if from > to {
        return Err(AppError::BadRequest(
            "'from' date must be on or before 'to' date".into(),
        ));
    }

    let deleted_sessions = sqlx::query(
        "DELETE FROM usage_sessions
         WHERE user_id = $1 AND night_date >= $2 AND night_date <= $3",
    )
    .bind(user.id)
    .bind(from)
    .bind(to)
    .execute(&state.db)
    .await?
    .rows_affected();

    let deleted_summaries = sqlx::query(
        "DELETE FROM nightly_summaries
         WHERE user_id = $1 AND night_date >= $2 AND night_date <= $3",
    )
    .bind(user.id)
    .bind(from)
    .bind(to)
    .execute(&state.db)
    .await?
    .rows_affected();

    let deleted_nudges = sqlx::query(
        "DELETE FROM nudges
         WHERE receiver_id = $1 AND night_date >= $2 AND night_date <= $3",
    )
    .bind(user.id)
    .bind(from)
    .bind(to)
    .execute(&state.db)
    .await?
    .rows_affected();

    let (current_streak, longest_streak) = recompute_user_streaks(&state.db, user.id).await?;
    // Ensure longest_streak reflects remaining history after deletion
    sqlx::query("UPDATE users SET longest_streak = $1 WHERE id = $2")
        .bind(longest_streak)
        .bind(user.id)
        .execute(&state.db)
        .await?;

    Ok(Json(ClearAnalyticsResponse {
        deleted_sessions,
        deleted_summaries,
        deleted_nudges,
        current_streak,
        longest_streak,
    }))
}

/// `GET /v1/analytics/night/{night_date}` (spec §7.1):
pub async fn get_night_detail(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Path(night_date_str): Path<String>,
) -> Result<Json<NightDetailResponse>, AppError> {
    let resp = build_night_detail(&state, &user, &night_date_str, true).await?;
    Ok(Json(resp))
}

/// `GET /v1/friends/{user_id}/analytics/night/{night_date}`:
pub async fn get_friend_night_detail(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path((friend_user_id, night_date_str)): Path<(Uuid, String)>,
) -> Result<Json<NightDetailResponse>, AppError> {
    if friend_user_id == me.id {
        let resp = build_night_detail(&state, &me, &night_date_str, true).await?;
        return Ok(Json(resp));
    }
    let friend = load_authorized_friend(&state, me.id, friend_user_id).await?;
    let resp = build_night_detail(&state, &friend, &night_date_str, false).await?;
    Ok(Json(resp))
}

async fn build_analytics_summary(
    state: &AppState,
    user: &UserRow,
    days: i64,
    caller_is_self: bool,
) -> Result<AnalyticsSummaryResponse, AppError> {
    let now = Utc::now();
    let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
    let latest_completed = latest_completed_night_date(now, &sched);

    // Lazy finalization on read (pass caller_is_self so friends don't prematurely mark user unverified)
    let finalized =
        finalize_night_for_user(state, user, latest_completed, false, caller_is_self).await?;

    let (current_streak, longest_streak) = if finalized {
        sqlx::query_as::<_, (i32, i32)>(
            "SELECT current_streak, longest_streak FROM users WHERE id = $1",
        )
        .bind(user.id)
        .fetch_one(&state.db)
        .await?
    } else {
        (user.current_streak, user.longest_streak)
    };

    let today_local = now.with_timezone(&sched.tz).date_naive();
    let heatmap_since = today_local - Duration::days(90);
    let range_since = today_local - Duration::days(days);

    let all_90d = sqlx::query_as::<_, SummaryRow>(
        "SELECT night_date, bedtime_target_start, bedtime_target_end,
                total_bedtime_usage_sec, unlock_count, last_active_at,
                top_app_label, outcome, streak_after_night
         FROM nightly_summaries
         WHERE user_id = $1 AND night_date >= $2
         ORDER BY night_date ASC",
    )
    .bind(user.id)
    .bind(heatmap_since)
    .fetch_all(&state.db)
    .await?;

    let heatmap: Vec<HeatmapDayDto> = all_90d
        .iter()
        .map(|r| HeatmapDayDto {
            night_date: r.night_date.format("%Y-%m-%d").to_string(),
            outcome: r.outcome.clone(),
            total_bedtime_usage_sec: r.total_bedtime_usage_sec,
            streak_after_night: r.streak_after_night,
        })
        .collect();

    let raw_spans = sqlx::query_as::<_, NightSpanRow>(
        "SELECT night_date, started_at, ended_at
         FROM usage_sessions
         WHERE user_id = $1 AND night_date >= $2 AND during_bedtime = TRUE
         ORDER BY started_at ASC",
    )
    .bind(user.id)
    .bind(range_since)
    .fetch_all(&state.db)
    .await?;

    let mut spans_by_night: HashMap<NaiveDate, Vec<(DateTime<Utc>, DateTime<Utc>)>> = HashMap::new();
    for row in raw_spans {
        spans_by_night
            .entry(row.night_date)
            .or_default()
            .push((row.started_at, row.ended_at));
    }

    let nights: Vec<NightlySummaryDto> = all_90d
        .into_iter()
        .filter(|r| r.night_date >= range_since)
        .map(|r| {
            let active_spans = spans_by_night
                .remove(&r.night_date)
                .map(|raw| {
                    merge_spans(&raw)
                        .into_iter()
                        .map(|(started_at, ended_at)| ActiveSpanDto {
                            started_at,
                            ended_at,
                        })
                        .collect()
                })
                .unwrap_or_default();
            NightlySummaryDto {
                night_date: r.night_date.format("%Y-%m-%d").to_string(),
                bedtime_target_start: r.bedtime_target_start,
                bedtime_target_end: r.bedtime_target_end,
                total_bedtime_usage_sec: r.total_bedtime_usage_sec,
                unlock_count: r.unlock_count,
                last_active_at: r.last_active_at,
                top_app_label: r.top_app_label,
                outcome: r.outcome,
                streak_after_night: r.streak_after_night,
                active_spans,
            }
        })
        .collect();

    let culprits = sqlx::query_as::<_, CulpritRow>(
        "SELECT CASE WHEN app_package = ANY($3) THEN 'Private App' ELSE app_label END AS app_label,
                COALESCE(SUM(duration_sec), 0)::BIGINT AS total_duration_sec,
                COUNT(*)::BIGINT AS session_count
         FROM usage_sessions
         WHERE user_id = $1 AND night_date >= $2 AND during_bedtime = TRUE
         GROUP BY 1
         ORDER BY total_duration_sec DESC
         LIMIT 10",
    )
    .bind(user.id)
    .bind(range_since)
    .bind(&user.private_packages)
    .fetch_all(&state.db)
    .await?;

    let top_culprit_apps = culprits
        .into_iter()
        .map(|c| CulpritAppDto {
            app_label: c.app_label,
            total_duration_sec: c.total_duration_sec,
            session_count: c.session_count,
        })
        .collect();

    let tonight = if is_in_bedtime(now, &sched) {
        let tonight_date = night_date_for(now, &sched);
        let tonight_window = window_for_night(tonight_date, &sched);
        let (core_start, core_end) = strict_core_bounds(&tonight_window, user.grace_minutes);

        let live_sessions = sqlx::query_as::<_, SessionDetailRow>(
            "SELECT id, app_package, app_label, started_at, ended_at, duration_sec, during_bedtime, source
             FROM usage_sessions
             WHERE user_id = $1 AND night_date = $2 AND during_bedtime = TRUE
             ORDER BY started_at ASC",
        )
        .bind(user.id)
        .bind(tonight_date)
        .fetch_all(&state.db)
        .await?;

        let mut core_spans: Vec<(DateTime<Utc>, DateTime<Utc>)> = Vec::new();
        let mut app_totals: HashMap<String, i64> = HashMap::new();
        for s in &live_sessions {
            if let Some((cs, ce)) = clip_span(s.started_at, s.ended_at, core_start, core_end) {
                core_spans.push((cs, ce));
                let label = mask_app_label(
                    Some(s.app_package.as_str()),
                    Some(s.app_label.as_str()),
                    &user.private_packages,
                )
                .unwrap_or_else(|| s.app_label.clone());
                *app_totals.entry(label).or_insert(0) += (ce - cs).num_seconds().max(0);
            }
        }
        let total_bedtime_usage_sec = merge_spans_duration_sec(&core_spans);
        let unlock_count = count_unlock_bursts(&core_spans);
        let top_app_label = app_totals
            .into_iter()
            .max_by_key(|(_, dur)| *dur)
            .map(|(label, _)| label);

        Some(TonightLiveDto {
            night_date: tonight_date.format("%Y-%m-%d").to_string(),
            total_bedtime_usage_sec,
            unlock_count,
            top_app_label,
            grace_exceeded: total_bedtime_usage_sec > CORE_TOLERANCE_SEC,
        })
    } else {
        None
    };

    Ok(AnalyticsSummaryResponse {
        current_streak,
        longest_streak,
        bedtime_start: user.bedtime_start.format("%H:%M").to_string(),
        bedtime_end: user.bedtime_end.format("%H:%M").to_string(),
        grace_minutes: user.grace_minutes,
        timezone: user.timezone.clone(),
        days,
        heatmap,
        nights,
        top_culprit_apps,
        tonight,
    })
}

async fn build_night_detail(
    state: &AppState,
    user: &UserRow,
    night_date_str: &str,
    _caller_is_self: bool,
) -> Result<NightDetailResponse, AppError> {
    let night_date = NaiveDate::parse_from_str(night_date_str.trim(), "%Y-%m-%d")
        .map_err(|_| AppError::BadRequest("invalid night_date, expected YYYY-MM-DD".into()))?;

    // Pure read-only inspection: never fabricate a finalized summary or alter streaks when tapping an empty date.

    let summary = sqlx::query_as::<_, SummaryRow>(
        "SELECT night_date, bedtime_target_start, bedtime_target_end,
                total_bedtime_usage_sec, unlock_count, last_active_at,
                top_app_label, outcome, streak_after_night
         FROM nightly_summaries
         WHERE user_id = $1 AND night_date = $2",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_optional(&state.db)
    .await?
    .map(|r| NightlySummaryDto {
        night_date: r.night_date.format("%Y-%m-%d").to_string(),
        bedtime_target_start: r.bedtime_target_start,
        bedtime_target_end: r.bedtime_target_end,
        total_bedtime_usage_sec: r.total_bedtime_usage_sec,
        unlock_count: r.unlock_count,
        last_active_at: r.last_active_at,
        top_app_label: r.top_app_label,
        outcome: r.outcome,
        streak_after_night: r.streak_after_night,
        active_spans: Vec::new(),
    });

    let sessions = sqlx::query_as::<_, SessionDetailRow>(
        "SELECT id, app_package, app_label, started_at, ended_at, duration_sec, during_bedtime, source
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2
         ORDER BY started_at ASC",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?
    .into_iter()
    .map(|s| {
        let display_label = mask_app_label(
            Some(s.app_package.as_str()),
            Some(s.app_label.as_str()),
            &user.private_packages,
        )
        .unwrap_or(s.app_label);
        NightSessionDto {
            id: s.id,
            app_label: display_label,
            started_at: s.started_at,
            ended_at: s.ended_at,
            duration_sec: s.duration_sec,
            during_bedtime: s.during_bedtime,
            source: s.source,
        }
    })
    .collect();

    let nudges = sqlx::query_as::<_, NudgeDetailRow>(
        "SELECT n.id, u.username AS sender_username, n.app_context, n.message, n.created_at
         FROM nudges n
         JOIN users u ON u.id = n.sender_id
         WHERE n.receiver_id = $1 AND n.night_date = $2
         ORDER BY n.created_at ASC",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?
    .into_iter()
    .map(|n| NightNudgeDto {
        id: n.id,
        sender_username: n.sender_username,
        app_context: n.app_context,
        message: n.message,
        created_at: n.created_at,
    })
    .collect();

    let top_apps = sqlx::query_as::<_, CulpritRow>(
        "SELECT CASE WHEN app_package = ANY($3) THEN 'Private App' ELSE app_label END AS app_label,
                COALESCE(SUM(duration_sec), 0)::BIGINT AS total_duration_sec,
                COUNT(*)::BIGINT AS session_count
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2 AND during_bedtime = TRUE
         GROUP BY 1
         ORDER BY total_duration_sec DESC
         LIMIT 10",
    )
    .bind(user.id)
    .bind(night_date)
    .bind(&user.private_packages)
    .fetch_all(&state.db)
    .await?
    .into_iter()
    .map(|c| CulpritAppDto {
        app_label: c.app_label,
        total_duration_sec: c.total_duration_sec,
        session_count: c.session_count,
    })
    .collect();

    Ok(NightDetailResponse {
        night_date: night_date.format("%Y-%m-%d").to_string(),
        summary,
        sessions,
        nudges,
        top_apps,
    })
}
