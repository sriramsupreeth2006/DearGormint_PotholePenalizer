package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "rides",
    indices = [Index(value = ["startedAtMs"])],
)
data class RideEntity(
    @PrimaryKey val rideId: String,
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
    val trackPointsJson: String,
    val eventsJson: String,
    val csvFileName: String,
)

@Entity(
    tableName = "road_events",
    foreignKeys = [
        ForeignKey(
            entity = RideEntity::class,
            parentColumns = ["rideId"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["rideId"]),
        Index(value = ["label"]),
    ],
)
data class RoadEventEntity(
    @PrimaryKey val id: String,
    val rideId: String,
    val timestampMs: Long,
    val lat: Double,
    val lng: Double,
    val speedMps: Float,
    val magnitude: Float,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val label: String,
    val billInr: Int,
)

@Dao
interface RideDao {
    @Query("SELECT * FROM rides ORDER BY startedAtMs DESC")
    fun observeAllRides(): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides ORDER BY startedAtMs DESC")
    suspend fun getAllRidesOnce(): List<RideEntity>

    @Query("SELECT * FROM rides WHERE rideId = :rideId LIMIT 1")
    suspend fun getRideById(rideId: String): RideEntity?

    @Query("SELECT COUNT(*) FROM rides")
    suspend fun countRides(): Int

    @Query("SELECT * FROM road_events WHERE rideId = :rideId ORDER BY timestampMs ASC")
    suspend fun getEventsForRide(rideId: String): List<RoadEventEntity>

    @Query("SELECT COUNT(*) FROM road_events WHERE label = :label")
    suspend fun countEventsByLabel(label: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRide(ride: RideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<RoadEventEntity>)

    @Query("DELETE FROM road_events WHERE rideId = :rideId")
    suspend fun deleteEventsForRide(rideId: String)

    @Query("DELETE FROM rides WHERE rideId = :rideId")
    suspend fun deleteRideById(rideId: String): Int

    @Transaction
    suspend fun replaceRideWithEvents(ride: RideEntity, events: List<RoadEventEntity>) {
        upsertRide(ride)
        deleteEventsForRide(ride.rideId)
        if (events.isNotEmpty()) {
            insertEvents(events)
        }
    }
}

@Database(
    entities = [RideEntity::class, RoadEventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class RideDatabase : RoomDatabase() {
    abstract fun rideDao(): RideDao

    companion object {
        private const val DB_NAME = "dear_gormint.db"

        @Volatile
        private var instance: RideDatabase? = null

        fun getInstance(context: Context): RideDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RideDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
