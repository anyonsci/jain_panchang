package com.example.jainpanchang.astronomy

import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Lunar apparent ecliptic and equatorial coordinates.
 */
data class LunarCoordinates(
    val meanLongitudeDeg: Double,
    val apparentLongitudeDeg: Double,
    val latitudeDeg: Double,
    val distanceKm: Double,
    val horizontalParallaxDeg: Double,
    val rightAscensionDeg: Double,
    val declinationDeg: Double
)

/**
 * Lunar position calculator implementing Meeus Ch. 47 (full Table 47.A/B 60-term series,
 * A1/A2/A3 corrections, eccentricity factor E, and nutation DeltaPsi) and rigorous
 * Meeus Ch. 40 topocentric parallax using WGS84 ellipsoid constants.
 */
object LunarPosition {

    // WGS84 ellipsoid constants
    const val WGS84_EQUATORIAL_RADIUS_M = 6_378_137.0
    const val WGS84_EQUATORIAL_RADIUS_KM = 6378.137
    const val WGS84_FLATTENING = 1.0 / 298.257223563

    private data class LonDistTerm(
        val d: Int,
        val m: Int,
        val mp: Int,
        val f: Int,
        val sigmaL: Double,
        val sigmaR: Double
    )

    private data class LatTerm(
        val d: Int,
        val m: Int,
        val mp: Int,
        val f: Int,
        val sigmaB: Double
    )

    // Full 60-term Table 47.A from Jean Meeus, "Astronomical Algorithms" (2nd ed., pp. 339-340).
    // Columns: D, M, M', F, Sigma_l (0.000001 deg), Sigma_r (0.001 km).
    private val TABLE_47A = arrayOf(
        LonDistTerm(0, 0, 1, 0, 6288774.0, -20905355.0),
        LonDistTerm(2, 0, -1, 0, 1274027.0, -3699111.0),
        LonDistTerm(2, 0, 0, 0, 658314.0, -2955968.0),
        LonDistTerm(0, 0, 2, 0, 213618.0, -569925.0),
        LonDistTerm(0, 1, 0, 0, -185116.0, 48888.0),
        LonDistTerm(0, 0, 0, 2, -114332.0, -3149.0),
        LonDistTerm(2, 0, -2, 0, 58793.0, 246158.0),
        LonDistTerm(2, -1, -1, 0, 57066.0, -152138.0),
        LonDistTerm(2, 0, 1, 0, 53322.0, -170733.0),
        LonDistTerm(2, -1, 0, 0, 45758.0, -204586.0),
        LonDistTerm(0, 1, -1, 0, -40923.0, -129620.0),
        LonDistTerm(1, 0, 0, 0, -34720.0, 108743.0),
        LonDistTerm(0, 1, 1, 0, -30383.0, 104755.0),
        LonDistTerm(2, 0, 0, -2, 15327.0, 10321.0),
        LonDistTerm(0, 0, 1, 2, -12528.0, 0.0),
        LonDistTerm(0, 0, 1, -2, 10980.0, 79661.0),
        LonDistTerm(4, 0, -1, 0, 10675.0, -34782.0),
        LonDistTerm(0, 0, 3, 0, 10034.0, -23210.0),
        LonDistTerm(4, 0, -2, 0, 8548.0, -21636.0),
        LonDistTerm(2, 1, -1, 0, -7888.0, 24208.0),
        LonDistTerm(2, 1, 0, 0, -6766.0, 30824.0),
        LonDistTerm(1, 0, -1, 0, -5163.0, -8379.0),
        LonDistTerm(1, 1, 0, 0, 4987.0, -16675.0),
        LonDistTerm(2, -1, 1, 0, 4036.0, -12831.0),
        LonDistTerm(2, 0, 2, 0, 3994.0, -10445.0),
        LonDistTerm(4, 0, 0, 0, 3861.0, -11650.0),
        LonDistTerm(2, 0, -3, 0, 3665.0, 14403.0),
        LonDistTerm(0, 1, -2, 0, -2689.0, -7003.0),
        LonDistTerm(2, 0, -1, 2, -2602.0, 0.0),
        LonDistTerm(2, -1, -2, 0, 2390.0, 10056.0),
        LonDistTerm(1, 0, 1, 0, -2348.0, 6322.0),
        LonDistTerm(2, -2, 0, 0, 2236.0, -9884.0),
        LonDistTerm(0, 1, 2, 0, -2120.0, 5751.0),
        LonDistTerm(0, 2, 0, 0, -2069.0, 0.0),
        LonDistTerm(2, -2, -1, 0, 2048.0, -4950.0),
        LonDistTerm(2, 0, 1, -2, -1773.0, 4130.0),
        LonDistTerm(2, 0, 0, 2, -1595.0, 0.0),
        LonDistTerm(4, -1, -1, 0, 1215.0, -3958.0),
        LonDistTerm(0, 0, 2, 2, -1110.0, 0.0),
        LonDistTerm(3, 0, -1, 0, -892.0, 3258.0),
        LonDistTerm(2, 1, 1, 0, -810.0, 2616.0),
        LonDistTerm(4, -1, -2, 0, 759.0, -1897.0),
        LonDistTerm(0, 2, -1, 0, -713.0, -2117.0),
        LonDistTerm(2, 2, -1, 0, -700.0, 2354.0),
        LonDistTerm(2, 1, -2, 0, 691.0, 0.0),
        LonDistTerm(2, -1, 0, -2, 596.0, 0.0),
        LonDistTerm(4, 0, 1, 0, 549.0, -1423.0),
        LonDistTerm(0, 0, 4, 0, 537.0, -1117.0),
        LonDistTerm(4, -1, 0, 0, 520.0, -1571.0),
        LonDistTerm(1, 0, -2, 0, -487.0, -1739.0),
        LonDistTerm(2, 1, 0, -2, -399.0, 0.0),
        LonDistTerm(0, 0, 2, -2, -381.0, -4421.0),
        LonDistTerm(1, 1, 1, 0, 351.0, 0.0),
        LonDistTerm(3, 0, -2, 0, -340.0, 0.0),
        LonDistTerm(4, 0, -3, 0, 330.0, 0.0),
        LonDistTerm(2, -1, 2, 0, 327.0, 0.0),
        LonDistTerm(0, 2, 1, 0, -323.0, 1165.0),
        LonDistTerm(1, 1, -1, 0, 299.0, 0.0),
        LonDistTerm(2, 0, 3, 0, 294.0, 0.0),
        LonDistTerm(2, 0, -1, -2, 0.0, 8752.0)
    )

