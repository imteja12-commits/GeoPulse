package dev.geopulse.app.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val permissionDeniedBanner: Boolean = false,
    val backgroundRequested: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onForegroundPermissionResult(granted: Boolean) {
        _uiState.value = _uiState.value.copy(permissionDeniedBanner = !granted)
        viewModelScope.launch {
            diagnosticsRepository.log(
                level = if (granted) DiagnosticLevel.INFO else DiagnosticLevel.WARN,
                source = "Permissions",
                message = if (granted) {
                    "Foreground location permission granted during onboarding."
                } else {
                    "Foreground location permission denied during onboarding."
                },
            )
        }
    }

    fun onBackgroundPermissionResult(granted: Boolean) {
        _uiState.value = _uiState.value.copy(backgroundRequested = true)
        viewModelScope.launch {
            diagnosticsRepository.log(
                level = DiagnosticLevel.INFO,
                source = "Permissions",
                message = if (granted) {
                    "Background location permission granted."
                } else {
                    "Background location not granted (foreground-only mode active)."
                },
            )
        }
    }

    fun acceptBackgroundDisclosure() {
        viewModelScope.launch {
            settingsRepository.updateTrackingConfig {
                it.copy(prominentDisclosureAccepted = true)
            }
            diagnosticsRepository.log(
                level = DiagnosticLevel.INFO,
                source = "Permissions",
                message = "Background location prominent disclosure accepted by user.",
            )
        }
    }

    fun completeOnboarding(disclosureAccepted: Boolean) {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(
                completed = true,
                disclosureAccepted = disclosureAccepted,
            )
        }
    }
}
