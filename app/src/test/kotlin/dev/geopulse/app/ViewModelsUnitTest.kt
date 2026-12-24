package dev.geopulse.app

import dev.geopulse.app.data.network.DefaultDestinationDispatcher
import dev.geopulse.app.data.network.DestinationHttpApi
import dev.geopulse.app.data.network.EmailSmtpSender
import dev.geopulse.app.data.network.HttpDestinationClients
import dev.geopulse.app.data.network.MqttPublisher
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.FakeLocationClient
import dev.geopulse.app.fakes.FakeTrackingController
import dev.geopulse.app.fakes.InMemoryDestinationRepository
import dev.geopulse.app.fakes.InMemoryDiagnosticsRepository
import dev.geopulse.app.fakes.InMemoryHistoryRepository
import dev.geopulse.app.fakes.InMemorySettingsRepository
import dev.geopulse.app.fakes.InstantRetryDelayStrategy
import dev.geopulse.app.fakes.sampleGps
import dev.geopulse.app.ui.screens.dashboard.DashboardViewModel
import dev.geopulse.app.ui.screens.history.HistoryFilter
import dev.geopulse.app.ui.screens.history.HistoryViewModel
import dev.geopulse.app.ui.screens.integrations.IntegrationsViewModel
import dev.geopulse.app.ui.screens.onboarding.OnboardingViewModel
import dev.geopulse.app.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun dashboardViewModel_startsPausesResumesAndStopsTracking() = runTest(testDispatcher) {
        val controller = FakeTrackingController()
        val settingsRepo = InMemorySettingsRepository()
        val destRepo = InMemoryDestinationRepository()
        val vm = DashboardViewModel(controller, settingsRepo, destRepo)
        val collector = launch { vm.uiState.collect() }

        vm.startTracking()
        advanceUntilIdle()
        assertEquals(TrackingStatus.TRACKING, vm.uiState.value.trackingState.status)

        vm.pauseTracking()
        advanceUntilIdle()
        assertEquals(TrackingStatus.PAUSED, vm.uiState.value.trackingState.status)

        vm.resumeTracking()
        advanceUntilIdle()
        assertEquals(TrackingStatus.TRACKING, vm.uiState.value.trackingState.status)

        vm.stopTracking()
        advanceUntilIdle()
        assertEquals(TrackingStatus.IDLE, vm.uiState.value.trackingState.status)

        vm.sendOneTimeLocation()
        advanceUntilIdle()
        assertEquals(37.422094, vm.uiState.value.trackingState.lastSample!!.latitude, 0.0001)
        collector.cancel()
    }

    @Test
    fun historyViewModel_filtersDeliveredFailedAndSearchQuery() = runTest(testDispatcher) {
        val historyRepo = InMemoryHistoryRepository()
        val ev1 = historyRepo.insertLocationEvent(sampleGps(lat = 10.0, lon = 20.0), TriggerMode.ONE_TIME)
        historyRepo.insertDeliveryRecord(
            DeliveryRecord(
                eventId = ev1,
                destinationId = "tg",
                destinationName = "Telegram Ops",
                destinationType = DestinationType.TELEGRAM,
                status = DeliveryStatus.SUCCESS,
                attemptCount = 1,
                message = "OK",
                timestampMillis = 100L,
            ),
        )
        val ev2 = historyRepo.insertLocationEvent(sampleGps(lat = 30.0, lon = 40.0), TriggerMode.PERIODIC)
        historyRepo.insertDeliveryRecord(
            DeliveryRecord(
                eventId = ev2,
                destinationId = "dc",
                destinationName = "Discord Alerts",
                destinationType = DestinationType.DISCORD,
                status = DeliveryStatus.FAILED,
                attemptCount = 3,
                message = "HTTP 500",
                timestampMillis = 200L,
            ),
        )

        val vm = HistoryViewModel(historyRepo)
        val collector = launch { vm.uiState.collect() }
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.events.size)

        vm.setFilter(HistoryFilter.FAILED)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.events.size)
        assertEquals("Discord Alerts", vm.uiState.value.events.first().deliveries.first().destinationName)

        vm.setFilter(HistoryFilter.ALL)
        vm.setSearchQuery("telegram")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.events.size)
        assertEquals("Telegram Ops", vm.uiState.value.events.first().deliveries.first().destinationName)
        collector.cancel()
    }

    @Test
    fun integrationsViewModel_savesTogglesAndDeletesDestination() = runTest(testDispatcher) {
        val destRepo = InMemoryDestinationRepository()
        val settingsRepo = InMemorySettingsRepository()
        val historyRepo = InMemoryHistoryRepository()
        val diagRepo = InMemoryDiagnosticsRepository()
        val api = Retrofit.Builder().baseUrl("https://localhost/").client(OkHttpClient()).build()
            .create(DestinationHttpApi::class.java)
        val dispatcher = DefaultDestinationDispatcher(
            destRepo,
            settingsRepo,
            historyRepo,
            diagRepo,
            HttpDestinationClients(api),
            MqttPublisher(),
            EmailSmtpSender(),
            InstantRetryDelayStrategy(),
        )
        val vm = IntegrationsViewModel(destRepo, dispatcher)
        val collector = launch { vm.uiState.collect() }

        val draft = vm.newBlankDestination(DestinationType.DISCORD).copy(
            name = "Field Ops Discord",
            config = DestinationConfig.Discord(webhookUrl = "https://discord.com/api/webhooks/1/abc"),
        )
        vm.saveDestination(draft)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.destinations.size)

        vm.toggleDestination(draft.id, false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.destinations.first().enabled)

        vm.deleteDestination(draft)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.destinations.isEmpty())
        collector.cancel()
    }

    @Test
    fun settingsAndOnboardingViewModels_persistConsentAndKillSwitch() = runTest(testDispatcher) {
        val settingsRepo = InMemorySettingsRepository()
        val destRepo = InMemoryDestinationRepository()
        val historyRepo = InMemoryHistoryRepository()
        val diagRepo = InMemoryDiagnosticsRepository()
        val controller = FakeTrackingController()
        val locationClient = FakeLocationClient()

        val onboardingVm = OnboardingViewModel(settingsRepo, diagRepo)
        onboardingVm.completeOnboarding(disclosureAccepted = false)
        advanceUntilIdle()
        val skippedCfg = settingsRepo.trackingConfig.first()
        assertTrue(skippedCfg.onboardingCompleted)
        assertFalse(skippedCfg.prominentDisclosureAccepted)

        onboardingVm.acceptBackgroundDisclosure()
        advanceUntilIdle()
        val cfg = settingsRepo.trackingConfig.first()
        assertTrue(cfg.prominentDisclosureAccepted)

        val settingsVm = SettingsViewModel(
            settingsRepo,
            destRepo,
            historyRepo,
            diagRepo,
            controller,
            locationClient,
        )
        val collector = launch { settingsVm.uiState.collect() }
        settingsVm.setThemeMode(ThemeMode.DARK)
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, settingsVm.uiState.value.config.themeMode)

        controller.startPeriodicTracking()
        settingsVm.setTrackingMasterEnabled(false)
        advanceUntilIdle()
        assertFalse(settingsVm.uiState.value.config.trackingMasterEnabled)
        assertEquals(TrackingStatus.IDLE, controller.state.value.status)
        collector.cancel()
    }
}
