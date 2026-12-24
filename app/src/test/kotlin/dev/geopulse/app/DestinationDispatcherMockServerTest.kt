package dev.geopulse.app

import dev.geopulse.app.data.network.DefaultDestinationDispatcher
import dev.geopulse.app.data.network.DestinationHttpApi
import dev.geopulse.app.data.network.EmailSmtpSender
import dev.geopulse.app.data.network.HttpDestinationClients
import dev.geopulse.app.data.network.MqttPublisher
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.InMemoryDestinationRepository
import dev.geopulse.app.fakes.InMemoryDiagnosticsRepository
import dev.geopulse.app.fakes.InMemoryHistoryRepository
import dev.geopulse.app.fakes.InMemorySettingsRepository
import dev.geopulse.app.fakes.InstantRetryDelayStrategy
import dev.geopulse.app.fakes.sampleGps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class DestinationDispatcherMockServerTest {

    private lateinit var server: MockWebServer
    private lateinit var api: DestinationHttpApi
    private lateinit var httpClients: HttpDestinationClients
    private lateinit var destinationRepo: InMemoryDestinationRepository
    private lateinit var settingsRepo: InMemorySettingsRepository
    private lateinit var historyRepo: InMemoryHistoryRepository
    private lateinit var diagnosticsRepo: InMemoryDiagnosticsRepository
    private lateinit var retryDelay: InstantRetryDelayStrategy
    private lateinit var dispatcher: DefaultDestinationDispatcher

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .build()
        api = retrofit.create(DestinationHttpApi::class.java)
        httpClients = HttpDestinationClients(api, server.url("/").toString())
        destinationRepo = InMemoryDestinationRepository()
        settingsRepo = InMemorySettingsRepository()
        historyRepo = InMemoryHistoryRepository()
        diagnosticsRepo = InMemoryDiagnosticsRepository()
        retryDelay = InstantRetryDelayStrategy()

        dispatcher = DefaultDestinationDispatcher(
            destinationRepository = destinationRepo,
            settingsRepository = settingsRepo,
            historyRepository = historyRepo,
            diagnosticsRepository = diagnosticsRepo,
            httpClients = httpClients,
            mqttPublisher = MqttPublisher(),
            emailSmtpSender = EmailSmtpSender(),
            retryDelayStrategy = retryDelay,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun telegramDelivery_postsMessageAndLocationPin() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "tg1",
                name = "Telegram Alert",
                type = DestinationType.TELEGRAM,
                config = DestinationConfig.Telegram(
                    botToken = "123456:ABC_TEST_TOKEN",
                    chatId = "-10042",
                    sendNativeLocationPin = true,
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(1, summary.deliveredCount)
        assertEquals(0, summary.failedCount)

        val req1 = server.takeRequest()
        val req2 = server.takeRequest()
        assertTrue(req1.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendMessage"))
        assertTrue(req2.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendLocation"))
        assertTrue(req2.body.readUtf8().contains("37.422094"))
    }

    @Test
    fun genericWebhook_retriesWithExponentialBackoffOn5xxThenSucceeds() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(204))

        destinationRepo.upsertDestination(
            Destination(
                id = "wh1",
                name = "Telemetry API",
                type = DestinationType.WEBHOOK,
                config = DestinationConfig.GenericWebhook(
                    url = server.url("/ingest").toString(),
                    bearerToken = "secret_tok",
                    customHeaderName = "X-Device",
                    customHeaderValue = "pixel-test",
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.PERIODIC)
        assertEquals(1, summary.deliveredCount)
        assertEquals(listOf(1, 2), retryDelay.recordedAttemptIndices)

        val req = server.takeRequest()
        assertEquals("Bearer secret_tok", req.getHeader("Authorization"))
        assertEquals("pixel-test", req.getHeader("X-Device"))

        val history = historyRepo.eventsWithDeliveries.first()
        assertEquals(DeliveryStatus.SUCCESS, history.first().deliveries.first().status)
        assertEquals(3, history.first().deliveries.first().attemptCount)
    }

    @Test
    fun clientError401_doesNotRetryAndLogsRedactedFailure() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        destinationRepo.upsertDestination(
            Destination(
                id = "wh_auth_fail",
                name = "Auth Failing Hook",
                type = DestinationType.WEBHOOK,
                config = DestinationConfig.GenericWebhook(
                    url = server.url("/hook").toString(),
                    bearerToken = "DO_NOT_LOG_THIS_SECRET",
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(0, summary.deliveredCount)
        assertEquals(1, summary.failedCount)
        assertTrue(retryDelay.recordedAttemptIndices.isEmpty())

        val logs = diagnosticsRepo.entries.first()
        assertTrue(logs.isNotEmpty())
        logs.forEach { entry ->
            assertTrue(!entry.message.contains("DO_NOT_LOG_THIS_SECRET"))
        }
    }
}
