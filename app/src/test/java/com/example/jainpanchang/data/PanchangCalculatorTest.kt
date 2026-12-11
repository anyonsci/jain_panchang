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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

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

        // Friday night sequence starts with Rog, Udveg, Char, Labh, Amrit, Kaal, Shubh, Rog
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
