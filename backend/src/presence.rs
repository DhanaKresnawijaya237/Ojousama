use crate::error::AppError;
use chrono::{DateTime, Duration, Utc};
use redis::aio::ConnectionManager;
use redis::Script;
use std::collections::HashMap;
use uuid::Uuid;

pub const TTL_ACTIVE_SEC: i64 = 1200; // 20 minutes while screen is on (spec §5.3)
pub const TTL_SLEEPING_SEC: i64 = 86_400; // 24 hours while screen is locked (Doze-aware)
pub const TTL_LAST_SEEN_SEC: i64 = 172_800; // 48 hours
pub const TTL_UNVERIFIED_SEC: i64 = 172_800; // 48 hours
pub const TTL_BREACH_COOLDOWN_SEC: i64 = 1800; // 30 minutes (spec §6.1 & §8.3)
pub const TTL_NUDGE_COOLDOWN_SEC: i64 = 180; // 3 minutes (spec §6.1 & §7.1)

/// Atomic Redis Lua script for `POST /v1/telemetry/state` (spec §5.4 & §6.1):
/// - Checks install-scoped monotonic `seq` to prevent out-of-order overwrites while allowing fresh installs.
/// - Writes `live:{user_id}` hash with Doze-aware TTL and updates `last_seen:{user_id}` in a single round-trip.
const TELEMETRY_STATE_LUA: &str = r#"
local live_key = KEYS[1]
local last_seen_key = KEYS[2]

local inst_id = ARGV[1]
local seq = tonumber(ARGV[2])
local is_screen_on = ARGV[3]
local app_package = ARGV[4]
local app_label = ARGV[5]
local state_started_at = ARGV[6]
local tracking_health = ARGV[7]
local updated_at = ARGV[8]
local live_ttl = tonumber(ARGV[9])
local now_unix = ARGV[10]
local last_seen_ttl = tonumber(ARGV[11])

local prev_inst = redis.call('HGET', live_key, 'installation_id')
local prev_seq = tonumber(redis.call('HGET', live_key, 'last_seq') or '0')

if prev_inst and prev_inst == inst_id and seq <= prev_seq then
  return 0
end

redis.call('HSET', live_key,
  'is_screen_on', is_screen_on,
  'app_package', app_package,
  'app_label', app_label,
  'state_started_at', state_started_at,
  'tracking_health', tracking_health,
  'installation_id', inst_id,
  'last_seq', tostring(seq),
  'updated_at', updated_at
)
redis.call('EXPIRE', live_key, live_ttl)
redis.call('SET', last_seen_key, now_unix, 'EX', last_seen_ttl)
return 1
"#;

#[derive(Debug, Clone)]
pub struct StoredLivePresence {
    pub is_screen_on: bool,
    pub app_package: Option<String>,
    pub app_label: Option<String>,
    pub state_started_at: Option<DateTime<Utc>>,
    pub updated_at: Option<DateTime<Utc>>,
    pub stale_after: Option<DateTime<Utc>>,
    pub tracking_health: String,
}

#[derive(Clone)]
pub struct PresenceStore {
    conn: ConnectionManager,
}

impl PresenceStore {
    pub async fn connect(redis_url: &str) -> Result<Self, AppError> {
        let client = redis::Client::open(redis_url)?;
        let conn = ConnectionManager::new(client).await?;
        Ok(Self { conn })
    }

    pub async fn ping(&self) -> Result<(), AppError> {
        let mut conn = self.conn.clone();
        let _: String = redis::cmd("PING").query_async(&mut conn).await?;
        Ok(())
    }

