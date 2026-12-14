use crate::error::AppError;
use crate::models::UserRow;
use crate::schedule::{
    clip_span, latest_completed_night_date, strict_core_bounds, window_for_night, BedtimeSchedule,
    CORE_TOLERANCE_SEC,
};
use crate::state::AppState;
use chrono::{DateTime, Datelike, Duration, NaiveDate, Utc};
use sqlx::PgPool;
use std::collections::HashMap;
use uuid::Uuid;

#[derive(sqlx::FromRow)]
struct SessionSpanRow {
    app_label: String,
    started_at: DateTime<Utc>,
    ended_at: DateTime<Utc>,
    duration_sec: i32,
    source: String,
}

#[derive(sqlx::FromRow)]
struct NightOutcomeRow {
    id: i64,
    night_date: NaiveDate,
    outcome: String,
    streak_after_night: i32,
}

/// Merges overlapping `[started_at, ended_at]` spans into sorted disjoint spans.
pub fn merge_spans(spans: &[(DateTime<Utc>, DateTime<Utc>)]) -> Vec<(DateTime<Utc>, DateTime<Utc>)> {
    let mut valid: Vec<(DateTime<Utc>, DateTime<Utc>)> = spans
        .iter()
        .copied()
        .filter(|(s, e)| e > s)
        .collect();
    if valid.is_empty() {
        return Vec::new();
    }
    valid.sort_by_key(|(s, _)| *s);

    let mut merged = Vec::with_capacity(valid.len());
    let mut cur_s = valid[0].0;
    let mut cur_e = valid[0].1;

    for (s, e) in valid.into_iter().skip(1) {
        if s <= cur_e {
            if e > cur_e {
                cur_e = e;
            }
        } else {
            merged.push((cur_s, cur_e));
            cur_s = s;
            cur_e = e;
        }
    }
    merged.push((cur_s, cur_e));
    merged
}

/// Merges overlapping `[started_at, ended_at]` spans into their union duration in seconds
/// so live polling + morning `UsageStatsManager` backfill can never double-count bedtime usage (spec §5.5 & §8.2).
pub fn merge_spans_duration_sec(spans: &[(DateTime<Utc>, DateTime<Utc>)]) -> i32 {
    let total_ms: i64 = merge_spans(spans)
        .into_iter()
        .map(|(s, e)| (e - s).num_milliseconds())
        .sum();
    (total_ms / 1000).max(0) as i32
}

/// Counts distinct unlock bursts (sessions separated by > 15s gap count as a new unlock burst).
pub fn count_unlock_bursts(spans: &[(DateTime<Utc>, DateTime<Utc>)]) -> i32 {
    let mut valid: Vec<(DateTime<Utc>, DateTime<Utc>)> = spans
        .iter()
        .copied()
        .filter(|(s, e)| e > s)
        .collect();
    if valid.is_empty() {
        return 0;
    }
    valid.sort_by_key(|(s, _)| *s);

    let mut count = 1;
    let mut prev_end = valid[0].1;
    for (s, e) in valid.into_iter().skip(1) {
        if (s - prev_end).num_seconds() > 15 {
            count += 1;
        }
        if e > prev_end {
            prev_end = e;
        }
    }
    count
}

