package dev.geopulse.app.ui.screens.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.CoordinateCardPreviewSheet
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoFilterChip
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoLoadingView
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSearchField
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale

enum class HistoryViewTab(val label: String) {
    LOCATION("Location History"),
    DELIVERY("Delivery History"),
}

enum class HistorySortOrder(val label: String) {
    NEWEST_FIRST("Newest first"),
    OLDEST_FIRST("Oldest first"),
    ACCURACY_OR_FAILURES("Priority / Accuracy"),
}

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
            message = "Permanently delete all recorded location fixes and delivery attempt logs from this device? This action cannot be undone.",
            confirmText = "Delete All History",
            iconRes = GeoIcons.Delete,
            destructive = true,
            onConfirm = {
                showClearConfirm = false
                viewModel.clearHistory()
                onShowMessage("Location and delivery history cleared.")
            },
            onDismiss = { showClearConfirm = false },
        )
    }

    cardPreviewEvent?.let { previewTarget ->
        CoordinateCardPreviewSheet(
            sample = previewTarget.sample,
            mode = previewTarget.triggerMode,
            trail = emptyList(),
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
    var activeTab by rememberSaveable { mutableStateOf(HistoryViewTab.LOCATION) }
    var sortOrder by rememberSaveable { mutableStateOf(HistorySortOrder.NEWEST_FIRST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val sortedEvents = remember(uiState.events, sortOrder) {
        when (sortOrder) {
            HistorySortOrder.NEWEST_FIRST -> uiState.events.sortedByDescending { it.sample.timestampMillis }
            HistorySortOrder.OLDEST_FIRST -> uiState.events.sortedBy { it.sample.timestampMillis }
            HistorySortOrder.ACCURACY_OR_FAILURES -> uiState.events.sortedBy { it.sample.accuracyMeters }
        }
    }

    val deliveryEntries = remember(uiState.events, uiState.selectedFilter, uiState.searchQuery, sortOrder) {
        val query = uiState.searchQuery.trim().lowercase(Locale.US)
        val flat = uiState.events.flatMap { event ->
            event.deliveries.map { delivery -> event to delivery }
        }.filter { (event, delivery) ->
            val matchesFilter = when (uiState.selectedFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.DELIVERED -> delivery.status == DeliveryStatus.SUCCESS
                HistoryFilter.FAILED -> delivery.status == DeliveryStatus.FAILED
                HistoryFilter.SKIPPED -> delivery.status == DeliveryStatus.SKIPPED_FILTER
            }
            val matchesQuery = query.isEmpty() ||
                delivery.destinationName.lowercase(Locale.US).contains(query) ||
                delivery.message.lowercase(Locale.US).contains(query) ||
                delivery.status.name.lowercase(Locale.US).contains(query) ||
                "${event.sample.latitude},${event.sample.longitude}".contains(query)
            matchesFilter && matchesQuery
        }

        when (sortOrder) {
            HistorySortOrder.NEWEST_FIRST -> flat.sortedByDescending { it.second.timestampMillis }
            HistorySortOrder.OLDEST_FIRST -> flat.sortedBy { it.second.timestampMillis }
            HistorySortOrder.ACCURACY_OR_FAILURES -> flat.sortedWith(
                compareBy<Pair<LocationEventWithDeliveries, DeliveryRecord>> {
                    when (it.second.status) {
                        DeliveryStatus.FAILED -> 0
                        DeliveryStatus.RETRYING -> 1
                        DeliveryStatus.SKIPPED_FILTER -> 2
                        DeliveryStatus.SUCCESS -> 3
                    }
                }.thenByDescending { it.second.timestampMillis },
            )
        }
    }

    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        Column(modifier = responsiveModifier) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    HistoryViewTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, HistoryViewTab.entries.size),
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }

                GeoSearchField(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchChanged,
                    label = "Search history",
                    placeholder = "Coordinates, channel, HTTP status, error…",
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(HistoryFilter.entries) { filter ->
                        GeoFilterChip(
                            label = filter.label,
                            selected = uiState.selectedFilter == filter,
                            onClick = { onFilterSelected(filter) },
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val summaryLabel = if (activeTab == HistoryViewTab.LOCATION) {
                        "${sortedEvents.size} location event(s)"
                    } else {
                        "${deliveryEntries.size} delivery record(s)"
                    }
                    Text(
                        text = summaryLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            GeoOutlinedButton(
                                text = when (sortOrder) {
                                    HistorySortOrder.NEWEST_FIRST -> "Newest"
                                    HistorySortOrder.OLDEST_FIRST -> "Oldest"
                                    HistorySortOrder.ACCURACY_OR_FAILURES -> if (activeTab == HistoryViewTab.LOCATION) "Best Acc." else "Failures"
                                },
                                onClick = { sortMenuExpanded = true },
                                iconRes = GeoIcons.Filter,
                            )
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                HistorySortOrder.entries.forEach { option ->
                                    val label = when (option) {
                                        HistorySortOrder.NEWEST_FIRST -> "Newest first"
                                        HistorySortOrder.OLDEST_FIRST -> "Oldest first"
                                        HistorySortOrder.ACCURACY_OR_FAILURES -> if (activeTab == HistoryViewTab.LOCATION) "Best accuracy" else "Failures first"
                                    }
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            sortOrder = option
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        if (uiState.events.isNotEmpty()) {
                            val semantic = GeoPulseTheme.semanticColors
                            OutlinedButton(
                                onClick = onClearHistory,
                                shape = RoundedCornerShape(GeoRadius.tile),
                                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = semantic.danger,
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .semantics { contentDescription = "Clear event history" },
                            ) {
                                GeoVectorIcon(
                                    resId = GeoIcons.Delete,
                                    contentDescription = null,
                                    size = 16.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            when {
                uiState.isLoading -> GeoLoadingView(message = "Loading location and delivery history…")
                activeTab == HistoryViewTab.LOCATION && sortedEvents.isEmpty() -> {
                    val hasActiveQueryOrFilter = uiState.searchQuery.isNotBlank() || uiState.selectedFilter != HistoryFilter.ALL
                    GeoEmptyStateView(
                        iconRes = if (hasActiveQueryOrFilter) GeoIcons.Search else GeoIcons.Route,
                        title = if (hasActiveQueryOrFilter) "No matching location events" else "No location events yet",
                        description = if (hasActiveQueryOrFilter) {
                            "No GPS events matched your current search or delivery filter."
                        } else {
                            "Start periodic tracking or send a one-time fix from the Dashboard to log GPS coordinates."
                        },
                        actionText = if (hasActiveQueryOrFilter) "Reset Filters" else "Go to Dashboard",
                        actionIconRes = if (hasActiveQueryOrFilter) GeoIcons.Refresh else GeoIcons.Dashboard,
                        onAction = {
                            if (hasActiveQueryOrFilter) {
                                onSearchChanged("")
                                onFilterSelected(HistoryFilter.ALL)
                            } else {
                                onStartTracking()
                            }
                        },
                    )
                }
                activeTab == HistoryViewTab.DELIVERY && deliveryEntries.isEmpty() -> {
                    val hasActiveQueryOrFilter = uiState.searchQuery.isNotBlank() || uiState.selectedFilter != HistoryFilter.ALL
                    GeoEmptyStateView(
                        iconRes = if (hasActiveQueryOrFilter) GeoIcons.Search else GeoIcons.Send,
                        title = if (hasActiveQueryOrFilter) "No matching delivery logs" else "No delivery attempts yet",
                        description = if (hasActiveQueryOrFilter) {
                            "Adjust the search query or status filter to inspect other destination attempts."
                        } else {
                            "Configure an integration in Routes and trigger a location update to inspect HTTP & MQTT delivery logs."
                        },
                        actionText = if (hasActiveQueryOrFilter) "Reset Filters" else "Go to Dashboard",
                        actionIconRes = if (hasActiveQueryOrFilter) GeoIcons.Refresh else GeoIcons.Dashboard,
                        onAction = {
                            if (hasActiveQueryOrFilter) {
                                onSearchChanged("")
                                onFilterSelected(HistoryFilter.ALL)
                            } else {
                                onStartTracking()
                            }
                        },
                    )
                }
                activeTab == HistoryViewTab.LOCATION -> {
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = GeoSpacing.screenHorizontal,
                            top = GeoSpacing.sm,
                            end = GeoSpacing.screenHorizontal,
                            bottom = 84.dp + navBarBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        items(sortedEvents, key = { "loc_${it.id}" }) { event ->
                            LocationHistoryCard(
                                event = event,
                                onClick = { onSelectEvent(event) },
                            )
                        }
                    }
                }
                else -> {
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = GeoSpacing.screenHorizontal,
                            top = GeoSpacing.sm,
                            end = GeoSpacing.screenHorizontal,
                            bottom = 84.dp + navBarBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        items(
                            deliveryEntries,
                            key = { "del_${it.first.id}_${it.second.id}_${it.second.destinationId}" },
                        ) { (parentEvent, delivery) ->
                            DeliveryHistoryCard(
                                delivery = delivery,
                                parentCoordinates = "${"%.4f".format(Locale.US, parentEvent.sample.latitude)}, ${"%.4f".format(Locale.US, parentEvent.sample.longitude)}",
                                onClick = { onSelectEvent(parentEvent) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationHistoryCard(
    event: LocationEventWithDeliveries,
    onClick: () -> Unit,
) {
    GeoCard(onClick = onClick) {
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

        val details = buildList {
            add("Acc ±${"%.1f".format(Locale.US, event.sample.accuracyMeters)}m")
            add("Provider ${event.sample.provider.uppercase(Locale.US)}")
            event.sample.speedMetersPerSecond?.let {
                add("Speed ${"%.1f".format(Locale.US, event.sample.speedKmh)} km/h")
            }
            event.sample.batteryPercent?.let {
                add("Battery $it%")
            }
        }.joinToString(" • ")

        Text(
            text = details,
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

@Composable
private fun DeliveryHistoryCard(
    delivery: DeliveryRecord,
    parentCoordinates: String,
    onClick: () -> Unit,
) {
    val semantic = GeoPulseTheme.semanticColors
    val (statusLabel, tone, iconRes) = when (delivery.status) {
        DeliveryStatus.SUCCESS -> Triple("Delivered", StatusTone.SUCCESS, GeoIcons.Success)
        DeliveryStatus.FAILED -> Triple("Failed", StatusTone.ERROR, GeoIcons.Error)
        DeliveryStatus.RETRYING -> Triple("Retrying", StatusTone.WARNING, GeoIcons.Clock)
        DeliveryStatus.SKIPPED_FILTER -> Triple("Filtered", StatusTone.NEUTRAL, GeoIcons.Filter)
    }

    GeoCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                DestinationIconBadge(
                    type = delivery.destinationType,
                    containerSize = 38.dp,
                    iconSize = 18.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = delivery.destinationName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = TemplateFormatter.formatTimestamp(delivery.timestampMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(GeoSpacing.xs))
            GeoStatusBadge(
                label = statusLabel,
                tone = tone,
                iconRes = iconRes,
            )
        }

        Spacer(modifier = Modifier.height(GeoSpacing.sm))

        val attemptMeta = buildList {
            add("Attempts: ${delivery.attemptCount}")
            delivery.httpCode?.let { add("HTTP $it") }
            add("Fix: $parentCoordinates")
        }.joinToString(" • ")

        Text(
            text = attemptMeta,
            style = GeoPulseTheme.telemetryTypography.codeSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (delivery.message.isNotBlank()) {
            Spacer(modifier = Modifier.height(GeoSpacing.xs))
            val isError = delivery.status == DeliveryStatus.FAILED
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(GeoRadius.tile))
                    .background(
                        if (isError) semantic.dangerContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .padding(horizontal = GeoSpacing.sm, vertical = 8.dp),
            ) {
                Text(
                    text = delivery.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) semantic.onDangerContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                    text = buildString {
                        append("Accuracy: ±${"%.1f".format(Locale.US, event.sample.accuracyMeters)} m\n")
                        append("Altitude: ${event.sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "Unavailable"}\n")
                        append("Speed: ${event.sample.speedMetersPerSecond?.let { "${"%.1f".format(Locale.US, event.sample.speedKmh)} km/h" } ?: "Unavailable"}\n")
                        append("Provider: ${event.sample.provider}")
                        event.sample.batteryPercent?.let { append("\nBattery: $it%") }
                    },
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
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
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
                                    text = "${d.destinationName} (${d.attemptCount} attempt${if (d.attemptCount == 1) "" else "s"}${d.httpCode?.let { " • HTTP $it" } ?: ""})",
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
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(GeoRadius.tile),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text("Close")
            }
        },
    )
}
