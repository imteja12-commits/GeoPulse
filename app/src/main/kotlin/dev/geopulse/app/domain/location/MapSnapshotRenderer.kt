package dev.geopulse.app.domain.location

import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.TrackingConfig

sealed interface MapSnapshotOutcome {
    data class Disabled(val hint: String = MapSnapshotConfig.DISABLED_HINT) : MapSnapshotOutcome
    data class Ready(val card: CoordinateImageCard) : MapSnapshotOutcome
    data class Failed(val reason: String) : MapSnapshotOutcome
}

interface MapSnapshotRenderer {
    suspend fun renderMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ): MapSnapshotOutcome

    fun clearCache()
}
