package dev.geopulse.app.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.FontRes
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.geopulse.app.R
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.CoordinateTextFormatter
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidCoordinateCardRenderer @Inject constructor(
    @ApplicationContext private val context: Context?,
) : CoordinateCardRenderer {

    constructor() : this(null)

    private val utcFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'")
        .withZone(ZoneOffset.UTC)

    private val interRegular: Typeface by lazy {
        loadFontOrFallback(R.font.inter_regular, Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL))
    }
    private val interMedium: Typeface by lazy {
        loadFontOrFallback(R.font.inter_medium, Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL))
    }
    private val interSemiBold: Typeface by lazy {
        loadFontOrFallback(R.font.inter_semibold, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
    }
    private val interBold: Typeface by lazy {
        loadFontOrFallback(R.font.inter_bold, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD))
    }
    private val jetBrainsMonoRegular: Typeface by lazy {
        loadFontOrFallback(R.font.jetbrains_mono_regular, Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL))
    }
    private val jetBrainsMonoMedium: Typeface by lazy {
        loadFontOrFallback(R.font.jetbrains_mono_medium, Typeface.create(Typeface.MONOSPACE, Typeface.BOLD))
    }

    private fun loadFontOrFallback(@FontRes fontRes: Int, fallback: Typeface): Typeface {
        val ctx = context ?: return fallback
        return runCatching { ResourcesCompat.getFont(ctx, fontRes) }.getOrNull() ?: fallback
    }

    override fun renderCard(
        sample: LocationSample,
        mode: TriggerMode,
        trail: List<LocationSample>,
        subtitle: String?,
    ): CoordinateImageCard {
        val bitmap = renderBitmap(sample, mode, trail, subtitle)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return CoordinateImageCard(
            pngBytes = out.toByteArray(),
            width = CoordinateImageCard.WIDTH,
            height = CoordinateImageCard.HEIGHT,
            fileName = CoordinateImageCard.DEFAULT_FILENAME,
        )
    }

    fun renderBitmap(
        sample: LocationSample,
        mode: TriggerMode = TriggerMode.ONE_TIME,
        @Suppress("UNUSED_PARAMETER") trail: List<LocationSample> = emptyList(),
        subtitle: String? = null,
    ): Bitmap {
        val w = CoordinateImageCard.WIDTH.toFloat()
        val h = CoordinateImageCard.HEIGHT.toFloat()
        val bitmap = Bitmap.createBitmap(CoordinateImageCard.WIDTH, CoordinateImageCard.HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Apple-inspired minimal palette tokens (Section 4.4)
        val bgWhite = Color.parseColor("#FFFFFF")
        val tileSurface = Color.parseColor("#F5F5F7")
        val hairlineBorder = Color.parseColor("#E5E5EA")
        val primaryText = Color.parseColor("#1D1D1F")
        val secondaryText = Color.parseColor("#6E6E73")
        val midnightNavy = Color.parseColor("#081426")
        val electricCyan = Color.parseColor("#00B4D8")
        val brightCyan = Color.parseColor("#22D3EE")
        val accessibleCyanLink = Color.parseColor("#007791")

        // 1. Clean White Card Canvas (20dp outer corner radius, 1dp hairline border)
        val cardRadius = 30f
        val outerRect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        canvas.drawRoundRect(
            outerRect,
            cardRadius,
            cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgWhite },
        )
        canvas.drawRoundRect(
            outerRect,
            cardRadius,
            cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairlineBorder
                style = Paint.Style.STROKE
                strokeWidth = 2f
            },
        )

        val padX = 64f
        val rightEdge = w - padX

        // 2. Minimal Top Brand Bar (Subtle Midnight Navy emblem + Electric Cyan pulse + clean hairline pill)
        drawPulseMark(
            canvas = canvas,
            cx = padX + 20f,
            cy = 76f,
            midnightNavy = midnightNavy,
            electricCyan = electricCyan,
            brightCyan = brightCyan,
        )

        val wordmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = midnightNavy
            textSize = 30f
            typeface = interBold
            letterSpacing = -0.01f
        }
        canvas.drawText("GeoPulse", padX + 54f, 76f, wordmarkPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 15f
            typeface = interSemiBold
            letterSpacing = 0.08f
        }
        val cleanSubtitle = (subtitle?.takeIf { it.isNotBlank() } ?: "COORDINATE SNAPSHOT").uppercase(Locale.US)
        canvas.drawText(cleanSubtitle, padX + 54f, 100f, subPaint)

        val modeLabel = when (mode) {
            TriggerMode.ONE_TIME -> "ONE-TIME FIX"
            TriggerMode.PERIODIC -> "PERIODIC TRACKING"
            TriggerMode.SCHEDULED_WINDOW -> "SCHEDULED FIX"
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 15f
            typeface = interSemiBold
            letterSpacing = 0.05f
        }
        val pillPadH = 22f
        val pillW = pillTextPaint.measureText(modeLabel) + pillPadH * 2f + 16f
        val pillRect = RectF(rightEdge - pillW, 56f, rightEdge, 96f)
        canvas.drawRoundRect(
            pillRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileSurface },
        )
        canvas.drawRoundRect(
            pillRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairlineBorder
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            },
        )
        canvas.drawCircle(
            pillRect.left + 20f,
            pillRect.centerY(),
            4.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = electricCyan },
        )
        canvas.drawText(modeLabel, pillRect.left + 32f, pillRect.centerY() + 5.5f, pillTextPaint)

        // Subtle Header Rule
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hairlineBorder
            strokeWidth = 1.5f
        }
        canvas.drawLine(padX, 128f, rightEdge, 128f, dividerPaint)

        // 3. Hero Coordinates Block (Clean Cardinal + Tabular Signed Decimal)
        val sectionEyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 16f
            typeface = interSemiBold
            letterSpacing = 0.08f
        }
        canvas.drawText("LOCATION COORDINATES", padX, 170f, sectionEyebrowPaint)

        val cardinalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 52f
            typeface = jetBrainsMonoMedium
            fontFeatureSettings = "tnum"
        }
        canvas.drawText(CoordinateTextFormatter.formatCardinalLatitude(sample.latitude), padX, 234f, cardinalPaint)
        canvas.drawText(CoordinateTextFormatter.formatCardinalLongitude(sample.longitude), padX, 296f, cardinalPaint)

        val decimalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 22f
            typeface = jetBrainsMonoRegular
            fontFeatureSettings = "tnum"
        }
        val decimalLine = "${String.format(Locale.US, "%.6f", sample.latitude)}, ${String.format(Locale.US, "%.6f", sample.longitude)}"
        canvas.drawText(decimalLine, padX, 342f, decimalPaint)

        // 4. Crisp 4-up Metric Tiles (#F5F5F7, 1dp #E5E5EA border, 12dp tile radius)
        val providerLabel = sample.provider
            .ifBlank { "fused" }
            .uppercase(Locale.US)
            .take(10)
        val metrics = listOf(
            "ACCURACY" to "±${String.format(Locale.US, "%.1f", sample.accuracyMeters)} m",
            "SPEED" to "${String.format(Locale.US, "%.1f", sample.speedKmh)} km/h",
            "ALTITUDE" to (sample.altitudeMeters?.let { "${String.format(Locale.US, "%.1f", it)} m" } ?: "N/A"),
            "PROVIDER" to providerLabel,
        )

        val tilesTotalWidth = rightEdge - padX
        val tileGap = 16f
        val tileWidth = (tilesTotalWidth - tileGap * 3f) / 4f
        val tileTop = 386f
        val tileBottom = 496f
        val tileRadius = 18f // 12dp equivalent on 1200x630 canvas

        val tileFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileSurface }
        val tileBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hairlineBorder
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val tileLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 14f
            typeface = interSemiBold
            letterSpacing = 0.08f
        }

        metrics.forEachIndexed { idx, (label, value) ->
            val left = padX + idx * (tileWidth + tileGap)
            val rect = RectF(left, tileTop, left + tileWidth, tileBottom)
            canvas.drawRoundRect(rect, tileRadius, tileRadius, tileFillPaint)
            canvas.drawRoundRect(rect, tileRadius, tileRadius, tileBorderPaint)
            canvas.drawText(label, left + 20f, tileTop + 36f, tileLabelPaint)

            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryText
                typeface = jetBrainsMonoMedium
                fontFeatureSettings = "tnum"
                textSize = fitMetricSize(value, tileWidth - 40f, 27f, 20f)
            }
            canvas.drawText(value, left + 20f, tileTop + 80f, valuePaint)
        }

        // 5. Hairline Divider & Clean Footer Strip
        canvas.drawLine(padX, 532f, rightEdge, 532f, dividerPaint)

        val footerTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 18f
            typeface = interRegular
        }
        canvas.drawText(
            "Captured ${utcFormatter.format(Instant.ofEpochMilli(sample.timestampMillis))}",
            padX,
            574f,
            footerTimePaint,
        )

        val footerUrlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accessibleCyanLink
            textSize = 18f
            typeface = jetBrainsMonoRegular
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(sample.googleMapsUrl, rightEdge, 574f, footerUrlPaint)

        return bitmap
    }

    private fun fitMetricSize(
        value: String,
        maxWidthPx: Float,
        startSize: Float,
        minSize: Float,
    ): Float {
        var size = startSize
        val probe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = jetBrainsMonoMedium
            fontFeatureSettings = "tnum"
        }
        while (size > minSize) {
            probe.textSize = size
            if (probe.measureText(value) <= maxWidthPx) break
            size -= 1.5f
        }
        return size
    }

    private fun drawPulseMark(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        midnightNavy: Int,
        electricCyan: Int,
        brightCyan: Int,
    ) {
        canvas.drawCircle(cx, cy, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = midnightNavy })
        canvas.drawCircle(
            cx,
            cy,
            11f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = electricCyan
                style = Paint.Style.STROKE
                strokeWidth = 3.2f
            },
        )
        canvas.drawCircle(cx, cy, 4.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brightCyan })
    }

    companion object {
        fun shareCoordinateCard(
            context: Context,
            sample: LocationSample,
            card: CoordinateImageCard,
        ) {
            val cacheFolder = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val imageFile = File(cacheFolder, card.fileName)
            imageFile.writeBytes(card.pngBytes)

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile,
            )
            val summary = "GeoPulse Coordinates (${TemplateFormatter.formatTimestamp(sample.timestampMillis)})\n" +
                "${String.format(Locale.US, "%.6f", sample.latitude)}, ${String.format(Locale.US, "%.6f", sample.longitude)}\n" +
                sample.googleMapsUrl
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, summary)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Coordinate Card"))
        }

        fun saveToGallery(
            context: Context,
            sample: LocationSample,
            card: CoordinateImageCard,
        ): Result<Uri> = runCatching {
            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
                .withZone(ZoneOffset.UTC)
                .format(Instant.ofEpochMilli(sample.timestampMillis))
            val prefix = if (card.fileName == CoordinateImageCard.MAP_FILENAME) "GeoPulse_Map_" else "GeoPulse_"
            val displayName = "$prefix$stamp.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GeoPulse")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to allocate gallery image entry")
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(card.pngBytes)
                } ?: error("Unable to write PNG bytes to MediaStore")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                val root = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: File(context.filesDir, "Pictures").apply { mkdirs() }
                val geoDir = File(root, "GeoPulse").apply { mkdirs() }
                val outFile = File(geoDir, displayName)
                outFile.writeBytes(card.pngBytes)
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile,
                )
            }
        }
    }
}
