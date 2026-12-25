package dev.geopulse.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.geopulse.app.R
import dev.geopulse.app.domain.model.DestinationType

/**
 * Centralized Lucide v1.96.0 & official brand vector icon registry.
 * Enforces consistent vector styling across all screens with zero emojis.
 */
object GeoIcons {
    // Navigation
    val Dashboard = R.drawable.ic_nav_dashboard
    val Map = R.drawable.ic_nav_map
    val History = R.drawable.ic_nav_history
    val Integrations = R.drawable.ic_nav_integrations
    val Settings = R.drawable.ic_nav_settings
    val Privacy = R.drawable.ic_nav_privacy

    // Tracking
    val Location = R.drawable.ic_loc_pin
    val NavigationArrow = R.drawable.ic_loc_navigation
    val GpsSignal = R.drawable.ic_loc_signal
    val Satellite = R.drawable.ic_loc_satellite
    val Compass = R.drawable.ic_loc_compass
    val Target = R.drawable.ic_loc_target
    val Crosshair = R.drawable.ic_loc_crosshair
    val Play = R.drawable.ic_action_play
    val Pause = R.drawable.ic_action_pause
    val Stop = R.drawable.ic_action_stop
    val Refresh = R.drawable.ic_action_refresh
    val Route = R.drawable.ic_loc_route

    // Integrations
    val BrandTelegram = R.drawable.ic_brand_telegram
    val BrandDiscord = R.drawable.ic_brand_discord
    val BrandSlack = R.drawable.ic_brand_slack
    val Webhook = R.drawable.ic_integration_webhook
    val Email = R.drawable.ic_integration_email
    val Mqtt = R.drawable.ic_integration_mqtt
    val Cloud = R.drawable.ic_integration_cloud

    // System & UI
    val Battery = R.drawable.ic_sys_battery
    val Globe = R.drawable.ic_sys_globe
    val Wifi = R.drawable.ic_sys_wifi
    val Security = R.drawable.ic_sys_lock
    val Notifications = R.drawable.ic_sys_bell
    val Error = R.drawable.ic_sys_error
    val Warning = R.drawable.ic_sys_warning
    val Success = R.drawable.ic_sys_success
    val Info = R.drawable.ic_sys_info
    val Search = R.drawable.ic_sys_search
    val Filter = R.drawable.ic_sys_filter
    val More = R.drawable.ic_sys_more
    val Delete = R.drawable.ic_sys_delete
    val Edit = R.drawable.ic_sys_edit
    val Copy = R.drawable.ic_sys_copy
    val Share = R.drawable.ic_sys_share
    val Visibility = R.drawable.ic_sys_eye
    val VisibilityOff = R.drawable.ic_sys_eye_off
    val Plus = R.drawable.ic_ui_plus
    val Clock = R.drawable.ic_ui_clock
    val ArrowLeft = R.drawable.ic_ui_arrow_left
    val ChevronRight = R.drawable.ic_ui_chevron_right
    val Check = R.drawable.ic_ui_check
    val Close = R.drawable.ic_ui_close
    val Terminal = R.drawable.ic_ui_terminal
    val Send = R.drawable.ic_ui_send
    val ExternalLink = R.drawable.ic_ui_external_link
    val Sliders = R.drawable.ic_ui_sliders
    val Activity = R.drawable.ic_ui_activity
    val Image = R.drawable.ic_ui_image
    val Download = R.drawable.ic_ui_download
}

@Composable
fun GeoVectorIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = tint,
    )
}

/**
 * Renders official brand marks (Telegram, Discord, Slack) in their official brand colors
 * on clean, high-contrast neutral badges, and Lucide vectors for protocol integrations.
 */
@Composable
fun DestinationIconBadge(
    type: DestinationType,
    modifier: Modifier = Modifier,
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    val containerColor = when (type) {
        DestinationType.TELEGRAM -> Color(0xFF26A5E4).copy(alpha = 0.14f)
        DestinationType.DISCORD -> Color(0xFF5865F2).copy(alpha = 0.14f)
        DestinationType.SLACK -> MaterialTheme.colorScheme.surfaceContainerHighest
        DestinationType.WEBHOOK -> MaterialTheme.colorScheme.primaryContainer
        DestinationType.EMAIL -> MaterialTheme.colorScheme.secondaryContainer
        DestinationType.MQTT -> MaterialTheme.colorScheme.tertiaryContainer
    }

    Box(
        modifier = modifier
            .size(containerSize)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        when (type) {
            DestinationType.TELEGRAM -> Icon(
                painter = painterResource(id = GeoIcons.BrandTelegram),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = Color.Unspecified,
            )
            DestinationType.DISCORD -> Icon(
                painter = painterResource(id = GeoIcons.BrandDiscord),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = Color.Unspecified,
            )
            DestinationType.SLACK -> Icon(
                painter = painterResource(id = GeoIcons.BrandSlack),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = Color.Unspecified,
            )
            DestinationType.WEBHOOK -> Icon(
                painter = painterResource(id = GeoIcons.Webhook),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            DestinationType.EMAIL -> Icon(
                painter = painterResource(id = GeoIcons.Email),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            DestinationType.MQTT -> Icon(
                painter = painterResource(id = GeoIcons.Mqtt),
                contentDescription = type.displayName,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}
