<p align="center">
  <img src="ojousama_logo.png" alt="Ojousama Logo" width="180" />
</p>

<h1 align="center">Ojousama</h1>

<p align="center">
  <strong>Android Bedtime Social Accountability App</strong><br />
  <em>"It's Time To Go To Bed" — stop late-night doomscrolling with real-time social visibility, sleep analytics, and custom nudges.</em>
</p>

<p align="center">
  <a href="https://github.com/DhanaKresnawijaya237/Ojousama/releases/latest"><strong>Download Latest APK (v1.0.0)</strong></a> ·
  <a href="LICENSE">MIT License</a>
</p>

---

## Purpose

Solo app blockers and screen-time limits are easy to bypass at 1:00 AM when nobody is watching. **Ojousama** replaces fragile self-imposed lockouts with always-on social accountability among trusted friends:

- **Automatic Background Monitoring:** Continuously detects screen lock/unlock state and the active foreground app on Android using a `specialUse` Foreground Service and smart `UsageStatsManager` polling (paused automatically while the screen is off to save battery).
- **Live Friend Dashboard & Custom Chat Nudges:** Mutual friends see your live status (foreground app + live duration timer, or how long your screen has been off) via foreground-only WebSockets with server-anchored timestamps. Send quick-pick or custom 80-character nudges with Redis-backed 3-minute cooldown rate limiting.
- **Fair-Play Bedtime Lock & Onboarding:** New users pick their `@handle` and bedtime schedule before entering the app so tracking and morning backfill are accurate from night one. Schedule edits lock automatically during your active bedtime window so streaks stay honest.
- **Anti-Cheat & Morning OS Backfill:** Doze-aware liveness never penalizes sleeping phones. On first unlock after wake-up, the app reconciles missed intervals via OS-level `UsageStatsManager` history—handling Airplane Mode and aggressive OEM kills fairly—with coalesced Room session buffering.
- **Reversible Private App Redaction:** Mask sensitive apps (banking, 2FA, password managers, health) as `"Private App"` across live presence, analytics, and timelines, with real Android launcher icons and one-tap **All Visible / Mask All** controls. Unmasking restores the original app names immediately.
- **Streaks, Analytics & Friend Stats Sharing:** Track current/longest streaks, a 90-day outcome heatmap, 7D/30D late-night screen-time bar charts with grace threshold, sleep onset drift curves, top culprit apps, and single-night timelines—plus view accepted friends' stats (controlled by a **Share Stats with Friends** privacy toggle).
- **Flexible Accounts & Cloud Guest:** Sign in with Email/Password, Google Sign-In, or **Continue as Guest** (Firebase Anonymous Auth, upgradeable anytime without losing your `@handle`, friends, or streaks). Device FCM tokens are automatically cleared on sign-out and account switch.

> **Platform Scope:** Android only (`minSdk 26`, `targetSdk 36`, portrait-locked). iOS is intentionally out of scope because iOS restricts real-time foreground app retrieval and screen-state broadcasting.

---

## Download & Install

1. Download **`Ojousama-v1.0.0.apk`** from the [Releases](https://github.com/DhanaKresnawijaya237/Ojousama/releases/latest) page on your Android phone (Android 8.0+).
2. Allow installing from your browser or file manager if prompted.
3. Complete the in-app **Permissions & OEM Survival** checklist (**Usage Access**, **Battery Exemption**, and **Notifications**) so overnight tracking survives aggressive OEM battery savers.

---

## Architecture & Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Android Client** | Kotlin, Jetpack Compose (Material 3), Room, WorkManager, OkHttp, Kotlinx Serialization, Firebase Auth (Email, Google & Anonymous Guest) & FCM |
| **Backend API & WebSockets** | Rust (Axum, Tokio, SQLx) — minimal memory footprint on 512 MB free-tier containers |
| **Hot Presence & Rate Limiting** | Redis (Upstash Redis) with atomic Lua state updates and Doze-aware TTLs |
| **Durable Storage** | PostgreSQL (Neon) with monthly range-partitioned `usage_sessions`, `nightly_summaries`, and automatic SQLx migrations |
| **Scheduled Sweeps & Retries** | Upstash QStash |
| **Hosting** | Render (Dockerized Web Service) |

---

## Project Structure

```text
Ojousama/
├── app/                      # Native Android client (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts      # App module Gradle & release signing configuration
│   └── google-services.json  # Firebase Android configuration
├── backend/                  # Rust API & WebSocket server (Axum + Tokio + SQLx)
│   ├── migrations/           # SQLx PostgreSQL migrations
│   └── src/                  # Routes, WebSockets, Redis presence, finalizer, QStash
├── gradle/                   # Version catalog (libs.versions.toml) & wrapper config
├── build.gradle.kts          # Root Gradle configuration
├── settings.gradle.kts       # Gradle settings
├── LICENSE                   # MIT License
└── ojousama_logo.png         # App logo
```

---

## Prerequisites

### Android Client
- **JDK 21+** (Android Studio's bundled JBR works out of the box)
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- **Firebase project** configured with Android package `com.ojousama.ittgtb`, Email/Password + Google + Anonymous Auth enabled, and `app/google-services.json` in place

### Backend (Rust)
- **Rust toolchain** (`rustup` / `cargo`, latest stable)
- Cloud credentials in `.env` (PostgreSQL `DATABASE_URL`, Upstash Redis + QStash credentials, and Firebase Admin service account)

---

## How to Build

### 1. Configure Local SDK & Release Signing
Create `local.properties` in the project root pointing to your Android SDK (gitignored):

```properties
sdk.dir=/path/to/Android/Sdk
```

For signed release builds, create `keystore.properties` in the project root (gitignored):

```properties
storeFile=ojousama-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=ojousama-release
keyPassword=YOUR_KEY_PASSWORD
```

### 2. Build & Test the Android App
```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Debug APK
./gradlew :app:assembleDebug

# Install debug build on a connected Android device / emulator
./gradlew :app:installDebug

# Signed Release APK (R8 minified & resource-shrunk)
./gradlew :app:assembleRelease
```

### 3. Build, Test & Run the Backend
```bash
cd backend
cp ../.env.example .env   # Fill in Neon, Upstash, and Firebase Admin credentials
cargo test
cargo run
```

---

## License

This project is licensed under the **MIT License** — see [LICENSE](LICENSE) for details.
