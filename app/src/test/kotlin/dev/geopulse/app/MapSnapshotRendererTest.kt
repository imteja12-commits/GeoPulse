package dev.geopulse.app

import dev.geopulse.app.data.network.AndroidMapSnapshotRenderer
import dev.geopulse.app.data.network.ExponentialBackoffDelayStrategy
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.MapSnapshotProvider
import dev.geopulse.app.domain.model.MapSnapshotStyle
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.fakes.InMemoryDiagnosticsRepository
import dev.geopulse.app.fakes.InstantRetryDelayStrategy
import dev.geopulse.app.fakes.sampleGps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MapSnapshotRendererTest {

    private lateinit var server: MockWebServer
    private lateinit var diagnosticsRepo: InMemoryDiagnosticsRepository
    private lateinit var retryDelay: InstantRetryDelayStrategy
    private lateinit var renderer: AndroidMapSnapshotRenderer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        diagnosticsRepo = InMemoryDiagnosticsRepository()
        retryDelay = InstantRetryDelayStrategy()
        renderer = AndroidMapSnapshotRenderer(
            okHttpClient = OkHttpClient(),
            diagnosticsRepository = diagnosticsRepo,
            retryDelayStrategy = retryDelay,
            googleStaticBaseUrl = server.url("/maps/api/staticmap").toString(),
            mapboxStaticBaseUrl = server.url("/mapbox").toString().trimEnd('/'),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun buildRequestUrl_matchesGoogleStaticMapsAndMapboxSpecs() {
        val sample = sampleGps(lat = 37.422094, lon = -122.083922)
        val googleCfg = MapSnapshotConfig(
            enabled = true,
            provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
            apiKey = "AIzaTestGoogleMapsKey123456",
            style = MapSnapshotStyle.HYBRID,
            zoom = 16,
        )
        val googleUrl = renderer.buildRequestUrl(sample, googleCfg)
        assertNotNull(googleUrl)
        assertTrue(googleUrl!!.contains("center=37.422094%2C-122.083922") || googleUrl.contains("center=37.422094,-122.083922"))
        assertTrue(googleUrl.contains("zoom=16"))
        assertTrue(googleUrl.contains("size=600x315"))
        assertTrue(googleUrl.contains("scale=2"))
        assertTrue(googleUrl.contains("maptype=hybrid"))
        assertTrue(googleUrl.contains("0x22D3EE"))
        assertTrue(googleUrl.contains("key=AIzaTestGoogleMapsKey123456"))

        val mapboxCfg = MapSnapshotConfig(
            enabled = true,
            provider = MapSnapshotProvider.MAPBOX_STATIC,
            apiKey = "pk.testMapboxPublicToken123456",
            style = MapSnapshotStyle.SATELLITE,
            zoom = 99,
        )
        val mapboxUrl = renderer.buildRequestUrl(sample, mapboxCfg)
        assertNotNull(mapboxUrl)
        assertTrue(mapboxUrl!!.contains("/styles/v1/mapbox/satellite-v9/static/"))
        assertTrue(mapboxUrl.contains("pin-l+22d3ee"))
        assertTrue(mapboxUrl.contains("-122.083922"))
        assertTrue(mapboxUrl.contains("37.422094"))
        assertTrue(mapboxUrl.contains("600x315@2x"))
        assertTrue(mapboxUrl.contains("access_token=pk.testMapboxPublicToken123456"))

        assertNull(renderer.buildRequestUrl(sample, googleCfg.copy(provider = MapSnapshotProvider.NONE)))
        assertNull(renderer.buildRequestUrl(sample, googleCfg.copy(enabled = false)))
    }

    @Test
    fun renderMapSnapshot_respectsDisabledAndDisclosureGatesWithoutNetwork() = runTest {
        val sample = sampleGps()
        val configured = MapSnapshotConfig(
            enabled = true,
            provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
            apiKey = "AIzaTestKey1234567890",
        )

        val disabledOutcome = renderer.renderMapSnapshot(
            sample = sample,
            mapConfig = configured.copy(enabled = false),
            trackingConfig = TrackingConfig(prominentDisclosureAccepted = true),
        )
        assertTrue(disabledOutcome is MapSnapshotOutcome.Disabled)

        val unconsentedOutcome = renderer.renderMapSnapshot(
            sample = sample,
            mapConfig = configured,
            trackingConfig = TrackingConfig(prominentDisclosureAccepted = false),
        )
        assertTrue(unconsentedOutcome is MapSnapshotOutcome.Disabled)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun renderMapSnapshot_cachesPerFixAndClearsOnDemand() = runTest {
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02, 0x03)
        repeat(2) {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(Buffer().write(pngBytes)),
            )
        }

        val sample = sampleGps()
        val mapConfig = MapSnapshotConfig(
            enabled = true,
            provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
            apiKey = "AIzaTestCacheKey123456789",
            zoom = 16,
        )
        val consent = TrackingConfig(prominentDisclosureAccepted = true)

        val first = renderer.renderMapSnapshot(sample, mapConfig, consent)
        val second = renderer.renderMapSnapshot(sample, mapConfig, consent)
        assertTrue(first is MapSnapshotOutcome.Ready)
        assertTrue(second is MapSnapshotOutcome.Ready)
        assertEquals(1, server.requestCount)

        renderer.clearCache()
        val third = renderer.renderMapSnapshot(sample, mapConfig, consent)
        assertTrue(third is MapSnapshotOutcome.Ready)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun renderMapSnapshot_retriesTransientFailuresAndRedactsLoggedSecrets() = runTest {
        assertEquals(1_000L, ExponentialBackoffDelayStrategy.backoffDelayMillis(1))
        assertEquals(4_000L, ExponentialBackoffDelayStrategy.backoffDelayMillis(2))
        assertEquals(16_000L, ExponentialBackoffDelayStrategy.backoffDelayMillis(3))
        assertEquals(16_000L, ExponentialBackoffDelayStrategy.backoffDelayMillis(4))

        val secretKey = "AIzaSySuperSecretKeyNeverLog999"
        repeat(4) {
            server.enqueue(MockResponse().setResponseCode(503).setBody("Upstream timeout for key=$secretKey"))
        }

        val outcome = renderer.renderMapSnapshot(
            sample = sampleGps(),
            mapConfig = MapSnapshotConfig(
                enabled = true,
                provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
                apiKey = secretKey,
            ),
            trackingConfig = TrackingConfig(prominentDisclosureAccepted = true),
        )

        assertTrue(outcome is MapSnapshotOutcome.Failed)
        assertEquals(4, server.requestCount)
        assertEquals(listOf(1, 2, 3), retryDelay.recordedAttemptIndices)

        val logs = diagnosticsRepo.entries.first()
        assertTrue(logs.isNotEmpty())
        logs.forEach { entry ->
            assertFalse("Map API key leaked in log: ${entry.message}", entry.message.contains(secretKey))
        }
    }
}
