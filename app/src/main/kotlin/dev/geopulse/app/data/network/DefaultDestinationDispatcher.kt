package dev.geopulse.app.data.network

import dev.geopulse.app.data.media.AndroidCoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.FilterDecision
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private val mapSnapshotRepository: MapSnapshotRepository,
    private val mapSnapshotRenderer: MapSnapshotRenderer,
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
        coordinateCardRenderer: CoordinateCardRenderer = AndroidCoordinateCardRenderer(),
    ) : this(
        destinationRepository = destinationRepository,
        settingsRepository = settingsRepository,
        historyRepository = historyRepository,
        diagnosticsRepository = diagnosticsRepository,
        httpClients = httpClients,
        mqttPublisher = mqttPublisher,
        emailSmtpSender = emailSmtpSender,
        retryDelayStrategy = retryDelayStrategy,
        coordinateCardRenderer = coordinateCardRenderer,
        mapSnapshotRepository = DisabledMapSnapshotRepository,
        mapSnapshotRenderer = DisabledMapSnapshotRenderer,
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

        val mapConfig = mapSnapshotRepository.getSnapshotConfig()
        val sharedImageCard by lazy {
            coordinateCardRenderer.renderCard(
                sample = effectiveSample,
                mode = mode,
            )
        }
        val mapMutex = Mutex()
        var cachedMapResolved = false
        var cachedMapCard: CoordinateImageCard? = null

        suspend fun resolveMapCardIfNeeded(destination: Destination): CoordinateImageCard? {
            if (!destination.effectiveIncludeCoordinateImage) return null
            if (!mapConfig.isConfiguredAndEnabled || !config.prominentDisclosureAccepted) return null
            return mapMutex.withLock {
                if (!cachedMapResolved) {
                    cachedMapResolved = true
                    cachedMapCard = when (
                        val outcome = mapSnapshotRenderer.renderMapSnapshot(effectiveSample, mapConfig, config)
                    ) {
                        is MapSnapshotOutcome.Ready -> outcome.card
                        else -> null
                    }
                }
                cachedMapCard
            }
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
                        val mapForDest = resolveMapCardIfNeeded(destination)
                        val delivered = sendWithExponentialBackoff(
                            destination = destination,
                            sample = effectiveSample,
                            mode = mode,
                            eventId = eventId,
                            imageCard = imageForDest,
                            mapCard = mapForDest,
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
        val mapConfig = mapSnapshotRepository.getSnapshotConfig()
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
        val mapForDest = if (destination.effectiveIncludeCoordinateImage &&
            mapConfig.isConfiguredAndEnabled &&
            config.prominentDisclosureAccepted
        ) {
            when (val outcome = mapSnapshotRenderer.renderMapSnapshot(sample, mapConfig, config)) {
                is MapSnapshotOutcome.Ready -> outcome.card
                else -> null
            }
        } else {
            null
        }
        val result = dispatchSingleAttempt(
            destination = destination,
            sample = sample,
            mode = TriggerMode.ONE_TIME,
            formattedMessage = "[TEST] $formatted",
            imageCard = imageForDest,
            mapCard = mapForDest,
        )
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
        mapCard: CoordinateImageCard?,
        maxAttempts: Int = 3,
    ): DeliveryRecord {
        val formatted = TemplateFormatter.formatMessage(destination.messageTemplate, sample, mode)
        var lastResult = HttpDispatchResult(false, null, "Not attempted", retryable = false)

        for (attempt in 1..maxAttempts) {
            if (attempt > 1) {
                retryDelayStrategy.delayBeforeAttempt(attempt - 1)
            }
            lastResult = dispatchSingleAttempt(destination, sample, mode, formatted, imageCard, mapCard)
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
        mapCard: CoordinateImageCard?,
    ): HttpDispatchResult = when (val cfg = destination.config) {
        is DestinationConfig.Telegram -> httpClients.sendTelegram(cfg, sample, formattedMessage, imageCard, mapCard)
        is DestinationConfig.Discord -> httpClients.sendDiscord(cfg, sample, mode, formattedMessage, imageCard, mapCard)
        is DestinationConfig.Slack -> httpClients.sendSlack(
            config = cfg,
            sample = sample,
            formattedMessage = formattedMessage,
            useRichBlockLayout = destination.effectiveIncludeCoordinateImage,
            mapCard = if (destination.effectiveIncludeCoordinateImage) mapCard else null,
        )
        is DestinationConfig.GenericWebhook -> httpClients.sendGenericWebhook(cfg, sample, mode, formattedMessage, imageCard, mapCard)
        is DestinationConfig.EmailSmtp -> emailSmtpSender.send(cfg, sample, formattedMessage, imageCard, mapCard)
        is DestinationConfig.Mqtt -> mqttPublisher.publish(cfg, sample, mode, formattedMessage, imageCard, mapCard)
    }
}

class ExponentialBackoffDelayStrategy : RetryDelayStrategy {
    override suspend fun delayBeforeAttempt(attemptIndex: Int) {
        delay(backoffDelayMillis(attemptIndex))
    }

    companion object {
        fun backoffDelayMillis(attemptIndex: Int): Long {
            val shift = (2 * (attemptIndex - 1)).coerceIn(0, 4)
            return (1_000L shl shift).coerceAtMost(16_000L)
        }
    }
}

private object DisabledMapSnapshotRepository : MapSnapshotRepository {
    override val config: Flow<MapSnapshotConfig> = flowOf(MapSnapshotConfig())
    override suspend fun getSnapshotConfig(): MapSnapshotConfig = MapSnapshotConfig()
    override suspend fun saveConfig(config: MapSnapshotConfig) {}
    override suspend fun clearConfig() {}
}

private object DisabledMapSnapshotRenderer : MapSnapshotRenderer {
    override suspend fun renderMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ): MapSnapshotOutcome = MapSnapshotOutcome.Disabled()

    override fun clearCache() {}
}
