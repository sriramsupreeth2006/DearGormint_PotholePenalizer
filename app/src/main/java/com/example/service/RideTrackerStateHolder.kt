package com.example.service

import com.example.model.LiveRideState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared in-process state bridge between RideTrackerService and Jetpack Compose UI.
 */
object RideTrackerStateHolder {
    private val _liveState = MutableStateFlow(LiveRideState())
    val liveState: StateFlow<LiveRideState> = _liveState.asStateFlow()

    fun update(transform: (LiveRideState) -> LiveRideState) {
        _liveState.update(transform)
    }

    fun clearLastSavedRide() {
        _liveState.update { it.copy(lastSavedRideId = null) }
    }

    fun clearError() {
        _liveState.update { it.copy(errorMessage = null) }
    }

    fun resetToIdle(savedRideId: String? = null) {
        _liveState.value = LiveRideState(lastSavedRideId = savedRideId)
    }
}
