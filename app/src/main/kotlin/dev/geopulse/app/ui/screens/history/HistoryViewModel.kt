package dev.geopulse.app.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String) {
    ALL("All"),
    DELIVERED("Delivered"),
    FAILED("Failed"),
    SKIPPED("Filtered"),
}

data class HistoryUiState(
    val events: List<LocationEventWithDeliveries> = emptyList(),
    val selectedFilter: HistoryFilter = HistoryFilter.ALL,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: LocationHistoryRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<HistoryUiState> = combine(
        historyRepository.eventsWithDeliveries,
        selectedFilter,
        searchQuery,
    ) { allEvents, filter, query ->
        val filtered = allEvents.filter { event ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.DELIVERED -> event.deliveries.any { it.status == DeliveryStatus.SUCCESS }
                HistoryFilter.FAILED -> event.deliveries.any { it.status == DeliveryStatus.FAILED }
                HistoryFilter.SKIPPED -> event.deliveries.any { it.status == DeliveryStatus.SKIPPED_FILTER }
            }
            val q = query.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                event.triggerMode.name.lowercase().contains(q) ||
                "${event.sample.latitude},${event.sample.longitude}".contains(q) ||
                event.deliveries.any {
                    it.destinationName.lowercase().contains(q) ||
                        it.message.lowercase().contains(q)
                }
            matchesFilter && matchesSearch
        }

        HistoryUiState(
            events = filtered,
            selectedFilter = filter,
            searchQuery = query,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState(isLoading = true),
    )

    fun setFilter(filter: HistoryFilter) {
        selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }
}
