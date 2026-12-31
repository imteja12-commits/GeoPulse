# GeoPulse Testing & Verification Strategy

GeoPulse uses a multi-layer automated verification suite designed to validate telemetry logic, encryption/redaction boundaries, dual coordinate & static map image rendering, network retries, persistence, accessibility, Play policy disclosures, release shrinking, and UI regressions across form factors.

## Test Pyramid

### 1. Fast Pure-JVM Logic, Crypto & Network Tests
- [`TemplateFormatterAndFilterTest`](../app/src/test/kotlin/dev/geopulse/app/TemplateFormatterAndFilterTest.kt) — 4 tests verifying placeholder substitution (`{{lat}}`, `{{lon}}`, `{{accuracy}}`, `{{speed}}`, `{{altitude}}`, `{{battery}}`, `{{maps_url}}`), Haversine distance filtering, minimum speed thresholds, and one-time filter bypass.
- [`SecretRedactorAndDestinationTest`](../app/src/test/kotlin/dev/geopulse/app/SecretRedactorAndDestinationTest.kt) — verifies log scrubbing of Telegram bot tokens, Discord/Slack webhook tokens, Google Static Maps `AIza...` / `key=`, Mapbox `pk.*/sk.*` / `access_token=`, generic URLs, and bearer headers, plus `Destination.toString()` / `MapSnapshotConfig.toString()` redaction and input validation rules.
- [`MapSnapshotRendererTest`](../app/src/test/kotlin/dev/geopulse/app/MapSnapshotRendererTest.kt) — 4 tests verifying Google Static Maps (`scale=2`, `markers=color:0x22D3EE`) & Mapbox Static (`pin-l+22d3ee`) URL construction, disclosure consent gating, per-fix in-memory LRU caching, and `1s -> 4s -> 16s` exponential backoff with redacted diagnostic logs.
- [`DestinationDispatcherMockServerTest`](../app/src/test/kotlin/dev/geopulse/app/DestinationDispatcherMockServerTest.kt) — 10 OkHttp `MockWebServer` + MIME/MQTT tests covering single-card and dual-image mode (`sendMediaGroup` album with `geopulse-coordinates.png` + `geopulse-map.png`, Discord 2-embed + `files[0..1]`, Slack Block Kit, Generic Webhook `cardImageBase64` + `mapImageBase64`, Email inline `cid:geopulse-card` + `cid:geopulse-map`, and MQTT `card_image_b64` + `map_card_b64`), exponential backoff, and HTTP 401 fail-fast.
- [`ViewModelsUnitTest`](../app/src/test/kotlin/dev/geopulse/app/ViewModelsUnitTest.kt) — 4 coroutine tests covering `DashboardViewModel`, `HistoryViewModel`, `IntegrationsViewModel`, `OnboardingViewModel`, and `SettingsViewModel` state transitions, search/filter updates, explicit disclosure consent state, and master kill switch stopping active tracking.

### 2. Local Persistence, Media & Robolectric UI Behavior Tests
- [`RoomDatabaseRobolectricTest`](../app/src/test/kotlin/dev/geopulse/app/RoomDatabaseRobolectricTest.kt) — validates in-memory `GeoPulseDatabase` event insertion, delivery record relations, cascade/clear operations, and diagnostic log queries on Android SDK 35 via Robolectric.
- [`CoordinateCardRendererTest`](../app/src/test/kotlin/dev/geopulse/app/CoordinateCardRendererTest.kt) — 2 native Robolectric graphics & MIME tests validating genuine `1200×630` PNG encoding of `AndroidCoordinateCardRenderer` (Apple-minimal white `#FFFFFF` surface + bundled Inter/JetBrains Mono fonts) and `EmailSmtpSender` HTML `cid:geopulse-card` + PNG attachment construction.
- [`GeoPulseUiBehaviorTest`](../app/src/test/kotlin/dev/geopulse/app/GeoPulseUiBehaviorTest.kt) — 10 Compose UI tests verifying onboarding prominent disclosure, dashboard tracking & Image Card actions (`"—"` unavailable metric handling), live map permission-denied recovery, integrations toggle/test callbacks, separated Location & Delivery History tabs, 2-page Coordinate & Map pager switching (`Share Image` per active page), `1.5x` font-scale telemetry strip, and `>= 48dp` interactive touch-target heights.

### 3. Visual Regression & Design System Audit (Roborazzi)
- [`GeoPulseScreenshotTest`](../app/src/test/kotlin/dev/geopulse/app/GeoPulseScreenshotTest.kt) — 23 isolated Compose snapshot tests rendering every screen and dual-image sheet state to PNG under [`docs/screenshots/`](screenshots/):
  - Light mode (`w411dp-h891dp`): Onboarding, Dashboard Active, Live Map Radar, Integrations, History, Schedules, Settings (with Map Snapshot row), Permissions & Privacy, Diagnostics, About v2.1.0 (Midnight Navy icon, What's New, clickable 2-line licenses), Coordinate Card Page 1 (`geopulse-coordinates.png`), Satellite Map Page 2 Ready, and Satellite Map Page 2 Disabled Hint.
  - Dark mode (`w411dp-h891dp`): Onboarding Dark, Dashboard Active, Live Map Radar, Live Map Permission Denied, Integrations, and History Dark.
  - Accessibility (`1.5x` font scale) & Responsive Form Factors: `360dp` small phone Dashboard, Landscape Dashboard, `1.5x` font-scale Dashboard, and Tablet (`w900dp-h1000dp`) responsive Dashboard layout.

### 4. On-Device Instrumented Tests
- [`GeoPulseInstrumentedTest`](../app/src/androidTest/kotlin/dev/geopulse/app/GeoPulseInstrumentedTest.kt) with [`HiltTestRunner`](../app/src/androidTest/kotlin/dev/geopulse/app/HiltTestRunner.kt) — end-to-end Android instrumentation entry point verifying real Hilt injection and activity launch on device/emulator.

## Commands

```bash
# Run all 61 local unit, Room Robolectric, MapSnapshot, Coordinate Card, Compose behavior, and Roborazzi verification tests
./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug --no-daemon

# Re-record golden screenshots after intentional UI updates
./gradlew :app:recordRoborazziDebug --no-daemon

# Verify static analysis (Android Lint) and release shrinking/R8 optimization
./gradlew :app:lintDebug :app:assembleRelease --no-daemon

# Run Android instrumentation tests on a connected device or booted emulator
./gradlew :app:connectedDebugAndroidTest --no-daemon
```
