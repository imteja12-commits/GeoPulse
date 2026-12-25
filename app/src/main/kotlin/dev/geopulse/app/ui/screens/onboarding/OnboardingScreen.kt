package dev.geopulse.app.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoConfirmDialog
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(PermissionHelper.readSnapshot(context)) }
    var showBackgroundRationale by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionHelper.readSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = PermissionHelper.readSnapshot(context)
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        snapshot = PermissionHelper.readSnapshot(context)
        viewModel.onBackgroundPermissionResult(granted)
    }

    val foregroundLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        snapshot = PermissionHelper.readSnapshot(context)
        viewModel.onForegroundPermissionResult(granted)
        if (granted && PermissionHelper.notificationPermission != null && !snapshot.hasPostNotifications) {
            notificationLauncher.launch(PermissionHelper.notificationPermission)
        }
    }

    if (showBackgroundRationale) {
        GeoConfirmDialog(
            title = "Background Location Disclosure",
            message = "GeoPulse collects location data to transmit GPS updates to your user-configured external endpoints " +
                "even when the app is closed or not in use, while you actively keep periodic tracking running with an ongoing notification. " +
                "On the next screen, choose \"Allow all the time\".",
            confirmText = "Continue",
            iconRes = GeoIcons.Privacy,
            onConfirm = {
                showBackgroundRationale = false
                viewModel.acceptBackgroundDisclosure()
                PermissionHelper.backgroundLocationPermission?.let { bgPerm ->
                    backgroundLauncher.launch(bgPerm)
                }
            },
            onDismiss = { showBackgroundRationale = false },
        )
    }

    OnboardingContent(
        snapshot = snapshot,
        deniedBanner = uiState.permissionDeniedBanner,
        onGrantLocation = { foregroundLauncher.launch(PermissionHelper.foregroundPermissions) },
        onGrantNotifications = {
            PermissionHelper.notificationPermission?.let { notificationLauncher.launch(it) }
        },
        onGrantBackground = { showBackgroundRationale = true },
        onOpenSettings = { PermissionHelper.openAppSettings(context) },
        onContinue = {
            viewModel.completeOnboarding(disclosureAccepted = snapshot.hasForegroundLocation)
            onFinished()
        },
    )
}

@Composable
fun OnboardingContent(
    snapshot: PermissionStatusSnapshot,
    deniedBanner: Boolean,
    onGrantLocation: () -> Unit,
    onGrantNotifications: () -> Unit,
    onGrantBackground: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = GeoPulseTheme.semanticColors

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        GeoResponsiveContainer(modifier = Modifier.padding(innerPadding)) { responsiveModifier ->
            Column(
                modifier = responsiveModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(GeoSpacing.xs))

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    GeoVectorIcon(
                        resId = GeoIcons.Location,
                        contentDescription = "GeoPulse location pin",
                        size = 36.dp,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.lg))

                Text(
                    text = "GeoPulse needs your location",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(GeoSpacing.sm))

                Text(
                    text = "User-controlled, privacy-first telemetry. GeoPulse never tracks silently and never sends your coordinates unless you explicitly start tracking.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(GeoSpacing.lg))

                // Prominent disclosure card (Google Play location policy)
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GeoVectorIcon(
                            resId = GeoIcons.Privacy,
                            contentDescription = null,
                            size = 20.dp,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(GeoSpacing.sm))
                        Text(
                            text = "How GeoPulse uses location",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Target,
                        text = "One-time requests fetch GPS on demand and transmit coordinates only to your enabled destinations (Telegram, Discord, Slack, Webhooks, SMTP, or MQTT).",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Clock,
                        text = "Periodic tracking runs inside a visible foreground service with an ongoing notification and Stop button — including when the app is closed or not in use only if you grant background location and explicitly start tracking.",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Security,
                        text = "Device battery percentage is excluded by default and only read or sent if you opt in under Settings. Credentials stay encrypted locally with Android Keystore and Google Tink.",
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.lg))

                // Runtime permission checklist
                GeoCard {
                    PermissionRequirementRow(
                        title = "Precise Location (Fine GPS)",
                        subtitle = "Required for one-time fixes and live map tracking",
                        granted = snapshot.hasFineLocation,
                        partialGranted = !snapshot.hasFineLocation && snapshot.hasCoarseLocation,
                        iconRes = GeoIcons.Crosshair,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        PermissionRequirementRow(
                            title = "Tracking Notification",
                            subtitle = "Shows ongoing tracking indicator and quick Stop action",
                            granted = snapshot.hasPostNotifications,
                            partialGranted = false,
                            iconRes = GeoIcons.Notifications,
                            actionLabel = if (!snapshot.hasPostNotifications && snapshot.hasForegroundLocation) "Allow" else null,
                            onAction = onGrantNotifications,
                        )
                    }

                    if (PermissionHelper.backgroundLocationPermission != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        PermissionRequirementRow(
                            title = "Background Location (Optional)",
                            subtitle = "Needed only for periodic schedules when app is closed",
                            granted = snapshot.hasBackgroundLocation,
                            partialGranted = false,
                            iconRes = GeoIcons.Clock,
                            actionLabel = if (!snapshot.hasBackgroundLocation && snapshot.hasForegroundLocation) "Enable" else null,
                            onAction = onGrantBackground,
                        )
                    }
                }

                if (deniedBanner && !snapshot.hasForegroundLocation) {
                    Spacer(modifier = Modifier.height(GeoSpacing.lg))
                    GeoCard(
                        containerColor = semantic.dangerContainer,
                        borderColor = semantic.danger.copy(alpha = 0.4f),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GeoVectorIcon(
                                resId = GeoIcons.Warning,
                                contentDescription = null,
                                size = 20.dp,
                                tint = semantic.onDangerContainer,
                            )
                            Spacer(modifier = Modifier.width(GeoSpacing.sm))
                            Text(
                                text = "Location access was denied",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.onDangerContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        Text(
                            text = "To track your GPS coordinates, open Android App Settings > Permissions > Location and select \"Allow only while using the app\" or \"Allow all the time\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onDangerContainer,
                        )
                        Spacer(modifier = Modifier.height(GeoSpacing.md))
                        GeoOutlinedButton(
                            text = "Open App Settings",
                            onClick = onOpenSettings,
                            iconRes = GeoIcons.ExternalLink,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(GeoSpacing.lg))

                if (!snapshot.hasForegroundLocation) {
                    GeoPrimaryButton(
                        text = "Grant Location Permission",
                        onClick = onGrantLocation,
                        iconRes = GeoIcons.Location,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    GeoOutlinedButton(
                        text = "Explore App Without Permission",
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    GeoPrimaryButton(
                        text = "Continue to Dashboard",
                        onClick = onContinue,
                        iconRes = GeoIcons.Check,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.md))
            }
        }
    }
}

@Composable
private fun DisclosureBulletRow(
    iconRes: Int,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        GeoVectorIcon(
            resId = iconRes,
            contentDescription = null,
            size = 18.dp,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PermissionRequirementRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    partialGranted: Boolean,
    iconRes: Int,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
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
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        when {
            granted -> GeoStatusBadge(
                label = "Granted",
                tone = StatusTone.SUCCESS,
                iconRes = GeoIcons.Success,
            )
            partialGranted -> GeoStatusBadge(
                label = "Approx",
                tone = StatusTone.WARNING,
                iconRes = GeoIcons.Warning,
            )
            actionLabel != null && onAction != null -> GeoTonalButton(
                text = actionLabel,
                onClick = onAction,
            )
            else -> GeoStatusBadge(
                label = "Pending",
                tone = StatusTone.NEUTRAL,
            )
        }
    }
}
