package dev.geopulse.app.ui.screens.integrations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoOutlinedTextField
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoSwitchRow
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DestinationEditorSheet(
    initialDestination: Destination,
    onDismiss: () -> Unit,
    onSave: (Destination) -> Unit,
    onTest: suspend (Destination) -> Pair<Boolean, String>,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var name by remember(initialDestination.id) { mutableStateOf(initialDestination.name) }
    var enabled by remember(initialDestination.id) { mutableStateOf(initialDestination.enabled) }
    var includeCoordinateImage by remember(initialDestination.id) {
        mutableStateOf(initialDestination.effectiveIncludeCoordinateImage)
    }
    var template by remember(initialDestination.id) { mutableStateOf(initialDestination.messageTemplate) }
    var minDistText by remember(initialDestination.id) {
        mutableStateOf(if (initialDestination.minDistanceMeters > 0f) initialDestination.minDistanceMeters.toInt().toString() else "0")
    }
    var minSpeedText by remember(initialDestination.id) {
        mutableStateOf(if (initialDestination.minSpeedKmh > 0f) initialDestination.minSpeedKmh.toInt().toString() else "0")
    }

    var config by remember(initialDestination.id) { mutableStateOf(initialDestination.config) }
    var showValidation by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val validationErrors = remember(name, config) {
        buildList {
            if (name.isBlank()) add("Destination label is required.")
            addAll(config.validate())
        }
    }

    fun buildDraft(): Destination = initialDestination.copy(
        name = name.trim().ifBlank { initialDestination.type.displayName },
        enabled = enabled,
        includeCoordinateImage = includeCoordinateImage,
        messageTemplate = template.ifBlank { Destination.DEFAULT_TEMPLATE },
        minDistanceMeters = minDistText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
        minSpeedKmh = minSpeedText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
        config = config,
    )

    val previewSample = remember {
        LocationSample(
            latitude = 37.422094,
            longitude = -122.083922,
            accuracyMeters = 6.5f,
            altitudeMeters = 14.2,
            speedMetersPerSecond = 3.2f,
            bearingDegrees = 45f,
            timestampMillis = System.currentTimeMillis(),
            batteryPercent = null,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GeoSpacing.screenHorizontal, vertical = GeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(GeoSpacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DestinationIconBadge(type = initialDestination.type)
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = initialDestination.type.displayName,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = initialDestination.type.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            GeoOutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = "Display Name",
                placeholder = initialDestination.type.displayName,
                errorText = if (showValidation && name.isBlank()) "Enter a label for this integration." else null,
                leadingIconRes = GeoIcons.Edit,
            )

            GeoSwitchRow(
                title = "Enable Destination",
                subtitle = "Forward new location fixes to this endpoint",
                checked = enabled,
                onCheckedChange = { enabled = it },
            )

            val imageToggleSubtitle = when (initialDestination.type) {
                dev.geopulse.app.domain.model.DestinationType.DISCORD ->
                    "Attaches a 1200×630 PNG radar card directly inside the Discord embed"
                dev.geopulse.app.domain.model.DestinationType.TELEGRAM ->
                    "Sends a 1200×630 PNG coordinate card photo with an interactive Maps button"
                dev.geopulse.app.domain.model.DestinationType.SLACK ->
                    "Formats coordinate fields and Maps CTA as a rich Slack Block Kit card"
                dev.geopulse.app.domain.model.DestinationType.EMAIL ->
                    "Embeds and attaches the 1200×630 PNG coordinate card in the email"
                dev.geopulse.app.domain.model.DestinationType.WEBHOOK ->
                    "Includes base64 PNG coordinate card fields in the webhook JSON payload"
                dev.geopulse.app.domain.model.DestinationType.MQTT ->
                    "Includes base64 PNG coordinate card metadata in the MQTT JSON payload"
            }
            GeoSwitchRow(
                title = when (initialDestination.type) {
                    dev.geopulse.app.domain.model.DestinationType.SLACK -> "Rich Block Kit Card Layout"
                    else -> "Include Coordinate Card Image"
                },
                subtitle = imageToggleSubtitle,
                checked = includeCoordinateImage,
                onCheckedChange = { includeCoordinateImage = it },
                iconRes = GeoIcons.Image,
            )

            // Type-specific fields
            when (val cfg = config) {
                is DestinationConfig.Telegram -> {
                    GeoOutlinedTextField(
                        value = cfg.botToken,
                        onValueChange = { config = cfg.copy(botToken = it) },
                        label = "Bot Token",
                        placeholder = "123456789:AAH...",
                        helperText = "Create via @BotFather. Encrypted locally via Android Keystore.",
                        errorText = if (showValidation && (!cfg.botToken.contains(":") || cfg.botToken.isBlank())) {
                            "Invalid Telegram Bot token format."
                        } else {
                            null
                        },
                        isSecret = true,
                        leadingIconRes = GeoIcons.Security,
                    )
                    GeoOutlinedTextField(
                        value = cfg.chatId,
                        onValueChange = { config = cfg.copy(chatId = it) },
                        label = "Chat ID",
                        placeholder = "-1001234567890 or 987654321",
                        errorText = if (showValidation && cfg.chatId.isBlank()) "Chat ID is required." else null,
                        leadingIconRes = GeoIcons.Send,
                        keyboardType = KeyboardType.Text,
                    )
                    GeoSwitchRow(
                        title = "Send Native Telegram Location Pin",
                        subtitle = "Sends an interactive map pin alongside the formatted text message",
                        checked = cfg.sendNativeLocationPin,
                        onCheckedChange = { config = cfg.copy(sendNativeLocationPin = it) },
                        iconRes = GeoIcons.Location,
                    )
                }

                is DestinationConfig.Discord -> {
                    GeoOutlinedTextField(
                        value = cfg.webhookUrl,
                        onValueChange = { config = cfg.copy(webhookUrl = it) },
                        label = "Discord Webhook URL",
                        placeholder = "https://discord.com/api/webhooks/...",
                        errorText = if (showValidation && !cfg.webhookUrl.startsWith("https://")) {
                            "Enter a valid HTTPS Discord webhook URL."
                        } else {
                            null
                        },
                        isSecret = true,
                        leadingIconRes = GeoIcons.Security,
                        keyboardType = KeyboardType.Uri,
                    )
                    GeoOutlinedTextField(
                        value = cfg.username,
                        onValueChange = { config = cfg.copy(username = it) },
                        label = "Webhook Display Name",
                        placeholder = "GeoPulse",
                    )
                    GeoOutlinedTextField(
                        value = cfg.embedTitle,
                        onValueChange = { config = cfg.copy(embedTitle = it) },
                        label = "Embed Card Title",
                        placeholder = "GeoPulse Location Update",
                    )
                }

                is DestinationConfig.Slack -> {
                    GeoOutlinedTextField(
                        value = cfg.webhookUrl,
                        onValueChange = { config = cfg.copy(webhookUrl = it) },
                        label = "Slack Incoming Webhook URL",
                        placeholder = "https://hooks.slack.com/services/...",
                        errorText = if (showValidation && !cfg.webhookUrl.startsWith("https://")) {
                            "Enter a valid HTTPS Slack webhook URL."
                        } else {
                            null
                        },
                        isSecret = true,
                        leadingIconRes = GeoIcons.Security,
                        keyboardType = KeyboardType.Uri,
                    )
                    GeoOutlinedTextField(
                        value = cfg.channelLabel,
                        onValueChange = { config = cfg.copy(channelLabel = it) },
                        label = "Bot Username Override (optional)",
                        placeholder = "GeoPulse",
                    )
                }

                is DestinationConfig.GenericWebhook -> {
                    GeoOutlinedTextField(
                        value = cfg.url,
                        onValueChange = { config = cfg.copy(url = it) },
                        label = "HTTPS Endpoint URL",
                        placeholder = "https://example.com/api/location",
                        errorText = if (showValidation && !cfg.url.startsWith("https://")) {
                            "Endpoint must start with https://."
                        } else {
                            null
                        },
                        leadingIconRes = GeoIcons.Globe,
                        keyboardType = KeyboardType.Uri,
                    )
                    GeoOutlinedTextField(
                        value = cfg.bearerToken,
                        onValueChange = { config = cfg.copy(bearerToken = it) },
                        label = "Bearer Token (optional)",
                        placeholder = "Authorization token",
                        isSecret = true,
                        leadingIconRes = GeoIcons.Security,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                    ) {
                        GeoOutlinedTextField(
                            value = cfg.customHeaderName,
                            onValueChange = { config = cfg.copy(customHeaderName = it) },
                            label = "Header Name",
                            placeholder = "X-API-Key",
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedTextField(
                            value = cfg.customHeaderValue,
                            onValueChange = { config = cfg.copy(customHeaderValue = it) },
                            label = "Header Value",
                            isSecret = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is DestinationConfig.EmailSmtp -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                    ) {
                        GeoOutlinedTextField(
                            value = cfg.smtpHost,
                            onValueChange = { config = cfg.copy(smtpHost = it) },
                            label = "SMTP Host",
                            placeholder = "smtp.gmail.com",
                            errorText = if (showValidation && cfg.smtpHost.isBlank()) "Required" else null,
                            modifier = Modifier.weight(2f),
                        )
                        GeoOutlinedTextField(
                            value = cfg.smtpPort.toString(),
                            onValueChange = {
                                val p = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 587
                                config = cfg.copy(smtpPort = p)
                            },
                            label = "Port",
                            placeholder = "587",
                            keyboardType = KeyboardType.Number,
                            allowClear = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    GeoOutlinedTextField(
                        value = cfg.username,
                        onValueChange = { config = cfg.copy(username = it) },
                        label = "SMTP Username",
                        placeholder = "alerts@example.com",
                        keyboardType = KeyboardType.Email,
                    )
                    GeoOutlinedTextField(
                        value = cfg.password,
                        onValueChange = { config = cfg.copy(password = it) },
                        label = "SMTP App Password",
                        isSecret = true,
                        leadingIconRes = GeoIcons.Security,
                    )
                    GeoOutlinedTextField(
                        value = cfg.fromAddress,
                        onValueChange = { config = cfg.copy(fromAddress = it) },
                        label = "From Address",
                        placeholder = "alerts@example.com",
                        keyboardType = KeyboardType.Email,
                    )
                    GeoOutlinedTextField(
                        value = cfg.toAddress,
                        onValueChange = { config = cfg.copy(toAddress = it) },
                        label = "Recipient Email Address",
                        placeholder = "you@example.com",
                        errorText = if (showValidation && !cfg.toAddress.contains("@")) "Valid email required" else null,
                        keyboardType = KeyboardType.Email,
                    )
                    GeoSwitchRow(
                        title = "Require STARTTLS",
                        subtitle = "Enforce TLS encryption with strict certificate verification",
                        checked = cfg.useStartTls,
                        onCheckedChange = { config = cfg.copy(useStartTls = it) },
                    )
                }

                is DestinationConfig.Mqtt -> {
                    GeoOutlinedTextField(
                        value = cfg.brokerUrl,
                        onValueChange = { config = cfg.copy(brokerUrl = it) },
                        label = "Broker URL",
                        placeholder = "ssl://broker.hivemq.com:8883",
                        errorText = if (showValidation && !cfg.brokerUrl.startsWith("ssl://") && !cfg.brokerUrl.startsWith("tcp://")) {
                            "Start with ssl:// or tcp://."
                        } else {
                            null
                        },
                        leadingIconRes = GeoIcons.Mqtt,
                    )
                    GeoOutlinedTextField(
                        value = cfg.topic,
                        onValueChange = { config = cfg.copy(topic = it) },
                        label = "MQTT Topic",
                        placeholder = "geopulse/device/location",
                        errorText = if (showValidation && cfg.topic.isBlank()) "Topic required" else null,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                    ) {
                        GeoOutlinedTextField(
                            value = cfg.username,
                            onValueChange = { config = cfg.copy(username = it) },
                            label = "Username (opt)",
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedTextField(
                            value = cfg.password,
                            onValueChange = { config = cfg.copy(password = it) },
                            label = "Password (opt)",
                            isSecret = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    GeoSwitchRow(
                        title = "Retain Last Message",
                        subtitle = "Broker keeps last published fix for new subscribers",
                        checked = cfg.retained,
                        onCheckedChange = { config = cfg.copy(retained = it) },
                    )
                }
            }

            // Per-destination filters
            Text(
                text = "Event Filters (Periodic Mode)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            ) {
                GeoOutlinedTextField(
                    value = minDistText,
                    onValueChange = { minDistText = it.filter { ch -> ch.isDigit() } },
                    label = "Min distance (m)",
                    keyboardType = KeyboardType.Number,
                    allowClear = false,
                    modifier = Modifier.weight(1f),
                )
                GeoOutlinedTextField(
                    value = minSpeedText,
                    onValueChange = { minSpeedText = it.filter { ch -> ch.isDigit() } },
                    label = "Min speed (km/h)",
                    keyboardType = KeyboardType.Number,
                    allowClear = false,
                    modifier = Modifier.weight(1f),
                )
            }

            // Message Template + variable chips + live preview
            Text(
                text = "Notification Message Template",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("{{lat}}", "{{lon}}", "{{accuracy}}", "{{speed}}", "{{altitude}}", "{{battery}}", "{{time}}", "{{maps_url}}").forEach { token ->
                    AssistChip(
                        onClick = { template = "$template $token".trim() },
                        label = { Text(text = token, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            GeoOutlinedTextField(
                value = template,
                onValueChange = { template = it },
                label = "Template",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                allowCopy = true,
            )
            GeoCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    text = "Rendered Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = TemplateFormatter.formatMessage(template, previewSample, TriggerMode.PERIODIC),
                    style = GeoPulseTheme.telemetryTypography.codeSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            testResult?.let { (ok, msg) ->
                GeoStatusBadge(
                    label = msg,
                    tone = if (ok) StatusTone.SUCCESS else StatusTone.ERROR,
                    iconRes = if (ok) GeoIcons.Success else GeoIcons.Error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            ) {
                GeoOutlinedButton(
                    text = "Test",
                    onClick = {
                        showValidation = true
                        if (validationErrors.isEmpty() && !isTesting) {
                            scope.launch {
                                isTesting = true
                                testResult = onTest(buildDraft())
                                isTesting = false
                            }
                        }
                    },
                    iconRes = GeoIcons.Send,
                    loading = isTesting,
                    modifier = Modifier.weight(1f),
                )
                GeoPrimaryButton(
                    text = "Save",
                    onClick = {
                        showValidation = true
                        if (validationErrors.isEmpty()) {
                            onSave(buildDraft())
                        }
                    },
                    iconRes = GeoIcons.Check,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(GeoSpacing.lg))
        }
    }
}
