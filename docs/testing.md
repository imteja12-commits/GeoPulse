# GeoPulse Testing & Verification Strategy

GeoPulse uses a multi-layer automated verification suite designed to validate telemetry logic, encryption/redaction boundaries, coordinate image rendering, network retries, persistence, accessibility, Play policy disclosures, release shrinking, and UI regressions across form factors.

## Test Pyramid

### 1. Fast Pure-JVM Logic, Crypto & Network Tests
- [`TemplateFormatterAndFilterTest`](../app/src/test/kotlin/dev/geopulse/app/TemplateFormatterAndFilterTest.kt) — 4 tests verifying placeholder substitution (`{{lat}}`, `{{lon}}`, `{{accuracy}}`, `{{speed}}`, `{{altitude}}`, `{{battery}}`, `{{maps_url}}`), Haversine distance filtering, minimum speed thresholds, and one-time filter bypass.
- [`SecretRedactorAndDestinationTest`](../app/src/test/kotlin/dev/geopulse/app/SecretRedactorAndDestinationTest.kt) — 3 tests verifying log scrubbing of Telegram bot tokens, Discord/Slack webhook tokens, generic URLs, and bearer headers, plus `Destination.toString()` redaction and input validation rules.
- [`DestinationDispatcherMockServerTest`](../app/src/test/kotlin/dev/geopulse/app/DestinationDispatcherMockServerTest.kt) — 6 tests using OkHttp `MockWebServer` to verify Telegram `sendMessage` and `sendPhoto` + `sendLocation` multipart payloads, Discord multipart embeds referencing `attachment://geopulse-coordinates.png`, Slack rich Block Kit cards, Generic Webhook base64 PNG payloads with exponential backoff retries on HTTP `500`/`503`, fail-fast handling on HTTP `401`, and sanitized diagnostic logging.
- [`ViewModelsUnitTest`](../app/src/test/kotlin/dev/geopulse/app/ViewModelsUnitTest.kt) — 4 coroutine tests covering `DashboardViewModel`, `HistoryViewModel`, `IntegrationsViewModel`, `OnboardingViewModel`, and `SettingsViewModel` state transitions, search/filter updates, explicit disclosure consent state, and master kill switch stopping active tracking.

### 2. Local Persistence, Media & Robolectric UI Behavior Tests
- [`RoomDatabaseRobolectricTest`](../app/src/test/kotlin/dev/geopulse/app/RoomDatabaseRobolectricTest.kt) — validates in-memory `GeoPulseDatabase` event insertion, delivery record relations, cascade/clear operations, and diagnostic log queries on Android SDK 35 via Robolectric.
- [`CoordinateCardRendererTest`](../app/src/test/kotlin/dev/geopulse/app/CoordinateCardRendererTest.kt) — 2 native Robolectric graphics & MIME tests validating genuine `1200×630` PNG encoding of `AndroidCoordinateCardRenderer` and `EmailSmtpSender` HTML `cid:geopulse-card` + PNG attachment construction.
- [`GeoPulseUiBehaviorTest`](../app/src/test/kotlin/dev/geopulse/app/GeoPulseUiBehaviorTest.kt) — 4 Compose UI tests verifying onboarding prominent disclosure and permission CTA, dashboard tracking & Image Card actions, integrations toggle/test callbacks, and history filter chips + search input.

### 3. Visual Regression & Design System Audit (Roborazzi)
- [`GeoPulseScreenshotTest`](../app/src/test/kotlin/dev/geopulse/app/GeoPulseScreenshotTest.kt) — 16 isolated Compose snapshot tests rendering every screen and the Coordinate Card preview sheet to PNG under [`docs/screenshots/`](screenshots/):
  - Light mode (`w411dp-h891dp`): Onboarding, Dashboard Active, Live Map Radar, Integrations, History, Schedules, Settings, Permissions & Privacy, Diagnostics, About, and Coordinate Card Sheet (`1200×630` PNG preview).
  - Dark mode (`w411dp-h891dp`): Dashboard Active, Live Map Radar, Integrations.
  - Accessibility (`1.5x` font scale): Dashboard responsive multi-row metric layout and single-line bottom navigation bar.
  - Tablet (`w900dp-h1000dp`): Centered responsive Dashboard tablet layout.

### 4. On-Device Instrumented Tests
- [`GeoPulseInstrumentedTest`](../app/src/androidTest/kotlin/dev/geopulse/app/GeoPulseInstrumentedTest.kt) with [`HiltTestRunner`](../app/src/androidTest/kotlin/dev/geopulse/app/HiltTestRunner.kt) — end-to-end Android instrumentation entry point verifying real Hilt injection and activity launch on device/emulator.

## Commands

```bash
# Run all 40 local unit, Room Robolectric, Coordinate Card, Compose behavior, and Roborazzi tests
./gradlew :app:testDebugUnitTest --no-daemon

# Re-record golden screenshots after intentional UI updates
./gradlew :app:recordRoborazziDebug --no-daemon

# Verify static analysis (Android Lint) and release shrinking/R8 optimization
./gradlew :app:lintDebug :app:assembleRelease --no-daemon

# Run Android instrumentation tests on a connected device or booted emulator
./gradlew :app:connectedDebugAndroidTest --no-daemon
```
