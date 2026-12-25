package dev.geopulse.app

import dev.geopulse.app.data.network.SecretRedactor
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.MapSnapshotProvider
import dev.geopulse.app.domain.model.MapSnapshotStyle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretRedactorAndDestinationTest {

    @Test
    fun secretRedactor_stripsSensitiveTokensWebhookPathsAndMapApiKeys() {
        val raw = "POST https://api.telegram.org/bot123456789:AAH_superSecretBotToken_999/sendMessage " +
            "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9 " +
            "https://discord.com/api/webhooks/123456/secretDiscordTokenXYZ " +
            "https://hooks.slack.com/services/T000/B000/secretSlackToken " +
            "https://maps.googleapis.com/maps/api/staticmap?center=37.4,-122.0&key=AIzaSySecretGoogleMapsKeyValue12345 " +
            "https://api.mapbox.com/styles/v1/mapbox/satellite-streets-v12/static/pin-l+22d3ee(-122,37)/-122,37,16,0/1200x675@2x?access_token=pk.eySecretMapboxPublicToken123456 " +
            "?api_key=my_secret_value"

        val redacted = SecretRedactor.redact(raw)

        assertFalse(redacted.contains("AAH_superSecretBotToken_999"))
        assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
        assertFalse(redacted.contains("secretDiscordTokenXYZ"))
        assertFalse(redacted.contains("secretSlackToken"))
        assertFalse(redacted.contains("AIzaSySecretGoogleMapsKeyValue12345"))
        assertFalse(redacted.contains("pk.eySecretMapboxPublicToken123456"))
        assertFalse(redacted.contains("my_secret_value"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun destinationAndMapConfigsToString_neverExposeSecrets() {
        val tg = DestinationConfig.Telegram(botToken = "123456:SECRET_ABC_XYZ", chatId = "-100999888")
        val dc = DestinationConfig.Discord(webhookUrl = "https://discord.com/api/webhooks/111/SECRET_TOKEN")
        val wh = DestinationConfig.GenericWebhook(
            url = "https://example.com/hook",
            bearerToken = "SECRET_BEARER",
            customHeaderName = "X-Key",
            customHeaderValue = "SECRET_HEADER",
        )
        val smtp = DestinationConfig.EmailSmtp(
            smtpHost = "smtp.example.com",
            username = "user@example.com",
            password = "SECRET_SMTP_PASSWORD",
            toAddress = "dest@example.com",
        )
        val mqtt = DestinationConfig.Mqtt(
            brokerUrl = "ssl://broker.example.com:8883",
            topic = "geo/loc",
            username = "mqttuser",
            password = "SECRET_MQTT_PASSWORD",
        )
        val mapConfig = MapSnapshotConfig(
            enabled = true,
            provider = MapSnapshotProvider.GOOGLE_STATIC_MAPS,
            apiKey = "AIzaSySECRET_MAPS_API_KEY_999",
            style = MapSnapshotStyle.HYBRID,
            zoom = 16,
        )

        listOf(tg, dc, wh, smtp, mqtt, mapConfig).forEach { cfg ->
            val str = cfg.toString()
            assertFalse("Secret leaked in $str", str.contains("SECRET"))
        }
        assertTrue(mapConfig.toString().contains("hasApiKey=true"))
    }

    @Test
    fun destinationValidation_flagsInvalidInputs() {
        assertTrue(DestinationConfig.Telegram(botToken = "bad", chatId = "").validate().size == 2)
        assertTrue(DestinationConfig.Discord(webhookUrl = "http://insecure.com").validate().isNotEmpty())
        assertTrue(DestinationConfig.Slack(webhookUrl = "https://not-slack.com/abc").validate().isNotEmpty())
        assertTrue(DestinationConfig.GenericWebhook(url = "http://plain.http.test").validate().isNotEmpty())
        assertTrue(DestinationConfig.EmailSmtp(smtpHost = "", toAddress = "invalid").validate().size >= 2)
        assertTrue(DestinationConfig.Mqtt(brokerUrl = "http://wrong-scheme", topic = "").validate().size == 2)
    }
}
