package com.example.jainpanchang.astronomy

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Observation reference frame for lunar position and tithi calculations.
 */
enum class ObservationMode {
    GEOCENTRIC,
    TOPOCENTRIC
}

/**
 * Geographic coordinates and timezone for an observer on Earth.
 */
data class GeoLocation(
    val latitudeDeg: Double,
    val longitudeDeg: Double,
    val elevationMeters: Double = 0.0,
    val timezoneId: String = "Asia/Kolkata"
) {
    fun zoneId(): ZoneId = ZoneId.of(timezoneId)
}

/**
 * Sunrise / Udaya Tithi for a given local calendar date.
 */
data class SunriseTithiResult(
    val date: LocalDate,
    val sunriseUtc: Instant?,
    val elongationDeg: Double,
    val tithiValue: Double,
    val tithiNumber: Int,
    val tithiLabel: String
)

/**
 * Instant of a tithi boundary transition (elongation crossing 12*k degrees).
 */
data class TithiTransition(
    val instant: Instant,
    val k: Int,
    val fromTithi: Int,
    val toTithi: Int,
    val toLabel: String
)

/**
 * A single sampled point along the month-level tithi curve.
 */
data class TithiSample(
    val instant: Instant,
    val elongationDeg: Double,
    val tithiValue: Double,
    val tithiNumber: Int,
    val isHourly: Boolean
)