    // Full 60-term Table 47.B from Jean Meeus, "Astronomical Algorithms" (2nd ed., p. 341).
    // Columns: D, M, M', F, Sigma_b (0.000001 deg).
    private val TABLE_47B = arrayOf(
        LatTerm(0, 0, 0, 1, 5128122.0),
        LatTerm(0, 0, 1, 1, 280602.0),
        LatTerm(0, 0, 1, -1, 277693.0),
        LatTerm(2, 0, 0, -1, 173237.0),
        LatTerm(2, 0, -1, 1, 55413.0),
        LatTerm(2, 0, -1, -1, 46271.0),
        LatTerm(2, 0, 0, 1, 32573.0),
        LatTerm(0, 0, 2, 1, 17198.0),
        LatTerm(2, 0, 1, -1, 9266.0),
        LatTerm(0, 0, 2, -1, 8822.0),
        LatTerm(2, -1, 0, -1, 8216.0),
        LatTerm(2, 0, -2, -1, 4324.0),
        LatTerm(2, 0, 1, 1, 4200.0),
        LatTerm(2, 1, 0, -1, -3359.0),
        LatTerm(2, -1, -1, 1, 2463.0),
        LatTerm(2, -1, 0, 1, 2211.0),
        LatTerm(2, -1, -1, -1, 2065.0),
        LatTerm(0, 1, -1, -1, -1870.0),
        LatTerm(4, 0, -1, -1, 1828.0),
        LatTerm(0, 1, 0, 1, -1794.0),
        LatTerm(0, 0, 0, 3, -1749.0),
        LatTerm(0, 1, -1, 1, -1565.0),
        LatTerm(1, 0, 0, 1, -1491.0),
        LatTerm(0, 1, 1, 1, -1475.0),
        LatTerm(0, 1, 1, -1, -1410.0),
        LatTerm(0, 1, 0, -1, -1344.0),
        LatTerm(1, 0, 0, -1, -1335.0),
        LatTerm(0, 0, 3, 1, 1107.0),
        LatTerm(4, 0, 0, -1, 1021.0),
        LatTerm(4, 0, -1, 1, 833.0),
        LatTerm(0, 0, 1, -3, 777.0),
        LatTerm(4, 0, -2, 1, 671.0),
        LatTerm(2, 0, 0, -3, 607.0),
        LatTerm(2, 0, 2, -1, 596.0),
        LatTerm(2, -1, 1, -1, 491.0),
        LatTerm(2, 0, -2, 1, -451.0),
        LatTerm(0, 0, 3, -1, 439.0),
        LatTerm(2, 0, -3, -1, 422.0),
        LatTerm(2, 1, -1, 1, 421.0),
        LatTerm(2, 1, 0, 1, -366.0),
        LatTerm(4, 0, 0, 1, -351.0),
        LatTerm(2, -1, 1, 1, 331.0),
        LatTerm(2, -2, 0, -1, 315.0),
        LatTerm(2, -1, 0, 1, 302.0),
        LatTerm(0, 0, 1, 3, -283.0),
        LatTerm(2, 1, 1, -1, -229.0),
        LatTerm(1, 1, 0, -1, 223.0),
        LatTerm(1, 1, 0, 1, 223.0),
        LatTerm(0, 1, -2, -1, -220.0),
        LatTerm(2, 1, -1, -1, -220.0),
        LatTerm(1, 0, 1, 1, -185.0),
        LatTerm(2, -1, -2, -1, 181.0),
        LatTerm(0, 1, 2, 1, -177.0),
        LatTerm(4, 0, -2, -1, 176.0),
        LatTerm(4, -1, -1, -1, 166.0),
        LatTerm(1, 0, 1, -1, -164.0),
        LatTerm(4, 0, 1, -1, 132.0),
        LatTerm(1, 0, -1, -1, -119.0),
        LatTerm(4, -1, 0, -1, 115.0),
        LatTerm(2, -2, 0, 1, 107.0)
    )

