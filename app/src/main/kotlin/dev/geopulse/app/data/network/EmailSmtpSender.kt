package dev.geopulse.app.data.network

import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class EmailSmtpSender @Inject constructor() {

    suspend fun send(
        config: DestinationConfig.EmailSmtp,
        sample: LocationSample,
        formattedMessage: String,
    ): HttpDispatchResult = withContext(Dispatchers.IO) {
        val host = config.smtpHost.trim()
        val to = config.toAddress.trim()
        val from = config.fromAddress.trim().ifBlank { config.username.trim() }
        if (host.isBlank() || to.isBlank() || from.isBlank()) {
            return@withContext HttpDispatchResult(
                success = false,
                httpCode = null,
                message = "SMTP host, sender, or recipient address is missing",
                retryable = false,
            )
        }

        try {
            val props = Properties().apply {
                put("mail.smtp.host", host)
                put("mail.smtp.port", config.smtpPort.toString())
                put("mail.smtp.auth", config.username.isNotBlank().toString())
                put("mail.smtp.connectiontimeout", "10000")
                put("mail.smtp.timeout", "10000")
                put("mail.smtp.writetimeout", "10000")
                put("mail.smtp.ssl.checkserveridentity", "true")
                if (config.useStartTls) {
                    put("mail.smtp.starttls.enable", "true")
                    put("mail.smtp.starttls.required", "true")
                }
                if (config.useSsl) {
                    put("mail.smtp.ssl.enable", "true")
                }
            }

            val authenticator = if (config.username.isNotBlank()) {
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication =
                        PasswordAuthentication(config.username.trim(), config.password)
                }
            } else {
                null
            }

            val session = Session.getInstance(props, authenticator)
            val mime = MimeMessage(session).apply {
                setFrom(InternetAddress(from))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false))
                val prefix = config.subjectPrefix.trim().ifBlank { "[GeoPulse]" }
                subject = "$prefix Location Update (${"%.4f".format(sample.latitude)}, ${"%.4f".format(sample.longitude)})"
                setText("$formattedMessage\n\nGoogle Maps: ${sample.googleMapsUrl}\n", "UTF-8")
            }

            Transport.send(mime)
            HttpDispatchResult(
                success = true,
                httpCode = null,
                message = "Email dispatched to $to",
                retryable = false,
            )
        } catch (e: Exception) {
            HttpDispatchResult(
                success = false,
                httpCode = null,
                message = SecretRedactor.redact("SMTP error: ${e.message ?: e.javaClass.simpleName}"),
                retryable = true,
            )
        }
    }
}
