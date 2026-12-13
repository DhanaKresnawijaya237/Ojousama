use crate::error::AppError;
use crate::models::UserRow;
use crate::state::AppState;
use axum::extract::FromRequestParts;
use axum::http::header::AUTHORIZATION;
use axum::http::request::Parts;
use jsonwebtoken::{decode, decode_header, jwk::JwkSet, Algorithm, DecodingKey, Validation};
use serde::Deserialize;
use std::collections::HashMap;
use std::sync::Arc;
use std::time::{Duration, Instant};
use tokio::sync::RwLock;

const FIREBASE_JWKS_URL: &str =
    "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

#[derive(Debug, Deserialize)]
struct FirebaseClaims {
    sub: String,
    #[allow(dead_code)]
    exp: usize,
    #[allow(dead_code)]
    iat: usize,
    #[allow(dead_code)]
    aud: String,
    #[allow(dead_code)]
    iss: String,
}

struct CachedKeys {
    keys: HashMap<String, DecodingKey>,
    expires_at: Instant,
}

#[derive(Clone)]
pub struct FirebaseAuthVerifier {
    project_id: String,
    dev_auth_bypass: bool,
    http: reqwest::Client,
    cache: Arc<RwLock<Option<CachedKeys>>>,
}

impl FirebaseAuthVerifier {
    pub fn new(project_id: String, dev_auth_bypass: bool) -> Self {
        Self {
            project_id,
            dev_auth_bypass,
            http: reqwest::Client::builder()
                .timeout(Duration::from_secs(10))
                .build()
                .expect("failed to build reqwest client"),
            cache: Arc::new(RwLock::new(None)),
        }
    }

    pub async fn verify_id_token(&self, token: &str) -> Result<String, AppError> {
        if self.dev_auth_bypass {
            if let Some(uid) = token.strip_prefix("dev:") {
                if !uid.is_empty() {
                    return Ok(uid.to_string());
                }
            }
        }

        let header = decode_header(token)
            .map_err(|e| AppError::Unauthorized(format!("invalid JWT header: {e}")))?;

        if header.alg != Algorithm::RS256 {
            return Err(AppError::Unauthorized("unexpected JWT algorithm".into()));
        }
        let kid = header
            .kid
            .ok_or_else(|| AppError::Unauthorized("missing JWT kid".into()))?;

        let key = self.get_decoding_key(&kid).await?;

        let mut validation = Validation::new(Algorithm::RS256);
        validation.set_audience(&[&self.project_id]);
        validation.set_issuer(&[format!("https://securetoken.google.com/{}", self.project_id)]);
        validation.validate_exp = true;

        let token_data = decode::<FirebaseClaims>(token, &key, &validation)
            .map_err(|e| AppError::Unauthorized(format!("invalid Firebase ID token: {e}")))?;

        if token_data.claims.sub.is_empty() {
            return Err(AppError::Unauthorized("empty Firebase UID".into()));
        }
        Ok(token_data.claims.sub)
    }

    async fn get_decoding_key(&self, kid: &str) -> Result<DecodingKey, AppError> {
        {
            let guard = self.cache.read().await;
            if let Some(cached) = guard.as_ref() {
                if Instant::now() < cached.expires_at {
                    if let Some(key) = cached.keys.get(kid) {
                        return Ok(key.clone());
                    }
                }
            }
        }

        // Refresh JWKS from Google
        let resp = self
            .http
            .get(FIREBASE_JWKS_URL)
            .send()
            .await
            .map_err(|e| AppError::Internal(format!("failed to fetch Firebase JWKS: {e}")))?;

        let max_age_sec = resp
            .headers()
            .get("cache-control")
            .and_then(|v| v.to_str().ok())
            .and_then(|cc| {
                cc.split(',')
                    .map(str::trim)
                    .find_map(|part| part.strip_prefix("max-age="))
                    .and_then(|secs| secs.parse::<u64>().ok())
            })
            .unwrap_or(3600)
            .clamp(60, 86400);

        let jwks: JwkSet = resp
            .json()
            .await
            .map_err(|e| AppError::Internal(format!("invalid Firebase JWKS JSON: {e}")))?;

        let mut map = HashMap::new();
        for jwk in jwks.keys {
            if let Some(jwk_kid) = jwk.common.key_id.clone() {
                if let Ok(dk) = DecodingKey::from_jwk(&jwk) {
                    map.insert(jwk_kid, dk);
                }
            }
        }

        let found = map.get(kid).cloned();
        let mut guard = self.cache.write().await;
        *guard = Some(CachedKeys {
            keys: map,
            expires_at: Instant::now() + Duration::from_secs(max_age_sec),
        });

        found.ok_or_else(|| AppError::Unauthorized("unknown Firebase signing key".into()))
    }
}

/// Extracts and verifies the raw Firebase UID from `Authorization: Bearer <token>`.
pub struct AuthenticatedFirebase {
    pub firebase_uid: String,
}

impl FromRequestParts<AppState> for AuthenticatedFirebase {
    type Rejection = AppError;

    async fn from_request_parts(
        parts: &mut Parts,
        state: &AppState,
    ) -> Result<Self, Self::Rejection> {
        let token = extract_bearer_token(parts)?;
        let firebase_uid = state.auth.verify_id_token(token).await?;
        Ok(Self { firebase_uid })
    }
}

/// Extracts the authenticated `UserRow` from Postgres (requires prior `POST /v1/auth/session`).
pub struct AuthUser(pub UserRow);

impl FromRequestParts<AppState> for AuthUser {
    type Rejection = AppError;

    async fn from_request_parts(
        parts: &mut Parts,
        state: &AppState,
    ) -> Result<Self, Self::Rejection> {
        let auth = AuthenticatedFirebase::from_request_parts(parts, state).await?;
        let user = sqlx::query_as::<_, UserRow>(
            "SELECT id, firebase_uid, username, username_confirmed, fcm_token, timezone,
                    bedtime_start, bedtime_end, grace_minutes, current_streak, longest_streak,
                    share_stats_with_friends, private_packages, created_at
             FROM users
             WHERE firebase_uid = $1",
        )
        .bind(&auth.firebase_uid)
        .fetch_optional(&state.db)
        .await?
        .ok_or_else(|| {
            AppError::Unauthorized("session not initialized; call POST /v1/auth/session first".into())
        })?;

        Ok(AuthUser(user))
    }
}

pub fn extract_bearer_token(parts: &Parts) -> Result<&str, AppError> {
    let header_val = parts
        .headers
        .get(AUTHORIZATION)
        .ok_or_else(|| AppError::Unauthorized("missing Authorization header".into()))?
        .to_str()
        .map_err(|_| AppError::Unauthorized("invalid Authorization header encoding".into()))?;

    header_val
        .strip_prefix("Bearer ")
        .filter(|t| !t.trim().is_empty())
        .ok_or_else(|| AppError::Unauthorized("expected Bearer token".into()))
}
