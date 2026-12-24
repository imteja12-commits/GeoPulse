package dev.geopulse.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.geopulse.app.MainActivity
import dev.geopulse.app.R
import dev.geopulse.app.domain.model.LocationSample
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackingNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    fun ensureChannel() {
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_tracking_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_tracking_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun buildTrackingNotification(
        paused: Boolean,
        lastSample: LocationSample?,
        intervalMinutes: Int,
        deliverySummary: String? = null,
    ): Notification {
        ensureChannel()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQ_CONTENT,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleActionIntent = Intent(context, LocationTrackingService::class.java).apply {
            action = if (paused) LocationTrackingService.ACTION_RESUME else LocationTrackingService.ACTION_PAUSE
        }
        val togglePendingIntent = PendingIntent.getService(
            context,
            REQ_PAUSE_RESUME,
            toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(context, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            REQ_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (paused) {
            "GeoPulse: Tracking Paused"
        } else {
            "GeoPulse: Tracking Active"
        }

        val body = when {
            paused -> "Location updates paused. Tap Resume to continue."
            lastSample != null -> {
                val coords = "${"%.5f".format(Locale.US, lastSample.latitude)}, ${"%.5f".format(Locale.US, lastSample.longitude)}"
                val suffix = deliverySummary?.let { " • $it" } ?: " • Every ${intervalMinutes}m"
                "Last fix: $coords (±${"%.0f".format(Locale.US, lastSample.accuracyMeters)}m)$suffix"
            }
            else -> "Acquiring GPS fix via Fused Location (every ${intervalMinutes}m)..."
        }

        val toggleIcon = if (paused) R.drawable.ic_action_play else R.drawable.ic_action_pause
        val toggleLabel = context.getString(
            if (paused) R.string.notification_action_resume else R.string.notification_action_pause,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_geopulse_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent)
            .addAction(toggleIcon, toggleLabel, togglePendingIntent)
            .addAction(
                R.drawable.ic_action_stop,
                context.getString(R.string.notification_action_stop),
                stopPendingIntent,
            )
            .build()
    }

    fun updateNotification(
        paused: Boolean,
        lastSample: LocationSample?,
        intervalMinutes: Int,
        deliverySummary: String? = null,
    ) {
        notificationManager.notify(
            NOTIFICATION_ID,
            buildTrackingNotification(paused, lastSample, intervalMinutes, deliverySummary),
        )
    }

    companion object {
        const val CHANNEL_ID = "geopulse_location_tracking"
        const val NOTIFICATION_ID = 4101
        private const val REQ_CONTENT = 100
        private const val REQ_PAUSE_RESUME = 101
        private const val REQ_STOP = 102
    }
}
