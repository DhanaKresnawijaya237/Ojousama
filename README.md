<p align="center">
  <img src="ojousama_logo.png" alt="Ojousama Logo" width="180" />
</p>

<h1 align="center">Ojousama</h1>

<p align="center">
  <strong>Android Bedtime Social Accountability App</strong><br />
  <em>"It's Time To Go To Bed" — stop late-night doomscrolling with real-time social visibility and one-tap nudges.</em>
</p>

---

## Purpose

Solo app blockers and screen-time limits are easy to bypass at 1:00 AM when nobody is watching. **Ojousama** replaces fragile self-imposed lockouts with always-on social accountability among trusted friends:

- **Automatic Background Monitoring:** Continuously detects screen lock/unlock state and the active foreground app on Android using a `specialUse` Foreground Service and smart `UsageStatsManager` polling (paused automatically while the screen is off to save battery).
- **Live Friend Dashboard:** Mutual friends see your live status (exact app label + live duration timer, or how long your screen has been off) via foreground-only WebSockets with server-anchored timestamps.
- **Bedtime Breach Alerts & One-Tap Nudges:** Staying on your phone past your bedtime grace period notifies accepted friends, who can send a high-priority nudge right from the notification shade or dashboard.
- **Anti-Cheat & Morning OS Backfill:** Doze-aware liveness never penalizes sleeping phones. On first unlock after wake-up, the app reconciles missed intervals via OS-level `UsageStatsManager` history—handling Airplane Mode and aggressive OEM kills fairly.
- **Local Privacy Redaction:** Sensitive apps (banking, 2FA, password managers, health) can be masked locally so both their label (`"Private App"`) and package name never leave your device.
- **Streaks & Nightly Analytics:** Track current/longest streaks, a 90-day outcome heatmap, late-night screen-time trends, actual sleep onset drift, top culprit apps, and single-night timelines.

> **Platform Scope:** Android only (`minSdk 26`, `targetSdk 36`). iOS is intentionally out of scope because iOS restricts real-time foreground app retrieval and screen-state broadcasting.

---

## Architecture & Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Android Client** | Kotlin, Jetpack Compose (Material 3), Room, WorkManager, OkHttp, Kotlinx Serialization, Firebase Auth (Email + Google) & FCM |
| **Backend API & WebSockets** | Rust (Axum, Tokio, SQLx) — chosen for minimal memory footprint on 512 MB free-tier containers |
| **Hot Presence & Rate Limiting** | Redis (Upstash Redis) with atomic Lua state updates and Doze-aware TTLs |
| **Durable Storage** | PostgreSQL (Neon) with monthly range-partitioned `usage_sessions` and lifetime `nightly_summaries` |
| **Scheduled Sweeps & Retries** | Upstash QStash |
| **Hosting** | Render (containerized Web Service) |

---

## Project Structure

```text
Ojousama/
├── app/                      # Native Android client (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts      # App module Gradle configuration
│   └── google-services.json  # Firebase Android configuration
├── backend/                  # Rust API & WebSocket server (Axum + Tokio) [in progress]
├── gradle/                   # Version catalog (libs.versions.toml) & wrapper config
├── build.gradle.kts          # Root Gradle configuration
├── settings.gradle.kts       # Gradle settings
└── ojousama_logo.png         # App logo
```

---

## Prerequisites

### Android Client
- **JDK 21+** (Android Studio's bundled JBR works out of the box)
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- **Firebase project** configured with Android package `com.ojousama.ittgtb`, Email/Password + Google Sign-In enabled, and `app/google-services.json` in place

### Backend (Rust)
- **Rust toolchain** (`rustup` / `cargo`, latest stable)
- **Docker** (optional, for local PostgreSQL + Redis development)
- Cloud credentials in `.env` (PostgreSQL `DATABASE_URL`, Upstash Redis + QStash credentials, and Firebase Admin service account)

---

## How to Build

### 1. Configure Local SDK & Environment
Create `local.properties` in the project root pointing to your Android SDK (ignored by Git):

```properties
sdk.dir=/path/to/Android/Sdk
```

### 2. Build the Android App
```bash
# Debug APK
./gradlew :app:assembleDebug

# Install on a connected Android device / emulator
./gradlew :app:installDebug

# Release APK (minified & resource-shrunk)
./gradlew :app:assembleRelease
```

> **Note:** On Android devices from aggressive OEMs (Xiaomi/MIUI/HyperOS, Vivo, OPPO, Huawei, Samsung), complete the in-app **Permissions & Battery Survival Checklist** (Usage Access, Battery Optimization Exemption, Notifications, and Background Autostart) so background tracking survives overnight.

### 3. Build & Run the Backend *(once scaffolded in `backend/`)*
```bash
cd backend
cp .env.example .env   # Fill in Neon, Upstash, and Firebase Admin credentials
cargo run
```

---

## License

TBD
