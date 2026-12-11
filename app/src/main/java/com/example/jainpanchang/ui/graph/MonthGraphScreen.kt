package com.example.jainpanchang.ui.graph

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jainpanchang.astronomy.MonthGraphData
import com.example.jainpanchang.astronomy.ObservationMode
import com.example.jainpanchang.astronomy.SunriseTithiResult
import com.example.jainpanchang.astronomy.TithiAstronomy
import com.example.jainpanchang.astronomy.TithiSample
import com.example.jainpanchang.astronomy.TithiTransition
import com.example.jainpanchang.theme.DeepSpiritualBlue
import com.example.jainpanchang.theme.SaffronGold
import com.example.jainpanchang.theme.WarmAmber
import com.example.jainpanchang.ui.PanchangViewModel
import com.example.jainpanchang.ui.main.LocationSettingsDialog
import com.example.jainpanchang.ui.main.MonthYearPickerDialog
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CoolVadPrimary = Color(0xFF3B82F6)
private val SunriseDottedColor = Color(0xFFEA580C)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MonthGraphScreen(
    onBack: () -> Unit,
    viewModel: PanchangViewModel,
    modifier: Modifier = Modifier
) {
    val location by viewModel.currentLocation.collectAsStateWithLifecycle()
    val currentMonthDate by viewModel.currentMonthDate.collectAsStateWithLifecycle()
    val observationMode by viewModel.observationMode.collectAsStateWithLifecycle()
    val monthGraphData by viewModel.monthGraphData.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val savedCustomLocations by viewModel.savedCustomLocations.collectAsStateWithLifecycle()

    var showMonthYearPicker by remember { mutableStateOf(false) }

    val monthYearFormatter = remember {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    }

    if (location == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SaffronGold)
        }
        return
    }

    val nonNullLocation = location!!

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                title = {
                    Text(
                        text = "Tithi Graph",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    Row(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(SaffronGold.copy(alpha = 0.12f))
                            .clickable { viewModel.openSettings() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Location",
                            tint = SaffronGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = nonNullLocation.cityName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SaffronGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Month/Year selector + Observation mode toggle
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.previousMonth() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Month",
                            tint = SaffronGold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMonthYearPicker = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = currentMonthDate.format(monthYearFormatter),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Month/Year",
                            tint = SaffronGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.nextMonth() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Month",
                            tint = SaffronGold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ObservationModeChip(
                        label = "Geocentric",
                        selected = observationMode == ObservationMode.GEOCENTRIC,
                        onClick = { viewModel.setObservationMode(ObservationMode.GEOCENTRIC) }
                    )
                    ObservationModeChip(
                        label = "Topocentric",
                        selected = observationMode == ObservationMode.TOPOCENTRIC,
                        onClick = { viewModel.setObservationMode(ObservationMode.TOPOCENTRIC) }
                    )
                }
            }

            // Legend
            MonthGraphLegend()

            // Graph Container
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val data = monthGraphData
                if (data == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(480.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SaffronGold)
                    }
                } else {
                    MonthTithiGraph(
                        graphData = data,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    )
                }
            }

            // Month Tithi Transitions and Udaya Tithis section
            monthGraphData?.let { data ->
                MonthTithiDetailsSection(graphData = data)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        if (isSettingsOpen) {
            LocationSettingsDialog(
                currentLocation = nonNullLocation,
                predefinedCities = viewModel.predefinedCities,
                savedCustomLocations = savedCustomLocations,
                onDismiss = { viewModel.closeSettings() },
                onSave = { newLoc -> viewModel.updateLocation(newLoc, isCustom = false) },
                onSaveCustom = { newLoc -> viewModel.updateLocation(newLoc, isCustom = true) },
                onDeleteCustomLocation = { loc -> viewModel.removeCustomLocation(loc) }
            )
        }

        if (showMonthYearPicker) {
            MonthYearPickerDialog(
                currentDate = currentMonthDate,
                onDismiss = { showMonthYearPicker = false },
                onConfirm = { month, year ->
                    viewModel.selectMonthYear(month, year)
                    showMonthYearPicker = false
                }
            )
        }
    }
}

