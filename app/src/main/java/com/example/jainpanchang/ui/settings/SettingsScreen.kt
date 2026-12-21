package com.example.jainpanchang.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jainpanchang.data.TithiCalculationMode
import com.example.jainpanchang.data.UserLocation
import com.example.jainpanchang.data.locationsMatch
import com.example.jainpanchang.theme.SaffronGold
import com.example.jainpanchang.ui.PanchangViewModel
import java.util.Locale
import java.util.TimeZone

/**
 * Full-page, responsive, scrollable Settings screen.
 *
 * - Keeps the screen centered (`maxWidth = 600.dp`) for tablets/landscape.
 * - Uses a collapsible Location picker that automatically starts collapsed on short/small screens
 *   (`maxHeight < 680.dp`) so Settings always fits cleanly without awkward scrolling or clipping.
 * - Shows a compact sticky Save bar only when a pending city selection is ready to apply.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: PanchangViewModel,
    modifier: Modifier = Modifier
) {
    val location by viewModel.currentLocation.collectAsStateWithLifecycle()
    val savedCustomLocations by viewModel.savedCustomLocations.collectAsStateWithLifecycle()
    val tithiCalculationMode by viewModel.tithiCalculationMode.collectAsStateWithLifecycle()

    if (location == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SaffronGold)
        }
        return
    }

    val currentLocation = location!!
    val predefinedCities = viewModel.predefinedCities

    val isCurrentCustom = remember(currentLocation, predefinedCities) {
        predefinedCities.none { it.cityName == currentLocation.cityName }
    }
    var isCustomMode by rememberSaveable { mutableStateOf(false) }
    var selectedCity by remember { mutableStateOf<UserLocation?>(null) }

    var customName by rememberSaveable { mutableStateOf(if (isCurrentCustom) currentLocation.cityName else "") }
    var customLat by rememberSaveable { mutableStateOf(if (isCurrentCustom) currentLocation.latitude.toString() else "") }
    var customLng by rememberSaveable { mutableStateOf(if (isCurrentCustom) currentLocation.longitude.toString() else "") }
    var customTimezone by rememberSaveable { mutableStateOf(if (isCurrentCustom) currentLocation.timezone else "Asia/Kolkata") }

    var searchFilter by rememberSaveable { mutableStateOf("") }

    val availableTimeZones = remember { TimeZone.getAvailableIDs().toSet() }
    val customLatVal = customLat.trim().toDoubleOrNull()
    val customLngVal = customLng.trim().toDoubleOrNull()
    val isTimezoneValid = customTimezone.isBlank() || availableTimeZones.contains(customTimezone.trim())
    val isCustomValid = customName.isNotBlank() &&
        customLatVal != null &&
        customLngVal != null &&
        customLatVal in -90.0..90.0 &&
        customLngVal in -180.0..180.0 &&
        availableTimeZones.contains(customTimezone.trim())

    val filteredCustomCities = remember(searchFilter, savedCustomLocations) {
        if (searchFilter.isBlank()) savedCustomLocations
        else savedCustomLocations.filter { it.cityName.contains(searchFilter, ignoreCase = true) }
    }
    val filteredCities = remember(searchFilter, predefinedCities) {
        if (searchFilter.isBlank()) predefinedCities
        else predefinedCities.filter { it.cityName.contains(searchFilter, ignoreCase = true) }
    }

    val pendingCity = selectedCity?.takeUnless { locationsMatch(it, currentLocation) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactHeight = maxHeight < 680.dp
        val isWideEnoughForSplitInputs = maxWidth >= 420.dp
        val horizontalPadding = if (maxWidth < 360.dp) 12.dp else 16.dp

        var isLocationExpanded by rememberSaveable { mutableStateOf(!isCompactHeight) }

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
                            text = "Settings",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = !isCustomMode && pendingCity != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val cityToSave = pendingCity ?: currentLocation
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .imePadding()
                        ) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            )
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 600.dp)
                                        .padding(horizontal = horizontalPadding, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { selectedCity = null }) {
                                        Text(
                                            text = "Cancel",
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.updateLocation(cityToSave, isCustom = false)
                                            selectedCity = null
                                            onBack()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SaffronGold,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Save ${cityToSave.cityName}",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: Calendar Calculation Mode
                    CalculationModeCard(
                        selectedMode = tithiCalculationMode,
                        onSelectMode = { mode -> viewModel.updateTithiCalculationMode(mode) }
                    )

                    // Section 2: Collapsible Location Picker
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Always-visible summary header (tap to expand/collapse picker)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isLocationExpanded = !isLocationExpanded }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(SaffronGold.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "Location",
                                        tint = SaffronGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LOCATION",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = currentLocation.cityName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.ENGLISH,
                                            "%.3f°, %.3f° • %s",
                                            currentLocation.latitude,
                                            currentLocation.longitude,
                                            currentLocation.timezone
                                        ),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(SaffronGold.copy(alpha = 0.1f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isLocationExpanded) "Hide" else "Change",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SaffronGold
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = if (isLocationExpanded) {
                                            Icons.Default.KeyboardArrowUp
                                        } else {
                                            Icons.Default.KeyboardArrowDown
                                        },
                                        contentDescription = if (isLocationExpanded) "Collapse location picker" else "Expand location picker",
                                        tint = SaffronGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Collapsible picker body
                            AnimatedVisibility(
                                visible = isLocationExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                ) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    val selectedTabIndex = if (isCustomMode) 1 else 0
                                    SecondaryTabRow(
                                        selectedTabIndex = selectedTabIndex,
                                        containerColor = Color.Transparent,
                                        contentColor = SaffronGold,
                                        indicator = {
                                            TabRowDefaults.SecondaryIndicator(
                                                modifier = Modifier.tabIndicatorOffset(selectedTabIndex),
                                                color = SaffronGold
                                            )
                                        }
                                    ) {
                                        Tab(
                                            selected = !isCustomMode,
                                            onClick = { isCustomMode = false },
                                            text = {
                                                Text(
                                                    text = "Cities",
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                        Tab(
                                            selected = isCustomMode,
                                            onClick = { isCustomMode = true },
                                            text = {
                                                Text(
                                                    text = "Custom",
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    if (!isCustomMode) {
                                        OutlinedTextField(
                                            value = searchFilter,
                                            onValueChange = { searchFilter = it },
                                            placeholder = { Text("Search cities...") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Search, contentDescription = "Search")
                                            },
                                            trailingIcon = {
                                                if (searchFilter.isNotEmpty()) {
                                                    IconButton(onClick = { searchFilter = "" }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = SaffronGold,
                                                focusedLabelColor = SaffronGold
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))

                                        if (filteredCustomCities.isNotEmpty()) {
                                            Text(
                                                text = "Saved Locations",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SaffronGold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                            )
                                            filteredCustomCities.forEach { city ->
                                                val isSelected = selectedCity?.let { locationsMatch(it, city) }
                                                    ?: locationsMatch(currentLocation, city)
                                                LocationCityRow(
                                                    city = city,
                                                    isSelected = isSelected,
                                                    onSelect = { selectedCity = city },
                                                    onDelete = {
                                                        if (selectedCity?.let { locationsMatch(it, city) } == true) {
                                                            selectedCity = null
                                                        }
                                                        viewModel.removeCustomLocation(city)
                                                    }
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Major Cities",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                            )
                                        }

                                        if (filteredCities.isEmpty() && filteredCustomCities.isEmpty()) {
                                            Text(
                                                text = "No matching cities found.",
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                                            )
                                        } else {
                                            filteredCities.forEach { city ->
                                                val isSelected = selectedCity?.let { locationsMatch(it, city) }
                                                    ?: locationsMatch(currentLocation, city)
                                                LocationCityRow(
                                                    city = city,
                                                    isSelected = isSelected,
                                                    onSelect = { selectedCity = city }
                                                )
                                            }
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = customName,
                                                onValueChange = { customName = it },
                                                label = { Text("City Name") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = SaffronGold,
                                                    focusedLabelColor = SaffronGold
                                                )
                                            )

                                            if (isWideEnoughForSplitInputs) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    CoordinateTextField(
                                                        value = customLat,
                                                        onValueChange = { customLat = it },
                                                        label = "Latitude",
                                                        placeholder = "19.076",
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    CoordinateTextField(
                                                        value = customLng,
                                                        onValueChange = { customLng = it },
                                                        label = "Longitude",
                                                        placeholder = "72.877",
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            } else {
                                                CoordinateTextField(
                                                    value = customLat,
                                                    onValueChange = { customLat = it },
                                                    label = "Latitude (e.g. 19.076)",
                                                    placeholder = "19.076",
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                CoordinateTextField(
                                                    value = customLng,
                                                    onValueChange = { customLng = it },
                                                    label = "Longitude (e.g. 72.877)",
                                                    placeholder = "72.877",
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            OutlinedTextField(
                                                value = customTimezone,
                                                onValueChange = { customTimezone = it },
                                                label = { Text("Timezone ID") },
                                                placeholder = { Text("Asia/Kolkata") },
                                                isError = !isTimezoneValid,
                                                supportingText = if (!isTimezoneValid) {
                                                    { Text("Use a valid IANA timezone (e.g. Asia/Kolkata)") }
                                                } else {
                                                    null
                                                },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = SaffronGold,
                                                    focusedLabelColor = SaffronGold
                                                )
                                            )

                                            Button(
                                                onClick = {
                                                    if (isCustomValid) {
                                                        viewModel.updateLocation(
                                                            UserLocation(
                                                                cityName = customName.trim(),
                                                                latitude = customLatVal,
                                                                longitude = customLngVal,
                                                                timezone = customTimezone.trim()
                                                            ),
                                                            isCustom = true
                                                        )
                                                        onBack()
                                                    }
                                                },
                                                enabled = isCustomValid,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = SaffronGold,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Save Custom Location",
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CalculationModeCard(
    selectedMode: TithiCalculationMode,
    onSelectMode: (TithiCalculationMode) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "CALENDAR CALCULATION",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            TithiModeToggleRow(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${selectedMode.displayName} — ${selectedMode.description}.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Applies immediately across the calendar, day details, and widget.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun CoordinateTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        // Use Text keyboard so negative coordinates (e.g. -74.006) can be entered on all IMEs
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SaffronGold,
            focusedLabelColor = SaffronGold
        )
    )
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
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = "City",
            tint = if (isSelected) SaffronGold else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = city.cityName,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (isSelected) SaffronGold else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = String.format(Locale.ENGLISH, "%.3f°, %.3f° • %s", city.latitude, city.longitude, city.timezone),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = SaffronGold,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
