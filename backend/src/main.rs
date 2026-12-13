mod auth;
mod config;
mod error;
mod event_bus;
mod fcm;
mod finalizer;
mod models;
mod presence;
mod qstash;
mod routes;
mod schedule;
mod state;

use crate::auth::FirebaseAuthVerifier;
use crate::config::AppConfig;
use crate::event_bus::InMemoryEventBus;
use crate::fcm::FcmClient;
use crate::presence::PresenceStore;
use crate::qstash::QStashClient;
use crate::state::AppState;
use sqlx::postgres::PgPoolOptions;
use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;
use tower_http::cors::{Any, CorsLayer};
use tower_http::trace::TraceLayer;
use tracing_subscriber::EnvFilter;

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    // Load .env from current directory or parent directory (project root)
    let _ = dotenvy::dotenv().or_else(|_| dotenvy::from_filename("../.env"));

    tracing_subscriber::fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env()
                .unwrap_or_else(|_| EnvFilter::new("info,ojousama_backend=debug")),
        )
        .init();

    let cfg = AppConfig::from_env().expect("invalid environment configuration");

    tracing::info!("Connecting to PostgreSQL (Neon)...");
    let db = PgPoolOptions::new()
        .max_connections(5)
        .acquire_timeout(Duration::from_secs(15))
        .connect(&cfg.database_url)
        .await?;

    tracing::info!("Running PostgreSQL migrations...");
    sqlx::migrate!("./migrations").run(&db).await?;

    tracing::info!("Connecting to Redis (Upstash)...");
    let presence = PresenceStore::connect(&cfg.redis_url).await?;
    presence.ping().await?;

    let fcm = FcmClient::from_path(cfg.firebase_service_account_path.as_deref());
    let qstash = QStashClient::new(
        cfg.qstash_url,
        cfg.qstash_token,
        cfg.qstash_current_signing_key,
        cfg.qstash_next_signing_key,
        cfg.public_base_url,
    );
    tracing::info!(
        fcm_configured = fcm.is_configured(),
        qstash_enqueue_enabled = qstash.can_enqueue(),
        "Initialized push delivery clients"
    );

    let state = AppState {
        db,
        presence,
        auth: FirebaseAuthVerifier::new(cfg.firebase_project_id, cfg.dev_auth_bypass),
        event_bus: Arc::new(InMemoryEventBus::new()),
        fcm,
        qstash,
    };

    let app = routes::build_router(state)
        .layer(
            CorsLayer::new()
                .allow_origin(Any)
                .allow_methods(Any)
                .allow_headers(Any),
        )
        .layer(TraceLayer::new_for_http());

    let addr = SocketAddr::from(([0, 0, 0, 0], cfg.port));
    tracing::info!("Ojousama backend listening on http://{addr}");
    let listener = tokio::net::TcpListener::bind(addr).await?;
    axum::serve(listener, app).await?;
    Ok(())
}
