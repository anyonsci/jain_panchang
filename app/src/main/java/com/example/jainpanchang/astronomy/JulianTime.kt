package com.example.jainpanchang.astronomy

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Astronomical time scales and sidereal time conversions following
 * Jean Meeus, "Astronomical Algorithms" (2nd ed., Ch. 7, 10, 12) and
 * Espenak & Meeus Delta-T polynomial expressions.
 */
object JulianTime {

    const val JD_J2000 = 2451545.0
    const val DAYS_PER_JULIAN_CENTURY = 36525.0
    const val SECONDS_PER_DAY = 86400.0
    private const val JD_UNIX_EPOCH = 2440587.5

    /**
     * Computes Julian Day (Ch. 7) from calendar date and UT fraction of day.
     */
    fun toJulianDay(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
        second: Double = 0.0
    ): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val dayFraction = (hour + minute / 60.0 + second / 3600.0) / 24.0
        val d = day + dayFraction

        val isGregorian = (year > 1582) ||
            (year == 1582 && (month > 10 || (month == 10 && day >= 15)))
        val b = if (isGregorian) {
            val a = floor(y / 100.0)
            2.0 - a + floor(a / 4.0)
        } else {
            0.0
        }

        return floor(365.25 * (y + 4716)) +
            floor(30.6001 * (m + 1)) +
            d + b - 1524.5
    }

    /**
     * Converts a UT [Instant] to Julian Day using Meeus Ch. 7.
     */
    fun toJulianDay(instant: Instant): Double {
        val utc = OffsetDateTime.ofInstant(instant, ZoneOffset.UTC)
        val secondWithNanos = utc.second + utc.nano / 1_000_000_000.0
        return toJulianDay(
            year = utc.year,
            month = utc.monthValue,
            day = utc.dayOfMonth,
            hour = utc.hour,
            minute = utc.minute,
            second = secondWithNanos
        )
    }

    /**
     * Inverse of [toJulianDay] (Meeus Ch. 7), returning a UT [Instant] rounded to the nearest millisecond.
     */
    fun toInstant(jd: Double): Instant {
        // Use Meeus Ch. 7 calendar inverse for Gregorian/Julian calendar breakdown,
        // and convert via UTC OffsetDateTime to preserve full Meeus Ch. 7 semantics.
        val jdPlusHalf = jd + 0.5
        val z = floor(jdPlusHalf).toLong()
        val f = jdPlusHalf - z

        val a = if (z < 2299161L) {
            z
        } else {
            val alpha = floor((z - 1867216.25) / 36524.25).toLong()
            z + 1L + alpha - floor(alpha / 4.0).toLong()
        }

        val b = a + 1524L
        val c = floor((b - 122.1) / 365.25).toLong()
        val d = floor(365.25 * c).toLong()
        val e = floor((b - d) / 30.6001).toLong()

        val dayWithFraction = (b - d - floor(30.6001 * e)).toDouble() + f
        val day = floor(dayWithFraction).toInt()
        val month = if (e < 14L) (e - 1L).toInt() else (e - 13L).toInt()
        val year = if (month > 2) (c - 4716L).toInt() else (c - 4715L).toInt()

        val totalMillisInDay = ((dayWithFraction - day) * 86_400_000.0).roundToLong()
        val baseInstant = OffsetDateTime.of(year, month, day, 0, 0, 0, 0, ZoneOffset.UTC).toInstant()
        return baseInstant.plusMillis(totalMillisInDay)
    }

    /**
     * Decimal year from Julian Day, used for Delta-T polynomials.
     */
    fun decimalYearFromJd(jd: Double): Double =
        2000.0 + (jd - JD_J2000) / 365.25

    /**
     * Computes Delta-T = TT - UT (in seconds) using Espenak & Meeus (NASA TP-2006-214141)
     * polynomial expressions covering 1900 to 2150+ (and extended historical/future ranges).
     */
    fun deltaTSeconds(decimalYear: Double): Double {
        val y = decimalYear
        return when {
            y < 1800.0 -> {
                val t = (y - 1820.0) / 100.0
                -20.0 + 32.0 * t * t
            }
            y < 1860.0 -> {
                val t = y - 1800.0
                13.72 - 0.332447 * t + 0.0068612 * t * t + 0.0041116 * t * t * t -
                    0.00037436 * t * t * t * t + 0.0000121272 * t * t * t * t * t -
                    0.0000001699 * t * t * t * t * t * t + 0.000000000875 * t * t * t * t * t * t * t
            }
            y < 1900.0 -> {
                val t = y - 1860.0
                7.62 + 0.5737 * t - 0.251754 * t * t + 0.01680668 * t * t * t -
                    0.0004473624 * t * t * t * t + t * t * t * t * t / 233174.0
            }
            y < 1920.0 -> {
                val t = y - 1900.0
                -2.79 + 1.494119 * t - 0.0598939 * t * t + 0.0061966 * t * t * t -
                    0.000197 * t * t * t * t
            }
            y < 1941.0 -> {
                val t = y - 1920.0
                21.20 + 0.84493 * t - 0.076100 * t * t + 0.0020936 * t * t * t
            }
            y < 1961.0 -> {
                val t = y - 1950.0
                29.07 + 0.407 * t - t * t / 233.0 + t * t * t / 2547.0
            }
            y < 1986.0 -> {
                val t = y - 1975.0
                45.45 + 1.067 * t - t * t / 260.0 - t * t * t / 718.0
            }
            y < 2005.0 -> {
                val t = y - 2000.0
                63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t * t * t +
                    0.000651814 * t * t * t * t + 0.00002373599 * t * t * t * t * t
            }
            y < 2050.0 -> {
                val t = y - 2000.0
                62.92 + 0.32217 * t + 0.005589 * t * t
            }
            y <= 2150.0 -> {
                val u = (y - 1820.0) / 100.0
                -20.0 + 32.0 * u * u - 0.5628 * (2150.0 - y)
            }
            else -> {
                val u = (y - 1820.0) / 100.0
                -20.0 + 32.0 * u * u
            }
        }
    }

    /**
     * Converts a UT Julian Day to Terrestrial Time Julian Ephemeris Day (JDE = JD_UT + DeltaT / 86400).
     */
    fun utToTtJulianDay(jdUt: Double): Double {
        val dt = deltaTSeconds(decimalYearFromJd(jdUt))
        return jdUt + dt / SECONDS_PER_DAY
    }

    /**
     * Converts a UT [Instant] directly to Terrestrial Time JDE.
     */
    fun toJde(instant: Instant): Double = utToTtJulianDay(toJulianDay(instant))

    /**
     * Julian centuries since J2000.0.
     */
    fun julianCenturies(jd: Double): Double = (jd - JD_J2000) / DAYS_PER_JULIAN_CENTURY

    /**
     * Greenwich Mean Sidereal Time (GMST) in degrees in [0, 360) for a UT Julian Day (Meeus Eq. 12.4).
     */
    fun greenwichMeanSiderealTimeDeg(jdUt: Double): Double {
        val d = jdUt - JD_J2000
        val t = d / DAYS_PER_JULIAN_CENTURY
        val theta0 = 280.46061837 +
            360.98564736629 * d +
            0.000387933 * t * t -
            (t * t * t) / 38710000.0
        return normalizeDegrees(theta0)
    }

    /**
     * Greenwich Apparent Sidereal Time (GAST) in degrees in [0, 360) for a UT Julian Day,
     * applying the equation of the equinoxes (DeltaPsi * cos(trueObliquity)) from Meeus Ch. 12 & 22.
     */
    fun greenwichApparentSiderealTimeDeg(jdUt: Double): Double {
        val gmst = greenwichMeanSiderealTimeDeg(jdUt)
        val jde = utToTtJulianDay(jdUt)
        val nutation = SolarPosition.computeNutation(jde)
        val eqEquinoxesDeg = nutation.deltaPsiDeg * cos(Math.toRadians(nutation.trueObliquityDeg))
        return normalizeDegrees(gmst + eqEquinoxesDeg)
    }

    /**
     * Local Apparent Sidereal Time (LAST) in degrees in [0, 360) for an observer at east-positive [longitudeDeg].
     */
    fun localApparentSiderealTimeDeg(jdUt: Double, longitudeDeg: Double): Double =
        normalizeDegrees(greenwichApparentSiderealTimeDeg(jdUt) + longitudeDeg)

    /**
     * Normalizes any angle in degrees into [0.0, 360.0).
     */
    fun normalizeDegrees(deg: Double): Double {
        val mod = deg % 360.0
        val res = if (mod < 0.0) mod + 360.0 else mod
        return if (res >= 360.0) 0.0 else res
    }

    /**
     * Wraps an angle in degrees into [-180.0, 180.0).
     */
    fun wrapSigned180(deg: Double): Double {
        val d = normalizeDegrees(deg)
        return if (d >= 180.0) d - 360.0 else d
    }
}
