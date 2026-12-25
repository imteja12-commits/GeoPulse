package dev.geopulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class MapSnapshotProvider(
    val displayName: String,
    val description: String,
) {
    GOOGLE_STATIC_MAPS(
        displayName = "Google Static Maps",
        description = "High-resolution satellite/hybrid map imagery via maps.googleapis.com",
    ),
    MAPBOX_STATIC(
        displayName = "Mapbox Static",
        description = "Satellite-streets static tiles via api.mapbox.com",
    ),
    NONE(
        displayName = "None (Disabled)",
        description = "Generate only the offline Coordinate Card without outbound map requests",
    ),
}

@Serializable
enum class MapSnapshotStyle(
    val displayName: String,
    val googleMapType: String,
    val mapboxStyleId: String,
) {
    HYBRID(
        displayName = "Hybrid (Satellite + Labels)",
        googleMapType = "hybrid",
        mapboxStyleId = "satellite-streets-v12",
    ),
    SATELLITE(
        displayName = "Satellite",
        googleMapType = "satellite",
        mapboxStyleId = "satellite-v9",
    ),
    ROADMAP(
        displayName = "Roadmap",
        googleMapType = "roadmap",
        mapboxStyleId = "streets-v12",
    ),
}

/**
 * Encrypted Map Snapshot configuration (DataStore + Tink).
 * Overrides toString() so API keys are never logged.
 */
@Serializable
data class MapSnapshotConfig(
    val enabled: Boolean = false,
    val provider: MapSnapshotProvider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
    val apiKey: String = "",
    val style: MapSnapshotStyle = MapSnapshotStyle.HYBRID,
    val zoom: Int = DEFAULT_ZOOM,
) {
    val clampedZoom: Int
        get() = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    val isConfiguredAndEnabled: Boolean
        get() = enabled && provider != MapSnapshotProvider.NONE && apiKey.isNotBlank()

    override fun toString(): String =
        "MapSnapshotConfig(enabled=$enabled, provider=$provider, style=$style, zoom=$clampedZoom, hasApiKey=${apiKey.isNotBlank()})"

    companion object {
        const val MIN_ZOOM = 1
        const val MAX_ZOOM = 20
        const val DEFAULT_ZOOM = 16
        const val DISABLED_HINT = "Map image disabled — add a Maps API key in Settings → Map Snapshot to enable."
    }
}
