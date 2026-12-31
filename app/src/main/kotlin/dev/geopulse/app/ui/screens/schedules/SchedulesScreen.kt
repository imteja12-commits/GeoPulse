package dev.geopulse.app.ui.screens.schedules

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoFilterChip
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
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
import dev.geopulse.app.ui.theme.GeoSpacing
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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
            message = "Remove '${target.label}' from your saved schedule presets?",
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
        onPresetLoadedNotice = { label -> onShowMessage("Loaded '$label' settings into schedule editor.") },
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

@OptIn(ExperimentalLayoutApi::class)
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
    onPresetLoadedNotice: (String) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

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
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenNewSchedule,
                shape = RoundedCornerShape(GeoRadius.card),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                icon = { GeoVectorIcon(resId = GeoIcons.Plus, contentDescription = null, size = 18.dp) },
                text = { Text("New Schedule", style = MaterialTheme.typography.labelLarge) },
            )
        },
    ) { innerPadding ->
        GeoResponsiveContainer(modifier = Modifier.padding(innerPadding)) { responsiveModifier ->
            LazyColumn(
                state = listState,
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
                    GeoSectionHeader(
                        title = "Schedule Configuration",
                        subtitle = "Configure automated background cadence separately from manual Dashboard Start/Stop",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.xs))
                    GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        GeoSwitchRow(
                            title = "Enable Periodic Schedule",
                            subtitle = "Automatically run location updates on this cadence until paused or stopped.",
                            checked = periodicEnabled,
                            onCheckedChange = { periodicEnabled = it },
                            iconRes = GeoIcons.Clock,
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Update Interval",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            GeoStatusBadge(
                                label = "Every ${parsedInterval ?: "—"} min",
                                tone = StatusTone.INFO,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Slider(
                            value = sliderValue,
                            onValueChange = { intervalText = it.roundToInt().toString() },
                            valueRange = 1f..120f,
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                        ) {
                            listOf(5, 15, 30, 60).forEach { presetMin ->
                                GeoFilterChip(
                                    label = "${presetMin}m",
                                    selected = parsedInterval == presetMin,
                                    onClick = { intervalText = presetMin.toString() },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(GeoSpacing.sm))

                        GeoOutlinedTextField(
                            value = intervalText,
                            onValueChange = { intervalText = it.filter { ch -> ch.isDigit() } },
                            label = "Update interval (minutes)",
                            placeholder = "5",
                            helperText = "Supported range: 1 to 1440 minutes (24 hours)",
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
                                label = "Min move (m)",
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
                            title = "High-Precision GPS",
                            subtitle = "Use satellite + fused sensors. Turn off for lower battery use.",
                            checked = highAccuracy,
                            onCheckedChange = { highAccuracy = it },
                            iconRes = GeoIcons.Satellite,
                        )

                        if (periodicEnabled) {
                            Spacer(modifier = Modifier.height(GeoSpacing.xs))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(GeoRadius.tile))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(horizontal = GeoSpacing.sm, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Next scheduled check: $previewNextTrigger",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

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
                        title = "Saved Presets",
                        subtitle = "${uiState.schedules.size} preset profile(s)",
                    )
                }

                if (uiState.schedules.isEmpty()) {
                    item {
                        GeoEmptyStateView(
                            iconRes = GeoIcons.Clock,
                            title = "No saved presets yet",
                            description = "Create reusable presets (such as Commute 5 min or Trail 15 min) with the New Schedule button.",
                            actionText = "Create Preset",
                            actionIconRes = GeoIcons.Plus,
                            onAction = onOpenNewSchedule,
                        )
                    }
                } else {
                    items(uiState.schedules, key = { it.id }) { item ->
                        SchedulePresetCard(
                            item = item,
                            onToggle = { onToggleSchedule(item, it) },
                            onEditInForm = {
                                intervalText = item.intervalMinutes.toString()
                                minDistanceText = item.minDistanceMeters.toInt().toString()
                                highAccuracy = item.highAccuracy
                                periodicEnabled = true
                                onPresetLoadedNotice(item.label)
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            onStartProfile = { onActivateSchedule(item) },
                            onDelete = { onDeleteSchedule(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedulePresetCard(
    item: ScheduleItem,
    onToggle: (Boolean) -> Unit,
    onEditInForm: () -> Unit,
    onStartProfile: () -> Unit,
    onDelete: () -> Unit,
) {
    val semantic = GeoPulseTheme.semanticColors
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    GeoStatusBadge(
                        label = if (item.enabled) "Enabled" else "Disabled",
                        tone = if (item.enabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                        iconRes = if (item.enabled) GeoIcons.Success else GeoIcons.Pause,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val minMoveLabel = if (item.minDistanceMeters > 0f) {
                    "Min move ${item.minDistanceMeters.toInt()} m"
                } else {
                    "No distance filter"
                }
                val accuracyLabel = if (item.highAccuracy) "High precision" else "Balanced battery"
                Text(
                    text = "Every ${item.intervalMinutes} min • $minMoveLabel • $accuracyLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                item.nextTriggerAtMillis?.let { nextMillis ->
                    if (item.enabled) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Next window: ${TemplateFormatter.formatTimestamp(nextMillis)}",
                            style = GeoPulseTheme.telemetryTypography.codeSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(GeoSpacing.xs))
            Switch(
                checked = item.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }

        Spacer(modifier = Modifier.height(GeoSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GeoTonalButton(
                text = "Start Profile",
                onClick = onStartProfile,
                iconRes = GeoIcons.Play,
                modifier = Modifier.weight(1f),
            )
            GeoOutlinedButton(
                text = "Load",
                onClick = onEditInForm,
                iconRes = GeoIcons.Edit,
                modifier = Modifier.weight(0.7f),
            )
            Surface(
                shape = RoundedCornerShape(GeoRadius.control),
                color = semantic.dangerContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.30f)),
            ) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        GeoVectorIcon(
                            resId = GeoIcons.Delete,
                            contentDescription = "Delete schedule ${item.label}",
                            size = 18.dp,
                            tint = semantic.onDangerContainer,
                        )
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
        ) {
            Text(
                text = "New Periodic Preset",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            GeoOutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = "Preset Name",
                placeholder = "e.g., Trail Hike (15 min)",
                leadingIconRes = GeoIcons.Clock,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Update Interval",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                GeoStatusBadge(
                    label = "${sliderMins.roundToInt()} min",
                    tone = StatusTone.INFO,
                )
            }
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
                title = "High-Precision GPS",
                subtitle = "Prefer precise satellite fixes over battery-saving fusion",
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
