package dev.geopulse.app.data.network

import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

@Serializable
data class MqttLocationPayload(
    val app: String = "GeoPulse",
    val mode: String,
    val message: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double? = null,
    val speedKmh: Double,
    val bearingDegrees: Float? = null,
    val batteryPercent: Int? = null,
    val provider: String,
    val timestampMillis: Long,
    val timestampIso: String,
    val googleMapsUrl: String,
    @SerialName("card_image_b64")
    val cardImageB64: String? = null,
    @SerialName("map_card_b64")
    val mapCardB64: String? = null,
)

@Singleton
class MqttPublisher @Inject constructor() {
    private val json = Json { encodeDefaults = true }

    suspend fun publish(
        config: DestinationConfig.Mqtt,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
        imageCard: CoordinateImageCard? = null,
        mapCard: CoordinateImageCard? = null,
    ): HttpDispatchResult = withContext(Dispatchers.IO) {
        val broker = config.brokerUrl.trim()
        val topic = config.topic.trim()
        if (broker.isBlank() || topic.isBlank()) {
            return@withContext HttpDispatchResult(false, null, "MQTT broker URL or topic is missing", retryable = false)
        }
        val clientId = config.clientId.trim().ifBlank { "geopulse-${UUID.randomUUID().toString().take(8)}" }
        var client: MqttClient? = null
        try {
            client = MqttClient(broker, clientId, MemoryPersistence())
            val options = MqttConnectOptions().apply {
                isCleanSession = true
                connectionTimeout = 10
                keepAliveInterval = 20
                if (config.username.isNotBlank()) {
                    userName = config.username.trim()
                }
                if (config.password.isNotBlank()) {
                    password = config.password.toCharArray()
                }
                if (broker.startsWith("ssl://", ignoreCase = true)) {
                    socketFactory = SSLContext.getDefault().socketFactory
                }
            }
            client.connect(options)
            val payload = encodePayloadJson(sample, mode, formattedMessage, imageCard, mapCard)
            val message = MqttMessage(payload.toByteArray(StandardCharsets.UTF_8)).apply {
                qos = config.qos.coerceIn(0, 2)
                isRetained = config.retained
            }
            client.publish(topic, message)
            client.disconnect()
            HttpDispatchResult(
                success = true,
                httpCode = null,
                message = "Published to MQTT topic $topic (QoS ${message.qos})",
                retryable = false,
            )
        } catch (e: Exception) {
            HttpDispatchResult(
                success = false,
                httpCode = null,
                message = SecretRedactor.redact("MQTT error: ${e.message ?: e.javaClass.simpleName}"),
                retryable = true,
            )
        } finally {
            runCatching {
                if (client?.isConnected == true) client.disconnectForcibly(500, 500)
                client?.close()
            }
        }
    }

    internal fun encodePayloadJson(
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
        imageCard: CoordinateImageCard?,
        mapCard: CoordinateImageCard?,
    ): String {
        val effectiveMap = if (imageCard != null) mapCard else null
        val payload = MqttLocationPayload(
            mode = mode.name,
            message = formattedMessage,
            latitude = sample.latitude,
            longitude = sample.longitude,
            accuracyMeters = sample.accuracyMeters,
            altitudeMeters = sample.altitudeMeters,
            speedKmh = sample.speedKmh,
            bearingDegrees = sample.bearingDegrees,
            batteryPercent = sample.batteryPercent,
            provider = sample.provider,
            timestampMillis = sample.timestampMillis,
            timestampIso = Instant.ofEpochMilli(sample.timestampMillis).toString(),
            googleMapsUrl = sample.googleMapsUrl,
            cardImageB64 = imageCard?.let { Base64.getEncoder().encodeToString(it.pngBytes) },
            mapCardB64 = effectiveMap?.let { Base64.getEncoder().encodeToString(it.pngBytes) },
        )
        return json.encodeToString(payload)
    }
}