/// Finalizes or retroactively recomputes `(user.id, night_date)` into `nightly_summaries`
/// and recalculates `current_streak` & `longest_streak` forward.
///
/// - If `force_recompute == false` and a summary row already exists, returns `Ok(false)` (fast no-op).
/// - If `caller_is_verified_checkin == false` (background sweep) and the user hasn't checked in yet
///   while still inside the 6-hour morning grace window `[bedtime_end, bedtime_end + 6h)`, skips
///   for now so honest late sleepers aren't prematurely marked `unverified`.
pub async fn finalize_night_for_user(
    state: &AppState,
    user: &UserRow,
    night_date: NaiveDate,
    force_recompute: bool,
    caller_is_verified_checkin: bool,
) -> Result<bool, AppError> {
    let now = Utc::now();
    let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
    let window = window_for_night(night_date, &sched);

    if now < window.bedtime_end {
        return Ok(false);
    }

    // Never fabricate summaries for nights that ended before the user's account existed
    if window.bedtime_end <= user.created_at {
        return Ok(false);
    }

    if !force_recompute {
        let exists: Option<i64> = sqlx::query_scalar(
            "SELECT id FROM nightly_summaries WHERE user_id = $1 AND night_date = $2",
        )
        .bind(user.id)
        .bind(night_date)
        .fetch_optional(&state.db)
        .await?;
        if exists.is_some() {
            return Ok(false);
        }
    }

    let night_key = night_date.format("%Y-%m-%d").to_string();
    let redis_unverified = state
        .presence
        .is_night_unverified(user.id, &night_key)
        .await
        .unwrap_or(false);
    let last_seen = state
        .presence
        .get_last_seen(user.id)
        .await
        .unwrap_or(None);

    let sessions = sqlx::query_as::<_, SessionSpanRow>(
        "SELECT app_label, started_at, ended_at, duration_sec, source
         FROM usage_sessions
         WHERE user_id = $1 AND night_date = $2 AND during_bedtime = TRUE
         ORDER BY started_at ASC",
    )
    .bind(user.id)
    .bind(night_date)
    .fetch_all(&state.db)
    .await?;

    let has_backfill = sessions.iter().any(|s| s.source == "backfill");
    let checked_in_after_end = caller_is_verified_checkin
        || has_backfill
        || last_seen.map(|ts| ts >= window.bedtime_end).unwrap_or(false);
    let six_hour_deadline = window.bedtime_end + Duration::hours(6);

    // During background sweep, wait until check-in or the 6-hour deadline before marking unverified
    if !redis_unverified && !checked_in_after_end && now < six_hour_deadline {
        return Ok(false);
    }

    let (core_start, core_end) = strict_core_bounds(&window, user.grace_minutes);

    // Clip bedtime usage to the strict sleep core [bedtime_start + grace, bedtime_end - grace]
    let mut core_spans: Vec<(DateTime<Utc>, DateTime<Utc>)> = Vec::new();
    let mut core_app_totals: HashMap<&str, i64> = HashMap::new();
    for s in &sessions {
        if let Some((cs, ce)) = clip_span(s.started_at, s.ended_at, core_start, core_end) {
            core_spans.push((cs, ce));
            *core_app_totals.entry(s.app_label.as_str()).or_insert(0) += (ce - cs).num_seconds().max(0);
        }
    }

    let total_bedtime_usage_sec = merge_spans_duration_sec(&core_spans);
    let unlock_count = count_unlock_bursts(&core_spans);
    let last_active_at = sessions.iter().map(|s| s.ended_at).max();

    // Rank culprit apps by strict-core duration (fall back to full bedtime sessions if core is clean)
    let top_app_label = if !core_app_totals.is_empty() {
        core_app_totals
            .into_iter()
            .max_by_key(|(_, dur)| *dur)
            .map(|(label, _)| label.to_string())
    } else {
        let mut app_totals: HashMap<&str, i64> = HashMap::new();
        for s in &sessions {
            *app_totals.entry(s.app_label.as_str()).or_insert(0) += i64::from(s.duration_sec);
        }
        app_totals
            .into_iter()
            .max_by_key(|(_, dur)| *dur)
            .map(|(label, _)| label.to_string())
    };

    let outcome = if redis_unverified || (!checked_in_after_end && now >= six_hour_deadline) {
        "unverified"
    } else if total_bedtime_usage_sec <= CORE_TOLERANCE_SEC {
        "passed"
    } else {
        "failed"
    };

    if force_recompute {
        sqlx::query(
            "INSERT INTO nightly_summaries
             (user_id, night_date, bedtime_target_start, bedtime_target_end,
              total_bedtime_usage_sec, unlock_count, last_active_at, top_app_label, outcome, streak_after_night)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 0)
             ON CONFLICT (user_id, night_date) DO UPDATE SET
              total_bedtime_usage_sec = EXCLUDED.total_bedtime_usage_sec,
              unlock_count = EXCLUDED.unlock_count,
              last_active_at = EXCLUDED.last_active_at,
              top_app_label = EXCLUDED.top_app_label,
              outcome = EXCLUDED.outcome",
        )
        .bind(user.id)
        .bind(night_date)
        .bind(window.bedtime_start)
        .bind(window.bedtime_end)
        .bind(total_bedtime_usage_sec)
        .bind(unlock_count)
        .bind(last_active_at)
        .bind(&top_app_label)
        .bind(outcome)
        .execute(&state.db)
        .await?;
    } else {
        sqlx::query(
            "INSERT INTO nightly_summaries
             (user_id, night_date, bedtime_target_start, bedtime_target_end,
              total_bedtime_usage_sec, unlock_count, last_active_at, top_app_label, outcome, streak_after_night)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 0)
             ON CONFLICT (user_id, night_date) DO NOTHING",
        )
        .bind(user.id)
        .bind(night_date)
        .bind(window.bedtime_start)
        .bind(window.bedtime_end)
        .bind(total_bedtime_usage_sec)
        .bind(unlock_count)
        .bind(last_active_at)
        .bind(&top_app_label)
        .bind(outcome)
        .execute(&state.db)
        .await?;
    }

    recompute_user_streaks(&state.db, user.id).await?;
    Ok(true)
}

