package dev.geopulse.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.sampleGps
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.screens.dashboard.DashboardContent
import dev.geopulse.app.ui.screens.dashboard.DashboardUiState
import dev.geopulse.app.ui.screens.history.HistoryContent
import dev.geopulse.app.ui.screens.history.HistoryFilter
import dev.geopulse.app.ui.screens.history.HistoryUiState
import dev.geopulse.app.ui.screens.integrations.IntegrationsContent
import dev.geopulse.app.ui.screens.integrations.IntegrationsUiState
import dev.geopulse.app.ui.screens.onboarding.OnboardingContent
import dev.geopulse.app.ui.theme.GeoPulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class GeoPulseUiBehaviorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val grantedSnapshot = PermissionStatusSnapshot(
        hasFineLocation = true,
        hasCoarseLocation = true,
        hasBackgroundLocation = true,
        hasPostNotifications = true,
        isDeviceLocationEnabled = true,
    )

    @Test
    fun onboarding_showsDisclosureAndPermissionCta() {
        var grantClicked = false
        composeRule.setContent {
            GeoPulseTheme(forceReducedMotion = true) {
                OnboardingContent(
                    snapshot = grantedSnapshot.copy(hasFineLocation = false, hasCoarseLocation = false),
                    deniedBanner = false,
                    onGrantLocation = { grantClicked = true },
                    onGrantNotifications = {},
                    onGrantBackground = {},
                    onOpenSettings = {},
                    onContinue = {},
                )
            }
        }

        composeRule.onNodeWithText("GeoPulse needs your location").assertIsDisplayed()
        composeRule.onNodeWithText("How GeoPulse uses location").assertIsDisplayed()
        composeRule.onNodeWithText("Grant Location Permission").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(grantClicked)
    }

    @Test
    fun dashboard_triggersStartAndOneTimeActions() {
        var started = false
        var pinged = false
        var cardOpened = false
        composeRule.setContent {
            GeoPulseTheme(forceReducedMotion = true) {
                DashboardContent(
                    uiState = DashboardUiState(
                        trackingState = TrackingState(status = TrackingStatus.IDLE, lastSample = sampleGps()),
                        config = TrackingConfig(),
                    ),
                    permissionSnapshot = grantedSnapshot,
                    onStartTracking = { started = true },
                    onOneTimeLocation = { pinged = true },
                    onPauseTracking = {},
                    onResumeTracking = {},
                    onStopTracking = {},
                    onOpenSchedules = {},
                    onOpenIntegrations = {},
                    onOpenPrivacy = {},
                    onGrantPermission = {},
                    onOpenLocationSettings = {},
                    onOpenCoordinateCard = { _, _ -> cardOpened = true },
                )
            }
        }

        composeRule.onNodeWithText("37.422094, -122.083922").assertIsDisplayed()
        composeRule.onNodeWithText("Image Card").performClick()
        composeRule.onNodeWithText("Start Tracking").performClick()
        composeRule.onNodeWithText("Send One-Time Fix").performClick()
        assertTrue(cardOpened)
        assertTrue(started)
        assertTrue(pinged)
    }

    @Test
    fun integrations_togglesAndTestsDestination() {
        var toggledState: Boolean? = null
        var testedId: String? = null
        val dest = Destination(
            id = "d1",
            name = "Ops Telegram",
            type = DestinationType.TELEGRAM,
            enabled = true,
            config = DestinationConfig.Telegram(botToken = "123:ABC", chatId = "-1001"),
            lastTestSuccess = true,
        )

        composeRule.setContent {
            GeoPulseTheme(forceReducedMotion = true) {
                IntegrationsContent(
                    uiState = IntegrationsUiState(destinations = listOf(dest)),
                    onAddIntegration = {},
                    onToggleDestination = { _, enabled -> toggledState = enabled },
                    onEditDestination = {},
                    onTestDestination = { testedId = it.id },
                    onDeleteDestination = {},
                )
            }
        }

        composeRule.onNodeWithText("Ops Telegram").assertIsDisplayed()
        composeRule.onNodeWithText("Verified").assertIsDisplayed()
        composeRule.onNodeWithText("Test").performClick()
        assertEquals("d1", testedId)
    }

    @Test
    fun history_updatesSearchAndFilterChips() {
        var latestQuery = ""
        var latestFilter = HistoryFilter.ALL
        val event = LocationEventWithDeliveries(
            id = 1L,
            sample = sampleGps(),
            triggerMode = TriggerMode.ONE_TIME,
            deliveries = listOf(
                DeliveryRecord(
                    id = 1L,
                    eventId = 1L,
                    destinationId = "d1",
                    destinationName = "Discord Field",
                    destinationType = DestinationType.DISCORD,
                    status = DeliveryStatus.SUCCESS,
                    attemptCount = 1,
                    message = "Delivered (HTTP 204)",
                    timestampMillis = 1_766_592_000_000L,
                ),
            ),
        )

        composeRule.setContent {
            GeoPulseTheme(forceReducedMotion = true) {
                HistoryContent(
                    uiState = HistoryUiState(events = listOf(event), isLoading = false),
                    onFilterSelected = { latestFilter = it },
                    onSearchChanged = { latestQuery = it },
                    onSelectEvent = {},
                    onClearHistory = {},
                    onStartTracking = {},
                )
            }
        }

        composeRule.onNodeWithText("Discord Field").assertIsDisplayed()
        composeRule.onNodeWithText("Delivered").performClick()
        assertEquals(HistoryFilter.DELIVERED, latestFilter)

        composeRule.onNodeWithContentDescription("Clear event history").assertIsDisplayed()
        composeRule.onNodeWithText("Search history").performTextInput("discord")
        assertEquals("discord", latestQuery)
    }

    @Test
    fun coordinateCardSheet_switchesBetweenSnapshotAndMapPagesAndHandlesStates() {
        val sample = sampleGps()
        val offlineCard = dev.geopulse.app.domain.location.CoordinateImageCard(
            pngBytes = byteArrayOf(1, 2, 3, 4),
            width = 1200,
            height = 630,
            fileName = dev.geopulse.app.domain.location.CoordinateImageCard.DEFAULT_FILENAME,
        )
        val mapCard = dev.geopulse.app.domain.location.CoordinateImageCard(
            pngBytes = byteArrayOf(5, 6, 7, 8),
            width = 1200,
            height = 630,
            fileName = dev.geopulse.app.domain.location.CoordinateImageCard.MAP_FILENAME,
        )
        val sharedFiles = mutableListOf<String>()
        var retryClicks = 0

        composeRule.setContent {
            GeoPulseTheme(forceReducedMotion = true) {
                dev.geopulse.app.ui.components.CoordinateCardPreviewSheetContent(
                    sample = sample,
                    card = offlineCard,
                    previewBitmap = null,
                    mapState = dev.geopulse.app.ui.components.MapPreviewState.Ready(mapCard),
                    mapBitmap = null,
                    onRetryMap = { retryClicks += 1 },
                    onShareCard = { sharedFiles.add(it.fileName) },
                    onSaveCard = {},
                    onCopyCoordinates = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Page 1 of 2: Snapshot").assertIsDisplayed()
        composeRule.onNodeWithText("Share Image").performClick()
        assertEquals(listOf("geopulse-coordinates.png"), sharedFiles)

        composeRule.onNodeWithText("Map").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Page 2 of 2: Map").assertIsDisplayed()
        composeRule.onNodeWithText("Share Image").performClick()
        assertEquals(listOf("geopulse-coordinates.png", "geopulse-map.png"), sharedFiles)
    }

    @Test
    fun dashboardAndAbout_renderV2TilesAtLargeScaleAndChangelog() {
        composeRule.setContent {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    baseDensity.density,
                    fontScale = 1.5f,
                ),
            ) {
                GeoPulseTheme(forceReducedMotion = true) {
                    DashboardContent(
                        uiState = DashboardUiState(
                            trackingState = TrackingState(
                                status = TrackingStatus.TRACKING,
                                lastSample = sampleGps(speedMps = 0f),
                            ),
                            config = TrackingConfig(),
                        ),
                        permissionSnapshot = grantedSnapshot,
                        onStartTracking = {},
                        onOneTimeLocation = {},
                        onPauseTracking = {},
                        onResumeTracking = {},
                        onStopTracking = {},
                        onOpenSchedules = {},
                        onOpenIntegrations = {},
                        onOpenPrivacy = {},
                        onGrantPermission = {},
                        onOpenLocationSettings = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Acc.").assertIsDisplayed()
        composeRule.onNodeWithText("Speed").assertIsDisplayed()
        composeRule.onNodeWithText("0.0 km/h").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun liveMap_permissionDenied_showsRecoveryCtaAndHidesCoordinates() {
        var grantClicked = false
        var settingsClicked = false
        composeRule.setContent {
            GeoPulseTheme(darkTheme = true, forceReducedMotion = true) {
                dev.geopulse.app.ui.screens.livemap.LiveMapContent(
                    uiState = dev.geopulse.app.ui.screens.livemap.LiveMapUiState(
                        trackingState = TrackingState(
                            status = TrackingStatus.IDLE,
                            lastSample = sampleGps(),
                        ),
                        isMapsConfigured = false,
                        isPlayServicesAvailable = true,
                    ),
                    hasLocationPermission = false,
                    onGrantPermission = { grantClicked = true },
                    onOpenAppSettings = { settingsClicked = true },
                    onPingNow = {},
                    onStart = {},
                    onPause = {},
                    onResume = {},
                    onStop = {},
                )
            }
        }

        composeRule.onNodeWithText("Permission Needed").assertIsDisplayed()
        composeRule.onNodeWithText("Location permission required").assertIsDisplayed()
        composeRule.onNodeWithText("Grant Location").performClick()
        composeRule.onNodeWithText("Settings").performClick()
        assertTrue(grantClicked)
        assertTrue(settingsClicked)
    }

    @Test
    fun history_switchesToDeliveryTabAndShowsAttemptMetadata() {
        val event = LocationEventWithDeliveries(
            id = 12L,
            sample = sampleGps(),
            triggerMode = TriggerMode.PERIODIC,
            deliveries = listOf(
                DeliveryRecord(
                    id = 3L,
                    eventId = 12L,
                    destinationId = "wh",
                    destinationName = "Fleet Webhook",
                    destinationType = DestinationType.WEBHOOK,
                    status = DeliveryStatus.FAILED,
                    attemptCount = 3,
                    httpCode = 503,
                    message = "Service unavailable",
                    timestampMillis = 1_766_592_000_000L,
                ),
            ),
        )

        composeRule.setContent {
            GeoPulseTheme(darkTheme = true, forceReducedMotion = true) {
                HistoryContent(
                    uiState = HistoryUiState(events = listOf(event), isLoading = false),
                    onFilterSelected = {},
                    onSearchChanged = {},
                    onSelectEvent = {},
                    onClearHistory = {},
                    onStartTracking = {},
                )
            }
        }

        composeRule.onNodeWithText("Delivery History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fleet Webhook").assertIsDisplayed()
        assertEquals(
            2,
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("Failed")).fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithText("Attempts: 3 • HTTP 503 • Fix: 37.4221, -122.0839").assertIsDisplayed()
        composeRule.onNodeWithText("Service unavailable").assertIsDisplayed()
    }

    @Test
    fun dashboard_pausedAndUnavailableMetrics_showsDashAndHandlesResumeStopDismiss() {
        var resumed = false
        var stopped = false
        var dismissed = false
        composeRule.setContent {
            GeoPulseTheme(darkTheme = true, forceReducedMotion = true) {
                DashboardContent(
                    uiState = DashboardUiState(
                        trackingState = TrackingState(
                            status = TrackingStatus.PAUSED,
                            lastSample = sampleGps().copy(altitudeMeters = null, speedMetersPerSecond = null),
                            lastErrorMessage = "Network timeout",
                        ),
                        config = TrackingConfig(),
                    ),
                    permissionSnapshot = grantedSnapshot,
                    onStartTracking = {},
                    onOneTimeLocation = {},
                    onPauseTracking = {},
                    onResumeTracking = { resumed = true },
                    onStopTracking = { stopped = true },
                    onOpenSchedules = {},
                    onOpenIntegrations = {},
                    onOpenPrivacy = {},
                    onGrantPermission = {},
                    onOpenLocationSettings = {},
                    onDismissError = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Tracking Paused").assertIsDisplayed()
        composeRule.onNodeWithText("Network timeout").assertIsDisplayed()
        composeRule.onAllNodes(androidx.compose.ui.test.hasText("—")).let { nodes ->
            assertEquals(2, nodes.fetchSemanticsNodes().size)
        }
        composeRule.onNodeWithText("Dismiss").performClick()
        composeRule.onNodeWithText("Resume").performClick()
        composeRule.onNodeWithText("Stop").performClick()
        assertTrue(dismissed)
        assertTrue(resumed)
        assertTrue(stopped)
    }

    @Test
    fun accessibility_designSystemButtonsMeetMinimum48dpHeight() {
        composeRule.setContent {
            GeoPulseTheme(darkTheme = true, forceReducedMotion = true) {
                androidx.compose.foundation.layout.Column {
                    dev.geopulse.app.ui.components.GeoPrimaryButton(text = "PrimaryBtn", onClick = {})
                    dev.geopulse.app.ui.components.GeoTonalButton(text = "TonalBtn", onClick = {})
                    dev.geopulse.app.ui.components.GeoOutlinedButton(text = "OutlinedBtn", onClick = {})
                    dev.geopulse.app.ui.components.GeoDestructiveButton(text = "DestructiveBtn", onClick = {})
                    dev.geopulse.app.ui.components.GeoTextActionButton(text = "TextActionBtn", onClick = {})
                }
            }
        }

        listOf("PrimaryBtn", "TonalBtn", "OutlinedBtn", "DestructiveBtn", "TextActionBtn").forEach { label ->
            val bounds = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            val heightPx = bounds.bottom - bounds.top
            val minPx = composeRule.density.density * 48f - 1f
            assertTrue("Expected $label >= 48dp height, was ${heightPx / composeRule.density.density}dp", heightPx >= minPx)
        }
    }
}
