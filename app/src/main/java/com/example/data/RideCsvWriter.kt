package com.example.data

import com.example.model.EventLabel
import java.io.BufferedWriter
import java.io.Closeable
import java.io.File
import java.io.FileWriter
import java.util.Locale

/**
 * Streams raw ~50 Hz linear acceleration and GPS telemetry directly to a per-ride CSV file.
 */
class RideCsvWriter(
    val file: File,
) : Closeable {
    private val writer: BufferedWriter
    private var rowsSinceFlush = 0

    init {
        file.parentFile?.mkdirs()
        writer = BufferedWriter(FileWriter(file, false), 16 * 1024)
        writer.write(CSV_HEADER)
        writer.newLine()
    }

    @Synchronized
    fun writeRow(
        timestampMs: Long,
        lat: Double,
        lng: Double,
        speedMps: Float,
        ax: Float,
        ay: Float,
        az: Float,
        magnitude: Float,
        eventLabel: EventLabel,
    ) {
        val line = String.format(
            Locale.US,
            "%d,%.6f,%.6f,%.3f,%.4f,%.4f,%.4f,%.4f,%s",
            timestampMs,
            lat,
            lng,
            speedMps,
            ax,
            ay,
            az,
            magnitude,
            eventLabel.csvValue,
        )
        writer.write(line)
        writer.newLine()
        rowsSinceFlush++
        // Flush periodically (~1 second at 50 Hz) so data survives sudden OEM kills
        if (rowsSinceFlush >= 50) {
            writer.flush()
            rowsSinceFlush = 0
        }
    }

    @Synchronized
    fun flush() {
        writer.flush()
        rowsSinceFlush = 0
    }

    @Synchronized
    override fun close() {
        runCatching {
            writer.flush()
            writer.close()
        }
    }

    companion object {
        const val FILE_NAME = "telemetry.csv"
        const val CSV_HEADER = "timestamp_ms,lat,lng,speed_mps,ax,ay,az,magnitude,event_label"
    }
}
