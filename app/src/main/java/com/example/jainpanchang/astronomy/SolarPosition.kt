package com.example.jainpanchang.astronomy

import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nutation in longitude, nutation in obliquity, and obliquity of the ecliptic (Meeus Ch. 22).
 */
data class NutationResult(
    val deltaPsiDeg: Double,
    val deltaEpsilonDeg: Double,
    val meanObliquityDeg: Double,
    val trueObliquityDeg: Double
)

/**
 * Apparent geocentric solar coordinates and equation of time (Meeus Ch. 25 & 28).
 */
data class SolarCoordinates(
    val geometricMeanLongitudeDeg: Double,
    val equationOfCenterDeg: Double,
    val trueLongitudeDeg: Double,
    val apparentLongitudeDeg: Double,
    val radiusVectorAu: Double,
    val rightAscensionDeg: Double,
    val declinationDeg: Double,
    val trueObliquityDeg: Double,
    val equationOfTimeMinutes: Double
)

/**
 * Solar position, IAU 1980 nutation (Meeus Ch. 22), and iterative sunrise computation.
 */
object SolarPosition {

    private const val ABERRATION_CONSTANT_ARCSEC = 20.4898
    private const val ARCSEC_PER_DEGREE = 3600.0
    private const val TENTH_MAS_TO_DEG = 1.0 / 36_000_000.0 // 0.0001 arcsec -> degrees

    private data class NutationTerm(
        val d: Int,
        val m: Int,
        val mp: Int,
        val f: Int,
        val omega: Int,
        val sin0: Double,
        val sin1: Double,
        val cos0: Double,
        val cos1: Double
    )

