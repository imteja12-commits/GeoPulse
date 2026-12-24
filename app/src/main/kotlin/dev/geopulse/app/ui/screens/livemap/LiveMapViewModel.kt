package dev.geopulse.app.ui.screens.livemap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.BuildConfig
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.TrackingState
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LiveMapUiState(
    val trackingState: TrackingState = TrackingState(),
    val isMapsConfigured: Boolean = false,
    val isPlayServicesAvailable: Boolean = false,
    val isPinging: Boolean = false,
)

@HiltViewModel
class LiveMapViewModel @Inject constructor(
    private val trackingController: TrackingController,
    private val locationClient: LocationClient,
) : ViewModel() {

    private val isPinging = MutableStateFlow(false)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val mapsAvailable: Boolean by lazy {
        val key = BuildConfig.MAPS_API_KEY
        key.isNotBlank() && key != "UNCONFIGURED" && !key.startsWith("YOUR_")
    }

    val uiState: StateFlow<LiveMapUiState> = combine(
        trackingController.state,
        isPinging,
    ) { tracking, pinging ->
        LiveMapUiState(
            trackingState = tracking,
            isMapsConfigured = mapsAvailable,
            isPlayServicesAvailable = locationClient.isPlayServicesAvailable(),
            isPinging = pinging,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LiveMapUiState(
            isMapsConfigured = mapsAvailable,
            isPlayServicesAvailable = locationClient.isPlayServicesAvailable(),
        ),
    )

    fun pingNow() {
        if (isPinging.value) return
        viewModelScope.launch {
            isPinging.value = true
            trackingController.requestOneTimeLocation()
                .onSuccess { _events.tryEmit("Map centered on fresh GPS fix.") }
                .onFailure { err -> _events.tryEmit(err.message ?: "GPS fix unavailable.") }
            isPinging.value = false
        }
    }

    fun startTracking() {
        viewModelScope.launch { trackingController.startPeriodicTracking() }
    }

    fun pauseTracking() {
        viewModelScope.launch { trackingController.pauseTracking() }
    }

    fun resumeTracking() {
        viewModelScope.launch { trackingController.resumeTracking() }
    }

    fun stopTracking() {
        viewModelScope.launch {
            trackingController.stopTracking()
            _events.tryEmit("Tracking stopped.")
        }
    }
}
