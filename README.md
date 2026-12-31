<p align="center">
  <img src="docs/assets/geopulse_icon_512.png" width="128" alt="GeoPulse App Icon" />
</p>

# GeoPulse

**GeoPulse** is a privacy-first, user-controlled Android location telemetry application built with Kotlin, Jetpack Compose, Material Design 3, and Google Play Services `FusedLocationProviderClient`.

Every location request—whether a single on-demand ping or continuous periodic tracking—must be explicitly started by the user and runs transparently with an ongoing foreground notification containing live **Pause/Resume** and **Stop** actions. No location updates are collected or transmitted silently, and all destination credentials (bot tokens, webhook URLs, bearer tokens, SMTP passwords, and MQTT secrets) are encrypted at rest with **Google Tink** backed by **Android Keystore**.

---

## Core Features

- **Google Play Services Fused Location (`FusedLocationProviderClient`)**:
  - **One-Time Location Fix**: Fetches current GPS position via `getCurrentLocation()` with graceful fallback to `lastLocation`.
  - **Periodic Tracking (`LocationTrackingService`)**: User-initiated `foregroundServiceType="location"` foreground service with `requestLocationUpdates()`, live GPS telemetry pulse indicator, Pause/Resume toggle, and instant Stop from either the UI or the persistent ongoing notification.
  - **WorkManager Schedule Watchdog (`LocationPulseWorker`)**: Preserves user-enabled periodic schedules only when `periodicEnabled`, master kill switch, and explicit background disclosure consent are active.
- **Dual Image Card Generator (Offline Snapshot + Opt-In Map Snapshot)**:
  - **Apple-Minimal Coordinate Card (`geopulse-coordinates.png`, `AndroidCoordinateCardRenderer`)**: Always works offline on-device in crisp `1200×630` PNG (`#FFFFFF` card, `#F5F5F7` metric tiles, `#1D1D1F` / `#6E6E73` hierarchy, bundled `Inter` & tabular `JetBrains Mono` typography) displaying cardinal & signed decimal coordinates, Accuracy, Speed, Altitude, Provider, timestamp, and Google Maps link.
  - **Opt-In Satellite Map Snapshot (`geopulse-map.png`, `AndroidMapSnapshotRenderer`)**: Disabled by default (`prominentDisclosureAccepted` + user-supplied API key required). Supports **Google Static Maps** (default, hybrid/satellite/roadmap, zoom `1..20`, Electric Cyan marker) and **Mapbox Static** (`pin-l+22d3ee`), cached per fix in memory with `1s -> 4s -> 16s` exponential backoff and automatic secret redaction.
  - **2-Page Paged Preview Modal (`CoordinateCardPreviewSheet`)**: Swipeable `Snapshot` + `Map` pages with per-page **Share Image** (`FileProvider`), **Save Photo** (`MediaStore` to `Pictures/GeoPulse`), and **Copy Coordinates**.
- **Modular Encrypted Integrations**:
  - **Telegram Bot**: Sends dual images cleanly as a `sendMediaGroup` album (`geopulse-coordinates.png` first with caption & inline **Open in Google Maps** keyboard, `geopulse-map.png` second) — or single `sendPhoto` when map snapshot is off — plus optional native `sendLocation` map pin.
  - **Discord Webhook**: Sends `multipart/form-data` with dual embeds (`attachment://geopulse-coordinates.png` and `attachment://geopulse-map.png`) alongside `files[0]` and `files[1]`.
  - **Slack Incoming Webhook**: Delivers rich Slack Block Kit coordinate cards with structured telemetry fields, map snapshot metadata section, and an **Open in Google Maps** action button.
  - **Generic HTTPS Webhook**: Sends normalized JSON telemetry (`GenericWebhookPayload`) with optional bearer/custom headers and `cardImageBase64` / `mapImageBase64` PNG fields.
  - **Email (SMTP)**: Delivers TLS-encrypted HTML reports with inline `cid:geopulse-card` + `cid:geopulse-map` embeds and attached PNGs via Eclipse Angus / Jakarta Mail.
  - **MQTT v3.1.1 Broker**: Publishes lean JSON payloads (`card_image_b64` + `map_card_b64`) to a configured TLS/TCP broker topic via Eclipse Paho MQTTv3.
  - **Per-Destination Controls**: Encrypted storage (`AndroidKeystoreTinkCipher` + DataStore), per-destination **Include Coordinate Card Image** toggle, on/off toggle, **Test** ping button, custom `{{lat}}`/`{{lon}}`/`{{accuracy}}`/`{{speed}}`/`{{altitude}}`/`{{battery}}`/`{{time}}`/`{{maps_url}}` template editor, movement/speed event filters, and exponential backoff retries (`1s -> 4s -> 16s`).
