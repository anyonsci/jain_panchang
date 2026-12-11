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
 * Complete month-level data for rendering a Jain tithi graph and daily Udaya tithis.
 */
data class MonthGraphData(
    val yearMonth: YearMonth,
    val location: GeoLocation,
    val mode: ObservationMode,
    val samples: List<TithiSample>,
    val sunriseInstants: List<Instant?>,
    val sunriseTithis: List<SunriseTithiResult>,
    val transitions: List<TithiTransition>
)

/**
 * Pure-Kotlin astronomical engine for spherical lunar-solar elongation, Udaya Tithi,
 * tithi boundary root-finding, and month-level tithi graph generation.
 */
object TithiAstronomy {

    private const val AU_IN_KM = 149_597_870.7
    private const val TRANSITION_BRACKET_STEP_SECONDS = 900L // 15 minutes
    private const val BISECTION_TOLERANCE_MILLIS = 100L
    private const val BISECTION_MAX_ITERATIONS = 30

    /**
     * Computes spherical lunar-solar elongation E in [0.0, 360.0) using:
     * cos(psi) = cos(betaMoon) * cos(deltaLambda), where deltaLambda = (lambdaMoon - lambdaSun) mod 360.
     * For deltaLambda in [0, 180), E = psi; for deltaLambda in [180, 360), E = 360 - psi.
     */
    fun computeElongationDeg(
        lambdaMoonDeg: Double,
        betaMoonDeg: Double,
        lambdaSunDeg: Double
    ): Double {
        val deltaLambda = JulianTime.normalizeDegrees(lambdaMoonDeg - lambdaSunDeg)
        val cosPsi = (cos(Math.toRadians(betaMoonDeg)) * cos(Math.toRadians(deltaLambda)))
            .coerceIn(-1.0, 1.0)
        val psiDeg = Math.toDegrees(acos(cosPsi))
        val rawElongation = if (deltaLambda < 180.0) psiDeg else 360.0 - psiDeg
        return JulianTime.normalizeDegrees(rawElongation)
    }