    /**
     * Computes geocentric lunar coordinates at Terrestrial Time [jde] using Meeus Ch. 47.
     */
    fun computeGeocentric(jde: Double): LunarCoordinates {
        val t = JulianTime.julianCenturies(jde)
        val t2 = t * t
        val t3 = t2 * t
        val t4 = t2 * t2

        // Mean arguments (Meeus Eq. 47.1 - 47.5), in degrees
        val lp = 218.3164477 + 481267.88123421 * t - 0.0015786 * t2 + t3 / 538841.0 - t4 / 65194000.0
        val d = 297.8501921 + 445267.1114034 * t - 0.0018819 * t2 + t3 / 545868.0 - t4 / 113065000.0
        val m = 357.5291092 + 35999.0502909 * t - 0.0001536 * t2 + t3 / 24490000.0
        val mp = 134.9633964 + 477198.8675055 * t + 0.0087414 * t2 + t3 / 69699.0 - t4 / 14712000.0
        val f = 93.2720950 + 483202.0175233 * t - 0.0036539 * t2 - t3 / 3526000.0 + t4 / 863310000.0

        // Additional arguments A1, A2, A3 (degrees)
        val a1 = 119.75 + 131.849 * t
        val a2 = 53.09 + 479264.290 * t
        val a3 = 313.45 + 481266.484 * t

        // Eccentricity factor E (Meeus Eq. 47.6)
        val e = 1.0 - 0.002516 * t - 0.0000074 * t2
        val e2 = e * e

        var sumL = 0.0
        var sumR = 0.0
        for (term in TABLE_47A) {
            val argRad = Math.toRadians(term.d * d + term.m * m + term.mp * mp + term.f * f)
            val factor = when (kotlin.math.abs(term.m)) {
                1 -> e
                2 -> e2
                else -> 1.0
            }
            if (term.sigmaL != 0.0) {
                sumL += term.sigmaL * factor * sin(argRad)
            }
            if (term.sigmaR != 0.0) {
                sumR += term.sigmaR * factor * cos(argRad)
            }
        }

        // Additive corrections to Sigma_l (Venus, Jupiter, Earth flattening)
        sumL += 3958.0 * sin(Math.toRadians(a1)) +
            1962.0 * sin(Math.toRadians(lp - f)) +
            318.0 * sin(Math.toRadians(a2))

        var sumB = 0.0
        for (term in TABLE_47B) {
            val argRad = Math.toRadians(term.d * d + term.m * m + term.mp * mp + term.f * f)
            val factor = when (kotlin.math.abs(term.m)) {
                1 -> e
                2 -> e2
                else -> 1.0
            }
            sumB += term.sigmaB * factor * sin(argRad)
        }

        // Additive corrections to Sigma_b
        sumB += -2235.0 * sin(Math.toRadians(lp)) +
            382.0 * sin(Math.toRadians(a3)) +
            175.0 * sin(Math.toRadians(a1 - f)) +
            175.0 * sin(Math.toRadians(a1 + f)) +
            127.0 * sin(Math.toRadians(lp - mp)) -
            115.0 * sin(Math.toRadians(lp + mp))

        val meanLonDeg = JulianTime.normalizeDegrees(lp + sumL / 1_000_000.0)
        val latDeg = sumB / 1_000_000.0
        val distanceKm = 385000.56 + sumR / 1000.0

        val nutation = SolarPosition.computeNutation(jde)
        val apparentLonDeg = JulianTime.normalizeDegrees(meanLonDeg + nutation.deltaPsiDeg)

        val sinPi = (WGS84_EQUATORIAL_RADIUS_KM / distanceKm).coerceIn(-1.0, 1.0)
        val horizontalParallaxDeg = Math.toDegrees(asin(sinPi))

        val (raDeg, declDeg) = eclipticToEquatorial(
            lambdaDeg = apparentLonDeg,
            betaDeg = latDeg,
            obliquityDeg = nutation.trueObliquityDeg
        )

        return LunarCoordinates(
            meanLongitudeDeg = meanLonDeg,
            apparentLongitudeDeg = apparentLonDeg,
            latitudeDeg = latDeg,
            distanceKm = distanceKm,
            horizontalParallaxDeg = horizontalParallaxDeg,
            rightAscensionDeg = raDeg,
            declinationDeg = declDeg
        )
    }