- **Privacy & Policy Controls**:
  - Upfront **Prominent Disclosure** screen before accessing location, explaining external destination forwarding and background operation (`when the app is closed or not in use`).
  - Explicit **Master Tracking Kill Switch** under *Settings -> Permissions & Privacy* that immediately terminates any active tracking session.
  - **Device Battery Percentage Opt-In**: Excluded by default (`includeBatteryTelemetry = false`); never read from `BatteryManager` or included in outbound payloads or generated image cards unless explicitly enabled in Settings.
  - **Automatic Secret Redaction (`SecretRedactor`)**: Strips Telegram bot tokens, Discord/Slack webhook tokens, Google Maps `AIza...` / `key=` / Mapbox `access_token=`, query tokens, bearer credentials, and user/password metadata from diagnostic logs and `toString()` output.
  - **Encrypted Storage & Disabled Cloud Backup**: `android:allowBackup="false"` alongside strict backup/device-transfer exclusion rules (`Tink` + `DataStore` for both destinations and Map Snapshot API keys).
- **Material 3 Design System (v2.1.0 UI/UX Upgrade)**:
  - Unified dark-first telemetry palette (`#080F1D` / `#111C2E` / `#18263B` with `#08C5E8` cyan accent), hairline `1dp` borders, separated Location & Delivery History tabs, permission-denied recovery on Live Map, minimum `48dp` interactive targets with `reducedMotion` support, Midnight Navy minimal geometric pulse icon, bundled **Inter** + tabular **JetBrains Mono** typography, **Lucide v1.96.0** + official brand vector icons (zero emojis), and verified responsive small-phone (`360dp`), landscape, tablet, and `1.5x` font-scale layouts.

---

## Screen Showcase

| Onboarding & Disclosure | Dashboard (Light) | Apple Coordinate Card Preview | Satellite Map Snapshot Preview |
| :---: | :---: | :---: | :---: |
| ![Onboarding Light](docs/screenshots/01_onboarding_light.png) | ![Dashboard Light](docs/screenshots/02_dashboard_active_light.png) | ![Coordinate Card Sheet](docs/screenshots/16_coordinate_card_sheet.png) | ![Map Snapshot Ready](docs/screenshots/17_coordinate_card_map_ready.png) |

| Live Telemetry Radar (Dark) | Integrations | Event History & Delivery Status | About v2.1.0 & Licenses |
| :---: | :---: | :---: | :---: |
| ![Live Map Dark](docs/screenshots/12_live_map_dark.png) | ![Integrations Light](docs/screenshots/04_integrations_light.png) | ![History Light](docs/screenshots/05_history_light.png) | ![About v2.1.0](docs/screenshots/10_about_light.png) |

| Periodic Schedules | Settings | Permissions & Privacy | Tablet Responsive Layout |
| :---: | :---: | :---: | :---: |
| ![Schedules Light](docs/screenshots/06_schedules_light.png) | ![Settings Light](docs/screenshots/07_settings_light.png) | ![Privacy Light](docs/screenshots/08_privacy_light.png) | ![Dashboard Tablet](docs/screenshots/15_dashboard_tablet.png) |

---

## Architecture & Tech Stack

- **Pattern**: Clean MVVM with unidirectional `StateFlow` / shared one-shot events (`SharedFlow`).
- **UI & Navigation**: Jetpack Compose (Material 3) + AndroidX **Navigation 3** (`TopLevelBackStack`, `NavDisplay`, `entryDecorators`) + `core-splashscreen`.
- **Dependency Injection**: Dagger **Hilt** + `HiltWorkerFactory` (`AppModule` & `BindingsModule`).
- **Persistence**:
  - **Room** (`GeoPulseDatabase` — 3 tables: `location_events`, `delivery_records`, `diagnostic_logs`).
  - **DataStore Preferences + Google Tink (`AndroidKeystoreTinkCipher`)** for settings, saved schedules, encrypted destination secrets, and encrypted Map Snapshot API keys.
- **Networking & Media**: Retrofit 2.11 + OkHttp 4.12 (`MultipartBody`) + Kotlinx Serialization, `AndroidCoordinateCardRenderer`, `AndroidMapSnapshotRenderer` (Google Static Maps & Mapbox Static), Eclipse Paho MQTTv3, Jakarta Mail / Eclipse Angus Mail, and Android `NetworkSecurityConfig` (`cleartextTrafficPermitted="false"`).

---

## Required Android Permissions

Declared in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

| Permission | Purpose |
| :--- | :--- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Transmit coordinates to user-configured webhooks, bots, SMTP servers, or MQTT brokers |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Retrieve accurate or balanced device location via `FusedLocationProviderClient` |
| `ACCESS_BACKGROUND_LOCATION` | Optional; requested only after explicit prominent disclosure when running background periodic schedules |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | Run user-initiated `LocationTrackingService` cleanly on Android 12–16+ |
| `POST_NOTIFICATIONS` | Display persistent ongoing notification with active tracking status and Pause/Stop buttons (Android 13+) |
| `WAKE_LOCK` | Maintain reliable periodic update callbacks when device screen is off during an active session |

---

## Setup & Configuration

