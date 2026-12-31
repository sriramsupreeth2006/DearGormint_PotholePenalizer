package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsNotFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppSettings
import com.example.model.EventLabel
import com.example.model.GpsStatus
import com.example.model.LiveRideState
import com.example.model.formatDuration
import com.example.model.formatInr
import com.example.service.RideTrackerService
import com.example.ui.components.AccelerometerPulseBar
import com.example.ui.components.VivoBatteryTipCard
import com.example.ui.components.VivoOisWarningBanner
import com.example.ui.theme.AsphaltInk
import com.example.ui.theme.BreakerSlate
import com.example.ui.theme.GpsEmerald
import com.example.ui.theme.GpsEmeraldDark
import com.example.ui.theme.MajorOrange
import com.example.ui.theme.MajorOrangeDark
import com.example.ui.theme.MinorAmber
import com.example.ui.theme.MinorAmberDark
import com.example.ui.theme.SevereCrimson
import com.example.ui.theme.SevereCrimsonDark
import com.example.util.ShareHelper
import java.util.Locale

@Composable
fun HomeScreen(
    liveState: LiveRideState,
    settings: AppSettings,
    onDismissVivoTip: () -> Unit,
    onDismissOisWarning: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()

    val minorColor = if (dark) MinorAmberDark else MinorAmber
    val majorColor = if (dark) MajorOrangeDark else MajorOrange
    val severeColor = if (dark) SevereCrimsonDark else SevereCrimson
    val gpsLockedColor = if (dark) GpsEmeraldDark else GpsEmerald

    var showLocationRationale by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val hasLocation = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocation) {
            RideTrackerService.start(context)
        } else {
            showLocationRationale = true
        }
    }

    fun hasLocationGrant(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationGrant(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun onStartStopClicked() {
        if (liveState.isTracking) {
            RideTrackerService.stop(context)
        } else if (hasLocationGrant() && hasNotificationGrant()) {
            RideTrackerService.start(context)
        } else if (!hasLocationGrant()) {
            showLocationRationale = true
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            icon = { Icon(Icons.Outlined.GpsFixed, contentDescription = null) },
            title = { Text(stringResource(R.string.permission_location_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.permission_location_rationale))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Text(
                            text = stringResource(R.string.permission_notification_rationale),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLocationRationale = false
                        permissionLauncher.launch(requiredPermissions)
                    },
                    modifier = Modifier.testTag("grant_permission_confirm_button"),
                ) {
                    Text(stringResource(R.string.permission_grant_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLocationRationale = false
                        ShareHelper.openAppSettings(context)
                    },
                ) {
                    Text(stringResource(R.string.permission_open_settings))
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Telemetry Banner with generated topographic road art
            TelemetryHeroHeader(
                liveState = liveState,
                presetLabel = settings.mountPreset.displayName,
                gpsLockedColor = gpsLockedColor,
            )

            // Error Notice (if sensor or location failed)
            if (liveState.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = liveState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearError) {
                            Text(stringResource(R.string.action_dismiss))
                        }
                    }
                }
            }

            // Running Claim Ledger Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (liveState.isTracking) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                ),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.ride_bill_label).uppercase(Locale.US),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LastEventChip(
                            label = liveState.lastEventLabel,
                            minorColor = minorColor,
                            majorColor = majorColor,
                            severeColor = severeColor,
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatInr(liveState.currentBillInr),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("live_bill_amount"),
                    )

                    Spacer(Modifier.height(14.dp))
                    AccelerometerPulseBar(
                        currentMagnitude = liveState.currentMagnitude,
                        minorThreshold = settings.detectorConfig.minorThreshold,
                        majorThreshold = settings.detectorConfig.majorThreshold,
                        severeThreshold = settings.detectorConfig.severeThreshold,
                        isTracking = liveState.isTracking,
                        minorColor = minorColor,
                        majorColor = majorColor,
                        severeColor = severeColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = String.format(Locale.US, "LIVE %.2f m/s²", liveState.currentMagnitude),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = String.format(Locale.US, "PEAK %.2f m/s²", liveState.peakMagnitude),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // 3 Key Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = stringResource(R.string.ride_distance_label),
                            value = String.format(Locale.US, "%.2f", liveState.distanceKm),
                            unit = "km",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.ride_duration_label),
                            value = formatDuration(liveState.elapsedMs),
                            unit = "time",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = stringResource(R.string.ride_speed_label),
                            value = String.format(Locale.US, "%.1f", liveState.currentSpeedMps * 3.6f),
                            unit = "km/h",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Severity Counters Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SeverityCountCard(
                    title = stringResource(R.string.severity_minor),
                    rate = "₹${EventLabel.MINOR.rateInr}",
                    count = liveState.minorCount,
                    accent = minorColor,
                    modifier = Modifier.weight(1f).testTag("minor_count_card"),
                )
                SeverityCountCard(
                    title = stringResource(R.string.severity_major),
                    rate = "₹${EventLabel.MAJOR.rateInr}",
                    count = liveState.majorCount,
                    accent = majorColor,
                    modifier = Modifier.weight(1f).testTag("major_count_card"),
                )
                SeverityCountCard(
                    title = stringResource(R.string.severity_severe),
                    rate = "₹${EventLabel.SEVERE.rateInr}",
                    count = liveState.severeCount,
                    accent = severeColor,
                    modifier = Modifier.weight(1f).testTag("severe_count_card"),
                )
            }

            // Speed-breaker filtered bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterAlt,
                        contentDescription = null,
                        tint = BreakerSlate,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.speed_breakers_filtered_fmt, liveState.speedBreakerCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Primary Start / Stop CTA
            val buttonColor by animateColorAsState(
                targetValue = if (liveState.isTracking) SevereCrimson else MaterialTheme.colorScheme.primary,
                label = "start_stop_bg",
            )
            Button(
                onClick = ::onStartStopClicked,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("start_stop_ride_button"),
            ) {
                Icon(
                    imageVector = if (liveState.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (liveState.isTracking) {
                        stringResource(R.string.ride_stop)
                    } else {
                        stringResource(R.string.ride_start)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // One-time Vivo T2 5G battery optimization tip
            VivoBatteryTipCard(
                visible = !settings.vivoTipDismissed,
                onOpenSettings = { ShareHelper.openAppSettings(context) },
                onDismiss = onDismissVivoTip,
            )

            // Vivo T2 5G 64MP OIS camera warning
            VivoOisWarningBanner(
                visible = !settings.oisWarningDismissed,
                onDismiss = onDismissOisWarning,
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TelemetryHeroHeader(
    liveState: LiveRideState,
    presetLabel: String,
    gpsLockedColor: Color,
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AsphaltInk),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_header_road_art_1798007640161),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().alpha(0.75f),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AsphaltInk.copy(alpha = 0.94f),
                            AsphaltInk.copy(alpha = 0.68f),
                            AsphaltInk.copy(alpha = 0.35f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = if (liveState.isTracking) SevereCrimson else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (liveState.isTracking) Color.White.copy(alpha = pulseAlpha)
                                    else Color(0xFFFFB454),
                                ),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (liveState.isTracking) {
                                stringResource(R.string.ride_live_badge)
                            } else {
                                stringResource(R.string.ride_idle_badge)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                // GPS Lock Status Pill
                val gpsIcon = when (liveState.gpsStatus) {
                    GpsStatus.LOCKED -> Icons.Outlined.GpsFixed
                    GpsStatus.SEARCHING -> Icons.Outlined.GpsNotFixed
                    GpsStatus.IDLE -> Icons.Outlined.GpsOff
                }
                val gpsText = when (liveState.gpsStatus) {
                    GpsStatus.LOCKED -> {
                        val acc = liveState.gpsAccuracyM?.toInt()
                        if (acc != null) "${stringResource(R.string.gps_locked)} ±${acc}m"
                        else stringResource(R.string.gps_locked)
                    }
                    GpsStatus.SEARCHING -> stringResource(R.string.gps_searching)
                    GpsStatus.IDLE -> stringResource(R.string.gps_off)
                }
                val gpsTint = when (liveState.gpsStatus) {
                    GpsStatus.LOCKED -> gpsLockedColor
                    GpsStatus.SEARCHING -> Color(0xFFFFB454)
                    GpsStatus.IDLE -> Color(0xFF9EA6B8)
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, gpsTint.copy(alpha = 0.45f)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = gpsIcon,
                            contentDescription = gpsText,
                            tint = gpsTint,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = gpsText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                )
                Text(
                    text = "${stringResource(R.string.app_tagline)} • $presetLabel mode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD5DCE8),
                )
            }
        }
    }
}

@Composable
private fun LastEventChip(
    label: EventLabel,
    minorColor: Color,
    majorColor: Color,
    severeColor: Color,
) {
    if (label == EventLabel.NONE) return
    val color = when (label) {
        EventLabel.MINOR -> minorColor
        EventLabel.MAJOR -> majorColor
        EventLabel.SEVERE -> severeColor
        EventLabel.SPEED_BREAKER -> BreakerSlate
        EventLabel.NONE -> Color.Transparent
    }
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Text(
            text = if (label.isBillable) "LAST: ${label.displayName.uppercase(Locale.US)} +₹${label.rateInr}"
            else "LAST: BREAKER (₹0)",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SeverityCountCard(
    title: String,
    rate: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "$rate / hit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