/// Walks a user's `nightly_summaries` in chronological order, updates `streak_after_night`,
/// and updates `users.current_streak` and `users.longest_streak` idempotently.
pub async fn recompute_user_streaks(db: &PgPool, user_id: Uuid) -> Result<(i32, i32), AppError> {
    let rows = sqlx::query_as::<_, NightOutcomeRow>(
        "SELECT id, night_date, outcome, streak_after_night
         FROM nightly_summaries
         WHERE user_id = $1
         ORDER BY night_date ASC",
    )
    .bind(user_id)
    .fetch_all(db)
    .await?;

    let mut running = 0i32;
    let mut longest = 0i32;
    let mut prev_date: Option<NaiveDate> = None;

    for r in rows {
        if r.outcome == "passed" {
            let is_consecutive = prev_date
                .and_then(|d| d.succ_opt())
                .map(|next| next == r.night_date)
                .unwrap_or(false);
            running = if is_consecutive { running + 1 } else { 1 };
        } else {
            running = 0;
        }
        if running > longest {
            longest = running;
        }
        if r.streak_after_night != running {
            sqlx::query("UPDATE nightly_summaries SET streak_after_night = $1 WHERE id = $2")
                .bind(running)
                .bind(r.id)
                .execute(db)
                .await?;
        }
        prev_date = Some(r.night_date);
    }

    sqlx::query(
        "UPDATE users SET current_streak = $1, longest_streak = GREATEST(longest_streak, $2) WHERE id = $3",
    )
    .bind(running)
    .bind(longest)
    .bind(user_id)
    .execute(db)
    .await?;

    Ok((running, longest))
}

