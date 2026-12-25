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
import dev.geopulse.app.fakes.FakeCoordinateCardRenderer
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
    private lateinit var cardRenderer: FakeCoordinateCardRenderer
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
        cardRenderer = FakeCoordinateCardRenderer()

        dispatcher = DefaultDestinationDispatcher(
            destinationRepository = destinationRepo,
            settingsRepository = settingsRepo,
            historyRepository = historyRepo,
            diagnosticsRepository = diagnosticsRepo,
            httpClients = httpClients,
            mqttPublisher = MqttPublisher(),
            emailSmtpSender = EmailSmtpSender(),
            retryDelayStrategy = retryDelay,
            coordinateCardRenderer = cardRenderer,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun telegramDelivery_textMode_postsMessageAndLocationPin() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "tg1",
                name = "Telegram Text Alert",
                type = DestinationType.TELEGRAM,
                includeCoordinateImage = false,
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
        assertEquals(0L, cardRenderer.renderCount.get())
    }

    @Test
    fun telegramDelivery_withCoordinateCard_postsSendPhotoMultipartAndPin() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "tg_img",
                name = "Telegram Card",
                type = DestinationType.TELEGRAM,
                includeCoordinateImage = true,
                config = DestinationConfig.Telegram(
                    botToken = "123456:ABC_TEST_TOKEN",
                    chatId = "-10042",
                    sendNativeLocationPin = true,
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(1, summary.deliveredCount)

        val req1 = server.takeRequest()
        val req2 = server.takeRequest()
        assertTrue(req1.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendPhoto"))
        assertTrue(req1.getHeader("Content-Type")!!.contains("multipart/form-data"))
        val multipartBody = req1.body.readUtf8()
        assertTrue(multipartBody.contains("geopulse-coordinates.png"))
        assertTrue(multipartBody.contains("inline_keyboard"))
        assertTrue(req2.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendLocation"))
        assertEquals(1L, cardRenderer.renderCount.get())
    }

    @Test
    fun discordDelivery_attachesMultipartCoordinateImageInsideEmbed() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"msg1"}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "dc1",
                name = "Team Discord",
                type = DestinationType.DISCORD,
                includeCoordinateImage = true,
                config = DestinationConfig.Discord(
                    webhookUrl = server.url("/api/webhooks/1/abc").toString(),
                    username = "GeoPulse Bot",
                    embedTitle = "Field Ping",
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(1, summary.deliveredCount)

        val req = server.takeRequest()
        assertTrue(req.getHeader("Content-Type")!!.contains("multipart/form-data"))
        val body = req.body.readUtf8()
        assertTrue(body.contains("attachment://geopulse-coordinates.png"))
        assertTrue(body.contains("Field Ping"))
        assertTrue(body.contains("files[0]"))
    }

    @Test
    fun slackDelivery_sendsRichBlockKitPayload() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        destinationRepo.upsertDestination(
            Destination(
                id = "sl1",
                name = "Safety Slack",
                type = DestinationType.SLACK,
                includeCoordinateImage = true,
                config = DestinationConfig.Slack(
                    webhookUrl = server.url("/services/T0/B0/X").toString(),
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(1, summary.deliveredCount)

        val req = server.takeRequest()
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"blocks\""))
        assertTrue(body.contains("Open in Google Maps"))
        assertTrue(body.contains("37.422094, -122.083922"))
    }

    @Test
    fun genericWebhook_includesOptionalBase64ImageAndRetriesWithBackoff() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(204))

        destinationRepo.upsertDestination(
            Destination(
                id = "wh1",
                name = "Telemetry API",
                type = DestinationType.WEBHOOK,
                includeCoordinateImage = true,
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
        val body = req.body.readUtf8()
        assertTrue(body.contains("coordinateImageBase64"))
        assertTrue(body.contains("geopulse-coordinates.png"))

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
