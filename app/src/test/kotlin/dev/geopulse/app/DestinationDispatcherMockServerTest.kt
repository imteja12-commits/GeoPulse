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
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.MapSnapshotProvider
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.fakes.FakeCoordinateCardRenderer
import dev.geopulse.app.fakes.FakeMapSnapshotRenderer
import dev.geopulse.app.fakes.InMemoryDestinationRepository
import dev.geopulse.app.fakes.InMemoryDiagnosticsRepository
import dev.geopulse.app.fakes.InMemoryHistoryRepository
import dev.geopulse.app.fakes.InMemoryMapSnapshotRepository
import dev.geopulse.app.fakes.InMemorySettingsRepository
import dev.geopulse.app.fakes.InstantRetryDelayStrategy
import dev.geopulse.app.fakes.sampleGps
import jakarta.mail.Multipart
import jakarta.mail.Session
import java.util.Properties
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private lateinit var mapRepo: InMemoryMapSnapshotRepository
    private lateinit var retryDelay: InstantRetryDelayStrategy
    private lateinit var cardRenderer: FakeCoordinateCardRenderer
    private lateinit var mapRenderer: FakeMapSnapshotRenderer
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
        settingsRepo = InMemorySettingsRepository(
            TrackingConfig(onboardingCompleted = true, prominentDisclosureAccepted = true),
        )
        historyRepo = InMemoryHistoryRepository()
        diagnosticsRepo = InMemoryDiagnosticsRepository()
        mapRepo = InMemoryMapSnapshotRepository()
        retryDelay = InstantRetryDelayStrategy()
        cardRenderer = FakeCoordinateCardRenderer()
        mapRenderer = FakeMapSnapshotRenderer()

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
            mapSnapshotRepository = mapRepo,
            mapSnapshotRenderer = mapRenderer,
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
        assertTrue(body.contains("cardImageBase64"))
        assertTrue(body.contains("geopulse-coordinates.png"))

        val history = historyRepo.eventsWithDeliveries.first()
        assertEquals(DeliveryStatus.SUCCESS, history.first().deliveries.first().status)
        assertEquals(3, history.first().deliveries.first().attemptCount)
    }

    @Test
    fun telegramDualImages_sendsMediaGroupAlbumWithCardFirstAndMapSecond() = runTest {
        mapRepo.saveConfig(
            MapSnapshotConfig(
                enabled = true,
                provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
                apiKey = "AIzaDualTestKey12345",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "tg_dual",
                name = "Telegram Dual Album",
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
        assertEquals(1L, mapRenderer.renderCount.get())

        val req1 = server.takeRequest()
        val req2 = server.takeRequest()
        assertTrue(req1.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendMediaGroup"))
        val body = req1.body.readUtf8()
        val cardIdx = body.indexOf("geopulse-coordinates.png")
        val mapIdx = body.indexOf("geopulse-map.png")
        assertTrue("Expected card photo before map photo", cardIdx in 0 until mapIdx)
        assertTrue(body.contains("attach://geopulse_coordinates"))
        assertTrue(body.contains("attach://geopulse_map"))
        assertTrue(body.contains("reply_markup"))
        assertTrue(req2.path!!.endsWith("/bot123456:ABC_TEST_TOKEN/sendLocation"))
    }

    @Test
    fun discordDualImages_attachesSecondEmbedAndSecondMultipartFile() = runTest {
        mapRepo.saveConfig(
            MapSnapshotConfig(
                enabled = true,
                provider = MapSnapshotProvider.MAPBOX_STATIC,
                apiKey = "pk.eyDualTestToken12345",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"msg2"}"""))

        destinationRepo.upsertDestination(
            Destination(
                id = "dc_dual",
                name = "Team Discord Dual",
                type = DestinationType.DISCORD,
                includeCoordinateImage = true,
                config = DestinationConfig.Discord(
                    webhookUrl = server.url("/api/webhooks/1/abc").toString(),
                    embedTitle = "Dual Dispatch",
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(1, summary.deliveredCount)

        val req = server.takeRequest()
        val body = req.body.readUtf8()
        assertTrue(body.contains("attachment://geopulse-coordinates.png"))
        assertTrue(body.contains("attachment://geopulse-map.png"))
        assertTrue(body.contains("files[0]"))
        assertTrue(body.contains("files[1]"))
    }

    @Test
    fun slackAndWebhookDualImages_includeMapSnapshotReferencesAndBase64() = runTest {
        mapRepo.saveConfig(
            MapSnapshotConfig(
                enabled = true,
                provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
                apiKey = "AIzaDualWebhookKey12345",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        destinationRepo.upsertDestination(
            Destination(
                id = "sl_dual",
                name = "Slack Dual",
                type = DestinationType.SLACK,
                includeCoordinateImage = true,
                config = DestinationConfig.Slack(
                    webhookUrl = server.url("/services/T0/B0/DUAL").toString(),
                ),
            ),
        )
        destinationRepo.upsertDestination(
            Destination(
                id = "wh_dual",
                name = "Webhook Dual",
                type = DestinationType.WEBHOOK,
                includeCoordinateImage = true,
                config = DestinationConfig.GenericWebhook(
                    url = server.url("/ingest-dual").toString(),
                ),
            ),
        )

        val summary = dispatcher.dispatchSample(sampleGps(), TriggerMode.ONE_TIME)
        assertEquals(2, summary.deliveredCount)
        assertEquals(1L, cardRenderer.renderCount.get())
        assertEquals(1L, mapRenderer.renderCount.get())

        val payloadsByPath = (1..2).map { server.takeRequest() }.associate { it.path!! to it.body.readUtf8() }
        val slackBody = payloadsByPath.entries.first { it.key.contains("/services/") }.value
        assertTrue(slackBody.contains("geopulse-coordinates.png"))
        assertTrue(slackBody.contains("geopulse-map.png"))

        val webhookBody = payloadsByPath.entries.first { it.key.contains("/ingest-dual") }.value
        assertTrue(webhookBody.contains("\"cardImageBase64\""))
        assertTrue(webhookBody.contains("\"mapImageBase64\":\""))
        assertTrue(webhookBody.contains("\"mapImageFilename\":\"geopulse-map.png\""))
    }

    @Test
    fun mqttAndEmailDualImages_formatCardAndMapPayloadsCleanly() = runTest {
        val sample = sampleGps()
        val card = cardRenderer.renderCard(sample, TriggerMode.ONE_TIME, emptyList())
        val mapOutcome = mapRenderer.renderMapSnapshot(
            sample = sample,
            mapConfig = MapSnapshotConfig(
                enabled = true,
                provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
                apiKey = "AIzaDualMqttEmailKey12345",
            ),
            trackingConfig = TrackingConfig(prominentDisclosureAccepted = true),
        )
        val mapCard = (mapOutcome as dev.geopulse.app.domain.location.MapSnapshotOutcome.Ready).card

        val mqttJson = MqttPublisher().encodePayloadJson(sample, TriggerMode.ONE_TIME, "Live", card, mapCard)
        assertTrue(mqttJson.contains("\"card_image_b64\":\""))
        assertTrue(mqttJson.contains("\"map_card_b64\":\""))

        val mqttCardOnly = MqttPublisher().encodePayloadJson(sample, TriggerMode.ONE_TIME, "Live", card, null)
        assertTrue(mqttCardOnly.contains("\"card_image_b64\":\""))
        assertTrue(mqttCardOnly.contains("\"map_card_b64\":null"))

        val mime = EmailSmtpSender().buildMimeMessage(
            session = Session.getInstance(Properties()),
            config = DestinationConfig.EmailSmtp(smtpHost = "smtp.test", toAddress = "to@test"),
            from = "from@test",
            to = "to@test",
            sample = sample,
            formattedMessage = "Updated fix",
            imageCard = card,
            mapCard = mapCard,
        )
        val mixed = mime.content as Multipart
        assertEquals(3, mixed.count)
        assertEquals("geopulse-coordinates.png", mixed.getBodyPart(1).fileName)
        assertEquals("geopulse-map.png", mixed.getBodyPart(2).fileName)
        val related = mixed.getBodyPart(0).content as Multipart
        assertEquals(3, related.count)
        val html = related.getBodyPart(0).content as String
        assertTrue(html.contains("cid:geopulse-card"))
        assertTrue(html.contains("cid:geopulse-map"))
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
            assertFalse(entry.message.contains("DO_NOT_LOG_THIS_SECRET"))
        }
    }
}
