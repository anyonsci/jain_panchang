package com.example.jainpanchang.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class GridDatesTest {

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
