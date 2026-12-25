package dev.geopulse.app.ui.screens.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.CoordinateCardPreviewSheet
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoLoadingView
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoOutlinedTextField
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale

@Composable
fun HistoryScreen(
    onStartTrackingFromEmpty: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedEvent by remember { mutableStateOf<LocationEventWithDeliveries?>(null) }
    var cardPreviewEvent by remember { mutableStateOf<LocationEventWithDeliveries?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        GeoConfirmDialog(
            title = "Clear Event History?",
            message = "Delete all recorded location events and delivery logs from this device?",
            confirmText = "Clear All",
            iconRes = GeoIcons.Delete,
            destructive = true,
            onConfirm = {
                showClearConfirm = false
                viewModel.clearHistory()
                onShowMessage("Location history cleared.")
            },
            onDismiss = { showClearConfirm = false },
        )
    }

    cardPreviewEvent?.let { previewTarget ->
        CoordinateCardPreviewSheet(
            sample = previewTarget.sample,
            mode = previewTarget.triggerMode,
            includeBatteryInCard = previewTarget.sample.batteryPercent != null,
            onShowMessage = onShowMessage,
            onDismiss = { cardPreviewEvent = null },
        )
    }

    selectedEvent?.let { event ->
        EventDetailDialog(
            event = event,
            onGenerateCardImage = {
                selectedEvent = null
                cardPreviewEvent = event
            },
            onCopyCoordinates = {
                val coords = "${"%.6f".format(Locale.US, event.sample.latitude)}, ${"%.6f".format(Locale.US, event.sample.longitude)}"
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Coordinates", coords))
                onShowMessage("Coordinates copied to clipboard.")
            },
            onShareLocation = {
                val shareText = "GeoPulse Location (${TemplateFormatter.formatTimestamp(event.sample.timestampMillis)}): ${event.sample.googleMapsUrl}"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "Share Location"))
            },
            onDismiss = { selectedEvent = null },
        )
    }

    HistoryContent(
        uiState = uiState,
        onFilterSelected = viewModel::setFilter,
        onSearchChanged = viewModel::setSearchQuery,
        onSelectEvent = { selectedEvent = it },
        onClearHistory = { showClearConfirm = true },
        onStartTracking = onStartTrackingFromEmpty,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryContent(
    uiState: HistoryUiState,
    onFilterSelected: (HistoryFilter) -> Unit,
    onSearchChanged: (String) -> Unit,
    onSelectEvent: (LocationEventWithDeliveries) -> Unit,
    onClearHistory: () -> Unit,
    onStartTracking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        Column(modifier = responsiveModifier) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                ) {
                    GeoOutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChanged,
                        label = "Search history",
                        placeholder = "Coordinates, destination, status…",
                        leadingIconRes = GeoIcons.Search,
                        modifier = Modifier.weight(1f),
                    )
                    if (uiState.events.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            GeoVectorIcon(
                                resId = GeoIcons.Delete,
                                contentDescription = "Clear event history",
                                size = 20.dp,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                    items(HistoryFilter.entries) { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(filter.label) },
                            shape = CircleShape,
                            leadingIcon = if (uiState.selectedFilter == filter) {
                                { GeoVectorIcon(resId = GeoIcons.Check, contentDescription = null, size = 16.dp) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            when {
                uiState.isLoading -> GeoLoadingView(message = "Loading tracking events…")
                uiState.events.isEmpty() -> {
                    GeoEmptyStateView(
                        iconRes = GeoIcons.Route,
                        title = "No tracking events yet",
                        description = "Start periodic tracking or send a one-time fix from the Dashboard to log GPS coordinates and delivery status.",
                        actionText = "Go to Dashboard",
                        actionIconRes = GeoIcons.Dashboard,
                        onAction = onStartTracking,
                    )
                }
                else -> {
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = GeoSpacing.screenHorizontal,
                            top = GeoSpacing.sm,
                            end = GeoSpacing.screenHorizontal,
                            bottom = 80.dp + navBarBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
                    ) {
                        items(uiState.events, key = { it.id }) { event ->
                            GeoCard(onClick = { onSelectEvent(event) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = TemplateFormatter.formatTimestamp(event.sample.timestampMillis),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    GeoStatusBadge(
                                        label = when (event.triggerMode) {
                                            TriggerMode.ONE_TIME -> "One-Time"
                                            TriggerMode.PERIODIC -> "Periodic"
                                            TriggerMode.SCHEDULED_WINDOW -> "Scheduled"
                                        },
                                        tone = StatusTone.INFO,
                                    )
                                }

                                Spacer(modifier = Modifier.height(GeoSpacing.xs))

                                Text(
                                    text = "${"%.6f".format(Locale.US, event.sample.latitude)}, ${"%.6f".format(Locale.US, event.sample.longitude)}",
                                    style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Accuracy ±${"%.1f".format(Locale.US, event.sample.accuracyMeters)}m • Speed ${"%.1f".format(Locale.US, event.sample.speedKmh)} km/h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                if (event.deliveries.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                    ) {
                                        event.deliveries.forEach { delivery ->
                                            val (tone, icon) = when (delivery.status) {
                                                DeliveryStatus.SUCCESS -> StatusTone.SUCCESS to GeoIcons.Success
                                                DeliveryStatus.FAILED -> StatusTone.ERROR to GeoIcons.Error
                                                DeliveryStatus.RETRYING -> StatusTone.WARNING to GeoIcons.Clock
                                                DeliveryStatus.SKIPPED_FILTER -> StatusTone.NEUTRAL to GeoIcons.Filter
                                            }
                                            GeoStatusBadge(
                                                label = delivery.destinationName,
                                                tone = tone,
                                                iconRes = icon,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(GeoSpacing.md))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDetailDialog(
    event: LocationEventWithDeliveries,
    onGenerateCardImage: () -> Unit,
    onCopyCoordinates: () -> Unit,
    onShareLocation: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Location Event #${event.id}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                Text(
                    text = TemplateFormatter.formatTimestamp(event.sample.timestampMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${"%.6f".format(Locale.US, event.sample.latitude)}, ${"%.6f".format(Locale.US, event.sample.longitude)}",
                    style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                )
                Text(
                    text = "Accuracy: ±${"%.1f".format(Locale.US, event.sample.accuracyMeters)} m\n" +
                        "Altitude: ${event.sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "N/A"}\n" +
                        "Speed: ${"%.1f".format(Locale.US, event.sample.speedKmh)} km/h\n" +
                        "Provider: ${event.sample.provider}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                GeoPrimaryButton(
                    text = "Generate Image Card",
                    onClick = onGenerateCardImage,
                    iconRes = GeoIcons.Image,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                ) {
                    GeoOutlinedButton(
                        text = "Copy",
                        onClick = onCopyCoordinates,
                        iconRes = GeoIcons.Copy,
                        modifier = Modifier.weight(1f),
                    )
                    GeoOutlinedButton(
                        text = "Share",
                        onClick = onShareLocation,
                        iconRes = GeoIcons.Share,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (event.deliveries.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Text(
                        text = "Destination Deliveries",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    event.deliveries.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DestinationIconBadge(
                                type = d.destinationType,
                                containerSize = 36.dp,
                                iconSize = 18.dp,
                            )
                            Spacer(modifier = Modifier.width(GeoSpacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${d.destinationName} (${d.attemptCount} try)",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = d.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            GeoVectorIcon(
                                resId = when (d.status) {
                                    DeliveryStatus.SUCCESS -> GeoIcons.Success
                                    DeliveryStatus.FAILED -> GeoIcons.Error
                                    DeliveryStatus.RETRYING -> GeoIcons.Clock
                                    DeliveryStatus.SKIPPED_FILTER -> GeoIcons.Filter
                                },
                                contentDescription = d.status.name,
                                size = 18.dp,
                                tint = when (d.status) {
                                    DeliveryStatus.SUCCESS -> GeoPulseTheme.semanticColors.success
                                    DeliveryStatus.FAILED -> GeoPulseTheme.semanticColors.danger
                                    DeliveryStatus.RETRYING -> GeoPulseTheme.semanticColors.warning
                                    DeliveryStatus.SKIPPED_FILTER -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Close")
            }
        },
    )
}