    /**
     * Computes geocentric or topocentric lunar coordinates at UT [instant].
     *
     * In [ObservationMode.TOPOCENTRIC], converts geocentric (lambda, beta) -> equatorial (alpha, delta),
     * applies rigorous Meeus Ch. 40 parallax using WGS84 flattening and observer elevation, and
     * converts topocentric (alpha', delta') back to apparent ecliptic (lambda', beta').
     */
    fun computePosition(
        instant: Instant,
        location: GeoLocation? = null,
        mode: ObservationMode = ObservationMode.GEOCENTRIC
    ): LunarCoordinates {
        val jdUt = JulianTime.toJulianDay(instant)
        val jde = JulianTime.utToTtJulianDay(jdUt)
        val geo = computeGeocentric(jde)

        if (mode == ObservationMode.GEOCENTRIC) {
            return geo
        }
        val obs = requireNotNull(location) {
            "GeoLocation is required when mode is ObservationMode.TOPOCENTRIC"
        }

        val nutation = SolarPosition.computeNutation(jde)
        val lastDeg = JulianTime.localApparentSiderealTimeDeg(jdUt, obs.longitudeDeg)
        val sinPi = (WGS84_EQUATORIAL_RADIUS_KM / geo.distanceKm).coerceIn(-1.0, 1.0)

        val (raPrimeDeg, declPrimeDeg) = applyTopocentricParallax(
            raDeg = geo.rightAscensionDeg,
            declDeg = geo.declinationDeg,
            sinPi = sinPi,
            observerLatDeg = obs.latitudeDeg,
            elevationMeters = obs.elevationMeters,
            localApparentSiderealTimeDeg = lastDeg
        )

        val (lambdaPrimeDeg, betaPrimeDeg) = equatorialToEcliptic(
            raDeg = raPrimeDeg,
            declDeg = declPrimeDeg,
            obliquityDeg = nutation.trueObliquityDeg
        )

        return geo.copy(
            apparentLongitudeDeg = lambdaPrimeDeg,
            latitudeDeg = betaPrimeDeg,
            rightAscensionDeg = raPrimeDeg,
            declinationDeg = declPrimeDeg
        )
    }

