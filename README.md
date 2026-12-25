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
- **Offline Coordinate Card Image Generator (`AndroidCoordinateCardRenderer`)**:
  - Renders a crisp **`1200×630` PNG** coordinate snapshot card on-device (`CoordinateCardRenderer`) showing cardinal and signed decimal coordinates, live radar range/heading plot, breadcrumb trail, accuracy, speed, altitude, and timestamp — zero third-party image APIs required.
  - One-tap **Image Card** modal preview on Dashboard, Live Map, and History events with **Share Image** (`FileProvider`), **Save Photo** (`MediaStore` to `Pictures/GeoPulse`), and **Copy Coordinates**.
- **Modular Encrypted Integrations**:
  - **Telegram Bot**: Sends the `1200×630` PNG coordinate card via `sendPhoto` (with inline **Open in Google Maps** keyboard button), customizable caption, plus optional native `sendLocation` map pin (or text-only `sendMessage` if image mode is toggled off).
  - **Discord Webhook**: Sends `multipart/form-data` embeds with `attachment://geopulse-coordinates.png` embedded inside the Discord card alongside cardinal coordinates, tabular telemetry fields, and Maps link.
  - **Slack Incoming Webhook**: Delivers rich Slack Block Kit coordinate cards with structured multi-column telemetry fields and an **Open in Google Maps** action button.
  - **Generic HTTPS Webhook**: Sends normalized JSON telemetry (`GenericWebhookPayload`) with optional bearer/custom headers and opt-in base64 PNG card fields.
  - **Email (SMTP)**: Delivers TLS-encrypted HTML reports with the PNG card embedded inline (`cid:geopulse-card`) and attached (`geopulse-coordinates.png`) via Eclipse Angus / Jakarta Mail.
  - **MQTT v3.1.1 Broker**: Publishes lean JSON payloads (with opt-in base64 PNG card fields) to a configured TLS/TCP broker topic via Eclipse Paho MQTTv3.
  - **Per-Destination Controls**: Encrypted storage (`AndroidKeystoreTinkCipher` + DataStore), per-destination **Include Coordinate Card Image** toggle, on/off toggle, **Test** ping button, custom `{{lat}}`/`{{lon}}`/`{{accuracy}}`/`{{speed}}`/`{{altitude}}`/`{{battery}}`/`{{time}}`/`{{maps_url}}` template editor, movement/speed event filters, and exponential backoff retries (`1s -> 4s -> 16s`).
- **Privacy & Policy Controls**:
  - Upfront **Prominent Disclosure** screen before accessing location, explaining external destination forwarding and background operation (`when the app is closed or not in use`).
  - Explicit **Master Tracking Kill Switch** under *Settings -> Permissions & Privacy* that immediately terminates any active tracking session.
  - **Device Battery Percentage Opt-In**: Excluded by default (`includeBatteryTelemetry = false`); never read from `BatteryManager` or included in outbound payloads or generated image cards unless explicitly enabled in Settings.
  - **Automatic Secret Redaction (`SecretRedactor`)**: Strips Telegram bot tokens, Discord/Slack webhook tokens, query tokens, bearer credentials, and user/password metadata from diagnostic logs and `toString()` output.
  - **Encrypted Storage & Disabled Cloud Backup**: `android:allowBackup="false"` alongside strict backup/device-transfer exclusion rules.
- **Material 3 Design System**:
  - Generous Google-inspired spacing (`20dp` outer gutters and card padding, `24dp` section gaps, calm divider-grouped rows, stadium-pill buttons, responsive `760dp` tablet measure) paired with GeoPulse's Midnight Navy + Electric Cyan palette and optional **Material You Dynamic Color** (Android 12+).
  - Typography powered by **Inter** and tabular **JetBrains Mono** (`tnum` aligned numeric telemetry).
  - Strictly vector iconography: uniform 2dp-stroke **Lucide v1.96.0** icons + official SVG brand marks for Telegram, Discord, and Slack (zero emojis).
  - Minimal geometric Google-style launcher icon & splash screen branding, full Compose accessibility labels, reduced-motion support (`LocalReducedMotion`), and verified responsive tablet & `1.5x` font-scale layouts.

---

## Screen Showcase

| Onboarding & Disclosure | Dashboard (Light) | Coordinate Card Preview |
| :---: | :---: | :---: |
| ![Onboarding Light](docs/screenshots/01_onboarding_light.png) | ![Dashboard Light](docs/screenshots/02_dashboard_active_light.png) | ![Coordinate Card Sheet](docs/screenshots/16_coordinate_card_sheet.png) |

| Live Telemetry Radar (Dark) | Integrations | Event History & Delivery Status |
| :---: | :---: | :---: |
| ![Live Map Dark](docs/screenshots/12_live_map_dark.png) | ![Integrations Light](docs/screenshots/04_integrations_light.png) | ![History Light](docs/screenshots/05_history_light.png) |

| Periodic Schedules | Settings | Permissions & Privacy |
| :---: | :---: | :---: |
| ![Schedules Light](docs/screenshots/06_schedules_light.png) | ![Settings Light](docs/screenshots/07_settings_light.png) | ![Privacy Light](docs/screenshots/08_privacy_light.png) |

