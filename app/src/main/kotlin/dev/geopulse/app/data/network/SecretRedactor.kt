package dev.geopulse.app.data.network

/**
 * Sanitizes URLs, bot tokens, static-map API keys, auth headers, and credentials before persistence.
 */
object SecretRedactor {
    private val telegramTokenRegex = Regex("""\b\d{6,14}:[A-Za-z0-9_-]{20,}\b""")
    private val telegramBotPathRegex = Regex("""(/bot)([^/\s]+)""")
    private val discordWebhookRegex = Regex("""(https://(?:discord|discordapp)\.com/api/webhooks/[^/\s]+/)([^\s/?#]+)""")
    private val slackWebhookRegex = Regex("""(https://hooks\.slack\.com/services/[^/\s]+/)([^\s?#]+)""")
    private val bearerRegex = Regex("""(?i)(Bearer\s+)([A-Za-z0-9._~+/=-]+)""")
    private val passwordQueryRegex = Regex("""(?i)(token|access_token|api_key|key|secret|password|auth)=([^&\s]+)""")
    private val googleApiKeyRegex = Regex("""\bAIza[0-9A-Za-z_-]{15,}\b""")
    private val mapboxTokenRegex = Regex("""\b(?:pk|sk)\.[A-Za-z0-9._-]{16,}""")

    fun redact(input: String): String {
        if (input.isBlank()) return input
        return input
            .replace(telegramTokenRegex, "[REDACTED_TG_TOKEN]")
            .replace(telegramBotPathRegex, "$1[REDACTED]")
            .replace(discordWebhookRegex, "$1[REDACTED]")
            .replace(slackWebhookRegex, "$1[REDACTED]")
            .replace(bearerRegex, "$1[REDACTED]")
            .replace(passwordQueryRegex, "$1=[REDACTED]")
            .replace(googleApiKeyRegex, "[REDACTED_MAPS_KEY]")
            .replace(mapboxTokenRegex, "[REDACTED_MAPBOX_TOKEN]")
    }
}
