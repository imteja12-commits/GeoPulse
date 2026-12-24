package dev.geopulse.app.data.location

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.geopulse.app.data.network.DefaultDestinationDispatcher
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import dev.geopulse.app.service.LocationTrackingService
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Singleton
class DefaultTrackingController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationClient: LocationClient,
    private val dispatcher: DefaultDestinationDispatcher,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: LocationHistoryRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
    private val stateHolder: TrackingStateHolder,
) : TrackingController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        scope.launch {
            stateHolder.seedLastSample(historyRepository.getLatestSample())
        }
    }

    override val state: StateFlow<TrackingState> = stateHolder.state

    override suspend fun requestOneTimeLocation(): Result<LocationSample> {
        val cfg = settingsRepository.trackingConfig.first()
        if (!cfg.trackingMasterEnabled) {
            val err = IllegalStateException("Tracking is disabled in Privacy & Permissions settings.")
            stateHolder.setError(err.message)
            return Result.failure(err)
        }

        val previousStatus = stateHolder.state.value.status
        if (previousStatus == TrackingStatus.IDLE) {
            stateHolder.setStatus(TrackingStatus.ONE_TIME_FETCHING)
        }

        val result = locationClient.getCurrentLocation(cfg.highAccuracy)
        return result.fold(
            onSuccess = { sample ->
                val summary = dispatcher.dispatchSample(sample, TriggerMode.ONE_TIME)
                stateHolder.recordSample(
                    sample = sample,
                    nextUpdateAtMillis = stateHolder.state.value.nextUpdateAtMillis,
                    deliverySummary = summary.summaryText(),
                    appendToTrail = previousStatus == TrackingStatus.TRACKING,
                )
                if (previousStatus == TrackingStatus.IDLE) {
                    stateHolder.setStatus(TrackingStatus.IDLE)
                }
                diagnosticsRepository.log(
                    DiagnosticLevel.INFO,
                    "OneTimeLocation",
                    "Captured one-time fix (±${sample.accuracyMeters.toInt()}m): ${summary.summaryText()}",
                )
                Result.success(sample)
            },
            onFailure = { error ->
                if (previousStatus == TrackingStatus.IDLE) {
                    stateHolder.setStatus(TrackingStatus.IDLE, error = error.message)
                } else {
                    stateHolder.setError(error.message)
                }
                diagnosticsRepository.log(
                    DiagnosticLevel.WARN,
                    "OneTimeLocation",
                    "One-time location failed: ${error.message ?: error.javaClass.simpleName}",
                )
                Result.failure(error)
            },
        )
    }

    override suspend fun startPeriodicTracking(scheduleName: String?) {
        val cfg = settingsRepository.trackingConfig.first()
        if (!cfg.trackingMasterEnabled) {
            stateHolder.setError("Location tracking is disabled in Privacy settings.")
            return
        }
        settingsRepository.updateTrackingConfig { it.copy(periodicEnabled = true) }
        val intent = Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_START
            if (!scheduleName.isNullOrBlank()) {
                putExtra(LocationTrackingService.EXTRA_SCHEDULE_NAME, scheduleName)
            }
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override suspend fun pauseTracking() {
        val intent = Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_PAUSE
        }
        context.startService(intent)
    }

    override suspend fun resumeTracking() {
        val intent = Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_RESUME
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override suspend fun stopTracking() {
        settingsRepository.updateTrackingConfig { it.copy(periodicEnabled = false) }
        val intent = Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        stateHolder.setStatus(TrackingStatus.IDLE)
    }

    override fun clearError() {
        stateHolder.setError(null)
    }
}