/// Jittered background sweep (spec §8.1): finalizes up to 100 eligible users whose latest
/// completed `bedtime_end` passed more than `10m + deterministic_jitter(0..600s)` ago.
pub async fn sweep_unfinalized_nights(state: &AppState) -> Result<usize, AppError> {
    let now = Utc::now();
    let users = sqlx::query_as::<_, UserRow>(
        "SELECT id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                share_stats_with_friends, private_packages, created_at
         FROM users
         ORDER BY created_at ASC
         LIMIT 500",
    )
    .fetch_all(&state.db)
    .await?;

    let mut finalized_count = 0usize;
    for user in users {
        if finalized_count >= 100 {
            break;
        }
        let sched = BedtimeSchedule::parse(user.bedtime_start, user.bedtime_end, &user.timezone);
        let night_date = latest_completed_night_date(now, &sched);
        let window = window_for_night(night_date, &sched);

        // Deterministic anti-stampede jitter: 600s base + (hash(user_id) % 600) seconds
        let jitter_sec = 600 + ((u16::from_be_bytes([user.id.as_bytes()[0], user.id.as_bytes()[1]]) as i64) % 600);
        if now < window.bedtime_end + Duration::seconds(jitter_sec) {
            continue;
        }

        if finalize_night_for_user(state, &user, night_date, false, false).await? {
            finalized_count += 1;
        }
    }

    Ok(finalized_count)
}

/// Monthly partition maintenance (spec §6.2 & §8.2):
/// Pre-creates `usage_sessions_YYYY_MM` partitions for current month + next 2 months
/// and drops monthly partitions older than 90 days.
pub async fn maintain_usage_partitions(db: &PgPool) -> Result<(usize, usize), AppError> {
    let today = Utc::now().date_naive();
    let mut created = 0usize;

    for month_offset in 0..=2 {
        let (y, m) = add_months(today.year(), today.month(), month_offset);
        let (ny, nm) = add_months(y, m, 1);
        let table_name = format!("usage_sessions_{y:04}_{m:02}");
        let from_str = format!("{y:04}-{m:02}-01");
        let to_str = format!("{ny:04}-{nm:02}-01");

        let sql = format!(
            "CREATE TABLE IF NOT EXISTS {table_name} PARTITION OF usage_sessions FOR VALUES FROM ('{from_str}') TO ('{to_str}')"
        );
        sqlx::query(&sql).execute(db).await?;
        created += 1;
    }

    // Drop partitions whose month ended > 90 days ago
    let cutoff = today - Duration::days(95);
    let existing_parts: Vec<String> = sqlx::query_scalar(
        "SELECT tablename FROM pg_tables
         WHERE schemaname = 'public' AND tablename ~ '^usage_sessions_[0-9]{4}_[0-9]{2}$'",
    )
    .fetch_all(db)
    .await?;

    let mut dropped = 0usize;
    for part in existing_parts {
        let suffix = part.trim_start_matches("usage_sessions_");
        let pieces: Vec<&str> = suffix.split('_').collect();
        if pieces.len() == 2 {
            if let (Ok(y), Ok(m)) = (pieces[0].parse::<i32>(), pieces[1].parse::<u32>()) {
                let (ny, nm) = add_months(y, m, 1);
                if let Some(part_end) = NaiveDate::from_ymd_opt(ny, nm, 1) {
                    if part_end < cutoff {
                        let drop_sql = format!("DROP TABLE IF EXISTS {part}");
                        sqlx::query(&drop_sql).execute(db).await?;
                        dropped += 1;
                    }
                }
            }
        }
    }

    Ok((created, dropped))
}

fn add_months(year: i32, month: u32, delta: i32) -> (i32, u32) {
    let zero_based = (year * 12) + (month as i32 - 1) + delta;
    let new_year = zero_based.div_euclid(12);
    let new_month = (zero_based.rem_euclid(12) + 1) as u32;
    (new_year, new_month)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn merges_overlapping_live_and_backfill_spans() {
        let base = DateTime::parse_from_rfc3339("2026-12-13T16:00:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let spans = vec![
            (base, base + Duration::seconds(60)),
            (base + Duration::seconds(2), base + Duration::seconds(65)),
            (base + Duration::seconds(120), base + Duration::seconds(150)),
        ];
        assert_eq!(merge_spans_duration_sec(&spans), 95);
        assert_eq!(count_unlock_bursts(&spans), 2);
    }
}
