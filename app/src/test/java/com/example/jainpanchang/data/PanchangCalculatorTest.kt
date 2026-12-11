package com.example.jainpanchang.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.ui.PanchangViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class PanchangCalculatorTest {

    private val mumbai = LocationStore.DEFAULT_LOCATION
    private val ist = ZoneId.of(mumbai.timezone)

    @Test
    fun nightChoghadiya_highlightsCorrectSlotBeforeMidnight() {
        val friday = LocalDate.of(2026, 12, 11)
        val nightNow = ZonedDateTime.of(2026, 12, 11, 22, 0, 0, 0, ist)

        val fridayDetails = PanchangCalculator.calculateDayDetails(
            date = friday,
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = nightNow,
        )
        val thursdayDetails = PanchangCalculator.calculateDayDetails(
            date = friday.minusDays(1),
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = nightNow,
        )

        // Friday night sequence: Rog, Kaal, Labh, Udveg, Shubh, Amrit, Char, Rog
        assertEquals("Rog", fridayDetails.nightChoghadiyas.first().name)
        assertEquals(0, fridayDetails.dayChoghadiyas.count { it.isCurrent })
        assertEquals(1, fridayDetails.nightChoghadiyas.count { it.isCurrent })
        assertEquals(0, thursdayDetails.nightChoghadiyas.count { it.isCurrent })
    }

    @Test
    fun nightChoghadiya_highlightsCorrectSlotAfterMidnightBeforeSunrise() {
        val friday = LocalDate.of(2026, 12, 11)
        val saturday = LocalDate.of(2026, 12, 12)
        val postMidnight = ZonedDateTime.of(2026, 12, 12, 1, 30, 0, 0, ist)

        val fridayDetails = PanchangCalculator.calculateDayDetails(
            date = friday,
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = postMidnight,
        )
        val saturdayDetails = PanchangCalculator.calculateDayDetails(
            date = saturday,
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = postMidnight,
        )

        // 1:30 AM Saturday belongs to Friday's night (Friday sunset -> Saturday sunrise)
        assertEquals(1, fridayDetails.nightChoghadiyas.count { it.isCurrent })
        assertEquals(0, fridayDetails.dayChoghadiyas.count { it.isCurrent })
        assertEquals(0, saturdayDetails.nightChoghadiyas.count { it.isCurrent })
        assertEquals("Labh", saturdayDetails.nightChoghadiyas.first().name)
    }

    @Test
    fun calculateDayDetails_recomputesIsCurrentAcrossCachedCalls() {
        val date = LocalDate.of(2026, 12, 11)
        val daytime = ZonedDateTime.of(2026, 12, 11, 10, 0, 0, 0, ist)
        val nighttime = ZonedDateTime.of(2026, 12, 11, 21, 30, 0, 0, ist)

        val morningDetails = PanchangCalculator.calculateDayDetails(
            date = date,
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = daytime,
        )
        assertEquals(1, morningDetails.dayChoghadiyas.count { it.isCurrent })
        assertEquals(0, morningDetails.nightChoghadiyas.count { it.isCurrent })

        val nightDetails = PanchangCalculator.calculateDayDetails(
            date = date,
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone,
            nowOverride = nighttime,
        )
        assertEquals(0, nightDetails.dayChoghadiyas.count { it.isCurrent })
        assertEquals(1, nightDetails.nightChoghadiyas.count { it.isCurrent })
    }

    @Test
    fun zoneId_validatesOrFallsBackToKolkata() {
        assertEquals(ZoneId.of("Asia/Kolkata"), PanchangCalculator.zoneId("Invalid/Zone"))
        assertEquals(ZoneId.of("America/New_York"), PanchangCalculator.zoneId("America/New_York"))
    }

    @Test
    fun allWeekdays_dayAndNightChoghadiyaSequences_matchDrikPanchang_bengaluruDec2026() {
        val bengaluruLat = 12.9716
        val bengaluruLon = 77.5946
        val timezone = "Asia/Kolkata"

        val expectedDay = mapOf(
            LocalDate.of(2026, 12, 6) to listOf("Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog", "Udveg"),
            LocalDate.of(2026, 12, 7) to listOf("Amrit", "Kaal", "Shubh", "Rog", "Udveg", "Char", "Labh", "Amrit"),
            LocalDate.of(2026, 12, 8) to listOf("Rog", "Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog"),
            LocalDate.of(2026, 12, 9) to listOf("Labh", "Amrit", "Kaal", "Shubh", "Rog", "Udveg", "Char", "Labh"),
            LocalDate.of(2026, 12, 10) to listOf("Shubh", "Rog", "Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh"),
            LocalDate.of(2026, 12, 11) to listOf("Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog", "Udveg", "Char"),
            LocalDate.of(2026, 12, 12) to listOf("Kaal", "Shubh", "Rog", "Udveg", "Char", "Labh", "Amrit", "Kaal"),
        )

        val expectedNight = mapOf(
            LocalDate.of(2026, 12, 6) to listOf("Shubh", "Amrit", "Char", "Rog", "Kaal", "Labh", "Udveg", "Shubh"),
            LocalDate.of(2026, 12, 7) to listOf("Char", "Rog", "Kaal", "Labh", "Udveg", "Shubh", "Amrit", "Char"),
            LocalDate.of(2026, 12, 8) to listOf("Kaal", "Labh", "Udveg", "Shubh", "Amrit", "Char", "Rog", "Kaal"),
            LocalDate.of(2026, 12, 9) to listOf("Udveg", "Shubh", "Amrit", "Char", "Rog", "Kaal", "Labh", "Udveg"),
            LocalDate.of(2026, 12, 10) to listOf("Amrit", "Char", "Rog", "Kaal", "Labh", "Udveg", "Shubh", "Amrit"),
            LocalDate.of(2026, 12, 11) to listOf("Rog", "Kaal", "Labh", "Udveg", "Shubh", "Amrit", "Char", "Rog"),
            LocalDate.of(2026, 12, 12) to listOf("Labh", "Udveg", "Shubh", "Amrit", "Char", "Rog", "Kaal", "Labh"),
        )

        for ((date, dayNames) in expectedDay) {
            val details = PanchangCalculator.calculateDayDetails(
                date = date,
                latitude = bengaluruLat,
                longitude = bengaluruLon,
                timezone = timezone,
            )
            assertEquals("Day sequence mismatch for $date", dayNames, details.dayChoghadiyas.map { it.name })
            assertEquals("Night sequence mismatch for $date", expectedNight.getValue(date), details.nightChoghadiyas.map { it.name })
        }
    }

    @Test
    fun bengaluru_nightChoghadiya_highlightingBeforeAndAfterMidnight() {
        val bengaluruLat = 12.9716
        val bengaluruLon = 77.5946
        val timezone = "Asia/Kolkata"
        val friday = LocalDate.of(2026, 12, 11)
        val saturday = LocalDate.of(2026, 12, 12)

        // 9:30 PM IST on Friday Dec 11 highlights 3rd slot (index 2): Labh (NOT Udveg)
        val beforeMidnight = ZonedDateTime.of(2026, 12, 11, 21, 30, 0, 0, ist)
        val fridayNightBeforeMidnight = PanchangCalculator.calculateDayDetails(
            date = friday,
            latitude = bengaluruLat,
            longitude = bengaluruLon,
            timezone = timezone,
            nowOverride = beforeMidnight,
        )
        val currentBeforeMidnight = fridayNightBeforeMidnight.nightChoghadiyas.single { it.isCurrent }
        assertEquals(2, fridayNightBeforeMidnight.nightChoghadiyas.indexOf(currentBeforeMidnight))
        assertEquals("Labh", currentBeforeMidnight.name)

        // 1:30 AM IST on Dec 12 belongs to Dec 11 Friday night and highlights Shubh (index 4)
        val afterMidnight = ZonedDateTime.of(2026, 12, 12, 1, 30, 0, 0, ist)
        val fridayNightAfterMidnight = PanchangCalculator.calculateDayDetails(
            date = friday,
            latitude = bengaluruLat,
            longitude = bengaluruLon,
            timezone = timezone,
            nowOverride = afterMidnight,
        )
        val saturdayAt130Am = PanchangCalculator.calculateDayDetails(
            date = saturday,
            latitude = bengaluruLat,
            longitude = bengaluruLon,
            timezone = timezone,
            nowOverride = afterMidnight,
        )
        val currentAfterMidnight = fridayNightAfterMidnight.nightChoghadiyas.single { it.isCurrent }
        assertEquals(4, fridayNightAfterMidnight.nightChoghadiyas.indexOf(currentAfterMidnight))
        assertEquals("Shubh", currentAfterMidnight.name)
        assertEquals(0, saturdayAt130Am.nightChoghadiyas.count { it.isCurrent })
    }

    @Test
    fun bengaluru_sunriseAndSunset_dec11_2026_matchDrikPanchangWithinOneMinute() {
        val details = PanchangCalculator.calculateDayDetails(
            date = LocalDate.of(2026, 12, 11),
            latitude = 12.9716,
            longitude = 77.5946,
            timezone = "Asia/Kolkata",
        )
        val formatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
        val sunrise = LocalTime.parse(details.sunrise, formatter)
        val sunset = LocalTime.parse(details.sunset, formatter)

        val expectedSunrise = LocalTime.of(6, 31)
        val expectedSunset = LocalTime.of(17, 54)

        assertTrue(
            "Expected sunrise near 06:31 AM, got ${details.sunrise}",
            kotlin.math.abs(Duration.between(expectedSunrise, sunrise).toMinutes()) <= 1
        )
        assertTrue(
            "Expected sunset near 05:54 PM, got ${details.sunset}",
            kotlin.math.abs(Duration.between(expectedSunset, sunset).toMinutes()) <= 1
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PanchangViewModelNightTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refreshForCurrentTime_updatesActiveSlotAndAdvancesPastPreviousDay() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val viewModel = PanchangViewModel(app)
            val ist = ZoneId.of("Asia/Kolkata")

            // Day 1 afternoon
            var fakeNow = ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, ist)
            viewModel.setNowProviderForTesting { fakeNow }
            viewModel.currentLocation.filterNotNull().first()

            val dayDetails = viewModel.selectedDayDetails.filterNotNull().first()
            assertEquals(LocalDate.of(2026, 12, 10), dayDetails.date)
            assertTrue(dayDetails.dayChoghadiyas.any { it.isCurrent })
            assertFalse(dayDetails.nightChoghadiyas.any { it.isCurrent })

            // Same day at night -> re-selecting or resuming updates highlight to night slot
            fakeNow = ZonedDateTime.of(2026, 12, 10, 21, 30, 0, 0, ist)
            viewModel.refreshForCurrentTime()
            val sameDayNight = viewModel.selectedDayDetails.filterNotNull()
                .first { it.nightChoghadiyas.any { slot -> slot.isCurrent } }
            assertEquals(LocalDate.of(2026, 12, 10), sameDayNight.date)
            assertFalse(sameDayNight.dayChoghadiyas.any { it.isCurrent })

            // Next day night -> refreshing moves away from previous day (Dec 10) to Dec 11
            fakeNow = ZonedDateTime.of(2026, 12, 11, 21, 30, 0, 0, ist)
            viewModel.refreshForCurrentTime()
            val nextDayNight = viewModel.selectedDayDetails.filterNotNull()
                .first { it.date == LocalDate.of(2026, 12, 11) }
            assertEquals("Rog", nextDayNight.nightChoghadiyas.first().name)
            assertTrue(nextDayNight.nightChoghadiyas.any { it.isCurrent })
        }
    }
}
