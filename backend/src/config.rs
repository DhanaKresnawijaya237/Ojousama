use std::env;

#[derive(Clone, Debug)]
pub struct AppConfig {
    pub port: u16,
    pub database_url: String,
    pub redis_url: String,
    pub firebase_project_id: String,
    pub firebase_service_account_path: Option<String>,
    pub qstash_url: Option<String>,
    pub qstash_token: Option<String>,
    pub qstash_current_signing_key: Option<String>,
    pub qstash_next_signing_key: Option<String>,
    pub public_base_url: Option<String>,
    pub dev_auth_bypass: bool,
}

impl AppConfig {
    pub fn from_env() -> Result<Self, String> {
        let port = env::var("PORT")
            .ok()
            .and_then(|v| v.parse::<u16>().ok())
            .unwrap_or(8080);

        let database_url =
            env::var("DATABASE_URL").map_err(|_| "DATABASE_URL must be set".to_string())?;
        let redis_url =
            env::var("REDIS_URL").map_err(|_| "REDIS_URL must be set".to_string())?;
        let firebase_project_id = env::var("FIREBASE_PROJECT_ID")
            .unwrap_or_else(|_| "ojousama-ittgtb".to_string());
        let firebase_service_account_path = env::var("FIREBASE_SERVICE_ACCOUNT_PATH")
            .ok()
            .filter(|v| !v.trim().is_empty());
        let qstash_url = env::var("QSTASH_URL").ok().filter(|v| !v.trim().is_empty());
        let qstash_token = env::var("QSTASH_TOKEN").ok().filter(|v| !v.trim().is_empty());
        let qstash_current_signing_key = env::var("QSTASH_CURRENT_SIGNING_KEY")
            .ok()
            .filter(|v| !v.trim().is_empty());
        let qstash_next_signing_key = env::var("QSTASH_NEXT_SIGNING_KEY")
            .ok()
            .filter(|v| !v.trim().is_empty());
        let public_base_url = env::var("PUBLIC_BASE_URL")
            .or_else(|_| env::var("RENDER_EXTERNAL_URL"))
            .ok()
            .filter(|v| !v.trim().is_empty())
            .map(|v| v.trim_end_matches('/').to_string());
        let dev_auth_bypass = env::var("DEV_AUTH_BYPASS")
            .map(|v| v == "1" || v.eq_ignore_ascii_case("true"))
            .unwrap_or(false);

        Ok(Self {
            port,
            database_url,
            redis_url,
            firebase_project_id,
            firebase_service_account_path,
            qstash_url,
            qstash_token,
            qstash_current_signing_key,
            qstash_next_signing_key,
            public_base_url,
            dev_auth_bypass,
        })
    }
}