@Composable
private fun ObservationModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = SaffronGold.copy(alpha = 0.18f),
            selectedLabelColor = SaffronGold
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = SaffronGold
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthGraphLegend(modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    val curveColor = if (isDark) Color(0xFFFBBF24) else DeepSpiritualBlue

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LegendSwatchItem(
            color = SaffronGold.copy(alpha = 0.28f),
            borderColor = SaffronGold.copy(alpha = 0.65f),
            label = "Sud (Warm)"
        )
        LegendSwatchItem(
            color = CoolVadPrimary.copy(alpha = 0.24f),
            borderColor = CoolVadPrimary.copy(alpha = 0.65f),
            label = "Vad (Cool)"
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(width = 18.dp, height = 12.dp)) {
                drawLine(
                    color = SunriseDottedColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Sunrise",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val dotColor = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
            Canvas(modifier = Modifier.size(width = 20.dp, height = 12.dp)) {
                val midY = size.height / 2f
                drawLine(
                    color = curveColor,
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawCircle(
                    color = dotColor,
                    radius = 2.8.dp.toPx(),
                    center = Offset(size.width / 2f, midY)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Hourly dot (y = E / 12°)",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun LegendSwatchItem(
    color: Color,
    borderColor: Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(12.dp),
            shape = RoundedCornerShape(3.dp),
            color = color,
            border = BorderStroke(1.dp, borderColor)
        ) {}
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        )
    }
}

/**
 * Interactive month-level Jain Tithi graph rendering 30 tithi bands (Sud 1..15 warm, Vad 1..15 cool),
 * the continuous lunar-solar elongation curve y = E / 12 deg with hourly dots and wrap breaks,
 * daily local sunrise dotted vertical lines, pinned left Y-axis labels, and horizontal scroll/zoom.
 */
@Composable
fun MonthTithiGraph(
    graphData: MonthGraphData,
    modifier: Modifier = Modifier,
    fitWholeMonth: Boolean = false
) {
    val isDark = isSystemInDarkTheme()
    val curveColor = if (isDark) Color(0xFFFBBF24) else DeepSpiritualBlue
    val textColor = MaterialTheme.colorScheme.onSurface
    val gridLineColor = textColor.copy(alpha = 0.16f)
    val minorGridColor = textColor.copy(alpha = 0.06f)
    val dayGridColor = textColor.copy(alpha = 0.14f)
    val sudVadBoundaryColor = if (isDark) Color(0xFF93C5FD).copy(alpha = 0.72f) else DeepSpiritualBlue.copy(alpha = 0.65f)

    val zoneId = remember(graphData.location.timezoneId) { graphData.location.zoneId() }
    val startInstant = remember(graphData.yearMonth, zoneId) {
        graphData.yearMonth.atDay(1).atStartOfDay(zoneId).toInstant()
    }
    val endInstant = remember(graphData.yearMonth, zoneId) {
        graphData.yearMonth.atEndOfMonth().atTime(23, 59).atZone(zoneId).toInstant()
    }
    val totalMillis = remember(startInstant, endInstant) {
        (endInstant.toEpochMilli() - startInstant.toEpochMilli()).coerceAtLeast(1L)
    }
    val tzShort = remember(zoneId, startInstant) {
        formatTimezoneShort(zoneId, startInstant)
    }

    val yLabels = remember {
        (1..30).map { TithiAstronomy.formatTithiLabel(it) }
    }
    val dayLabelFormatter = remember { DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH) }
    val dayTicks = remember(graphData.yearMonth, zoneId) {
        (1..graphData.yearMonth.lengthOfMonth()).map { day ->
            val date = graphData.yearMonth.atDay(day)
            val majorInstant = date.atStartOfDay(zoneId).toInstant()
            val minorInstants = listOf(6, 12, 18).map { hour ->
                date.atTime(hour, 0).atZone(zoneId).toInstant()
            }
            Triple(majorInstant, date.format(dayLabelFormatter), minorInstants)
        }
    }

    var zoomScale by remember(graphData.yearMonth, fitWholeMonth) {
        mutableStateOf(if (fitWholeMonth) 1f else 3f)
    }
    val horizontalScrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = modifier) {
        val containerModifier = if (constraints.hasBoundedHeight) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .height(510.dp)
        }

        Column(modifier = containerModifier) {
            if (!fitWholeMonth) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Time ($tzShort) • Pinch or scroll",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor.copy(alpha = 0.65f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZoomControlButton(
                            label = "−",
                            onClick = { zoomScale = (zoomScale / 1.4f).coerceIn(1f, 8f) }
                        )
                        ZoomControlButton(
                            label = "Fit",
                            highlighted = zoomScale <= 1.05f,
                            onClick = { zoomScale = 1f }
                        )
                        ZoomControlButton(
                            label = "+",
                            onClick = { zoomScale = (zoomScale * 1.4f).coerceIn(1f, 8f) }
                        )
                    }
                }
            }

            val yAxisWidth = 54.dp
            val xAxisHeight = 30.dp

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val viewportWidth = (maxWidth - yAxisWidth).coerceAtLeast(100.dp)
                val plotContentWidth = if (fitWholeMonth) {
                    viewportWidth
                } else {
                    (viewportWidth * zoomScale).coerceAtLeast(viewportWidth)
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    // Pinned left Y-axis column with 30 tithi labels + timezone short label in corner
                    Canvas(
                        modifier = Modifier
                            .width(yAxisWidth)
                            .fillMaxHeight()
                    ) {
                        val xAxisHeightPx = xAxisHeight.toPx()
                        val plotHeight = (size.height - xAxisHeightPx).coerceAtLeast(1f)
                        val labelStyle = TextStyle(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor.copy(alpha = 0.85f)
                        )
                        val sudLabelStyle = labelStyle.copy(color = SaffronGold)
                        val vadLabelStyle = labelStyle.copy(
                            color = if (isDark) Color(0xFF93C5FD) else DeepSpiritualBlue
                        )

                        for (k in 0 until 30) {
                            val centerY = plotHeight * (1f - (k + 0.5f) / 30f)
                            val measured = textMeasurer.measure(
                                text = yLabels[k],
                                style = if (k < 15) sudLabelStyle else vadLabelStyle
                            )
                            val textTop = (centerY - measured.size.height / 2f)
                                .coerceIn(0f, plotHeight - measured.size.height)
                            val textLeft = (size.width - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(textLeft, textTop)
                            )

                            val tickY = plotHeight * (1f - k / 30f)
                            drawLine(
                                color = if (k == 15) sudVadBoundaryColor else gridLineColor,
                                start = Offset(size.width - 4.dp.toPx(), tickY),
                                end = Offset(size.width, tickY),
                                strokeWidth = if (k == 15) 2.dp.toPx() else 0.7.dp.toPx()
                            )
                        }
                        // Top boundary tick (30)
                        drawLine(
                            color = gridLineColor,
                            start = Offset(size.width - 4.dp.toPx(), 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 0.7.dp.toPx()
                        )
                        // Right border line separating Y-axis from plot
                        drawLine(
                            color = gridLineColor,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, plotHeight),
                            strokeWidth = 1.dp.toPx()
                        )

                        // Timezone short label in bottom-left origin corner
                        val tzMeasured = textMeasurer.measure(
                            text = tzShort,
                            style = TextStyle(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        )
                        drawText(
                            textLayoutResult = tzMeasured,
                            topLeft = Offset(
                                x = ((size.width - tzMeasured.size.width) / 2f).coerceAtLeast(0f),
                                y = plotHeight + ((xAxisHeightPx - tzMeasured.size.height) / 2f).coerceAtLeast(2f)
                            )
                        )
                    }

                    // Scrollable & pinch-zoomable plot canvas
                    val scrollBoxModifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .let { base ->
                            if (fitWholeMonth) {
                                base
                            } else {
                                base
                                    .horizontalScroll(horizontalScrollState)
                                    .pointerInput(graphData.yearMonth) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            do {
                                                val event = awaitPointerEvent()
                                                val pressedCount = event.changes.count { it.pressed }
                                                if (pressedCount >= 2) {
                                                    val zoomChange = event.calculateZoom()
                                                    if (zoomChange != 1f) {
                                                        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 8f)
                                                        event.changes.forEach { it.consume() }
                                                    }
                                                }
                                            } while (event.changes.any { it.pressed })
                                        }
                                    }
                            }
                        }

                    Box(modifier = scrollBoxModifier) {
                        Canvas(
                            modifier = Modifier
                                .width(plotContentWidth)
                                .fillMaxHeight()
                        ) {
                            val xAxisHeightPx = xAxisHeight.toPx()
                            val plotHeight = (size.height - xAxisHeightPx).coerceAtLeast(1f)
                            val plotWidth = size.width

                            fun yForTithi(tithiValue: Double): Float =
                                (plotHeight * (1.0 - (tithiValue / 30.0))).toFloat()

                            fun xForInstant(instant: Instant): Float {
                                val fraction = (instant.toEpochMilli() - startInstant.toEpochMilli()).toDouble() /
                                    totalMillis.toDouble()
                                return (fraction * plotWidth).toFloat().coerceIn(0f, plotWidth)
                            }

                            // 1. Shaded 30 tithi bands (Sud warm, Vad cool)
                            for (k in 0 until 30) {
                                val topY = yForTithi((k + 1).toDouble())
                                val bottomY = yForTithi(k.toDouble())
                                val bandColor = if (k < 15) {
                                    if (k % 2 == 0) {
                                        SaffronGold.copy(alpha = if (isDark) 0.16f else 0.13f)
                                    } else {
                                        WarmAmber.copy(alpha = if (isDark) 0.08f else 0.06f)
                                    }
                                } else {
                                    if (k % 2 == 0) {
                                        CoolVadPrimary.copy(alpha = if (isDark) 0.16f else 0.11f)
                                    } else {
                                        DeepSpiritualBlue.copy(alpha = if (isDark) 0.18f else 0.055f)
                                    }
                                }
                                drawRect(
                                    color = bandColor,
                                    topLeft = Offset(0f, topY),
                                    size = Size(plotWidth, bottomY - topY)
                                )
                            }

                            // 2. Minor (06/12/18) and major (00:00) vertical ticks & gridlines
                            val xLabelStyle = TextStyle(
                                fontSize = if (fitWholeMonth) 8.sp else 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor.copy(alpha = 0.78f)
                            )
                            var lastLabelRightPx = Float.NEGATIVE_INFINITY
                            val minLabelGapPx = 2.dp.toPx()

                            for ((majorInstant, dayLabel, minorInstants) in dayTicks) {
                                val majorX = xForInstant(majorInstant)
                                drawLine(
                                    color = dayGridColor,
                                    start = Offset(majorX, 0f),
                                    end = Offset(majorX, plotHeight),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                                drawLine(
                                    color = textColor.copy(alpha = 0.45f),
                                    start = Offset(majorX, plotHeight),
                                    end = Offset(majorX, plotHeight + 6.dp.toPx()),
                                    strokeWidth = 1.dp.toPx()
                                )

                                val measured = textMeasurer.measure(text = dayLabel, style = xLabelStyle)
                                val labelLeft = majorX + 2.dp.toPx()
                                if (labelLeft >= lastLabelRightPx + minLabelGapPx &&
                                    labelLeft + measured.size.width <= plotWidth
                                ) {
                                    drawText(
                                        textLayoutResult = measured,
                                        topLeft = Offset(labelLeft, plotHeight + 7.dp.toPx())
                                    )
                                    lastLabelRightPx = labelLeft + measured.size.width
                                }

                                for (minorInstant in minorInstants) {
                                    val minorX = xForInstant(minorInstant)
                                    drawLine(
                                        color = minorGridColor,
                                        start = Offset(minorX, 0f),
                                        end = Offset(minorX, plotHeight),
                                        strokeWidth = 0.5.dp.toPx()
                                    )
                                    drawLine(
                                        color = textColor.copy(alpha = 0.25f),
                                        start = Offset(minorX, plotHeight),
                                        end = Offset(minorX, plotHeight + 3.5.dp.toPx()),
                                        strokeWidth = 0.75.dp.toPx()
                                    )
                                }
                            }

                            // 3. Horizontal integer boundary lines (0..30), heavier at 15 (Sud/Vad boundary)
                            for (k in 0..30) {
                                val lineY = yForTithi(k.toDouble())
                                val isBoundary15 = k == 15
                                drawLine(
                                    color = if (isBoundary15) sudVadBoundaryColor else gridLineColor,
                                    start = Offset(0f, lineY),
                                    end = Offset(plotWidth, lineY),
                                    strokeWidth = if (isBoundary15) 2.dp.toPx() else 0.6.dp.toPx()
                                )
                            }

                            // 4. Vertical dotted sunrise lines
                            val sunriseDash = PathEffect.dashPathEffect(
                                floatArrayOf(3.dp.toPx(), 3.dp.toPx()),
                                0f
                            )
                            val sunriseStrokeWidth = 1.25.dp.toPx()
                            for (sunriseInstant in graphData.sunriseInstants) {
                                if (sunriseInstant == null) continue
                                val sx = xForInstant(sunriseInstant)
                                drawLine(
                                    color = SunriseDottedColor.copy(alpha = 0.85f),
                                    start = Offset(sx, 0f),
                                    end = Offset(sx, plotHeight),
                                    strokeWidth = sunriseStrokeWidth,
                                    pathEffect = sunriseDash
                                )
                            }

                            // 5. Continuous elongation curve y = E / 12 deg, breaking across 360 deg wrap
                            if (graphData.samples.isNotEmpty()) {
                                val curvePath = Path()
                                var prevSample: TithiSample? = null
                                for (sample in graphData.samples) {
                                    val x = xForInstant(sample.instant)
                                    val y = yForTithi(sample.tithiValue)
                                    val prev = prevSample
                                    if (prev == null || (prev.tithiValue - sample.tithiValue) > 15.0) {
                                        curvePath.moveTo(x, y)
                                    } else {
                                        curvePath.lineTo(x, y)
                                    }
                                    prevSample = sample
                                }

                                drawPath(
                                    path = curvePath,
                                    color = curveColor,
                                    style = Stroke(
                                        width = if (fitWholeMonth) 1.2.dp.toPx() else 1.8.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )

                                // 6. Mark hourly points (isHourly == true) with small dots
                                val dotRadius = if (fitWholeMonth) 1.9.dp.toPx() else 2.5.dp.toPx()
                                val dotColor = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
                                for (sample in graphData.samples) {
                                    if (!sample.isHourly) continue
                                    drawCircle(
                                        color = dotColor,
                                        radius = dotRadius,
                                        center = Offset(xForInstant(sample.instant), yForTithi(sample.tithiValue))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomControlButton(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) SaffronGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) SaffronGold else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) SaffronGold else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MonthTithiDetailsSection(graphData: MonthGraphData) {
    var selectedTab by remember { mutableStateOf(0) }
    val zoneId = remember(graphData.location.timezoneId) { graphData.location.zoneId() }
    val transitionFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss z", Locale.ENGLISH)
    }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    }
    val sunriseFormatter = remember {
        DateTimeFormatter.ofPattern("HH:mm:ss z", Locale.ENGLISH)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = SaffronGold,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = SaffronGold
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Tithi Transitions (${graphData.transitions.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Udaya Tithis (${graphData.sunriseTithis.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PaddingValues(horizontal = 12.dp, vertical = 8.dp)),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selectedTab == 0) {
                    graphData.transitions.forEachIndexed { index, transition ->
                        TithiTransitionRow(
                            transition = transition,
                            zoneId = zoneId,
                            formatter = transitionFormatter
                        )
                        if (index < graphData.transitions.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                        }
                    }
                } else {
                    graphData.sunriseTithis.forEachIndexed { index, sunriseTithi ->
                        UdayaTithiRow(
                            result = sunriseTithi,
                            zoneId = zoneId,
                            dateFormatter = dateFormatter,
                            sunriseFormatter = sunriseFormatter
                        )
                        if (index < graphData.sunriseTithis.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TithiTransitionRow(
    transition: TithiTransition,
    zoneId: ZoneId,
    formatter: DateTimeFormatter
) {
    val fromLabel = remember(transition.fromTithi) {
        TithiAstronomy.formatTithiLabel(transition.fromTithi)
    }
    val localTime = remember(transition.instant, zoneId) {
        ZonedDateTime.ofInstant(transition.instant, zoneId).format(formatter)
    }
    val badgeColor = if (transition.toTithi <= 15) SaffronGold else CoolVadPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(badgeColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$fromLabel → ${transition.toLabel}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = localTime,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun UdayaTithiRow(
    result: SunriseTithiResult,
    zoneId: ZoneId,
    dateFormatter: DateTimeFormatter,
    sunriseFormatter: DateTimeFormatter
) {
    val dateStr = remember(result.date) { result.date.format(dateFormatter) }
    val sunriseStr = remember(result.sunriseUtc, zoneId) {
        result.sunriseUtc?.let { ZonedDateTime.ofInstant(it, zoneId).format(sunriseFormatter) }
            ?: "No sunrise (noon fallback)"
    }
    val badgeColor = if (result.tithiNumber <= 15) SaffronGold else CoolVadPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = dateStr,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Sunrise: $sunriseStr",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = result.tithiLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun formatTimezoneShort(zoneId: ZoneId, referenceInstant: Instant): String =
    DateTimeFormatter.ofPattern("zzz", Locale.ENGLISH)
        .format(ZonedDateTime.ofInstant(referenceInstant, zoneId))
