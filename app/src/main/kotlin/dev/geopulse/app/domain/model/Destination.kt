package dev.geopulse.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class DestinationType(
    val displayName: String,
    val shortDescription: String,
    val defaultIncludeCoordinateImage: Boolean,
) {
    TELEGRAM(
        displayName = "Telegram Bot",
        shortDescription = "Send coordinate card images, messages, and native location pins",
        defaultIncludeCoordinateImage = true,
    ),
    DISCORD(
        displayName = "Discord Webhook",
        shortDescription = "Post rich embeds with attached coordinate card visuals and Maps links",
        defaultIncludeCoordinateImage = true,
    ),
    WEBHOOK(
        displayName = "Generic Webhook",
        shortDescription = "Send signed or custom-header HTTPS JSON payloads to any endpoint",
        defaultIncludeCoordinateImage = false,
    ),
    SLACK(
        displayName = "Slack Webhook",
        shortDescription = "Deliver structured Block Kit location cards to Slack Incoming Webhooks",
        defaultIncludeCoordinateImage = true,
    ),
    EMAIL(
        displayName = "Email (SMTP)",
        shortDescription = "Send TLS-encrypted location reports with embedded coordinate cards",
        defaultIncludeCoordinateImage = true,
    ),
    MQTT(
        displayName = "MQTT Broker",
        shortDescription = "Publish telemetry JSON to an MQTT v3.1.1 broker topic",
        defaultIncludeCoordinateImage = false,
    ),
}

@Serializable
data class Destination(
    val id: String,
    val name: String,
    val type: DestinationType,
    val enabled: Boolean = true,
    val messageTemplate: String = DEFAULT_TEMPLATE,
    val minDistanceMeters: Float = 0f,
    val minSpeedKmh: Float = 0f,
    val config: DestinationConfig,
    val includeCoordinateImage: Boolean? = null,
    val lastTestSuccess: Boolean? = null,
    val lastTestedAtMillis: Long? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    val effectiveIncludeCoordinateImage: Boolean
        get() = includeCoordinateImage ?: type.defaultIncludeCoordinateImage

    companion object {
        const val DEFAULT_TEMPLATE: String =
            "GeoPulse Update ({{mode}})\nLat: {{lat}}, Lon: {{lon}}\nAccuracy: {{accuracy}} m | Speed: {{speed}} km/h\nTime: {{time}}\nMap: {{maps_url}}"
    }
}

/**
 * Polymorphic destination configuration.
 * All concrete implementations override toString() so secrets are never printed in logs or crash dumps.
 */
@Serializable
sealed interface DestinationConfig {
    fun maskedEndpoint(): String
    fun validate(): List<String>

    @Serializable
    @SerialName("telegram")
    data class Telegram(
        val botToken: String = "",
        val chatId: String = "",
        val sendNativeLocationPin: Boolean = true,
        val parseMode: String = "Markdown",
    ) : DestinationConfig {
        override fun maskedEndpoint(): String {
            val maskedChat = if (chatId.length > 4) "***${chatId.takeLast(4)}" else chatId.ifBlank { "Unset" }
            return "Bot -> Chat $maskedChat"
        }

        override fun validate(): List<String> = buildList {
            if (botToken.isBlank() || !botToken.contains(":")) {
                add("Enter a valid Telegram Bot token (e.g. 123456:ABC-DEF...).")
            }
            if (chatId.isBlank()) {
                add("Enter a target Telegram chat or channel ID.")
            }
        }

        override fun toString(): String =
            "Telegram(chatId=***, sendNativeLocationPin=$sendNativeLocationPin)"
    }

    @Serializable
    @SerialName("discord")
    data class Discord(
        val webhookUrl: String = "",
        val username: String = "GeoPulse",
        val embedTitle: String = "GeoPulse Location Update",
    ) : DestinationConfig {
        override fun maskedEndpoint(): String = maskUrlHost(webhookUrl)

        override fun validate(): List<String> = buildList {
            if (!webhookUrl.startsWith("https://")) {
                add("Discord webhook URL must start with https://.")
            } else if (!webhookUrl.contains("discord.com/api/webhooks/") && !webhookUrl.contains("discordapp.com/api/webhooks/")) {
                add("Enter a valid Discord webhook URL.")
            }
        }

        override fun toString(): String = "Discord(endpoint=${maskedEndpoint()}, username=$username)"
    }

