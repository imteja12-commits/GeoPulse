package dev.geopulse.app.data.location

import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.model.TrackingStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class TrackingStateHolder @Inject constructor() {
    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    fun setStatus(
        status: TrackingStatus,
        scheduleName: String? = null,
        nextUpdateAtMillis: Long? = null,
        error: String? = null,
    ) {
        _state.update { current ->
            current.copy(
                status = status,
                activeScheduleName = scheduleName ?: if (status == TrackingStatus.IDLE) null else current.activeScheduleName,
                nextUpdateAtMillis = nextUpdateAtMillis,
                lastErrorMessage = error,
                totalUpdatesInSession = if (status == TrackingStatus.IDLE) 0 else current.totalUpdatesInSession,
                trail = if (status == TrackingStatus.IDLE) emptyList() else current.trail,
            )
        }
    }

    fun recordSample(
        sample: LocationSample,
        nextUpdateAtMillis: Long? = null,
        deliverySummary: String? = null,
        appendToTrail: Boolean = true,
    ) {
        _state.update { current ->
            val updatedTrail = if (appendToTrail) {
                (current.trail + sample).takeLast(120)
            } else {
                current.trail
            }
            current.copy(
                lastSample = sample,
                trail = updatedTrail,
                nextUpdateAtMillis = nextUpdateAtMillis,
                totalUpdatesInSession = if (appendToTrail) current.totalUpdatesInSession + 1 else current.totalUpdatesInSession,
                lastDeliverySummary = deliverySummary ?: current.lastDeliverySummary,
                lastErrorMessage = null,
            )
        }
    }

    fun seedLastSample(sample: LocationSample?) {
        if (sample == null) return
        _state.update { current ->
            if (current.lastSample == null) current.copy(lastSample = sample) else current
        }
    }

    fun setError(message: String?) {
        _state.update { it.copy(lastErrorMessage = message) }
    }
}
