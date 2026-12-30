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
    fun tithiCalculationMode_fromStorageValue_defaultsAndMigratesLegacyUdayaToEkTithi() {
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue(null))
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue(""))
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue("UNKNOWN"))
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue("UDAYA"))
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue("EK_TITHI"))
        assertEquals(TithiCalculationMode.EK_TITHI, TithiCalculationMode.fromStorageValue("ek_tithi"))
        assertEquals(TithiCalculationMode.BE_TITHI, TithiCalculationMode.fromStorageValue("BE_TITHI"))
        assertEquals(TithiCalculationMode.BE_TITHI, TithiCalculationMode.fromStorageValue("be_tithi"))
    }

    @Test
    fun transformModes_emptyList_returnsEmpty() {
        assertTrue(BeTithiAdapter.transformToEkTithi(emptyList()).isEmpty())
        assertTrue(BeTithiAdapter.transformToBeTithi(emptyList()).isEmpty())
    }

    @Test
    fun ekTithi_kshaySud15CollidingWithSud14_separatesAndAbsorbsSud12And13() {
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

        val result = BeTithiAdapter.transformToEkTithi(input)

        // Day 0 absorbs Sud 12 + Sud 13
        assertEquals("Jeth Sud 12", result[0].jainTithi)
        assertEquals("Sud 13", result[0].secondaryTithiLabel)
        assertFalse(result[0].isParva)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[0], TithiCalculationMode.EK_TITHI))

        // Day 1 receives Sud 14 shifted earlier (highlighted)
        assertEquals("Jeth Sud 14", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.EK_TITHI))
        assertEquals("Jeth Sud 13", result[1].originalUdayaTithi)

        // Day 2 receives Kshay Sud 15 cleanly (protected Parva, NOT highlighted)
        assertEquals("Jeth Sud 15", result[2].jainTithi)
        assertTrue(result[2].isParva)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.EK_TITHI))
        assertEquals("Jeth Sud 14", result[2].originalUdayaTithi)
        assertEquals(kshaySud15.start, result[2].tithiStart)
        assertEquals(kshaySud15.end, result[2].tithiEnd)

        // Day 3 stays Vad 1
        assertEquals("Jeth Vad 1", result[3].jainTithi)
        assertFalse(result[3].isParva)

        // Original input records remain unmutated
        assertEquals("Jeth Sud 14", input[2].jainTithi)
        assertNull(input[0].secondaryTithiLabel)
    }

    @Test
    fun ekTithi_kshayVad30CollidingWithVad14_separatesAndAbsorbsVad12And13() {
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

        val result = BeTithiAdapter.transformToEkTithi(input)

        assertEquals("Jeth Vad 12", result[0].jainTithi)
        assertEquals("Vad 13", result[0].secondaryTithiLabel)
        assertEquals("Jeth Vad 14", result[1].jainTithi)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.EK_TITHI))
        assertEquals("Jeth Vad 30", result[2].jainTithi)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.EK_TITHI))
        assertEquals("Ashadh Sud 1", result[3].jainTithi)
    }

    @Test
    fun ekTithi_kshaySud8OnNonParvaHost_promotesSud8AndAbsorbsSud7() {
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

        val result = BeTithiAdapter.transformToEkTithi(input)

        assertEquals("Ashadh Sud 6", result[0].jainTithi)
        assertEquals("Sud 7", result[0].secondaryTithiLabel)
        assertEquals("Ashadh Sud 8", result[1].jainTithi)
        assertTrue(result[1].isParva)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.EK_TITHI))
        assertEquals("Ashadh Sud 7", result[1].originalUdayaTithi)
        assertEquals("Ashadh Sud 9", result[2].jainTithi)
    }

    @Test
    fun ekTithi_vriddhiParva_shiftsExtraDayToNonParvaWithoutDoublingParva() {
        val base = LocalDate.of(2026, 9, 1)
        val input = listOf(
            day(base, month = "Bhadarvo", tithiIndex = 7),
            day(base.plusDays(1), month = "Bhadarvo", tithiIndex = 8),
            day(base.plusDays(2), month = "Bhadarvo", tithiIndex = 8), // Repeated Sud 8
            day(base.plusDays(3), month = "Bhadarvo", tithiIndex = 9)
        )

        val result = BeTithiAdapter.transformToEkTithi(input)

        // Sud 7 absorbs the Vriddhi; Sud 8 appears strictly once on Day 2
        assertEquals("Bhadarvo Sud 7", result[0].jainTithi)
        assertEquals("Bhadarvo Sud 7", result[1].jainTithi)
        assertTrue(result[1].isVriddhiSecondDay)
        assertEquals("Bhadarvo Sud 8", result[2].jainTithi)
        assertTrue(result[2].isParva)
        assertFalse(result[2].isVriddhiSecondDay)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.EK_TITHI))
        assertEquals("Bhadarvo Sud 9", result[3].jainTithi)
    }

    @Test
    fun beTithi_vriddhiParva_keepsBothOccurrencesAndAnchorsPrimaryToSecondUttaraDay() {
        val base = LocalDate.of(2026, 9, 1)
        val input = listOf(
            day(base, month = "Bhadarvo", tithiIndex = 7),
            day(base.plusDays(1), month = "Bhadarvo", tithiIndex = 8),
            day(base.plusDays(2), month = "Bhadarvo", tithiIndex = 8), // Repeated Sud 8
            day(base.plusDays(3), month = "Bhadarvo", tithiIndex = 9)
        )

        val result = BeTithiAdapter.transformToBeTithi(input)

        // First day is marked secondary (suppressed highlight) per Vriddhau Uttara
        assertEquals("Bhadarvo Sud 8", result[1].jainTithi)
        assertFalse(result[1].isParva)
        assertTrue(result[1].isVriddhiSecondDay)
        assertEquals("Vriddhi (Day 1 of 2)", result[1].secondaryTithiLabel)
        assertFalse(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))

        // Second (Uttara) day is primary Parva observance
        assertEquals("Bhadarvo Sud 8", result[2].jainTithi)
        assertTrue(result[2].isParva)
        assertFalse(result[2].isVriddhiSecondDay)
        assertEquals("Vriddhi (Day 2 of 2)", result[2].secondaryTithiLabel)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[2], TithiCalculationMode.BE_TITHI))
    }

    @Test
    fun beTithi_kshayParva_attachesViaKshayePurvaWithoutShiftingNonParvas() {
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
        assertNull(result[0].secondaryTithiLabel)
        assertEquals("Ashadh Sud 7", result[1].jainTithi)
        assertEquals("Kshay Sud 8", result[1].secondaryTithiLabel)
        assertTrue(result[1].isParva)
        assertTrue(BeTithiAdapter.isHighlightedForMode(result[1], TithiCalculationMode.BE_TITHI))
        assertEquals("Ashadh Sud 9", result[2].jainTithi)
    }

    @Test
    fun bothModes_singleSunriseParvaStartingBeforeSunset_staysOnSunriseDate_noPradoshPull() {
        val base = LocalDate.of(2026, 12, 29)
        val input = listOf(
            day(base, month = "Magsar", tithiIndex = 21), // Vad 6
            day(base.plusDays(1), month = "Magsar", tithiIndex = 22, tithiEndHour = 12, tithiEndOffsetDays = 0), // Vad 7
            // Vad 8 starts at 12:37 PM on Dec 30 and ends at 12:33 PM on Dec 31 (sunrise Dec 31)
            day(
                base.plusDays(2),
                month = "Magsar",
                tithiIndex = 23,
                tithiStartHour = 12,
                tithiStartOffsetDays = -1,
                tithiEndHour = 12,
                tithiEndOffsetDays = 0
            ),
            day(base.plusDays(3), month = "Magsar", tithiIndex = 24) // Vad 9
        )

        val ekResult = BeTithiAdapter.transformToEkTithi(input)
        val beResult = BeTithiAdapter.transformToBeTithi(input)

        for (result in listOf(ekResult, beResult)) {
            assertEquals("Magsar Vad 6", result[0].jainTithi)
            assertEquals("Magsar Vad 7", result[1].jainTithi)
            assertFalse(result[1].isVriddhiSecondDay)
            assertEquals("Magsar Vad 8", result[2].jainTithi)
            assertFalse(result[2].isVriddhiSecondDay)
            assertTrue(result[2].isParva)
            assertEquals("Magsar Vad 9", result[3].jainTithi)
        }
    }

    @Test
    fun bangaloreDec2026_bothModesGiveVad7OnDec30AndVad8OnDec31() {
        val blrLat = 12.9716
        val blrLon = 77.5946
        val tz = "Asia/Kolkata"
        val dec30 = LocalDate.of(2026, 12, 30)
        val dec31 = LocalDate.of(2026, 12, 31)

        for (mode in TithiCalculationMode.entries) {
            val d30 = PanchangCalculator.calculateDayDetails(dec30, blrLat, blrLon, tz, calculationMode = mode)
            val d31 = PanchangCalculator.calculateDayDetails(dec31, blrLat, blrLon, tz, calculationMode = mode)

            assertEquals("Mode $mode Dec 30 mismatch", "Magsar Vad 7", d30.jainTithi)
            assertEquals(2083, d30.vsYear)
            assertFalse("Mode $mode Dec 30 should not be highlighted", d30.isHighlightedTithi)

            assertEquals("Mode $mode Dec 31 mismatch", "Magsar Vad 8", d31.jainTithi)
            assertEquals(2083, d31.vsYear)
            assertTrue("Mode $mode Dec 31 should be highlighted", d31.isHighlightedTithi)
        }
    }

    @Test
    fun mumbaiDec2026_kshaySud15_differsCleanlyBetweenEkTithiAndBeTithi() {
        val mumbai = LocationStore.DEFAULT_LOCATION
        val dec22 = LocalDate.of(2026, 12, 22)
        val dec23 = LocalDate.of(2026, 12, 23)
        val dec24 = LocalDate.of(2026, 12, 24)

        val ek22 = PanchangCalculator.calculateForMode(dec22, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.EK_TITHI)
        val ek23 = PanchangCalculator.calculateForMode(dec23, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.EK_TITHI)
        val ek24 = PanchangCalculator.calculateForMode(dec24, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.EK_TITHI)

        // Ek-Tithi protects Sud 14 and Sud 15 by absorbing Sud 13 onto Dec 21
        assertEquals("Magsar Sud 14", ek22.jainTithi)
        assertEquals("Magsar Sud 15", ek23.jainTithi)
        assertEquals("Magsar Vad 1", ek24.jainTithi)

        val be22 = PanchangCalculator.calculateForMode(dec22, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.BE_TITHI)
        val be23 = PanchangCalculator.calculateForMode(dec23, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.BE_TITHI)
        val be24 = PanchangCalculator.calculateForMode(dec24, mumbai.latitude, mumbai.longitude, mumbai.timezone, TithiCalculationMode.BE_TITHI)

        // Be-Tithi keeps sunrise Sud 13 & Sud 14 and attaches Kshay Sud 15 via Kshaye Purva
        assertEquals("Magsar Sud 13", be22.jainTithi)
        assertEquals("Magsar Sud 14", be23.jainTithi)
        assertEquals("Kshay Sud 15", be23.secondaryTithiLabel)
        assertEquals("Magsar Vad 1", be24.jainTithi)
    }

    @Test
    fun adhikaJeth2026_isDetectedAccurately() {
        val mumbai = LocationStore.DEFAULT_LOCATION
        val adhikStart = PanchangCalculator.calculateUdayaDayRecord(
            LocalDate.of(2026, 5, 17), mumbai.latitude, mumbai.longitude, mumbai.timezone
        )
        val adhikEnd = PanchangCalculator.calculateUdayaDayRecord(
            LocalDate.of(2026, 6, 15), mumbai.latitude, mumbai.longitude, mumbai.timezone
        )
        val nijaStart = PanchangCalculator.calculateUdayaDayRecord(
            LocalDate.of(2026, 6, 16), mumbai.latitude, mumbai.longitude, mumbai.timezone
        )

        assertEquals("Adhik Jeth", adhikStart.monthName)
        assertEquals("Adhik Jeth", adhikEnd.monthName)
        assertEquals("Jeth", nijaStart.monthName)
        assertTrue(PanchangCalculator.isHighlightedTithi("Adhik Jeth Sud 5"))
    }

    @Test
    fun panchangCalculator_udayaDayRecords_2026MumbaiAndBangalore_bracketsSunriseConsistently() {
        val locations = listOf(
            LocationStore.DEFAULT_LOCATION,
            UserLocation("Bangalore", 12.9716, 77.5946, "Asia/Kolkata")
        )
        for (loc in locations) {
            val records = PanchangCalculator.calculateUdayaDayRecords(
                startDate = LocalDate.of(2026, 1, 1),
                endDate = LocalDate.of(2026, 12, 31),
                latitude = loc.latitude,
                longitude = loc.longitude,
                timezone = loc.timezone
            )

            assertEquals(365, records.size)
            for (record in records) {
                assertFalse(
                    "Expected tithiStart <= sunrise on ${record.date} (${loc.cityName}), got ${record.tithiStart} vs ${record.sunrise}",
                    record.tithiStart.isAfter(record.sunrise)
                )
                assertTrue(
                    "Expected tithiEnd > sunrise on ${record.date} (${loc.cityName}), got ${record.tithiEnd} vs ${record.sunrise}",
                    record.tithiEnd.isAfter(record.sunrise)
                )
            }

            // Ek-Tithi never leaves two Parvas compressed onto one date and never doubles a Parva
            val ekTithi = BeTithiAdapter.transformToEkTithi(records)
            assertEquals(records.size, ekTithi.size)
            for (idx in 1 until ekTithi.size) {
                if (ekTithi[idx].tithiNumber == ekTithi[idx - 1].tithiNumber &&
                    ekTithi[idx].monthName == ekTithi[idx - 1].monthName
                ) {
                    assertFalse(
                        "Ek-Tithi unexpectedly doubled Parva ${ekTithi[idx].jainTithi} on ${ekTithi[idx].date}",
                        BeTithiAdapter.isMajorParva(ekTithi[idx].tithiNumber)
                    )
                }
            }

            val beTithi = BeTithiAdapter.transformToBeTithi(records)
            assertEquals(records.size, beTithi.size)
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
    fun locationStore_tithiCalculationMode_defaultsToEkTithiAndPersists() = runBlocking {
        val store = LocationStore(context)
        assertEquals(TithiCalculationMode.EK_TITHI, store.tithiCalculationModeFlow.first())

        store.saveTithiCalculationMode(TithiCalculationMode.BE_TITHI)

        val restartedStore = LocationStore(context)
        assertEquals(TithiCalculationMode.BE_TITHI, restartedStore.tithiCalculationModeFlow.first())
    }

    @Test
    fun viewModel_updateTithiCalculationMode_updatesStateDetailsAndWidgetSnapshot() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        LocationStore(context).saveTithiCalculationMode(TithiCalculationMode.EK_TITHI)
        val viewModel = PanchangViewModel(app)
        viewModel.setFixedDateForTesting(LocalDate.of(2026, 6, 15))
        viewModel.currentLocation.filterNotNull().first()

        assertEquals(
            TithiCalculationMode.EK_TITHI,
            viewModel.tithiCalculationMode.first { it == TithiCalculationMode.EK_TITHI }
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
