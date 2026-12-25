package dev.geopulse.app.data.network

import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.CoordinateTextFormatter
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import jakarta.activation.DataHandler
import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.Part
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeBodyPart
import jakarta.mail.internet.MimeMessage
import jakarta.mail.internet.MimeMultipart
import jakarta.mail.util.ByteArrayDataSource
import java.util.Locale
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
        imageCard: CoordinateImageCard? = null,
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
            val mime = buildMimeMessage(session, config, from, to, sample, formattedMessage, imageCard)
            Transport.send(mime)
            HttpDispatchResult(
                success = true,
                httpCode = null,
                message = if (imageCard != null) "Email with coordinate card dispatched to $to" else "Email dispatched to $to",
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

    internal fun buildMimeMessage(
        session: Session,
        config: DestinationConfig.EmailSmtp,
        from: String,
        to: String,
        sample: LocationSample,
        formattedMessage: String,
        imageCard: CoordinateImageCard?,
    ): MimeMessage = MimeMessage(session).apply {
        setFrom(InternetAddress(from))
        setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false))
        val prefix = config.subjectPrefix.trim().ifBlank { "[GeoPulse]" }
        subject = "$prefix Location Update (${String.format(Locale.US, "%.4f", sample.latitude)}, ${String.format(Locale.US, "%.4f", sample.longitude)})"

        if (imageCard == null) {
            setText("$formattedMessage\n\nGoogle Maps: ${sample.googleMapsUrl}\n", "UTF-8")
        } else {
            val mixedMultipart = MimeMultipart("mixed")

            val relatedContainer = MimeBodyPart()
            val relatedMultipart = MimeMultipart("related")

            val htmlBodyPart = MimeBodyPart().apply {
                setContent(buildHtmlReport(sample, formattedMessage), "text/html; charset=UTF-8")
            }
            val inlineImagePart = MimeBodyPart().apply {
                dataHandler = DataHandler(ByteArrayDataSource(imageCard.pngBytes, "image/png"))
                setHeader("Content-ID", "<geopulse-card>")
                disposition = Part.INLINE
                fileName = imageCard.fileName
            }
            relatedMultipart.addBodyPart(htmlBodyPart)
            relatedMultipart.addBodyPart(inlineImagePart)
            relatedContainer.setContent(relatedMultipart)

            val attachmentPart = MimeBodyPart().apply {
                dataHandler = DataHandler(ByteArrayDataSource(imageCard.pngBytes, "image/png"))
                disposition = Part.ATTACHMENT
                fileName = imageCard.fileName
            }

            mixedMultipart.addBodyPart(relatedContainer)
            mixedMultipart.addBodyPart(attachmentPart)
            setContent(mixedMultipart)
        }
        saveChanges()
    }

    private fun buildHtmlReport(
        sample: LocationSample,
        formattedMessage: String,
    ): String {
        val escapedMsg = formattedMessage
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br/>")
        val cardinalCoords =
            "${CoordinateTextFormatter.formatCardinalLatitude(sample.latitude)}, ${CoordinateTextFormatter.formatCardinalLongitude(sample.longitude)}"
        val timestamp = TemplateFormatter.formatTimestamp(sample.timestampMillis)
        return """
            <html>
              <body style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#F4F7FA;color:#0B1524;padding:24px;">
                <div style="max-width:600px;margin:0 auto;background:#FFFFFF;border-radius:16px;padding:24px;">
                  <h2 style="margin:0 0 8px 0;color:#081426;">GeoPulse Location Update</h2>
                  <p style="margin:0 0 16px 0;color:#475569;font-size:14px;">$cardinalCoords &bull; Captured $timestamp</p>
                  <img src="cid:geopulse-card" alt="GeoPulse Coordinate Snapshot" style="width:100%;max-width:552px;border-radius:12px;display:block;margin-bottom:16px;" />
                  <p style="margin:0 0 20px 0;font-size:14px;line-height:1.5;color:#0B1524;">$escapedMsg</p>
                  <a href="${sample.googleMapsUrl}" style="display:inline-block;background:#007791;color:#FFFFFF;text-decoration:none;padding:12px 20px;border-radius:999px;font-weight:600;font-size:14px;">Open in Google Maps</a>
                </div>
              </body>
            </html>
        """.trimIndent()
    }
}
