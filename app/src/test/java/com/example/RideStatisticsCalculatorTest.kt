package com.example

import com.example.domain.RideStatisticsCalculator
import com.example.model.RideSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RideStatisticsCalculatorTest {

    @Test
    fun `empty ride list produces zeroed statistics`() {
        val stats = RideStatisticsCalculator.compute(emptyList())
        assertEquals(0, stats.totalRides)
        assertEquals(0, stats.totalClaimableInr)
        assertEquals(0, stats.estimatedFalseClaimAvoidedInr)
        assertTrue(stats.historicalBars.isEmpty())
        assertTrue(stats.denseRoutes.isEmpty())
    }

    @Test
    fun `computes cumulative totals avoided claims and density ranking`() {
        val smoothRide = RideSummary(
            rideId = "r1",
            reportId = "DG-1",
            startedAtMs = 1700000000000L,
            endedAtMs = 1700000600000L,
            durationMs = 600_000L,
            distanceKm = 10.0,
            minorCount = 2,
            majorCount = 0,
            severeCount = 0,
            speedBreakerCount = 3,
            totalBillInr = 20,
            peakMagnitude = 6.2f,
            sampleCount = 1000,
            trackPoints = emptyList(),
            events = emptyList(),
        )
        val roughRide = RideSummary(
            rideId = "r2",
            reportId = "DG-2",
            startedAtMs = 1700086400000L,
            endedAtMs = 1700087000000L,
            durationMs = 600_000L,
            distanceKm = 2.0,
            minorCount = 2,
            majorCount = 2,
            severeCount = 1,
            speedBreakerCount = 1,
            totalBillInr = 320,
            peakMagnitude = 17.5f,
            sampleCount = 1000,
            trackPoints = emptyList(),
            events = emptyList(),
        )

        val stats = RideStatisticsCalculator.compute(listOf(roughRide, smoothRide))
        assertEquals(2, stats.totalRides)
        assertEquals(340, stats.totalClaimableInr)
        assertEquals(12.0, stats.totalDistanceKm, 0.001)
        assertEquals(7, stats.totalBillablePotholes)
        assertEquals(4, stats.totalSpeedBreakers)
        assertEquals(200, stats.estimatedFalseClaimAvoidedInr)
        assertEquals(17.5f, stats.highestPeakMagnitude, 0.001f)

        // Chronological order in historical comparison bars
        assertEquals("r1", stats.historicalBars.first().rideId)
        assertEquals("r2", stats.historicalBars.last().rideId)

        // Ranked descending by potholes per km
        assertEquals("r2", stats.denseRoutes.first().ride.rideId)
        assertEquals(2.5, stats.denseRoutes.first().potholesPerKm, 0.01)
        assertEquals(0.2, stats.denseRoutes.last().potholesPerKm, 0.01)
    }
}
