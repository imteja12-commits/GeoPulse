package dev.geopulse.app

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.sampleGps
import dev.geopulse.app.ui.components.CoordinateCardPreviewSheetContent
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.navigation.DashboardRoute
import dev.geopulse.app.ui.navigation.IntegrationsRoute
import dev.geopulse.app.ui.navigation.TOP_LEVEL_ROUTES
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.screens.dashboard.DashboardContent
import dev.geopulse.app.ui.screens.dashboard.DashboardUiState
import dev.geopulse.app.ui.screens.history.HistoryContent
import dev.geopulse.app.ui.screens.history.HistoryUiState
import dev.geopulse.app.ui.screens.integrations.IntegrationsContent
import dev.geopulse.app.ui.screens.integrations.IntegrationsUiState
import dev.geopulse.app.ui.screens.livemap.LiveMapContent
import dev.geopulse.app.ui.screens.livemap.LiveMapUiState
import dev.geopulse.app.ui.screens.onboarding.OnboardingContent
import dev.geopulse.app.ui.screens.schedules.SchedulesContent
import dev.geopulse.app.ui.screens.schedules.SchedulesUiState
import dev.geopulse.app.ui.screens.settings.AboutScreen
import dev.geopulse.app.ui.screens.settings.DiagnosticsContent
import dev.geopulse.app.ui.screens.settings.PrivacyPermissionsContent
import dev.geopulse.app.ui.screens.settings.SettingsHubContent
import dev.geopulse.app.ui.screens.settings.SettingsUiState
import dev.geopulse.app.ui.theme.GeoPulseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class GeoPulseScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val snapshotDir = "../docs/screenshots"
    private val fixedNowMillis = 1_766_592_000_000L

    private val grantedPerms = PermissionStatusSnapshot(
        hasFineLocation = true,
        hasCoarseLocation = true,
        hasBackgroundLocation = true,
        hasPostNotifications = true,
        isDeviceLocationEnabled = true,
    )

    private val sampleDestinations = listOf(
        Destination(
            id = "tg",
            name = "Field Ops Telegram",
            type = DestinationType.TELEGRAM,
            enabled = true,
            config = DestinationConfig.Telegram(botToken = "123:abc", chatId = "-1009988"),
            lastTestSuccess = true,
        ),
        Destination(
            id = "dc",
            name = "Team Discord",
            type = DestinationType.DISCORD,
            enabled = true,
            config = DestinationConfig.Discord(webhookUrl = "https://discord.com/api/webhooks/1/a"),
            lastTestSuccess = true,
        ),
        Destination(
            id = "sl",
            name = "Safety Slack",
            type = DestinationType.SLACK,
            enabled = true,
            config = DestinationConfig.Slack(webhookUrl = "https://hooks.slack.com/services/T/B/C"),
            lastTestSuccess = null,
        ),
        Destination(
            id = "wh",
            name = "Fleet Webhook",
            type = DestinationType.WEBHOOK,
            enabled = false,
            minDistanceMeters = 50f,
            config = DestinationConfig.GenericWebhook(url = "https://telemetry.example.com/ingest"),
        ),
        Destination(
            id = "mq",
            name = "Home MQTT",
            type = DestinationType.MQTT,
            enabled = true,
            config = DestinationConfig.Mqtt(brokerUrl = "ssl://broker.hivemq.com:8883", topic = "geopulse/phone"),
        ),
    )

    private val sampleTrail = listOf(
        sampleGps(37.4208, -122.0852, ts = 1_766_591_700_000L),
        sampleGps(37.4215, -122.0846, ts = 1_766_591_850_000L),
        sampleGps(37.422094, -122.083922, ts = 1_766_592_000_000L),
    )

    private val sampleHistory = listOf(
        LocationEventWithDeliveries(
            id = 12L,
            sample = sampleGps(),
            triggerMode = TriggerMode.PERIODIC,
            deliveries = listOf(
                DeliveryRecord(1, 12, "tg", "Telegram", DestinationType.TELEGRAM, DeliveryStatus.SUCCESS, 1, 200, "Delivered", 1_766_592_000_000L),
                DeliveryRecord(2, 12, "dc", "Discord", DestinationType.DISCORD, DeliveryStatus.SUCCESS, 1, 204, "Delivered", 1_766_592_000_000L),
                DeliveryRecord(3, 12, "wh", "Webhook", DestinationType.WEBHOOK, DeliveryStatus.FAILED, 3, 503, "Service unavailable", 1_766_592_000_000L),
            ),
        ),
        LocationEventWithDeliveries(
            id = 11L,
            sample = sampleGps(37.4215, -122.0846, accuracy = 8.0f, speedMps = 1.2f, ts = 1_766_591_700_000L),
            triggerMode = TriggerMode.ONE_TIME,
            deliveries = listOf(
                DeliveryRecord(4, 11, "tg", "Telegram", DestinationType.TELEGRAM, DeliveryStatus.SUCCESS, 1, 200, "Delivered", 1_766_591_700_000L),
            ),
        ),
    )

    @Test
    fun capture01_onboarding_light() = capture("01_onboarding_light", dark = false) {
        OnboardingContent(
            snapshot = grantedPerms.copy(hasBackgroundLocation = false),
            deniedBanner = false,
            onGrantLocation = {},
            onGrantNotifications = {},
            onGrantBackground = {},
            onOpenSettings = {},
            onContinue = {},
        )
    }

    @Test
    fun capture02_dashboard_active_light() = capture("02_dashboard_active_light", dark = false) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                        nextUpdateAtMillis = fixedNowMillis + 245_000L,
                        lastDeliverySummary = "Delivered to 3 destination(s)",
                    ),
                    config = TrackingConfig(periodicEnabled = true, intervalMinutes = 5),
                    destinations = sampleDestinations,
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    fun capture03_live_map_light() = capture("03_live_map_light", dark = false) {
        ChromeFrame(title = "Live Map", selectedIndex = 1) {
            LiveMapContent(
                uiState = LiveMapUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                    ),
                    isMapsConfigured = false,
                    isPlayServicesAvailable = true,
                ),
                onPingNow = {},
                onStart = {},
                onPause = {},
                onResume = {},
                onStop = {},
            )
        }
    }

    @Test
    fun capture04_integrations_light() = capture("04_integrations_light", dark = false) {
        ChromeFrame(title = "Integrations", selectedIndex = 2) {
            IntegrationsContent(
                uiState = IntegrationsUiState(destinations = sampleDestinations),
                onAddIntegration = {},
                onToggleDestination = { _, _ -> },
                onEditDestination = {},
                onTestDestination = {},
                onDeleteDestination = {},
            )
        }
    }

    @Test
    fun capture05_history_light() = capture("05_history_light", dark = false) {
        ChromeFrame(title = "History", selectedIndex = 3) {
            HistoryContent(
                uiState = HistoryUiState(events = sampleHistory, isLoading = false),
                onFilterSelected = {},
                onSearchChanged = {},
                onSelectEvent = {},
                onClearHistory = {},
                onStartTracking = {},
            )
        }
    }

    @Test
    fun capture06_schedules_light() = capture("06_schedules_light", dark = false) {
        ChromeFrame(title = "Schedules", selectedIndex = -1) {
            SchedulesContent(
                uiState = SchedulesUiState(
                    config = TrackingConfig(periodicEnabled = true, intervalMinutes = 15, minDistanceMeters = 25f),
                    schedules = listOf(
                        ScheduleItem("s1", "Field Patrol", 15, 25f, true, true, 1_000L),
                        ScheduleItem("s2", "Battery Saver", 60, 100f, false, false, 2_000L),
                    ),
                ),
                onSaveConfig = { _, _, _, _, _ -> },
                onOpenNewSchedule = {},
                onActivateSchedule = {},
                onToggleSchedule = { _, _ -> },
                onDeleteSchedule = {},
                previewBaseTimeMillis = fixedNowMillis,
            )
        }
    }

    @Test
    fun capture07_settings_light() = capture("07_settings_light", dark = false) {
        ChromeFrame(title = "Settings", selectedIndex = 4) {
            SettingsHubContent(
                uiState = SettingsUiState(config = TrackingConfig(themeMode = ThemeMode.LIGHT)),
                onThemeModeSelected = {},
                onDynamicColorChanged = {},
                onHighAccuracyChanged = {},
                onIncludeBatteryChanged = {},
                onOpenSchedules = {},
                onOpenPrivacy = {},
                onOpenDiagnostics = {},
                onOpenAbout = {},
            )
        }
    }

    @Test
    fun capture08_privacy_light() = capture("08_privacy_light", dark = false) {
        ChromeFrame(title = "Permissions & Privacy", selectedIndex = -1) {
            PrivacyPermissionsContent(
                trackingMasterEnabled = true,
                snapshot = grantedPerms,
                onToggleMasterTracking = {},
                onOpenAppSettings = {},
                onOpenLocationSettings = {},
            )
        }
    }

    @Test
    fun capture09_diagnostics_light() = capture("09_diagnostics_light", dark = false) {
        ChromeFrame(title = "Diagnostics", selectedIndex = -1) {
            DiagnosticsContent(
                uiState = SettingsUiState(
                    playServicesAvailable = true,
                    gpsEnabled = true,
                    mapsApiKeyConfigured = false,
                    destinationCount = 5,
                    diagnostics = listOf(
                        DiagnosticEntry(1, DiagnosticLevel.INFO, "LocationService", "Started user-initiated tracking (interval=5m).", 1_766_592_000_000L),
                        DiagnosticEntry(2, DiagnosticLevel.WARN, "Generic Webhook", "'Fleet Webhook' transient error (attempt 1/3): HTTP 503", 1_766_591_950_000L),
                    ),
                ),
                onFilterLevel = {},
                onClearLogs = {},
                onClearHistory = {},
                onResetApp = {},
            )
        }
    }

    @Test
    fun capture10_about_light() = capture("10_about_light", dark = false) {
        ChromeFrame(title = "About GeoPulse", selectedIndex = -1) {
            AboutScreen()
        }
    }

    @Test
    fun capture11_dashboard_active_dark() = capture("11_dashboard_active_dark", dark = true) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                        nextUpdateAtMillis = fixedNowMillis + 185_000L,
                        lastDeliverySummary = "Delivered to 3 destination(s)",
                    ),
                    config = TrackingConfig(periodicEnabled = true, intervalMinutes = 5),
                    destinations = sampleDestinations,
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    fun capture12_live_map_dark() = capture("12_live_map_dark", dark = true) {
        ChromeFrame(title = "Live Map", selectedIndex = 1) {
            LiveMapContent(
                uiState = LiveMapUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                    ),
                    isMapsConfigured = false,
                    isPlayServicesAvailable = true,
                ),
                onPingNow = {},
                onStart = {},
                onPause = {},
                onResume = {},
                onStop = {},
            )
        }
    }

    @Test
    fun capture13_integrations_dark() = capture("13_integrations_dark", dark = true) {
        ChromeFrame(title = "Integrations", selectedIndex = 2) {
            IntegrationsContent(
                uiState = IntegrationsUiState(destinations = sampleDestinations),
                onAddIntegration = {},
                onToggleDestination = { _, _ -> },
                onEditDestination = {},
                onTestDestination = {},
                onDeleteDestination = {},
            )
        }
    }

    @Test
    fun capture14_dashboard_fontscale_150() = capture("14_dashboard_fontscale_150", dark = false, fontScale = 1.5f) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(status = TrackingStatus.IDLE, lastSample = sampleGps()),
                    config = TrackingConfig(),
                    destinations = sampleDestinations.take(2),
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w900dp-h1000dp-xhdpi")
    fun capture15_dashboard_tablet() = capture("15_dashboard_tablet", dark = false) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                        nextUpdateAtMillis = fixedNowMillis + 245_000L,
                        lastDeliverySummary = "Delivered to 3 destination(s)",
                    ),
                    config = TrackingConfig(periodicEnabled = true, intervalMinutes = 5),
                    destinations = sampleDestinations,
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    fun capture16_coordinate_card_sheet() = capture("16_coordinate_card_sheet", dark = false) {
        val sample = sampleGps().copy(batteryPercent = null)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val card = AndroidCoordinateCardRenderer(context).renderCard(
            sample = sample,
            mode = TriggerMode.PERIODIC,
            trail = sampleTrail,
        )
        val bitmap = BitmapFactory.decodeByteArray(card.pngBytes, 0, card.pngBytes.size)!!.asImageBitmap()
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            CoordinateCardPreviewSheetContent(
                sample = sample,
                card = card,
                previewBitmap = bitmap,
                onShareCard = {},
                onSaveCard = {},
                onCopyCoordinates = {},
                onDismiss = {},
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
            )
        }
    }

    @Test
    fun capture17_coordinate_card_map_page_ready() = capture("17_coordinate_card_map_ready", dark = false) {
        val sample = sampleGps().copy(batteryPercent = null)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val card = AndroidCoordinateCardRenderer(context).renderCard(
            sample = sample,
            mode = TriggerMode.ONE_TIME,
        )
        val snapshotBitmap = BitmapFactory.decodeByteArray(card.pngBytes, 0, card.pngBytes.size)!!.asImageBitmap()
        val syntheticMapBitmap = renderSyntheticSatelliteMapBitmap()
        val mapBytes = java.io.ByteArrayOutputStream().use { bos ->
            syntheticMapBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bos)
            bos.toByteArray()
        }
        val mapCard = dev.geopulse.app.domain.location.CoordinateImageCard(
            pngBytes = mapBytes,
            width = 1200,
            height = 630,
            fileName = dev.geopulse.app.domain.location.CoordinateImageCard.MAP_FILENAME,
        )
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            CoordinateCardPreviewSheetContent(
                sample = sample,
                card = card,
                previewBitmap = snapshotBitmap,
                mapState = dev.geopulse.app.ui.components.MapPreviewState.Ready(mapCard),
                mapBitmap = syntheticMapBitmap.asImageBitmap(),
                initialPage = 1,
                onShareCard = {},
                onSaveCard = {},
                onCopyCoordinates = {},
                onDismiss = {},
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
            )
        }
    }

    @Test
    fun capture18_coordinate_card_map_disabled_hint() = capture("18_coordinate_card_map_disabled", dark = false) {
        val sample = sampleGps().copy(batteryPercent = null)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val card = AndroidCoordinateCardRenderer(context).renderCard(sample = sample)
        val snapshotBitmap = BitmapFactory.decodeByteArray(card.pngBytes, 0, card.pngBytes.size)!!.asImageBitmap()
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            CoordinateCardPreviewSheetContent(
                sample = sample,
                card = card,
                previewBitmap = snapshotBitmap,
                mapState = dev.geopulse.app.ui.components.MapPreviewState.Disabled(),
                initialPage = 1,
                onShareCard = {},
                onSaveCard = {},
                onCopyCoordinates = {},
                onDismiss = {},
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
            )
        }
    }

    private fun renderSyntheticSatelliteMapBitmap(): android.graphics.Bitmap {
        val bmp = android.graphics.Bitmap.createBitmap(1200, 630, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#182B24"))
        val roadPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#314940")
            strokeWidth = 14f
        }
        c.drawLine(0f, 180f, 1200f, 410f, roadPaint)
        c.drawLine(420f, 0f, 760f, 630f, roadPaint)
        c.drawLine(140f, 520f, 1080f, 110f, roadPaint.apply { strokeWidth = 8f })
        val radiusPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(60, 0, 180, 216)
        }
        c.drawCircle(600f, 315f, 88f, radiusPaint)
        c.drawCircle(
            600f,
            315f,
            88f,
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#00B4D8")
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 3f
            },
        )
        c.drawCircle(
            600f,
            315f,
            18f,
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor("#22D3EE")
            },
        )
        return bmp
    }

    private fun capture(
        name: String,
        dark: Boolean,
        fontScale: Float = 1.0f,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = fontScale),
            ) {
                GeoPulseTheme(
                    darkTheme = dark,
                    dynamicColor = false,
                    forceReducedMotion = true,
                ) {
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$snapshotDir/$name.png")
    }

    @Test
    fun capture19_history_dark() = capture("19_history_dark", dark = true) {
        ChromeFrame(title = "History", selectedIndex = 3) {
            HistoryContent(
                uiState = HistoryUiState(events = sampleHistory, isLoading = false),
                onFilterSelected = {},
                onSearchChanged = {},
                onSelectEvent = {},
                onClearHistory = {},
                onStartTracking = {},
            )
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
    fun capture20_dashboard_small_phone_360dp() = capture("20_dashboard_small_phone_360dp", dark = true) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.IDLE,
                        lastSample = sampleGps().copy(altitudeMeters = null, speedMetersPerSecond = null),
                    ),
                    config = TrackingConfig(),
                    destinations = sampleDestinations.take(2),
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w891dp-h411dp-xhdpi")
    fun capture21_dashboard_landscape() = capture("21_dashboard_landscape", dark = true) {
        ChromeFrame(title = "GeoPulse", selectedIndex = 0) {
            DashboardContent(
                uiState = DashboardUiState(
                    trackingState = TrackingState(
                        status = TrackingStatus.TRACKING,
                        lastSample = sampleGps(),
                        trail = sampleTrail,
                        nextUpdateAtMillis = fixedNowMillis + 245_000L,
                        lastDeliverySummary = "Delivered to 3 destination(s)",
                    ),
                    config = TrackingConfig(periodicEnabled = true, intervalMinutes = 5),
                    destinations = sampleDestinations.take(3),
                ),
                permissionSnapshot = grantedPerms,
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
                previewNowMillis = fixedNowMillis,
            )
        }
    }

    @Test
    fun capture22_live_map_denied_dark() = capture("22_live_map_denied_dark", dark = true) {
        ChromeFrame(title = "Live Map", selectedIndex = 1) {
            LiveMapContent(
                uiState = LiveMapUiState(
                    trackingState = TrackingState(status = TrackingStatus.IDLE),
                    isMapsConfigured = false,
                    isPlayServicesAvailable = true,
                ),
                hasLocationPermission = false,
                onPingNow = {},
                onStart = {},
                onPause = {},
                onResume = {},
                onStop = {},
            )
        }
    }

    @Test
    fun capture23_onboarding_dark() = capture("23_onboarding_dark", dark = true) {
        OnboardingContent(
            snapshot = grantedPerms.copy(
                hasFineLocation = false,
                hasCoarseLocation = false,
                hasBackgroundLocation = false,
            ),
            deniedBanner = false,
            onGrantLocation = {},
            onGrantNotifications = {},
            onGrantBackground = {},
            onOpenSettings = {},
            onContinue = {},
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ChromeFrame(
        title: String,
        selectedIndex: Int,
        content: @Composable () -> Unit,
    ) {
        Scaffold(
            topBar = {
                androidx.compose.foundation.layout.Column {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                        title = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                        },
                        navigationIcon = {
                            if (selectedIndex < 0) {
                                GeoVectorIcon(
                                    resId = GeoIcons.ArrowLeft,
                                    contentDescription = "Back",
                                    size = 20.dp,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        },
                    )
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    )
                }
            },
            bottomBar = {
                if (selectedIndex >= 0) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                        ) {
                            TOP_LEVEL_ROUTES.forEachIndexed { idx, route ->
                                val label = when (route) {
                                    DashboardRoute -> "Home"
                                    IntegrationsRoute -> "Routes"
                                    else -> route.title.replace("Live ", "")
                                }
                                NavigationBarItem(
                                    selected = idx == selectedIndex,
                                    onClick = {},
                                    colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    icon = { GeoVectorIcon(resId = route.iconRes, contentDescription = label, size = 22.dp) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                content()
            }
        }
    }
}