    /**
     * Computes Sun apparent ecliptic longitude (applying topocentric parallax when [mode] is TOPOCENTRIC)
     * and Moon apparent ecliptic coordinates, returning elongation E in [0.0, 360.0).
     */
    fun computeElongationAt(
        instant: Instant,
        location: GeoLocation? = null,
        mode: ObservationMode = ObservationMode.GEOCENTRIC
    ): Double {
        val jdUt = JulianTime.toJulianDay(instant)
        val jde = JulianTime.utToTtJulianDay(jdUt)
        val sun = SolarPosition.computeSolarPosition(jde)
        val moon = LunarPosition.computePosition(instant, location, mode)

        val sunLambdaDeg = if (mode == ObservationMode.TOPOCENTRIC) {
            val obs = requireNotNull(location) {
                "GeoLocation is required when mode is ObservationMode.TOPOCENTRIC"
            }
            val lastDeg = JulianTime.localApparentSiderealTimeDeg(jdUt, obs.longitudeDeg)
            val sinPiSun = (LunarPosition.WGS84_EQUATORIAL_RADIUS_KM / (sun.radiusVectorAu * AU_IN_KM))
                .coerceIn(-1.0, 1.0)
            val (raPrime, declPrime) = LunarPosition.applyTopocentricParallax(
                raDeg = sun.rightAscensionDeg,
                declDeg = sun.declinationDeg,
                sinPi = sinPiSun,
                observerLatDeg = obs.latitudeDeg,
                elevationMeters = obs.elevationMeters,
                localApparentSiderealTimeDeg = lastDeg
            )
            val (lambdaPrime, _) = LunarPosition.equatorialToEcliptic(
                raDeg = raPrime,
                declDeg = declPrime,
                obliquityDeg = sun.trueObliquityDeg
            )
            lambdaPrime
        } else {
            sun.apparentLongitudeDeg
        }

        return computeElongationDeg(
            lambdaMoonDeg = moon.apparentLongitudeDeg,
            betaMoonDeg = moon.latitudeDeg,
            lambdaSunDeg = sunLambdaDeg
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
        location: GeoLocation,
        mode: ObservationMode = ObservationMode.GEOCENTRIC
    ): SunriseTithiResult {
        val sunriseUtc = SolarPosition.computeSunriseUtc(
            date = date,
            latitudeDeg = location.latitudeDeg,
            longitudeDeg = location.longitudeDeg
        )
        val evalInstant = sunriseUtc ?: date.atTime(12, 0).atZone(location.zoneId()).toInstant()
        val elongation = computeElongationAt(evalInstant, location, mode)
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
     * Finds all tithi boundary transitions in [startInclusive, endInclusive] using bracketing +
     * bisection root-finding on wrapped (E - 12*k) to < 0.5 second accuracy, rounded to nearest second.
     *
     * Handles k = 0 (360 -> 0 deg boundary) and k = 15 (180 deg boundary) cleanly via wrapped signed
     * angular difference.
     */
    fun findTithiTransitions(
        startInclusive: Instant,
        endInclusive: Instant,
        location: GeoLocation? = null,
        mode: ObservationMode = ObservationMode.GEOCENTRIC
    ): List<TithiTransition> {
        require(!endInclusive.isBefore(startInclusive)) {
            "endInclusive ($endInclusive) must not be before startInclusive ($startInclusive)"
        }
        require(mode == ObservationMode.GEOCENTRIC || location != null) {
            "GeoLocation is required when mode is ObservationMode.TOPOCENTRIC"
        }

        val transitions = mutableListOf<TithiTransition>()
        var t1 = startInclusive
        var e1 = computeElongationAt(t1, location, mode)

        while (t1.isBefore(endInclusive)) {
            val candidateNext = t1.plusSeconds(TRANSITION_BRACKET_STEP_SECONDS)
            val t2 = if (candidateNext.isAfter(endInclusive)) endInclusive else candidateNext
            val e2 = computeElongationAt(t2, location, mode)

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
                    targetDeg = targetDeg,
                    location = location,
                    mode = mode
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
        targetDeg: Double,
        location: GeoLocation?,
        mode: ObservationMode
    ): Instant {
        var lowMillis = lowInstant.toEpochMilli()
        var highMillis = highInstant.toEpochMilli()

        for (i in 0 until BISECTION_MAX_ITERATIONS) {
            if (highMillis - lowMillis <= BISECTION_TOLERANCE_MILLIS) break
            val midMillis = (lowMillis + highMillis) ushr 1
            val eMid = computeElongationAt(Instant.ofEpochMilli(midMillis), location, mode)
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
     * Computes month-level graph data for [yearMonth] at [location] in [mode]:
     * - samples every [sampleStepMinutes] from 00:00 on the 1st of the month to 23:59 on the last day
     *   in the location's timezone (with [TithiSample.isHourly] = true at local top-of-hour points),
     * - daily sunrise instants and Udaya Tithi results for each day of the month,
     * - exact tithi boundary transitions within the month.
     */
    fun computeMonthGraphData(
        yearMonth: YearMonth,
        location: GeoLocation,
        mode: ObservationMode = ObservationMode.GEOCENTRIC,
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
            val elongation = computeElongationAt(current, location, mode)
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
            sunriseTithi(yearMonth.atDay(day), location, mode)
        }
        val sunriseInstants = sunriseResults.map { it.sunriseUtc }
        val transitions = findTithiTransitions(
            startInclusive = startInstant,
            endInclusive = endTransitionInstant,
            location = location,
            mode = mode
        )

        return MonthGraphData(
            yearMonth = yearMonth,
            location = location,
            mode = mode,
            samples = samples,
            sunriseInstants = sunriseInstants,
            sunriseTithis = sunriseResults,
            transitions = transitions
        )
    }
}
