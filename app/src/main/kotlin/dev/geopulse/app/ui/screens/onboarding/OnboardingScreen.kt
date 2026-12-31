package dev.geopulse.app.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import dev.geopulse.app.ui.components.GeoErrorBanner
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoResponsiveContainer
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoTonalButton
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.permissions.PermissionHelper
import dev.geopulse.app.ui.permissions.PermissionStatusSnapshot
import dev.geopulse.app.ui.theme.GeoRadius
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
            title = "Optional Background Location",
            message = "GeoPulse only accesses background location when you actively start a periodic schedule — including when the app is closed — " +
                "with a persistent tracking notification visible. Choose \"Allow all the time\" on the next prompt, or skip to use foreground-only tracking.",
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
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        GeoResponsiveContainer(modifier = Modifier.padding(innerPadding)) { responsiveModifier ->
            Column(
                modifier = responsiveModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    GeoVectorIcon(
                        resId = GeoIcons.Location,
                        contentDescription = "GeoPulse location pin",
                        size = 28.dp,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.sm))

                Text(
                    text = "GeoPulse needs your location",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(GeoSpacing.xxs))

                Text(
                    text = "User-controlled telemetry that starts only when you ask — configure destinations and manage history locally with encrypted credentials.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(GeoSpacing.sm))

                // Data Flow & Transparency Card
                GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GeoVectorIcon(
                            resId = GeoIcons.Privacy,
                            contentDescription = null,
                            size = 20.dp,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(GeoSpacing.xs))
                        Text(
                            text = "How GeoPulse uses location",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Target,
                        title = "You control every update",
                        body = "Tracking runs only after you tap Start Tracking or Ping GPS, with Pause, Stop, and a privacy kill switch.",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Send,
                        title = "Sent only to your endpoints",
                        body = "Coordinates transmit over HTTPS or TLS MQTT strictly to destinations you configure (Telegram, Discord, Slack, Webhooks, SMTP, MQTT).",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.sm))
                    DisclosureBulletRow(
                        iconRes = GeoIcons.Security,
                        title = "Local encryption & data control",
                        body = "Secrets stay encrypted via Android Keystore + Tink, battery telemetry is off by default, and history can be cleared anytime.",
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.md))

                // Primary Foreground Permissions Card
                GeoSectionHeader(
                    title = "Foreground Permissions",
                    subtitle = "Required only when capturing live GPS coordinates",
                )
                Spacer(modifier = Modifier.height(GeoSpacing.xs))
                GeoCard(contentPadding = PaddingValues(GeoSpacing.cardPadding)) {
                    PermissionRequirementRow(
                        title = "Precise Location (Fine GPS)",
                        subtitle = "Required for one-time fixes and Live Map coordinates",
                        granted = snapshot.hasFineLocation,
                        partialGranted = !snapshot.hasFineLocation && snapshot.hasCoarseLocation,
                        iconRes = GeoIcons.Crosshair,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = GeoSpacing.sm),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        PermissionRequirementRow(
                            title = "Tracking Notification",
                            subtitle = "Displays active foreground tracking status and Stop action",
                            granted = snapshot.hasPostNotifications,
                            partialGranted = false,
                            iconRes = GeoIcons.Notifications,
                            actionLabel = if (!snapshot.hasPostNotifications && snapshot.hasForegroundLocation) "Allow" else null,
                            onAction = onGrantNotifications,
                        )
                    }
                }

                // Separate Background Location Section (Google Play Policy & Section 10)
                if (PermissionHelper.backgroundLocationPermission != null) {
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    GeoSectionHeader(
                        title = "Optional Background Access",
                        subtitle = "Explained separately; not required to explore or use on-demand tracking",
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.xs))
                    GeoCard(contentPadding = PaddingValues(GeoSpacing.cardPadding)) {
                        PermissionRequirementRow(
                            title = "Background Location (All the time)",
                            subtitle = "Only needed if you start periodic schedules and close the app window.",
                            granted = snapshot.hasBackgroundLocation,
                            partialGranted = false,
                            iconRes = GeoIcons.Clock,
                            actionLabel = if (!snapshot.hasBackgroundLocation && snapshot.hasForegroundLocation) "Enable" else null,
                            onAction = onGrantBackground,
                        )
                    }
                }

                if (deniedBanner && !snapshot.hasForegroundLocation) {
                    Spacer(modifier = Modifier.height(GeoSpacing.md))
                    GeoErrorBanner(
                        title = "Location access was denied",
                        message = "You can still explore destinations and settings now. To track GPS fixes later, open Android Settings > Permissions > Location and choose \"Allow only while using the app\".",
                        actionLabel = "Open Settings",
                        onAction = onOpenSettings,
                    )
                }

                Spacer(modifier = Modifier.height(GeoSpacing.lg))

                if (!snapshot.hasForegroundLocation) {
                    GeoPrimaryButton(
                        text = "Grant Location Permission",
                        onClick = onGrantLocation,
                        iconRes = GeoIcons.Location,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(GeoSpacing.xs))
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
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(GeoRadius.tile))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 16.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.width(GeoSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 2.dp),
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
            Spacer(modifier = Modifier.width(12.dp))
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
