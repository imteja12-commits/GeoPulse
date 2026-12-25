package dev.geopulse.app.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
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
import kotlin.math.cos
import kotlin.math.sin

@Singleton
class AndroidCoordinateCardRenderer @Inject constructor() : CoordinateCardRenderer {

    private val utcFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'")
        .withZone(ZoneOffset.UTC)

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
        trail: List<LocationSample> = emptyList(),
        subtitle: String? = null,
    ): Bitmap {
        val w = CoordinateImageCard.WIDTH
        val h = CoordinateImageCard.HEIGHT
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background Midnight Navy Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                Color.parseColor("#07111E"),
                Color.parseColor("#0E233E"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // 2. Subtle Coordinate Grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(14, 255, 255, 255)
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
        }
        var gx = 60f
        while (gx < w) {
            canvas.drawLine(gx, 0f, gx, h.toFloat(), gridPaint)
            gx += 60f
        }
        var gy = 60f
        while (gy < h) {
            canvas.drawLine(0f, gy, w.toFloat(), gy, gridPaint)
            gy += 60f
        }

        // 3. Outer Telemetry Border Frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 34, 211, 238)
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawRoundRect(RectF(28f, 28f, w - 28f, h - 28f), 28f, 28f, framePaint)

        // 4. Right-side Radar Visualization Glow + Concentric Range Rings
        val rcx = 964f
        val rcy = 252f
        val maxR = 148f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                rcx,
                rcy,
                maxR * 1.45f,
                Color.argb(44, 0, 180, 216),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(rcx, rcy, maxR * 1.45f, glowPaint)

        val radarRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(64, 34, 211, 238)
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        listOf(0.36f, 0.68f, 1.0f).forEach { f ->
            canvas.drawCircle(rcx, rcy, maxR * f, radarRingPaint)
        }
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 159, 176, 196)
            strokeWidth = 1.5f
        }
        canvas.drawLine(rcx - maxR - 14f, rcy, rcx + maxR + 14f, rcy, axisPaint)
        canvas.drawLine(rcx, rcy - maxR - 14f, rcx, rcy + maxR + 14f, axisPaint)

        // Compass Labels
        val compassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9FB0C4")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("N", rcx, rcy - maxR - 20f, compassPaint)
        canvas.drawText("S", rcx, rcy + maxR + 32f, compassPaint)
        canvas.drawText("W", rcx - maxR - 26f, rcy + 6f, compassPaint)
        canvas.drawText("E", rcx + maxR + 26f, rcy + 6f, compassPaint)

        // Trail Path on Radar (if multiple samples exist)
        if (trail.size >= 2) {
            val scalePerDeg = 95_000f
            val trailPath = Path()
            trail.forEachIndexed { idx, pt ->
                val dx = ((pt.longitude - sample.longitude) * scalePerDeg).toFloat()
                    .coerceIn(-maxR * 0.85f, maxR * 0.85f)
                val dy = (-(pt.latitude - sample.latitude) * scalePerDeg).toFloat()
                    .coerceIn(-maxR * 0.85f, maxR * 0.85f)
                if (idx == 0) trailPath.moveTo(rcx + dx, rcy + dy) else trailPath.lineTo(rcx + dx, rcy + dy)
            }
            val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                strokeWidth = 4f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(trailPath, trailPaint)
        }

        // Bearing Arrow & Beacon Core
        val accRadius = ((sample.accuracyMeters.coerceIn(5f, 80f) / 80f) * maxR * 0.55f).coerceAtLeast(22f)
        canvas.drawCircle(
            rcx,
            rcy,
            accRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 0, 180, 216) },
        )
        canvas.drawCircle(
            rcx,
            rcy,
            accRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22D3EE")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            },
        )
        sample.bearingDegrees?.let { bearing ->
            val rad = Math.toRadians((bearing - 90f).toDouble())
            val tx = rcx + (maxR * 0.52f * cos(rad)).toFloat()
            val ty = rcy + (maxR * 0.52f * sin(rad)).toFloat()
            canvas.drawLine(
                rcx,
                rcy,
                tx,
                ty,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#67E8F9")
                    strokeWidth = 4.5f
                    strokeCap = Paint.Cap.ROUND
                },
            )
        }
        canvas.drawCircle(rcx, rcy, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(rcx, rcy, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00B4D8") })

        // 5. Header Row (Brand Badge + Title + Mode Pill)
        drawMiniGeoPulsePin(canvas, 82f, 88f, 20f)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        canvas.drawText("GeoPulse", 116f, 94f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#67E8F9")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(
            (subtitle?.takeIf { it.isNotBlank() } ?: "COORDINATE SNAPSHOT").uppercase(Locale.US),
            116f,
            122f,
            subPaint,
        )

        val modeText = when (mode) {
            TriggerMode.ONE_TIME -> "ONE-TIME FIX"
            TriggerMode.PERIODIC -> "PERIODIC TRACKING"
            TriggerMode.SCHEDULED_WINDOW -> "SCHEDULED FIX"
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5F3FF")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val pillW = pillTextPaint.measureText(modeText) + 40f
        val pillRect = RectF(1136f - pillW, 64f, 1136f, 108f)
        canvas.drawRoundRect(
            pillRect,
            22f,
            22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#004C5E") },
        )
        canvas.drawText(modeText, pillRect.left + 20f, pillRect.top + 29f, pillTextPaint)

        // 6. Hero Coordinates Typography (Left Column)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.10f
        }
        canvas.drawText("GPS COORDINATES", 68f, 182f, labelPaint)

        val coordHeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(CoordinateTextFormatter.formatCardinalLatitude(sample.latitude), 68f, 248f, coordHeroPaint)
        canvas.drawText(CoordinateTextFormatter.formatCardinalLongitude(sample.longitude), 68f, 316f, coordHeroPaint)

        val decimalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9FB0C4")
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val decimalLine = "${String.format(Locale.US, "%.6f", sample.latitude)}, ${String.format(Locale.US, "%.6f", sample.longitude)}"
        canvas.drawText(decimalLine, 68f, 366f, decimalPaint)

        // 7. Bottom Telemetry Metric Tiles
        val fourthTileLabel: String
        val fourthTileValue: String
        if (sample.batteryPercent != null) {
            fourthTileLabel = "BATTERY"
            fourthTileValue = "${sample.batteryPercent}%"
        } else if (sample.bearingDegrees != null) {
            fourthTileLabel = "HEADING"
            fourthTileValue = "${sample.bearingDegrees.toInt()}°"
        } else {
            fourthTileLabel = "PROVIDER"
            fourthTileValue = sample.provider.uppercase(Locale.US).take(10)
        }

        val metrics = listOf(
            "ACCURACY" to "±${String.format(Locale.US, "%.1f", sample.accuracyMeters)} m",
            "SPEED" to "${String.format(Locale.US, "%.1f", sample.speedKmh)} km/h",
            "ALTITUDE" to (sample.altitudeMeters?.let { "${String.format(Locale.US, "%.1f", it)} m" } ?: "N/A"),
            fourthTileLabel to fourthTileValue,
        )

        val tileStartX = 68f
        val totalTilesWidth = 1064f
        val tileGap = 18f
        val tileWidth = (totalTilesWidth - tileGap * 3) / 4f
        val tileTop = 418f
        val tileBottom = 526f

        val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#122033") }
        val tileStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#253750")
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val tileLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9FB0C4")
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val tileValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        metrics.forEachIndexed { idx, (k, v) ->
            val left = tileStartX + idx * (tileWidth + tileGap)
            val rect = RectF(left, tileTop, left + tileWidth, tileBottom)
            canvas.drawRoundRect(rect, 18f, 18f, tileBgPaint)
            canvas.drawRoundRect(rect, 18f, 18f, tileStrokePaint)
            canvas.drawText(k, left + 22f, tileTop + 36f, tileLabelPaint)
            canvas.drawText(v, left + 22f, tileTop + 82f, tileValuePaint)
        }

        // 8. Footer Strip
        val footerTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9FB0C4")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            "Captured ${utcFormatter.format(Instant.ofEpochMilli(sample.timestampMillis))}",
            68f,
            574f,
            footerTimePaint,
        )

        val footerMapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(sample.googleMapsUrl, 1132f, 574f, footerMapPaint)

        return bitmap
    }

    private fun drawMiniGeoPulsePin(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 34, 211, 238) }
        canvas.drawCircle(cx, cy, radius * 1.45f, auraPaint)

        val path = Path().apply {
            addCircle(cx, cy - radius * 0.15f, radius * 0.85f, Path.Direction.CW)
            moveTo(cx - radius * 0.72f, cy + radius * 0.25f)
            lineTo(cx, cy + radius * 1.25f)
            lineTo(cx + radius * 0.72f, cy + radius * 0.25f)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00B4D8") })
        canvas.drawCircle(
            cx,
            cy - radius * 0.15f,
            radius * 0.42f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE },
        )
        canvas.drawCircle(
            cx,
            cy - radius * 0.15f,
            radius * 0.20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E233E") },
        )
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
            val displayName = "GeoPulse_$stamp.png"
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
        }
    }
}
