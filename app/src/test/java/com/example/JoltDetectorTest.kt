package com.example

import com.example.domain.JoltDetector
import com.example.model.DetectorConfig
import com.example.model.EventLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoltDetectorTest {

    private val defaultConfig = DetectorConfig(
        minorThreshold = 4.5f,
        majorThreshold = 9.0f,
        severeThreshold = 15.0f,
        cooldownMs = 750L,
        speedBreakerDropRatio = 0.20f,
        speedBreakerDropMps = 1.5f,
        speedLookbackMs = 3000L,
    )

    @Test
    fun `magnitude computes 3D Euclidean norm`() {
        val mag = JoltDetector.computeMagnitude(3f, 4f, 12f)
        assertEquals(13f, mag, 0.001f)
    }

    @Test
    fun `below minor threshold returns NONE`() {
        val detector = JoltDetector(defaultConfig)
        val result = detector.processSample(1000L, 1.0f, 2.0f, 1.5f, currentSpeedMps = 8f)
        assertEquals(EventLabel.NONE, result.label)
        assertFalse(result.cooldownSkipped)
    }

    @Test
    fun `classifies minor major and severe peaks at steady speed`() {
        val detector = JoltDetector(defaultConfig)
        detector.recordSpeed(0L, 10f)

        val minor = detector.processSample(1000L, 0f, 0f, 5.2f, currentSpeedMps = 10f)
        assertEquals(EventLabel.MINOR, minor.label)
        assertEquals(10, minor.label.rateInr)

        val major = detector.processSample(2500L, 0f, 0f, 10.5f, currentSpeedMps = 10f)
        assertEquals(EventLabel.MAJOR, major.label)
        assertEquals(50, major.label.rateInr)

        val severe = detector.processSample(4000L, 0f, 0f, 16.8f, currentSpeedMps = 10f)
        assertEquals(EventLabel.SEVERE, severe.label)
        assertEquals(200, severe.label.rateInr)
    }

    @Test
    fun `cooldown suppresses duplicate hits within window`() {
        val detector = JoltDetector(defaultConfig)
        detector.recordSpeed(0L, 10f)

        val first = detector.processSample(1000L, 0f, 0f, 11.0f, currentSpeedMps = 10f)
        assertEquals(EventLabel.MAJOR, first.label)

        val rebound = detector.processSample(1400L, 0f, 0f, 12.0f, currentSpeedMps = 10f)
        assertEquals(EventLabel.NONE, rebound.label)
        assertTrue(rebound.cooldownSkipped)

        val justInside = detector.processSample(1749L, 0f, 0f, 12.0f, currentSpeedMps = 10f)
        assertEquals(EventLabel.NONE, justInside.label)
        assertTrue(justInside.cooldownSkipped)

        val afterCooldown = detector.processSample(1750L, 0f, 0f, 12.0f, currentSpeedMps = 10f)
        assertEquals(EventLabel.MAJOR, afterCooldown.label)
        assertFalse(afterCooldown.cooldownSkipped)
    }

    @Test
    fun `speed drop over 20 percent classifies as SPEED_BREAKER`() {
        val detector = JoltDetector(defaultConfig)
        // Rider cruising at 10 m/s (~36 km/h) then brakes to 7.5 m/s (25% drop)
        detector.recordSpeed(1000L, 10.0f)
        detector.recordSpeed(2000L, 9.0f)

        val result = detector.processSample(3000L, 0f, 0f, 16.0f, currentSpeedMps = 7.5f)
        assertEquals(EventLabel.SPEED_BREAKER, result.label)
        assertEquals(0, result.label.rateInr)
        assertEquals(2.5f, result.speedDropMps, 0.01f)
        assertEquals(0.25f, result.speedDropRatio, 0.01f)
    }

    @Test
    fun `absolute speed drop over threshold classifies as SPEED_BREAKER`() {
        val detector = JoltDetector(defaultConfig)
        // 15 m/s -> 13.3 m/s is only 11.3% drop, but 1.7 m/s >= 1.5 m/s threshold
        detector.recordSpeed(1000L, 15.0f)

        val result = detector.processSample(2800L, 0f, 0f, 10.0f, currentSpeedMps = 13.3f)
        assertEquals(EventLabel.SPEED_BREAKER, result.label)
    }

    @Test
    fun `speed drop older than lookback window does not filter pothole`() {
        val detector = JoltDetector(defaultConfig)
        detector.recordSpeed(0L, 12.0f)
        // Wait 4 seconds (> 3s lookback) at steady 6 m/s before hitting pothole
        detector.recordSpeed(3500L, 6.0f)

        val result = detector.processSample(4500L, 0f, 0f, 11.0f, currentSpeedMps = 6.0f)
        assertEquals(EventLabel.MAJOR, result.label)
    }

    @Test
    fun `speed breaker triggers cooldown preventing immediate rebound pothole`() {
        val detector = JoltDetector(defaultConfig)
        detector.recordSpeed(0L, 10.0f)

        val breaker = detector.processSample(1500L, 0f, 0f, 11.0f, currentSpeedMps = 6.0f)
        assertEquals(EventLabel.SPEED_BREAKER, breaker.label)

        val rebound = detector.processSample(1900L, 0f, 0f, 10.0f, currentSpeedMps = 6.0f)
        assertEquals(EventLabel.NONE, rebound.label)
        assertTrue(rebound.cooldownSkipped)
    }

    @Test
    fun `haversine distance approximates known coordinates`() {
        // ~1.11 km per 0.01 degree of latitude
        val dist = JoltDetector.haversineDistanceKm(12.9716, 77.5946, 12.9816, 77.5946)
        assertEquals(1.11, dist, 0.03)
    }

    @Test
    fun `stationary jitter below minimum speed does not trigger speed breaker filter`() {
        val detector = JoltDetector(defaultConfig)
        detector.recordSpeed(1000L, 0.5f)
        val result = detector.processSample(1500L, 0f, 0f, 6.0f, currentSpeedMps = 0.0f)
        assertEquals(EventLabel.MINOR, result.label)
        assertEquals(com.example.domain.FeedbackCue.NONE, result.feedbackCue)
    }

    @Test
    fun `emits feedback cues only for major and severe un-filtered impacts`() {
        val cues = mutableListOf<com.example.domain.FeedbackCue>()
        val detector = JoltDetector(defaultConfig, onFeedbackCue = { cues.add(it) })
        detector.recordSpeed(0L, 10f)

        // Minor -> no cue
        val minor = detector.processSample(1000L, 0f, 0f, 5.2f, currentSpeedMps = 10f)
        assertEquals(com.example.domain.FeedbackCue.NONE, minor.feedbackCue)

        // Major -> MAJOR_IMPACT cue
        val major = detector.processSample(2000L, 0f, 0f, 10.5f, currentSpeedMps = 10f)
        assertEquals(com.example.domain.FeedbackCue.MAJOR_IMPACT, major.feedbackCue)

        // Cooldown rebound -> no cue
        val rebound = detector.processSample(2300L, 0f, 0f, 17.0f, currentSpeedMps = 10f)
        assertEquals(com.example.domain.FeedbackCue.NONE, rebound.feedbackCue)

        // Severe -> SEVERE_IMPACT cue
        val severe = detector.processSample(3500L, 0f, 0f, 16.5f, currentSpeedMps = 10f)
        assertEquals(com.example.domain.FeedbackCue.SEVERE_IMPACT, severe.feedbackCue)

        // Speed breaker -> no cue
        val breaker = detector.processSample(5000L, 0f, 0f, 16.5f, currentSpeedMps = 6.0f)
        assertEquals(EventLabel.SPEED_BREAKER, breaker.label)
        assertEquals(com.example.domain.FeedbackCue.NONE, breaker.feedbackCue)

        assertEquals(
            listOf(
                com.example.domain.FeedbackCue.MAJOR_IMPACT,
                com.example.domain.FeedbackCue.SEVERE_IMPACT,
            ),
            cues,
        )
    }

    @Test
    fun `car preset defaults audio off and suppresses rear axle double count`() {
        val defaults = com.example.model.AppSettings()
        assertEquals(com.example.model.MountPreset.CAR, defaults.mountPreset)
        assertFalse(defaults.audioFeedbackEnabled)
        assertTrue(defaults.hapticFeedbackEnabled)

        val carDetector = JoltDetector(DetectorConfig.Car)
        carDetector.recordSpeed(0L, 22f) // ~80 km/h highway cruise
        val frontAxle = carDetector.processSample(1000L, 0f, 0f, 6.2f, currentSpeedMps = 22f)
        assertEquals(EventLabel.MAJOR, frontAxle.label)

        // Rear axle bounce 250 ms later should be suppressed by 900 ms car cooldown
        val rearAxle = carDetector.processSample(1250L, 0f, 0f, 6.4f, currentSpeedMps = 22f)
        assertEquals(EventLabel.NONE, rearAxle.label)
        assertTrue(rearAxle.cooldownSkipped)
    }
}