    // Full 63-term Table 22.A from Jean Meeus, "Astronomical Algorithms" (2nd ed., pp. 144-146),
    // based on the IAU 1980 Theory of Nutation.
    private val TABLE_22A = arrayOf(
        NutationTerm(0, 0, 0, 0, 1, -171996.0, -174.2, 92025.0, 8.9),
        NutationTerm(-2, 0, 0, 2, 2, -13187.0, -1.6, 5736.0, -3.1),
        NutationTerm(0, 0, 0, 2, 2, -2274.0, -0.2, 977.0, -0.5),
        NutationTerm(0, 0, 0, 0, 2, 2062.0, 0.2, -895.0, 0.5),
        NutationTerm(0, 1, 0, 0, 0, 1426.0, -3.4, 54.0, -0.1),
        NutationTerm(0, 0, 1, 0, 0, 712.0, 0.1, -7.0, 0.0),
        NutationTerm(-2, 1, 0, 2, 2, -517.0, 1.2, 224.0, -0.6),
        NutationTerm(0, 0, 0, 2, 1, -386.0, -0.4, 200.0, 0.0),
        NutationTerm(0, 0, 1, 2, 2, -301.0, 0.0, 129.0, -0.1),
        NutationTerm(-2, -1, 0, 2, 2, 217.0, -0.5, -95.0, 0.3),
        NutationTerm(-2, 0, 1, 0, 0, -158.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 0, 0, 2, 1, 129.0, 0.1, -70.0, 0.0),
        NutationTerm(0, 0, -1, 2, 2, 123.0, 0.0, -53.0, 0.0),
        NutationTerm(2, 0, 0, 0, 0, 63.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, 1, 0, 1, 63.0, 0.1, -33.0, 0.0),
        NutationTerm(2, 0, -1, 2, 2, -59.0, 0.0, 26.0, 0.0),
        NutationTerm(0, 0, -1, 0, 1, -58.0, -0.1, 32.0, 0.0),
        NutationTerm(0, 0, 1, 2, 1, -51.0, 0.0, 27.0, 0.0),
        NutationTerm(-2, 0, 2, 0, 0, 48.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, -2, 2, 1, 46.0, 0.0, -24.0, 0.0),
        NutationTerm(2, 0, 0, 2, 2, -38.0, 0.0, 16.0, 0.0),
        NutationTerm(0, 0, 2, 2, 2, -31.0, 0.0, 13.0, 0.0),
        NutationTerm(0, 0, 2, 0, 0, 29.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 0, 1, 2, 2, 29.0, 0.0, -12.0, 0.0),
        NutationTerm(0, 0, 0, 2, 0, 26.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 0, 0, 2, 0, -22.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, -1, 2, 1, 21.0, 0.0, -10.0, 0.0),
        NutationTerm(0, 2, 0, 0, 0, 17.0, -0.1, 0.0, 0.0),
        NutationTerm(2, 0, -1, 0, 1, 16.0, 0.0, -8.0, 0.0),
        NutationTerm(-2, 2, 0, 2, 2, -16.0, 0.1, 7.0, 0.0),
        NutationTerm(0, 1, 0, 0, 1, -15.0, 0.0, 9.0, 0.0),
        NutationTerm(-2, 0, 1, 0, 1, -13.0, 0.0, 7.0, 0.0),
        NutationTerm(0, -1, 0, 0, 1, -12.0, 0.0, 6.0, 0.0),
        NutationTerm(0, 0, 2, -2, 0, 11.0, 0.0, 0.0, 0.0),
        NutationTerm(2, 0, -1, 2, 1, -10.0, 0.0, 5.0, 0.0),
        NutationTerm(2, 0, 1, 2, 2, -8.0, 0.0, 3.0, 0.0),
        NutationTerm(0, 1, 0, 2, 2, 7.0, 0.0, -3.0, 0.0),
        NutationTerm(-2, 1, 1, 0, 0, -7.0, 0.0, 0.0, 0.0),
        NutationTerm(0, -1, 0, 2, 2, -7.0, 0.0, 3.0, 0.0),
        NutationTerm(2, 0, 0, 2, 1, -7.0, 0.0, 3.0, 0.0),
        NutationTerm(2, 0, 1, 0, 0, 6.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 0, 2, 2, 2, 6.0, 0.0, -3.0, 0.0),
        NutationTerm(-2, 0, 1, 2, 1, 6.0, 0.0, -3.0, 0.0),
        NutationTerm(2, 0, -2, 0, 1, -6.0, 0.0, 3.0, 0.0),
        NutationTerm(2, 0, 0, 0, 1, -6.0, 0.0, 3.0, 0.0),
        NutationTerm(0, -1, 1, 0, 0, 5.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, -1, 0, 2, 1, -5.0, 0.0, 3.0, 0.0),
        NutationTerm(-2, 0, 0, 0, 1, -5.0, 0.0, 3.0, 0.0),
        NutationTerm(0, 0, 2, 2, 1, -5.0, 0.0, 3.0, 0.0),
        NutationTerm(-2, 0, 2, 0, 1, 4.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 1, 0, 2, 1, 4.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, 1, -2, 0, 4.0, 0.0, 0.0, 0.0),
        NutationTerm(-1, 0, 1, 0, 0, -4.0, 0.0, 0.0, 0.0),
        NutationTerm(-2, 1, 0, 0, 0, -4.0, 0.0, 0.0, 0.0),
        NutationTerm(1, 0, 0, 0, 0, -4.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, 1, 2, 0, 3.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, -2, 2, 2, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(-1, -1, 1, 0, 0, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 1, 1, 0, 0, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(0, -1, 1, 2, 2, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(2, -1, -1, 2, 2, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(0, 0, 3, 2, 2, -3.0, 0.0, 0.0, 0.0),
        NutationTerm(2, -1, 0, 2, 2, -3.0, 0.0, 0.0, 0.0)
    )

    /**
     * Computes nutation in longitude, nutation in obliquity, and obliquity of the ecliptic
     * at Terrestrial Time [jde] using Meeus Ch. 22 (Table 22.A and Eq. 22.2).
     */
    fun computeNutation(jde: Double): NutationResult {
        val t = JulianTime.julianCenturies(jde)
        val t2 = t * t
        val t3 = t2 * t

        // Fundamental arguments (Meeus Ch. 22, p. 143), in degrees
        val d = 297.85036 + 445267.111480 * t - 0.0019142 * t2 + t3 / 189474.0
        val m = 357.52772 + 35999.050340 * t - 0.0001603 * t2 - t3 / 300000.0
        val mp = 134.96298 + 477198.867398 * t + 0.0086972 * t2 + t3 / 56250.0
        val f = 93.27191 + 483202.017538 * t - 0.0036825 * t2 + t3 / 327270.0
        val omega = 125.04452 - 1934.136261 * t + 0.0020708 * t2 + t3 / 450000.0

        var sumPsi = 0.0
        var sumEps = 0.0

        for (term in TABLE_22A) {
            val argDeg = term.d * d + term.m * m + term.mp * mp + term.f * f + term.omega * omega
            val argRad = Math.toRadians(argDeg)
            sumPsi += (term.sin0 + term.sin1 * t) * sin(argRad)
            sumEps += (term.cos0 + term.cos1 * t) * cos(argRad)
        }

        val deltaPsiDeg = sumPsi * TENTH_MAS_TO_DEG
        val deltaEpsilonDeg = sumEps * TENTH_MAS_TO_DEG

        // Mean obliquity of the ecliptic (Meeus Eq. 22.2)
        val meanObliquityArcsec = 84381.448 - 46.8150 * t - 0.00059 * t2 + 0.001813 * t3
        val meanObliquityDeg = meanObliquityArcsec / ARCSEC_PER_DEGREE
        val trueObliquityDeg = meanObliquityDeg + deltaEpsilonDeg

        return NutationResult(
            deltaPsiDeg = deltaPsiDeg,
            deltaEpsilonDeg = deltaEpsilonDeg,
            meanObliquityDeg = meanObliquityDeg,
            trueObliquityDeg = trueObliquityDeg
        )
    }

    /**
     * Computes apparent solar coordinates at Terrestrial Time [jde] using Meeus Ch. 25,
     * including geometric mean longitude, equation of center, nutation DeltaPsi, and -20.4898/R aberration.
     */
    fun computeSolarPosition(jde: Double): SolarCoordinates {
        val t = JulianTime.julianCenturies(jde)
        val t2 = t * t

        // Geometric mean longitude of the Sun (deg), referred to mean equinox of date
        val l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t2
        val l0Norm = JulianTime.normalizeDegrees(l0)

        // Mean anomaly of the Sun (deg)
        val mDeg = 357.52911 + 35999.05029 * t - 0.0001537 * t2
        val mRad = Math.toRadians(mDeg)

        // Eccentricity of Earth's orbit
        val e = 0.016708634 - 0.000042037 * t - 0.0000001267 * t2

        // Sun's equation of the center (deg)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t2) * sin(mRad) +
            (0.019993 - 0.000101 * t) * sin(2.0 * mRad) +
            0.000289 * sin(3.0 * mRad)

        val trueLon = JulianTime.normalizeDegrees(l0Norm + c)
        val trueAnomalyRad = Math.toRadians(mDeg + c)

        // Radius vector R in AU (Meeus Eq. 25.5)
        val r = (1.000001018 * (1.0 - e * e)) / (1.0 + e * cos(trueAnomalyRad))

        // Nutation and aberration (-20.4898 / R arcseconds)
        val nutation = computeNutation(jde)
        val aberrationDeg = -(ABERRATION_CONSTANT_ARCSEC / ARCSEC_PER_DEGREE) / r
        val apparentLon = JulianTime.normalizeDegrees(trueLon + nutation.deltaPsiDeg + aberrationDeg)

        // Equatorial coordinates (RA, Declination) using true obliquity
        val lambdaRad = Math.toRadians(apparentLon)
        val epsRad = Math.toRadians(nutation.trueObliquityDeg)

        val raDeg = JulianTime.normalizeDegrees(
            Math.toDegrees(atan2(cos(epsRad) * sin(lambdaRad), cos(lambdaRad)))
        )
        val declDeg = Math.toDegrees(
            asin((sin(epsRad) * sin(lambdaRad)).coerceIn(-1.0, 1.0))
        )

        // Equation of Time (Meeus Ch. 28, Eq. 28.1)
        val eotDeg = JulianTime.wrapSigned180(
            l0Norm - 0.0057183 - raDeg + nutation.deltaPsiDeg * cos(epsRad)
        )
        val eotMinutes = eotDeg * 4.0

        return SolarCoordinates(
            geometricMeanLongitudeDeg = l0Norm,
            equationOfCenterDeg = c,
            trueLongitudeDeg = trueLon,
            apparentLongitudeDeg = apparentLon,
            radiusVectorAu = r,
            rightAscensionDeg = raDeg,
            declinationDeg = declDeg,
            trueObliquityDeg = nutation.trueObliquityDeg,
            equationOfTimeMinutes = eotMinutes
        )
    }

    /**
     * Convenience overload computing apparent solar position from a UT [Instant].
     */
    fun computeSolarPosition(instant: Instant): SolarCoordinates =
        computeSolarPosition(JulianTime.toJde(instant))

    /**
     * Computes sunrise instant in UTC for local solar date [date] at ([latitudeDeg], [longitudeDeg]),
     * using the standard sunrise equation with [altitudeDeg] (default -0.833 deg for refraction + solar disc),
     * refined iteratively with solar declination and equation of time at the sunrise estimate.
     *
     * Returns null if the Sun does not rise on that date (polar day or polar night).
     */
    fun computeSunriseUtc(
        date: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        altitudeDeg: Double = -0.833
    ): Instant? = computeSunEventUtc(
        date = date,
        latitudeDeg = latitudeDeg,
        longitudeDeg = longitudeDeg,
        isSunrise = true,
        altitudeDeg = altitudeDeg
    )

    /**
     * Computes sunset instant in UTC for local solar date [date] at ([latitudeDeg], [longitudeDeg]),
     * using the standard sunset equation with [altitudeDeg] (default -0.833 deg for refraction + solar disc),
     * refined iteratively with solar declination and equation of time at the sunset estimate.
     *
     * Returns null if the Sun does not set on that date (polar day or polar night).
     */
    fun computeSunsetUtc(
        date: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        altitudeDeg: Double = -0.833
    ): Instant? = computeSunEventUtc(
        date = date,
        latitudeDeg = latitudeDeg,
        longitudeDeg = longitudeDeg,
        isSunrise = false,
        altitudeDeg = altitudeDeg
    )

    private fun computeSunEventUtc(
        date: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        isSunrise: Boolean,
        altitudeDeg: Double
    ): Instant? {
        val latRad = Math.toRadians(latitudeDeg)
        val altRad = Math.toRadians(altitudeDeg)
        val sinLat = sin(latRad)
        val cosLat = cos(latRad)
        if (abs(cosLat) < 1e-12) return null

        // Local mean solar noon on the requested calendar date
        val jdLocalMeanNoon = JulianTime.toJulianDay(date.year, date.monthValue, date.dayOfMonth, 12, 0, 0.0) -
            longitudeDeg / 360.0

        var jdEstimate = jdLocalMeanNoon
        val sinAlt = sin(altRad)

        for (i in 0 until 8) {
            val jde = JulianTime.utToTtJulianDay(jdEstimate)
            val solar = computeSolarPosition(jde)
            val declRad = Math.toRadians(solar.declinationDeg)

            val cosH0 = (sinAlt - sinLat * sin(declRad)) / (cosLat * cos(declRad))
            if (cosH0 < -1.0 || cosH0 > 1.0) {
                return null
            }

            // Sunrise hour angle is negative (east of meridian); sunset is positive (west of meridian)
            val absH0Deg = Math.toDegrees(acos(cosH0.coerceIn(-1.0, 1.0)))
            val h0Deg = if (isSunrise) -absH0Deg else absH0Deg
            val refinedJd = jdLocalMeanNoon - solar.equationOfTimeMinutes / 1440.0 + h0Deg / 360.0
            val diff = abs(refinedJd - jdEstimate)
            jdEstimate = refinedJd
            if (diff < 1e-9) {
                break
            }
        }

        return JulianTime.toInstant(jdEstimate)
    }
}
