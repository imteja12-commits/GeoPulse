package dev.geopulse.app.data.network

import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import retrofit2.http.Url
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface DestinationHttpApi {
    @POST
    suspend fun postJson(
        @Url url: String,
        @HeaderMap headers: Map<String, String> = emptyMap(),
        @Body body: RequestBody,
    ): Response<Unit>
}

data class HttpDispatchResult(
    val success: Boolean,
    val httpCode: Int?,
    val message: String,
    val retryable: Boolean,
)

@Serializable
data class GenericWebhookPayload(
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
)

@Singleton
class HttpDestinationClients(
    private val api: DestinationHttpApi,
    private val telegramBaseUrl: String,
) {
    @Inject
    constructor(api: DestinationHttpApi) : this(api, TELEGRAM_DEFAULT_BASE_URL)
    private val json = Json { encodeDefaults = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendTelegram(
        config: DestinationConfig.Telegram,
        sample: LocationSample,
        formattedMessage: String,
    ): HttpDispatchResult {
        val base = telegramBaseUrl.trimEnd('/')
        val token = config.botToken.trim()
        val chatId = config.chatId.trim()
        if (token.isBlank() || chatId.isBlank()) {
            return HttpDispatchResult(false, null, "Telegram bot token or chat ID missing", retryable = false)
        }

        val messagePayload = buildJsonObject {
            put("chat_id", chatId)
            put("text", formattedMessage)
            if (config.parseMode.isNotBlank() && config.parseMode != "None") {
                put("parse_mode", config.parseMode)
            }
            put("disable_web_page_preview", false)
        }

        val msgRes = executePost(
            url = "$base/bot$token/sendMessage",
            jsonBody = json.encodeToString(JsonObject.serializer(), messagePayload),
        )
        if (!msgRes.success || !config.sendNativeLocationPin) {
            return msgRes
        }

        val locPayload = buildJsonObject {
            put("chat_id", chatId)
            put("latitude", sample.latitude)
            put("longitude", sample.longitude)
            put("horizontal_accuracy", sample.accuracyMeters.toDouble())
        }
        val locRes = executePost(
            url = "$base/bot$token/sendLocation",
            jsonBody = json.encodeToString(JsonObject.serializer(), locPayload),
        )
        return if (locRes.success) {
            HttpDispatchResult(true, locRes.httpCode, "Message and Telegram location pin delivered", retryable = false)
        } else {
            HttpDispatchResult(
                success = true,
                httpCode = msgRes.httpCode,
                message = "Message sent; location pin warning: ${locRes.message}",
                retryable = false,
            )
        }
    }

    suspend fun sendDiscord(
        config: DestinationConfig.Discord,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
    ): HttpDispatchResult {
        val url = config.webhookUrl.trim()
        if (!url.startsWith("https://") && !isLocalTestUrl(url)) {
            return HttpDispatchResult(false, null, "Discord webhook must use HTTPS", retryable = false)
        }
        val payload = buildJsonObject {
            if (config.username.isNotBlank()) put("username", config.username.trim())
            put("content", formattedMessage)
            put(
                "embeds",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("title", config.embedTitle.ifBlank { "GeoPulse Location Update" })
                            put("url", sample.googleMapsUrl)
                            put("color", 0x00B4D8)
                            put("timestamp", Instant.ofEpochMilli(sample.timestampMillis).toString())
                            put(
                                "fields",
                                buildJsonArray {
                                    add(field("Coordinates", "${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}", true))
                                    add(field("Accuracy", "${"%.1f".format(Locale.US, sample.accuracyMeters)} m", true))
                                    add(field("Speed", "${"%.1f".format(Locale.US, sample.speedKmh)} km/h", true))
                                    add(field("Altitude", sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "N/A", true))
                                    add(field("Mode", mode.name.lowercase().replace('_', ' '), true))
                                    add(field("Maps", "[Open in Google Maps](${sample.googleMapsUrl})", true))
                                },
                            )
                        },
                    )
                },
            )
        }
        return executePost(url, json.encodeToString(JsonObject.serializer(), payload))
    }

    suspend fun sendSlack(
        config: DestinationConfig.Slack,
        sample: LocationSample,
        formattedMessage: String,
    ): HttpDispatchResult {
        val url = config.webhookUrl.trim()
        if (!url.startsWith("https://") && !isLocalTestUrl(url)) {
            return HttpDispatchResult(false, null, "Slack webhook must use HTTPS", retryable = false)
        }
        val payload = buildJsonObject {
            put("text", "$formattedMessage\n<${sample.googleMapsUrl}|Open in Google Maps>")
            if (config.channelLabel.isNotBlank()) {
                put("username", config.channelLabel.trim())
            }
        }
        return executePost(url, json.encodeToString(JsonObject.serializer(), payload))
    }

    suspend fun sendGenericWebhook(
        config: DestinationConfig.GenericWebhook,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
    ): HttpDispatchResult {
        val url = config.url.trim()
        if (!url.startsWith("https://") && !isLocalTestUrl(url)) {
            return HttpDispatchResult(false, null, "Webhook URL must use HTTPS", retryable = false)
        }
        val headers = buildMap {
            if (config.bearerToken.isNotBlank()) {
                put("Authorization", "Bearer ${config.bearerToken.trim()}")
            }
            if (config.customHeaderName.isNotBlank() && config.customHeaderValue.isNotBlank()) {
                put(config.customHeaderName.trim(), config.customHeaderValue.trim())
            }
        }
        val payload = GenericWebhookPayload(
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
        )
        return executePost(url, json.encodeToString(payload), headers)
    }

    private suspend fun executePost(
        url: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
    ): HttpDispatchResult {
        return try {
            val response = api.postJson(
                url = url,
                headers = headers,
                body = jsonBody.toRequestBody(jsonMediaType),
            )
            val code = response.code()
            if (response.isSuccessful) {
                HttpDispatchResult(
                    success = true,
                    httpCode = code,
                    message = "Delivered (HTTP $code)",
                    retryable = false,
                )
            } else {
                val retryable = code == 429 || code >= 500
                HttpDispatchResult(
                    success = false,
                    httpCode = code,
                    message = SecretRedactor.redact("HTTP $code: ${response.message().ifBlank { "Request rejected" }}"),
                    retryable = retryable,
                )
            }
        } catch (e: Exception) {
            HttpDispatchResult(
                success = false,
                httpCode = null,
                message = SecretRedactor.redact(e.message ?: e.javaClass.simpleName),
                retryable = true,
            )
        }
    }

    private fun field(name: String, value: String, inline: Boolean): JsonObject = buildJsonObject {
        put("name", name)
        put("value", value)
        put("inline", inline)
    }

    private fun isLocalTestUrl(url: String): Boolean =
        url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")

    companion object {
        const val TELEGRAM_DEFAULT_BASE_URL = "https://api.telegram.org"
    }
}
