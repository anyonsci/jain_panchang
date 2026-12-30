package com.example.jainpanchang.astronomy

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor

/**
 * Complete month-level data for rendering a geocentric Jain tithi graph and daily Udaya tithis.
 */
data class MonthGraphData(
    val yearMonth: YearMonth,
    val location: GeoLocation,
    val samples: List<TithiSample>,
    val sunriseInstants: List<Instant?>,
    val sunriseTithis: List<SunriseTithiResult>,
    val transitions: List<TithiTransition>
)

/**
 * Pure-Kotlin geocentric astronomical engine for ecliptic lunar-solar elongation, Udaya Tithi,
 * tithi boundary root-finding, and month-level tithi graph generation.
 */
object TithiAstronomy {

    private const val TRANSITION_BRACKET_STEP_SECONDS = 900L // 15 minutes
    private const val TITHI_BOUNDARY_STEP_SECONDS = 3600L // 1 hour
    private const val NEW_MOON_STEP_SECONDS = 21600L // 6 hours
    private const val BISECTION_TOLERANCE_MILLIS = 100L
    private const val BISECTION_MAX_ITERATIONS = 30

    /**
     * Computes true Lahiri (Chitrapaksha) ayanamsa in degrees at Terrestrial Time [jde],
     * combining the IAE mean precession term with Meeus Ch. 22 nutation in longitude.
     */
    fun computeLahiriAyanamsaDeg(jde: Double): Double {
        val t = JulianTime.julianCenturies(jde)
        val meanAyanamsa = 23.8530556 + 1.3960417 * t + 0.000308 * t * t
        val nutation = SolarPosition.computeNutation(jde)
        return meanAyanamsa + nutation.deltaPsiDeg
    }

    /**
     * Computes sidereal (Nirayana / Lahiri) solar ecliptic longitude in [0.0, 360.0) at [instant].
     */
    fun computeSiderealSolarLongitudeDeg(instant: Instant): Double {
        val jdUt = JulianTime.toJulianDay(instant)
        val jde = JulianTime.utToTtJulianDay(jdUt)
        val sun = SolarPosition.computeSolarPosition(jde)
        val ayanamsa = computeLahiriAyanamsaDeg(jde)
        return JulianTime.normalizeDegrees(sun.apparentLongitudeDeg - ayanamsa)
    }

    /**
     * Computes discrete tithi number in 1..30 at [instant].
     */
    fun tithiNumberAt(instant: Instant): Int =
        tithiNumberFromElongation(computeElongationAt(instant))

    /**
     * Finds the exact start [Instant] of [targetTithiNumber] (1..30) preceding or containing [refInstant].
     */
    fun findTithiStartInstant(refInstant: Instant, targetTithiNumber: Int): Instant {
        require(targetTithiNumber in 1..30) { "targetTithiNumber must be in 1..30, was $targetTithiNumber" }
        var hi = refInstant
        var guard = 0
        while (tithiNumberAt(hi) != targetTithiNumber && guard < 48) {
            hi = hi.plusSeconds(TITHI_BOUNDARY_STEP_SECONDS)
            guard++
        }
        var lo = hi
        guard = 0
        while (tithiNumberAt(lo) == targetTithiNumber && guard < 48) {
            hi = lo
            lo = lo.minusSeconds(TITHI_BOUNDARY_STEP_SECONDS)
            guard++
        }
        val targetDeg = (targetTithiNumber - 1) * 12.0
        return bisectTransitionInstant(lo, hi, targetDeg)
    }

    /**
     * Finds the exact end [Instant] of [targetTithiNumber] (1..30) following or containing [refInstant].
     */
    fun findTithiEndInstant(refInstant: Instant, targetTithiNumber: Int): Instant {
        require(targetTithiNumber in 1..30) { "targetTithiNumber must be in 1..30, was $targetTithiNumber" }
        var lo = refInstant
        var guard = 0
        while (tithiNumberAt(lo) != targetTithiNumber && guard < 48) {
            lo = lo.minusSeconds(TITHI_BOUNDARY_STEP_SECONDS)
            guard++
        }
        var hi = lo
        guard = 0
        while (tithiNumberAt(hi) == targetTithiNumber && guard < 48) {
            lo = hi
            hi = hi.plusSeconds(TITHI_BOUNDARY_STEP_SECONDS)
            guard++
        }
        val targetDeg = (targetTithiNumber % 30) * 12.0
        return bisectTransitionInstant(lo, hi, targetDeg)
    }

