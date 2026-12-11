package com.example.jainpanchang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PanchangMonthCacheTest {

    private val location = UserLocation(
        cityName = "Mumbai",
        latitude = 19.0760,
        longitude = 72.8777,
        timezone = "Asia/Kolkata",
    )

    private fun sampleCachedMonth(): CachedMonth {
        val yearMonth = YearMonth.of(2026, 5)
        val gridDates = GridDates.gridDatesForMonth(yearMonth.atDay(1))
        val days = gridDates.associateWith { date ->
            PanchangResult(
                dateString = "${date.dayOfMonth} May 2026",
                jainTithi = "Jeth Sud ${date.dayOfMonth % 15}",
                vsYear = 2082,
                sunrise = "06:02 AM",
                sunset = "07:11 PM",
            )
        }
        return CachedMonth(location, yearMonth, days)
    }

    @Test
    fun encodeDecode_roundTrip_preserves42Entries() {
        val original = sampleCachedMonth()
        val decoded = PanchangMonthCache.decode(PanchangMonthCache.encode(original))

        assertNotNull(decoded)
        assertEquals(original.yearMonth, decoded!!.yearMonth)
        assertTrue(locationsMatch(original.location, decoded.location))
        assertEquals(42, decoded.days.size)
        assertEquals(original.days, decoded.days)
    }

    @Test
    fun isValidFor_rejectsWrongYearMonth() {
        val cached = sampleCachedMonth()
        assertTrue(cached.isValidFor(location, YearMonth.of(2026, 5)))
        assertFalse(cached.isValidFor(location, YearMonth.of(2026, 6)))
    }

    @Test
    fun isValidFor_rejectsWrongLocation() {
        val cached = sampleCachedMonth()
        val other = location.copy(latitude = 28.6139, cityName = "Delhi")
        assertFalse(cached.isValidFor(other, cached.yearMonth))
    }

    @Test
    fun decode_returnsNullForMalformedInput() {
        assertNull(PanchangMonthCache.decode(""))
        assertNull(PanchangMonthCache.decode("99\nbad\n2026-05"))
    }

    @Test
    fun gridDatesForMonth_matchesLegacyPaddingLogic() {
        val monthStart = LocalDate.of(2026, 5, 1)
        val firstOfMonth = monthStart.withDayOfMonth(1)
        val paddingDays = firstOfMonth.dayOfWeek.value % 7
        val startGridDate = firstOfMonth.minusDays(paddingDays.toLong())

        val expected = List(42) { i -> startGridDate.plusDays(i.toLong()) }
        val actual = GridDates.gridDatesForMonth(monthStart)

        assertEquals(expected, actual)
        assertEquals(LocalDate.of(2026, 4, 26), actual.first())
    }
}
