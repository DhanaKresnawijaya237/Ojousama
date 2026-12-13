use crate::models::WsServerEvent;
use dashmap::DashMap;
use std::sync::Arc;
use tokio::sync::broadcast;
use uuid::Uuid;

/// Interface-abstracted EventBus (spec §3 & §9.2):
/// Launch uses `InMemoryEventBus` on a single Render container; scales horizontally by
/// swapping in a `RedisPubSubEventBus` behind the same trait with zero handler changes.
pub trait EventBus: Send + Sync {
    fn subscribe(&self, user_id: Uuid) -> broadcast::Receiver<WsServerEvent>;
    fn publish_to_users(&self, user_ids: &[Uuid], event: WsServerEvent);
    fn cleanup_if_empty(&self, user_id: Uuid);
}

#[derive(Clone, Default)]
pub struct InMemoryEventBus {
    channels: Arc<DashMap<Uuid, broadcast::Sender<WsServerEvent>>>,
}

impl InMemoryEventBus {
    pub fn new() -> Self {
        Self::default()
    }
}

impl EventBus for InMemoryEventBus {
    fn subscribe(&self, user_id: Uuid) -> broadcast::Receiver<WsServerEvent> {
        let entry = self
            .channels
            .entry(user_id)
            .or_insert_with(|| broadcast::channel(64).0);
        entry.subscribe()
    }

    fn publish_to_users(&self, user_ids: &[Uuid], event: WsServerEvent) {
        for &uid in user_ids {
            if let Some(sender) = self.channels.get(&uid) {
                let _ = sender.send(event.clone());
            }
        }
    }

    fn cleanup_if_empty(&self, user_id: Uuid) {
        if let Some(entry) = self.channels.get(&user_id) {
            if entry.receiver_count() == 0 {
                drop(entry);
                self.channels.remove(&user_id);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use chrono::Utc;

    #[test]
    fn fans_out_only_to_subscribed_recipients() {
        let bus = InMemoryEventBus::new();
        let u1 = Uuid::new_v4();
        let u2 = Uuid::new_v4();
        let mut rx1 = bus.subscribe(u1);
        let mut rx2 = bus.subscribe(u2);

        bus.publish_to_users(
            &[u1],
            WsServerEvent::FriendOffline {
                user_id: Uuid::new_v4(),
                tracking_health: "permission_revoked".into(),
                updated_at: Utc::now(),
            },
        );

        assert!(rx1.try_recv().is_ok());
        assert!(rx2.try_recv().is_err());
    }
}
