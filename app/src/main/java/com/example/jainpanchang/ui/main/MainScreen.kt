package com.example.jainpanchang.ui.main

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.example.jainpanchang.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.example.jainpanchang.MonthGraph
import com.example.jainpanchang.data.TithiCalculationMode
import com.example.jainpanchang.data.UserLocation
import com.example.jainpanchang.data.DayDetails
import com.example.jainpanchang.theme.DeepSpiritualBlue
import com.example.jainpanchang.theme.SaffronGold
import com.example.jainpanchang.theme.WarmAmber
import com.example.jainpanchang.ui.PanchangViewModel
import com.example.jainpanchang.ui.CalendarDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PanchangViewModel = viewModel()
) {
    val location by viewModel.currentLocation.collectAsStateWithLifecycle()
    val currentMonthDate by viewModel.currentMonthDate.collectAsStateWithLifecycle()
    val calendarDays by viewModel.calendarDays.collectAsStateWithLifecycle()
    val selectedDayDetails by viewModel.selectedDayDetails.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val savedCustomLocations by viewModel.savedCustomLocations.collectAsStateWithLifecycle()
    val tithiCalculationMode by viewModel.tithiCalculationMode.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshForCurrentTime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (location == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SaffronGold)
        }
        return
    }

    val nonNullLocation = location!!

    var showBottomSheet by remember { mutableStateOf(false) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val monthYearFormatter = remember {
        DateTimeFormatter.ofPattern("MMMM yyyy")
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Jain Panchang",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.openSettings() }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = SaffronGold
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            SaffronGold.copy(alpha = 0.05f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Location Bar
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(SaffronGold.copy(alpha = 0.1f))
                        .clickable { viewModel.openSettings() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        tint = SaffronGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${nonNullLocation.cityName} (${String.format("%.3f", nonNullLocation.latitude)}, ${String.format("%.3f", nonNullLocation.longitude)})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SaffronGold
                    )
                    if (tithiCalculationMode == TithiCalculationMode.BE_TITHI) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SaffronGold.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Be-Tithi",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SaffronGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Monthly Navigation Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.previousMonth() },
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .shadow(2.dp, shape = RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowLeft,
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
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Month/Year",
                            tint = SaffronGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            onClick = { viewModel.jumpToToday() },
                            colors = ButtonDefaults.textButtonColors(contentColor = SaffronGold)
                        ) {
                            Text("Today", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        IconButton(
                            onClick = { viewModel.nextMonth() },
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .shadow(2.dp, shape = RoundedCornerShape(10.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowRight,
                                contentDescription = "Next Month",
                                tint = SaffronGold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Weekday Header
                val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    weekdays.forEach { day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }

                // Calendar Grid
                if (calendarDays.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(calendarDays) { day ->
                            CalendarCell(
                                day = day,
                                onClick = {
                                    viewModel.selectDate(day.date)
                                    showBottomSheet = true
                                }
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SaffronGold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onItemClick(MonthGraph) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaffronGold,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Show graph",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }

            // Location & Calculation Mode Settings Dialog
            if (isSettingsOpen) {
                LocationSettingsDialog(
                    currentLocation = nonNullLocation,
                    predefinedCities = viewModel.predefinedCities,
                    savedCustomLocations = savedCustomLocations,
                    tithiCalculationMode = tithiCalculationMode,
                    onTithiModeChange = { mode -> viewModel.updateTithiCalculationMode(mode) },
                    onDismiss = { viewModel.closeSettings() },
                    onSave = { newLoc -> viewModel.updateLocation(newLoc, isCustom = false) },
                    onSaveCustom = { newLoc -> viewModel.updateLocation(newLoc, isCustom = true) },
                    onDeleteCustomLocation = { loc -> viewModel.removeCustomLocation(loc) }
                )
            }

            // Daily Details Bottom Sheet
            if (showBottomSheet && selectedDayDetails != null) {
                DailyDetailsSheet(
                    dayDetails = selectedDayDetails!!,
                    onDismiss = { showBottomSheet = false }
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
}

@Composable
fun CalendarCell(
    day: CalendarDay,
    onClick: () -> Unit
) {
    val cellBg = when {
        day.isToday -> SaffronGold.copy(alpha = 0.15f)
        day.isHighlightedTithi && day.isCurrentMonth -> WarmAmber.copy(alpha = 0.1f)
        else -> Color.Transparent
    }

    val cellBorder = when {
        day.isToday -> BorderStroke(2.dp, SaffronGold)
        day.isHighlightedTithi && day.isCurrentMonth -> BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f))
        else -> null
    }

    val contentAlpha = if (day.isCurrentMonth) 1.0f else 0.35f
    val textColor = when {
        day.isToday -> SaffronGold
        day.isHighlightedTithi && day.isCurrentMonth -> WarmAmber
        else -> MaterialTheme.colorScheme.onBackground
    }

    // Tithi parts extraction
    // jainTithi string format is "Month Paksha Tithi" e.g., "Jeth Sud 5", "Kartak Vad Poonam"
    val tithiDisplay = remember(day.tithiString) {
        val parts = day.tithiString.split(" ")
        if (parts.size >= 3) {
            Triple(parts[0], parts[1], parts[2]) // Month, Paksha, TithiNo
        } else {
            Triple("", "", day.tithiString)
        }
    }

    Card(
        modifier = Modifier
            .aspectRatio(0.8f) // Slightly taller to fit all elements elegantly
            .padding(1.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = cellBg),
        border = cellBorder
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(1.dp)
        ) {
            // Top Row: Tithi (Left) and Paksha (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Center: Panchang Tithi number/name
                Text(
                    text = tithiDisplay.third,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = (if (day.isHighlightedTithi && day.isCurrentMonth) SaffronGold else textColor).copy(alpha = contentAlpha),
                    textAlign = TextAlign.Center
                )

                // Lower half / Bottom center: Paksha (Sud / Vad)
                if (tithiDisplay.second.isNotEmpty()) {
                    Text(
                        text = " ${tithiDisplay.second}",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor.copy(alpha = contentAlpha * 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Gregorian day + optional Parva star
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = day.date.dayOfMonth.toString(),
                    fontSize = 14.sp,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                    color = textColor.copy(alpha = contentAlpha)
                )
                if (day.isHighlightedTithi && day.isCurrentMonth) {
                    Spacer(modifier = Modifier.width(1.dp))
                    Text(
                        text = "★",
                        fontSize = 8.sp,
                        color = SaffronGold
                    )
                }
            }

            // Bottom stack: optional Be-Tithi / Vriddhi secondary indicator + Panchang Month
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.dp)
            ) {
                if (day.secondaryTithiLabel != null) {
                    val badgeText = remember(day.isVriddhiSecondDay, day.secondaryTithiLabel) {
                        if (day.isVriddhiSecondDay) {
                            "Vriddhi"
                        } else {
                            val compact = day.secondaryTithiLabel
                                .replace("Sud ", "")
                                .replace("Vad ", "")
                                .trim()
                            "+$compact"
                        }
                    }
                    Text(
                        text = badgeText,
                        fontSize = 5.5.sp,
                        lineHeight = 6.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = (if (day.isVriddhiSecondDay) {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                        } else {
                            SaffronGold
                        }).copy(alpha = contentAlpha),
                        maxLines = 1
                    )
                }
                if (tithiDisplay.first.isNotEmpty()) {
                    Text(
                        text = tithiDisplay.first,
                        fontSize = 6.5.sp,
                        lineHeight = 7.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor.copy(alpha = contentAlpha * 0.7f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MonthYearPickerDialog(
    currentDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (month: Int, year: Int) -> Unit
) {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    val years = (1950..2100).toList()

    var selectedMonth by remember { mutableStateOf(currentDate.monthValue) }
    var selectedYear by remember { mutableStateOf(currentDate.year) }

    val monthListState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, selectedMonth - 3))
    val yearListState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, (selectedYear - 1950) - 3))

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .shadow(8.dp, shape = RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Select Month & Year",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepSpiritualBlue
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Month Selector
                    LazyColumn(
                        state = monthListState,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(months.size) { index ->
                            val monthNum = index + 1
                            val isSelected = selectedMonth == monthNum
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedMonth = monthNum }
                                    .background(if (isSelected) SaffronGold.copy(alpha = 0.2f) else Color.Transparent)
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = months[index],
                                    color = if (isSelected) SaffronGold else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    // Year Selector
                    LazyColumn(
                        state = yearListState,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(years.size) { index ->
                            val year = years[index]
                            val isSelected = selectedYear == year
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedYear = year }
                                    .background(if (isSelected) SaffronGold.copy(alpha = 0.2f) else Color.Transparent)
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = year.toString(),
                                    color = if (isSelected) SaffronGold else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedMonth, selectedYear) },
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("OK")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyDetailsSheet(
    dayDetails: DayDetails,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        DailyDetailsContent(
            dayDetails = dayDetails,
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

@Composable
internal fun DailyDetailsContent(
    dayDetails: DayDetails,
    modifier: Modifier = Modifier
) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Title Date
            Text(
                text = dayDetails.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Vikram Samvat ${dayDetails.vsYear} • ${dayDetails.jainTithi}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SaffronGold
            )

            if (dayDetails.calculationMode == TithiCalculationMode.BE_TITHI) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dayDetails.calculationMode.displayName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            // Be-Tithi / Vriddhi observance note card
            val hasBeTithiMeta = dayDetails.secondaryTithiLabel != null ||
                dayDetails.observanceNote != null ||
                (dayDetails.originalUdayaTithi != null && dayDetails.originalUdayaTithi != dayDetails.jainTithi)
            if (hasBeTithiMeta) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (dayDetails.secondaryTithiLabel != null) {
                            Text(
                                text = if (dayDetails.isVriddhiSecondDay) {
                                    dayDetails.secondaryTithiLabel
                                } else {
                                    "Secondary Tithi: ${dayDetails.secondaryTithiLabel}"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dayDetails.isVriddhiSecondDay) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                } else {
                                    SaffronGold
                                }
                            )
                        }
                        if (dayDetails.observanceNote != null) {
                            Text(
                                text = dayDetails.observanceNote,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                            )
                        }
                        if (dayDetails.originalUdayaTithi != null &&
                            dayDetails.originalUdayaTithi != dayDetails.jainTithi
                        ) {
                            Text(
                                text = "Standard Udaya: ${dayDetails.originalUdayaTithi}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                            )
                        }
                    }
                }
            }

            // Auspicious Highlight Warning / Banner
            if (dayDetails.isHighlightedTithi) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarmAmber.copy(alpha = 0.15f)),
                    border = BorderStroke(1.dp, WarmAmber),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "★",
                            fontSize = 16.sp,
                            color = SaffronGold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Auspicious Parva Day: Strict observation of vows, self-control, and religious study recommended.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SaffronGold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Sunrise & Sunset card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SolarTimeColumn(title = "Sunrise", time = dayDetails.sunrise, icon = painterResource(R.drawable.ic_sunrise), iconColor = SaffronGold)
                    SolarTimeColumn(title = "Sunset", time = dayDetails.sunset, icon = painterResource(R.drawable.ic_sunset), iconColor = DeepSpiritualBlue)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Solar dynamic Jain times: Navkarshi, Porshi, Sadh Porshi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JainTimeCard(modifier = Modifier.weight(1f), title = "Navkarshi", time = dayDetails.navkarshi)
                JainTimeCard(modifier = Modifier.weight(1f), title = "Porshi", time = dayDetails.porshi)
                JainTimeCard(modifier = Modifier.weight(1f), title = "Sadh Porshi", time = dayDetails.sadhPorshi)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Choghadiya Section Header
            Text(
                text = "CHOGHADIYA TIMELINE",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                letterSpacing = 1.5.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )

            // Day / Night Tabs
            var selectedTab by remember(dayDetails.date, dayDetails.nightChoghadiyas.any { it.isCurrent }) {
                mutableStateOf(if (dayDetails.nightChoghadiyas.any { it.isCurrent }) 1 else 0)
            }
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
                    text = { Text("Day Choghadiya", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Night Choghadiya", fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val activeChoghadiyas = if (selectedTab == 0) dayDetails.dayChoghadiyas else dayDetails.nightChoghadiyas

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                activeChoghadiyas.forEachIndexed { index, slot ->
                    ChoghadiyaSlotRow(index = index + 1, slot = slot)
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
}

@Composable
fun SolarTimeColumn(
    title: String,
    time: String,
    icon: Painter,
    iconColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = time, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun JainTimeCard(
    modifier: Modifier = Modifier,
    title: String,
    time: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = time, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SaffronGold)
        }
    }
}

@Composable
fun ChoghadiyaTimeSlot(
    name: String,
    startTime: String,
    endTime: String,
    type: com.example.jainpanchang.data.ChoghadiyaType,
    isCurrent: Boolean = false
) {
    // Left empty or unused if using ChoghadiyaSlotRow directly
}

@Composable
fun ChoghadiyaSlotRow(
    index: Int,
    slot: com.example.jainpanchang.data.ChoghadiyaTimeSlot
) {
    val type = slot.type
    val slotColor = Color(type.colorHex)
    val isCurrent = slot.isCurrent

    val rowBackground = if (isCurrent) slotColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    val rowBorder = if (isCurrent) BorderStroke(1.5.dp, slotColor) else null

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = rowBackground),
        border = rowBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(slotColor, shape = androidx.compose.foundation.shape.CircleShape)
                    )
                } else {
                    Text(
                        text = "$index",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1.5f)) {
                Text(
                    text = slot.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = slotColor
                )
                Text(
                    text = type.nature,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(2f)) {
                Text(
                    text = "${slot.startTime} - ${slot.endTime}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isCurrent) {
                    Text(
                        text = "ACTIVE NOW",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = slotColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSettingsDialog(
    currentLocation: UserLocation,
    predefinedCities: List<UserLocation>,
    savedCustomLocations: List<UserLocation> = emptyList(),
    tithiCalculationMode: TithiCalculationMode = TithiCalculationMode.UDAYA,
    onTithiModeChange: (TithiCalculationMode) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (UserLocation) -> Unit,
    onSaveCustom: (UserLocation) -> Unit = onSave,
    onDeleteCustomLocation: (UserLocation) -> Unit = {}
) {
    val isCurrentCustom = remember(currentLocation, predefinedCities) {
        predefinedCities.none { it.cityName == currentLocation.cityName }
    }
    var isCustomMode by remember { mutableStateOf(false) }
    var selectedCity by remember { mutableStateOf<UserLocation?>(null) }

    var customName by remember { mutableStateOf(if (isCurrentCustom) currentLocation.cityName else "") }
    var customLat by remember { mutableStateOf(if (isCurrentCustom) currentLocation.latitude.toString() else "") }
    var customLng by remember { mutableStateOf(if (isCurrentCustom) currentLocation.longitude.toString() else "") }
    var customTimezone by remember { mutableStateOf(if (isCurrentCustom) currentLocation.timezone else "Asia/Kolkata") }

    var searchFilter by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .shadow(8.dp, shape = RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .heightIn(max = 600.dp)
            ) {
                Text(
                    text = "Settings",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepSpiritualBlue
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Calendar Calculation Mode Toggle (Ek-Tithi vs Be-Tithi)
                Text(
                    text = "CALENDAR CALCULATION MODE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                TithiModeToggleRow(
                    selectedMode = tithiCalculationMode,
                    onSelectMode = onTithiModeChange
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${tithiCalculationMode.displayName} — ${tithiCalculationMode.description}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "LOCATION",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(6.dp))

                TabRow(
                    selectedTabIndex = if (isCustomMode) 1 else 0,
                    containerColor = Color.Transparent,
                    contentColor = SaffronGold,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[if (isCustomMode) 1 else 0]),
                            color = SaffronGold
                        )
                    }
                ) {
                    Tab(
                        selected = !isCustomMode,
                        onClick = { isCustomMode = false },
                        text = { Text("Search Cities", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = isCustomMode,
                        onClick = { isCustomMode = true },
                        text = { Text("Custom Coordinates", fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (!isCustomMode) {
                        Column {
                            OutlinedTextField(
                                value = searchFilter,
                                onValueChange = { searchFilter = it },
                                placeholder = { Text("Search major cities...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SaffronGold,
                                    focusedLabelColor = SaffronGold
                                )
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            val filteredCustomCities = remember(searchFilter, savedCustomLocations) {
                                if (searchFilter.isBlank()) savedCustomLocations
                                else savedCustomLocations.filter { it.cityName.contains(searchFilter, ignoreCase = true) }
                            }
                            val filteredCities = remember(searchFilter, predefinedCities) {
                                if (searchFilter.isBlank()) predefinedCities
                                else predefinedCities.filter { it.cityName.contains(searchFilter, ignoreCase = true) }
                            }

                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                if (filteredCustomCities.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Saved Locations",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SaffronGold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(filteredCustomCities) { city ->
                                        val isSelected = selectedCity?.cityName == city.cityName ||
                                                (selectedCity == null && currentLocation.cityName == city.cityName)
                                        LocationCityRow(
                                            city = city,
                                            isSelected = isSelected,
                                            onSelect = { selectedCity = city },
                                            onDelete = {
                                                if (selectedCity == city) selectedCity = null
                                                onDeleteCustomLocation(city)
                                            }
                                        )
                                    }
                                    item {
                                        Text(
                                            text = "Cities",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Gray,
                                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                                items(filteredCities) { city ->
                                    val isSelected = selectedCity?.cityName == city.cityName ||
                                            (selectedCity == null && currentLocation.cityName == city.cityName)
                                    LocationCityRow(
                                        city = city,
                                        isSelected = isSelected,
                                        onSelect = { selectedCity = city }
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            OutlinedTextField(
                                value = customName,
                                onValueChange = { customName = it },
                                label = { Text("City Name") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SaffronGold, focusedLabelColor = SaffronGold)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = customLat,
                                onValueChange = { customLat = it },
                                label = { Text("Latitude (e.g. 19.076)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SaffronGold, focusedLabelColor = SaffronGold)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = customLng,
                                onValueChange = { customLng = it },
                                label = { Text("Longitude (e.g. 72.877)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SaffronGold, focusedLabelColor = SaffronGold)
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = customTimezone,
                                onValueChange = { customTimezone = it },
                                label = { Text("Timezone ID (e.g. Asia/Kolkata)") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SaffronGold, focusedLabelColor = SaffronGold)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isCustomMode) {
                                val latVal = customLat.toDoubleOrNull()
                                val lngVal = customLng.toDoubleOrNull()
                                val name = customName.trim()
                                val tz = customTimezone.trim()

                                if (name.isNotEmpty() && latVal != null && lngVal != null &&
                                    latVal in -90.0..90.0 && lngVal in -180.0..180.0 &&
                                    TimeZone.getAvailableIDs().contains(tz)
                                ) {
                                    onSaveCustom(UserLocation(name, latVal, lngVal, tz))
                                }
                            } else {
                                val finalCity = selectedCity
                                    ?: (savedCustomLocations + predefinedCities).firstOrNull { it.cityName == currentLocation.cityName }
                                    ?: currentLocation
                                onSave(finalCity)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                        shape = RoundedCornerShape(12.dp),
                        enabled = if (isCustomMode) {
                            customName.isNotBlank() &&
                                    customLat.toDoubleOrNull() != null &&
                                    customLng.toDoubleOrNull() != null &&
                                    (customLat.toDoubleOrNull() ?: -999.0) in -90.0..90.0 &&
                                    (customLng.toDoubleOrNull() ?: -999.0) in -180.0..180.0 &&
                                    TimeZone.getAvailableIDs().contains(customTimezone.trim())
                        } else {
                            true
                        }
                    ) {
                        Text("Save Location")
                    }
                }
            }
        }
    }
}

@Composable
private fun TithiModeToggleRow(
    selectedMode: TithiCalculationMode,
    onSelectMode: (TithiCalculationMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TithiCalculationMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) SaffronGold else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelectMode(mode) }
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationCityRow(
    city: UserLocation,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) SaffronGold.copy(alpha = 0.1f) else Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = "City",
            tint = if (isSelected) SaffronGold else Color.Gray
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = city.cityName,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) SaffronGold else DeepSpiritualBlue
            )
            Text(
                text = "${city.latitude}° N, ${city.longitude}° E",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Remove saved location",
                    tint = Color.Gray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
