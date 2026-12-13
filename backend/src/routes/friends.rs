use crate::auth::AuthUser;
use crate::error::AppError;
use crate::models::{
    mask_app_label, FriendLiveStateDto, FriendRequestPayload, FriendsListResponse,
    FriendsLiveResponse, FriendshipItemDto,
};
use crate::schedule::{is_in_bedtime, BedtimeSchedule};
use crate::state::AppState;
use axum::extract::{Path, State};
use axum::Json;
use chrono::{NaiveTime, Utc};
use serde_json::{json, Value};
use sqlx::PgPool;
use uuid::Uuid;

const MAX_ACCEPTED_FRIENDS: i64 = 20;
const MAX_PENDING_OUTGOING_REQUESTS: i64 = 20;

async fn count_accepted_friends(db: &PgPool, user_id: Uuid) -> Result<i64, AppError> {
    let count: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM friendships
         WHERE (requester_id = $1 OR addressee_id = $1) AND status = 'accepted'",
    )
    .bind(user_id)
    .fetch_one(db)
    .await?;
    Ok(count)
}

#[derive(sqlx::FromRow)]
struct FriendRow {
    friendship_id: Uuid,
    requester_id: Uuid,
    status: String,
    other_id: Uuid,
    other_username: String,
    other_streak: i32,
}

#[derive(sqlx::FromRow)]
struct AcceptedFriendDetailRow {
    id: Uuid,
    username: String,
    current_streak: i32,
    timezone: String,
    bedtime_start: NaiveTime,
    bedtime_end: NaiveTime,
    share_stats_with_friends: bool,
    private_packages: Vec<String>,
}

pub async fn get_accepted_friend_ids(db: &PgPool, user_id: Uuid) -> Result<Vec<Uuid>, AppError> {
    let ids: Vec<Uuid> = sqlx::query_scalar(
        "SELECT CASE WHEN requester_id = $1 THEN addressee_id ELSE requester_id END
         FROM friendships
         WHERE (requester_id = $1 OR addressee_id = $1) AND status = 'accepted'",
    )
    .bind(user_id)
    .fetch_all(db)
    .await?;
    Ok(ids)
}

pub async fn list_friends(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
) -> Result<Json<FriendsListResponse>, AppError> {
    let rows = sqlx::query_as::<_, FriendRow>(
        "SELECT f.id AS friendship_id, f.requester_id, f.status,
                u.id AS other_id, u.username AS other_username, u.current_streak AS other_streak
         FROM friendships f
         JOIN users u ON u.id = CASE WHEN f.requester_id = $1 THEN f.addressee_id ELSE f.requester_id END
         WHERE (f.requester_id = $1 OR f.addressee_id = $1)
           AND f.status IN ('accepted', 'pending')
         ORDER BY f.created_at DESC",
    )
    .bind(me.id)
    .fetch_all(&state.db)
    .await?;

    let mut accepted = Vec::new();
    let mut incoming = Vec::new();
    let mut outgoing = Vec::new();

    for r in rows {
        if r.status == "accepted" {
            accepted.push(FriendshipItemDto {
                friendship_id: r.friendship_id,
                user_id: r.other_id,
                username: r.other_username,
                status: r.status,
                direction: "mutual".into(),
                current_streak: r.other_streak,
            });
        } else if r.requester_id == me.id {
            outgoing.push(FriendshipItemDto {
                friendship_id: r.friendship_id,
                user_id: r.other_id,
                username: r.other_username,
                status: r.status,
                direction: "outgoing".into(),
                current_streak: r.other_streak,
            });
        } else {
            incoming.push(FriendshipItemDto {
                friendship_id: r.friendship_id,
                user_id: r.other_id,
                username: r.other_username,
                status: r.status,
                direction: "incoming".into(),
                current_streak: r.other_streak,
            });
        }
    }

    Ok(Json(FriendsListResponse {
        accepted,
        incoming,
        outgoing,
    }))
}