    /**
     * Finds the exact geocentric New Moon (elongation = 0 deg) immediately preceding or at [refInstant].
     */
    fun findPrecedingNewMoon(refInstant: Instant): Instant {
        var late = refInstant
        var eLate = JulianTime.wrapSigned180(computeElongationAt(late))
        var guard = 0
        while (guard < 160) { // up to 40 days
            val early = late.minusSeconds(NEW_MOON_STEP_SECONDS)
            val eEarly = JulianTime.wrapSigned180(computeElongationAt(early))
            if (eEarly < 0.0 && eLate >= 0.0 && abs(eEarly) < 30.0 && abs(eLate) < 30.0) {
                return bisectTransitionInstant(early, late, 0.0)
            }
            late = early
            eLate = eEarly
            guard++
        }
        return refInstant.minusSeconds(29L * 86400L)
    }

    /**
     * Finds the exact geocentric New Moon (elongation = 0 deg) immediately following [precedingNewMoon].
     */
    fun findNextNewMoon(precedingNewMoon: Instant): Instant {
        var early = precedingNewMoon.plusSeconds(25L * 86400L)
        var eEarly = JulianTime.wrapSigned180(computeElongationAt(early))
        var guard = 0
        while (guard < 40) { // days 25..35
            val late = early.plusSeconds(NEW_MOON_STEP_SECONDS)
            val eLate = JulianTime.wrapSigned180(computeElongationAt(late))
            if (eEarly < 0.0 && eLate >= 0.0 && abs(eEarly) < 30.0 && abs(eLate) < 30.0) {
                return bisectTransitionInstant(early, late, 0.0)
            }
            early = late
            eEarly = eLate
            guard++
        }
        return precedingNewMoon.plusSeconds(30L * 86400L)
    }

    /**
     * Computes ecliptic lunar-solar elongation E = (lambdaMoon - lambdaSun) mod 360 in [0.0, 360.0).
     */
    fun computeElongationDeg(
        lambdaMoonDeg: Double,
        lambdaSunDeg: Double
    ): Double = JulianTime.normalizeDegrees(lambdaMoonDeg - lambdaSunDeg)