### 1. Optional Google Maps SDK & Static Map Snapshot Keys
- **Live Map SDK (`MAPS_API_KEY`)**: Google Maps Compose activates automatically when a Maps SDK for Android API key is supplied; otherwise, **Live Map** cleanly renders the offline **Live Telemetry Radar** view. Add to `local.properties` or export `MAPS_API_KEY` before building (see [`.env.example`](.env.example)).
- **Opt-In Satellite Map Snapshot (`Settings -> Map Snapshot`)**: Enable inside the app to pair `geopulse-map.png` alongside your offline Coordinate Card using either a **Google Static Maps** API key (`AIza...`) or a **Mapbox Static** access token (`pk...`). Keys are stored encrypted on-device with Android Keystore + Tink and never hardcoded in APKs.

### 2. In-App Destination Setup
Never hardcode destination secrets in source control. Configure destinations inside **Routes (Integrations) -> Add Integration** and use the built-in **Test** button:

1. **Telegram Bot**: Create a bot with `@BotFather` to obtain `Bot Token`, send a message to your bot/group, look up your numeric `Chat ID` (e.g., via `getUpdates`), choose whether to send images (`sendPhoto` / `sendMediaGroup` album when Map Snapshot is enabled), and optionally enable native `sendLocation` map pin messages.
2. **Discord Webhook**: Copy the `https://discord.com/api/webhooks/...` URL into GeoPulse; sends multipart embeds (`attachment://geopulse-coordinates.png` and optional `attachment://geopulse-map.png`).
3. **Slack Webhook**: Paste your `https://hooks.slack.com/services/...` URL for structured Block Kit coordinate cards.
4. **Generic HTTPS Webhook**: Provide any HTTPS ingestion endpoint plus optional Bearer token, custom header (`Name: Value`), and opt-in base64 PNG card & map fields.
5. **Email (SMTP)**: Enter SMTP host (TLS/STARTTLS port `587` or SMTPS port `465`), username, app password, sender address, and recipient email address.
6. **MQTT Broker**: Enter `ssl://host:8883` (or `tcp://host:1883`), topic (e.g. `geopulse/device/location`), QoS, and optional credentials.

### 3. Automated GitHub Releases CI (Optional One-Time Keystore Secrets)
Pushing any `v*.*.*` git tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml), which runs unit tests, Roborazzi screenshot verification, and `lintDebug`, builds `GeoPulse-<tag>-release-unsigned.apk` and (when signing secrets are configured) `GeoPulse-<tag>-sideload-signed.apk`, and attaches both APKs to the GitHub Release.

To enable signed APK uploads in your fork/repository under **Settings → Secrets and variables → Actions**:
- `GEOPULSE_KEYSTORE_BASE64` (`base64 -w 0 release.jks` or `base64 -i release.jks | tr -d '\n'`)
- `GEOPULSE_KEYSTORE_PASS`
- `GEOPULSE_KEY_ALIAS`
- `GEOPULSE_KEY_PASS`
- `MAPS_API_KEY` (optional)

---

## Build & Run Commands

### Command Line (`./gradlew`)

```bash
# Build debug APK
./gradlew :app:assembleDebug --no-daemon

# Build minified, resource-shrunk release APK (outputs app/build/outputs/apk/release/app-release-unsigned.apk)
./gradlew :app:assembleRelease --no-daemon

# Install debug build onto connected device / running emulator
./gradlew :app:installDebug --no-daemon

# Run local unit, Room, MockWebServer, Coordinate/Map Card, Compose behavior, and Roborazzi tests
./gradlew :app:testDebugUnitTest --no-daemon

# Run Android Lint & Roborazzi golden screenshot verification
./gradlew :app:verifyRoborazziDebug :app:lintDebug --no-daemon

# Run on-device instrumentation tests (requires booted device/emulator)
./gradlew :app:connectedDebugAndroidTest --no-daemon
```

### Android Studio
1. Clone this repository and open the `GeoPulse` root directory in Android Studio Ladybug / Meerkat+ (JDK 17 configured via toolchain).
2. Wait for Gradle sync to complete.
3. Select the **`app`** run configuration and click **Run** on a physical Android 8.0+ device or API 26–36 emulator.

---

## Verification, Policy Audit & Open-Source License

- **Test Suite & Visual Snapshots**: 61/61 automated tests passing (`0` failures, `0` skipped) across pure-JVM unit tests, `MockWebServer`, `MapSnapshotRendererTest`, Room Robolectric, Compose behavior, `lintDebug` (`0` errors), release R8 minification, and 23/23 Roborazzi golden screenshots across light, dark, `360dp` small phone, landscape, `1.5x` font scale, tablet, permission-denied recovery, and dual-image preview states. See [`docs/testing.md`](docs/testing.md).
- **Google Play Policy Compliance**: Automated audit verified zero `Critical` findings, explicit prominent disclosure language, user-initiated foreground service controls, and opt-in-only device diagnostics. See [`docs/play_policy_compliance_report.md`](docs/play_policy_compliance_report.md).
- **Open-Source License**: GeoPulse is released under the permissive [**Apache License, Version 2.0**](LICENSE) — anyone is free to use, modify, fork, and distribute it.
- **Third-Party Libraries & Attributions**: Complete dependency versions, repositories, and open-source licenses are listed in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).