    #[allow(clippy::too_many_arguments)]
    pub async fn update_live_state(
        &self,
        user_id: Uuid,
        installation_id: &str,
        seq: i64,
        is_screen_on: bool,
        app_package: Option<&str>,
        app_label: Option<&str>,
        state_started_at: DateTime<Utc>,
        tracking_health: &str,
        updated_at: DateTime<Utc>,
    ) -> Result<bool, AppError> {
        let live_key = format!("live:{user_id}");
        let last_seen_key = format!("last_seen:{user_id}");
        let ttl = if is_screen_on {
            TTL_ACTIVE_SEC
        } else {
            TTL_SLEEPING_SEC
        };

        let mut conn = self.conn.clone();
        let script = Script::new(TELEMETRY_STATE_LUA);
        let accepted: i32 = script
            .key(&live_key)
            .key(&last_seen_key)
            .arg(installation_id)
            .arg(seq)
            .arg(if is_screen_on { "1" } else { "0" })
            .arg(app_package.unwrap_or(""))
            .arg(app_label.unwrap_or(""))
            .arg(state_started_at.to_rfc3339())
            .arg(tracking_health)
            .arg(updated_at.to_rfc3339())
            .arg(ttl)
            .arg(updated_at.timestamp().to_string())
            .arg(TTL_LAST_SEEN_SEC)
            .invoke_async(&mut conn)
            .await?;

        Ok(accepted == 1)
    }

    pub async fn record_heartbeat(
        &self,
        user_id: Uuid,
        is_screen_on: bool,
        tracking_health: &str,
        now: DateTime<Utc>,
    ) -> Result<(), AppError> {
        let live_key = format!("live:{user_id}");
        let last_seen_key = format!("last_seen:{user_id}");
        let ttl = if is_screen_on {
            TTL_ACTIVE_SEC
        } else {
            TTL_SLEEPING_SEC
        };

        let mut conn = self.conn.clone();
        let mut pipe = redis::pipe();
        pipe.cmd("HSET")
            .arg(&live_key)
            .arg("tracking_health")
            .arg(tracking_health)
            .arg("updated_at")
            .arg(now.to_rfc3339())
            .ignore()
            .cmd("EXPIRE")
            .arg(&live_key)
            .arg(ttl)
            .ignore()
            .cmd("SET")
            .arg(&last_seen_key)
            .arg(now.timestamp().to_string())
            .arg("EX")
            .arg(TTL_LAST_SEEN_SEC)
            .ignore();

        let _: () = pipe.query_async(&mut conn).await?;
        Ok(())
    }

    pub async fn mark_night_unverified(
        &self,
        user_id: Uuid,
        night_date: &str,
    ) -> Result<(), AppError> {
        let key = format!("unverified:{user_id}:{night_date}");
        let mut conn = self.conn.clone();
        let _: () = redis::cmd("SET")
            .arg(&key)
            .arg("1")
            .arg("EX")
            .arg(TTL_UNVERIFIED_SEC)
            .query_async(&mut conn)
            .await?;
        Ok(())
    }

    pub async fn is_night_unverified(
        &self,
        user_id: Uuid,
        night_date: &str,
    ) -> Result<bool, AppError> {
        let key = format!("unverified:{user_id}:{night_date}");
        let mut conn = self.conn.clone();
        let exists: i32 = redis::cmd("EXISTS").arg(&key).query_async(&mut conn).await?;
        Ok(exists == 1)
    }

    pub async fn get_last_seen(&self, user_id: Uuid) -> Result<Option<DateTime<Utc>>, AppError> {
        let key = format!("last_seen:{user_id}");
        let mut conn = self.conn.clone();
        let val: Option<String> = redis::cmd("GET").arg(&key).query_async(&mut conn).await?;
        Ok(val
            .and_then(|s| s.parse::<i64>().ok())
            .and_then(|ts| DateTime::<Utc>::from_timestamp(ts, 0)))
    }

    pub async fn is_breach_on_cooldown(&self, user_id: Uuid) -> Result<bool, AppError> {
        let key = format!("alert_cd:{user_id}");
        let mut conn = self.conn.clone();
        let exists: i32 = redis::cmd("EXISTS").arg(&key).query_async(&mut conn).await?;
        Ok(exists == 1)
    }

