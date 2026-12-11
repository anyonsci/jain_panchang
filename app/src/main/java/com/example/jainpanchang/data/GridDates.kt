package com.example.jainpanchang.data

import java.time.LocalDate

object GridDates {
    /** 42-day calendar grid for the month containing [monthStart] (uses 1st of that month). */
    fun gridDatesForMonth(monthStart: LocalDate): List<LocalDate> {
        val firstOfMonth = monthStart.withDayOfMonth(1)
        val paddingDays = firstOfMonth.dayOfWeek.value % 7
        val startGridDate = firstOfMonth.minusDays(paddingDays.toLong())
        return List(42) { i -> startGridDate.plusDays(i.toLong()) }
    }
}
