package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.createBitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.EventLabel
import com.example.model.RideSummary
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RideOsmMap(
    summary: RideSummary,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { map ->
            map.overlays.clear()

            val routePoints = summary.trackPoints.map { GeoPoint(it.lat, it.lng) }
            val validEventPoints = summary.events
                .filter { it.lat != 0.0 || it.lng != 0.0 }

            if (routePoints.size >= 2) {
                val polyline = Polyline(map).apply {
                    setPoints(routePoints)
                    outlinePaint.color = Color.rgb(30, 58, 95)
                    outlinePaint.strokeWidth = 11f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                map.overlays.add(polyline)
            }

            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

            validEventPoints.forEach { ev ->
                val color = when (ev.label) {
                    EventLabel.MINOR -> Color.rgb(217, 155, 0)
                    EventLabel.MAJOR -> Color.rgb(217, 79, 4)
                    EventLabel.SEVERE -> Color.rgb(196, 30, 34)
                    EventLabel.SPEED_BREAKER -> Color.rgb(75, 101, 115)
                    EventLabel.NONE -> return@forEach
                }
                val radiusPx = when (ev.label) {
                    EventLabel.SEVERE -> 26
                    EventLabel.MAJOR -> 22
                    EventLabel.MINOR -> 18
                    EventLabel.SPEED_BREAKER -> 14
                    EventLabel.NONE -> 14
                }
                val marker = Marker(map).apply {
                    position = GeoPoint(ev.lat, ev.lng)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCircleMarkerDrawable(context, color, radiusPx, ev.label == EventLabel.SPEED_BREAKER)
                    title = if (ev.label.isBillable) {
                        "${ev.label.displayName} • ₹${ev.billInr}"
                    } else {
                        "Speed Breaker (Filtered)"
                    }
                    snippet = String.format(
                        Locale.US,
                        "%s • %.2f m/s² • %.1f km/h\n%.5f, %.5f",
                        timeFormat.format(Date(ev.timestampMs)),
                        ev.magnitude,
                        ev.speedMps * 3.6f,
                        ev.lat,
                        ev.lng,
                    )
                }
                map.overlays.add(marker)
            }

            // Start & End markers
            if (routePoints.isNotEmpty()) {
                val startMarker = Marker(map).apply {
                    position = routePoints.first()
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCircleMarkerDrawable(context, Color.rgb(21, 128, 61), 20, false)
                    title = "Ride Start"
                }
                map.overlays.add(startMarker)
                if (routePoints.size > 1) {
                    val endMarker = Marker(map).apply {
                        position = routePoints.last()
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createCircleMarkerDrawable(context, Color.rgb(22, 24, 29), 20, false)
                        title = "Ride End"
                    }
                    map.overlays.add(endMarker)
                }
            }

            val allPoints = routePoints + validEventPoints.map { GeoPoint(it.lat, it.lng) }
            map.post {
                if (allPoints.size >= 2) {
                    val bbox = BoundingBox.fromGeoPoints(allPoints)
                    map.zoomToBoundingBox(bbox, false, 72)
                    if (map.zoomLevelDouble > 18.0) {
                        map.controller.setZoom(18.0)
                    }
                } else if (allPoints.size == 1) {
                    map.controller.setZoom(16.5)
                    map.controller.setCenter(allPoints.first())
                } else {
                    // Default view centered on India when no GPS points were recorded
                    map.controller.setZoom(5.0)
                    map.controller.setCenter(GeoPoint(20.5937, 78.9629))
                }
                map.invalidate()
            }
        },
    )
}

private fun createCircleMarkerDrawable(
    context: Context,
    fillColor: Int,
    sizePx: Int,
    mutedRing: Boolean,
): BitmapDrawable {
    val bmpSize = (sizePx * 2).coerceAtLeast(24)
    val bitmap = createBitmap(bmpSize, bmpSize)
    val canvas = Canvas(bitmap)
    val cx = bmpSize / 2f
    val cy = bmpSize / 2f
    val radius = (sizePx * 0.72f)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (mutedRing) Color.rgb(231, 239, 243) else Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius + 4f, borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
        alpha = if (mutedRing) 190 else 255
    }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    return BitmapDrawable(context.resources, bitmap)
}