    /**
     * Converts ecliptic (lambda, beta) to equatorial (alpha, delta) in degrees (Meeus Eq. 13.3, 13.4).
     */
    internal fun eclipticToEquatorial(
        lambdaDeg: Double,
        betaDeg: Double,
        obliquityDeg: Double
    ): Pair<Double, Double> {
        val lam = Math.toRadians(lambdaDeg)
        val bet = Math.toRadians(betaDeg)
        val eps = Math.toRadians(obliquityDeg)

        val sinLam = sin(lam)
        val cosLam = cos(lam)
        val sinBet = sin(bet)
        val cosBet = cos(bet)
        val sinEps = sin(eps)
        val cosEps = cos(eps)

        val y = sinLam * cosEps * cosBet - sinBet * sinEps
        val x = cosLam * cosBet
        val raDeg = JulianTime.normalizeDegrees(Math.toDegrees(atan2(y, x)))
        val declDeg = Math.toDegrees(asin((sinBet * cosEps + cosBet * sinEps * sinLam).coerceIn(-1.0, 1.0)))
        return Pair(raDeg, declDeg)
    }

    /**
     * Converts equatorial (alpha, delta) to ecliptic (lambda, beta) in degrees (Meeus Eq. 13.1, 13.2).
     */
    internal fun equatorialToEcliptic(
        raDeg: Double,
        declDeg: Double,
        obliquityDeg: Double
    ): Pair<Double, Double> {
        val alp = Math.toRadians(raDeg)
        val del = Math.toRadians(declDeg)
        val eps = Math.toRadians(obliquityDeg)

        val sinAlp = sin(alp)
        val cosAlp = cos(alp)
        val sinDel = sin(del)
        val cosDel = cos(del)
        val sinEps = sin(eps)
        val cosEps = cos(eps)

        val y = sinAlp * cosEps * cosDel + sinDel * sinEps
        val x = cosAlp * cosDel
        val lambdaDeg = JulianTime.normalizeDegrees(Math.toDegrees(atan2(y, x)))
        val betaDeg = Math.toDegrees(asin((sinDel * cosEps - cosDel * sinEps * sinAlp).coerceIn(-1.0, 1.0)))
        return Pair(lambdaDeg, betaDeg)
    }

    /**
     * Rigorous Meeus Ch. 40 parallax correction (Eq. 40.2, 40.3) using WGS84 flattening and radius.
     */
    internal fun applyTopocentricParallax(
        raDeg: Double,
        declDeg: Double,
        sinPi: Double,
        observerLatDeg: Double,
        elevationMeters: Double,
        localApparentSiderealTimeDeg: Double
    ): Pair<Double, Double> {
        val phi = Math.toRadians(observerLatDeg)
        val bOverA = 1.0 - WGS84_FLATTENING
        val u = atan(bOverA * tan(phi))
        val hOverA = elevationMeters / WGS84_EQUATORIAL_RADIUS_M

        val rhoSinPhiPrime = bOverA * sin(u) + hOverA * sin(phi)
        val rhoCosPhiPrime = cos(u) + hOverA * cos(phi)

        val hRad = Math.toRadians(JulianTime.wrapSigned180(localApparentSiderealTimeDeg - raDeg))
        val declRad = Math.toRadians(declDeg)
        val sinDecl = sin(declRad)
        val cosDecl = cos(declRad)

        val denom = cosDecl - rhoCosPhiPrime * sinPi * cos(hRad)
        val numAlpha = -rhoCosPhiPrime * sinPi * sin(hRad)
        val deltaAlphaRad = atan2(numAlpha, denom)

        val raPrimeDeg = JulianTime.normalizeDegrees(raDeg + Math.toDegrees(deltaAlphaRad))
        val numDecl = (sinDecl - rhoSinPhiPrime * sinPi) * cos(deltaAlphaRad)
        val declPrimeDeg = Math.toDegrees(atan2(numDecl, denom))

        return Pair(raPrimeDeg, declPrimeDeg)
    }
}
