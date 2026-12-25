package dev.geopulse.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoordinateCardPreviewSheet(
    sample: LocationSample,
    mode: TriggerMode = TriggerMode.ONE_TIME,
    trail: List<LocationSample> = emptyList(),
    includeBatteryInCard: Boolean = false,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sanitizedSample = remember(sample, includeBatteryInCard) {
        if (includeBatteryInCard) sample else sample.copy(batteryPercent = null)
    }

    val card: CoordinateImageCard = remember(sanitizedSample, mode, trail) {
        AndroidCoordinateCardRenderer().renderCard(
            sample = sanitizedSample,
            mode = mode,
            trail = trail,
        )
    }
    val previewImageBitmap = remember(card) {
        BitmapFactory.decodeByteArray(card.pngBytes, 0, card.pngBytes.size)?.asImageBitmap()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        CoordinateCardPreviewSheetContent(
            sample = sanitizedSample,
            card = card,
            previewBitmap = previewImageBitmap,
            onShareImage = {
                AndroidCoordinateCardRenderer.shareCoordinateCard(context, sanitizedSample, card)
            },
            onSaveToPhotos = {
                AndroidCoordinateCardRenderer.saveToGallery(context, sanitizedSample, card)
                    .onSuccess { onShowMessage("Saved PNG card to Pictures/GeoPulse.") }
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
    previewBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    onShareImage: () -> Unit,
    onSaveToPhotos: () -> Unit,
    onCopyCoordinates: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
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
                    text = "Coordinate Card Image",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${card.width}×${card.height} PNG • Discord, Telegram & Email",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GeoTextActionButton(
                text = "Done",
                onClick = onDismiss,
            )
        }

        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = "Generated coordinate snapshot image for ${"%.4f".format(Locale.US, sample.latitude)}, ${"%.4f".format(Locale.US, sample.longitude)}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(card.width.toFloat() / card.height.toFloat())
                    .clip(RoundedCornerShape(18.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(card.width.toFloat() / card.height.toFloat())
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}",
                    style = GeoPulseTheme.telemetryTypography.coordinatePrimary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.sm),
        ) {
            GeoPrimaryButton(
                text = "Share Image",
                onClick = onShareImage,
                iconRes = GeoIcons.Share,
                modifier = Modifier.weight(1f),
            )
            GeoTonalButton(
                text = "Save Photo",
                onClick = onSaveToPhotos,
                iconRes = GeoIcons.Download,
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
