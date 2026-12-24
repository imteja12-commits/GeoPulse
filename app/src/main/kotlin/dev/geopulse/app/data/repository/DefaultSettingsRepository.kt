package dev.geopulse.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val trackingConfig: Flow<TrackingConfig> = dataStore.data.map { prefs ->
        TrackingConfig(
            periodicEnabled = prefs[KEY_PERIODIC_ENABLED] ?: false,
            intervalMinutes = (prefs[KEY_INTERVAL_MINUTES] ?: 5).coerceIn(1, 1440),
            minDistanceMeters = (prefs[KEY_MIN_DISTANCE] ?: 0f).coerceAtLeast(0f),
            minSpeedKmh = (prefs[KEY_MIN_SPEED] ?: 0f).coerceAtLeast(0f),
            highAccuracy = prefs[KEY_HIGH_ACCURACY] ?: true,
            includeBatteryTelemetry = prefs[KEY_INCLUDE_BATTERY] ?: false,
            themeMode = prefs[KEY_THEME_MODE]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            prominentDisclosureAccepted = prefs[KEY_DISCLOSURE_ACCEPTED] ?: false,
            trackingMasterEnabled = prefs[KEY_MASTER_ENABLED] ?: true,
        )
    }

    override suspend fun updateTrackingConfig(transform: (TrackingConfig) -> TrackingConfig) {
        dataStore.edit { prefs ->
            val current = TrackingConfig(
                periodicEnabled = prefs[KEY_PERIODIC_ENABLED] ?: false,
                intervalMinutes = (prefs[KEY_INTERVAL_MINUTES] ?: 5).coerceIn(1, 1440),
                minDistanceMeters = (prefs[KEY_MIN_DISTANCE] ?: 0f).coerceAtLeast(0f),
                minSpeedKmh = (prefs[KEY_MIN_SPEED] ?: 0f).coerceAtLeast(0f),
                highAccuracy = prefs[KEY_HIGH_ACCURACY] ?: true,
                includeBatteryTelemetry = prefs[KEY_INCLUDE_BATTERY] ?: false,
                themeMode = prefs[KEY_THEME_MODE]?.let { raw ->
                    runCatching { ThemeMode.valueOf(raw) }.getOrNull()
                } ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
                onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                prominentDisclosureAccepted = prefs[KEY_DISCLOSURE_ACCEPTED] ?: false,
                trackingMasterEnabled = prefs[KEY_MASTER_ENABLED] ?: true,
            )
            val next = transform(current)
            prefs[KEY_PERIODIC_ENABLED] = next.periodicEnabled
            prefs[KEY_INTERVAL_MINUTES] = next.intervalMinutes.coerceIn(1, 1440)
            prefs[KEY_MIN_DISTANCE] = next.minDistanceMeters.coerceAtLeast(0f)
            prefs[KEY_MIN_SPEED] = next.minSpeedKmh.coerceAtLeast(0f)
            prefs[KEY_HIGH_ACCURACY] = next.highAccuracy
            prefs[KEY_INCLUDE_BATTERY] = next.includeBatteryTelemetry
            prefs[KEY_THEME_MODE] = next.themeMode.name
            prefs[KEY_DYNAMIC_COLOR] = next.dynamicColor
            prefs[KEY_ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[KEY_DISCLOSURE_ACCEPTED] = next.prominentDisclosureAccepted
            prefs[KEY_MASTER_ENABLED] = next.trackingMasterEnabled
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        updateTrackingConfig { it.copy(themeMode = mode) }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        updateTrackingConfig { it.copy(dynamicColor = enabled) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean, disclosureAccepted: Boolean) {
        updateTrackingConfig {
            it.copy(
                onboardingCompleted = completed,
                prominentDisclosureAccepted = disclosureAccepted,
            )
        }
    }

    override suspend fun setTrackingMasterEnabled(enabled: Boolean) {
        updateTrackingConfig {
            it.copy(
                trackingMasterEnabled = enabled,
                periodicEnabled = if (!enabled) false else it.periodicEnabled,
            )
        }
    }

    override suspend fun resetAllSettings() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_PERIODIC_ENABLED)
            prefs.remove(KEY_INTERVAL_MINUTES)
            prefs.remove(KEY_MIN_DISTANCE)
            prefs.remove(KEY_MIN_SPEED)
            prefs.remove(KEY_HIGH_ACCURACY)
            prefs.remove(KEY_INCLUDE_BATTERY)
            prefs.remove(KEY_THEME_MODE)
            prefs.remove(KEY_DYNAMIC_COLOR)
            prefs.remove(KEY_MASTER_ENABLED)
        }
    }

    companion object {
        private val KEY_PERIODIC_ENABLED = booleanPreferencesKey("periodic_enabled")
        private val KEY_INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
        private val KEY_MIN_DISTANCE = floatPreferencesKey("min_distance_meters")
        private val KEY_MIN_SPEED = floatPreferencesKey("min_speed_kmh")
        private val KEY_HIGH_ACCURACY = booleanPreferencesKey("high_accuracy")
        private val KEY_INCLUDE_BATTERY = booleanPreferencesKey("include_battery_telemetry")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosure_accepted")
        private val KEY_MASTER_ENABLED = booleanPreferencesKey("tracking_master_enabled")
    }
}
