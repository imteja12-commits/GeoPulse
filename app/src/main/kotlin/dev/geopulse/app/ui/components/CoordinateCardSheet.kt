package dev.geopulse.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.theme.CyanPulse500
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoordinateCardPreviewSheet(
    sample: LocationSample,
    mode: TriggerMode = TriggerMode.ONE_TIME,
    trail: List<LocationSample> = emptyList(),
    includeBatteryInCard: Boolean = false,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    previewViewModel: CoordinateCardPreviewViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sanitizedSample = remember(sample, includeBatteryInCard) {
        if (includeBatteryInCard) sample else sample.copy(batteryPercent = null)
    }

    LaunchedEffect(sanitizedSample) {
        previewViewModel.loadMapForSample(sanitizedSample)
    }

    val mapState by previewViewModel.mapState.collectAsStateWithLifecycle()

    val snapshotCard: CoordinateImageCard = remember(sanitizedSample, mode, trail) {
        previewViewModel.renderOfflineCard(
            sample = sanitizedSample,
            mode = mode,
            trail = trail,
        )
    }
    val snapshotBitmap = remember(snapshotCard) {
        BitmapFactory.decodeByteArray(snapshotCard.pngBytes, 0, snapshotCard.pngBytes.size)?.asImageBitmap()
    }
    val mapBitmap = remember(mapState) {
        val ready = mapState as? MapPreviewState.Ready ?: return@remember null
        BitmapFactory.decodeByteArray(ready.card.pngBytes, 0, ready.card.pngBytes.size)?.asImageBitmap()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        CoordinateCardPreviewSheetContent(
            sample = sanitizedSample,
            card = snapshotCard,
            previewBitmap = snapshotBitmap,
            mapState = mapState,
            mapBitmap = mapBitmap,
            onRetryMap = { previewViewModel.retryMap(sanitizedSample) },
            onShareCard = { activeCard ->
                AndroidCoordinateCardRenderer.shareCoordinateCard(context, sanitizedSample, activeCard)
            },
            onSaveCard = { activeCard ->
                AndroidCoordinateCardRenderer.saveToGallery(context, sanitizedSample, activeCard)
                    .onSuccess { onShowMessage("Saved PNG (${activeCard.fileName}) to Pictures/GeoPulse.") }
                    .onFailure { err -> onShowMessage(err.message ?: "Unable to save image.") }
            },
            onCopyCoordinates = {
                val coords = "${String.format(Locale.US, "%.6f", sanitizedSample.latitude)}, ${String.format(Locale.US, "%.6f", sanitizedSample.longitude)}"
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Coordinates", coords))
                onShowMessage("Coordinates copied to clipboard.")
            },
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun CoordinateCardPreviewSheetContent(
    sample: LocationSample,
    card: CoordinateImageCard,
    previewBitmap: ImageBitmap?,
    onShareCard: (CoordinateImageCard) -> Unit,
    onSaveCard: (CoordinateImageCard) -> Unit,
    onCopyCoordinates: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    mapState: MapPreviewState = MapPreviewState.Disabled(),
    mapBitmap: ImageBitmap? = null,
    onRetryMap: () -> Unit = {},
    initialPage: Int = 0,
) {
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 1), pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val reducedMotion = GeoPulseTheme.reducedMotion
    val currentPage = pagerState.currentPage
    val pageTitles = remember { listOf("Snapshot", "Map") }

    val activeCard: CoordinateImageCard? = when (currentPage) {
        0 -> card
        else -> (mapState as? MapPreviewState.Ready)?.card
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Coordinate Image Cards",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (currentPage == 0) {
                        "${card.width}×${card.height} PNG • Discord, Telegram & Email"
                    } else {
                        "Satellite Map Snapshot • 16:9 PNG"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GeoTextActionButton(
                text = "Done",
                onClick = onDismiss,
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            pageTitles.forEachIndexed { index, title ->
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = pageTitles.size),
                    selected = currentPage == index,
                    onClick = {
                        scope.launch {
                            if (reducedMotion) {
                                pagerState.scrollToPage(index)
                            } else {
                                pagerState.animateScrollToPage(index)
                            }
                        }
                    },
                    label = {
                        Text(
                            text = title,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            when (page) {
                0 -> {
                    val corner = RoundedCornerShape(12.dp)
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Coordinate snapshot card for ${"%.4f".format(Locale.US, sample.latitude)}, ${"%.4f".format(Locale.US, sample.longitude)}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(card.width.toFloat() / card.height.toFloat())
                                .clip(corner)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = corner,
                                ),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(card.width.toFloat() / card.height.toFloat())
                                .clip(corner)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = corner,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}",
                                style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                            )
                        }
                    }
                }

                else -> {
                    val mapCorner = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(card.width.toFloat() / card.height.toFloat())
                            .clip(mapCorner)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(width = 1.dp, color = CyanPulse500, shape = mapCorner),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (mapState) {
                            is MapPreviewState.Loading -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
                                    modifier = Modifier.padding(GeoSpacing.md),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp,
                                        color = CyanPulse500,
                                    )
                                    Text(
                                        text = "Loading static map snapshot…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            is MapPreviewState.Disabled -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                    modifier = Modifier.padding(GeoSpacing.lg),
                                ) {
                                    GeoVectorIcon(
                                        resId = GeoIcons.Satellite,
                                        contentDescription = null,
                                        size = 28.dp,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = mapState.hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            is MapPreviewState.Ready -> {
                                if (mapBitmap != null) {
                                    Image(
                                        bitmap = mapBitmap,
                                        contentDescription = "Satellite map snapshot pinpointing ${"%.4f".format(Locale.US, sample.latitude)}, ${"%.4f".format(Locale.US, sample.longitude)}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = "Map preview ready (${mapState.card.width}×${mapState.card.height})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            is MapPreviewState.Error -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                                    modifier = Modifier.padding(GeoSpacing.md),
                                ) {
                                    GeoVectorIcon(
                                        resId = GeoIcons.Warning,
                                        contentDescription = null,
                                        size = 24.dp,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = "Map unavailable",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = mapState.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    GeoTextActionButton(
                                        text = "Retry",
                                        onClick = onRetryMap,
                                        iconRes = GeoIcons.Refresh,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pager dots indicator with TalkBack live announcement
        val announcement = "Page ${currentPage + 1} of 2: ${pageTitles[currentPage]}"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = announcement
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(2) { idx ->
                val active = currentPage == idx
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = if (active) 18.dp else 7.dp, height = 7.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
        ) {
            GeoPrimaryButton(
                text = "Share Image",
                onClick = { activeCard?.let(onShareCard) },
                iconRes = GeoIcons.Share,
                enabled = activeCard != null,
                modifier = Modifier.weight(1f),
            )
            GeoTonalButton(
                text = "Save Photo",
                onClick = { activeCard?.let(onSaveCard) },
                iconRes = GeoIcons.Download,
                enabled = activeCard != null,
                modifier = Modifier.weight(1f),
            )
        }

        GeoOutlinedButton(
            text = "Copy Coordinates",
            onClick = onCopyCoordinates,
            iconRes = GeoIcons.Copy,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(GeoSpacing.md))
    }
}
