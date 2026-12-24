package dev.geopulse.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.geopulse.app.data.crypto.SecretCipher
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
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
class DefaultDestinationRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
    private val diagnosticsRepository: DiagnosticsRepository,
) : DestinationRepository {

    private val mutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    override val destinations: Flow<List<Destination>> = dataStore.data.map { prefs ->
        decodeDestinations(prefs[KEY_ENCRYPTED_DESTINATIONS])
    }

    override suspend fun getDestinationsSnapshot(): List<Destination> =
        destinations.first()

    override suspend fun getDestinationById(id: String): Destination? =
        getDestinationsSnapshot().firstOrNull { it.id == id }

    override suspend fun upsertDestination(destination: Destination) {
        mutate { list ->
            val updated = destination.copy(updatedAtMillis = System.currentTimeMillis())
            val index = list.indexOfFirst { it.id == updated.id }
            if (index >= 0) {
                list.toMutableList().apply { set(index, updated) }
            } else {
                list + updated
            }
        }
    }

    override suspend fun setDestinationEnabled(id: String, enabled: Boolean) {
        mutate { list ->
            list.map { item ->
                if (item.id == id) {
                    item.copy(enabled = enabled, updatedAtMillis = System.currentTimeMillis())
                } else {
                    item
                }
            }
        }
    }

    override suspend fun recordTestOutcome(id: String, success: Boolean, timestampMillis: Long) {
        mutate { list ->
            list.map { item ->
                if (item.id == id) {
                    item.copy(
                        lastTestSuccess = success,
                        lastTestedAtMillis = timestampMillis,
                    )
                } else {
                    item
                }
            }
        }
    }

    override suspend fun deleteDestination(id: String) {
        mutate { list -> list.filterNot { it.id == id } }
    }

    override suspend fun clearAllDestinations() {
        mutex.withLock {
            dataStore.edit { prefs ->
                prefs.remove(KEY_ENCRYPTED_DESTINATIONS)
            }
        }
    }

    private suspend fun mutate(transform: (List<Destination>) -> List<Destination>) {
        mutex.withLock {
            dataStore.edit { prefs ->
                val current = decodeDestinations(prefs[KEY_ENCRYPTED_DESTINATIONS])
                val updated = transform(current)
                val encoded = json.encodeToString(updated)
                prefs[KEY_ENCRYPTED_DESTINATIONS] = cipher.encrypt(encoded)
            }
        }
    }

    private suspend fun decodeDestinations(encryptedPayload: String?): List<Destination> {
        if (encryptedPayload.isNullOrBlank()) return emptyList()
        return runCatching {
            val plaintext = cipher.decrypt(encryptedPayload)
            json.decodeFromString<List<Destination>>(plaintext)
        }.onFailure { error ->
            diagnosticsRepository.log(
                level = DiagnosticLevel.ERROR,
                source = "DestinationStore",
                message = "Failed to decrypt destination credentials (${error.javaClass.simpleName}).",
            )
        }.getOrDefault(emptyList())
    }

    companion object {
        private val KEY_ENCRYPTED_DESTINATIONS = stringPreferencesKey("encrypted_destinations_v1")
    }
}
