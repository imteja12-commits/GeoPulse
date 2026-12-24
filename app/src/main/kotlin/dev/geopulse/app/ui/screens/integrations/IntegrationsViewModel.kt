package dev.geopulse.app.ui.screens.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.data.network.DefaultDestinationDispatcher
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.repository.DestinationRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IntegrationsUiState(
    val destinations: List<Destination> = emptyList(),
    val testingIds: Set<String> = emptySet(),
)

@HiltViewModel
class IntegrationsViewModel @Inject constructor(
    private val destinationRepository: DestinationRepository,
    private val dispatcher: DefaultDestinationDispatcher,
) : ViewModel() {

    private val testingIds = MutableStateFlow<Set<String>>(emptySet())
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val events = _events.asSharedFlow()

    val uiState: StateFlow<IntegrationsUiState> = combine(
        destinationRepository.destinations,
        testingIds,
    ) { list, testing ->
        IntegrationsUiState(destinations = list, testingIds = testing)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = IntegrationsUiState(),
    )

    fun toggleDestination(id: String, enabled: Boolean) {
        viewModelScope.launch {
            destinationRepository.setDestinationEnabled(id, enabled)
        }
    }

    fun saveDestination(destination: Destination) {
        viewModelScope.launch {
            destinationRepository.upsertDestination(destination)
            _events.tryEmit("Saved '${destination.name}'.")
        }
    }

    fun deleteDestination(destination: Destination) {
        viewModelScope.launch {
            destinationRepository.deleteDestination(destination.id)
            _events.tryEmit("Removed '${destination.name}'.")
        }
    }

    fun testSavedDestination(destination: Destination) {
        if (destination.id in testingIds.value) return
        viewModelScope.launch {
            testingIds.value = testingIds.value + destination.id
            val record = dispatcher.testDestination(destination)
            testingIds.value = testingIds.value - destination.id
            val prefix = if (record.status == DeliveryStatus.SUCCESS) "Success" else "Failed"
            _events.tryEmit("$prefix (${destination.name}): ${record.message}")
        }
    }

    suspend fun testDraftDestination(destination: Destination): Pair<Boolean, String> {
        testingIds.value = testingIds.value + destination.id
        return try {
            val record = dispatcher.testDestination(destination)
            (record.status == DeliveryStatus.SUCCESS) to record.message
        } finally {
            testingIds.value = testingIds.value - destination.id
        }
    }

    fun newBlankDestination(type: DestinationType): Destination {
        val defaultConfig = when (type) {
            DestinationType.TELEGRAM -> DestinationConfig.Telegram()
            DestinationType.DISCORD -> DestinationConfig.Discord()
            DestinationType.SLACK -> DestinationConfig.Slack()
            DestinationType.WEBHOOK -> DestinationConfig.GenericWebhook()
            DestinationType.EMAIL -> DestinationConfig.EmailSmtp()
            DestinationType.MQTT -> DestinationConfig.Mqtt()
        }
        return Destination(
            id = UUID.randomUUID().toString(),
            name = type.displayName,
            type = type,
            enabled = true,
            messageTemplate = Destination.DEFAULT_TEMPLATE,
            config = defaultConfig,
        )
    }
}
