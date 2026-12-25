package dev.geopulse.app.service

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.geopulse.app.data.location.TrackingStateHolder
import dev.geopulse.app.data.network.DefaultDestinationDispatcher
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LocationTrackingService : LifecycleService() {

    @Inject lateinit var locationClient: LocationClient
    @Inject lateinit var dispatcher: DefaultDestinationDispatcher
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var diagnosticsRepository: DiagnosticsRepository
    @Inject lateinit var stateHolder: TrackingStateHolder
    @Inject lateinit var notificationHelper: TrackingNotificationHelper

    private var trackingJob: Job? = null
    private var activeScheduleLabel: String? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                activeScheduleLabel = intent.getStringExtra(EXTRA_SCHEDULE_NAME)
                startOrResumeTracking(isResume = false)
            }
            ACTION_RESUME -> startOrResumeTracking(isResume = true)
            ACTION_PAUSE -> pauseTracking()
            ACTION_STOP -> stopTrackingAndService()
            null -> {
                // Service restarted by system: only continue if permission & user periodic flag remain true
                lifecycleScope.launch {
                    val cfg = settingsRepository.trackingConfig.first()
                    if (cfg.periodicEnabled && cfg.trackingMasterEnabled && hasLocationPermission()) {
                        startOrResumeTracking(isResume = true)
                    } else {
                        stopTrackingAndService()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startOrResumeTracking(isResume: Boolean) {
        if (!hasLocationPermission()) {
            lifecycleScope.launch {
                diagnosticsRepository.log(
                    DiagnosticLevel.ERROR,
                    "LocationService",
                    "Blocked foreground service start: runtime location permission missing.",
                )
                stateHolder.setStatus(
                    status = TrackingStatus.IDLE,
                    error = "Location permission is required before starting tracking.",
                )
                stopSelf()
            }
            return
        }

        lifecycleScope.launch {
            val cfg = settingsRepository.trackingConfig.first()
            if (!cfg.trackingMasterEnabled) {
                stateHolder.setStatus(
                    status = TrackingStatus.IDLE,
                    error = "Location tracking is disabled in Privacy settings.",
                )
                stopSelf()
                return@launch
            }

            if (!locationClient.isLocationEnabled()) {
                diagnosticsRepository.log(
                    DiagnosticLevel.WARN,
                    "LocationService",
                    "Device GPS/location setting is off.",
                )
                stateHolder.setStatus(
                    status = TrackingStatus.IDLE,
                    error = "Device location (GPS) is turned off.",
                )
                stopSelf()
                return@launch
            }

            val intervalMillis = cfg.intervalMillis
            val nextAt = System.currentTimeMillis() + intervalMillis
            stateHolder.setStatus(
                status = TrackingStatus.TRACKING,
                scheduleName = activeScheduleLabel,
                nextUpdateAtMillis = nextAt,
            )

            val initialNotification = notificationHelper.buildTrackingNotification(
                paused = false,
                lastSample = stateHolder.state.value.lastSample,
                intervalMinutes = cfg.intervalMinutes,
            )
            try {
                val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this@LocationTrackingService,
                    TrackingNotificationHelper.NOTIFICATION_ID,
                    initialNotification,
                    fgType,
                )
            } catch (sec: SecurityException) {
                diagnosticsRepository.log(
                    DiagnosticLevel.ERROR,
                    "LocationService",
                    "Foreground service denied by OS (${sec.javaClass.simpleName}).",
                )
                stateHolder.setStatus(
                    status = TrackingStatus.IDLE,
                    error = "OS blocked location foreground service. Grant Fine & Notification permissions.",
                )
                stopSelf()
                return@launch
            }

            if (!isResume) {
                diagnosticsRepository.log(
                    DiagnosticLevel.INFO,
                    "LocationService",
                    "Started user-initiated tracking (interval=${cfg.intervalMinutes}m).",
                )
            } else {
                diagnosticsRepository.log(
                    DiagnosticLevel.INFO,
                    "LocationService",
                    "Resumed tracking session.",
                )
            }

            trackingJob?.cancel()
            trackingJob = lifecycleScope.launch {
                // Capture an immediate fix on start so user gets prompt confirmation
                locationClient.getCurrentLocation(cfg.highAccuracy)
                    .onSuccess { sample ->
                        val summary = dispatcher.dispatchSample(sample, TriggerMode.PERIODIC)
                        stateHolder.recordSample(
                            sample = sample,
                            nextUpdateAtMillis = System.currentTimeMillis() + intervalMillis,
                            deliverySummary = summary.summaryText(),
                        )
                        notificationHelper.updateNotification(
                            paused = false,
                            lastSample = sample,
                            intervalMinutes = cfg.intervalMinutes,
                            deliverySummary = summary.summaryText(),
                        )
                    }
                    .onFailure { err ->
                        stateHolder.setError(err.message ?: "Waiting for GPS signal...")
                    }

                locationClient.locationUpdates(
                    intervalMillis = intervalMillis,
                    minDistanceMeters = cfg.minDistanceMeters,
                    highAccuracy = cfg.highAccuracy,
                )
                    .catch { err ->
                        diagnosticsRepository.log(
                            DiagnosticLevel.ERROR,
                            "LocationService",
                            "Location stream error: ${err.message ?: err.javaClass.simpleName}",
                        )
                        stateHolder.setError(err.message ?: "GPS signal lost")
                    }
                    .collect { sample ->
                        val currentCfg = settingsRepository.trackingConfig.first()
                        if (!currentCfg.trackingMasterEnabled) {
                            stopTrackingAndService()
                            return@collect
                        }
                        val summary = dispatcher.dispatchSample(sample, TriggerMode.PERIODIC)
                        stateHolder.recordSample(
                            sample = sample,
                            nextUpdateAtMillis = System.currentTimeMillis() + currentCfg.intervalMillis,
                            deliverySummary = summary.summaryText(),
                        )
                        notificationHelper.updateNotification(
                            paused = false,
                            lastSample = sample,
                            intervalMinutes = currentCfg.intervalMinutes,
                            deliverySummary = summary.summaryText(),
                        )
                    }
            }
        }
    }

    private fun pauseTracking() {
        trackingJob?.cancel()
        trackingJob = null
        lifecycleScope.launch {
            val cfg = settingsRepository.trackingConfig.first()
            stateHolder.setStatus(
                status = TrackingStatus.PAUSED,
                scheduleName = activeScheduleLabel,
                nextUpdateAtMillis = null,
            )
            notificationHelper.updateNotification(
                paused = true,
                lastSample = stateHolder.state.value.lastSample,
                intervalMinutes = cfg.intervalMinutes,
            )
            diagnosticsRepository.log(
                DiagnosticLevel.INFO,
                "LocationService",
                "Tracking paused by user.",
            )
        }
    }

    private fun stopTrackingAndService() {
        trackingJob?.cancel()
        trackingJob = null
        lifecycleScope.launch {
            settingsRepository.updateTrackingConfig { it.copy(periodicEnabled = false) }
            stateHolder.setStatus(TrackingStatus.IDLE)
            diagnosticsRepository.log(
                DiagnosticLevel.INFO,
                "LocationService",
                "Tracking stopped by user.",
            )
            ServiceCompat.stopForeground(this@LocationTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "dev.geopulse.app.action.START_TRACKING"
        const val ACTION_PAUSE = "dev.geopulse.app.action.PAUSE_TRACKING"
        const val ACTION_RESUME = "dev.geopulse.app.action.RESUME_TRACKING"
        const val ACTION_STOP = "dev.geopulse.app.action.STOP_TRACKING"
        const val EXTRA_SCHEDULE_NAME = "extra_schedule_name"
    }
}
