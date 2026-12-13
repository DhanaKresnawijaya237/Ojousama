use crate::error::AppError;
use crate::fcm::FcmMessageTarget;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use base64::Engine;
use jsonwebtoken::{decode, Algorithm, DecodingKey, Validation};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::time::Duration;
use uuid::Uuid;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FcmDispatchJob {
    pub kind: String, // "bedtime_breach" | "social_nudge"
    pub targets: Vec<FcmRecipientJob>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FcmRecipientJob {
    pub receiver_user_id: Uuid,
    pub message: FcmMessageTarget,
}

#[derive(Debug, Deserialize)]
struct QStashClaims {
    iss: String,
    #[allow(dead_code)]
    sub: String,
    #[allow(dead_code)]
    exp: usize,
    body: String,
}

#[derive(Clone)]
pub struct QStashClient {
    qstash_url: Option<String>,
    qstash_token: Option<String>,
    current_signing_key: Option<String>,
    next_signing_key: Option<String>,
    public_base_url: Option<String>,
    http: reqwest::Client,
}

impl QStashClient {
    pub fn new(
        qstash_url: Option<String>,
        qstash_token: Option<String>,
        current_signing_key: Option<String>,
        next_signing_key: Option<String>,
        public_base_url: Option<String>,
    ) -> Self {
        Self {
            qstash_url,
            qstash_token,
            current_signing_key,
            next_signing_key,
            public_base_url,
            http: reqwest::Client::builder()
                .timeout(Duration::from_secs(10))
                .build()
                .expect("failed to build QStash reqwest client"),
        }
    }

    pub fn can_enqueue(&self) -> bool {
        self.qstash_url.is_some()
            && self.qstash_token.is_some()
            && self.public_base_url.is_some()
    }

    /// Publishes an FCM dispatch job to Upstash QStash with optional delay jitter (0–30s)
    /// for clock-boundary smoothing (spec §8.3). Returns `Ok(true)` if queued via QStash,
    /// or `Ok(false)` if QStash public callback URL isn't configured (caller should dispatch directly).
    pub async fn enqueue_fcm_job(
        &self,
        job: &FcmDispatchJob,
        delay_seconds: Option<u32>,
    ) -> Result<bool, AppError> {
        let (Some(qstash_url), Some(token), Some(public_base)) = (
            &self.qstash_url,
            &self.qstash_token,
            &self.public_base_url,
        ) else {
            return Ok(false);
        };

        let destination = format!("{public_base}/internal/jobs/fcm");
        let publish_url = format!("{}/v2/publish/{}", qstash_url.trim_end_matches('/'), destination);

        let mut req = self
            .http
            .post(&publish_url)
            .bearer_auth(token)
            .header("Upstash-Retries", "3")
            .json(job);

        if let Some(delay) = delay_seconds.filter(|&d| d > 0) {
            req = req.header("Upstash-Delay", format!("{delay}s"));
        }

        let resp = req
            .send()
            .await
            .map_err(|e| AppError::Internal(format!("QStash publish error: {e}")))?;

        if !resp.status().is_success() {
            let txt = resp.text().await.unwrap_or_default();
            tracing::error!(body = %txt, "QStash publish returned non-2xx; falling back to direct send");
            return Ok(false);
        }

        Ok(true)
    }

    /// Verifies incoming `Upstash-Signature` JWT on `/internal/jobs/*` endpoints.
    pub fn verify_signature(&self, signature_jwt: &str, raw_body: &[u8]) -> Result<(), AppError> {
        let mut keys = Vec::new();
        if let Some(k) = &self.current_signing_key {
            keys.push(k.as_str());
        }
        if let Some(k) = &self.next_signing_key {
            keys.push(k.as_str());
        }
        if keys.is_empty() {
            return Err(AppError::Unauthorized("QStash signing keys not configured".into()));
        }

        let mut validation = Validation::new(Algorithm::HS256);
        validation.validate_aud = false;
        validation.validate_exp = true;

        let expected_hash = URL_SAFE_NO_PAD.encode(Sha256::digest(raw_body));

        for key in keys {
            if let Ok(token_data) = decode::<QStashClaims>(
                signature_jwt,
                &DecodingKey::from_secret(key.as_bytes()),
                &validation,
            ) {
                if token_data.claims.iss != "Upstash" {
                    continue;
                }
                let claim_hash = token_data.claims.body.trim_end_matches('=');
                if claim_hash == expected_hash {
                    return Ok(());
                }
            }
        }

        Err(AppError::Unauthorized("invalid Upstash-Signature".into()))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use jsonwebtoken::{encode, EncodingKey, Header};

    #[derive(Serialize)]
    struct TestClaims {
        iss: String,
        sub: String,
        exp: usize,
        body: String,
    }

    #[test]
    fn verifies_valid_qstash_signature_and_body_hash() {
        let key = "test_signing_key_12345";
        let body = br#"{"kind":"social_nudge","targets":[]}"#;
        let hash = URL_SAFE_NO_PAD.encode(Sha256::digest(body));

        let token = encode(
            &Header::new(Algorithm::HS256),
            &TestClaims {
                iss: "Upstash".into(),
                sub: "https://example.com/internal/jobs/fcm".into(),
                exp: (chrono::Utc::now().timestamp() + 300) as usize,
                body: hash,
            },
            &EncodingKey::from_secret(key.as_bytes()),
        )
        .unwrap();

        let client = QStashClient::new(None, None, Some(key.into()), None, None);
        assert!(client.verify_signature(&token, body).is_ok());
        assert!(client.verify_signature(&token, b"tampered").is_err());
    }
}
