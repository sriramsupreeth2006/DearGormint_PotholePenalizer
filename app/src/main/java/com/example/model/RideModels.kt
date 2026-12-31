package com.example.model

import com.squareup.moshi.JsonClass
import java.util.Locale
import java.util.UUID

enum class EventLabel(val displayName: String, val rateInr: Int, val csvValue: String) {
    NONE("None", 0, "NONE"),
    MINOR("Minor", 10, "MINOR"),
    MAJOR("Major", 50, "MAJOR"),
    SEVERE("Severe", 200, "SEVERE"),
    SPEED_BREAKER("Speed Breaker", 0, "SPEED_BREAKER");

    val isBillable: Boolean
        get() = this == MINOR || this == MAJOR || this == SEVERE
}

enum class MountPreset(val displayName: String) {
    CAR("Car"),
    POCKET("Pocket"),
    HANDLEBAR("Handlebar"),
    CUSTOM("Custom"),
}

enum class GpsStatus {
    IDLE,
    SEARCHING,
    LOCKED,
}

data class DetectorConfig(
    val minorThreshold: Float = 2.8f,
    val majorThreshold: Float = 5.5f,
    val severeThreshold: Float = 9.5f,
    val cooldownMs: Long = 900L,
    val speedBreakerDropRatio: Float = 0.18f,
    val speedBreakerDropMps: Float = 2.0f,
    val speedLookbackMs: Long = 3500L,
) {
    companion object {
        /**
         * Tuned for car suspension damping on city & highway roads.
         * Slightly longer cooldown avoids counting front and rear axle hits as two potholes.
         */
        val Car = DetectorConfig(
            minorThreshold = 2.8f,
            majorThreshold = 5.5f,
            severeThreshold = 9.5f,
            cooldownMs = 900L,
            speedBreakerDropRatio = 0.18f,
            speedBreakerDropMps = 2.0f,
            speedLookbackMs = 3500L,
        )

        val Handlebar = DetectorConfig(
            minorThreshold = 5.5f,
            majorThreshold = 10.5f,
            severeThreshold = 17.0f,
            cooldownMs = 750L,
            speedBreakerDropRatio = 0.20f,
            speedBreakerDropMps = 1.5f,
            speedLookbackMs = 3000L,
        )

        val Pocket = DetectorConfig(
            minorThreshold = 3.8f,
            majorThreshold = 7.5f,
            severeThreshold = 12.5f,
            cooldownMs = 800L,
            speedBreakerDropRatio = 0.20f,
            speedBreakerDropMps = 1.5f,
            speedLookbackMs = 3000L,
        )
    }
}

data class AppSettings(
    val detectorConfig: DetectorConfig = DetectorConfig.Car,
    val mountPreset: MountPreset = MountPreset.CAR,
    val defaultRecipientEmail: String = "",
    val defaultCcEmails: String = "",
    val vivoTipDismissed: Boolean = false,
    val oisWarningDismissed: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val audioFeedbackEnabled: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class GeoTrackPoint(
    val timestampMs: Long,
    val lat: Double,
    val lng: Double,
    val speedMps: Float,
)

@JsonClass(generateAdapter = true)
data class RoadEvent(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long,
    val lat: Double,
    val lng: Double,
    val speedMps: Float,
    val magnitude: Float,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val label: EventLabel,
) {
    val billInr: Int
        get() = label.rateInr
}

@JsonClass(generateAdapter = true)
data class RideSummary(
    val rideId: String,
    val reportId: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationMs: Long,
    val distanceKm: Double,
    val minorCount: Int,
    val majorCount: Int,
    val severeCount: Int,
    val speedBreakerCount: Int,
    val totalBillInr: Int,
    val peakMagnitude: Float,
    val sampleCount: Int,
    val trackPoints: List<GeoTrackPoint>,
    val events: List<RoadEvent>,
    val csvFileName: String = "telemetry.csv",
) {
    val billableCount: Int
        get() = minorCount + majorCount + severeCount

    val minorSubtotalInr: Int
        get() = minorCount * EventLabel.MINOR.rateInr

    val majorSubtotalInr: Int
        get() = majorCount * EventLabel.MAJOR.rateInr

    val severeSubtotalInr: Int
        get() = severeCount * EventLabel.SEVERE.rateInr
}

data class LiveRideState(
    val isTracking: Boolean = false,
    val rideId: String? = null,
    val elapsedMs: Long = 0L,
    val distanceKm: Double = 0.0,
    val currentSpeedMps: Float = 0f,
    val currentMagnitude: Float = 0f,
    val peakMagnitude: Float = 0f,
    val minorCount: Int = 0,
    val majorCount: Int = 0,
    val severeCount: Int = 0,
    val speedBreakerCount: Int = 0,
    val currentBillInr: Int = 0,
    val gpsStatus: GpsStatus = GpsStatus.IDLE,
    val gpsAccuracyM: Float? = null,
    val lastEventLabel: EventLabel = EventLabel.NONE,
    val lastEventTimestampMs: Long = 0L,
    val lastSavedRideId: String? = null,
    val sampleCount: Int = 0,
    val errorMessage: String? = null,
) {
    val totalBillableEvents: Int
        get() = minorCount + majorCount + severeCount
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatInr(amount: Int): String = String.format(Locale.forLanguageTag("en-IN"), "₹%,d", amount)