    /// Atomically acquires the 30-minute per-user breach alert cooldown via `SET ... EX 1800 NX`.
    pub async fn try_acquire_breach_cooldown(&self, user_id: Uuid) -> Result<bool, AppError> {
        let key = format!("alert_cd:{user_id}");
        let mut conn = self.conn.clone();
        let res: Option<String> = redis::cmd("SET")
            .arg(&key)
            .arg("1")
            .arg("EX")
            .arg(TTL_BREACH_COOLDOWN_SEC)
            .arg("NX")
            .query_async(&mut conn)
            .await?;
        Ok(res.is_some())
    }

    /// Atomically acquires the 3-minute per-(sender, receiver) nudge cooldown via `SET ... EX 180 NX`.
    pub async fn try_acquire_nudge_cooldown(
        &self,
        sender_id: Uuid,
        receiver_id: Uuid,
    ) -> Result<bool, AppError> {
        let key = format!("nudge_cd:{sender_id}:{receiver_id}");
        let mut conn = self.conn.clone();
        let res: Option<String> = redis::cmd("SET")
            .arg(&key)
            .arg("1")
            .arg("EX")
            .arg(TTL_NUDGE_COOLDOWN_SEC)
            .arg("NX")
            .query_async(&mut conn)
            .await?;
        Ok(res.is_some())
    }

    /// Pipelined batch lookup of `live:{uid}` + `last_seen:{uid}` for all accepted friends.
    pub async fn fetch_friends_presence(
        &self,
        friend_ids: &[Uuid],
    ) -> Result<(HashMap<Uuid, StoredLivePresence>, HashMap<Uuid, DateTime<Utc>>), AppError> {
        if friend_ids.is_empty() {
            return Ok((HashMap::new(), HashMap::new()));
        }

        let mut conn = self.conn.clone();
        let mut live_pipe = redis::pipe();
        let mut seen_pipe = redis::pipe();
        for uid in friend_ids {
            live_pipe.cmd("HGETALL").arg(format!("live:{uid}"));
            seen_pipe.cmd("GET").arg(format!("last_seen:{uid}"));
        }

        let live_results: Vec<HashMap<String, String>> = live_pipe.query_async(&mut conn).await?;
        let seen_results: Vec<Option<String>> = seen_pipe.query_async(&mut conn).await?;

        let mut presence_map = HashMap::new();
        let mut last_seen_map = HashMap::new();

        for (i, &uid) in friend_ids.iter().enumerate() {
            if let Some(Some(ts_str)) = seen_results.get(i) {
                if let Ok(ts) = ts_str.parse::<i64>() {
                    if let Some(dt) = DateTime::<Utc>::from_timestamp(ts, 0) {
                        last_seen_map.insert(uid, dt);
                    }
                }
            }

            if let Some(hash) = live_results.get(i) {
                if hash.is_empty() {
                    continue;
                }
                let is_screen_on = hash.get("is_screen_on").map(|v| v == "1").unwrap_or(false);
                let app_package = hash
                    .get("app_package")
                    .filter(|s| !s.is_empty())
                    .cloned();
                let app_label = hash
                    .get("app_label")
                    .filter(|s| !s.is_empty())
                    .cloned();
                let state_started_at = hash
                    .get("state_started_at")
                    .and_then(|s| DateTime::parse_from_rfc3339(s).ok())
                    .map(|dt| dt.with_timezone(&Utc));
                let updated_at = hash
                    .get("updated_at")
                    .and_then(|s| DateTime::parse_from_rfc3339(s).ok())
                    .map(|dt| dt.with_timezone(&Utc));
                let stale_after = if is_screen_on {
                    updated_at.map(|u| u + Duration::seconds(TTL_ACTIVE_SEC))
                } else {
                    None
                };
                let tracking_health = hash
                    .get("tracking_health")
                    .cloned()
                    .unwrap_or_else(|| "ok".to_string());

                presence_map.insert(
                    uid,
                    StoredLivePresence {
                        is_screen_on,
                        app_package,
                        app_label,
                        state_started_at,
                        updated_at,
                        stale_after,
                        tracking_health,
                    },
                );
            }
        }

        Ok((presence_map, last_seen_map))
    }
}
