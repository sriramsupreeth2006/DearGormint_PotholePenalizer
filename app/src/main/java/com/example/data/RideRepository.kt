package com.example.data

import android.content.Context
import com.example.data.local.RideDao
import com.example.data.local.RideEntity
import com.example.data.local.RoadEventEntity
import com.example.model.GeoTrackPoint
import com.example.model.RideSummary
import com.example.model.RoadEvent
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Local-only ride repository backed by Room (SQLite) for fast indexed queries and reactive UI updates,
 * paired with per-ride telemetry.csv and portable summary.json files under context.filesDir/rides/<rideId>/.
 */
class RideRepository(
    context: Context,
    private val rideDao: RideDao,
) {
    private val ridesRootDir = File(context.filesDir, "rides")
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val summaryAdapter = moshi.adapter(RideSummary::class.java)
    private val trackListAdapter = moshi.adapter<List<GeoTrackPoint>>(
        Types.newParameterizedType(List::class.java, GeoTrackPoint::class.java),
    )
    private val eventListAdapter = moshi.adapter<List<RoadEvent>>(
        Types.newParameterizedType(List::class.java, RoadEvent::class.java),
    )

    val allRidesFlow: Flow<List<RideSummary>> = rideDao.observeAllRides()
        .map { entities -> entities.map { it.toDomain() } }

    init {
        ridesRootDir.mkdirs()
    }

    fun createRideId(startedAtMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(startedAtMs))
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "ride_${stamp}_$suffix"
    }

    fun createReportId(startedAtMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(startedAtMs))
        val suffix = UUID.randomUUID().toString().take(4).uppercase(Locale.US)
        return "DG-$stamp-$suffix"
    }

    fun getRideDir(rideId: String): File = File(ridesRootDir, sanitizeId(rideId))

    fun getSummaryFile(rideId: String): File = File(getRideDir(rideId), SUMMARY_FILE_NAME)

    fun getCsvFile(rideId: String): File = File(getRideDir(rideId), RideCsvWriter.FILE_NAME)

    /**
     * Imports any legacy summary.json files on disk that have not yet been indexed into Room.
     */
    suspend fun migrateLegacyJsonRidesIfNeeded() = withContext(Dispatchers.IO) {
        if (!ridesRootDir.exists()) return@withContext
        val rideDirs = ridesRootDir.listFiles { f -> f.isDirectory } ?: return@withContext
        rideDirs.forEach { dir ->
            val summaryFile = File(dir, SUMMARY_FILE_NAME)
            if (!summaryFile.exists()) return@forEach
            val parsed = runCatching {
                summaryAdapter.fromJson(summaryFile.readText(Charsets.UTF_8))
            }.getOrNull() ?: return@forEach
            if (rideDao.getRideById(parsed.rideId) == null) {
                rideDao.replaceRideWithEvents(
                    ride = parsed.toEntity(),
                    events = parsed.events.map { it.toEntity(parsed.rideId) },
                )
            }
        }
    }

    suspend fun saveRideSummary(summary: RideSummary): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            // 1. Persist in Room (SQLite) transaction for fast reactive querying
            rideDao.replaceRideWithEvents(
                ride = summary.toEntity(),
                events = summary.events.map { it.toEntity(summary.rideId) },
            )
            // 2. Also write portable summary.json alongside telemetry.csv
            val dir = getRideDir(summary.rideId)
            dir.mkdirs()
            val file = File(dir, SUMMARY_FILE_NAME)
            val tmpFile = File(dir, "$SUMMARY_FILE_NAME.tmp")
            val json = summaryAdapter.toJson(summary)
            tmpFile.writeText(json, Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                file.writeText(json, Charsets.UTF_8)
                tmpFile.delete()
            }
            file
        }
    }

    suspend fun loadRide(rideId: String): RideSummary? = withContext(Dispatchers.IO) {
        val dbHit = rideDao.getRideById(rideId)
        if (dbHit != null) return@withContext dbHit.toDomain()

        // Fallback to JSON file if present and backfill Room
        val file = getSummaryFile(rideId)
        if (!file.exists()) return@withContext null
        runCatching {
            val summary = summaryAdapter.fromJson(file.readText(Charsets.UTF_8)) ?: return@runCatching null
            rideDao.replaceRideWithEvents(
                ride = summary.toEntity(),
                events = summary.events.map { it.toEntity(summary.rideId) },
            )
            summary
        }.getOrNull()
    }

    suspend fun loadAllRides(): List<RideSummary> = withContext(Dispatchers.IO) {
        migrateLegacyJsonRidesIfNeeded()
        rideDao.getAllRidesOnce().map { it.toDomain() }
    }

    suspend fun deleteRide(rideId: String): Boolean = withContext(Dispatchers.IO) {
        val rowsDeleted = rideDao.deleteRideById(rideId)
        val dir = getRideDir(rideId)
        val filesDeleted = if (dir.exists()) dir.deleteRecursively() else false
        rowsDeleted > 0 || filesDeleted
    }

    private fun RideSummary.toEntity(): RideEntity = RideEntity(
        rideId = rideId,
        reportId = reportId,
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        durationMs = durationMs,
        distanceKm = distanceKm,
        minorCount = minorCount,
        majorCount = majorCount,
        severeCount = severeCount,
        speedBreakerCount = speedBreakerCount,
        totalBillInr = totalBillInr,
        peakMagnitude = peakMagnitude,
        sampleCount = sampleCount,
        trackPointsJson = trackListAdapter.toJson(trackPoints),
        eventsJson = eventListAdapter.toJson(events),
        csvFileName = csvFileName,
    )

    private fun RideEntity.toDomain(): RideSummary = RideSummary(
        rideId = rideId,
        reportId = reportId,
        startedAtMs = startedAtMs,
        endedAtMs = endedAtMs,
        durationMs = durationMs,
        distanceKm = distanceKm,
        minorCount = minorCount,
        majorCount = majorCount,
        severeCount = severeCount,
        speedBreakerCount = speedBreakerCount,
        totalBillInr = totalBillInr,
        peakMagnitude = peakMagnitude,
        sampleCount = sampleCount,
        trackPoints = runCatching { trackListAdapter.fromJson(trackPointsJson) }.getOrNull().orEmpty(),
        events = runCatching { eventListAdapter.fromJson(eventsJson) }.getOrNull().orEmpty(),
        csvFileName = csvFileName,
    )

    private fun RoadEvent.toEntity(rideId: String): RoadEventEntity = RoadEventEntity(
        id = id,
        rideId = rideId,
        timestampMs = timestampMs,
        lat = lat,
        lng = lng,
        speedMps = speedMps,
        magnitude = magnitude,
        ax = ax,
        ay = ay,
        az = az,
        label = label.name,
        billInr = billInr,
    )

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    companion object {
        const val SUMMARY_FILE_NAME = "summary.json"
    }
}
