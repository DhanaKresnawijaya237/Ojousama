use crate::error::AppError;
use crate::fcm::FcmSendOutcome;
use crate::finalizer::{maintain_usage_partitions, sweep_unfinalized_nights};
use crate::qstash::FcmDispatchJob;
use crate::state::AppState;
use axum::body::Bytes;
use axum::extract::State;
use axum::http::HeaderMap;
use axum::Json;
use serde_json::{json, Value};

/// Internal QStash webhook worker endpoint for async FCM fan-out & retries (spec §8.3).
pub async fn handle_fcm_job(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Bytes,
) -> Result<Json<Value>, AppError> {
    let sig = headers
        .get("upstash-signature")
        .and_then(|v| v.to_str().ok())
        .ok_or_else(|| AppError::Unauthorized("missing Upstash-Signature header".into()))?;

    state.qstash.verify_signature(sig, &body)?;

    let job: FcmDispatchJob = serde_json::from_slice(&body)
        .map_err(|e| AppError::BadRequest(format!("invalid FcmDispatchJob JSON: {e}")))?;

    let (sent, retryable_failures) = execute_fcm_job(&state, &job).await;

    if retryable_failures > 0 && sent == 0 {
        // Trigger QStash automatic exponential backoff retry
        return Err(AppError::ServiceUnavailable(format!(
            "FCM temporarily unavailable ({retryable_failures} retryable failures)"
        )));
    }

    Ok(Json(json!({
        "kind": job.kind,
        "sent": sent,
        "retryable_failures": retryable_failures
    })))
}

/// QStash 30-minute cron: jittered sweep finalizing unfinalized nights (spec §8.1).
pub async fn handle_finalize_nights_cron(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Bytes,
) -> Result<Json<Value>, AppError> {
    let sig = headers
        .get("upstash-signature")
        .and_then(|v| v.to_str().ok())
        .ok_or_else(|| AppError::Unauthorized("missing Upstash-Signature header".into()))?;
    state.qstash.verify_signature(sig, &body)?;

    let finalized = sweep_unfinalized_nights(&state).await?;
    Ok(Json(json!({ "finalized": finalized })))
}

/// QStash monthly cron: pre-creates upcoming monthly partitions & drops >90d partitions (spec §8.2).
pub async fn handle_maintain_partitions_cron(
    State(state): State<AppState>,
    headers: HeaderMap,
    body: Bytes,
) -> Result<Json<Value>, AppError> {
    let sig = headers
        .get("upstash-signature")
        .and_then(|v| v.to_str().ok())
        .ok_or_else(|| AppError::Unauthorized("missing Upstash-Signature header".into()))?;
    state.qstash.verify_signature(sig, &body)?;

    let (ensured, dropped) = maintain_usage_partitions(&state.db).await?;
    Ok(Json(json!({ "partitions_ensured": ensured, "partitions_dropped": dropped })))
}

/// Enqueues via QStash if `PUBLIC_BASE_URL` + QStash token are configured, otherwise
/// dispatches asynchronously in-process (ideal for local dev & smoke tests).
pub async fn dispatch_or_enqueue_fcm(
    state: &AppState,
    job: FcmDispatchJob,
    delay_seconds: Option<u32>,
) -> bool {
    if job.targets.is_empty() {
        return false;
    }

    if state.qstash.can_enqueue() {
        match state.qstash.enqueue_fcm_job(&job, delay_seconds).await {
            Ok(true) => return true,
            Ok(false) => {}
            Err(e) => tracing::warn!(error = %e, "QStash enqueue failed, using direct async fallback"),
        }
    }

    let cloned_state = state.clone();
    tokio::spawn(async move {
        let (sent, retryable) = execute_fcm_job(&cloned_state, &job).await;
        tracing::info!(
            kind = %job.kind,
            sent,
            retryable,
            "Completed direct async FCM dispatch"
        );
    });
    false
}

pub async fn execute_fcm_job(state: &AppState, job: &FcmDispatchJob) -> (usize, usize) {
    let mut sent = 0usize;
    let mut retryable_failures = 0usize;

    for recipient in &job.targets {
        match state.fcm.send(&recipient.message).await {
            FcmSendOutcome::Sent => {
                sent += 1;
            }
            FcmSendOutcome::UnregisteredToken => {
                tracing::info!(
                    user_id = %recipient.receiver_user_id,
                    "Clearing unregistered FCM token"
                );
                let _ = sqlx::query("UPDATE users SET fcm_token = NULL WHERE id = $1")
                    .bind(recipient.receiver_user_id)
                    .execute(&state.db)
                    .await;
            }
            FcmSendOutcome::RetryableError(err) => {
                tracing::warn!(
                    user_id = %recipient.receiver_user_id,
                    error = %err,
                    "Retryable FCM send failure"
                );
                retryable_failures += 1;
            }
            FcmSendOutcome::PermanentError(err) => {
                tracing::error!(
                    user_id = %recipient.receiver_user_id,
                    error = %err,
                    "Permanent FCM send failure"
                );
            }
        }
    }

    (sent, retryable_failures)
}
