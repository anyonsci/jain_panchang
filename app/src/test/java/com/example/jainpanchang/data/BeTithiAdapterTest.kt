package com.example.jainpanchang.data

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.ui.PanchangViewModel
import com.example.jainpanchang.widget.PanchangWidgetUpdater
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BeTithiAdapterTest {

    private val ist = ZoneId.of("Asia/Kolkata")

    private fun day(
        date: LocalDate,
        month: String = "Jeth",
        tithiIndex: Int,
        tithiStartHour: Int = 2,
        tithiStartOffsetDays: Long = 0,
        tithiEndHour: Int = 2,
        tithiEndOffsetDays: Long = 1,
        kshay: List<KshayTithiSpan> = emptyList()
    ): PanchangDayRecord {
        val sunrise = ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, 6, 0, 0, 0, ist)
        val sunset = ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, 19, 0, 0, 0, ist)
        val tStart = date.plusDays(tithiStartOffsetDays).atTime(tithiStartHour, 0).atZone(ist)
        val tEnd = date.plusDays(tithiEndOffsetDays).atTime(tithiEndHour, 0).atZone(ist)
        val paksha = BeTithiAdapter.pakshaForIndex(tithiIndex)
        val tithiName = BeTithiAdapter.displayTithiToken(tithiIndex)
        val label = "$month $paksha $tithiName"
        return PanchangDayRecord(
            date = date,
            jainTithi = label,
            monthName = month,
            paksha = paksha,
            tithiNumber = tithiIndex,
            tithiName = tithiName,
            vsYear = 2082,
            sunrise = sunrise,
            sunset = sunset,
            tithiStart = tStart,
            tithiEnd = tEnd,
            sunriseFormatted = "06:00 AM",
            sunsetFormatted = "07:00 PM",
            isParva = BeTithiAdapter.isMajorParva(tithiIndex),
            originalUdayaTithi = label,
            kshayTithiRanges = kshay
        )
    }

    @Test
    fun tithiCalculationMode_fromStorageValue_defaultsToUdaya() {
        assertEquals(TithiCalculationMode.UDAYA, TithiCalculationMode.fromStorageValue(null))
        assertEquals(TithiCalculationMode.UDAYA, TithiCalculationMode.fromStorageValue(""))
        assertEquals(TithiCalculationMode.UDAYA, TithiCalculationMode.fromStorageValue("UNKNOWN"))
        assertEquals(TithiCalculationMode.UDAYA, TithiCalculationMode.fromStorageValue("UDAYA"))
        assertEquals(TithiCalculationMode.BE_TITHI, TithiCalculationMode.fromStorageValue("BE_TITHI"))
        assertEquals(TithiCalculationMode.BE_TITHI, TithiCalculationMode.fromStorageValue("be_tithi"))
    }

    @Test
    fun transformToBeTithi_emptyList_returnsEmpty() {
        assertTrue(BeTithiAdapter.transformToBeTithi(emptyList()).isEmpty())
    }

    @Test
    fun transformToBeTithi_kshaySud15CollidingWithSud14_separatesAndAbsorbsSud12And13() {
        val base = LocalDate.of(2026, 6, 1)
        val kshaySud15 = KshayTithiSpan(
            monthName = "Jeth",
            paksha = "Sud",
            tithiIndex = 15,
            tithiName = "15",
            start = base.plusDays(2).atTime(11, 30).atZone(ist),
            end = base.plusDays(3).atTime(5, 30).atZone(ist)
        )
        val input = listOf(
            day(base, tithiIndex = 12),
            day(base.plusDays(1), tithiIndex = 13),
            day(base.plusDays(2), tithiIndex = 14, tithiEndHour = 11, tithiEndOffsetDays = 0, kshay = listOf(kshaySud15)),
            day(base.plusDays(3), tithiIndex = 16) // Vad 1
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        // Day 0 absorbs Sud 12 + Sud 13
        assertEquals("Jeth Sud 12", result[0].jainTithi)
        assertEquals("Sud 13", result[0].secondaryTithiLabel)
        assertFalse(result[0].isParva)

        // Day 1 receives Sud 14 shifted earlier (Parva priority AND highlighted)
        assertEquals("Jeth Sud 14", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))
        assertEquals("Jeth Sud 13", result[1].originalUdayaTithi)

        // Day 2 receives Kshay Sud 15 cleanly (Parva priority kept for separation, NOT highlighted)
        assertEquals("Jeth Sud 15", result[2].jainTithi)
        assertTrue(result[2].isParva)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.BE_TITHI))
        assertEquals("Jeth Sud 14", result[2].originalUdayaTithi)
        assertEquals(listOf(kshaySud15), result[2].kshayTithiRanges)

        // Day 3 stays Vad 1
        assertEquals("Jeth Vad 1", result[3].jainTithi)
        assertFalse(result[3].isParva)

        // Original input records remain completely unmutated
        assertEquals("Jeth Sud 14", input[2].jainTithi)
        assertNull(input[0].secondaryTithiLabel)
    }

    @Test
    fun transformToBeTithi_kshayVad30CollidingWithVad14_separatesAndAbsorbsVad12And13() {
        val base = LocalDate.of(2026, 6, 15)
        val kshayAmas = KshayTithiSpan(
            monthName = "Jeth",
            paksha = "Vad",
            tithiIndex = 30,
            tithiName = "30",
            start = base.plusDays(2).atTime(12, 0).atZone(ist),
            end = base.plusDays(3).atTime(5, 15).atZone(ist)
        )
        val input = listOf(
            day(base, tithiIndex = 27), // Vad 12
            day(base.plusDays(1), tithiIndex = 28), // Vad 13
            day(base.plusDays(2), tithiIndex = 29, tithiEndHour = 12, tithiEndOffsetDays = 0, kshay = listOf(kshayAmas)), // Vad 14
            day(base.plusDays(3), month = "Ashadh", tithiIndex = 1) // Sud 1
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        assertEquals("Jeth Vad 12", result[0].jainTithi)
        assertEquals("Vad 13", result[0].secondaryTithiLabel)
        assertEquals("Jeth Vad 14", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))
        assertEquals("Jeth Vad 30", result[2].jainTithi)
        assertTrue(result[2].isParva)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.BE_TITHI))
        assertEquals("Ashadh Sud 1", result[3].jainTithi)
    }

    @Test
    fun transformToBeTithi_kshaySud8OnNonParvaHost_promotesSud8AndAbsorbsSud7() {
        val base = LocalDate.of(2026, 7, 1)
        val kshaySud8 = KshayTithiSpan(
            monthName = "Ashadh",
            paksha = "Sud",
            tithiIndex = 8,
            tithiName = "8",
            start = base.plusDays(1).atTime(10, 0).atZone(ist),
            end = base.plusDays(2).atTime(4, 30).atZone(ist)
        )
        val input = listOf(
            day(base, month = "Ashadh", tithiIndex = 6),
            day(base.plusDays(1), month = "Ashadh", tithiIndex = 7, tithiEndHour = 10, tithiEndOffsetDays = 0, kshay = listOf(kshaySud8)),
            day(base.plusDays(2), month = "Ashadh", tithiIndex = 9)
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        assertEquals("Ashadh Sud 6", result[0].jainTithi)
        assertEquals("Sud 7", result[0].secondaryTithiLabel)
        assertEquals("Ashadh Sud 8", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertEquals("Ashadh Sud 7", result[1].originalUdayaTithi)
        assertEquals("Ashadh Sud 9", result[2].jainTithi)
    }

    @Test
    fun transformToBeTithi_pradoshAlignedParva_assignsToCurrentCivilDateAndMarksNextVriddhi() {
        val base = LocalDate.of(2026, 8, 1)
        val input = listOf(
            day(base, month = "Shravan", tithiIndex = 6),
            day(base.plusDays(1), month = "Shravan", tithiIndex = 7, tithiEndHour = 11, tithiEndOffsetDays = 0),
            // Sud 8 starts at 11:00 AM on base+1 (covers afternoon + 19:00 sunset Pradosh) and ends 09:00 AM on base+2
            day(
                base.plusDays(2),
                month = "Shravan",
                tithiIndex = 8,
                tithiStartHour = 11,
                tithiStartOffsetDays = -1,
                tithiEndHour = 9,
                tithiEndOffsetDays = 0
            ),
            day(base.plusDays(3), month = "Shravan", tithiIndex = 9)
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        assertEquals("Shravan Sud 6", result[0].jainTithi)
        assertEquals("Sud 7", result[0].secondaryTithiLabel)

        assertEquals("Shravan Sud 8", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertFalse(result[1].isVriddhiSecondDay)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))

        assertEquals("Shravan Sud 8", result[2].jainTithi)
        assertFalse(result[2].isParva)
        assertTrue(result[2].isVriddhiSecondDay)
        assertEquals(BeTithiAdapter.VRIDDHI_LABEL, result[2].secondaryTithiLabel)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.BE_TITHI))
    }

    @Test
    fun transformToBeTithi_vriddhiParva_anchorsPrimaryToFirstDateWithoutDuplicateAlert() {
        val base = LocalDate.of(2026, 9, 1)
        val input = listOf(
            day(base, month = "Bhadarvo", tithiIndex = 7),
            day(base.plusDays(1), month = "Bhadarvo", tithiIndex = 8),
            day(base.plusDays(2), month = "Bhadarvo", tithiIndex = 8), // Repeated Sud 8
            day(base.plusDays(3), month = "Bhadarvo", tithiIndex = 9)
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        // First day keeps primary Parva alert
        assertEquals("Bhadarvo Sud 8", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertFalse(result[1].isVriddhiSecondDay)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))

        // Second day is marked Vriddhi with Parva alert suppressed
        assertEquals("Bhadarvo Sud 8", result[2].jainTithi)
        assertFalse(result[2].isParva)
        assertTrue(result[2].isVriddhiSecondDay)
        assertEquals(BeTithiAdapter.VRIDDHI_LABEL, result[2].secondaryTithiLabel)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.BE_TITHI))
    }

    @Test
    fun panchangCalculator_udayaDayRecords_2026Mumbai_bracketsSunriseConsistently() {
        val mumbai = LocationStore.DEFAULT_LOCATION
        val records = PanchangCalculator.calculateUdayaDayRecords(
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 12, 31),
            latitude = mumbai.latitude,
            longitude = mumbai.longitude,
            timezone = mumbai.timezone
        )

        assertEquals(365, records.size)
        for (record in records) {
            assertFalse(
                "Expected tithiStart <= sunrise on ${record.date}, got ${record.tithiStart} vs ${record.sunrise}",
                record.tithiStart.isAfter(record.sunrise)
            )
            assertTrue(
                "Expected tithiEnd > sunrise on ${record.date}, got ${record.tithiEnd} vs ${record.sunrise}",
                record.tithiEnd.isAfter(record.sunrise)
            )
        }

        // Transforming the full year never leaves two major Parvas compressed onto one date
        val beTithi = BeTithiAdapter.transformToBeTithi(records)
        assertEquals(records.size, beTithi.size)
        for (record in beTithi) {
            val sec = record.secondaryTithiLabel
            if (record.isParva && sec != null) {
                assertFalse(
                    "Unexpected secondary Parva '$sec' on primary Parva ${record.jainTithi} (${record.date})",
                    sec == "Sud 8" || sec == "Vad 8" || sec == "Sud 14" || sec == "Vad 14" ||
                        sec == "Sud 15" || sec == "Vad 30"
                )
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BeTithiIntegrationTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        runBlocking {
            context.dataStore.edit { it.clear() }
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun locationStore_tithiCalculationMode_defaultsToUdayaAndPersists() = runBlocking {
        val store = LocationStore(context)
        assertEquals(TithiCalculationMode.UDAYA, store.tithiCalculationModeFlow.first())

        store.saveTithiCalculationMode(TithiCalculationMode.BE_TITHI)

        val restartedStore = LocationStore(context)
        assertEquals(TithiCalculationMode.BE_TITHI, restartedStore.tithiCalculationModeFlow.first())
    }

    @Test
    fun viewModel_updateTithiCalculationMode_updatesStateDetailsAndWidgetSnapshot() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocationStore(context).saveTithiCalculationMode(TithiCalculationMode.UDAYA)
        val viewModel = PanchangViewModel(app)
        viewModel.setFixedDateForTesting(LocalDate.of(2026, 6, 15))
        viewModel.currentLocation.filterNotNull().first()

        assertEquals(
            TithiCalculationMode.UDAYA,
            viewModel.tithiCalculationMode.first { it == TithiCalculationMode.UDAYA }
        )

        viewModel.updateTithiCalculationMode(TithiCalculationMode.BE_TITHI)
        val details = viewModel.selectedDayDetails.filterNotNull()
            .first { it.calculationMode == TithiCalculationMode.BE_TITHI }
        assertEquals(TithiCalculationMode.BE_TITHI, details.calculationMode)

        // Wait for the async DataStore write initiated by updateTithiCalculationMode before reading widget state
        assertEquals(
            TithiCalculationMode.BE_TITHI,
            LocationStore(context).tithiCalculationModeFlow.first { it == TithiCalculationMode.BE_TITHI }
        )

        val snapshot = PanchangWidgetUpdater.loadSnapshotWithTimeout(context)
        assertEquals(TithiCalculationMode.BE_TITHI, snapshot.tithiMode)
        assertFalse(snapshot.failed)
    }
}
