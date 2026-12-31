package com.example.domain

import com.example.model.EventLabel
import com.example.model.RideSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RouteDensityEntry(
    val ride: RideSummary,
    val label: String,
    val potholesPerKm: Double,
    val totalBillInr: Int,
)

data class RideComparisonBar(
    val rideId: String,
    val dateShort: String,
    val billInr: Int,
    val billableCount: Int,
    val distanceKm: Double,
)

data class RideStatistics(
    val totalRides: Int = 0,
    val totalClaimableInr: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val totalDurationMs: Long = 0L,
    val totalMinor: Int = 0,
    val totalMajor: Int = 0,
    val totalSevere: Int = 0,
    val totalSpeedBreakers: Int = 0,
    val estimatedFalseClaimAvoidedInr: Int = 0,
    val avgBillPerKm: Double = 0.0,
    val highestPeakMagnitude: Float = 0f,
    val historicalBars: List<RideComparisonBar> = emptyList(),
    val denseRoutes: List<RouteDensityEntry> = emptyList(),
) {
    val totalBillablePotholes: Int
        get() = totalMinor + totalMajor + totalSevere
}

object RideStatisticsCalculator {
    fun compute(rides: List<RideSummary>): RideStatistics {
        if (rides.isEmpty()) return RideStatistics()

        val totalClaimable = rides.sumOf { it.totalBillInr }
        val totalDistance = rides.sumOf { it.distanceKm }
        val totalDuration = rides.sumOf { it.durationMs }
        val totalMinor = rides.sumOf { it.minorCount }
        val totalMajor = rides.sumOf { it.majorCount }
        val totalSevere = rides.sumOf { it.severeCount }
        val totalBreakers = rides.sumOf { it.speedBreakerCount }
        // Conservative estimate: speed-breaker impacts typically mimic Major (₹50) spikes
        val avoidedInr = totalBreakers * EventLabel.MAJOR.rateInr
        val avgPerKm = if (totalDistance >= 0.1) totalClaimable / totalDistance else 0.0
        val peakMag = rides.maxOfOrNull { it.peakMagnitude } ?: 0f

        val shortDateFmt = SimpleDateFormat("dd MMM", Locale.US)
        val fullDateFmt = SimpleDateFormat("dd MMM • HH:mm", Locale.US)

        // Most recent up to 10 rides shown chronologically left -> right
        val comparisonBars = rides
            .sortedBy { it.startedAtMs }
            .takeLast(10)
            .map { ride ->
                RideComparisonBar(
                    rideId = ride.rideId,
                    dateShort = shortDateFmt.format(Date(ride.startedAtMs)),
                    billInr = ride.totalBillInr,
                    billableCount = ride.billableCount,
                    distanceKm = ride.distanceKm,
                )
            }

        // Top 5 most pothole-dense routes (minimum 0.1 km avoids divide-by-zero inflation)
        val denseRoutes = rides
            .filter { it.billableCount > 0 && it.distanceKm >= 0.05 }
            .map { ride ->
                val effectiveKm = ride.distanceKm.coerceAtLeast(0.1)
                val density = ride.billableCount / effectiveKm
                RouteDensityEntry(
                    ride = ride,
                    label = fullDateFmt.format(Date(ride.startedAtMs)),
                    potholesPerKm = density,
                    totalBillInr = ride.totalBillInr,
                )
            }
            .sortedByDescending { it.potholesPerKm }
            .take(5)

        return RideStatistics(
            totalRides = rides.size,
            totalClaimableInr = totalClaimable,
            totalDistanceKm = totalDistance,
            totalDurationMs = totalDuration,
            totalMinor = totalMinor,
            totalMajor = totalMajor,
            totalSevere = totalSevere,
            totalSpeedBreakers = totalBreakers,
            estimatedFalseClaimAvoidedInr = avoidedInr,
            avgBillPerKm = avgPerKm,
            highestPeakMagnitude = peakMag,
            historicalBars = comparisonBars,
            denseRoutes = denseRoutes,
        )
    }
}