    /**
     * Computes the spherical Sun-Observer-Target (S-O-T) angular separation in [0.0, 180.0] using:
     * cos(psi) = cos(betaMoon) * cos(lambdaMoon - lambdaSun).
     *
     * Kept only as a separate NASA JPL Horizons "S-O-T" validation quantity, not for tithi elongation.
     */
    fun computeSphericalSotDeg(
        lambdaMoonDeg: Double,
        betaMoonDeg: Double,
        lambdaSunDeg: Double
    ): Double {
        val deltaLambda = JulianTime.normalizeDegrees(lambdaMoonDeg - lambdaSunDeg)
        val cosPsi = (cos(Math.toRadians(betaMoonDeg)) * cos(Math.toRadians(deltaLambda)))
            .coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cosPsi))
    }

    /**
     * Computes geocentric Sun and Moon apparent ecliptic longitudes and returns
     * elongation E = (lambdaMoon - lambdaSun) mod 360 in [0.0, 360.0).
     */
    fun computeElongationAt(instant: Instant): Double {
        val jdUt = JulianTime.toJulianDay(instant)
        val jde = JulianTime.utToTtJulianDay(jdUt)
        val sun = SolarPosition.computeSolarPosition(jde)
        val moon = LunarPosition.computeGeocentric(jde)
        return computeElongationDeg(
            lambdaMoonDeg = moon.apparentLongitudeDeg,
            lambdaSunDeg = sun.apparentLongitudeDeg
        )
    }

    /**
     * Computes continuous tithi value y = E / 12.0 in [0.0, 30.0).
     */
    fun tithiValueFromElongation(elongationDeg: Double): Double =
        (JulianTime.normalizeDegrees(elongationDeg) / 12.0).coerceIn(0.0, 29.999999999999)

    /**
     * Computes discrete tithi number in 1..30 (1..15 = Sud 1..15, 16..30 = Vad 1..15).
     */
    fun tithiNumberFromElongation(elongationDeg: Double): Int {
        val y = tithiValueFromElongation(elongationDeg)
        return (floor(y).toInt() + 1).coerceIn(1, 30)
    }

    /**
     * Formats tithi number 1..30 as "Sud 1".."Sud 15" or "Vad 1".."Vad 15".
     */
    fun formatTithiLabel(tithiNumber: Int): String {
        require(tithiNumber in 1..30) { "tithiNumber must be in 1..30, was $tithiNumber" }
        return if (tithiNumber <= 15) {
            "Sud $tithiNumber"
        } else {
            "Vad ${tithiNumber - 15}"
        }
    }

    /**
     * Computes the Udaya Tithi (tithi prevailing at sunrise) for local calendar date [date] at [location].
     * If the Sun does not rise on [date] (polar day/night), [SunriseTithiResult.sunriseUtc] is null and
     * the tithi is evaluated at local mean solar noon as a fallback.
     */
    fun sunriseTithi(
        date: LocalDate,
        location: GeoLocation
    ): SunriseTithiResult {
        val sunriseUtc = SolarPosition.computeSunriseUtc(
            date = date,
            latitudeDeg = location.latitudeDeg,
            longitudeDeg = location.longitudeDeg
        )
        val evalInstant = sunriseUtc ?: date.atTime(12, 0).atZone(location.zoneId()).toInstant()
        val elongation = computeElongationAt(evalInstant)
        val tithiValue = tithiValueFromElongation(elongation)
        val tithiNumber = tithiNumberFromElongation(elongation)
        return SunriseTithiResult(
            date = date,
            sunriseUtc = sunriseUtc,
            elongationDeg = elongation,
            tithiValue = tithiValue,
            tithiNumber = tithiNumber,
            tithiLabel = formatTithiLabel(tithiNumber)
        )
    }

    /**
     * Finds all geocentric tithi boundary transitions in [startInclusive, endInclusive] using bracketing +
     * bisection root-finding on wrapped (E - 12*k) to < 0.5 second accuracy, rounded to nearest second.
     *
     * Handles k = 0 (360 -> 0 deg boundary) and k = 15 (180 deg boundary) cleanly via wrapped signed
     * angular difference.
     */
    fun findTithiTransitions(
        startInclusive: Instant,
        endInclusive: Instant
    ): List<TithiTransition> {
        require(!endInclusive.isBefore(startInclusive)) {
            "endInclusive ($endInclusive) must not be before startInclusive ($startInclusive)"
        }

        val transitions = mutableListOf<TithiTransition>()
        var t1 = startInclusive
        var e1 = computeElongationAt(t1)

        while (t1.isBefore(endInclusive)) {
            val candidateNext = t1.plusSeconds(TRANSITION_BRACKET_STEP_SECONDS)
            val t2 = if (candidateNext.isAfter(endInclusive)) endInclusive else candidateNext
            val e2 = computeElongationAt(t2)

            val isFirstBracket = t1 == startInclusive
            for (k in 0 until 30) {
                val targetDeg = k * 12.0
                val d1 = JulianTime.wrapSigned180(e1 - targetDeg)
                val d2 = JulianTime.wrapSigned180(e2 - targetDeg)

                // Guard against antipodal +/-180 deg branch flips
                if (abs(d1) >= 30.0 || abs(d2) >= 30.0) continue

                val crossedForward = if (isFirstBracket) {
                    d1 <= 0.0 && d2 > 0.0
                } else {
                    d1 < 0.0 && d2 >= 0.0
                }
                if (!crossedForward) continue

                val transitionInstant = bisectTransitionInstant(
                    lowInstant = t1,
                    highInstant = t2,
                    targetDeg = targetDeg
                )

                if (!transitionInstant.isBefore(startInclusive) && !transitionInstant.isAfter(endInclusive)) {
                    val fromTithi = if (k == 0) 30 else k
                    val toTithi = if (k == 0) 1 else k + 1
                    transitions.add(
                        TithiTransition(
                            instant = transitionInstant,
                            k = k,
                            fromTithi = fromTithi,
                            toTithi = toTithi,
                            toLabel = formatTithiLabel(toTithi)
                        )
                    )
                }
            }

            t1 = t2
            e1 = e2
        }

        return transitions.sortedBy { it.instant }
    }

    private fun bisectTransitionInstant(
        lowInstant: Instant,
        highInstant: Instant,
        targetDeg: Double
    ): Instant {
        var lowMillis = lowInstant.toEpochMilli()
        var highMillis = highInstant.toEpochMilli()

        for (i in 0 until BISECTION_MAX_ITERATIONS) {
            if (highMillis - lowMillis <= BISECTION_TOLERANCE_MILLIS) break
            val midMillis = (lowMillis + highMillis) ushr 1
            val eMid = computeElongationAt(Instant.ofEpochMilli(midMillis))
            val dMid = JulianTime.wrapSigned180(eMid - targetDeg)
            if (dMid < 0.0) {
                lowMillis = midMillis
            } else {
                highMillis = midMillis
            }
        }

        val midMillis = (lowMillis + highMillis) / 2L
        val roundedSeconds = Math.floorDiv(midMillis + 500L, 1000L)
        return Instant.ofEpochSecond(roundedSeconds)
    }

    /**
     * Computes geocentric month-level graph data for [yearMonth] at [location]:
     * - samples every [sampleStepMinutes] from 00:00 on the 1st of the month to 23:59 on the last day
     *   in the location's timezone (with [TithiSample.isHourly] = true at local top-of-hour points),
     * - daily sunrise instants and Udaya Tithi results for each day of the month,
     * - exact geocentric tithi boundary transitions within the month.
     */
    fun computeMonthGraphData(
        yearMonth: YearMonth,
        location: GeoLocation,
        sampleStepMinutes: Int = 10
    ): MonthGraphData {
        require(sampleStepMinutes > 0) { "sampleStepMinutes must be positive, was $sampleStepMinutes" }
        val zoneId = location.zoneId()
        val startInstant = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant()
        val endSampleInstant = yearMonth.atEndOfMonth().atTime(23, 59).atZone(zoneId).toInstant()
        val endTransitionInstant = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().minusMillis(1)

        val stepSeconds = sampleStepMinutes * 60L
        val samples = mutableListOf<TithiSample>()
        var current = startInstant
        while (!current.isAfter(endSampleInstant)) {
            val zdt = ZonedDateTime.ofInstant(current, zoneId)
            val isHourly = zdt.minute == 0 && zdt.second == 0
            val elongation = computeElongationAt(current)
            val tithiValue = tithiValueFromElongation(elongation)
            val tithiNumber = tithiNumberFromElongation(elongation)
            samples.add(
                TithiSample(
                    instant = current,
                    elongationDeg = elongation,
                    tithiValue = tithiValue,
                    tithiNumber = tithiNumber,
                    isHourly = isHourly
                )
            )
            current = current.plusSeconds(stepSeconds)
        }

        val daysInMonth = yearMonth.lengthOfMonth()
        val sunriseResults = (1..daysInMonth).map { day ->
            sunriseTithi(yearMonth.atDay(day), location)
        }
        val sunriseInstants = sunriseResults.map { it.sunriseUtc }
        val transitions = findTithiTransitions(
            startInclusive = startInstant,
            endInclusive = endTransitionInstant
        )

        return MonthGraphData(
            yearMonth = yearMonth,
            location = location,
            samples = samples,
            sunriseInstants = sunriseInstants,
            sunriseTithis = sunriseResults,
            transitions = transitions
        )
    }
}
