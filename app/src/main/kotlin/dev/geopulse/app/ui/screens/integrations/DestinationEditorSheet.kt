package dev.geopulse.app.ui.screens.integrations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.geopulse.app.domain.location.TemplateFormatter
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DestinationConfig
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.ui.components.DestinationIconBadge
import dev.geopulse.app.ui.components.GeoCard
import dev.geopulse.app.ui.components.GeoErrorBanner
import dev.geopulse.app.ui.components.GeoIcons
import dev.geopulse.app.ui.components.GeoOutlinedButton
import dev.geopulse.app.ui.components.GeoOutlinedTextField
import dev.geopulse.app.ui.components.GeoPrimaryButton
import dev.geopulse.app.ui.components.GeoSectionHeader
import dev.geopulse.app.ui.components.GeoStatusBadge
import dev.geopulse.app.ui.components.GeoSwitchRow
import dev.geopulse.app.ui.components.GeoVectorIcon
import dev.geopulse.app.ui.components.StatusTone
import dev.geopulse.app.ui.theme.GeoPulseTheme
import dev.geopulse.app.ui.theme.GeoRadius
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
    val semantic = GeoPulseTheme.semanticColors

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
    var showFiltersSection by rememberSaveable(initialDestination.id) { mutableStateOf(false) }
    var showTemplateSection by rememberSaveable(initialDestination.id) { mutableStateOf(false) }

    val validationErrors = remember(name, config) {
        buildList {
            if (name.isBlank()) add("Destination display name is required.")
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = initialDestination.type.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = initialDestination.type.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            initialDestination.lastTestedAtMillis?.let { testedAt ->
                val wasOk = initialDestination.lastTestSuccess == true
                GeoStatusBadge(
                    label = if (wasOk) {
                        "Last test passed • ${TemplateFormatter.formatTimestamp(testedAt)}"
                    } else {
                        "Last test failed • ${TemplateFormatter.formatTimestamp(testedAt)}"
                    },
                    tone = if (wasOk) StatusTone.SUCCESS else StatusTone.ERROR,
                    iconRes = if (wasOk) GeoIcons.Success else GeoIcons.Error,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            GeoSectionHeader(
                title = "Connection & Credentials",
                subtitle = "Secrets are stored encrypted via Android Keystore",
            )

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
                subtitle = "Forward new location fixes to this channel",
                checked = enabled,
                onCheckedChange = { enabled = it },
            )

            when (val cfg = config) {
                is DestinationConfig.Telegram -> {
                    GeoOutlinedTextField(
                        value = cfg.botToken,
                        onValueChange = { config = cfg.copy(botToken = it) },
                        label = "Bot Token",
                        placeholder = "123456789:AAH...",
                        helperText = "Create via @BotFather. Encrypted locally via Android Keystore.",
                        errorText = if (showValidation && (cfg.botToken.isBlank() || !cfg.botToken.contains(":"))) {
                            "Enter a valid Telegram Bot token (e.g. 123456:ABC...)."
                        } else {
                            null
                        },
                        isSecret = true,
                        allowCopy = false,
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
                        errorText = if (showValidation &&
                            (!cfg.webhookUrl.startsWith("https://") ||
                                (!cfg.webhookUrl.contains("discord.com/api/webhooks/") &&
                                    !cfg.webhookUrl.contains("discordapp.com/api/webhooks/")))
                        ) {
                            "Enter a valid HTTPS Discord webhook URL."
                        } else {
                            null
                        },
                        isSecret = true,
                        allowCopy = false,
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
                        errorText = if (showValidation &&
                            (!cfg.webhookUrl.startsWith("https://") || !cfg.webhookUrl.contains("hooks.slack.com/"))
                        ) {
                            "Enter a valid HTTPS Slack Incoming Webhook URL."
                        } else {
                            null
                        },
                        isSecret = true,
                        allowCopy = false,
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
                            "Endpoint URL must start with https://."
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
                        allowCopy = false,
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
                            errorText = if (showValidation && cfg.customHeaderValue.isNotBlank() && cfg.customHeaderName.isBlank()) {
                                "Header name required"
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f),
                        )
                        GeoOutlinedTextField(
                            value = cfg.customHeaderValue,
                            onValueChange = { config = cfg.copy(customHeaderValue = it) },
                            label = "Header Value",
                            isSecret = true,
                            allowCopy = false,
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
                            errorText = if (showValidation && cfg.smtpPort !in 1..65535) "1-65535" else null,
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
                        allowCopy = false,
                        leadingIconRes = GeoIcons.Security,
                    )
                    GeoOutlinedTextField(
                        value = cfg.fromAddress,
                        onValueChange = { config = cfg.copy(fromAddress = it) },
                        label = "From Address",
                        placeholder = "alerts@example.com",
                        errorText = if (showValidation && cfg.fromAddress.isNotBlank() && !cfg.fromAddress.contains("@")) {
                            "Invalid email format"
                        } else {
                            null
                        },
                        keyboardType = KeyboardType.Email,
                    )
                    GeoOutlinedTextField(
                        value = cfg.toAddress,
                        onValueChange = { config = cfg.copy(toAddress = it) },
                        label = "Recipient Email Address",
                        placeholder = "you@example.com",
                        errorText = if (showValidation && (cfg.toAddress.isBlank() || !cfg.toAddress.contains("@"))) {
                            "Valid recipient email required"
                        } else {
                            null
                        },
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
                            "Start with ssl:// (recommended) or tcp://."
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
                            allowCopy = false,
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

            // Collapsible Filters & Media Section
            GeoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentPadding = PaddingValues(GeoSpacing.cardPadding),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(GeoRadius.tile))
                        .clickable { showFiltersSection = !showFiltersSection }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delivery Card & Filters",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Card image: ${if (includeCoordinateImage) "On" else "Off"} • Move > ${minDistText.ifBlank { "0" }}m • Speed > ${minSpeedText.ifBlank { "0" }} km/h",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GeoStatusBadge(
                        label = if (showFiltersSection) "Hide" else "Configure",
                        tone = StatusTone.INFO,
                    )
                }

                val reducedMotion = GeoPulseTheme.reducedMotion
                AnimatedVisibility(
                    visible = showFiltersSection,
                    enter = if (reducedMotion) EnterTransition.None else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm)) {
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
                        val imageToggleSubtitle = when (initialDestination.type) {
                            DestinationType.DISCORD ->
                                "Attaches a 1200×630 PNG radar card directly inside the Discord embed"
                            DestinationType.TELEGRAM ->
                                "Sends a 1200×630 PNG coordinate card photo with an interactive Maps button"
                            DestinationType.SLACK ->
                                "Formats coordinate fields and Maps CTA as a rich Slack Block Kit card"
                            DestinationType.EMAIL ->
                                "Embeds and attaches the 1200×630 PNG coordinate card in the email"
                            DestinationType.WEBHOOK ->
                                "Includes base64 PNG coordinate card fields in the webhook JSON payload"
                            DestinationType.MQTT ->
                                "Includes base64 PNG coordinate card metadata in the MQTT JSON payload"
                        }
                        GeoSwitchRow(
                            title = if (initialDestination.type == DestinationType.SLACK) {
                                "Rich Block Kit Card Layout"
                            } else {
                                "Include Coordinate Card Image"
                            },
                            subtitle = imageToggleSubtitle,
                            checked = includeCoordinateImage,
                            onCheckedChange = { includeCoordinateImage = it },
                            iconRes = GeoIcons.Image,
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
                    }
                }
            }

            // Collapsible Message Template & Live Preview Section
            GeoCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentPadding = PaddingValues(GeoSpacing.cardPadding),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(GeoRadius.tile))
                        .clickable { showTemplateSection = !showTemplateSection }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notification Template",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (template == Destination.DEFAULT_TEMPLATE) "Standard GeoPulse format" else "Customized template tokens",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GeoStatusBadge(
                        label = if (showTemplateSection) "Hide" else "Customize",
                        tone = StatusTone.INFO,
                    )
                }

                val reducedMotionTemplate = GeoPulseTheme.reducedMotion
                AnimatedVisibility(
                    visible = showTemplateSection,
                    enter = if (reducedMotionTemplate) EnterTransition.None else expandVertically() + fadeIn(),
                    exit = if (reducedMotionTemplate) ExitTransition.None else shrinkVertically() + fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(GeoSpacing.sm)) {
                        Spacer(modifier = Modifier.height(GeoSpacing.xs))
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
                        Surface(
                            shape = RoundedCornerShape(GeoRadius.tile),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(GeoSpacing.sm)) {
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
                        }
                    }
                }
            }

            if (showValidation && validationErrors.isNotEmpty()) {
                GeoErrorBanner(
                    title = "Fix ${validationErrors.size} validation issue(s)",
                    message = validationErrors.joinToString("\n• ", prefix = "• "),
                )
            }

            testResult?.let { (ok, msg) ->
                if (ok) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(GeoRadius.control),
                        color = semantic.successContainer,
                        border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(GeoSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
                        ) {
                            GeoVectorIcon(
                                resId = GeoIcons.Success,
                                contentDescription = null,
                                size = 18.dp,
                                tint = semantic.onSuccessContainer,
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onSuccessContainer,
                            )
                        }
                    }
                } else {
                    GeoErrorBanner(
                        title = "Connection Test Failed",
                        message = msg,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GeoSpacing.xs),
            ) {
                GeoOutlinedButton(
                    text = "Test Connection",
                    onClick = {
                        showValidation = true
                        testResult = null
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
