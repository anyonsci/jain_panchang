package com.example.jainpanchang.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.jainpanchang.astronomy.GeoLocation
import com.example.jainpanchang.astronomy.MonthGraphData
import com.example.jainpanchang.astronomy.TithiAstronomy
import com.example.jainpanchang.data.*
import com.example.jainpanchang.widget.PanchangWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

data class CalendarDay(
    val date: LocalDate,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val tithiString: String,
    val isHighlightedTithi: Boolean,
    val secondaryTithiLabel: String? = null,
    val isVriddhiSecondDay: Boolean = false,
    val isAdjustedForBeTithi: Boolean = false
)

class PanchangViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "PanchangViewModel"
    }

    private val context: Context get() = getApplication()
    private val locationStore = LocationStore(context)

    // Predefined cities
    val predefinedCities = listOf(
        UserLocation("Mumbai", 19.0760, 72.8777, "Asia/Kolkata"),
        UserLocation("Ahmedabad", 23.0225, 72.5714, "Asia/Kolkata"),
        UserLocation("Surat", 21.1702, 72.8311, "Asia/Kolkata"),
        UserLocation("Delhi", 28.6139, 77.2090, "Asia/Kolkata"),
        UserLocation("Bangalore", 12.9716, 77.5946, "Asia/Kolkata"),
        UserLocation("Kolkata", 22.5726, 88.3639, "Asia/Kolkata"),
        UserLocation("Chennai", 13.0827, 80.2707, "Asia/Kolkata"),
        UserLocation("Jaipur", 26.9124, 75.7873, "Asia/Kolkata")
    )

    private var fixedToday: LocalDate? = null
    private var nowProvider: ((ZoneId) -> ZonedDateTime)? = null
    private var hasInitializedDateFromLocation = false

    private val _currentLocation = MutableStateFlow<UserLocation?>(null)
    val currentLocation: StateFlow<UserLocation?> = _currentLocation.asStateFlow()

    private val _todayDate = MutableStateFlow(LocalDate.now())

    private val _currentMonthDate = MutableStateFlow(LocalDate.now().withDayOfMonth(1))
    val currentMonthDate: StateFlow<LocalDate> = _currentMonthDate.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _detailsRefreshTick = MutableStateFlow(0)

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _tithiCalculationMode = MutableStateFlow(TithiCalculationMode.UDAYA)
    val tithiCalculationMode: StateFlow<TithiCalculationMode> = _tithiCalculationMode.asStateFlow()

    val savedCustomLocations: StateFlow<List<UserLocation>> = locationStore.customLocationsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            locationStore.locationFlow.collectLatest { location ->
                try {
                    _currentLocation.value = location
                    syncTodayForLocation(location, initialSync = !hasInitializedDateFromLocation)
                    hasInitializedDateFromLocation = true
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Log.e(TAG, "Failed to load location", e)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            locationStore.tithiCalculationModeFlow.collectLatest { mode ->
                try {
                    _tithiCalculationMode.value = mode
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Log.e(TAG, "Failed to load tithi calculation mode", e)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val calendarDays: StateFlow<List<CalendarDay>> = combine(
        _currentMonthDate,
        currentLocation.filterNotNull(),
        _todayDate,
        _tithiCalculationMode
    ) { monthDate, location, today, mode ->
        calculateCalendarDays(monthDate, location, today, mode)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedDayDetails: StateFlow<DayDetails?> = combine(
        _selectedDate,
        currentLocation.filterNotNull(),
        _detailsRefreshTick,
        _tithiCalculationMode
    ) { date, location, _, mode ->
        val zoneId = PanchangCalculator.zoneId(location.timezone)
        val nowOverride = nowProvider?.invoke(zoneId)
        PanchangCalculator.calculateDayDetails(
            date = date,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
            nowOverride = nowOverride,
            calculationMode = mode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthGraphData: StateFlow<MonthGraphData?> = combine(
        _currentMonthDate,
        currentLocation.filterNotNull()
    ) { monthDate, location ->
        Pair(monthDate, location)
    }.mapLatest { (monthDate, location) ->
        withContext(Dispatchers.Default) {
            TithiAstronomy.computeMonthGraphData(
                yearMonth = YearMonth.from(monthDate),
                location = GeoLocation(
                    latitudeDeg = location.latitude,
                    longitudeDeg = location.longitude,
                    elevationMeters = 0.0,
                    timezoneId = location.timezone
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun updateLocation(location: UserLocation, isCustom: Boolean = false) {
        viewModelScope.launch {
            // Finish persist + widget refresh even if the user closes the app right after saving.
            withContext(NonCancellable) {
                val appContext = context.applicationContext
                if (isCustom) {
                    locationStore.saveCustomLocation(location)
                } else {
                    locationStore.saveLocation(location)
                }

                // Update the widget directly.
                runCatching {
                    PanchangWidgetUpdater.updateAll(
                        appContext,
                        locationOverride = location,
                        modeOverride = _tithiCalculationMode.value
                    )
                }.onFailure { Log.e(TAG, "Failed to update widget after location change", it) }
            }
            closeSettings()
        }
    }

    fun updateTithiCalculationMode(mode: TithiCalculationMode) {
        _tithiCalculationMode.value = mode
        viewModelScope.launch {
            withContext(NonCancellable) {
                val appContext = context.applicationContext
                locationStore.saveTithiCalculationMode(mode)
                runCatching {
                    PanchangWidgetUpdater.updateAll(
                        appContext,
                        locationOverride = _currentLocation.value,
                        modeOverride = mode
                    )
                }.onFailure { Log.e(TAG, "Failed to update widget after tithi mode change", it) }
            }
        }
    }

    fun removeCustomLocation(location: UserLocation) {
        viewModelScope.launch(Dispatchers.IO) {
            locationStore.removeCustomLocation(location)
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _detailsRefreshTick.value += 1
    }

    fun nextMonth() {
        _currentMonthDate.value = _currentMonthDate.value.plusMonths(1)
    }

    fun previousMonth() {
        _currentMonthDate.value = _currentMonthDate.value.minusMonths(1)
    }

    internal fun setFixedDateForTesting(date: LocalDate) {
        fixedToday = date
        _todayDate.value = date
        _currentMonthDate.value = date.withDayOfMonth(1)
        _selectedDate.value = date
        _detailsRefreshTick.value += 1
    }

    internal fun setNowProviderForTesting(provider: ((ZoneId) -> ZonedDateTime)?) {
        nowProvider = provider
        _currentLocation.value?.let { syncTodayForLocation(it, initialSync = true) }
        _detailsRefreshTick.value += 1
    }

    fun refreshForCurrentTime() {
        _currentLocation.value?.let { syncTodayForLocation(it, initialSync = false) }
        _detailsRefreshTick.value += 1
    }

    private fun resolveToday(location: UserLocation): LocalDate {
        fixedToday?.let { return it }
        val zoneId = PanchangCalculator.zoneId(location.timezone)
        return nowProvider?.invoke(zoneId)?.toLocalDate() ?: LocalDate.now(zoneId)
    }

    private fun syncTodayForLocation(location: UserLocation, initialSync: Boolean) {
        val currentToday = resolveToday(location)
        val previousToday = _todayDate.value
        _todayDate.value = currentToday
        if (initialSync || previousToday != currentToday) {
            if (initialSync || _selectedDate.value == previousToday) {
                _selectedDate.value = currentToday
            }
            if (initialSync || _currentMonthDate.value == previousToday.withDayOfMonth(1)) {
                _currentMonthDate.value = currentToday.withDayOfMonth(1)
            }
        }
    }

    fun jumpToToday() {
        val loc = _currentLocation.value ?: return
        val today = resolveToday(loc)
        _todayDate.value = today
        _currentMonthDate.value = today.withDayOfMonth(1)
        _selectedDate.value = today
        _detailsRefreshTick.value += 1
    }

    fun selectMonthYear(month: Int, year: Int) {
        _currentMonthDate.value = LocalDate.of(year, month, 1)
    }

    private fun calculateCalendarDays(
        monthDate: LocalDate,
        location: UserLocation,
        today: LocalDate = resolveToday(location),
        mode: TithiCalculationMode = _tithiCalculationMode.value
    ): List<CalendarDay> {
        val gridDates = GridDates.gridDatesForMonth(monthDate.withDayOfMonth(1))
        if (mode == TithiCalculationMode.UDAYA) {
            return gridDates.map { date ->
                val panchang = PanchangCalculator.calculate(
                    date = date,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezone = location.timezone,
                    useCache = true,
                )
                val tithi = panchang.jainTithi
                CalendarDay(
                    date = date,
                    isCurrentMonth = date.month == monthDate.month && date.year == monthDate.year,
                    isToday = date == today,
                    tithiString = tithi,
                    isHighlightedTithi = PanchangCalculator.isHighlightedTithi(tithi),
                )
            }
        }

        val records = PanchangCalculator.calculateGridForMode(
            dates = gridDates,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
            mode = mode
        )
        return records.map { record ->
            CalendarDay(
                date = record.date,
                isCurrentMonth = record.date.month == monthDate.month && record.date.year == monthDate.year,
                isToday = record.date == today,
                tithiString = record.jainTithi,
                isHighlightedTithi = BeTithiAdapter.isHighlightedForMode(record, mode),
                secondaryTithiLabel = record.secondaryTithiLabel,
                isVriddhiSecondDay = record.isVriddhiSecondDay,
                isAdjustedForBeTithi = record.isAdjustedForBeTithi
            )
        }
    }
}
