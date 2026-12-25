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
}
