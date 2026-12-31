package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.RideComparisonBar
import com.example.domain.RideStatistics
import com.example.domain.RideStatisticsCalculator
import com.example.domain.RouteDensityEntry
import com.example.model.RideSummary
import com.example.model.formatDuration
import com.example.model.formatInr
import com.example.ui.theme.BreakerSlate
import com.example.ui.theme.GpsEmerald
import com.example.ui.theme.GpsEmeraldDark
import com.example.ui.theme.MajorOrange
import com.example.ui.theme.MajorOrangeDark
import com.example.ui.theme.MinorAmber
import com.example.ui.theme.MinorAmberDark
import com.example.ui.theme.SevereCrimson
import com.example.ui.theme.SevereCrimsonDark
import java.util.Locale

@Composable
fun StatisticsScreen(
    rides: List<RideSummary>,
    onRideSelected: (RideSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stats = remember(rides) { RideStatisticsCalculator.compute(rides) }
    val dark = isSystemInDarkTheme()
    val minorColor = if (dark) MinorAmberDark else MinorAmber
    val majorColor = if (dark) MajorOrangeDark else MajorOrange
    val severeColor = if (dark) SevereCrimsonDark else SevereCrimson
    val savedColor = if (dark) GpsEmeraldDark else GpsEmerald

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.stats_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (stats.totalRides == 0) {
                EmptyStatsCard()
            } else {
                CumulativeHeroCard(stats = stats, savedColor = savedColor)
                SeverityDonutCard(
                    stats = stats,
                    minorColor = minorColor,
                    majorColor = majorColor,
                    severeColor = severeColor,
                )
                HistoricalComparisonCard(
                    bars = stats.historicalBars,
                    onBarClick = { rideId ->
                        rides.firstOrNull { it.rideId == rideId }?.let(onRideSelected)
                    },
                )
                DenseRoutesCard(
                    routes = stats.denseRoutes,
                    minorColor = minorColor,
                    majorColor = majorColor,
                    severeColor = severeColor,
                    onRouteClick = { onRideSelected(it.ride) },
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EmptyStatsCard() {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().testTag("stats_empty_state"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_rides_1798007644210),
                contentDescription = stringResource(R.string.stats_empty_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.stats_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.stats_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CumulativeHeroCard(
    stats: RideStatistics,
    savedColor: Color,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondary,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth().testTag("stats_hero_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.stats_total_claimable).uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f),
                    )
                    Text(
                        text = formatInr(stats.totalClaimableInr),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("stats_total_claimable_value"),
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "AVG / KM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.72f),
                        )
                        Text(
                            text = formatInr(stats.avgBillPerKm.toInt()),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Secondary metrics strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniHeroStat("Rides", stats.totalRides.toString(), Modifier.weight(1f))
                MiniHeroStat("Distance", String.format(Locale.US, "%.1f km", stats.totalDistanceKm), Modifier.weight(1f))
                MiniHeroStat("Time", formatDuration(stats.totalDurationMs), Modifier.weight(1f))
            }

            // Speed-breaker savings highlight
            Surface(
                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = savedColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.stats_breaker_saved)}: ~${formatInr(stats.estimatedFalseClaimAvoidedInr)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${stats.totalSpeedBreakers} filtered",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniHeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.72f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SeverityDonutCard(
    stats: RideStatistics,
    minorColor: Color,
    majorColor: Color,
    severeColor: Color,
) {
    val totalAllEvents = (stats.totalMinor + stats.totalMajor + stats.totalSevere + stats.totalSpeedBreakers)
        .coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.stats_severity_mix),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(136.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        val strokeWidth = 24f
                        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        val segments = listOf(
                            stats.totalMinor.toFloat() to minorColor,
                            stats.totalMajor.toFloat() to majorColor,
                            stats.totalSevere.toFloat() to severeColor,
                            stats.totalSpeedBreakers.toFloat() to BreakerSlate,
                        ).filter { it.first > 0f }

                        if (segments.isEmpty()) {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                        } else {
                            var startAngle = -90f
                            val gap = if (segments.size > 1) 3f else 0f
                            segments.forEach { (value, color) ->
                                val sweep = (value / totalAllEvents) * 360f
                                drawArc(
                                    color = color,
                                    startAngle = startAngle + gap / 2f,
                                    sweepAngle = (sweep - gap).coerceAtLeast(1.5f),
                                    useCenter = false,
                                    style = stroke,
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stats.totalBillablePotholes.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "BILLABLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.width(18.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    DonutLegendRow("Minor", stats.totalMinor, formatInr(stats.totalMinor * 10), minorColor)
                    DonutLegendRow("Major", stats.totalMajor, formatInr(stats.totalMajor * 50), majorColor)
                    DonutLegendRow("Severe", stats.totalSevere, formatInr(stats.totalSevere * 200), severeColor)
                    DonutLegendRow("Breakers", stats.totalSpeedBreakers, "₹0", BreakerSlate)
                }
            }
        }
    }
}

@Composable
private fun DonutLegendRow(label: String, count: Int, amount: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 10.dp),
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun HistoricalComparisonCard(
    bars: List<RideComparisonBar>,
    onBarClick: (String) -> Unit,
) {
    val maxBill = remember(bars) { (bars.maxOfOrNull { it.billInr } ?: 0).coerceAtLeast(100) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stats_historical_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(R.string.stats_historical_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Peak ${formatInr(maxBill)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor,
                )
            }

            Spacer(Modifier.height(16.dp))

            Canvas(modifier = Modifier.fillMaxWidth().height(165.dp)) {
                val chartHeight = size.height
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                // 3 reference grid lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = chartHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5f,
                        pathEffect = if (frac == 1f) null else dashEffect,
                    )
                }

                if (bars.isNotEmpty()) {
                    val slotWidth = size.width / bars.size
                    val barWidth = (slotWidth * 0.56f).coerceIn(14f, 44f)
                    bars.forEachIndexed { idx, bar ->
                        val ratio = (bar.billInr.toFloat() / maxBill.toFloat()).coerceIn(0f, 1f)
                        val barHeight = (ratio * (chartHeight - 10f)).coerceAtLeast(if (bar.billInr > 0) 8f else 3f)
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = chartHeight - barHeight
                        val isPeak = bar.billInr == maxBill && maxBill > 0

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = if (isPeak) listOf(primaryColor, primaryColor.copy(alpha = 0.72f))
                                else listOf(secondaryColor, secondaryColor.copy(alpha = 0.68f)),
                            ),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // X-axis date labels + clickable ride targets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                bars.forEach { bar ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onBarClick(bar.rideId) }
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = if (bars.size <= 6) bar.dateShort else bar.dateShort.take(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = "${bar.billableCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                text = "Tap any column to open that ride's map. Numbers show billable pothole count.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun DenseRoutesCard(
    routes: List<RouteDensityEntry>,
    minorColor: Color,
    majorColor: Color,
    severeColor: Color,
    onRouteClick: (RouteDensityEntry) -> Unit,
) {
    val maxDensity = remember(routes) { (routes.maxOfOrNull { it.potholesPerKm } ?: 1.0).coerceAtLeast(1.0) }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.stats_dense_routes_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.stats_dense_routes_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (routes.isEmpty()) {
                Text(
                    text = "No routes with measurable pothole density yet (requires at least 50m GPS track and 1 billable jolt).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                routes.forEachIndexed { index, entry ->
                    val frac = (entry.potholesPerKm / maxDensity).toFloat().coerceIn(0.05f, 1f)
                    val barColor = when {
                        entry.potholesPerKm >= 8.0 -> severeColor
                        entry.potholesPerKm >= 3.5 -> majorColor
                        else -> minorColor
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onRouteClick(entry) }
                            .testTag("dense_route_row_$index"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(28.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.2f km • %d jolts • %s",
                                            entry.ride.distanceKm,
                                            entry.ride.billableCount,
                                            formatInr(entry.totalBillInr),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = String.format(Locale.US, "%.1f/km", entry.potholesPerKm),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = "Open ride summary",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(color = trackColor, cornerRadius = corner)
                                drawRoundRect(
                                    color = barColor,
                                    size = Size(size.width * frac, size.height),
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
