package dev.geopulse.app.domain.location

import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import java.util.Locale
import kotlin.math.abs

data class CoordinateImageCard(
    val pngBytes: ByteArray,
    val width: Int,
    val height: Int,
    val fileName: String = DEFAULT_FILENAME,
) {
    companion object {
        const val WIDTH = 1200
        const val HEIGHT = 630
        const val DEFAULT_FILENAME = "geopulse-coordinates.png"
        const val MAP_FILENAME = "geopulse-map.png"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CoordinateImageCard) return false
        return width == other.width && height == other.height && fileName == other.fileName && pngBytes.contentEquals(other.pngBytes)
    }

    override fun hashCode(): Int {
        var result = pngBytes.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + fileName.hashCode()
        return result
    }
}

interface CoordinateCardRenderer {
    fun renderCard(
        sample: LocationSample,
        mode: TriggerMode = TriggerMode.ONE_TIME,
        trail: List<LocationSample> = emptyList(),
        subtitle: String? = null,
    ): CoordinateImageCard
}

object CoordinateTextFormatter {
    fun formatCardinalLatitude(lat: Double): String {
        val hemisphere = if (lat >= 0.0) "N" else "S"
        return "${String.format(Locale.US, "%.6f", abs(lat))}° $hemisphere"
    }

    fun formatCardinalLongitude(lon: Double): String {
        val hemisphere = if (lon >= 0.0) "E" else "W"
        return "${String.format(Locale.US, "%.6f", abs(lon))}° $hemisphere"
    }
}
