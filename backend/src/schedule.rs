use chrono::{DateTime, Duration, LocalResult, NaiveDate, NaiveDateTime, NaiveTime, TimeZone, Utc};
use chrono_tz::Tz;
use std::collections::BTreeSet;

#[derive(Debug, Clone)]
pub struct BedtimeSchedule {
    pub bedtime_start: NaiveTime,
    pub bedtime_end: NaiveTime,
    pub tz: Tz,
}

impl BedtimeSchedule {
    pub fn parse(bedtime_start: NaiveTime, bedtime_end: NaiveTime, timezone: &str) -> Self {
        let tz = timezone.parse::<Tz>().unwrap_or(chrono_tz::UTC);
        Self {
            bedtime_start,
            bedtime_end,
            tz,
        }
    }

    pub fn is_overnight(&self) -> bool {
        self.bedtime_start > self.bedtime_end
    }
}

#[derive(Debug, Clone)]
pub struct BedtimeWindow {
    pub night_date: NaiveDate,
    pub capture_start: DateTime<Utc>,
    pub bedtime_start: DateTime<Utc>,
    pub bedtime_end: DateTime<Utc>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SplitSegment {
    pub night_date: NaiveDate,
    pub started_at: DateTime<Utc>,
    pub ended_at: DateTime<Utc>,
    pub duration_sec: i32,
    pub during_bedtime: bool,
}

fn resolve_local_to_utc(tz: Tz, date: NaiveDate, time: NaiveTime) -> DateTime<Utc> {
    let naive = NaiveDateTime::new(date, time);
    match tz.from_local_datetime(&naive) {
        LocalResult::Single(dt) => dt.with_timezone(&Utc),
        LocalResult::Ambiguous(earliest, _) => earliest.with_timezone(&Utc),
        // DST spring-forward gap: advance 1 hour to the next valid local instant
        LocalResult::None => {
            let shifted = naive + Duration::hours(1);
            match tz.from_local_datetime(&shifted) {
                LocalResult::Single(dt) => dt.with_timezone(&Utc),
                LocalResult::Ambiguous(earliest, _) => earliest.with_timezone(&Utc),
                LocalResult::None => Utc.from_utc_datetime(&naive),
            }
        }
    }
}

pub fn window_for_night(night_date: NaiveDate, schedule: &BedtimeSchedule) -> BedtimeWindow {
    let start_utc = resolve_local_to_utc(schedule.tz, night_date, schedule.bedtime_start);
    let end_date = if schedule.is_overnight() {
        night_date + Duration::days(1)
    } else {
        night_date
    };
    let end_utc = resolve_local_to_utc(schedule.tz, end_date, schedule.bedtime_end);
    BedtimeWindow {
        night_date,
        capture_start: start_utc - Duration::hours(1),
        bedtime_start: start_utc,
        bedtime_end: end_utc,
    }
}

pub fn night_date_for(instant: DateTime<Utc>, schedule: &BedtimeSchedule) -> NaiveDate {
    let local = instant.with_timezone(&schedule.tz);
    if schedule.is_overnight() && local.time() < schedule.bedtime_end {
        local.date_naive() - Duration::days(1)
    } else {
        local.date_naive()
    }
}

pub fn is_in_bedtime(instant: DateTime<Utc>, schedule: &BedtimeSchedule) -> bool {
    let night = night_date_for(instant, schedule);
    let w = window_for_night(night, schedule);
    instant >= w.bedtime_start && instant < w.bedtime_end
}

/// Returns the most recent `night_date` whose `bedtime_end` has already passed as of `now`.
pub fn latest_completed_night_date(now: DateTime<Utc>, schedule: &BedtimeSchedule) -> NaiveDate {
    let today = now.with_timezone(&schedule.tz).date_naive();
    for offset in [0i64, 1, 2] {
        let candidate = today - Duration::days(offset);
        let w = window_for_night(candidate, schedule);
        if now >= w.bedtime_end {
            return candidate;
        }
    }
    today - Duration::days(1)
}

/// Splits an uploaded session along `[bedtime_start - 1h, bedtime_start, bedtime_end]`
/// boundaries and retains only segments inside the capture window `[bedtime_start - 1h, bedtime_end]`
/// (spec §6.3 bedtime-only storage).
pub fn split_for_storage(
    started_at: DateTime<Utc>,
    ended_at: DateTime<Utc>,
    schedule: &BedtimeSchedule,
) -> Vec<SplitSegment> {
    if ended_at <= started_at {
        return Vec::new();
    }

    let first_night = night_date_for(started_at, schedule) - Duration::days(1);
    let last_night = night_date_for(ended_at, schedule) + Duration::days(1);

    let mut windows = Vec::new();
    let mut d = first_night;
    while d <= last_night {
        windows.push(window_for_night(d, schedule));
        d += Duration::days(1);
    }

    let mut cuts = BTreeSet::new();
    cuts.insert(started_at);
    cuts.insert(ended_at);
    for w in &windows {
        for boundary in [w.capture_start, w.bedtime_start, w.bedtime_end] {
            if boundary > started_at && boundary < ended_at {
                cuts.insert(boundary);
            }
        }
    }

    let points: Vec<DateTime<Utc>> = cuts.into_iter().collect();
    let mut segments = Vec::new();
    for pair in points.windows(2) {
        let s = pair[0];
        let e = pair[1];
        let dur_ms = (e - s).num_milliseconds();
        if dur_ms < 1000 {
            continue;
        }
        let midpoint = s + Duration::milliseconds(dur_ms / 2);
        if let Some(w) = windows
            .iter()
            .find(|w| midpoint >= w.capture_start && midpoint < w.bedtime_end)
        {
            let during_bedtime = midpoint >= w.bedtime_start && midpoint < w.bedtime_end;
            segments.push(SplitSegment {
                night_date: w.night_date,
                started_at: s,
                ended_at: e,
                duration_sec: (dur_ms / 1000) as i32,
                during_bedtime,
            });
        }
    }
    segments
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn splits_session_spanning_bedtime_start() {
        let sched = BedtimeSchedule::parse(
            NaiveTime::from_hms_opt(23, 30, 0).unwrap(),
            NaiveTime::from_hms_opt(7, 0, 0).unwrap(),
            "Asia/Singapore",
        );
        // 23:15 -> 23:45 SGT (+08:00) == 15:15 -> 15:45 UTC
        let start = DateTime::parse_from_rfc3339("2026-12-13T15:15:00Z")
            .unwrap()
            .with_timezone(&Utc);
        let end = DateTime::parse_from_rfc3339("2026-12-13T15:45:00Z")
            .unwrap()
            .with_timezone(&Utc);

        let segs = split_for_storage(start, end, &sched);
        assert_eq!(segs.len(), 2);
        assert_eq!(segs[0].night_date, NaiveDate::from_ymd_opt(2026, 12, 13).unwrap());
        assert!(!segs[0].during_bedtime);
        assert_eq!(segs[0].duration_sec, 900);

        assert_eq!(segs[1].night_date, NaiveDate::from_ymd_opt(2026, 12, 13).unwrap());
        assert!(segs[1].during_bedtime);
        assert_eq!(segs[1].duration_sec, 900);
    }

    #[test]
    fn handles_same_day_schedule() {
        let sched = BedtimeSchedule::parse(
            NaiveTime::from_hms_opt(1, 0, 0).unwrap(),
            NaiveTime::from_hms_opt(9, 0, 0).unwrap(),
            "Asia/Singapore",
        );
        // 02:30 SGT on Dec 14 == 18:30 UTC on Dec 13
        let dt = DateTime::parse_from_rfc3339("2026-12-13T18:30:00Z")
            .unwrap()
            .with_timezone(&Utc);
        assert_eq!(night_date_for(dt, &sched), NaiveDate::from_ymd_opt(2026, 12, 14).unwrap());
        assert!(is_in_bedtime(dt, &sched));
    }
}
