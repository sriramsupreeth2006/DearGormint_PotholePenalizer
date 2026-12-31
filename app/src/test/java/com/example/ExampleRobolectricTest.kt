package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.RideCsvWriter
import com.example.data.RideRepository
import com.example.data.local.RideDatabase
import com.example.domain.FeedbackCue
import com.example.model.EventLabel
import com.example.model.GeoTrackPoint
import com.example.model.RideSummary
import com.example.model.RoadEvent
import com.example.service.JoltFeedbackPlayer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: RideDatabase
    private lateinit var repo: RideRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RideRepository(context, db.rideDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Dear Gormint", appName)
    }

    @Test
    fun `room repository saves loads cascade deletes events and removes json and csv`() = runTest {
        val rideId = repo.createRideId(1700000000000L)

        // Write CSV telemetry
        val csvFile = repo.getCsvFile(rideId)
        RideCsvWriter(csvFile).use { writer ->
            writer.writeRow(
                timestampMs = 1700000001000L,
                lat = 12.9716,
                lng = 77.5946,
                speedMps = 9.5f,
                ax = 0.2f,
                ay = -0.1f,
                az = 11.4f,
                magnitude = 11.4f,
                eventLabel = EventLabel.MAJOR,
            )
        }
        assertTrue(csvFile.exists())

        val summary = RideSummary(
            rideId = rideId,
            reportId = repo.createReportId(1700000000000L),
            startedAtMs = 1700000000000L,
            endedAtMs = 1700000600000L,
            durationMs = 600_000L,
            distanceKm = 4.25,
            minorCount = 2,
            majorCount = 1,
            severeCount = 1,
            speedBreakerCount = 3,
            totalBillInr = 270,
            peakMagnitude = 16.4f,
            sampleCount = 1,
            trackPoints = listOf(
                GeoTrackPoint(1700000001000L, 12.9716, 77.5946, 9.5f),
            ),
            events = listOf(
                RoadEvent(
                    timestampMs = 1700000001000L,
                    lat = 12.9716,
                    lng = 77.5946,
                    speedMps = 9.5f,
                    magnitude = 11.4f,
                    ax = 0.2f,
                    ay = -0.1f,
                    az = 11.4f,
                    label = EventLabel.MAJOR,
                ),
            ),
        )

        val saveResult = repo.saveRideSummary(summary)
        assertTrue(saveResult.isSuccess)
        assertTrue(repo.getSummaryFile(rideId).exists())
        assertEquals(1, db.rideDao().countRides())
        assertEquals(1, db.rideDao().getEventsForRide(rideId).size)
        assertEquals(1, db.rideDao().countEventsByLabel(EventLabel.MAJOR.name))

        val loaded = repo.loadRide(rideId)
        assertNotNull(loaded)
        assertEquals(270, loaded?.totalBillInr)
        assertEquals(1, loaded?.events?.size)

        val deleted = repo.deleteRide(rideId)
        assertTrue(deleted)
        assertEquals(0, db.rideDao().countRides())
        assertEquals(0, db.rideDao().getEventsForRide(rideId).size)
        assertFalse(repo.getSummaryFile(rideId).exists())
        assertFalse(csvFile.exists())
    }

    @Test
    fun `ride repository lists rides newest first and feedback player releases safely`() = runTest {
        val older = RideSummary(
            rideId = "ride_older",
            reportId = "DG-OLD-1",
            startedAtMs = 1700000000000L,
            endedAtMs = 1700000300000L,
            durationMs = 300_000L,
            distanceKm = 2.0,
            minorCount = 1,
            majorCount = 0,
            severeCount = 0,
            speedBreakerCount = 0,
            totalBillInr = 10,
            peakMagnitude = 5.5f,
            sampleCount = 100,
            trackPoints = emptyList(),
            events = emptyList(),
        )
        val newer = older.copy(
            rideId = "ride_newer",
            reportId = "DG-NEW-2",
            startedAtMs = 1700086400000L,
            endedAtMs = 1700086700000L,
            totalBillInr = 250,
            majorCount = 1,
            severeCount = 1,
        )

        repo.saveRideSummary(older)
        repo.saveRideSummary(newer)

        val rides = repo.loadAllRides()
        assertEquals("ride_newer", rides.first().rideId)
        assertEquals("ride_older", rides.last().rideId)

        // Verify JoltFeedbackPlayer initializes and releases cleanly without throwing
        val feedbackPlayer = JoltFeedbackPlayer(context)
        feedbackPlayer.trigger(FeedbackCue.MAJOR_IMPACT, this)
        feedbackPlayer.release()

        // Clean up test files
        repo.deleteRide("ride_older")
        repo.deleteRide("ride_newer")
    }
}
