package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DearGormintApp
import com.example.model.AppSettings
import com.example.model.DetectorConfig
import com.example.model.LiveRideState
import com.example.model.MountPreset
import com.example.model.RideSummary
import com.example.service.RideTrackerStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as DearGormintApp
    private val rideRepository = app.rideRepository
    private val settingsRepository = app.settingsRepository
    private val pdfGenerator = app.invoicePdfGenerator

    val liveRideState: StateFlow<LiveRideState> = RideTrackerStateHolder.liveState

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    // Reactive Room-backed ride list: updates automatically on insert/delete
    val rides: StateFlow<List<RideSummary>> = rideRepository.allRidesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _selectedRide = MutableStateFlow<RideSummary?>(null)
    val selectedRide: StateFlow<RideSummary?> = _selectedRide.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    init {
        viewModelScope.launch {
            rideRepository.migrateLegacyJsonRidesIfNeeded()
        }
    }

    fun refreshRides() {
        viewModelScope.launch {
            rideRepository.migrateLegacyJsonRidesIfNeeded()
        }
    }

    fun loadRide(rideId: String) {
        viewModelScope.launch {
            val cached = rides.value.firstOrNull { it.rideId == rideId }
            _selectedRide.value = cached ?: rideRepository.loadRide(rideId)
        }
    }

    fun deleteRide(rideId: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            rideRepository.deleteRide(rideId)
            if (_selectedRide.value?.rideId == rideId) {
                _selectedRide.value = null
            }
            onDeleted?.invoke()
        }
    }

    fun clearLastSavedRide() {
        RideTrackerStateHolder.clearLastSavedRide()
    }

    fun clearTrackingError() {
        RideTrackerStateHolder.clearError()
    }

    fun applyMountPreset(preset: MountPreset) {
        viewModelScope.launch {
            settingsRepository.applyMountPreset(preset)
        }
    }

    fun updateDetectorConfig(config: DetectorConfig) {
        viewModelScope.launch {
            settingsRepository.updateDetectorConfig(config, MountPreset.CUSTOM)
        }
    }

    fun updateEmailDefaults(recipientEmail: String, ccEmails: String) {
        viewModelScope.launch {
            settingsRepository.updateEmailDefaults(recipientEmail, ccEmails)
        }
    }

    fun dismissVivoTip() {
        viewModelScope.launch {
            settingsRepository.dismissVivoTip()
        }
    }

    fun dismissOisWarning() {
        viewModelScope.launch {
            settingsRepository.dismissOisWarning()
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHapticFeedbackEnabled(enabled)
        }
    }

    fun setAudioFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAudioFeedbackEnabled(enabled)
        }
    }

    fun resetDefaults() {
        viewModelScope.launch {
            settingsRepository.resetDefaults()
        }
    }

    fun getCsvFile(rideId: String): File = rideRepository.getCsvFile(rideId)

    fun generatePdf(summary: RideSummary, onResult: (Result<File>) -> Unit) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val result = pdfGenerator.generateInvoice(summary)
            _isGeneratingPdf.value = false
            onResult(result)
        }
    }
}
