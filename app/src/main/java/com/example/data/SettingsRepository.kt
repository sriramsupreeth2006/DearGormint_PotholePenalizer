package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.DetectorConfig
import com.example.model.MountPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "dear_gormint_settings")

class SettingsRepository(
    private val context: Context,
) {
    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val presetName = prefs[KEY_MOUNT_PRESET] ?: MountPreset.CAR.name
        val preset = runCatching { MountPreset.valueOf(presetName) }.getOrDefault(MountPreset.CAR)
        val defaults = when (preset) {
            MountPreset.CAR -> DetectorConfig.Car
            MountPreset.HANDLEBAR -> DetectorConfig.Handlebar
            MountPreset.POCKET -> DetectorConfig.Pocket
            MountPreset.CUSTOM -> DetectorConfig.Car
        }

        val config = DetectorConfig(
            minorThreshold = prefs[KEY_MINOR_THRESHOLD] ?: defaults.minorThreshold,
            majorThreshold = prefs[KEY_MAJOR_THRESHOLD] ?: defaults.majorThreshold,
            severeThreshold = prefs[KEY_SEVERE_THRESHOLD] ?: defaults.severeThreshold,
            cooldownMs = prefs[KEY_COOLDOWN_MS] ?: defaults.cooldownMs,
            speedBreakerDropRatio = prefs[KEY_DROP_RATIO] ?: defaults.speedBreakerDropRatio,
            speedBreakerDropMps = prefs[KEY_DROP_MPS] ?: defaults.speedBreakerDropMps,
            speedLookbackMs = prefs[KEY_LOOKBACK_MS] ?: defaults.speedLookbackMs,
        )

        AppSettings(
            detectorConfig = config,
            mountPreset = preset,
            defaultRecipientEmail = prefs[KEY_RECIPIENT_EMAIL] ?: "",
            defaultCcEmails = prefs[KEY_CC_EMAILS] ?: "",
            vivoTipDismissed = prefs[KEY_VIVO_TIP_DISMISSED] ?: false,
            oisWarningDismissed = prefs[KEY_OIS_WARNING_DISMISSED] ?: false,
            hapticFeedbackEnabled = prefs[KEY_HAPTIC_ENABLED] ?: true,
            audioFeedbackEnabled = prefs[KEY_AUDIO_ENABLED] ?: false,
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun applyMountPreset(preset: MountPreset) {
        val config = when (preset) {
            MountPreset.CAR -> DetectorConfig.Car
            MountPreset.HANDLEBAR -> DetectorConfig.Handlebar
            MountPreset.POCKET -> DetectorConfig.Pocket
            MountPreset.CUSTOM -> getCurrentSettings().detectorConfig
        }
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_MOUNT_PRESET] = preset.name
            prefs[KEY_MINOR_THRESHOLD] = config.minorThreshold
            prefs[KEY_MAJOR_THRESHOLD] = config.majorThreshold
            prefs[KEY_SEVERE_THRESHOLD] = config.severeThreshold
            prefs[KEY_COOLDOWN_MS] = config.cooldownMs
            prefs[KEY_DROP_RATIO] = config.speedBreakerDropRatio
            prefs[KEY_DROP_MPS] = config.speedBreakerDropMps
            prefs[KEY_LOOKBACK_MS] = config.speedLookbackMs
        }
    }

    suspend fun updateDetectorConfig(config: DetectorConfig, preset: MountPreset = MountPreset.CUSTOM) {
        val safeMinor = config.minorThreshold.coerceIn(1.5f, 20f)
        val safeMajor = config.majorThreshold.coerceAtLeast(safeMinor + 1.0f).coerceIn(3f, 30f)
        val safeSevere = config.severeThreshold.coerceAtLeast(safeMajor + 1.0f).coerceIn(5f, 45f)
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_MOUNT_PRESET] = preset.name
            prefs[KEY_MINOR_THRESHOLD] = safeMinor
            prefs[KEY_MAJOR_THRESHOLD] = safeMajor
            prefs[KEY_SEVERE_THRESHOLD] = safeSevere
            prefs[KEY_COOLDOWN_MS] = config.cooldownMs.coerceIn(250L, 3000L)
            prefs[KEY_DROP_RATIO] = config.speedBreakerDropRatio.coerceIn(0.05f, 0.70f)
            prefs[KEY_DROP_MPS] = config.speedBreakerDropMps.coerceIn(0.5f, 8.0f)
            prefs[KEY_LOOKBACK_MS] = config.speedLookbackMs.coerceIn(1000L, 6000L)
        }
    }

    suspend fun updateEmailDefaults(recipientEmail: String, ccEmails: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_RECIPIENT_EMAIL] = recipientEmail.trim()
            prefs[KEY_CC_EMAILS] = ccEmails.trim()
        }
    }

    suspend fun dismissVivoTip() {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_VIVO_TIP_DISMISSED] = true
        }
    }

    suspend fun dismissOisWarning() {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_OIS_WARNING_DISMISSED] = true
        }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_HAPTIC_ENABLED] = enabled
        }
    }

    suspend fun setAudioFeedbackEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUDIO_ENABLED] = enabled
        }
    }

    suspend fun resetDefaults() {
        applyMountPreset(MountPreset.CAR)
        setAudioFeedbackEnabled(false)
        setHapticFeedbackEnabled(true)
    }

    private companion object {
        val KEY_MOUNT_PRESET = stringPreferencesKey("mount_preset")
        val KEY_MINOR_THRESHOLD = floatPreferencesKey("minor_threshold")
        val KEY_MAJOR_THRESHOLD = floatPreferencesKey("major_threshold")
        val KEY_SEVERE_THRESHOLD = floatPreferencesKey("severe_threshold")
        val KEY_COOLDOWN_MS = longPreferencesKey("cooldown_ms")
        val KEY_DROP_RATIO = floatPreferencesKey("drop_ratio")
        val KEY_DROP_MPS = floatPreferencesKey("drop_mps")
        val KEY_LOOKBACK_MS = longPreferencesKey("lookback_ms")
        val KEY_RECIPIENT_EMAIL = stringPreferencesKey("recipient_email")
        val KEY_CC_EMAILS = stringPreferencesKey("cc_emails")
        val KEY_VIVO_TIP_DISMISSED = booleanPreferencesKey("vivo_tip_dismissed")
        val KEY_OIS_WARNING_DISMISSED = booleanPreferencesKey("ois_warning_dismissed")
        val KEY_HAPTIC_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val KEY_AUDIO_ENABLED = booleanPreferencesKey("audio_feedback_enabled")
    }
}