    @Serializable
    @SerialName("slack")
    data class Slack(
        val webhookUrl: String = "",
        val channelLabel: String = "",
    ) : DestinationConfig {
        override fun maskedEndpoint(): String = maskUrlHost(webhookUrl)

        override fun validate(): List<String> = buildList {
            if (!webhookUrl.startsWith("https://")) {
                add("Slack webhook URL must start with https://.")
            } else if (!webhookUrl.contains("hooks.slack.com/")) {
                add("Enter a valid Slack Incoming Webhook URL.")
            }
        }

        override fun toString(): String = "Slack(endpoint=${maskedEndpoint()}, channelLabel=$channelLabel)"
    }

    @Serializable
    @SerialName("webhook")
    data class GenericWebhook(
        val url: String = "",
        val bearerToken: String = "",
        val customHeaderName: String = "",
        val customHeaderValue: String = "",
    ) : DestinationConfig {
        override fun maskedEndpoint(): String = maskUrlHost(url)

        override fun validate(): List<String> = buildList {
            if (!url.startsWith("https://")) {
                add("Webhook URL must use HTTPS (https://...).")
            }
            if (customHeaderValue.isNotBlank() && customHeaderName.isBlank()) {
                add("Provide a header name when specifying a custom header value.")
            }
        }

        override fun toString(): String = "GenericWebhook(endpoint=${maskedEndpoint()})"
    }

    @Serializable
    @SerialName("email")
    data class EmailSmtp(
        val smtpHost: String = "",
        val smtpPort: Int = 587,
        val useStartTls: Boolean = true,
        val useSsl: Boolean = false,
        val username: String = "",
        val password: String = "",
        val fromAddress: String = "",
        val toAddress: String = "",
        val subjectPrefix: String = "[GeoPulse]",
    ) : DestinationConfig {
        override fun maskedEndpoint(): String =
            if (toAddress.isNotBlank()) "$toAddress via ${smtpHost.ifBlank { "SMTP" }}:$smtpPort" else "Unconfigured SMTP"

        override fun validate(): List<String> = buildList {
            if (smtpHost.isBlank()) add("SMTP host is required.")
            if (smtpPort !in 1..65535) add("SMTP port must be between 1 and 65535.")
            if (toAddress.isBlank() || !toAddress.contains("@")) add("Valid recipient email address is required.")
            if (fromAddress.isNotBlank() && !fromAddress.contains("@")) add("Sender email address is invalid.")
        }

        override fun toString(): String =
            "EmailSmtp(host=$smtpHost:$smtpPort, to=$toAddress)"
    }

    @Serializable
    @SerialName("mqtt")
    data class Mqtt(
        val brokerUrl: String = "",
        val topic: String = "geopulse/location",
        val clientId: String = "",
        val username: String = "",
        val password: String = "",
        val qos: Int = 1,
        val retained: Boolean = false,
    ) : DestinationConfig {
        override fun maskedEndpoint(): String =
            if (brokerUrl.isNotBlank()) "$brokerUrl -> $topic" else "Unconfigured MQTT"

        override fun validate(): List<String> = buildList {
            if (!brokerUrl.startsWith("ssl://") && !brokerUrl.startsWith("tcp://")) {
                add("MQTT broker URL must start with ssl:// (recommended) or tcp://.")
            }
            if (topic.isBlank()) add("MQTT publish topic is required.")
            if (qos !in 0..2) add("QoS must be 0, 1, or 2.")
        }

        override fun toString(): String =
            "Mqtt(broker=$brokerUrl, topic=$topic, qos=$qos)"
    }
}

private fun maskUrlHost(rawUrl: String): String {
    if (rawUrl.isBlank()) return "Not configured"
    val withoutScheme = rawUrl.substringAfter("://", rawUrl)
    val host = withoutScheme.substringBefore("/")
    return if (host.isNotBlank()) "https://$host/***" else "Configured endpoint"
}
