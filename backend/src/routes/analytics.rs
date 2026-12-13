use crate::auth::AuthUser;
use crate::error::AppError;
use crate::finalizer::finalize_night_for_user;
use crate::models::{
    AnalyticsSummaryResponse, CulpritAppDto, HeatmapDayDto, NightDetailResponse, NightNudgeDto,
    NightSessionDto, NightlySummaryDto,
};
use crate::schedule::{latest_completed_night_date, BedtimeSchedule};
use crate::state::AppState;
use axum::extract::{Path, Query, State};
use axum::Json;
use chrono::{DateTime, Duration, NaiveDate, Utc};
use serde::Deserialize;

#[derive(Debug, Deserialize)]
pub struct SummaryQuery {
    pub days: Option<i64>,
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

/// `GET /v1/analytics/summary?days=30` (spec §7.1 & §8.1):
/// Triggers lazy finalization for last completed night if not yet summarized,
/// then returns streak counters, 90-day heatmap, `days`-day trend series, and top culprit apps.
pub async fn get_analytics_summary(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Query(query): Query<SummaryQuery>,
) -> Result<Json<AnalyticsSummaryResponse>, AppError> {
    let days = query.days.unwrap_or(30).clamp(7, 90);
    let now = Utc::now();
    let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
    let latest_completed = latest_completed_night_date(now, &sched);

    // Lazy finalization on read (spec §8.1)
    let finalized = finalize_night_for_user(&state, &user, latest_completed, false, true).await?;

    // Refresh cached streaks if lazy finalization just updated them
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

    let nights: Vec<NightlySummaryDto> = all_90d
        .into_iter()
        .filter(|r| r.night_date >= range_since)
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
        })
        .collect();

    let culprits = sqlx::query_as::<_, CulpritRow>(
        "SELECT app_label,
                COALESCE(SUM(duration_sec), 0)::BIGINT AS total_duration_sec,
                COUNT(*)::BIGINT AS session_count
         FROM usage_sessions
         WHERE user_id = $1 AND night_date >= $2 AND during_bedtime = TRUE
         GROUP BY app_label
         ORDER BY total_duration_sec DESC
         LIMIT 10",
    )
    .bind(user.id)
    .bind(range_since)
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

    Ok(Json(AnalyticsSummaryResponse {
        current_streak,
        longest_streak,
        bedtime_start: user.bedtime_start.format("%H:%M").to_string(),
        bedtime_end: user.bedtime_end.format("%H:%M").to_string(),
        grace_minutes: user.grace_minutes,
        timezone: user.timezone,
        days,
        heatmap,
        nights,
        top_culprit_apps,
    }))
}

/// `GET /v1/analytics/night/{night_date}` (spec §7.1):
/// Returns detailed single-night timeline, top apps, and nudges received on `night_date`.
pub async fn get_night_detail(
    State(state): State<AppState>,
    AuthUser(user): AuthUser,
    Path(night_date_str): Path<String>,
) -> Result<Json<NightDetailResponse>, AppError> {
    let night_date = NaiveDate::parse_from_str(night_date_str.trim(), "%Y-%m-%d")
        .map_err(|_| AppError::BadRequest("invalid night_date, expected YYYY-MM-DD".into()))?;

    // Lazily finalize if already completed
    let _ = finalize_night_for_user(&state, &user, night_date, false, true).await;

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
    });

    let sessions = sqlx::query_as::<_, SessionDetailRow>(
        "SELECT id, app_label, started_at, ended_at, duration_sec, during_bedtime, source
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2
         ORDER BY started_at ASC",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?
    .into_iter()
    .map(|s| NightSessionDto {
        id: s.id,
        app_label: s.app_label,
        started_at: s.started_at,
        ended_at: s.ended_at,
        duration_sec: s.duration_sec,
        during_bedtime: s.during_bedtime,
        source: s.source,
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
        "SELECT app_label,
                COALESCE(SUM(duration_sec), 0)::BIGINT AS total_duration_sec,
                COUNT(*)::BIGINT AS session_count
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2 AND during_bedtime = TRUE
         GROUP BY app_label
         ORDER BY total_duration_sec DESC
         LIMIT 10",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?
    .into_iter()
    .map(|c| CulpritAppDto {
        app_label: c.app_label,
        total_duration_sec: c.total_duration_sec,
        session_count: c.session_count,
    })
    .collect();

    Ok(Json(NightDetailResponse {
        night_date: night_date.format("%Y-%m-%d").to_string(),
        summary,
        sessions,
        nudges,
        top_apps,
    }))
}
