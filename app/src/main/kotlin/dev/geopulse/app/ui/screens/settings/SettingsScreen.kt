package dev.geopulse.app.ui.screens.settings

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.BuildConfig
import dev.geopulse.app.R
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoDestructiveButton
import dev.geopulse.app.ui.components.GeoEmptyStateView
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoSwitchRow
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing

@Composable
fun SettingsScreen(
    onOpenSchedules: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    SettingsHubContent(
        uiState = uiState,
        onThemeModeSelected = viewModel::setThemeMode,
        onDynamicColorChanged = viewModel::setDynamicColor,
        onHighAccuracyChanged = viewModel::setHighAccuracy,
        onIncludeBatteryChanged = viewModel::setIncludeBatteryTelemetry,
        onOpenSchedules = onOpenSchedules,
        onOpenPrivacy = onOpenPrivacy,
        onOpenDiagnostics = onOpenDiagnostics,
        onOpenAbout = onOpenAbout,
    )
}

@Composable
fun SettingsHubContent(
    uiState: SettingsUiState,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onHighAccuracyChanged: (Boolean) -> Unit,
    onIncludeBatteryChanged: (Boolean) -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoSectionHeader(title = "Appearance & Theme")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard {
                    Text(
                        text = "Color Theme",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size,
                                ),
                                selected = uiState.config.themeMode == mode,
                                onClick = { onThemeModeSelected(mode) },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.LIGHT -> "Light"
                                            ThemeMode.DARK -> "Dark"
                                        },
                                    )
                                },
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        GeoSwitchRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt surfaces to your Android wallpaper palette",
                            checked = uiState.config.dynamicColor,
                            onCheckedChange = onDynamicColorChanged,
                            iconRes = GeoIcons.Sliders,
                        )
                    }
                }
            }

            item {
                GeoSectionHeader(title = "Tracking & Privacy")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard {
                    GeoSwitchRow(
                        title = "High-Accuracy GPS",
                        subtitle = "Prefer GPS satellite precision over battery-saving fusion",
                        checked = uiState.config.highAccuracy,
                        onCheckedChange = onHighAccuracyChanged,
                        iconRes = GeoIcons.Satellite,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = GeoSpacing.xs),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    GeoSwitchRow(
                        title = "Include Battery Level in Payloads",
                        subtitle = "Off by default. Shares device battery percentage with destinations.",
                        checked = uiState.config.includeBatteryTelemetry,
                        onCheckedChange = onIncludeBatteryChanged,
                        iconRes = GeoIcons.Battery,
                    )
                }
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard(contentPadding = PaddingValues(vertical = GeoSpacing.xs)) {
                    SettingsNavigationItem(
                        title = "Schedules & Filters",
                        subtitle = "Every ${uiState.config.intervalMinutes} min • Movement & speed rules",
                        iconRes = GeoIcons.Clock,
                        onClick = onOpenSchedules,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SettingsNavigationItem(
                        title = "Permissions & Privacy",
                        subtitle = "Runtime permissions, kill switch, and data handling",
                        iconRes = GeoIcons.Privacy,
                        onClick = onOpenPrivacy,
                    )
                }
            }

            item {
                GeoSectionHeader(title = "System & Diagnostics")
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                GeoCard(contentPadding = PaddingValues(vertical = GeoSpacing.xs)) {
                    SettingsNavigationItem(
                        title = "Diagnostics & Maintenance",
                        subtitle = "Play Services status, sanitized logs, cache reset",
                        iconRes = GeoIcons.Terminal,
                        onClick = onOpenDiagnostics,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = GeoSpacing.cardPadding),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    SettingsNavigationItem(
                        title = "About GeoPulse",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}, open-source licenses",
                        iconRes = GeoIcons.Info,
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNavigationItem(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 20.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(GeoSpacing.md))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(GeoSpacing.xs))
        GeoVectorIcon(
            resId = GeoIcons.ChevronRight,
            contentDescription = "Open $title",
            size = 18.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PrivacyPermissionsScreen(
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(PermissionHelper.readSnapshot(context)) }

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

    PrivacyPermissionsContent(
        trackingMasterEnabled = uiState.config.trackingMasterEnabled,
        snapshot = snapshot,
        onToggleMasterTracking = viewModel::setTrackingMasterEnabled,
        onOpenAppSettings = { PermissionHelper.openAppSettings(context) },
        onOpenLocationSettings = { PermissionHelper.openLocationSettings(context) },
    )
}

@Composable
fun PrivacyPermissionsContent(
    trackingMasterEnabled: Boolean,
    snapshot: PermissionStatusSnapshot,
    onToggleMasterTracking: (Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GeoVectorIcon(
                            resId = GeoIcons.Privacy,
                            contentDescription = null,
                            size = 22.dp,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(GeoSpacing.sm))
                        Text(
                            text = "Privacy Commitment",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "GeoPulse only tracks when you explicitly choose to start tracking or trigger a one-time fix. " +
                            "No data is shared without your configured destinations, optional battery percentage is off by default unless opted in under Settings, " +
                            "and secrets are encrypted with Google Tink & Android Keystore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = GeoSpacing.sm),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    GeoSwitchRow(
                        title = "Allow Location Tracking",
                        subtitle = "Master kill switch. Turning off immediately halts any active foreground tracking.",
                        checked = trackingMasterEnabled,
                        onCheckedChange = onToggleMasterTracking,
                        iconRes = GeoIcons.Security,
                    )
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Android Permissions Status",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    PermissionStatusLine("Precise Location (ACCESS_FINE_LOCATION)", snapshot.hasFineLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Approximate Location (ACCESS_COARSE_LOCATION)", snapshot.hasCoarseLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Background Location (ACCESS_BACKGROUND_LOCATION)", snapshot.hasBackgroundLocation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Notifications (POST_NOTIFICATIONS)", snapshot.hasPostNotifications)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Device GPS Services", snapshot.isDeviceLocationEnabled)

                    Spacer(modifier = Modifier.height(GeoSpacing.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        GeoOutlinedButton(
                            text = "App Settings",
                            onClick = onOpenAppSettings,
                            iconRes = GeoIcons.ExternalLink,
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedButton(
                            text = "GPS Settings",
                            onClick = onOpenLocationSettings,
                            iconRes = GeoIcons.Location,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusLine(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        GeoStatusBadge(
            label = if (granted) "Granted" else "Off",
            tone = if (granted) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            iconRes = if (granted) GeoIcons.Success else null,
        )
    }
}

@Composable
fun DiagnosticsScreen(
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onShowMessage(it) }
    }

    if (showResetConfirm) {
        GeoConfirmDialog(
            title = "Reset GeoPulse?",
            message = "This stops active tracking and deletes all destination credentials, schedules, event history, and logs.",
            confirmText = "Reset All Data",
            iconRes = GeoIcons.Warning,
            destructive = true,
            onConfirm = {
                showResetConfirm = false
                viewModel.resetAppData()
            },
            onDismiss = { showResetConfirm = false },
        )
    }

    DiagnosticsContent(
        uiState = uiState,
        onFilterLevel = viewModel::setDiagnosticLevelFilter,
        onClearLogs = viewModel::clearDiagnosticLogs,
        onClearHistory = viewModel::clearEventHistory,
        onResetApp = { showResetConfirm = true },
    )
}

@Composable
fun DiagnosticsContent(
    uiState: SettingsUiState,
    onFilterLevel: (DiagnosticLevel?) -> Unit,
    onClearLogs: () -> Unit,
    onClearHistory: () -> Unit,
    onResetApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Text(
                        text = "Runtime Health",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    PermissionStatusLine("Google Play Services (Fused Location)", uiState.playServicesAvailable)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Device GPS Services", uiState.gpsEnabled)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    PermissionStatusLine("Google Maps Compose API Key", uiState.mapsApiKeyConfigured)
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "Configured Integrations: ${uiState.destinationCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Maintenance & Data",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                    ) {
                        GeoOutlinedButton(
                            text = "Clear Logs",
                            onClick = onClearLogs,
                            iconRes = GeoIcons.Delete,
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedButton(
                            text = "Clear History",
                            onClick = onClearHistory,
                            iconRes = GeoIcons.History,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    GeoDestructiveButton(
                        text = "Reset App & Credentials",
                        onClick = onResetApp,
                        iconRes = GeoIcons.Warning,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                GeoSectionHeader(
                    title = "Diagnostic Logs",
                    subtitle = "Secret tokens and webhook keys are automatically redacted",
                )
                Spacer(modifier = Modifier.height(GeoSpacing.sm))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs)) {
                    item {
                        FilterChip(
                            selected = uiState.selectedDiagnosticLevel == null,
                            onClick = { onFilterLevel(null) },
                            label = { Text("All") },
                        )
                    }
                    items(DiagnosticLevel.entries) { lvl ->
                        FilterChip(
                            selected = uiState.selectedDiagnosticLevel == lvl,
                            onClick = { onFilterLevel(lvl) },
                            label = { Text(lvl.name) },
                        )
                    }
                }
            }

            if (uiState.diagnostics.isEmpty()) {
                item {
                    GeoEmptyStateView(
                        iconRes = GeoIcons.Terminal,
                        title = "No diagnostic entries",
                        description = "Operational events, GPS diagnostics, and delivery errors will appear here.",
                    )
                }
            } else {
                items(uiState.diagnostics, key = { it.id }) { entry ->
                    val tone = when (entry.level) {
                        DiagnosticLevel.INFO -> StatusTone.INFO
                        DiagnosticLevel.WARN -> StatusTone.WARNING
                        DiagnosticLevel.ERROR -> StatusTone.ERROR
                    }
                    GeoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GeoStatusBadge(label = entry.source, tone = tone)
                            Text(
                                text = TemplateFormatter.formatTimestamp(entry.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        Text(
                            text = entry.message,
                            style = GeoPulseTheme.telemetryTypography.codeSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    GeoResponsiveContainer(modifier = modifier) { responsiveModifier ->
        LazyColumn(
            modifier = responsiveModifier,
            contentPadding = PaddingValues(
                horizontal = GeoSpacing.screenHorizontal,
                vertical = GeoSpacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.sectionGap),
        ) {
            item {
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(24.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_splash_brand),
                                contentDescription = "GeoPulse logo",
                                modifier = Modifier.size(72.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        Text(
                            text = "GeoPulse",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.xxs))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.sm))
                        GeoStatusBadge(
                            label = "Privacy-First Telemetry",
                            tone = StatusTone.SUCCESS,
                            iconRes = GeoIcons.Privacy,
                        )
                    }
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Open-Source Licenses & Attribution",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    val libs = listOf(
                        "AndroidX Jetpack, Compose, Room, DataStore, WorkManager & Hilt" to "Apache License 2.0",
                        "Google Tink Android & Google Maps Compose" to "Apache License 2.0",
                        "Square OkHttp & Retrofit" to "Apache License 2.0",
                        "Lucide Icons v1.96.0" to "ISC License",
                        "Simple Icons Brand Marks" to "CC0 1.0 Universal",
                        "Inter & JetBrains Mono Fonts" to "SIL Open Font License 1.1",
                        "Eclipse Paho MQTT Client v3" to "Eclipse Public License 2.0 / EDL 1.0",
                        "Eclipse Angus Mail / Jakarta Mail" to "Eclipse Public License 2.0 / EDL 1.0",
                    )
                    libs.forEachIndexed { idx, (name, license) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(GeoSpacing.sm))
                            Text(
                                text = license,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (idx < libs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        }
                    }
                }
            }

            item {
                GeoCard {
                    Text(
                        text = "Developer & Setup",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    Text(
                        text = "GeoPulse uses Google Play Services FusedLocationProviderClient with user-initiated foreground services. " +
                            "See the project README.md and THIRD_PARTY_LICENSES.md for API key setup and licensing documentation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
