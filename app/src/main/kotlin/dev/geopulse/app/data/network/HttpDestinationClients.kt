package dev.geopulse.app.data.network

import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.CoordinateTextFormatter
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import java.time.Instant
import java.util.Base64
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import retrofit2.http.Url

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
    val cardImageBase64: String? = null,
    val mapImageBase64: String? = null,
    val coordinateImageMimeType: String? = null,
    val coordinateImageFilename: String? = null,
    val mapImageFilename: String? = null,
    val coordinateImageWidth: Int? = null,
    val coordinateImageHeight: Int? = null,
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
    private val pngMediaType = "image/png".toMediaType()

    suspend fun sendTelegram(
        config: DestinationConfig.Telegram,
        sample: LocationSample,
        formattedMessage: String,
        imageCard: CoordinateImageCard? = null,
        mapCard: CoordinateImageCard? = null,
    ): HttpDispatchResult {
        val base = telegramBaseUrl.trimEnd('/')
        val token = config.botToken.trim()
        val chatId = config.chatId.trim()
        if (token.isBlank() || chatId.isBlank()) {
            return HttpDispatchResult(false, null, "Telegram bot token or chat ID missing", retryable = false)
        }

        val replyMarkup = buildJsonObject {
            put(
                "inline_keyboard",
                buildJsonArray {
                    add(
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("text", "Open in Google Maps")
                                    put("url", sample.googleMapsUrl)
                                },
                            )
                        },
                    )
                },
            )
        }
        val replyMarkupJson = json.encodeToString(JsonObject.serializer(), replyMarkup)

        val primaryRes = when {
            imageCard != null && mapCard != null -> {
                val mediaArray = buildJsonArray {
                    add(
                        buildJsonObject {
                            put("type", "photo")
                            put("media", "attach://geopulse_coordinates")
                            put("caption", formattedMessage.take(1024))
                            if (config.parseMode.isNotBlank() && config.parseMode != "None") {
                                put("parse_mode", config.parseMode)
                            }
                        },
                    )
                    add(
                        buildJsonObject {
                            put("type", "photo")
                            put("media", "attach://geopulse_map")
                        },
                    )
                }
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("chat_id", chatId)
                    .addFormDataPart("media", json.encodeToString(mediaArray))
                    .addFormDataPart("reply_markup", replyMarkupJson)
                    .addFormDataPart(
                        "geopulse_coordinates",
                        imageCard.fileName,
                        imageCard.pngBytes.toRequestBody(pngMediaType),
                    )
                    .addFormDataPart(
                        "geopulse_map",
                        mapCard.fileName,
                        mapCard.pngBytes.toRequestBody(pngMediaType),
                    )
                    .build()

                executePostRequest(
                    url = "$base/bot$token/sendMediaGroup",
                    body = multipart,
                    successLabel = "Coordinate card and map album delivered",
                )
            }

            imageCard != null -> {
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("chat_id", chatId)
                    .addFormDataPart("caption", formattedMessage.take(1024))
                    .apply {
                        if (config.parseMode.isNotBlank() && config.parseMode != "None") {
                            addFormDataPart("parse_mode", config.parseMode)
                        }
                        addFormDataPart("reply_markup", replyMarkupJson)
                    }
                    .addFormDataPart(
                        "photo",
                        imageCard.fileName,
                        imageCard.pngBytes.toRequestBody(pngMediaType),
                    )
                    .build()

                executePostRequest(
                    url = "$base/bot$token/sendPhoto",
                    body = multipart,
                    successLabel = "Coordinate card photo delivered",
                )
            }

            else -> {
                val messagePayload = buildJsonObject {
                    put("chat_id", chatId)
                    put("text", formattedMessage)
                    if (config.parseMode.isNotBlank() && config.parseMode != "None") {
                        put("parse_mode", config.parseMode)
                    }
                    put("disable_web_page_preview", false)
                }
                executePost(
                    url = "$base/bot$token/sendMessage",
                    jsonBody = json.encodeToString(JsonObject.serializer(), messagePayload),
                )
            }
        }

        if (!primaryRes.success || !config.sendNativeLocationPin) {
            return primaryRes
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
            val detail = when {
                imageCard != null && mapCard != null -> "Media group album and Telegram location pin delivered"
                imageCard != null -> "Coordinate card photo and Telegram location pin delivered"
                else -> "Message and Telegram location pin delivered"
            }
            HttpDispatchResult(true, locRes.httpCode, detail, retryable = false)
        } else {
            HttpDispatchResult(
                success = true,
                httpCode = primaryRes.httpCode,
                message = "Primary message sent; location pin warning: ${locRes.message}",
                retryable = false,
            )
        }
    }

    suspend fun sendDiscord(
        config: DestinationConfig.Discord,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
        imageCard: CoordinateImageCard? = null,
        mapCard: CoordinateImageCard? = null,
    ): HttpDispatchResult {
        val url = config.webhookUrl.trim()
        if (!url.startsWith("https://") && !isLocalTestUrl(url)) {
            return HttpDispatchResult(false, null, "Discord webhook must use HTTPS", retryable = false)
        }

        val cardinalSummary =
            "${CoordinateTextFormatter.formatCardinalLatitude(sample.latitude)} • " +
                CoordinateTextFormatter.formatCardinalLongitude(sample.longitude)

        val primaryEmbed = buildJsonObject {
            put("title", config.embedTitle.ifBlank { "GeoPulse Location Update" })
            put("url", sample.googleMapsUrl)
            put("description", "$cardinalSummary\n[Open in Google Maps](${sample.googleMapsUrl})")
            put("color", 0x00B4D8)
            put("timestamp", Instant.ofEpochMilli(sample.timestampMillis).toString())
            put(
                "fields",
                buildJsonArray {
                    add(
                        field(
                            "Coordinates",
                            "`${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}`",
                            true,
                        ),
                    )
                    add(field("Accuracy", "±${"%.1f".format(Locale.US, sample.accuracyMeters)} m", true))
                    add(field("Speed", "${"%.1f".format(Locale.US, sample.speedKmh)} km/h", true))
                    add(field("Altitude", sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "N/A", true))
                    sample.bearingDegrees?.let { bearing ->
                        add(field("Heading", "${bearing.toInt()}°", true))
                    }
                    sample.batteryPercent?.let { battery ->
                        add(field("Battery", "$battery%", true))
                    }
                    add(field("Mode", mode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, true))
                },
            )
            if (imageCard != null) {
                put(
                    "image",
                    buildJsonObject {
                        put("url", "attachment://${imageCard.fileName}")
                    },
                )
            }
            put(
                "footer",
                buildJsonObject {
                    put("text", "GeoPulse • Privacy-first GPS telemetry")
                },
            )
        }

        val payload = buildJsonObject {
            if (config.username.isNotBlank()) put("username", config.username.trim())
            put("content", formattedMessage)
            put(
                "embeds",
                buildJsonArray {
                    add(primaryEmbed)
                    if (imageCard != null && mapCard != null) {
                        add(
                            buildJsonObject {
                                put("title", "Map Snapshot")
                                put("url", sample.googleMapsUrl)
                                put("color", 0x00B4D8)
                                put(
                                    "image",
                                    buildJsonObject {
                                        put("url", "attachment://${mapCard.fileName}")
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }

        val jsonText = json.encodeToString(JsonObject.serializer(), payload)
        return if (imageCard != null) {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("payload_json", jsonText)
                .addFormDataPart(
                    "files[0]",
                    imageCard.fileName,
                    imageCard.pngBytes.toRequestBody(pngMediaType),
                )
                .apply {
                    if (mapCard != null) {
                        addFormDataPart(
                            "files[1]",
                            mapCard.fileName,
                            mapCard.pngBytes.toRequestBody(pngMediaType),
                        )
                    }
                }
                .build()
            val label = if (mapCard != null) {
                "Discord dual embeds with coordinate card and map snapshot delivered"
            } else {
                "Discord embed with coordinate card delivered"
            }
            executePostRequest(
                url = url,
                body = multipart,
                successLabel = label,
            )
        } else {
            executePost(url, jsonText)
        }
    }

    suspend fun sendSlack(
        config: DestinationConfig.Slack,
        sample: LocationSample,
        formattedMessage: String,
        useRichBlockLayout: Boolean = true,
        mapCard: CoordinateImageCard? = null,
    ): HttpDispatchResult {
        val url = config.webhookUrl.trim()
        if (!url.startsWith("https://") && !isLocalTestUrl(url)) {
            return HttpDispatchResult(false, null, "Slack webhook must use HTTPS", retryable = false)
        }

        val payload = if (useRichBlockLayout) {
            val coordsText = "`${"%.6f".format(Locale.US, sample.latitude)}, ${"%.6f".format(Locale.US, sample.longitude)}`"
            val accText = "±${"%.1f".format(Locale.US, sample.accuracyMeters)} m"
            val speedText = "${"%.1f".format(Locale.US, sample.speedKmh)} km/h"
            val altText = sample.altitudeMeters?.let { "${"%.1f".format(Locale.US, it)} m" } ?: "N/A"
            val timeText = TemplateFormatter.formatTimestamp(sample.timestampMillis)

            buildJsonObject {
                put("text", "$formattedMessage\n<${sample.googleMapsUrl}|Open in Google Maps>")
                if (config.channelLabel.isNotBlank()) {
                    put("username", config.channelLabel.trim())
                }
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "header")
                                put(
                                    "text",
                                    buildJsonObject {
                                        put("type", "plain_text")
                                        put("text", "GeoPulse Location Update")
                                        put("emoji", false)
                                    },
                                )
                            },
                        )
                        add(
                            buildJsonObject {
                                put("type", "section")
                                put(
                                    "fields",
                                    buildJsonArray {
                                        add(slackMrkdwn("*Coordinates*\n$coordsText"))
                                        add(slackMrkdwn("*Accuracy*\n$accText"))
                                        add(slackMrkdwn("*Speed*\n$speedText"))
                                        add(slackMrkdwn("*Altitude*\n$altText"))
                                    },
                                )
                            },
                        )
                        add(
                            buildJsonObject {
                                put("type", "section")
                                put(
                                    "text",
                                    slackMrkdwn("*Coordinate Snapshot Card* (`${CoordinateImageCard.DEFAULT_FILENAME}`)\n$formattedMessage"),
                                )
                            },
                        )
                        if (mapCard != null) {
                            add(
                                buildJsonObject {
                                    put("type", "section")
                                    put(
                                        "text",
                                        slackMrkdwn("*Satellite Map Snapshot* (`${mapCard.fileName}` • ${mapCard.width}×${mapCard.height} PNG)"),
                                    )
                                },
                            )
                        }
                        add(
                            buildJsonObject {
                                put("type", "context")
                                put(
                                    "elements",
                                    buildJsonArray {
                                        add(slackMrkdwn("Captured $timeText • Provider ${sample.provider}"))
                                    },
                                )
                            },
                        )
                        add(
                            buildJsonObject {
                                put("type", "actions")
                                put(
                                    "elements",
                                    buildJsonArray {
                                        add(
                                            buildJsonObject {
                                                put("type", "button")
                                                put(
                                                    "text",
                                                    buildJsonObject {
                                                        put("type", "plain_text")
                                                        put("text", "Open in Google Maps")
                                                        put("emoji", false)
                                                    },
                                                )
                                                put("url", sample.googleMapsUrl)
                                                put("style", "primary")
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    },
                )
            }
        } else {
            buildJsonObject {
                put("text", "$formattedMessage\n<${sample.googleMapsUrl}|Open in Google Maps>")
                if (config.channelLabel.isNotBlank()) {
                    put("username", config.channelLabel.trim())
                }
            }
        }
        return executePost(url, json.encodeToString(JsonObject.serializer(), payload))
    }

    suspend fun sendGenericWebhook(
        config: DestinationConfig.GenericWebhook,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
        imageCard: CoordinateImageCard? = null,
        mapCard: CoordinateImageCard? = null,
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
        val effectiveMap = if (imageCard != null) mapCard else null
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
            cardImageBase64 = imageCard?.let { Base64.getEncoder().encodeToString(it.pngBytes) },
            mapImageBase64 = effectiveMap?.let { Base64.getEncoder().encodeToString(it.pngBytes) },
            coordinateImageMimeType = imageCard?.let { "image/png" },
            coordinateImageFilename = imageCard?.fileName,
            mapImageFilename = effectiveMap?.fileName,
            coordinateImageWidth = imageCard?.width,
            coordinateImageHeight = imageCard?.height,
        )
        return executePost(url, json.encodeToString(payload), headers)
    }

    private suspend fun executePost(
        url: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
    ): HttpDispatchResult = executePostRequest(
        url = url,
        body = jsonBody.toRequestBody(jsonMediaType),
        headers = headers,
    )

    private suspend fun executePostRequest(
        url: String,
        body: RequestBody,
        headers: Map<String, String> = emptyMap(),
        successLabel: String? = null,
    ): HttpDispatchResult {
        return try {
            val response = api.postJson(
                url = url,
                headers = headers,
                body = body,
            )
            val code = response.code()
            if (response.isSuccessful) {
                HttpDispatchResult(
                    success = true,
                    httpCode = code,
                    message = if (successLabel != null) "$successLabel (HTTP $code)" else "Delivered (HTTP $code)",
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

    private fun slackMrkdwn(text: String): JsonObject = buildJsonObject {
        put("type", "mrkdwn")
        put("text", text)
    }

    private fun isLocalTestUrl(url: String): Boolean =
        url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")

    companion object {
        const val TELEGRAM_DEFAULT_BASE_URL = "https://api.telegram.org"
    }
}
