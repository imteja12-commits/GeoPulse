package dev.geopulse.app

import android.graphics.BitmapFactory
import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.data.network.EmailSmtpSender
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.sampleGps
import jakarta.mail.Session
import java.io.ByteArrayOutputStream
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CoordinateCardRendererTest {

    @Test
    fun renderCard_producesValid1200x630PngWithTrailAndMetrics() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val renderer = AndroidCoordinateCardRenderer(context)
        val sample = sampleGps().copy(batteryPercent = null)
        val trail = listOf(
            sampleGps(37.4208, -122.0852, ts = 1_766_591_700_000L),
            sampleGps(37.4215, -122.0846, ts = 1_766_591_850_000L),
            sample,
        )

        val card = renderer.renderCard(
            sample = sample,
            mode = TriggerMode.PERIODIC,
            trail = trail,
            subtitle = "Team Discord",
        )

        assertEquals(CoordinateImageCard.WIDTH, card.width)
        assertEquals(CoordinateImageCard.HEIGHT, card.height)
        assertEquals(CoordinateImageCard.DEFAULT_FILENAME, card.fileName)
        assertTrue(card.pngBytes.size > 1_000)
        // PNG magic header: 89 50 4E 47 0D 0A 1A 0A
        assertEquals(0x89.toByte(), card.pngBytes[0])
        assertEquals(0x50.toByte(), card.pngBytes[1])
        assertEquals(0x4E.toByte(), card.pngBytes[2])
        assertEquals(0x47.toByte(), card.pngBytes[3])

        val decoded = BitmapFactory.decodeByteArray(card.pngBytes, 0, card.pngBytes.size)
        assertNotNull(decoded)
        assertEquals(1200, decoded.width)
        assertEquals(630, decoded.height)
        // Apple-minimal card interior white ground (#FFFFFF)
        assertEquals(android.graphics.Color.WHITE, decoded.getPixel(36, 36))
    }

    @Test
    fun emailMimeMessage_embedsInlineCardAndAttachesPng() {
        val renderer = AndroidCoordinateCardRenderer()
        val sample = sampleGps().copy(batteryPercent = null)
        val card = renderer.renderCard(sample, TriggerMode.ONE_TIME)

        val session = Session.getInstance(Properties())
        val mime = EmailSmtpSender().buildMimeMessage(
            session = session,
            config = DestinationConfig.EmailSmtp(
                smtpHost = "smtp.example.com",
                smtpPort = 587,
                username = "alerts@example.com",
                toAddress = "team@example.com",
            ),
            from = "alerts@example.com",
            to = "team@example.com",
            sample = sample,
            formattedMessage = "Lat: 37.422094, Lon: -122.083922",
            imageCard = card,
        )

        val mixed = mime.content as jakarta.mail.internet.MimeMultipart
        assertEquals(2, mixed.count)
        val relatedPart = mixed.getBodyPart(0).content as jakarta.mail.internet.MimeMultipart
        assertEquals(2, relatedPart.count)
        val htmlContent = relatedPart.getBodyPart(0).content.toString()
        val inlineImagePart = relatedPart.getBodyPart(1)
        val attachedImagePart = mixed.getBodyPart(1)

        assertTrue(htmlContent.contains("cid:geopulse-card"))
        assertTrue(htmlContent.contains("https://maps.google.com?q=37.422094,-122.083922"))
        assertTrue(inlineImagePart.contentType.contains("image/png"))
        assertEquals("geopulse-coordinates.png", attachedImagePart.fileName)
        assertTrue(attachedImagePart.contentType.contains("image/png"))

        val rawOut = ByteArrayOutputStream()
        mime.writeTo(rawOut)
        val rawMime = rawOut.toString("UTF-8")
        assertTrue(rawMime.contains("Content-Type: text/html"))
        assertTrue(rawMime.contains("geopulse-coordinates.png"))
    }
}
