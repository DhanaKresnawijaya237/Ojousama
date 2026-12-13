use std::env;

#[derive(Clone, Debug)]
pub struct AppConfig {
    pub port: u16,
    pub database_url: String,
    pub redis_url: String,
    pub firebase_project_id: String,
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
        let dev_auth_bypass = env::var("DEV_AUTH_BYPASS")
            .map(|v| v == "1" || v.eq_ignore_ascii_case("true"))
            .unwrap_or(false);

        Ok(Self {
            port,
            database_url,
            redis_url,
            firebase_project_id,
            dev_auth_bypass,
        })
    }
}
