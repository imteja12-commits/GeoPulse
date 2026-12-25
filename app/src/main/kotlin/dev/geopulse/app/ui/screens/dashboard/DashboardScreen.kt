package dev.geopulse.app.ui.screens.dashboard

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.CoordinateCardPreviewSheet
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoDestructiveButton
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoMetricTile
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTextActionButton
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.components.TrackingPulseIndicator
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    onOpenSchedules: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(PermissionHelper.readSnapshot(context)) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }
    var pendingActionAfterPerm by remember { mutableStateOf<(() -> Unit)?>(null) }
    var coordinateCardPreview by remember { mutableStateOf<Pair<LocationSample, List<LocationSample>>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionHelper.readSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = PermissionHelper.readSnapshot(context)
        pendingActionAfterPerm?.invoke()
        pendingActionAfterPerm = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        snapshot = PermissionHelper.readSnapshot(context)
        if (granted) {
            if (PermissionHelper.notificationPermission != null && !snapshot.hasPostNotifications) {
                notificationLauncher.launch(PermissionHelper.notificationPermission)
            } else {
                pendingActionAfterPerm?.invoke()
                pendingActionAfterPerm = null
            }
        } else {
            pendingActionAfterPerm = null
            showPermissionDeniedDialog = true
        }
    }

    if (showStopConfirm) {
        GeoConfirmDialog(
            title = "Stop Location Tracking?",
            message = "GeoPulse will immediately stop listening for GPS updates and dismiss the foreground tracking notification.",
            confirmText = "Stop Tracking",
            iconRes = GeoIcons.Stop,
            destructive = true,
            onConfirm = {
                showStopConfirm = false
                viewModel.stopTracking()
            },
            onDismiss = { showStopConfirm = false },
        )
    }

    if (showPermissionDeniedDialog) {
        GeoConfirmDialog(
            title = "Location Permission Needed",
            message = "GeoPulse needs location permission to capture your GPS coordinates. Open App Settings to enable location access.",
            confirmText = "Open Settings",
            iconRes = GeoIcons.Privacy,
            onConfirm = {
                showPermissionDeniedDialog = false
                PermissionHelper.openAppSettings(context)
            },
            onDismiss = { showPermissionDeniedDialog = false },
        )
    }

    coordinateCardPreview?.let { (cardSample, cardTrail) ->
        CoordinateCardPreviewSheet(
            sample = cardSample,
            mode = if (uiState.trackingState.status == TrackingStatus.TRACKING) TriggerMode.PERIODIC else TriggerMode.ONE_TIME,
            trail = cardTrail,
            includeBatteryInCard = uiState.config.includeBatteryTelemetry,
            onShowMessage = onShowMessage,
            onDismiss = { coordinateCardPreview = null },
        )
    }

    DashboardContent(
        uiState = uiState,
        permissionSnapshot = snapshot,
        onStartTracking = {
            if (snapshot.hasForegroundLocation) {
                viewModel.startTracking()
            } else {
                pendingActionAfterPerm = { viewModel.startTracking() }
                permissionLauncher.launch(PermissionHelper.foregroundPermissions)
            }
        },
        onOneTimeLocation = {
            if (snapshot.hasForegroundLocation) {
                viewModel.sendOneTimeLocation()
            } else {
                pendingActionAfterPerm = { viewModel.sendOneTimeLocation() }
                permissionLauncher.launch(PermissionHelper.foregroundPermissions)
            }
        },
        onPauseTracking = viewModel::pauseTracking,
        onResumeTracking = viewModel::resumeTracking,
        onStopTracking = { showStopConfirm = true },
        onOpenSchedules = onOpenSchedules,
        onOpenIntegrations = onOpenIntegrations,
        onOpenPrivacy = onOpenPrivacy,
        onGrantPermission = { permissionLauncher.launch(PermissionHelper.foregroundPermissions) },
        onOpenLocationSettings = { PermissionHelper.openLocationSettings(context) },
        onOpenCoordinateCard = { sample, trail -> coordinateCardPreview = sample to trail },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardContent(
    uiState: DashboardUiState,
    permissionSnapshot: PermissionStatusSnapshot,
    onStartTracking: () -> Unit,
    onOneTimeLocation: () -> Unit,
    onPauseTracking: () -> Unit,
    onResumeTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onGrantPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
    previewNowMillis: Long? = null,
    onOpenCoordinateCard: (LocationSample, List<LocationSample>) -> Unit = { _, _ -> },
) {
    val tracking = uiState.trackingState
    val semantic = GeoPulseTheme.semanticColors
    var liveNowMillis by remember { mutableLongStateOf(previewNowMillis ?: System.currentTimeMillis()) }

    LaunchedEffect(tracking.status, tracking.nextUpdateAtMillis, previewNowMillis) {
        while (tracking.status == TrackingStatus.TRACKING && previewNowMillis == null) {
            liveNowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val nowMillis = previewNowMillis ?: liveNowMillis

    val nextUpdateLabel = remember(tracking.status, tracking.nextUpdateAtMillis, nowMillis) {
        val target = tracking.nextUpdateAtMillis
        when {
            tracking.status == TrackingStatus.PAUSED -> "Paused"
            tracking.status != TrackingStatus.TRACKING || target == null -> "—"
            else -> {
                val secs = ((target - nowMillis) / 1000L).coerceAtLeast(0L)
                val m = secs / 60L
                val s = secs % 60L
                if (m > 0) "${m}m ${s}s" else "${s}s"
            }
        }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                start = GeoSpacing.screenHorizontal,
                top = GeoSpacing.screenVertical,
                end = GeoSpacing.screenHorizontal,
                bottom = 80.dp + navBarBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            if (!permissionSnapshot.hasForegroundLocation || !permissionSnapshot.isDeviceLocationEnabled) {
                item {
                    GeoCard(
                        containerColor = semantic.warningContainer,
                        borderColor = semantic.warning.copy(alpha = 0.35f),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GeoVectorIcon(
                                resId = GeoIcons.Warning,
                                contentDescription = null,
                                size = 20.dp,
                                tint = semantic.onWarningContainer,
                            )
                            Spacer(modifier = Modifier.width(GeoSpacing.sm))
                            Text(
                                text = if (!permissionSnapshot.hasForegroundLocation) {
                                    "Location permission required"
                                } else {
                                    "Device GPS is turned off"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.onWarningContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        Text(
                            text = if (!permissionSnapshot.hasForegroundLocation) {
                                "Grant location access so GeoPulse can retrieve GPS coordinates when you press Start or send a one-time ping."
                            } else {
                                "Enable device location services in Android settings to receive GPS fixes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onWarningContainer,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        GeoOutlinedButton(
                            text = if (!permissionSnapshot.hasForegroundLocation) "Grant Location" else "Open Location Settings",
                            onClick = if (!permissionSnapshot.hasForegroundLocation) onGrantPermission else onOpenLocationSettings,
                            iconRes = GeoIcons.Location,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Hero System Status Card
            item {
                GeoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentPadding = PaddingValues(
                        horizontal = GeoSpacing.cardPadding,
                        vertical = 16.dp,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackingPulseIndicator(
                                active = tracking.status == TrackingStatus.TRACKING,
                                paused = tracking.status == TrackingStatus.PAUSED,
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tracking Status",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AnimatedContent(
                                    targetState = tracking.status,
                                    label = "trackingStatusLabel",
                                ) { status ->
                                    val label = when (status) {
                                        TrackingStatus.IDLE -> "Off — Ready"
                                        TrackingStatus.ONE_TIME_FETCHING -> "Acquiring Fix…"
                                        TrackingStatus.TRACKING -> "Tracking Active"
                                        TrackingStatus.PAUSED -> "Paused"
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(GeoSpacing.xs))

                        val (badgeLabel, badgeTone, badgeIcon) = when (tracking.status) {
                            TrackingStatus.TRACKING -> Triple("Active", StatusTone.SUCCESS, GeoIcons.GpsSignal)
                            TrackingStatus.PAUSED -> Triple("Paused", StatusTone.WARNING, GeoIcons.Pause)
                            TrackingStatus.ONE_TIME_FETCHING -> Triple("Locating", StatusTone.INFO, GeoIcons.Refresh)
                            TrackingStatus.IDLE -> Triple("Off", StatusTone.NEUTRAL, GeoIcons.Security)
                        }
                        GeoStatusBadge(label = badgeLabel, tone = badgeTone, iconRes = badgeIcon)
                    }

                    Spacer(modifier = Modifier.height(GeoSpacing.lg))

                    val sample = tracking.lastSample
                    if (sample != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Last Known Coordinates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            GeoTextActionButton(
                                text = "Image Card",
                                onClick = { onOpenCoordinateCard(sample, tracking.trail) },
                                iconRes = GeoIcons.Image,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Text(
                            text = "${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}",
                            style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        val isLargeScale = LocalDensity.current.fontScale >= 1.3f
                        if (isLargeScale) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                maxItemsInEachRow = 2,
                            ) {
                                GeoMetricTile(
                                    label = "Acc.",
                                    value = "±${"%.1f".format(Locale.US, sample.accuracyMeters)} m",
                                    iconRes = GeoIcons.Crosshair,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoMetricTile(
                                    label = "Speed",
                                    value = "${"%.1f".format(Locale.US, sample.speedKmh)} km/h",
                                    iconRes = GeoIcons.NavigationArrow,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoMetricTile(
                                    label = "Next",
                                    value = nextUpdateLabel,
                                    iconRes = GeoIcons.Clock,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GeoMetricTile(
                                    label = "Acc.",
                                    value = "±${"%.1f".format(Locale.US, sample.accuracyMeters)} m",
                                    iconRes = GeoIcons.Crosshair,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoMetricTile(
                                    label = "Speed",
                                    value = "${"%.1f".format(Locale.US, sample.speedKmh)} km/h",
                                    iconRes = GeoIcons.NavigationArrow,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoMetricTile(
                                    label = "Next",
                                    value = nextUpdateLabel,
                                    iconRes = GeoIcons.Clock,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.sm))
                        Text(
                            text = "Updated ${TemplateFormatter.formatTimestamp(sample.timestampMillis)}" +
                                (tracking.lastDeliverySummary?.let { " • $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "No coordinates captured yet. Tap Start Tracking or send a one-time GPS ping.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        Text(
                            text = "Next update: $nextUpdateLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (!tracking.lastErrorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(GeoSpacing.sm))
                        GeoStatusBadge(
                            label = tracking.lastErrorMessage,
                            tone = StatusTone.ERROR,
                            iconRes = GeoIcons.Error,
                        )
                    }

                    Spacer(modifier = Modifier.height(GeoSpacing.lg))

                    // Primary Tracking Controls
                    when (tracking.status) {
                        TrackingStatus.IDLE, TrackingStatus.ONE_TIME_FETCHING -> {
                            GeoPrimaryButton(
                                text = "Start Tracking",
                                onClick = onStartTracking,
                                iconRes = GeoIcons.Play,
                                enabled = uiState.config.trackingMasterEnabled,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(GeoSpacing.sm))
                            GeoTonalButton(
                                text = "Send One-Time Fix",
                                onClick = onOneTimeLocation,
                                iconRes = GeoIcons.Target,
                                loading = uiState.isSendingOneTime || tracking.status == TrackingStatus.ONE_TIME_FETCHING,
                                enabled = uiState.config.trackingMasterEnabled,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TrackingStatus.TRACKING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                            ) {
                                GeoTonalButton(
                                    text = "Pause",
                                    onClick = onPauseTracking,
                                    iconRes = GeoIcons.Pause,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoDestructiveButton(
                                    text = "Stop",
                                    onClick = onStopTracking,
                                    iconRes = GeoIcons.Stop,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        TrackingStatus.PAUSED -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                            ) {
                                GeoPrimaryButton(
                                    text = "Resume",
                                    onClick = onResumeTracking,
                                    iconRes = GeoIcons.Play,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoDestructiveButton(
                                    text = "Stop",
                                    onClick = onStopTracking,
                                    iconRes = GeoIcons.Stop,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Schedule Summary Card
            item {
                GeoSectionHeader(
                    title = "Periodic Schedule",
                    subtitle = "Foreground update interval & filters",
                    action = {
                        GeoTextActionButton(
                            text = "Configure",
                            onClick = onOpenSchedules,
                            iconRes = GeoIcons.Sliders,
                        )
                    },
                )
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard(onClick = onOpenSchedules) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            GeoVectorIcon(
                                resId = GeoIcons.Clock,
                                contentDescription = null,
                                size = 22.dp,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Every ${uiState.config.intervalMinutes} min",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append(if (uiState.config.highAccuracy) "High accuracy GPS" else "Balanced power")
                                        if (uiState.config.minDistanceMeters > 0f) {
                                            append(" • Min ${uiState.config.minDistanceMeters.toInt()} m")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(GeoSpacing.sm))
                        GeoStatusBadge(
                            label = if (uiState.config.periodicEnabled) "Scheduled" else "Manual",
                            tone = if (uiState.config.periodicEnabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                        )
                    }
                }
            }

            // Integrations Connectivity Overview (clean grouped rows without nested boxed borders)
            item {
                GeoSectionHeader(
                    title = "Integrations",
                    subtitle = "${uiState.destinations.count { it.enabled }} active destination(s)",
                    action = {
                        GeoTextActionButton(
                            text = "Manage",
                            onClick = onOpenIntegrations,
                            iconRes = GeoIcons.Integrations,
                        )
                    },
                )
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                if (uiState.destinations.isEmpty()) {
                    GeoCard {
                        Text(
                            text = "No integrations configured yet. Add Telegram, Discord, Slack, Webhook, Email, or MQTT to forward your location.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        GeoTonalButton(
                            text = "Add Integration",
                            onClick = onOpenIntegrations,
                            iconRes = GeoIcons.Plus,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    GeoCard(contentPadding = PaddingValues(vertical = GeoSpacing.xs)) {
                        uiState.destinations.forEachIndexed { index, dest ->
                            DestinationSummaryRow(
                                destination = dest,
                                onClick = onOpenIntegrations,
                            )
                            if (index < uiState.destinations.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                )
                            }
                        }
                    }
                }
            }

            // Privacy Footer Card
            item {
                GeoCard(onClick = onOpenPrivacy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            GeoVectorIcon(
                                resId = GeoIcons.Privacy,
                                contentDescription = null,
                                size = 20.dp,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Consent & Privacy Controls",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "No data leaves your device without your explicit action.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(GeoSpacing.xs))
                        GeoVectorIcon(
                            resId = GeoIcons.ChevronRight,
                            contentDescription = "Open Privacy Settings",
                            size = 18.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationSummaryRow(
    destination: Destination,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = GeoSpacing.cardPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            DestinationIconBadge(
                type = destination.type,
                containerSize = 40.dp,
                iconSize = 20.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = destination.config.maskedEndpoint(),
                    style = GeoPulseTheme.telemetryTypography.codeSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        GeoStatusBadge(
            label = if (destination.enabled) "Configured" else "Off",
            tone = if (destination.enabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            iconRes = if (destination.enabled) GeoIcons.Success else null,
        )
    }
}
