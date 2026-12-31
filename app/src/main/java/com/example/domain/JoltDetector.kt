package com.example.domain

import com.example.model.DetectorConfig
import com.example.model.EventLabel
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class FeedbackCue {
    NONE,
    MAJOR_IMPACT,
    SEVERE_IMPACT,
}

data class SpeedSample(
    val timestampMs: Long,
    val speedMps: Float,
)

data class JoltSampleResult(
    val magnitude: Float,
    val label: EventLabel,
    val speedDropMps: Float,
    val speedDropRatio: Float,
    val cooldownSkipped: Boolean,
    val feedbackCue: FeedbackCue = FeedbackCue.NONE,
)

/**
 * Pure Kotlin pothole/jolt detector with configurable thresholds, cooldown deduplication,
 * rolling speed-drop speed-breaker filtering, and feedback cues for Major/Severe impacts.
 */
class JoltDetector(
    private var config: DetectorConfig = DetectorConfig.Pocket,
    private val onFeedbackCue: ((FeedbackCue) -> Unit)? = null,
) {
    private val speedBuffer = ArrayDeque<SpeedSample>()
    private var lastEventTimeMs: Long? = null

    fun updateConfig(newConfig: DetectorConfig) {
        config = newConfig
    }

    fun getConfig(): DetectorConfig = config

    fun reset() {
        speedBuffer.clear()
        lastEventTimeMs = null
    }

    fun recordSpeed(timestampMs: Long, speedMps: Float) {
        val safeSpeed = speedMps.coerceAtLeast(0f)
        speedBuffer.addLast(SpeedSample(timestampMs, safeSpeed))
        pruneSpeedBuffer(timestampMs)
    }

    fun processSample(
        timestampMs: Long,
        ax: Float,
        ay: Float,
        az: Float,
        currentSpeedMps: Float? = null,
    ): JoltSampleResult {
        if (currentSpeedMps != null) {
            recordSpeed(timestampMs, currentSpeedMps)
        } else {
            pruneSpeedBuffer(timestampMs)
        }

        val magnitude = computeMagnitude(ax, ay, az)
        if (magnitude < config.minorThreshold) {
            return JoltSampleResult(
                magnitude = magnitude,
                label = EventLabel.NONE,
                speedDropMps = 0f,
                speedDropRatio = 0f,
                cooldownSkipped = false,
                feedbackCue = FeedbackCue.NONE,
            )
        }

        val previousEventMs = lastEventTimeMs
        if (previousEventMs != null && (timestampMs - previousEventMs) < config.cooldownMs) {
            return JoltSampleResult(
                magnitude = magnitude,
                label = EventLabel.NONE,
                speedDropMps = 0f,
                speedDropRatio = 0f,
                cooldownSkipped = true,
                feedbackCue = FeedbackCue.NONE,
            )
        }

        val effectiveCurrentSpeed = currentSpeedMps?.coerceAtLeast(0f)
            ?: speedBuffer.lastOrNull()?.speedMps
            ?: 0f

        val (dropMps, dropRatio) = calculateSpeedDrop(timestampMs, effectiveCurrentSpeed)
        val isLikelySpeedBreaker = dropMps > 0f && (
            dropMps >= config.speedBreakerDropMps ||
                dropRatio >= config.speedBreakerDropRatio
            )

        val label = if (isLikelySpeedBreaker) {
            EventLabel.SPEED_BREAKER
        } else {
            classifyByMagnitude(magnitude)
        }

        val cue = when (label) {
            EventLabel.MAJOR -> FeedbackCue.MAJOR_IMPACT
            EventLabel.SEVERE -> FeedbackCue.SEVERE_IMPACT
            else -> FeedbackCue.NONE
        }

        lastEventTimeMs = timestampMs
        if (cue != FeedbackCue.NONE) {
            onFeedbackCue?.invoke(cue)
        }

        return JoltSampleResult(
            magnitude = magnitude,
            label = label,
            speedDropMps = dropMps,
            speedDropRatio = dropRatio,
            cooldownSkipped = false,
            feedbackCue = cue,
        )
    }

    private fun classifyByMagnitude(magnitude: Float): EventLabel = when {
        magnitude >= config.severeThreshold -> EventLabel.SEVERE
        magnitude >= config.majorThreshold -> EventLabel.MAJOR
        magnitude >= config.minorThreshold -> EventLabel.MINOR
        else -> EventLabel.NONE
    }

    private fun calculateSpeedDrop(timestampMs: Long, currentSpeedMps: Float): Pair<Float, Float> {
        val windowStart = timestampMs - config.speedLookbackMs
        var maxRecentSpeed = 0f
        for (sample in speedBuffer) {
            if (sample.timestampMs in windowStart..timestampMs && sample.speedMps > maxRecentSpeed) {
                maxRecentSpeed = sample.speedMps
            }
        }
        // Ignore stationary/GPS-jitter speeds where a tiny fluctuation looks like a big percentage drop
        if (maxRecentSpeed < 0.8f) {
            return 0f to 0f
        }
        val dropMps = (maxRecentSpeed - currentSpeedMps).coerceAtLeast(0f)
        val dropRatio = (dropMps / maxRecentSpeed).coerceAtLeast(0f)
        return dropMps to dropRatio
    }

    private fun pruneSpeedBuffer(nowMs: Long) {
        val retentionMs = maxOf(config.speedLookbackMs + 2000L, 5000L)
        val cutoff = nowMs - retentionMs
        while (speedBuffer.isNotEmpty() && speedBuffer.first().timestampMs < cutoff) {
            speedBuffer.removeFirst()
        }
    }

    companion object {
        fun computeMagnitude(ax: Float, ay: Float, az: Float): Float =
            sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()

        /**
         * Haversine great-circle distance in kilometers between two WGS84 coordinates.
         */
        fun haversineDistanceKm(
            lat1: Double,
            lon1: Double,
            lat2: Double,
            lon2: Double,
        ): Double {
            val earthRadiusKm = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadiusKm * c
        }
    }
}
