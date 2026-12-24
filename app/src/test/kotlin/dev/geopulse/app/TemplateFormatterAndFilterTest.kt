package dev.geopulse.app

import dev.geopulse.app.domain.location.FilterDecision
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.sampleGps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateFormatterAndFilterTest {

    private val destination = Destination(
        id = "d1",
        name = "Test Webhook",
        type = DestinationType.WEBHOOK,
        minDistanceMeters = 50f,
        minSpeedKmh = 10f,
        config = DestinationConfig.GenericWebhook(url = "https://example.com/hook"),
    )

    @Test
    fun formatMessage_replacesAllTokens() {
        val sample = sampleGps(lat = 12.971599, lon = 77.594566, accuracy = 4.2f, speedMps = 5.0f)
        val formatted = TemplateFormatter.formatMessage(
            template = "{{mode}}|{{lat}},{{lon}}|±{{accuracy}}|{{speed}}|{{altitude}}|{{battery}}|{{maps_url}}",
            sample = sample,
            mode = TriggerMode.PERIODIC,
        )
        assertTrue(formatted.contains("Periodic|12.971599,77.594566|±4.2|18.0|18.2|91%|https://maps.google.com?q=12.971599,77.594566"))
    }

    @Test
    fun distanceFilter_skipsSmallMovementInPeriodicMode() {
        val prev = sampleGps(lat = 37.422094, lon = -122.083922, speedMps = 5.0f)
        // ~11 meters north
        val near = sampleGps(lat = 37.422194, lon = -122.083922, speedMps = 5.0f)

        val decision = TemplateFormatter.shouldDispatch(
            sample = near,
            previousDispatchedSample = prev,
            destination = destination,
            globalMinDistanceMeters = 0f,
            globalMinSpeedKmh = 0f,
            mode = TriggerMode.PERIODIC,
        )
        assertTrue(decision is FilterDecision.Skipped)
    }

    @Test
    fun oneTimeRequest_bypassesMovementAndSpeedFilters() {
        val prev = sampleGps(lat = 37.422094, lon = -122.083922, speedMps = 0f)
        val near = sampleGps(lat = 37.422095, lon = -122.083922, speedMps = 0f)

        val decision = TemplateFormatter.shouldDispatch(
            sample = near,
            previousDispatchedSample = prev,
            destination = destination,
            globalMinDistanceMeters = 200f,
            globalMinSpeedKmh = 50f,
            mode = TriggerMode.ONE_TIME,
        )
        assertEquals(FilterDecision.Allowed, decision)
    }

    @Test
    fun haversineDistance_isAccurate() {
        val p1 = LocationSample(37.4220, -122.0841, 5f, timestampMillis = 1L)
        val p2 = LocationSample(37.4320, -122.0841, 5f, timestampMillis = 2L)
        val meters = p1.distanceMetersTo(p2)
        // ~0.01 deg latitude ~= 1111.9 m
        assertTrue("Expected ~1112m, got $meters", meters in 1090.0..1135.0)
    }
}
