package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.DearGormintApp
import com.example.MainActivity
import com.example.R
import com.example.data.RideCsvWriter
import com.example.domain.JoltDetector
import com.example.model.EventLabel
import com.example.model.GeoTrackPoint
import com.example.model.GpsStatus
import com.example.model.LiveRideState
import com.example.model.RideSummary
import com.example.model.RoadEvent
import com.example.model.formatDuration
import com.example.model.formatInr
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private data class CsvSampleRow(
    val timestampMs: Long,
    val lat: Double,
    val lng: Double,
    val speedMps: Float,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val magnitude: Float,
    val label: EventLabel,
)

class RideTrackerService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val csvDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "RideCsvWriterThread").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private lateinit var sensorManager: SensorManager
    private var linearAccelSensor: Sensor? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var notificationManager: NotificationManager
    private lateinit var feedbackPlayer: JoltFeedbackPlayer

    private val detector = JoltDetector(
        onFeedbackCue = { cue ->
            if (::feedbackPlayer.isInitialized) {
                feedbackPlayer.trigger(cue, serviceScope)
            }
        },
    )
    private val isTrackingActive = AtomicBoolean(false)
    private var isStopping = false

    private var timerJob: Job? = null
    private var csvJob: Job? = null
    private var csvChannel: Channel<CsvSampleRow>? = null
    private var csvWriter: RideCsvWriter? = null

    private var rideId: String = ""
    private var reportId: String = ""
    private var startedAtMs: Long = 0L

    private var lastLocation: Location? = null
    private var lastLocationTimeMs: Long = 0L
    private var lastSavedTrackPoint: GeoTrackPoint? = null
    private var latestLat: Double = 0.0
    private var latestLng: Double = 0.0
    private var latestSpeedMps: Float = 0f
    private var totalDistanceKm: Double = 0.0

    private var minorCount: Int = 0
    private var majorCount: Int = 0
    private var severeCount: Int = 0
    private var speedBreakerCount: Int = 0
    private var totalBillInr: Int = 0
    private var peakMagnitude: Float = 0f
    private var sampleCount: Int = 0

    private val trackPoints = mutableListOf<GeoTrackPoint>()
    private val events = mutableListOf<RoadEvent>()
    private val dataLock = Any()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            handleNewLocation(location)
        }
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SensorManager::class.java)
        linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        notificationManager = getSystemService(NotificationManager::class.java)
        feedbackPlayer = JoltFeedbackPlayer(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingAndSave()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                if (!isTrackingActive.get()) {
                    startTracking()
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTracking() {
        if (!hasLocationPermission()) {
            RideTrackerStateHolder.update {
                it.copy(
                    isTracking = false,
                    gpsStatus = GpsStatus.IDLE,
                    errorMessage = "Location permission is required before starting a ride.",
                )
            }
            stopSelf()
            return
        }

        val app = application as DearGormintApp
        val settings = runBlocking { app.settingsRepository.getCurrentSettings() }
        detector.updateConfig(settings.detectorConfig)
        detector.reset()
        feedbackPlayer.hapticEnabled = settings.hapticFeedbackEnabled
        feedbackPlayer.audioEnabled = settings.audioFeedbackEnabled

        startedAtMs = System.currentTimeMillis()
        rideId = app.rideRepository.createRideId(startedAtMs)
        reportId = app.rideRepository.createReportId(startedAtMs)

        synchronized(dataLock) {
            lastLocation = null
            lastLocationTimeMs = 0L
            lastSavedTrackPoint = null
            latestLat = 0.0
            latestLng = 0.0
            latestSpeedMps = 0f
            totalDistanceKm = 0.0
            minorCount = 0
            majorCount = 0
            severeCount = 0
            speedBreakerCount = 0
            totalBillInr = 0
            peakMagnitude = 0f
            sampleCount = 0
            trackPoints.clear()
            events.clear()
        }

        val csvFile = app.rideRepository.getCsvFile(rideId)
        csvWriter = runCatching { RideCsvWriter(csvFile) }.getOrNull()
        startCsvConsumer()

        isTrackingActive.set(true)
        isStopping = false

        RideTrackerStateHolder.update {
            LiveRideState(
                isTracking = true,
                rideId = rideId,
                gpsStatus = GpsStatus.SEARCHING,
            )
        }

        val initialNotification = buildNotification(RideTrackerStateHolder.liveState.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        registerSensor()
        registerLocationUpdates()
        startTickerLoop()
    }

    private fun registerSensor() {
        val sensor = linearAccelSensor
        if (sensor == null) {
            RideTrackerStateHolder.update {
                it.copy(
                    errorMessage = "Linear acceleration sensor unavailable on this device. GPS route will still be logged.",
                )
            }
            return
        }
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates() {
        if (!hasLocationPermission()) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(1000L)
            .setWaitForAccurateLocation(false)
            .build()
        runCatching {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper(),
            )
        }.onFailure { err ->
            RideTrackerStateHolder.update {
                it.copy(errorMessage = "GPS updates unavailable: ${err.message}")
            }
        }
    }

    private fun handleNewLocation(location: Location) {
        val nowMs = System.currentTimeMillis()
        val speed = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else 0f
        detector.recordSpeed(nowMs, speed)

        val currentDistance: Double
        synchronized(dataLock) {
            val prev = lastLocation
            if (prev != null) {
                val segmentKm = JoltDetector.haversineDistanceKm(
                    prev.latitude,
                    prev.longitude,
                    location.latitude,
                    location.longitude,
                )
                val dtSec = ((nowMs - lastLocationTimeMs) / 1000.0).coerceAtLeast(1.0)
                val impliedSpeedMps = (segmentKm * 1000.0) / dtSec
                // Highway-safe filter: keep valid motion up to 45 m/s (~162 km/h) and ignore tiny GPS jitter (< 3m)
                if (segmentKm in 0.003..0.500 && impliedSpeedMps <= 45.0) {
                    totalDistanceKm += segmentKm
                }
            }
            lastLocation = location
            lastLocationTimeMs = nowMs
            latestLat = location.latitude
            latestLng = location.longitude
            latestSpeedMps = speed
            currentDistance = totalDistanceKm

            // Downsample trackPoints (>= 30m or >= 10s) to stay safely under SQLite 2 MB row limit on 300 km+ drives
            val prevPoint = lastSavedTrackPoint
            val shouldSavePoint = prevPoint == null ||
                (nowMs - prevPoint.timestampMs) >= 10_000L ||
                JoltDetector.haversineDistanceKm(prevPoint.lat, prevPoint.lng, location.latitude, location.longitude) >= 0.030
            if (shouldSavePoint) {
                val newPoint = GeoTrackPoint(
                    timestampMs = nowMs,
                    lat = location.latitude,
                    lng = location.longitude,
                    speedMps = speed,
                )
                trackPoints.add(newPoint)
                lastSavedTrackPoint = newPoint
                // Cap polyline at ~2,500 points by thinning older samples evenly while keeping start & end
                if (trackPoints.size > MAX_TRACK_POINTS) {
                    val thinned = ArrayList<GeoTrackPoint>(trackPoints.size / 2 + 2)
                    for (i in trackPoints.indices) {
                        if (i == 0 || i == trackPoints.lastIndex || i % 2 == 0) {
                            thinned.add(trackPoints[i])
                        }
                    }
                    trackPoints.clear()
                    trackPoints.addAll(thinned)
                }
            }
        }

        RideTrackerStateHolder.update { state ->
            state.copy(
                distanceKm = currentDistance,
                currentSpeedMps = speed,
                gpsStatus = GpsStatus.LOCKED,
                gpsAccuracyM = if (location.hasAccuracy()) location.accuracy else null,
            )
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isTrackingActive.get()) return
        if (event.sensor.type != Sensor.TYPE_LINEAR_ACCELERATION) return

        val nowMs = System.currentTimeMillis()
        val ax = event.values.getOrNull(0) ?: 0f
        val ay = event.values.getOrNull(1) ?: 0f
        val az = event.values.getOrNull(2) ?: 0f

        val lat: Double
        val lng: Double
        val speed: Float
        synchronized(dataLock) {
            lat = latestLat
            lng = latestLng
            speed = latestSpeedMps
        }

        val result = detector.processSample(
            timestampMs = nowMs,
            ax = ax,
            ay = ay,
            az = az,
            currentSpeedMps = speed,
        )

        var newMinor = 0
        var newMajor = 0
        var newSevere = 0
        var newBreakers = 0
        var newBill = 0
        var newPeak = 0f
        var newSampleCount = 0

        synchronized(dataLock) {
            sampleCount++
            if (result.magnitude > peakMagnitude) {
                peakMagnitude = result.magnitude
            }
            when (result.label) {
                EventLabel.MINOR -> {
                    minorCount++
                    totalBillInr += EventLabel.MINOR.rateInr
                    events.add(
                        RoadEvent(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedMps = speed,
                            magnitude = result.magnitude,
                            ax = ax,
                            ay = ay,
                            az = az,
                            label = EventLabel.MINOR,
                        ),
                    )
                }
                EventLabel.MAJOR -> {
                    majorCount++
                    totalBillInr += EventLabel.MAJOR.rateInr
                    events.add(
                        RoadEvent(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedMps = speed,
                            magnitude = result.magnitude,
                            ax = ax,
                            ay = ay,
                            az = az,
                            label = EventLabel.MAJOR,
                        ),
                    )
                }
                EventLabel.SEVERE -> {
                    severeCount++
                    totalBillInr += EventLabel.SEVERE.rateInr
                    events.add(
                        RoadEvent(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedMps = speed,
                            magnitude = result.magnitude,
                            ax = ax,
                            ay = ay,
                            az = az,
                            label = EventLabel.SEVERE,
                        ),
                    )
                }
                EventLabel.SPEED_BREAKER -> {
                    speedBreakerCount++
                    events.add(
                        RoadEvent(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedMps = speed,
                            magnitude = result.magnitude,
                            ax = ax,
                            ay = ay,
                            az = az,
                            label = EventLabel.SPEED_BREAKER,
                        ),
                    )
                }
                EventLabel.NONE -> Unit
            }
            newMinor = minorCount
            newMajor = majorCount
            newSevere = severeCount
            newBreakers = speedBreakerCount
            newBill = totalBillInr
            newPeak = peakMagnitude
            newSampleCount = sampleCount
        }

        // Smart CSV logging via bounded Channel (zero coroutine spam on 6-hour drives):
        // Keep full 50 Hz resolution around bumps (>= 1.5 m/s²) or events, and ~10 Hz on smooth highway cruise.
        val shouldLogCsv = result.label != EventLabel.NONE ||
            result.magnitude >= 1.5f ||
            newSampleCount % 5 == 0
        if (shouldLogCsv) {
            csvChannel?.trySend(
                CsvSampleRow(nowMs, lat, lng, speed, ax, ay, az, result.magnitude, result.label),
            )
        }

        // Throttle live UI state updates (~10 Hz) unless an event fired immediately
        if (result.label != EventLabel.NONE || newSampleCount % 5 == 0) {
            RideTrackerStateHolder.update { state ->
                state.copy(
                    currentMagnitude = result.magnitude,
                    peakMagnitude = newPeak,
                    minorCount = newMinor,
                    majorCount = newMajor,
                    severeCount = newSevere,
                    speedBreakerCount = newBreakers,
                    currentBillInr = newBill,
                    sampleCount = newSampleCount,
                    lastEventLabel = if (result.label != EventLabel.NONE) result.label else state.lastEventLabel,
                    lastEventTimestampMs = if (result.label != EventLabel.NONE) nowMs else state.lastEventTimestampMs,
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startTickerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var tick = 0
            while (isActive && isTrackingActive.get()) {
                val elapsed = System.currentTimeMillis() - startedAtMs
                RideTrackerStateHolder.update { it.copy(elapsedMs = elapsed) }
                if (tick % 2 == 0) {
                    val notification = buildNotification(RideTrackerStateHolder.liveState.value)
                    notificationManager.notify(NOTIFICATION_ID, notification)
                }
                tick++
                delay(1000L)
            }
        }
    }

    private fun stopTrackingAndSave() {
        if (isStopping) return
        isStopping = true
        isTrackingActive.set(false)

        timerJob?.cancel()
        sensorManager.unregisterListener(this)
        runCatching { fusedLocationClient.removeLocationUpdates(locationCallback) }

        val endedAtMs = System.currentTimeMillis()
        val summary = buildSummary(endedAtMs)

        serviceScope.launch {
            // Drain queued CSV rows and close writer cleanly before saving summary
            csvChannel?.close()
            csvJob?.join()
            withContext(csvDispatcher) {
                runCatching {
                    csvWriter?.close()
                    csvWriter = null
                }
            }
            csvChannel = null
            csvJob = null

            val app = application as DearGormintApp
            val savedRideId = if (summary.rideId.isNotBlank()) {
                app.rideRepository.saveRideSummary(summary).fold(
                    onSuccess = { summary.rideId },
                    onFailure = { null },
                )
            } else {
                null
            }
            RideTrackerStateHolder.resetToIdle(savedRideId = savedRideId)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startCsvConsumer() {
        csvJob?.cancel()
        csvChannel?.close()
        val channel = Channel<CsvSampleRow>(
            capacity = 512,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        csvChannel = channel
        csvJob = serviceScope.launch(csvDispatcher) {
            val writer = csvWriter ?: return@launch
            for (row in channel) {
                runCatching {
                    writer.writeRow(
                        row.timestampMs,
                        row.lat,
                        row.lng,
                        row.speedMps,
                        row.ax,
                        row.ay,
                        row.az,
                        row.magnitude,
                        row.label,
                    )
                }
            }
        }
    }

    private fun buildSummary(endedAtMs: Long): RideSummary = synchronized(dataLock) {
        RideSummary(
            rideId = rideId,
            reportId = reportId,
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            durationMs = (endedAtMs - startedAtMs).coerceAtLeast(0L),
            distanceKm = totalDistanceKm,
            minorCount = minorCount,
            majorCount = majorCount,
            severeCount = severeCount,
            speedBreakerCount = speedBreakerCount,
            totalBillInr = totalBillInr,
            peakMagnitude = peakMagnitude,
            sampleCount = sampleCount,
            trackPoints = trackPoints.toList(),
            events = events.toList(),
            csvFileName = RideCsvWriter.FILE_NAME,
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: LiveRideState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, RideTrackerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentText = String.format(
            java.util.Locale.US,
            "%s • %.2f km • %d jolts • %s",
            formatDuration(state.elapsedMs),
            state.distanceKm,
            state.totalBillableEvents,
            formatInr(state.currentBillInr),
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_gormint)
            .setContentTitle(getString(R.string.notification_title_active))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.notification_stop_action), stopPendingIntent)
            .build()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        timerJob?.cancel()
        sensorManager.unregisterListener(this)
        runCatching { fusedLocationClient.removeLocationUpdates(locationCallback) }
        if (isTrackingActive.getAndSet(false) && !isStopping) {
            // Emergency flush if OS kills the service
            runCatching {
                csvWriter?.close()
                csvWriter = null
                val summary = buildSummary(System.currentTimeMillis())
                if (summary.rideId.isNotBlank()) {
                    val app = application as DearGormintApp
                    runBlocking { app.rideRepository.saveRideSummary(summary) }
                }
            }
            RideTrackerStateHolder.resetToIdle()
        }
        csvChannel?.close()
        csvJob?.cancel()
        if (::feedbackPlayer.isInitialized) {
            feedbackPlayer.release()
        }
        csvDispatcher.close()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_RIDE"
        const val ACTION_STOP = "com.example.action.STOP_RIDE"
        private const val CHANNEL_ID = "ride_tracking_channel"
        private const val NOTIFICATION_ID = 4201
        private const val MAX_TRACK_POINTS = 2500

        fun start(context: Context) {
            val intent = Intent(context, RideTrackerService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RideTrackerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
