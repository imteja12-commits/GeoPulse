package dev.geopulse.app.ui.screens.schedules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoOutlinedTextField
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoSwitchRow
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoSpacing
import kotlin.math.roundToInt

@Composable
fun SchedulesScreen(
    onShowMessage: (String) -> Unit,
    viewModel: SchedulesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showNewScheduleSheet by remember { mutableStateOf(false) }
    var scheduleToDelete by remember { mutableStateOf<ScheduleItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    scheduleToDelete?.let { target ->
        GeoConfirmDialog(
            title = "Delete Schedule?",
            message = "Remove '${target.label}' from your saved tracking schedules?",
            confirmText = "Delete",
            iconRes = GeoIcons.Delete,
            destructive = true,
            onConfirm = {
                viewModel.deleteSchedule(target.id)
                scheduleToDelete = null
            },
            onDismiss = { scheduleToDelete = null },
        )
    }

    SchedulesContent(
        uiState = uiState,
        onSaveConfig = viewModel::saveDefaultScheduleSettings,
        onOpenNewSchedule = { showNewScheduleSheet = true },
        onActivateSchedule = viewModel::activateSchedule,
        onToggleSchedule = viewModel::toggleSchedule,
        onDeleteSchedule = { scheduleToDelete = it },
    )

    if (showNewScheduleSheet) {
        NewScheduleSheet(
            onDismiss = { showNewScheduleSheet = false },
            onSave = { label, interval, minDist, highAcc ->
                viewModel.addSchedule(label, interval, minDist, highAcc)
                showNewScheduleSheet = false
            },
        )
    }
}

@Composable
fun SchedulesContent(
    uiState: SchedulesUiState,
    onSaveConfig: (Boolean, Int, Float, Float, Boolean) -> Unit,
    onOpenNewSchedule: () -> Unit,
    onActivateSchedule: (ScheduleItem) -> Unit,
    onToggleSchedule: (ScheduleItem, Boolean) -> Unit,
    onDeleteSchedule: (ScheduleItem) -> Unit,
    modifier: Modifier = Modifier,
    previewBaseTimeMillis: Long? = null,
) {
    var periodicEnabled by remember(uiState.config.periodicEnabled) {
        mutableStateOf(uiState.config.periodicEnabled)
    }
    var intervalText by remember(uiState.config.intervalMinutes) {
        mutableStateOf(uiState.config.intervalMinutes.toString())
    }
    var minDistanceText by remember(uiState.config.minDistanceMeters) {
        mutableStateOf(uiState.config.minDistanceMeters.toInt().toString())
    }
    var minSpeedText by remember(uiState.config.minSpeedKmh) {
        mutableStateOf(uiState.config.minSpeedKmh.toInt().toString())
    }
    var highAccuracy by remember(uiState.config.highAccuracy) {
        mutableStateOf(uiState.config.highAccuracy)
    }

    val parsedInterval = intervalText.toIntOrNull()
    val intervalError = if (parsedInterval == null || parsedInterval !in 1..1440) {
        "Enter an interval between 1 and 1440 minutes."
    } else {
        null
    }
    val parsedDist = minDistanceText.toFloatOrNull()
    val distError = if (parsedDist == null || parsedDist < 0f) {
        "Enter 0 or a positive meter value."
    } else {
        null
    }
    val parsedSpeed = minSpeedText.toFloatOrNull()
    val speedError = if (parsedSpeed == null || parsedSpeed < 0f) {
        "Enter 0 or a positive speed in km/h."
    } else {
        null
    }

    val sliderValue = (parsedInterval ?: 5).coerceIn(1, 120).toFloat()
    val baseTime = previewBaseTimeMillis ?: remember { System.currentTimeMillis() }
    val previewNextTrigger = remember(parsedInterval, periodicEnabled, baseTime) {
        val mins = (parsedInterval ?: 5).coerceIn(1, 1440)
        TemplateFormatter.formatTimestamp(baseTime + mins * 60_000L)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenNewSchedule,
                shape = CircleShape,
                icon = { GeoVectorIcon(resId = GeoIcons.Plus, contentDescription = null, size = 18.dp) },
                text = { Text("New Schedule") },
            )
        },
    ) { innerPadding ->
        GeoResponsiveContainer(modifier = Modifier.padding(innerPadding)) { responsiveModifier ->
            LazyColumn(
                modifier = responsiveModifier,
                contentPadding = PaddingValues(
                    start = GeoSpacing.screenHorizontal,
                    end = GeoSpacing.screenHorizontal,
                    top = GeoSpacing.screenVertical,
                    bottom = GeoSpacing.fabBottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
            ) {
                item {
                    GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        GeoSwitchRow(
                            title = "Enable Periodic Tracking",
                            subtitle = "Runs a visible foreground location service at your configured interval.",
                            checked = periodicEnabled,
                            onCheckedChange = { periodicEnabled = it },
                            iconRes = GeoIcons.Clock,
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )

                        Text(
                            text = "Interval: ${parsedInterval ?: "—"} min",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Slider(
                            value = sliderValue,
                            onValueChange = { intervalText = it.roundToInt().toString() },
                            valueRange = 1f..120f,
                            steps = 23,
                        )

                        Spacer(modifier = Modifier.height(GeoSpacing.xs))

                        GeoOutlinedTextField(
                            value = intervalText,
                            onValueChange = { intervalText = it.filter { ch -> ch.isDigit() } },
                            label = "Update interval (minutes)",
                            placeholder = "5",
                            errorText = intervalError,
                            leadingIconRes = GeoIcons.Clock,
                            keyboardType = KeyboardType.Number,
                            allowClear = false,
                        )

                        Spacer(modifier = Modifier.height(GeoSpacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                        ) {
                            GeoOutlinedTextField(
                                value = minDistanceText,
                                onValueChange = { minDistanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = "Min distance (m)",
                                placeholder = "0",
                                errorText = distError,
                                keyboardType = KeyboardType.Decimal,
                                allowClear = false,
                                modifier = Modifier.weight(1f),
                            )
                            GeoOutlinedTextField(
                                value = minSpeedText,
                                onValueChange = { minSpeedText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = "Min speed (km/h)",
                                placeholder = "0",
                                errorText = speedError,
                                keyboardType = KeyboardType.Decimal,
                                allowClear = false,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(GeoSpacing.xs))

                        GeoSwitchRow(
                            title = "High-Accuracy GPS",
                            subtitle = "Uses GPS + Wi-Fi + cell fusion. Disable for balanced battery mode.",
                            checked = highAccuracy,
                            onCheckedChange = { highAccuracy = it },
                            iconRes = GeoIcons.Satellite,
                        )

                        Spacer(modifier = Modifier.height(GeoSpacing.xs))

                        Text(
                            text = "Next trigger preview: $previewNextTrigger",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(GeoSpacing.md))

                        GeoPrimaryButton(
                            text = "Save Schedule",
                            onClick = {
                                if (intervalError == null && distError == null && speedError == null) {
                                    onSaveConfig(
                                        periodicEnabled,
                                        parsedInterval!!,
                                        parsedDist!!,
                                        parsedSpeed!!,
                                        highAccuracy,
                                    )
                                }
                            },
                            enabled = intervalError == null && distError == null && speedError == null,
                            iconRes = GeoIcons.Check,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item {
                    GeoSectionHeader(
                        title = "Saved Schedules",
                        subtitle = "Preset tracking profiles you can start on demand",
                    )
                }

                if (uiState.schedules.isEmpty()) {
                    item {
                        GeoEmptyStateView(
                            iconRes = GeoIcons.Clock,
                            title = "No saved presets yet",
                            description = "Create preset intervals (for example, Commute 5 min or Hike 15 min) with the New Schedule button.",
                            actionText = "Create Preset",
                            actionIconRes = GeoIcons.Plus,
                            onAction = onOpenNewSchedule,
                        )
                    }
                } else {
                    items(uiState.schedules, key = { it.id }) { item ->
                        GeoCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                    ) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        GeoStatusBadge(
                                            label = if (item.enabled) "Active" else "Paused",
                                            tone = if (item.enabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Every ${item.intervalMinutes} min • Min move ${item.minDistanceMeters.toInt()} m • " +
                                            if (item.highAccuracy) "High accuracy" else "Balanced",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = item.enabled,
                                    onCheckedChange = { onToggleSchedule(item, it) },
                                )
                            }
                            Spacer(modifier = Modifier.height(GeoSpacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GeoTonalButton(
                                    text = "Start Profile",
                                    onClick = { onActivateSchedule(item) },
                                    iconRes = GeoIcons.Play,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onDeleteSchedule(item) }) {
                                    GeoVectorIcon(
                                        resId = GeoIcons.Delete,
                                        contentDescription = "Delete schedule ${item.label}",
                                        size = 20.dp,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewScheduleSheet(
    onDismiss: () -> Unit,
    onSave: (String, Int, Float, Boolean) -> Unit,
) {
    var label by rememberSaveable { mutableStateOf("") }
    var sliderMins by rememberSaveable { mutableFloatStateOf(15f) }
    var minDist by rememberSaveable { mutableStateOf("25") }
    var highAcc by rememberSaveable { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
        ) {
            Text(
                text = "New Periodic Schedule",
                style = MaterialTheme.typography.titleLarge,
            )
            GeoOutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = "Schedule Name",
                placeholder = "e.g., Trail Hike (15 min)",
                leadingIconRes = GeoIcons.Clock,
            )
            Text(
                text = "Interval: ${sliderMins.roundToInt()} minutes",
                style = MaterialTheme.typography.titleSmall,
            )
            Slider(
                value = sliderMins,
                onValueChange = { sliderMins = it },
                valueRange = 1f..120f,
            )
            GeoOutlinedTextField(
                value = minDist,
                onValueChange = { minDist = it.filter { ch -> ch.isDigit() } },
                label = "Minimum distance filter (meters)",
                placeholder = "25",
                keyboardType = KeyboardType.Number,
            )
            GeoSwitchRow(
                title = "High-Accuracy GPS",
                subtitle = "Prefer precise GPS fixes over battery-saving fusion",
                checked = highAcc,
                onCheckedChange = { highAcc = it },
                iconRes = GeoIcons.Satellite,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                GeoOutlinedButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                GeoPrimaryButton(
                    text = "Save Preset",
                    onClick = {
                        onSave(
                            label,
                            sliderMins.roundToInt(),
                            minDist.toFloatOrNull() ?: 0f,
                            highAcc,
                        )
                    },
                    iconRes = GeoIcons.Check,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(GeoSpacing.md))
        }
    }
}