pub async fn send_friend_request(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Json(payload): Json<FriendRequestPayload>,
) -> Result<Json<Value>, AppError> {
    let target_username = payload.username.trim().to_lowercase();
    if target_username.is_empty() {
        return Err(AppError::BadRequest("username is required".into()));
    }

    let target_id: Uuid = sqlx::query_scalar(
        "SELECT id FROM users WHERE LOWER(username) = $1",
    )
    .bind(&target_username)
    .fetch_optional(&state.db)
    .await?
    .ok_or_else(|| AppError::NotFound(format!("user '@{target_username}' not found")))?;

    if target_id == me.id {
        return Err(AppError::BadRequest("cannot add yourself as a friend".into()));
    }

    let existing: Option<(Uuid, String)> = sqlx::query_as(
        "SELECT id, status FROM friendships
         WHERE LEAST(requester_id, addressee_id) = LEAST($1, $2)
           AND GREATEST(requester_id, addressee_id) = GREATEST($1, $2)",
    )
    .bind(me.id)
    .bind(target_id)
    .fetch_optional(&state.db)
    .await?;

    if let Some((_, status)) = existing {
        return match status.as_str() {
            "blocked" => Err(AppError::Forbidden("cannot send request to this user".into())),
            "accepted" => Err(AppError::Conflict("already friends".into())),
            _ => Err(AppError::Conflict("friend request already pending".into())),
        };
    }

    if count_accepted_friends(&state.db, me.id).await? >= MAX_ACCEPTED_FRIENDS {
        return Err(AppError::Conflict(format!(
            "You've reached the maximum of {MAX_ACCEPTED_FRIENDS} friends"
        )));
    }
    let outgoing_count: i64 = sqlx::query_scalar(
        "SELECT COUNT(*) FROM friendships WHERE requester_id = $1 AND status = 'pending'",
    )
    .bind(me.id)
    .fetch_one(&state.db)
    .await?;
    if outgoing_count >= MAX_PENDING_OUTGOING_REQUESTS {
        return Err(AppError::Conflict(format!(
            "Too many pending outgoing friend requests (max {MAX_PENDING_OUTGOING_REQUESTS})"
        )));
    }
    if count_accepted_friends(&state.db, target_id).await? >= MAX_ACCEPTED_FRIENDS {
        return Err(AppError::Conflict(format!(
            "@{target_username} has reached the maximum of {MAX_ACCEPTED_FRIENDS} friends"
        )));
    }

    let friendship_id: Uuid = sqlx::query_scalar(
        "INSERT INTO friendships (requester_id, addressee_id, status)
         VALUES ($1, $2, 'pending')
         RETURNING id",
    )
    .bind(me.id)
    .bind(target_id)
    .fetch_one(&state.db)
    .await?;

    Ok(Json(json!({
        "friendship_id": friendship_id,
        "status": "pending"
    })))
}

pub async fn accept_friend_request(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path(friendship_id): Path<Uuid>,
) -> Result<Json<Value>, AppError> {
    let requester_id: Option<Uuid> = sqlx::query_scalar(
        "SELECT requester_id FROM friendships
         WHERE id = $1 AND addressee_id = $2 AND status = 'pending'",
    )
    .bind(friendship_id)
    .bind(me.id)
    .fetch_optional(&state.db)
    .await?;

    let Some(requester_id) = requester_id else {
        return Err(AppError::NotFound("pending incoming friend request not found".into()));
    };

    if count_accepted_friends(&state.db, me.id).await? >= MAX_ACCEPTED_FRIENDS {
        return Err(AppError::Conflict(format!(
            "You've reached the maximum of {MAX_ACCEPTED_FRIENDS} friends"
        )));
    }
    if count_accepted_friends(&state.db, requester_id).await? >= MAX_ACCEPTED_FRIENDS {
        return Err(AppError::Conflict(format!(
            "That user has already reached the maximum of {MAX_ACCEPTED_FRIENDS} friends"
        )));
    }

    let updated: Option<Uuid> = sqlx::query_scalar(
        "UPDATE friendships
         SET status = 'accepted'
         WHERE id = $1 AND addressee_id = $2 AND status = 'pending'
         RETURNING id",
    )
    .bind(friendship_id)
    .bind(me.id)
    .fetch_optional(&state.db)
    .await?;

    if updated.is_none() {
        return Err(AppError::NotFound("pending incoming friend request not found".into()));
    }

    Ok(Json(json!({ "friendship_id": friendship_id, "status": "accepted" })))
}

pub async fn decline_friend_request(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path(friendship_id): Path<Uuid>,
) -> Result<Json<Value>, AppError> {
    let deleted = sqlx::query(
        "DELETE FROM friendships
         WHERE id = $1 AND (requester_id = $2 OR addressee_id = $2) AND status = 'pending'",
    )
    .bind(friendship_id)
    .bind(me.id)
    .execute(&state.db)
    .await?;

    if deleted.rows_affected() == 0 {
        return Err(AppError::NotFound("pending friend request not found".into()));
    }

    Ok(Json(json!({ "deleted": true })))
}

