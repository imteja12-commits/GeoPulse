package dev.geopulse.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun GeoOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    helperText: String? = null,
    errorText: String? = null,
    @DrawableRes leadingIconRes: Int? = null,
    isSecret: Boolean = false,
    allowCopy: Boolean = false,
    allowClear: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    onCopied: (() -> Unit)? = null,
) {
    var secretVisible by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val isError = !errorText.isNullOrBlank()

    val hasTrailingActions = isSecret || (allowCopy && value.isNotBlank()) || (allowClear && value.isNotBlank() && enabled)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        shape = RoundedCornerShape(dev.geopulse.app.ui.theme.GeoRadius.control),
        label = { Text(text = label) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) }
        } else {
            null
        },
        supportingText = when {
            !errorText.isNullOrBlank() -> {
                { Text(text = errorText, color = MaterialTheme.colorScheme.error) }
            }
            !helperText.isNullOrBlank() -> {
                { Text(text = helperText, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            else -> null
        },
        leadingIcon = leadingIconRes?.let { res ->
            {
                GeoVectorIcon(
                    resId = res,
                    contentDescription = null,
                    size = 18.dp,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        trailingIcon = if (hasTrailingActions) {
            {
                Row {
                    if (isSecret) {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            GeoVectorIcon(
                                resId = if (secretVisible) GeoIcons.VisibilityOff else GeoIcons.Visibility,
                                contentDescription = if (secretVisible) "Hide secret" else "Show secret",
                                size = 18.dp,
                            )
                        }
                    }
                    if (allowCopy && value.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText(label, value))
                                onCopied?.invoke()
                            },
                        ) {
                            GeoVectorIcon(
                                resId = GeoIcons.Copy,
                                contentDescription = "Copy $label",
                                size = 18.dp,
                            )
                        }
                    }
                    if (allowClear && value.isNotBlank() && enabled) {
                        IconButton(onClick = { onValueChange("") }) {
                            GeoVectorIcon(
                                resId = GeoIcons.Close,
                                contentDescription = "Clear $label",
                                size = 18.dp,
                            )
                        }
                    }
                }
            }
        } else {
            null
        },
        visualTransformation = if (isSecret && !secretVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            errorBorderColor = MaterialTheme.colorScheme.error,
        ),
    )
}

@Composable
fun GeoSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    clearContentDescription: String = "Clear search",
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(dev.geopulse.app.ui.theme.GeoRadius.control),
        label = label?.let { { Text(it) } },
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = {
            GeoVectorIcon(
                resId = GeoIcons.Search,
                contentDescription = null,
                size = 18.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    GeoVectorIcon(
                        resId = GeoIcons.Close,
                        contentDescription = clearContentDescription,
                        size = 18.dp,
                    )
                }
            }
        } else {
            null
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}
