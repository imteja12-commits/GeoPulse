package dev.geopulse.app.ui.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

sealed interface MapPreviewState {
    data object Loading : MapPreviewState
    data class Disabled(val hint: String = MapSnapshotConfig.DISABLED_HINT) : MapPreviewState
    data class Ready(val card: CoordinateImageCard) : MapPreviewState
    data class Error(val reason: String) : MapPreviewState
}

@HiltViewModel
class CoordinateCardPreviewViewModel @Inject constructor(
    private val coordinateCardRenderer: CoordinateCardRenderer,
    private val mapSnapshotRenderer: MapSnapshotRenderer,
    private val mapSnapshotRepository: MapSnapshotRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val activeSampleKey = MutableStateFlow<LocationSample?>(null)
    private val _mapState = MutableStateFlow<MapPreviewState>(MapPreviewState.Loading)
    val mapState: StateFlow<MapPreviewState> = _mapState.asStateFlow()

    private val retryNonce = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            combine(
                activeSampleKey,
                mapSnapshotRepository.config,
                settingsRepository.trackingConfig,
                retryNonce,
            ) { sample, mapConfig, trackingConfig, _ ->
                Triple(sample, mapConfig, trackingConfig)
            }.collect { (sample, mapConfig, trackingConfig) ->
                if (sample == null) return@collect
                resolveMapSnapshot(sample, mapConfig, trackingConfig)
            }
        }
    }

    fun renderOfflineCard(
        sample: LocationSample,
        mode: TriggerMode,
        trail: List<LocationSample>,
    ): CoordinateImageCard = coordinateCardRenderer.renderCard(
        sample = sample,
        mode = mode,
        trail = trail,
    )

    fun loadMapForSample(sample: LocationSample) {
        if (activeSampleKey.value != sample) {
            _mapState.value = MapPreviewState.Loading
            activeSampleKey.value = sample
        }
    }

    fun retryMap(sample: LocationSample) {
        mapSnapshotRenderer.clearCache()
        _mapState.value = MapPreviewState.Loading
        activeSampleKey.value = sample
        retryNonce.value += 1
    }

    private suspend fun resolveMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ) {
        if (!mapConfig.isConfiguredAndEnabled) {
            _mapState.value = MapPreviewState.Disabled(MapSnapshotConfig.DISABLED_HINT)
            return
        }
        if (!trackingConfig.prominentDisclosureAccepted) {
            _mapState.value = MapPreviewState.Disabled(
                "Map image disabled — accept location disclosure in Settings → Privacy to enable.",
            )
            return
        }
        _mapState.value = MapPreviewState.Loading
        _mapState.value = when (val outcome = mapSnapshotRenderer.renderMapSnapshot(sample, mapConfig, trackingConfig)) {
            is MapSnapshotOutcome.Disabled -> MapPreviewState.Disabled(outcome.hint)
            is MapSnapshotOutcome.Ready -> MapPreviewState.Ready(outcome.card)
            is MapSnapshotOutcome.Failed -> MapPreviewState.Error(outcome.reason)
        }
    }
}
