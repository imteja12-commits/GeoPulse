package dev.geopulse.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing

@Composable
fun GeoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color? = MaterialTheme.colorScheme.outlineVariant,
    contentPadding: PaddingValues = PaddingValues(GeoSpacing.cardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(dev.geopulse.app.ui.theme.GeoRadius.card)
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val border = borderColor?.let { BorderStroke(1.dp, it) }
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)

    val cardModifier = if (GeoPulseTheme.reducedMotion) modifier else modifier.animateContentSize()

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

/**
 * Centers content horizontally on tablet / large screens with comfortable readable max measure,
 * matching Material 3 responsive width guidance.
 */
@Composable
fun GeoResponsiveContainer(
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        content(
            Modifier
                .fillMaxSize()
                .widthIn(max = GeoSpacing.maxContentWidth),
        )
    }
}

@Composable
fun GeoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = GeoSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (action != null) {
            Spacer(modifier = Modifier.width(GeoSpacing.xs))
            action()
        }
    }
}

enum class StatusTone {
    SUCCESS,
    WARNING,
    ERROR,
    INFO,
    NEUTRAL,
}

@Composable
fun GeoStatusBadge(
    label: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) {
    val semantic = GeoPulseTheme.semanticColors
    val (bg, fg, stroke) = when (tone) {
        StatusTone.SUCCESS -> Triple(semantic.successContainer, semantic.onSuccessContainer, semantic.success.copy(alpha = 0.28f))
        StatusTone.WARNING -> Triple(semantic.warningContainer, semantic.onWarningContainer, semantic.warning.copy(alpha = 0.30f))
        StatusTone.ERROR -> Triple(semantic.dangerContainer, semantic.onDangerContainer, semantic.danger.copy(alpha = 0.30f))
        StatusTone.INFO -> Triple(semantic.infoContainer, semantic.onInfoContainer, semantic.info.copy(alpha = 0.28f))
        StatusTone.NEUTRAL -> Triple(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, stroke),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconRes != null) {
                GeoVectorIcon(
                    resId = iconRes,
                    contentDescription = null,
                    size = 13.dp,
                    tint = fg,
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GeoMetricTile(
    label: String,
    value: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    var steppedFontSize by androidx.compose.runtime.remember(value) {
        androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.TextUnit.Unspecified)
    }
    val candidateSizes = androidx.compose.runtime.remember {
        listOf(14.sp, 12.sp, 11.sp)
    }
    var sizeIndex by androidx.compose.runtime.remember(value) {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    val activeSize = if (steppedFontSize == androidx.compose.ui.unit.TextUnit.Unspecified) {
        candidateSizes[sizeIndex]
    } else {
        steppedFontSize
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(dev.geopulse.app.ui.theme.GeoRadius.tile))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GeoVectorIcon(
                resId = iconRes,
                contentDescription = null,
                size = 14.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = GeoPulseTheme.telemetryTypography.metricValue.copy(
                        fontSize = activeSize,
                        lineHeight = (activeSize.value + 4f).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    onTextLayout = { result ->
                        if (result.hasVisualOverflow && sizeIndex < candidateSizes.lastIndex) {
                            val next = sizeIndex + 1
                            sizeIndex = next
                            steppedFontSize = candidateSizes[next]
                        }
                    },
                )
            }
        }
    }
}