| Diagnostics | About & Licenses | Tablet Responsive Layout |
| :---: | :---: | :---: |
| ![Diagnostics Light](docs/screenshots/09_diagnostics_light.png) | ![About Light](docs/screenshots/10_about_light.png) | ![Dashboard Tablet](docs/screenshots/15_dashboard_tablet.png) |

---

## Architecture & Tech Stack

- **Pattern**: Clean MVVM with unidirectional `StateFlow` / shared one-shot events (`SharedFlow`).
- **UI & Navigation**: Jetpack Compose (Material 3) + AndroidX **Navigation 3** (`TopLevelBackStack`, `NavDisplay`, `entryDecorators`) + Navigation SplashScreen (`core-splashscreen`).
- **Dependency Injection**: Dagger **Hilt** + `HiltWorkerFactory` (`AppModule` & `BindingsModule`).
- **Persistence**:
  - **Room** (`GeoPulseDatabase` — 3 tables: `location_events`, `delivery_records`, `diagnostic_logs`).
  - **DataStore Preferences + Google Tink (`AndroidKeystoreTinkCipher`)** for settings, saved schedules, and encrypted destination secrets.
- **Networking & Media**: Retrofit 2.11 + OkHttp 4.12 (`MultipartBody`) + Kotlinx Serialization, `AndroidCoordinateCardRenderer` (Canvas/Bitmap PNG), Eclipse Paho MQTTv3, Jakarta Mail / Eclipse Angus Mail, and Android `NetworkSecurityConfig` (`cleartextTrafficPermitted="false"`).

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

### 1. Optional Google Maps API Key
Google Maps Compose activates automatically when a Maps SDK for Android API key is supplied; otherwise, **Live Map** cleanly renders the interactive **Live Telemetry Radar** view (with coordinates, bearing vector, accuracy circle, trail history, Image Card generator, and Pause/Stop controls) with no crashes or blank map tiles.

Add your key to `local.properties` in the project root (see [`.env.example`](.env.example)):

```properties
MAPS_API_KEY=your_google_maps_android_api_key_here
```

Or pass it via environment variable before building:

```bash
export MAPS_API_KEY="your_google_maps_android_api_key_here"
```

### 2. In-App Destination Setup
Never hardcode destination secrets in source control. Configure destinations inside **Routes (Integrations) -> Add Integration** and use the built-in **Test** button:

1. **Telegram Bot**: Create a bot with `@BotFather` to obtain `Bot Token`, send a message to your bot/group, look up your numeric `Chat ID` (e.g., via `getUpdates`), choose whether to send the PNG coordinate card (`sendPhoto`), and optionally enable native `sendLocation` map pin messages.
2. **Discord Webhook**: In your Discord channel, open **Edit Channel -> Integrations -> Webhooks -> New Webhook**, copy the `https://discord.com/api/webhooks/...` URL, and paste it into GeoPulse. Coordinate card images embed inline via multipart upload.
3. **Slack Webhook**: Create an Incoming Webhook app in Slack and paste the `https://hooks.slack.com/services/...` URL for structured Block Kit coordinate cards.
4. **Generic HTTPS Webhook**: Provide any HTTPS ingestion endpoint plus optional Bearer token, custom header (`Name: Value`), and opt-in base64 PNG card fields.
5. **Email (SMTP)**: Enter SMTP host (TLS/STARTTLS port `587` or SMTPS port `465`), username, app password, sender address, and recipient email address.
6. **MQTT Broker**: Enter `ssl://host:8883` (or `tcp://host:1883`), topic (e.g. `geopulse/device/location`), QoS, and optional credentials.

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

# Run all 40 local unit, Room, MockWebServer, Coordinate Card, Compose behavior, and Roborazzi tests
./gradlew :app:testDebugUnitTest --no-daemon

# Run Android Lint verification
./gradlew :app:lintDebug --no-daemon

# Run on-device instrumentation tests (requires booted device/emulator)
./gradlew :app:connectedDebugAndroidTest --no-daemon
```

### Android Studio
1. Clone this repository and open the `GeoPulse` root directory in Android Studio Ladybug / Meerkat+ (JDK 17 configured via toolchain).
2. Wait for Gradle sync to complete.
3. Select the **`app`** run configuration and click **Run** on a physical Android 12+ device or API 31–36 emulator.

---

## Verification, Policy Audit & Open-Source License

- **Test Suite & Visual Snapshots**: 40/40 automated tests passing (`0` failures, `0` skipped), `lintDebug` passing (`0` errors), release R8 minification passing, and 16/16 Roborazzi screenshots audited across light, dark, `1.5x` font scale, tablet layouts, and Coordinate Card preview sheet. See [`docs/testing.md`](docs/testing.md).
- **Google Play Policy Compliance**: Automated audit verified zero `Critical` findings, explicit prominent disclosure language, user-initiated foreground service controls, and opt-in-only device diagnostics. See [`docs/play_policy_compliance_report.md`](docs/play_policy_compliance_report.md).
- **Open-Source License**: GeoPulse is released under the permissive [**Apache License, Version 2.0**](LICENSE) — anyone is free to use, modify, fork, and distribute it.
- **Third-Party Libraries & Attributions**: Complete dependency versions, repositories, and open-source licenses are listed in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).
