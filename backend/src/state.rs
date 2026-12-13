use crate::auth::FirebaseAuthVerifier;
use crate::event_bus::EventBus;
use crate::presence::PresenceStore;
use sqlx::PgPool;
use std::sync::Arc;

#[derive(Clone)]
pub struct AppState {
    pub db: PgPool,
    pub presence: PresenceStore,
    pub auth: FirebaseAuthVerifier,
    pub event_bus: Arc<dyn EventBus>,
}
