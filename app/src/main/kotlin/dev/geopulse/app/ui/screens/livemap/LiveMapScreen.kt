package dev.geopulse.app.ui.screens.livemap

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.CoordinateCardPreviewSheet
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoDestructiveButton
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoMetricTile
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.theme.CyanPulse400
import dev.geopulse.app.ui.theme.CyanPulse500
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveMapScreen(
    onShowMessage: (String) -> Unit,
    viewModel: LiveMapViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var permSnapshot by remember { mutableStateOf(PermissionHelper.readSnapshot(context)) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showCoordinateCard by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permSnapshot = PermissionHelper.readSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        permSnapshot = PermissionHelper.readSnapshot(context)
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!granted) {
            showPermissionDialog = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    if (showStopConfirm) {
        GeoConfirmDialog(
            title = "Stop Tracking?",
            message = "Stop active foreground location updates and clear the live session trail?",
            confirmText = "Stop",
            iconRes = GeoIcons.Stop,
            destructive = true,
            onConfirm = {
                showStopConfirm = false
                viewModel.stopTracking()
            },
            onDismiss = { showStopConfirm = false },
        )
    }

    if (showPermissionDialog) {
        GeoConfirmDialog(
            title = "Location Permission Denied",
            message = "Live Map needs foreground location access to display your GPS fix and accuracy circle. Enable Location in App Settings.",
            confirmText = "Open Settings",
            iconRes = GeoIcons.Privacy,
            onConfirm = {
                showPermissionDialog = false
                PermissionHelper.openAppSettings(context)
            },
            onDismiss = { showPermissionDialog = false },
        )
    }

    val activeSample = uiState.trackingState.lastSample
    if (showCoordinateCard && activeSample != null) {
        CoordinateCardPreviewSheet(
            sample = activeSample,
            mode = if (uiState.trackingState.status == TrackingStatus.TRACKING) TriggerMode.PERIODIC else TriggerMode.ONE_TIME,
            trail = uiState.trackingState.trail,
            onShowMessage = onShowMessage,
            onDismiss = { showCoordinateCard = false },
        )
    }

    LiveMapContent(
        uiState = uiState,
        onPingNow = {
            if (permSnapshot.hasForegroundLocation) {
                viewModel.pingNow()
            } else {
                permissionLauncher.launch(PermissionHelper.foregroundPermissions)
            }
        },
        onStart = {
            if (permSnapshot.hasForegroundLocation) {
                viewModel.startTracking()
            } else {
                permissionLauncher.launch(PermissionHelper.foregroundPermissions)
            }
        },
        onPause = viewModel::pauseTracking,
        onResume = viewModel::resumeTracking,
        onStop = { showStopConfirm = true },
        hasLocationPermission = permSnapshot.hasForegroundLocation,
        onGrantPermission = { permissionLauncher.launch(PermissionHelper.foregroundPermissions) },
        onOpenAppSettings = { PermissionHelper.openAppSettings(context) },
        onOpenCoordinateCard = { showCoordinateCard = true },
        onRecenteredNotice = { onShowMessage("Map recentered on latest fix.") },
    )
}

@Composable
fun LiveMapContent(
    uiState: LiveMapUiState,
    onPingNow: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    hasLocationPermission: Boolean = true,
    onGrantPermission: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onOpenCoordinateCard: () -> Unit = {},
    onRecenteredNotice: () -> Unit = {},
) {
    val tracking = uiState.trackingState
    val sample = if (hasLocationPermission) tracking.lastSample else null
    val canRenderGoogleMap = hasLocationPermission && uiState.isMapsConfigured && uiState.isPlayServicesAvailable
    var recenterTrigger by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        if (canRenderGoogleMap) {
            GoogleMapsLiveCanvas(
                sample = sample,
                trail = tracking.trail,
                recenterTrigger = recenterTrigger,
                isDarkTheme = GeoPulseTheme.isDark,
            )
        } else {
            TelemetryRadarCanvas(
                sample = sample,
                trail = if (hasLocationPermission) tracking.trail else emptyList(),
                status = if (hasLocationPermission) tracking.status else TrackingStatus.IDLE,
                mapsConfigured = uiState.isMapsConfigured,
                playServicesAvailable = uiState.isPlayServicesAvailable,
                hasLocationPermission = hasLocationPermission,
            )
        }

        // Top floating status & controls bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = GeoSpacing.maxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (statusText, tone, iconRes) = when {
                !hasLocationPermission -> Triple("Permission Needed", StatusTone.WARNING, GeoIcons.Privacy)
                tracking.status == TrackingStatus.TRACKING -> Triple("Live Tracking", StatusTone.SUCCESS, GeoIcons.GpsSignal)
                tracking.status == TrackingStatus.PAUSED -> Triple("Tracking Paused", StatusTone.WARNING, GeoIcons.Pause)
                tracking.status == TrackingStatus.ONE_TIME_FETCHING || uiState.isPinging -> Triple("Acquiring GPS…", StatusTone.INFO, GeoIcons.Refresh)
                else -> Triple("Map Ready", StatusTone.NEUTRAL, GeoIcons.Satellite)
            }
            GeoStatusBadge(label = statusText, tone = tone, iconRes = iconRes)

            if (hasLocationPermission) {
                Row(horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                    if (sample != null) {
                        MapOverlayIconButton(
                            onClick = onOpenCoordinateCard,
                            iconRes = GeoIcons.Image,
                            contentDescription = "Generate coordinate image card",
                        )
                        MapOverlayIconButton(
                            onClick = {
                                recenterTrigger += 1
                                onRecenteredNotice()
                            },
                            iconRes = GeoIcons.Target,
                            contentDescription = "Recenter map on current location",
                        )
                    }
                    MapOverlayIconButton(
                        onClick = onPingNow,
                        enabled = !uiState.isPinging,
                        loading = uiState.isPinging,
                        iconRes = GeoIcons.Refresh,
                        contentDescription = "Refresh current GPS position",
                    )
                }
            }
        }

        // Floating Bottom Telemetry / Permission Sheet
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = GeoSpacing.maxContentWidth)
                .fillMaxWidth()
                .padding(GeoSpacing.screenHorizontal),
            shape = RoundedCornerShape(GeoRadius.card),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(GeoSpacing.cardPadding),
            ) {
                if (!hasLocationPermission) {
                    Text(
                        text = "Location permission required",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                    Text(
                        text = "Grant location access to plot your real-time GPS coordinates, accuracy radius, and movement trail.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        GeoPrimaryButton(
                            text = "Grant Location",
                            onClick = onGrantPermission,
                            iconRes = GeoIcons.Location,
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedButton(
                            text = "Settings",
                            onClick = onOpenAppSettings,
                            iconRes = GeoIcons.ExternalLink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    if (sample != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Current Coordinates",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}",
                                    style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.width(GeoSpacing.sm))
                            GeoStatusBadge(
                                label = sample.provider.uppercase(Locale.US),
                                tone = StatusTone.INFO,
                                iconRes = GeoIcons.Satellite,
                            )
                        }

                        Spacer(modifier = Modifier.height(GeoSpacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                        ) {
                            GeoMetricTile(
                                label = "Accuracy",
                                value = "±${"%.1f".format(Locale.US, sample.accuracyMeters)} m",
                                iconRes = GeoIcons.Crosshair,
                                modifier = Modifier.weight(1f),
                            )
                            GeoMetricTile(
                                label = "Altitude",
                                value = sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "—",
                                iconRes = GeoIcons.Location,
                                modifier = Modifier.weight(1f),
                            )
                            GeoMetricTile(
                                label = "Speed",
                                value = sample.speedMetersPerSecond?.let {
                                    "${"%.1f".format(Locale.US, sample.speedKmh)} km/h"
                                } ?: "—",
                                iconRes = GeoIcons.NavigationArrow,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(GeoSpacing.sm))
                        Text(
                            text = "Fix time: ${TemplateFormatter.formatTimestamp(sample.timestampMillis)}" +
                                (sample.bearingDegrees?.let { " • Bearing ${it.toInt()}°" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (uiState.isPinging || tracking.status == TrackingStatus.ONE_TIME_FETCHING) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Column {
                                Text(
                                    text = "Acquiring GPS Fix…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Waiting for satellite and network location lock.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No GPS Fix Captured Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Text(
                            text = "Tap Ping GPS or Start Tracking to lock onto your current coordinates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(GeoSpacing.md))

                    when (tracking.status) {
                        TrackingStatus.TRACKING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                            ) {
                                GeoTonalButton(
                                    text = "Pause",
                                    onClick = onPause,
                                    iconRes = GeoIcons.Pause,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoDestructiveButton(
                                    text = "Stop",
                                    onClick = onStop,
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
                                    onClick = onResume,
                                    iconRes = GeoIcons.Play,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoDestructiveButton(
                                    text = "Stop",
                                    onClick = onStop,
                                    iconRes = GeoIcons.Stop,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                            ) {
                                GeoPrimaryButton(
                                    text = "Start Tracking",
                                    onClick = onStart,
                                    iconRes = GeoIcons.Play,
                                    modifier = Modifier.weight(1f),
                                )
                                GeoTonalButton(
                                    text = "Ping GPS",
                                    onClick = onPingNow,
                                    iconRes = GeoIcons.Target,
                                    loading = uiState.isPinging,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapOverlayIconButton(
    onClick: () -> Unit,
    @androidx.annotation.DrawableRes iconRes: Int,
    contentDescription: String,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(GeoRadius.control),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
    ) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled && !loading,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                GeoVectorIcon(
                    resId = iconRes,
                    contentDescription = contentDescription,
                    size = 20.dp,
                )
            }
        }
    }
}

@Composable
private fun GoogleMapsLiveCanvas(
    sample: LocationSample?,
    trail: List<LocationSample>,
    recenterTrigger: Int,
    isDarkTheme: Boolean,
) {
    val neutralWorld = LatLng(0.0, 0.0)
    val currentLatLng = sample?.let { LatLng(it.latitude, it.longitude) } ?: neutralWorld
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(currentLatLng, if (sample != null) 16f else 2f)
    }

    LaunchedEffect(sample?.timestampMillis, recenterTrigger) {
        if (sample != null) {
            cameraState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(sample.latitude, sample.longitude), 16f),
            )
        }
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraState,
        mapColorScheme = if (isDarkTheme) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
        properties = MapProperties(isMyLocationEnabled = false),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            compassEnabled = true,
            myLocationButtonEnabled = false,
        ),
    ) {
        if (sample != null) {
            val pos = LatLng(sample.latitude, sample.longitude)
            val markerState = remember { MarkerState(position = pos) }
            LaunchedEffect(pos) {
                markerState.position = pos
            }
            Marker(
                state = markerState,
                title = "GeoPulse Position",
                snippet = "±${sample.accuracyMeters.toInt()}m accuracy",
            )
            Circle(
                center = pos,
                radius = sample.accuracyMeters.toDouble().coerceAtLeast(5.0),
                fillColor = CyanPulse500.copy(alpha = 0.16f),
                strokeColor = CyanPulse500,
                strokeWidth = 3f,
            )
        }
        if (trail.size >= 2) {
            Polyline(
                points = trail.map { LatLng(it.latitude, it.longitude) },
                color = CyanPulse400,
                width = 8f,
            )
        }
    }
}

@Composable
private fun TelemetryRadarCanvas(
    sample: LocationSample?,
    trail: List<LocationSample>,
    status: TrackingStatus,
    mapsConfigured: Boolean,
    playServicesAvailable: Boolean,
    hasLocationPermission: Boolean,
) {
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val accentColor = MaterialTheme.colorScheme.primary
    val trailColor = GeoPulseTheme.semanticColors.success

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.43f
            val maxR = size.minDimension * 0.33f

            val step = 48.dp.toPx()
            var x = (cx % step)
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = (cy % step)
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            listOf(0.33f, 0.66f, 1.0f).forEach { factor ->
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f),
                    radius = maxR * factor,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            if (sample != null) {
                if (trail.size >= 2) {
                    val scalePerDeg = 120_000f
                    val path = Path()
                    trail.forEachIndexed { idx, pt ->
                        val dx = ((pt.longitude - sample.longitude) * scalePerDeg).toFloat()
                        val dy = (-(pt.latitude - sample.latitude) * scalePerDeg).toFloat()
                        val px = (cx + dx).coerceIn(24f, size.width - 24f)
                        val py = (cy + dy).coerceIn(24f, size.height * 0.68f)
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path = path, color = trailColor, style = Stroke(width = 3.dp.toPx()))
                }

                val accPx = (sample.accuracyMeters.coerceIn(8f, 80f) / 80f) * (maxR * 0.48f)
                drawCircle(
                    color = accentColor.copy(alpha = 0.16f),
                    radius = accPx,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.65f),
                    radius = accPx,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
                sample.bearingDegrees?.let { bearing ->
                    val rad = Math.toRadians((bearing - 90f).toDouble())
                    val tip = Offset(
                        x = cx + (maxR * 0.28f * cos(rad)).toFloat(),
                        y = cy + (maxR * 0.28f * sin(rad)).toFloat(),
                    )
                    drawLine(color = accentColor, start = Offset(cx, cy), end = tip, strokeWidth = 3.dp.toPx())
                }
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = if (status == TrackingStatus.TRACKING) trailColor else accentColor,
                    radius = 5.5.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }
        }

        if (hasLocationPermission) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = GeoSpacing.maxContentWidth)
                    .padding(top = 72.dp, start = GeoSpacing.screenHorizontal, end = GeoSpacing.screenHorizontal),
                shape = RoundedCornerShape(GeoRadius.tile),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = GeoSpacing.sm, vertical = GeoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeoVectorIcon(
                        resId = GeoIcons.Info,
                        contentDescription = null,
                        size = 16.dp,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(GeoSpacing.xs))
                    Text(
                        text = when {
                            !mapsConfigured -> "Telemetry radar fallback active (Google Maps key not configured in this build)."
                            !playServicesAvailable -> "Telemetry radar fallback active (Google Play Services Maps unavailable)."
                            else -> "Telemetry radar active."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
