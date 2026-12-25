package dev.geopulse.app.ui.screens.livemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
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
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoDestructiveButton
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoMetricTile
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.CyanPulse400
import dev.geopulse.app.ui.theme.CyanPulse500
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveMapScreen(
    onShowMessage: (String) -> Unit,
    viewModel: LiveMapViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showStopConfirm by remember { mutableStateOf(false) }
    var showCoordinateCard by remember { mutableStateOf(false) }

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
        onPingNow = viewModel::pingNow,
        onStart = viewModel::startTracking,
        onPause = viewModel::pauseTracking,
        onResume = viewModel::resumeTracking,
        onStop = { showStopConfirm = true },
        onOpenCoordinateCard = { showCoordinateCard = true },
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
    onOpenCoordinateCard: () -> Unit = {},
) {
    val tracking = uiState.trackingState
    val sample = tracking.lastSample
    val canRenderGoogleMap = uiState.isMapsConfigured && uiState.isPlayServicesAvailable

    Box(modifier = modifier.fillMaxSize()) {
        if (canRenderGoogleMap) {
            GoogleMapsLiveCanvas(
                sample = sample,
                trail = tracking.trail,
            )
        } else {
            TelemetryRadarCanvas(
                sample = sample,
                trail = tracking.trail,
                status = tracking.status,
                mapsConfigured = uiState.isMapsConfigured,
            )
        }

        // Top floating status & action pills
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = GeoSpacing.maxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (statusText, tone, iconRes) = when (tracking.status) {
                TrackingStatus.TRACKING -> Triple("Live Tracking", StatusTone.SUCCESS, GeoIcons.GpsSignal)
                TrackingStatus.PAUSED -> Triple("Tracking Paused", StatusTone.WARNING, GeoIcons.Pause)
                TrackingStatus.ONE_TIME_FETCHING -> Triple("Acquiring GPS…", StatusTone.INFO, GeoIcons.Refresh)
                TrackingStatus.IDLE -> Triple("Map Ready", StatusTone.NEUTRAL, GeoIcons.Satellite)
            }
            GeoStatusBadge(label = statusText, tone = tone, iconRes = iconRes)

            Row(horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                if (sample != null) {
                    FilledTonalIconButton(onClick = onOpenCoordinateCard) {
                        GeoVectorIcon(
                            resId = GeoIcons.Image,
                            contentDescription = "Generate coordinate image card",
                            size = 20.dp,
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = onPingNow,
                    enabled = !uiState.isPinging,
                ) {
                    GeoVectorIcon(
                        resId = GeoIcons.Crosshair,
                        contentDescription = "Refresh current GPS position",
                        size = 20.dp,
                    )
                }
            }
        }

        // Floating Bottom Telemetry Overlay Sheet
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = GeoSpacing.maxContentWidth)
                .fillMaxWidth()
                .padding(GeoSpacing.screenHorizontal),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            tonalElevation = 8.dp,
            shadowElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(GeoSpacing.cardPadding),
            ) {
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

                    Spacer(modifier = Modifier.height(GeoSpacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            value = "${"%.1f".format(Locale.US, sample.speedKmh)} km/h",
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
                } else {
                    Text(
                        text = "Waiting for GPS Fix",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.xs))
                    Text(
                        text = "Tap the crosshair icon or Start Tracking to center the map on your current location.",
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

@Composable
private fun GoogleMapsLiveCanvas(
    sample: LocationSample?,
    trail: List<LocationSample>,
) {
    val defaultLatLng = LatLng(37.4220936, -122.083922)
    val currentLatLng = sample?.let { LatLng(it.latitude, it.longitude) } ?: defaultLatLng
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(currentLatLng, if (sample != null) 16f else 12f)
    }

    LaunchedEffect(sample?.timestampMillis) {
        if (sample != null) {
            cameraState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(sample.latitude, sample.longitude), 16f),
            )
        }
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraState,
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
) {
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accentColor = MaterialTheme.colorScheme.primary
    val trailColor = GeoPulseTheme.semanticColors.success

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.40f
            val maxR = size.minDimension * 0.42f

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

            if (sample != null && trail.size >= 2) {
                val scalePerDeg = 120_000f
                val path = Path()
                trail.forEachIndexed { idx, pt ->
                    val dx = ((pt.longitude - sample.longitude) * scalePerDeg).toFloat()
                    val dy = (-(pt.latitude - sample.latitude) * scalePerDeg).toFloat()
                    val px = (cx + dx).coerceIn(24f, size.width - 24f)
                    val py = (cy + dy).coerceIn(24f, size.height * 0.72f)
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path = path, color = trailColor, style = Stroke(width = 3.dp.toPx()))
            }

            val accPx = ((sample?.accuracyMeters ?: 15f).coerceIn(8f, 80f) / 80f) * (maxR * 0.48f)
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
            sample?.bearingDegrees?.let { bearing ->
                val rad = Math.toRadians((bearing - 90f).toDouble())
                val tip = Offset(
                    x = cx + (maxR * 0.28f * cos(rad)).toFloat(),
                    y = cy + (maxR * 0.28f * sin(rad)).toFloat(),
                )
                drawLine(color = accentColor, start = Offset(cx, cy), end = tip, strokeWidth = 3.dp.toPx())
            }
            drawCircle(
                color = Color.White,
                radius = 10.dp.toPx(),
                center = Offset(cx, cy),
            )
            drawCircle(
                color = if (status == TrackingStatus.TRACKING) trailColor else accentColor,
                radius = 6.dp.toPx(),
                center = Offset(cx, cy),
            )
        }

        GeoCard(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = GeoSpacing.maxContentWidth)
                .padding(top = 72.dp, start = GeoSpacing.screenHorizontal, end = GeoSpacing.screenHorizontal),
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GeoVectorIcon(
                    resId = GeoIcons.Info,
                    contentDescription = null,
                    size = 18.dp,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(GeoSpacing.sm))
                Text(
                    text = if (!mapsConfigured) {
                        "Live Telemetry Radar active. Add MAPS_API_KEY in local.properties to enable Google Maps tiles."
                    } else {
                        "Live Telemetry Radar active (Google Play Services Maps unavailable on this device)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
