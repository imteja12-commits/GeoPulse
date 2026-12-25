package dev.geopulse.app.ui.screens.integrations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            title = "Delete Integration?",
            message = "Permanently remove '${target.name}' and its encrypted credentials?",
            confirmText = "Delete",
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
        ModalBottomSheet(onDismissRequest = { showTypePicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                Text(
                    text = "Add Integration",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "Credentials are encrypted on-device with Android Keystore and Google Tink.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(GeoSpacing.xs))
                DestinationType.entries.forEach { type ->
                    GeoCard(
                        onClick = {
                            showTypePicker = false
                            editingDestination = viewModel.newBlankDestination(type)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                contentDescription = null,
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
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddIntegration,
                shape = CircleShape,
                icon = { GeoVectorIcon(resId = GeoIcons.Plus, contentDescription = null, size = 18.dp) },
                text = { Text("Add Integration") },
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
                            description = "Connect Telegram, Discord, Slack, HTTPS Webhooks, Email SMTP, or MQTT brokers to receive your location updates.",
                            actionText = "Add First Integration",
                            actionIconRes = GeoIcons.Plus,
                            onAction = onAddIntegration,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = responsiveModifier,
                    contentPadding = PaddingValues(
                        start = GeoSpacing.screenHorizontal,
                        end = GeoSpacing.screenHorizontal,
                        top = GeoSpacing.screenVertical,
                        bottom = GeoSpacing.fabBottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
                ) {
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
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destination.name,
                        style = MaterialTheme.typography.titleMedium,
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
            Switch(
                checked = destination.enabled,
                onCheckedChange = onToggle,
            )
        }

        Spacer(modifier = Modifier.height(GeoSpacing.sm))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
        ) {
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
                    label = destination.type.displayName,
                    tone = StatusTone.NEUTRAL,
                )
            }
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

        Spacer(modifier = Modifier.height(GeoSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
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
            IconButton(onClick = onDelete) {
                GeoVectorIcon(
                    resId = GeoIcons.Delete,
                    contentDescription = "Delete ${destination.name}",
                    size = 20.dp,
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