pub async fn remove_friend(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path(friendship_id): Path<Uuid>,
) -> Result<Json<Value>, AppError> {
    let deleted = sqlx::query(
        "DELETE FROM friendships
         WHERE id = $1 AND (requester_id = $2 OR addressee_id = $2) AND status IN ('accepted', 'pending')",
    )
    .bind(friendship_id)
    .bind(me.id)
    .execute(&state.db)
    .await?;

    if deleted.rows_affected() == 0 {
        return Err(AppError::NotFound("friendship not found".into()));
    }

    Ok(Json(json!({ "deleted": true })))
}

pub async fn block_user(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
    Path(target_user_id): Path<Uuid>,
) -> Result<Json<Value>, AppError> {
    if target_user_id == me.id {
        return Err(AppError::BadRequest("cannot block yourself".into()));
    }

    let updated = sqlx::query(
        "UPDATE friendships
         SET requester_id = $1, addressee_id = $2, status = 'blocked'
         WHERE LEAST(requester_id, addressee_id) = LEAST($1, $2)
           AND GREATEST(requester_id, addressee_id) = GREATEST($1, $2)",
    )
    .bind(me.id)
    .bind(target_user_id)
    .execute(&state.db)
    .await?;

    if updated.rows_affected() == 0 {
        sqlx::query(
            "INSERT INTO friendships (requester_id, addressee_id, status)
             VALUES ($1, $2, 'blocked')",
        )
        .bind(me.id)
        .bind(target_user_id)
        .execute(&state.db)
        .await?;
    }

    Ok(Json(json!({ "blocked": true })))
}

pub async fn get_friends_live(
    State(state): State<AppState>,
    AuthUser(me): AuthUser,
) -> Result<Json<FriendsLiveResponse>, AppError> {
    let now = Utc::now();

    let friends = sqlx::query_as::<_, AcceptedFriendDetailRow>(
        "SELECT u.id, u.username, u.current_streak, u.timezone, u.bedtime_start, u.bedtime_end,
                u.share_stats_with_friends, u.private_packages
         FROM friendships f
         JOIN users u ON u.id = CASE WHEN f.requester_id = $1 THEN f.addressee_id ELSE f.requester_id END
         WHERE (f.requester_id = $1 OR f.addressee_id = $1)
           AND f.status = 'accepted'
         ORDER BY LOWER(u.username) ASC",
    )
    .bind(me.id)
    .fetch_all(&state.db)
    .await?;

    let friend_ids: Vec<Uuid> = friends.iter().map(|f| f.id).collect();
    let (presence_map, last_seen_map) = state.presence.fetch_friends_presence(&friend_ids).await?;

    let mut items = Vec::with_capacity(friends.len());
    for f in friends {
        let sched = BedtimeSchedule::parse(f.bedtime_start, f.bedtime_end, &f.timezone);
        let in_bedtime = is_in_bedtime(now, &sched);
        let last_seen_at = last_seen_map.get(&f.id).copied();

        if let Some(p) = presence_map.get(&f.id) {
            let masked_label = mask_app_label(
                p.app_package.as_deref(),
                p.app_label.as_deref(),
                &f.private_packages,
            );
            items.push(FriendLiveStateDto {
                user_id: f.id,
                username: f.username,
                current_streak: f.current_streak,
                bedtime_start: f.bedtime_start.format("%H:%M").to_string(),
                bedtime_end: f.bedtime_end.format("%H:%M").to_string(),
                timezone: f.timezone,
                is_in_bedtime: in_bedtime,
                is_screen_on: p.is_screen_on,
                app_label: masked_label,
                state_started_at: p.state_started_at,
                updated_at: p.updated_at,
                stale_after: p.stale_after,
                last_seen_at,
                tracking_health: p.tracking_health.clone(),
                share_stats_with_friends: f.share_stats_with_friends,
            });
        } else {
            items.push(FriendLiveStateDto {
                user_id: f.id,
                username: f.username,
                current_streak: f.current_streak,
                bedtime_start: f.bedtime_start.format("%H:%M").to_string(),
                bedtime_end: f.bedtime_end.format("%H:%M").to_string(),
                timezone: f.timezone,
                is_in_bedtime: in_bedtime,
                is_screen_on: false,
                app_label: None,
                state_started_at: None,
                updated_at: None,
                stale_after: None,
                last_seen_at,
                tracking_health: "offline".to_string(),
                share_stats_with_friends: f.share_stats_with_friends,
            });
        }
    }

    Ok(Json(FriendsLiveResponse {
        server_now: now,
        friends: items,
    }))
}
