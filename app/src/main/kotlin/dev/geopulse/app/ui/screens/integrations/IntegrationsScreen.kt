package dev.geopulse.app.ui.screens.integrations

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
import dev.geopulse.app.ui.theme.GeoSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(
    onShowMessage: (String) -> Unit,
    viewModel: IntegrationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showTypePicker by remember { mutableStateOf(false) }
    var editingDestination by remember { mutableStateOf<Destination?>(null) }
    var destinationToDelete by remember { mutableStateOf<Destination?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    destinationToDelete?.let { target ->
        GeoConfirmDialog(
            title = "Remove Integration?",
            message = "Permanently remove '${target.name}' (${target.type.displayName}) and its encrypted credentials?",
            confirmText = "Remove",
            iconRes = GeoIcons.Delete,
            destructive = true,
            onConfirm = {
                viewModel.deleteDestination(target)
                destinationToDelete = null
            },
            onDismiss = { destinationToDelete = null },
        )
    }

    IntegrationsContent(
        uiState = uiState,
        onAddIntegration = { showTypePicker = true },
        onToggleDestination = viewModel::toggleDestination,
        onEditDestination = { editingDestination = it },
        onTestDestination = viewModel::testSavedDestination,
        onDeleteDestination = { destinationToDelete = it },
    )

    if (showTypePicker) {
        ModalBottomSheet(
            onDismissRequest = { showTypePicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                Text(
                    text = "Add Integration",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Credentials are encrypted on-device with Android Keystore and Google Tink.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                DestinationType.entries.forEach { type ->
                    GeoCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            showTypePicker = false
                            editingDestination = viewModel.newBlankDestination(type)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DestinationIconBadge(type = type)
                            Spacer(modifier = Modifier.width(GeoSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = type.shortDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(GeoSpacing.xs))
                            GeoVectorIcon(
                                resId = GeoIcons.ChevronRight,
                                contentDescription = "Configure ${type.displayName}",
                                size = 18.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GeoSpacing.md))
            }
        }
    }

    editingDestination?.let { draft ->
        DestinationEditorSheet(
            initialDestination = draft,
            onDismiss = { editingDestination = null },
            onSave = { updated ->
                viewModel.saveDestination(updated)
                editingDestination = null
            },
            onTest = { testTarget ->
                viewModel.testDraftDestination(testTarget)
            },
        )
    }
}

@Composable
fun IntegrationsContent(
    uiState: IntegrationsUiState,
    onAddIntegration: () -> Unit,
    onToggleDestination: (String, Boolean) -> Unit,
    onEditDestination: (Destination) -> Unit,
    onTestDestination: (Destination) -> Unit,
    onDeleteDestination: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddIntegration,
                shape = RoundedCornerShape(GeoRadius.card),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                icon = { GeoVectorIcon(resId = GeoIcons.Plus, contentDescription = null, size = 18.dp) },
                text = { Text("Add Integration", style = MaterialTheme.typography.labelLarge) },
            )
        },
    ) { innerPadding ->
        GeoResponsiveContainer(modifier = Modifier.padding(innerPadding)) { responsiveModifier ->
            if (uiState.destinations.isEmpty()) {
                LazyColumn(
                    modifier = responsiveModifier,
                    contentPadding = PaddingValues(
                        horizontal = GeoSpacing.screenHorizontal,
                        vertical = GeoSpacing.screenVertical,
                    ),
                ) {
                    item {
                        GeoEmptyStateView(
                            iconRes = GeoIcons.Integrations,
                            title = "No destinations configured",
                            description = "Connect Telegram, Discord, Slack, HTTPS Webhooks, Email SMTP, or MQTT brokers to forward your location updates.",
                            actionText = "Add First Integration",
                            actionIconRes = GeoIcons.Plus,
                            onAction = onAddIntegration,
                        )
                    }
                }
            } else {
                val enabledCount = uiState.destinations.count { it.enabled }
                val verifiedCount = uiState.destinations.count { it.lastTestSuccess == true }
                val failingCount = uiState.destinations.count { it.enabled && it.lastTestSuccess == false }

                LazyColumn(
                    modifier = responsiveModifier,
                    contentPadding = PaddingValues(
                        start = GeoSpacing.screenHorizontal,
                        end = GeoSpacing.screenHorizontal,
                        top = GeoSpacing.screenVertical,
                        bottom = GeoSpacing.fabBottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GeoSpacing.xxs, vertical = GeoSpacing.xxs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${uiState.destinations.size} channels • $enabledCount active • $verifiedCount verified",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (failingCount > 0) {
                                GeoStatusBadge(
                                    label = "$failingCount failing",
                                    tone = StatusTone.ERROR,
                                    iconRes = GeoIcons.Error,
                                )
                            }
                        }
                    }

                    items(uiState.destinations, key = { it.id }) { destination ->
                        val isTesting = destination.id in uiState.testingIds
                        DestinationCard(
                            destination = destination,
                            isTesting = isTesting,
                            onToggle = { onToggleDestination(destination.id, it) },
                            onEdit = { onEditDestination(destination) },
                            onTest = { onTestDestination(destination) },
                            onDelete = { onDeleteDestination(destination) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationCard(
    destination: Destination,
    isTesting: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
) {
    val isConfigValid = remember(destination.config) { destination.config.validate().isEmpty() }
    val semantic = GeoPulseTheme.semanticColors

    GeoCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                DestinationIconBadge(type = destination.type)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destination.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${destination.type.displayName} • ${destination.config.maskedEndpoint()}",
                        style = GeoPulseTheme.telemetryTypography.codeSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(GeoSpacing.sm))
            Switch(
                checked = destination.enabled,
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

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
        ) {
            if (!isConfigValid) {
                GeoStatusBadge(
                    label = "Setup incomplete",
                    tone = StatusTone.WARNING,
                    iconRes = GeoIcons.Warning,
                )
            } else {
                when (destination.lastTestSuccess) {
                    true -> GeoStatusBadge(
                        label = "Verified",
                        tone = StatusTone.SUCCESS,
                        iconRes = GeoIcons.Success,
                    )
                    false -> GeoStatusBadge(
                        label = "Last test failed",
                        tone = StatusTone.ERROR,
                        iconRes = GeoIcons.Error,
                    )
                    null -> GeoStatusBadge(
                        label = "Configured",
                        tone = StatusTone.INFO,
                        iconRes = GeoIcons.Check,
                    )
                }
            }

            GeoStatusBadge(
                label = if (destination.enabled) "Enabled" else "Paused",
                tone = if (destination.enabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            )

            if (destination.effectiveIncludeCoordinateImage) {
                GeoStatusBadge(
                    label = "Card image",
                    tone = StatusTone.INFO,
                    iconRes = GeoIcons.Image,
                )
            }
            if (destination.minDistanceMeters > 0f || destination.minSpeedKmh > 0f) {
                GeoStatusBadge(
                    label = "Filtered",
                    tone = StatusTone.NEUTRAL,
                    iconRes = GeoIcons.Filter,
                )
            }
        }

        destination.lastTestedAtMillis?.let { testedAt ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Last tested: ${TemplateFormatter.formatTimestamp(testedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(GeoSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GeoTonalButton(
                text = "Edit",
                onClick = onEdit,
                iconRes = GeoIcons.Edit,
                modifier = Modifier.weight(1f),
            )
            GeoOutlinedButton(
                text = "Test",
                onClick = onTest,
                iconRes = GeoIcons.Send,
                loading = isTesting,
                modifier = Modifier.weight(1f),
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
                            contentDescription = "Delete ${destination.name}",
                            size = 18.dp,
                            tint = semantic.onDangerContainer,
                        )
                    }
                }
            }
        }
    }
}
