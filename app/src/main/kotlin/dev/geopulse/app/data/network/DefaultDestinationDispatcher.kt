package dev.geopulse.app.data.network

import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.FilterDecision
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

data class DispatchSummary(
    val eventId: Long,
    val totalDestinations: Int,
    val deliveredCount: Int,
    val failedCount: Int,
    val skippedCount: Int,
) {
    fun summaryText(): String = when {
        totalDestinations == 0 -> "Logged locally (no active integrations)"
        failedCount == 0 && deliveredCount > 0 -> "Delivered to $deliveredCount destination(s)"
        deliveredCount > 0 && failedCount > 0 -> "Delivered to $deliveredCount, failed $failedCount"
        skippedCount == totalDestinations -> "Skipped by movement/speed filter"
        else -> "Delivery failed ($failedCount destination(s))"
    }
}

fun interface RetryDelayStrategy {
    suspend fun delayBeforeAttempt(attemptIndex: Int)
}

@Singleton
class DefaultDestinationDispatcher @Inject constructor(
    private val destinationRepository: DestinationRepository,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: LocationHistoryRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
    private val httpClients: HttpDestinationClients,
    private val mqttPublisher: MqttPublisher,
    private val emailSmtpSender: EmailSmtpSender,
    private val retryDelayStrategy: RetryDelayStrategy,
    private val coordinateCardRenderer: CoordinateCardRenderer,
) {
    constructor(
        destinationRepository: DestinationRepository,
        settingsRepository: SettingsRepository,
        historyRepository: LocationHistoryRepository,
        diagnosticsRepository: DiagnosticsRepository,
        httpClients: HttpDestinationClients,
        mqttPublisher: MqttPublisher,
        emailSmtpSender: EmailSmtpSender,
        retryDelayStrategy: RetryDelayStrategy,
    ) : this(
        destinationRepository = destinationRepository,
        settingsRepository = settingsRepository,
        historyRepository = historyRepository,
        diagnosticsRepository = diagnosticsRepository,
        httpClients = httpClients,
        mqttPublisher = mqttPublisher,
        emailSmtpSender = emailSmtpSender,
        retryDelayStrategy = retryDelayStrategy,
        coordinateCardRenderer = AndroidCoordinateCardRenderer(),
    )

    private val lastDispatchedSampleByDestination = ConcurrentHashMap<String, LocationSample>()

    suspend fun dispatchSample(
        sample: LocationSample,
        mode: TriggerMode,
    ): DispatchSummary = coroutineScope {
        val config = settingsRepository.trackingConfig.first()
        val effectiveSample = if (config.includeBatteryTelemetry) sample else sample.copy(batteryPercent = null)
        val eventId = historyRepository.insertLocationEvent(effectiveSample, mode)
        val enabledDestinations = destinationRepository.getDestinationsSnapshot().filter { it.enabled }

        if (enabledDestinations.isEmpty()) {
            return@coroutineScope DispatchSummary(
                eventId = eventId,
                totalDestinations = 0,
                deliveredCount = 0,
                failedCount = 0,
                skippedCount = 0,
            )
        }

        val sharedImageCard by lazy {
            coordinateCardRenderer.renderCard(
                sample = effectiveSample,
                mode = mode,
            )
        }

        val records = enabledDestinations.map { destination ->
            async {
                val previous = lastDispatchedSampleByDestination[destination.id]
                val decision = TemplateFormatter.shouldDispatch(
                    sample = effectiveSample,
                    previousDispatchedSample = previous,
                    destination = destination,
                    globalMinDistanceMeters = config.minDistanceMeters,
                    globalMinSpeedKmh = config.minSpeedKmh,
                    mode = mode,
                )

                val record = when (decision) {
                    is FilterDecision.Skipped -> DeliveryRecord(
                        eventId = eventId,
                        destinationId = destination.id,
                        destinationName = destination.name,
                        destinationType = destination.type,
                        status = DeliveryStatus.SKIPPED_FILTER,
                        attemptCount = 0,
                        message = decision.reason,
                        timestampMillis = System.currentTimeMillis(),
                    )

                    FilterDecision.Allowed -> {
                        val imageForDest = if (destination.effectiveIncludeCoordinateImage &&
                            destination.config !is DestinationConfig.Slack
                        ) {
                            sharedImageCard
                        } else {
                            null
                        }
                        val delivered = sendWithExponentialBackoff(
                            destination = destination,
                            sample = effectiveSample,
                            mode = mode,
                            eventId = eventId,
                            imageCard = imageForDest,
                        )
                        if (delivered.status == DeliveryStatus.SUCCESS) {
                            lastDispatchedSampleByDestination[destination.id] = effectiveSample
                        }
                        delivered
                    }
                }
                historyRepository.insertDeliveryRecord(record)
                record
            }
        }.awaitAll()

        DispatchSummary(
            eventId = eventId,
            totalDestinations = records.size,
            deliveredCount = records.count { it.status == DeliveryStatus.SUCCESS },
            failedCount = records.count { it.status == DeliveryStatus.FAILED },
            skippedCount = records.count { it.status == DeliveryStatus.SKIPPED_FILTER },
        )
    }

    suspend fun testDestination(destination: Destination): DeliveryRecord {
        val config = settingsRepository.trackingConfig.first()
        val rawSample = historyRepository.getLatestSample() ?: LocationSample(
            latitude = 37.4220936,
            longitude = -122.083922,
            accuracyMeters = 5.0f,
            altitudeMeters = 12.0,
            speedMetersPerSecond = 0.0f,
            bearingDegrees = 0.0f,
            timestampMillis = System.currentTimeMillis(),
            provider = "geopulse-test",
            batteryPercent = null,
        )
        val sample = if (config.includeBatteryTelemetry) rawSample else rawSample.copy(batteryPercent = null)
        val formatted = TemplateFormatter.formatMessage(destination.messageTemplate, sample, TriggerMode.ONE_TIME)
        val imageForDest = if (destination.effectiveIncludeCoordinateImage &&
            destination.config !is DestinationConfig.Slack
        ) {
            coordinateCardRenderer.renderCard(
                sample = sample,
                mode = TriggerMode.ONE_TIME,
                subtitle = destination.name,
            )
        } else {
            null
        }
        val result = dispatchSingleAttempt(destination, sample, TriggerMode.ONE_TIME, "[TEST] $formatted", imageForDest)
        destinationRepository.recordTestOutcome(
            id = destination.id,
            success = result.success,
            timestampMillis = System.currentTimeMillis(),
        )
        diagnosticsRepository.log(
            level = if (result.success) DiagnosticLevel.INFO else DiagnosticLevel.WARN,
            source = destination.type.displayName,
            message = "Test '${destination.name}': ${result.message}",
        )
        return DeliveryRecord(
            eventId = 0,
            destinationId = destination.id,
            destinationName = destination.name,
            destinationType = destination.type,
            status = if (result.success) DeliveryStatus.SUCCESS else DeliveryStatus.FAILED,
            attemptCount = 1,
            httpCode = result.httpCode,
            message = result.message,
            timestampMillis = System.currentTimeMillis(),
        )
    }

    private suspend fun sendWithExponentialBackoff(
        destination: Destination,
        sample: LocationSample,
        mode: TriggerMode,
        eventId: Long,
        imageCard: CoordinateImageCard?,
        maxAttempts: Int = 3,
    ): DeliveryRecord {
        val formatted = TemplateFormatter.formatMessage(destination.messageTemplate, sample, mode)
        var lastResult = HttpDispatchResult(false, null, "Not attempted", retryable = false)

        for (attempt in 1..maxAttempts) {
            if (attempt > 1) {
                retryDelayStrategy.delayBeforeAttempt(attempt - 1)
            }
            lastResult = dispatchSingleAttempt(destination, sample, mode, formatted, imageCard)
            if (lastResult.success || !lastResult.retryable) {
                if (!lastResult.success) {
                    diagnosticsRepository.log(
                        level = DiagnosticLevel.ERROR,
                        source = destination.type.displayName,
                        message = "'${destination.name}' failed (attempt $attempt): ${lastResult.message}",
                    )
                }
                return DeliveryRecord(
                    eventId = eventId,
                    destinationId = destination.id,
                    destinationName = destination.name,
                    destinationType = destination.type,
                    status = if (lastResult.success) DeliveryStatus.SUCCESS else DeliveryStatus.FAILED,
                    attemptCount = attempt,
                    httpCode = lastResult.httpCode,
                    message = lastResult.message,
                    timestampMillis = System.currentTimeMillis(),
                )
            }
            diagnosticsRepository.log(
                level = DiagnosticLevel.WARN,
                source = destination.type.displayName,
                message = "'${destination.name}' transient error (attempt $attempt/$maxAttempts): ${lastResult.message}",
            )
        }

        return DeliveryRecord(
            eventId = eventId,
            destinationId = destination.id,
            destinationName = destination.name,
            destinationType = destination.type,
            status = DeliveryStatus.FAILED,
            attemptCount = maxAttempts,
            httpCode = lastResult.httpCode,
            message = lastResult.message,
            timestampMillis = System.currentTimeMillis(),
        )
    }

    private suspend fun dispatchSingleAttempt(
        destination: Destination,
        sample: LocationSample,
        mode: TriggerMode,
        formattedMessage: String,
        imageCard: CoordinateImageCard?,
    ): HttpDispatchResult = when (val cfg = destination.config) {
        is DestinationConfig.Telegram -> httpClients.sendTelegram(cfg, sample, formattedMessage, imageCard)
        is DestinationConfig.Discord -> httpClients.sendDiscord(cfg, sample, mode, formattedMessage, imageCard)
        is DestinationConfig.Slack -> httpClients.sendSlack(
            config = cfg,
            sample = sample,
            formattedMessage = formattedMessage,
            useRichBlockLayout = destination.effectiveIncludeCoordinateImage,
        )
        is DestinationConfig.GenericWebhook -> httpClients.sendGenericWebhook(cfg, sample, mode, formattedMessage, imageCard)
        is DestinationConfig.EmailSmtp -> emailSmtpSender.send(cfg, sample, formattedMessage, imageCard)
        is DestinationConfig.Mqtt -> mqttPublisher.publish(cfg, sample, mode, formattedMessage, imageCard)
    }
}

class ExponentialBackoffDelayStrategy : RetryDelayStrategy {
    override suspend fun delayBeforeAttempt(attemptIndex: Int) {
        val backoffMs = 1_000L * (1L shl (attemptIndex - 1).coerceAtLeast(0))
        delay(backoffMs.coerceAtMost(8_000L))
    }
}
