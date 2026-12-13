use crate::error::AppError;
use chrono::Utc;
use jsonwebtoken::{encode, Algorithm, EncodingKey, Header};
use serde::{Deserialize, Serialize};
use serde_json::json;
use std::collections::HashMap;
use std::path::Path;
use std::sync::Arc;
use std::time::{Duration, Instant};
use tokio::sync::RwLock;

const GOOGLE_TOKEN_URL: &str = "https://oauth2.googleapis.com/token";
const FCM_SCOPE: &str = "https://www.googleapis.com/auth/firebase.messaging";

#[derive(Debug, Deserialize)]
struct ServiceAccountKey {
    project_id: String,
    client_email: String,
    private_key: String,
    #[serde(default = "default_token_uri")]
    token_uri: String,
}

fn default_token_uri() -> String {
    GOOGLE_TOKEN_URL.to_string()
}

#[derive(Serialize)]
struct OAuthJwtClaims<'a> {
    iss: &'a str,
    scope: &'a str,
    aud: &'a str,
    iat: i64,
    exp: i64,
}

#[derive(Deserialize)]
struct OAuthTokenResponse {
    access_token: String,
    expires_in: u64,
}

struct CachedAccessToken {
    token: String,
    expires_at: Instant,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FcmMessageTarget {
    pub fcm_token: String,
    pub high_priority: bool,
    pub collapse_key: Option<String>,
    pub channel_id: String,
    pub title: String,
    pub body: String,
    pub data: HashMap<String, String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum FcmSendOutcome {
    Sent,
    UnregisteredToken,
    RetryableError(String),
    PermanentError(String),
}

#[derive(Clone)]
pub struct FcmClient {
    inner: Option<Arc<FcmInner>>,
}

struct FcmInner {
    project_id: String,
    client_email: String,
    token_uri: String,
    encoding_key: EncodingKey,
    http: reqwest::Client,
    token_cache: RwLock<Option<CachedAccessToken>>,
}

impl FcmClient {
    /// Loads Firebase service account credentials from `path` (checking `./firebase-adminsdk.json`,
    /// `../firebase-adminsdk.json`, and `/etc/secrets/firebase-adminsdk.json` automatically).
    pub fn from_path(path: Option<&str>) -> Self {
        let candidates: Vec<String> = match path {
            Some(p) => vec![
                p.to_string(),
                format!("../{p}"),
                "/etc/secrets/firebase-adminsdk.json".to_string(),
            ],
            None => vec![
                "./firebase-adminsdk.json".to_string(),
                "../firebase-adminsdk.json".to_string(),
                "/etc/secrets/firebase-adminsdk.json".to_string(),
            ],
        };

        for candidate in candidates {
            if Path::new(&candidate).exists() {
                match std::fs::read_to_string(&candidate)
                    .ok()
                    .and_then(|raw| serde_json::from_str::<ServiceAccountKey>(&raw).ok())
                    .and_then(|sa| {
                        EncodingKey::from_rsa_pem(sa.private_key.as_bytes())
                            .ok()
                            .map(|key| (sa, key))
                    }) {
                    Some((sa, encoding_key)) => {
                        tracing::info!(
                            path = %candidate,
                            project = %sa.project_id,
                            "Loaded Firebase Admin service account for FCM HTTP v1"
                        );
                        return Self {
                            inner: Some(Arc::new(FcmInner {
                                project_id: sa.project_id,
                                client_email: sa.client_email,
                                token_uri: sa.token_uri,
                                encoding_key,
                                http: reqwest::Client::builder()
                                    .timeout(Duration::from_secs(15))
                                    .build()
                                    .expect("failed to build FCM reqwest client"),
                                token_cache: RwLock::new(None),
                            })),
                        };
                    }
                    None => {
                        tracing::warn!(path = %candidate, "Failed to parse Firebase service account JSON");
                    }
                }
            }
        }

        tracing::warn!("Firebase service account JSON not found; FCM sends will be logged as dry-run");
        Self { inner: None }
    }

    pub fn is_configured(&self) -> bool {
        self.inner.is_some()
    }

    pub async fn send(&self, target: &FcmMessageTarget) -> FcmSendOutcome {
        let Some(inner) = &self.inner else {
            tracing::info!(
                title = %target.title,
                high_priority = target.high_priority,
                "FCM dry-run (no service account configured)"
            );
            return FcmSendOutcome::Sent;
        };

        let access_token = match inner.get_access_token().await {
            Ok(t) => t,
            Err(e) => return FcmSendOutcome::RetryableError(format!("oauth token error: {e}")),
        };

        let url = format!(
            "https://fcm.googleapis.com/v1/projects/{}/messages:send",
            inner.project_id
        );

        let mut android_obj = serde_json::Map::new();
        android_obj.insert(
            "priority".to_string(),
            json!(if target.high_priority { "HIGH" } else { "NORMAL" }),
        );
        if let Some(ck) = &target.collapse_key {
            android_obj.insert("collapse_key".to_string(), json!(ck));
        }

        // Send data-only + android priority so OjousamaMessagingService ALWAYS builds the
        // notification with custom actions (e.g., one-tap Nudge button) even when backgrounded!
        let mut data_map = target.data.clone();
        data_map.insert("title".to_string(), target.title.clone());
        data_map.insert("body".to_string(), target.body.clone());
        data_map.insert("channel_id".to_string(), target.channel_id.clone());

        let payload = json!({
            "message": {
                "token": target.fcm_token,
                "android": android_obj,
                "data": data_map,
            }
        });

        let resp = match inner
            .http
            .post(&url)
            .bearer_auth(&access_token)
            .json(&payload)
            .send()
            .await
        {
            Ok(r) => r,
            Err(e) => return FcmSendOutcome::RetryableError(format!("network error: {e}")),
        };

        let status = resp.status();
        if status.is_success() {
            return FcmSendOutcome::Sent;
        }

        let retry_after = resp
            .headers()
            .get("retry-after")
            .and_then(|v| v.to_str().ok())
            .map(str::to_string);
        let body_text = resp.text().await.unwrap_or_default();

        if status.as_u16() == 404 || body_text.contains("UNREGISTERED") {
            return FcmSendOutcome::UnregisteredToken;
        }
        if status.as_u16() == 429 || status.is_server_error() {
            return FcmSendOutcome::RetryableError(format!(
                "FCM HTTP {} (retry_after={:?}): {}",
                status.as_u16(),
                retry_after,
                body_text
            ));
        }
        FcmSendOutcome::PermanentError(format!("FCM HTTP {}: {}", status.as_u16(), body_text))
    }
}

impl FcmInner {
    async fn get_access_token(&self) -> Result<String, AppError> {
        {
            let guard = self.token_cache.read().await;
            if let Some(cached) = guard.as_ref() {
                if Instant::now() + Duration::from_secs(60) < cached.expires_at {
                    return Ok(cached.token.clone());
                }
            }
        }

        let now = Utc::now().timestamp();
        let claims = OAuthJwtClaims {
            iss: &self.client_email,
            scope: FCM_SCOPE,
            aud: &self.token_uri,
            iat: now,
            exp: now + 3600,
        };

        let assertion = encode(&Header::new(Algorithm::RS256), &claims, &self.encoding_key)
            .map_err(|e| AppError::Internal(format!("failed to sign service account JWT: {e}")))?;

        let resp = self
            .http
            .post(&self.token_uri)
            .form(&[
                ("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer"),
                ("assertion", assertion.as_str()),
            ])
            .send()
            .await
            .map_err(|e| AppError::Internal(format!("Google OAuth request failed: {e}")))?;

        if !resp.status().is_success() {
            let txt = resp.text().await.unwrap_or_default();
            return Err(AppError::Internal(format!("Google OAuth error: {txt}")));
        }

        let parsed: OAuthTokenResponse = resp
            .json()
            .await
            .map_err(|e| AppError::Internal(format!("invalid Google OAuth JSON: {e}")))?;

        let mut guard = self.token_cache.write().await;
        *guard = Some(CachedAccessToken {
            token: parsed.access_token.clone(),
            expires_at: Instant::now() + Duration::from_secs(parsed.expires_in),
        });

        Ok(parsed.access_token)
    }
}
