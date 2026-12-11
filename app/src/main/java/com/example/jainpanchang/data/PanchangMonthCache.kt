package com.example.jainpanchang.data

import java.time.LocalDate
import java.time.YearMonth

const val PANCHANG_CACHE_FORMAT_VERSION = 1

data class CachedMonth(
    val location: UserLocation,
    val yearMonth: YearMonth,
    val days: Map<LocalDate, PanchangResult>,
) {
    fun isValidFor(location: UserLocation, yearMonth: YearMonth): Boolean =
        this.yearMonth == yearMonth && locationsMatch(this.location, location)
}

fun locationsMatch(a: UserLocation, b: UserLocation): Boolean =
    kotlin.math.abs(a.latitude - b.latitude) < 0.0001 &&
        kotlin.math.abs(a.longitude - b.longitude) < 0.0001 &&
        a.timezone == b.timezone

object PanchangMonthCache {
    private const val FIELD_SEP = '|'

    fun encode(cached: CachedMonth): String = buildString {
        appendLine(PANCHANG_CACHE_FORMAT_VERSION)
        appendLine(encodeLocation(cached.location))
        appendLine(cached.yearMonth.toString())
        cached.days.entries
            .sortedBy { it.key }
            .forEach { (date, result) -> appendLine(encodeDay(date, result)) }
    }

    fun decode(text: String): CachedMonth? {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 4) return null
        if (lines[0].toIntOrNull() != PANCHANG_CACHE_FORMAT_VERSION) return null

        val location = decodeLocation(lines[1]) ?: return null
        val yearMonth = runCatching { YearMonth.parse(lines[2]) }.getOrNull() ?: return null

        val days = linkedMapOf<LocalDate, PanchangResult>()
        for (i in 3 until lines.size) {
            val day = decodeDay(lines[i]) ?: return null
            days[day.first] = day.second
        }
        if (days.isEmpty()) return null

        return CachedMonth(location, yearMonth, days)
    }

    private fun encodeLocation(location: UserLocation): String =
        listOf(
            location.latitude.toString(),
            location.longitude.toString(),
            location.timezone,
            location.cityName.replace(FIELD_SEP, '/'),
        ).joinToString(FIELD_SEP.toString())

    private fun decodeLocation(line: String): UserLocation? {
        val parts = line.split(FIELD_SEP)
        if (parts.size < 4) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        return UserLocation(
            cityName = parts.drop(3).joinToString(FIELD_SEP.toString()).replace('/', FIELD_SEP),
            latitude = lat,
            longitude = lon,
            timezone = parts[2],
        )
    }

    private fun encodeDay(date: LocalDate, result: PanchangResult): String =
        listOf(
            date.toString(),
            result.dateString.replace(FIELD_SEP, '/'),
            result.jainTithi.replace(FIELD_SEP, '/'),
            result.vsYear.toString(),
            result.sunrise.replace(FIELD_SEP, '/'),
            result.sunset.replace(FIELD_SEP, '/'),
        ).joinToString(FIELD_SEP.toString())

    private fun decodeDay(line: String): Pair<LocalDate, PanchangResult>? {
        val parts = line.split(FIELD_SEP)
        if (parts.size < 6) return null
        val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull() ?: return null
        val vsYear = parts[3].toIntOrNull() ?: return null
        fun restore(s: String) = s.replace('/', FIELD_SEP)
        return date to PanchangResult(
            dateString = restore(parts[1]),
            jainTithi = restore(parts[2]),
            vsYear = vsYear,
            sunrise = restore(parts[4]),
            sunset = restore(parts[5]),
        )
    }
}
