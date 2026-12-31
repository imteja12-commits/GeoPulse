package dev.geopulse.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
import dev.geopulse.app.ui.theme.GeoSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoPulseTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    statusBadge: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    showBottomDivider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        CenterAlignedTopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
            navigationIcon = {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        GeoVectorIcon(
                            resId = GeoIcons.ArrowLeft,
                            contentDescription = "Navigate back",
                            size = 20.dp,
                        )
                    }
                } else if (statusBadge != null) {
                    Box(modifier = Modifier.padding(start = 12.dp)) {
                        statusBadge()
                    }
                }
            },
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            actions = { actions() },
        )
        if (showBottomDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
    }
}

@Composable
fun GeoErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "Attention Needed",
    @DrawableRes iconRes: Int = GeoIcons.Warning,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val semantic = GeoPulseTheme.semanticColors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(GeoRadius.control),
        color = semantic.dangerContainer,
        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.38f)),
    ) {
        Column(modifier = Modifier.padding(GeoSpacing.cardPadding)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
            ) {
                GeoVectorIcon(
                    resId = iconRes,
                    contentDescription = null,
                    size = 20.dp,
                    tint = semantic.onDangerContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = semantic.onDangerContainer,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onDangerContainer,
                    )
                }
            }
            if ((!actionLabel.isNullOrBlank() && onAction != null) || onDismiss != null) {
                Spacer(modifier = Modifier.height(GeoSpacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onDismiss != null) {
                        GeoTextActionButton(
                            text = "Dismiss",
                            onClick = onDismiss,
                        )
                    }
                    if (!actionLabel.isNullOrBlank() && onAction != null) {
                        GeoTextActionButton(
                            text = actionLabel,
                            onClick = onAction,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorStateView(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    @DrawableRes iconRes: Int = GeoIcons.Error,
) {
    val semantic = GeoPulseTheme.semanticColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GeoSpacing.lg, vertical = GeoSpacing.xl)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(semantic.dangerContainer),
            contentAlignment = Alignment.Center,
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 30.dp,
                tint = semantic.onDangerContainer,
            )
        }
        Spacer(modifier = Modifier.height(GeoSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(GeoSpacing.xs))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!actionText.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(GeoSpacing.md))
            GeoPrimaryButton(
                text = actionText,
                onClick = onAction,
                iconRes = GeoIcons.Refresh,
            )
        }
    }
}

@Composable
fun GeoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIconRes: Int? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(GeoRadius.tile),
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        ),
        leadingIcon = when {
            selected -> {
                {
                    GeoVectorIcon(
                        resId = GeoIcons.Check,
                        contentDescription = null,
                        size = 16.dp,
                    )
                }
            }
            leadingIconRes != null -> {
                {
                    GeoVectorIcon(
                        resId = leadingIconRes,
                        contentDescription = null,
                        size = 16.dp,
                    )
                }
            }
            else -> null
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        },
    )
}

@Composable
fun PermissionExplanationCard(
    title: String,
    description: String,
    statusLabel: String,
    statusTone: StatusTone,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    GeoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(GeoSpacing.cardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                GeoVectorIcon(
                    resId = iconRes,
                    contentDescription = null,
                    size = 20.dp,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GeoStatusBadge(
                label = statusLabel,
                tone = statusTone,
                iconRes = when (statusTone) {
                    StatusTone.SUCCESS -> GeoIcons.Success
                    StatusTone.WARNING -> GeoIcons.Warning
                    StatusTone.ERROR -> GeoIcons.Error
                    else -> GeoIcons.Info
                },
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(GeoSpacing.sm))
            GeoOutlinedButton(
                text = actionLabel,
                onClick = onAction,
                iconRes = GeoIcons.ExternalLink,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ActivityItem(
    title: String,
    subtitle: String,
    timestamp: String,
    statusLabel: String,
    statusTone: StatusTone,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(GeoRadius.tile))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    }

    Row(
        modifier = modifier.then(rowModifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 18.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$subtitle • $timestamp",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GeoStatusBadge(
            label = statusLabel,
            tone = statusTone,
            iconRes = when (statusTone) {
                StatusTone.SUCCESS -> GeoIcons.Success
                StatusTone.WARNING -> GeoIcons.Warning
                StatusTone.ERROR -> GeoIcons.Error
                else -> GeoIcons.Info
            },
        )
    }
}

// Section 12 Semantic Component Vocabulary Aliases
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) = GeoSectionHeader(title = title, modifier = modifier, subtitle = subtitle, action = action)

@Composable
fun StatusIndicator(
    label: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) = GeoStatusBadge(label = label, tone = tone, modifier = modifier, iconRes = iconRes)

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) = GeoPrimaryButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    iconRes = iconRes,
    enabled = enabled,
    loading = loading,
)

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) = GeoTonalButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    iconRes = iconRes,
    enabled = enabled,
    loading = loading,
)

@Composable
fun LocationMetricCard(
    label: String,
    value: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) = GeoMetricTile(label = label, value = value, iconRes = iconRes, modifier = modifier)

@Composable
fun LoadingStateView(
    modifier: Modifier = Modifier,
    message: String = "Loading…",
) = GeoLoadingView(message = message, modifier = modifier)

@Composable
fun EmptyStateView(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    @DrawableRes actionIconRes: Int? = null,
) = GeoEmptyStateView(
    iconRes = iconRes,
    title = title,
    description = description,
    modifier = modifier,
    actionText = actionText,
    onAction = onAction,
    actionIconRes = actionIconRes,
)

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    @DrawableRes iconRes: Int = GeoIcons.Info,
    destructive: Boolean = false,
    dismissText: String = "Cancel",
) = GeoConfirmDialog(
    title = title,
    message = message,
    confirmText = confirmText,
    onConfirm = onConfirm,
    onDismiss = onDismiss,
    iconRes = iconRes,
    destructive = destructive,
    dismissText = dismissText,
)

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) = GeoSearchField(query = query, onQueryChange = onQueryChange, placeholder = placeholder, modifier = modifier)
