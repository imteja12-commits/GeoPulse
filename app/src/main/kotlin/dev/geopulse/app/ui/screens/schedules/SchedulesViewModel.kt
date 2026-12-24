package dev.geopulse.app.ui.screens.schedules

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import dev.geopulse.app.service.LocationPulseWorker
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SchedulesUiState(
    val config: TrackingConfig = TrackingConfig(),
    val schedules: List<ScheduleItem> = emptyList(),
)

@HiltViewModel
class SchedulesViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: LocationHistoryRepository,
    private val trackingController: TrackingController,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val uiState: StateFlow<SchedulesUiState> = combine(
        settingsRepository.trackingConfig,
        historyRepository.schedules,
    ) { cfg, items ->
        SchedulesUiState(config = cfg, schedules = items)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SchedulesUiState(),
    )

    fun saveDefaultScheduleSettings(
        periodicEnabled: Boolean,
        intervalMinutes: Int,
        minDistanceMeters: Float,
        minSpeedKmh: Float,
        highAccuracy: Boolean,
    ) {
        viewModelScope.launch {
            val safeInterval = intervalMinutes.coerceIn(1, 1440)
            settingsRepository.updateTrackingConfig {
                it.copy(
                    periodicEnabled = periodicEnabled,
                    intervalMinutes = safeInterval,
                    minDistanceMeters = minDistanceMeters.coerceAtLeast(0f),
                    minSpeedKmh = minSpeedKmh.coerceAtLeast(0f),
                    highAccuracy = highAccuracy,
                )
            }
            if (periodicEnabled) {
                LocationPulseWorker.schedule(appContext, safeInterval)
                trackingController.startPeriodicTracking("Default (${safeInterval}m)")
                _events.tryEmit("Periodic tracking scheduled every $safeInterval min.")
            } else {
                LocationPulseWorker.cancel(appContext)
                trackingController.stopTracking()
                _events.tryEmit("Periodic schedule saved (disabled).")
            }
        }
    }

    fun addSchedule(label: String, intervalMinutes: Int, minDistanceMeters: Float, highAccuracy: Boolean) {
        viewModelScope.launch {
            val safeInterval = intervalMinutes.coerceIn(1, 1440)
            val now = System.currentTimeMillis()
            val item = ScheduleItem(
                id = UUID.randomUUID().toString(),
                label = label.trim().ifBlank { "Every $safeInterval min" },
                intervalMinutes = safeInterval,
                minDistanceMeters = minDistanceMeters.coerceAtLeast(0f),
                highAccuracy = highAccuracy,
                enabled = true,
                createdAtMillis = now,
                nextTriggerAtMillis = now + safeInterval * 60_000L,
            )
            historyRepository.upsertSchedule(item)
            _events.tryEmit("Schedule '${item.label}' saved.")
        }
    }

    fun activateSchedule(item: ScheduleItem) {
        viewModelScope.launch {
            historyRepository.setScheduleEnabled(item.id, true)
            settingsRepository.updateTrackingConfig {
                it.copy(
                    periodicEnabled = true,
                    intervalMinutes = item.intervalMinutes,
                    minDistanceMeters = item.minDistanceMeters,
                    highAccuracy = item.highAccuracy,
                )
            }
            LocationPulseWorker.schedule(appContext, item.intervalMinutes)
            trackingController.startPeriodicTracking(item.label)
            _events.tryEmit("Started '${item.label}' tracking.")
        }
    }

    fun toggleSchedule(item: ScheduleItem, enabled: Boolean) {
        viewModelScope.launch {
            historyRepository.setScheduleEnabled(item.id, enabled)
            if (!enabled) {
                LocationPulseWorker.cancel(appContext)
            }
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            historyRepository.deleteSchedule(id)
            _events.tryEmit("Schedule deleted.")
        }
    }
}
