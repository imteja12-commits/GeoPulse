package dev.geopulse.app.data.network

import androidx.compose.ui.graphics.toArgb
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.MapSnapshotProvider
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.ui.theme.CyanPulse400
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class AndroidMapSnapshotRenderer(
    private val okHttpClient: OkHttpClient,
    private val diagnosticsRepository: DiagnosticsRepository,
    private val retryDelayStrategy: RetryDelayStrategy,
    private val googleStaticBaseUrl: String,
    private val mapboxStaticBaseUrl: String,
) : MapSnapshotRenderer {

    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        diagnosticsRepository: DiagnosticsRepository,
        retryDelayStrategy: RetryDelayStrategy,
    ) : this(
        okHttpClient = okHttpClient,
        diagnosticsRepository = diagnosticsRepository,
        retryDelayStrategy = retryDelayStrategy,
        googleStaticBaseUrl = DEFAULT_GOOGLE_STATIC_BASE_URL,
        mapboxStaticBaseUrl = DEFAULT_MAPBOX_STATIC_BASE_URL,
    )

    private val cacheLock = Any()
    private val memoryCache = object : LinkedHashMap<String, CoordinateImageCard>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CoordinateImageCard>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    override suspend fun renderMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ): MapSnapshotOutcome {
        if (!mapConfig.isConfiguredAndEnabled) {
            return MapSnapshotOutcome.Disabled(MapSnapshotConfig.DISABLED_HINT)
        }
        if (!trackingConfig.prominentDisclosureAccepted) {
            return MapSnapshotOutcome.Disabled(
                "Map image disabled — accept location disclosure in Privacy settings to enable outbound map snapshots.",
            )
        }

        val cacheKey = buildCacheKey(sample, mapConfig)
        synchronized(cacheLock) {
            memoryCache[cacheKey]?.let { cached ->
                return MapSnapshotOutcome.Ready(cached)
            }
        }

        val requestUrl = buildRequestUrl(sample, mapConfig)
            ?: return MapSnapshotOutcome.Disabled(MapSnapshotConfig.DISABLED_HINT)

        var lastError = "Map snapshot unavailable"
        for (attempt in 1..MAX_ATTEMPTS) {
            if (attempt > 1) {
                retryDelayStrategy.delayBeforeAttempt(attempt - 1)
            }
            val result = executeDownload(requestUrl)
            when (result) {
                is DownloadResult.Success -> {
                    val card = CoordinateImageCard(
                        pngBytes = result.bytes,
                        width = CoordinateImageCard.WIDTH,
                        height = CoordinateImageCard.HEIGHT,
                        fileName = CoordinateImageCard.MAP_FILENAME,
                    )
                    synchronized(cacheLock) {
                        memoryCache[cacheKey] = card
                    }
                    return MapSnapshotOutcome.Ready(card)
                }
                is DownloadResult.Failure -> {
                    lastError = result.message
                    if (!result.retryable || attempt == MAX_ATTEMPTS) {
                        diagnosticsRepository.log(
                            level = DiagnosticLevel.WARN,
                            source = "MapSnapshot",
                            message = "${mapConfig.provider.displayName} failed (attempt $attempt/$MAX_ATTEMPTS): $lastError",
                        )
                        return MapSnapshotOutcome.Failed(lastError)
                    }
                    diagnosticsRepository.log(
                        level = DiagnosticLevel.WARN,
                        source = "MapSnapshot",
                        message = "${mapConfig.provider.displayName} transient error (attempt $attempt/$MAX_ATTEMPTS): $lastError",
                    )
                }
            }
        }
        return MapSnapshotOutcome.Failed(lastError)
    }

    override fun clearCache() {
        synchronized(cacheLock) {
            memoryCache.clear()
        }
    }

    internal fun buildRequestUrl(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
    ): String? {
        if (!mapConfig.isConfiguredAndEnabled) return null
        val lat = String.format(Locale.US, "%.6f", sample.latitude)
        val lon = String.format(Locale.US, "%.6f", sample.longitude)
        val zoom = mapConfig.clampedZoom
        val apiKey = mapConfig.apiKey.trim()

        // Pull Electric Cyan hex directly from theme token CyanPulse400 rather than guessing
        val cyanRgbInt = CyanPulse400.toArgb() and 0xFFFFFF
        val cyanUpper = String.format(Locale.US, "%06X", cyanRgbInt)
        val cyanLower = String.format(Locale.US, "%06x", cyanRgbInt)

        val halfWidth = CoordinateImageCard.WIDTH / 2
        val halfHeight = CoordinateImageCard.HEIGHT / 2

        return when (mapConfig.provider) {
            MapSnapshotProvider.GOOGLE_STATIC_MAPS -> {
                googleStaticBaseUrl.toHttpUrl().newBuilder()
                    .addQueryParameter("center", "$lat,$lon")
                    .addQueryParameter("zoom", zoom.toString())
                    .addQueryParameter("size", "${halfWidth}x${halfHeight}")
                    .addQueryParameter("scale", "2")
                    .addQueryParameter("maptype", mapConfig.style.googleMapType)
                    .addQueryParameter("markers", "color:0x$cyanUpper|$lat,$lon")
                    .addQueryParameter("key", apiKey)
                    .build()
                    .toString()
            }
            MapSnapshotProvider.MAPBOX_STATIC -> {
                val styleId = mapConfig.style.mapboxStyleId
                mapboxStaticBaseUrl.toHttpUrl().newBuilder()
                    .addPathSegments("styles/v1/mapbox/$styleId/static")
                    .addPathSegment("pin-l+$cyanLower($lon,$lat)")
                    .addPathSegment("$lon,$lat,$zoom,0")
                    .addPathSegment("${halfWidth}x${halfHeight}@2x")
                    .addQueryParameter("access_token", apiKey)
                    .build()
                    .toString()
            }
            MapSnapshotProvider.NONE -> null
        }
    }

    private suspend fun executeDownload(url: String): DownloadResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                val code = response.code
                if (!response.isSuccessful) {
                    val retryable = code == 429 || code >= 500
                    return@withContext DownloadResult.Failure(
                        message = SecretRedactor.redact("HTTP $code: ${response.message.ifBlank { "Map request rejected" }}"),
                        retryable = retryable,
                    )
                }
                val bytes = response.body?.bytes()
                if (bytes == null || bytes.size < 8) {
                    return@withContext DownloadResult.Failure(
                        message = "Static map provider returned an empty response.",
                        retryable = false,
                    )
                }
                DownloadResult.Success(bytes)
            }
        } catch (e: Exception) {
            DownloadResult.Failure(
                message = SecretRedactor.redact(e.message ?: e.javaClass.simpleName),
                retryable = true,
            )
        }
    }

    private fun buildCacheKey(sample: LocationSample, config: MapSnapshotConfig): String {
        val lat = String.format(Locale.US, "%.6f", sample.latitude)
        val lon = String.format(Locale.US, "%.6f", sample.longitude)
        return "${config.provider.name}|${config.style.name}|${config.clampedZoom}|$lat,$lon|${config.apiKey.hashCode()}"
    }

    private sealed interface DownloadResult {
        data class Success(val bytes: ByteArray) : DownloadResult
        data class Failure(val message: String, val retryable: Boolean) : DownloadResult
    }

    companion object {
        const val DEFAULT_GOOGLE_STATIC_BASE_URL = "https://maps.googleapis.com/maps/api/staticmap"
        const val DEFAULT_MAPBOX_STATIC_BASE_URL = "https://api.mapbox.com"
        private const val MAX_CACHE_ENTRIES = 16
        private const val MAX_ATTEMPTS = 4
    }
}
