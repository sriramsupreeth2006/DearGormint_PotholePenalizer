package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppSettings
import com.example.model.DetectorConfig
import com.example.model.MountPreset
import com.example.ui.components.VivoOisWarningBanner
import com.example.util.ShareHelper
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSelectPreset: (MountPreset) -> Unit,
    onUpdateConfig: (DetectorConfig) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAudio: (Boolean) -> Unit,
    onSaveEmails: (String, String) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var recipientEmail by remember { mutableStateOf(settings.defaultRecipientEmail) }
    var ccEmails by remember { mutableStateOf(settings.defaultCcEmails) }

    LaunchedEffect(settings.defaultRecipientEmail, settings.defaultCcEmails) {
        recipientEmail = settings.defaultRecipientEmail
        ccEmails = settings.defaultCcEmails
    }

    val cfg = settings.detectorConfig

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Mount Presets Card
            SettingsSectionCard(title = stringResource(R.string.settings_mount_presets)) {
                val presets = listOf(
                    MountPreset.CAR,
                    MountPreset.POCKET,
                    MountPreset.HANDLEBAR,
                    MountPreset.CUSTOM,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    presets.forEachIndexed { idx, preset ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = presets.size),
                            onClick = { onSelectPreset(preset) },
                            selected = settings.mountPreset == preset,
                            icon = {},
                            modifier = Modifier.testTag("preset_${preset.name.lowercase(Locale.US)}_button"),
                        ) {
                            Text(
                                text = preset.displayName,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                Text(
                    text = when (settings.mountPreset) {
                        MountPreset.CAR -> "Softer thresholds & axle-bounce cooldown tuned for car suspension on highways."
                        MountPreset.HANDLEBAR -> "Higher thresholds tuned for rigid bike handlebar vibrations."
                        MountPreset.POCKET -> "Medium thresholds tuned for damped jacket/trouser pocket placement."
                        MountPreset.CUSTOM -> "Manual thresholds saved below."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Acceleration Thresholds
            SettingsSectionCard(
                title = stringResource(R.string.settings_thresholds_title),
                subtitle = stringResource(R.string.settings_thresholds_subtitle),
            ) {
                LabeledSlider(
                    label = "Minor (₹10)",
                    valueText = String.format(Locale.US, "%.1f m/s²", cfg.minorThreshold),
                    value = cfg.minorThreshold,
                    valueRange = 2.0f..12.0f,
                    onValueChange = { v ->
                        val minor = v.coerceAtMost(cfg.majorThreshold - 1.0f)
                        onUpdateConfig(cfg.copy(minorThreshold = minor))
                    },
                )
                LabeledSlider(
                    label = "Major (₹50)",
                    valueText = String.format(Locale.US, "%.1f m/s²", cfg.majorThreshold),
                    value = cfg.majorThreshold,
                    valueRange = 4.0f..20.0f,
                    onValueChange = { v ->
                        val major = v.coerceIn(cfg.minorThreshold + 1.0f, cfg.severeThreshold - 1.0f)
                        onUpdateConfig(cfg.copy(majorThreshold = major))
                    },
                )
                LabeledSlider(
                    label = "Severe (₹200)",
                    valueText = String.format(Locale.US, "%.1f m/s²", cfg.severeThreshold),
                    value = cfg.severeThreshold,
                    valueRange = 8.0f..30.0f,
                    onValueChange = { v ->
                        val severe = v.coerceAtLeast(cfg.majorThreshold + 1.0f)
                        onUpdateConfig(cfg.copy(severeThreshold = severe))
                    },
                )
                LabeledSlider(
                    label = stringResource(R.string.settings_cooldown_title),
                    valueText = "${cfg.cooldownMs} ms",
                    value = cfg.cooldownMs.toFloat(),
                    valueRange = 300f..2000f,
                    onValueChange = { v ->
                        val rounded = (v / 50f).roundToInt() * 50L
                        onUpdateConfig(cfg.copy(cooldownMs = rounded))
                    },
                )
            }

            // Speed-Breaker Filter Tuning
            SettingsSectionCard(
                title = stringResource(R.string.settings_speed_breaker_title),
                subtitle = "Classifies impacts preceded by braking as ₹0 speed breakers.",
            ) {
                LabeledSlider(
                    label = stringResource(R.string.settings_speed_drop_pct),
                    valueText = "${(cfg.speedBreakerDropRatio * 100).roundToInt()}%",
                    value = cfg.speedBreakerDropRatio,
                    valueRange = 0.05f..0.60f,
                    onValueChange = { v ->
                        onUpdateConfig(cfg.copy(speedBreakerDropRatio = v))
                    },
                )
                LabeledSlider(
                    label = stringResource(R.string.settings_speed_drop_abs),
                    valueText = String.format(Locale.US, "%.1f m/s", cfg.speedBreakerDropMps),
                    value = cfg.speedBreakerDropMps,
                    valueRange = 0.5f..5.0f,
                    onValueChange = { v ->
                        onUpdateConfig(cfg.copy(speedBreakerDropMps = v))
                    },
                )
                LabeledSlider(
                    label = stringResource(R.string.settings_lookback_window),
                    valueText = String.format(Locale.US, "%.1f s", cfg.speedLookbackMs / 1000f),
                    value = cfg.speedLookbackMs.toFloat(),
                    valueRange = 1500f..5000f,
                    onValueChange = { v ->
                        val rounded = (v / 250f).roundToInt() * 250L
                        onUpdateConfig(cfg.copy(speedLookbackMs = rounded))
                    },
                )
            }

            // Impact Audio & Haptic Feedback Alerts
            SettingsSectionCard(
                title = stringResource(R.string.settings_feedback_title),
                subtitle = stringResource(R.string.settings_feedback_subtitle),
            ) {
                ToggleRow(
                    icon = Icons.Outlined.Vibration,
                    label = stringResource(R.string.settings_haptic_label),
                    description = stringResource(R.string.settings_haptic_desc),
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = onToggleHaptics,
                    testTag = "settings_haptic_switch",
                )
                ToggleRow(
                    icon = Icons.Outlined.NotificationsActive,
                    label = stringResource(R.string.settings_audio_label),
                    description = stringResource(R.string.settings_audio_desc),
                    checked = settings.audioFeedbackEnabled,
                    onCheckedChange = onToggleAudio,
                    testTag = "settings_audio_switch",
                )
            }

            // Email Draft Defaults
            SettingsSectionCard(
                title = stringResource(R.string.settings_email_title),
                subtitle = stringResource(R.string.settings_email_hint),
            ) {
                OutlinedTextField(
                    value = recipientEmail,
                    onValueChange = { recipientEmail = it },
                    label = { Text(stringResource(R.string.settings_recipient_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("settings_recipient_input"),
                )
                OutlinedTextField(
                    value = ccEmails,
                    onValueChange = { ccEmails = it },
                    label = { Text(stringResource(R.string.settings_cc_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("settings_cc_input"),
                )
                Button(
                    onClick = {
                        onSaveEmails(recipientEmail, ccEmails)
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.settings_email_saved))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.End).testTag("save_emails_button"),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_save_email))
                }
            }

            // Vivo T2 5G Safety & Reliability
            SettingsSectionCard(title = stringResource(R.string.settings_vivo_section)) {
                Text(
                    text = stringResource(R.string.vivo_tip_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { ShareHelper.openAppSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_open_battery_button"),
                ) {
                    Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.vivo_tip_action))
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                VivoOisWarningBanner(visible = true, onDismiss = null)
            }

            OutlinedButton(
                onClick = {
                    onResetDefaults()
                    scope.launch { snackbarHostState.showSnackbar("Reset to Car defaults with Audio Alerts off.") }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_defaults_button"),
            ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_reset_defaults))
            }

            Spacer(Modifier.height(16.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
