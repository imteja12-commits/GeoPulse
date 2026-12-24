package dev.geopulse.app.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * WorkManager helper that ensures an actively enabled periodic schedule stays alive
 * by restarting the visible foreground tracking service only when the user has explicitly
 * enabled periodic tracking and consented to background location.
 */
@HiltWorker
class LocationPulseWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val settingsRepository: SettingsRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val cfg = settingsRepository.trackingConfig.first()
        if (!cfg.periodicEnabled || !cfg.trackingMasterEnabled || !cfg.prominentDisclosureAccepted) {
            return Result.success()
        }
        val intent = Intent(applicationContext, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_START
        }
        return try {
            ContextCompat.startForegroundService(applicationContext, intent)
            Result.success()
        } catch (e: Exception) {
            diagnosticsRepository.log(
                DiagnosticLevel.WARN,
                "ScheduleWorker",
                "Could not launch scheduled foreground service from background (${e.javaClass.simpleName}).",
            )
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "geopulse_periodic_watchdog"

        fun schedule(context: Context, intervalMinutes: Int) {
            val safeInterval = intervalMinutes.coerceAtLeast(15).toLong()
            val request = PeriodicWorkRequestBuilder<LocationPulseWorker>(safeInterval, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
