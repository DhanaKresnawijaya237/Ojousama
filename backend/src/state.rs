use crate::auth::FirebaseAuthVerifier;
use crate::event_bus::EventBus;
use crate::fcm::FcmClient;
use crate::presence::PresenceStore;
use crate::qstash::QStashClient;
use sqlx::PgPool;
use std::sync::Arc;

#[derive(Clone)]
pub struct AppState {
    pub db: PgPool,
    pub presence: PresenceStore,
    pub auth: FirebaseAuthVerifier,
    pub event_bus: Arc<dyn EventBus>,
    pub fcm: FcmClient,
    pub qstash: QStashClient,
}
