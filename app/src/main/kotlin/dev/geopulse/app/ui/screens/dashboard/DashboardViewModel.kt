package dev.geopulse.app.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val trackingState: TrackingState = TrackingState(),
    val config: TrackingConfig = TrackingConfig(),
    val destinations: List<Destination> = emptyList(),
    val isSendingOneTime: Boolean = false,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val trackingController: TrackingController,
    settingsRepository: SettingsRepository,
    destinationRepository: DestinationRepository,
) : ViewModel() {

    private val isSendingOneTime = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val uiState: StateFlow<DashboardUiState> = combine(
        trackingController.state,
        settingsRepository.trackingConfig,
        destinationRepository.destinations,
        isSendingOneTime,
    ) { tracking, cfg, dests, sending ->
        DashboardUiState(
            trackingState = tracking,
            config = cfg,
            destinations = dests,
            isSendingOneTime = sending,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(),
    )

    fun startTracking() {
        viewModelScope.launch {
            trackingController.startPeriodicTracking()
        }
    }

    fun pauseTracking() {
        viewModelScope.launch {
            trackingController.pauseTracking()
        }
    }

    fun resumeTracking() {
        viewModelScope.launch {
            trackingController.resumeTracking()
        }
    }

    fun stopTracking() {
        viewModelScope.launch {
            trackingController.stopTracking()
            _events.tryEmit("Tracking stopped.")
        }
    }

    fun sendOneTimeLocation() {
        if (isSendingOneTime.value) return
        viewModelScope.launch {
            isSendingOneTime.value = true
            val result: Result<LocationSample> = trackingController.requestOneTimeLocation()
            isSendingOneTime.value = false
            result.fold(
                onSuccess = {
                    val msg = trackingController.state.value.lastDeliverySummary ?: "Location captured."
                    _events.tryEmit(msg)
                },
                onFailure = { err ->
                    _events.tryEmit(err.message ?: "Unable to obtain current location.")
                },
            )
        }
    }

    fun dismissError() {
        trackingController.clearError()
    }
}
