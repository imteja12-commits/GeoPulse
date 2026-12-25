package dev.geopulse.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.geopulse.app.data.crypto.SecretCipher
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class DefaultMapSnapshotRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
    private val diagnosticsRepository: DiagnosticsRepository,
) : MapSnapshotRepository {

    private val mutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val config: Flow<MapSnapshotConfig> = dataStore.data.map { prefs ->
        decodeConfig(prefs[KEY_ENCRYPTED_MAP_SNAPSHOT])
    }

    override suspend fun getSnapshotConfig(): MapSnapshotConfig = config.first()

    override suspend fun saveConfig(config: MapSnapshotConfig) {
        val sanitized = config.copy(
            apiKey = config.apiKey.trim(),
            zoom = config.clampedZoom,
        )
        mutex.withLock {
            dataStore.edit { prefs ->
                val encoded = json.encodeToString(sanitized)
                prefs[KEY_ENCRYPTED_MAP_SNAPSHOT] = cipher.encrypt(encoded)
            }
        }
    }

    override suspend fun clearConfig() {
        mutex.withLock {
            dataStore.edit { prefs ->
                prefs.remove(KEY_ENCRYPTED_MAP_SNAPSHOT)
            }
        }
    }

    private suspend fun decodeConfig(encryptedPayload: String?): MapSnapshotConfig {
        if (encryptedPayload.isNullOrBlank()) return MapSnapshotConfig()
        return runCatching {
            val plaintext = cipher.decrypt(encryptedPayload)
            val parsed = json.decodeFromString<MapSnapshotConfig>(plaintext)
            parsed.copy(zoom = parsed.clampedZoom)
        }.onFailure { error ->
            diagnosticsRepository.log(
                level = DiagnosticLevel.ERROR,
                source = "MapSnapshotStore",
                message = "Failed to decrypt Map Snapshot credentials (${error.javaClass.simpleName}).",
            )
        }.getOrDefault(MapSnapshotConfig())
    }

    companion object {
        private val KEY_ENCRYPTED_MAP_SNAPSHOT = stringPreferencesKey("encrypted_map_snapshot_v1")
    }
}
