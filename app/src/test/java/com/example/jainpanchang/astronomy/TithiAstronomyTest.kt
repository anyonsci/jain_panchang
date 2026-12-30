package com.example.jainpanchang.astronomy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

class TithiAstronomyTest {

    private val mumbai = GeoLocation(
        latitudeDeg = 19.0760,
        longitudeDeg = 72.8777,
        elevationMeters = 0.0,
        timezoneId = "Asia/Kolkata"
    )

    private val bengaluru = GeoLocation(
        latitudeDeg = 12.9716,
        longitudeDeg = 77.5946,
        elevationMeters = 0.0,
        timezoneId = "Asia/Kolkata"
    )

    @Test
    fun `julian day round-trip, time scales, and sidereal time match Meeus Ch 7, 12, 22`() {
        val j2000 = Instant.parse("2000-01-01T12:00:00Z")
        assertEquals(2451545.0, JulianTime.toJulianDay(j2000), 1e-9)
        assertEquals(j2000, JulianTime.toInstant(2451545.0))

        val instants = listOf(
            Instant.parse("2024-06-09T09:00:00Z"),
            Instant.parse("2026-06-01T00:00:00Z"),
            Instant.parse("2026-06-15T12:34:56.789Z"),
            Instant.parse("2026-12-11T06:00:00Z"),
            Instant.parse("1987-04-10T00:00:00Z")
        )
        for (inst in instants) {
            val jd = JulianTime.toJulianDay(inst)
            val roundTrip = JulianTime.toInstant(jd)
            val diffMs = abs(Duration.between(inst, roundTrip).toMillis())
            assertTrue("Round trip diff too large for $inst: ${diffMs}ms", diffMs <= 2L)
        }

        // Delta-T coverage 1900..2150+
        val dt1900 = JulianTime.deltaTSeconds(1900.0)
        val dt1950 = JulianTime.deltaTSeconds(1950.0)
        val dt2000 = JulianTime.deltaTSeconds(2000.0)
        val dt2025 = JulianTime.deltaTSeconds(2025.0)
        val dt2100 = JulianTime.deltaTSeconds(2100.0)
        val dt2160 = JulianTime.deltaTSeconds(2160.0)
        assertEquals(-2.79, dt1900, 0.01)
        assertEquals(29.07, dt1950, 0.01)
        assertEquals(63.86, dt2000, 0.01)
        assertTrue("2025 Delta-T expected around 68-77s, was $dt2025", dt2025 in 68.0..77.0)
        assertTrue("2100 Delta-T should increase, was $dt2100", dt2100 > dt2025)
        assertTrue("2160 Delta-T should exceed 2100, was $dt2160", dt2160 > dt2100)

        // Meeus Example 12.a: 1987 April 10, 0h UT (JD = 2446895.5)
        // GMST = 13h 10m 46.3668s = 197.693195 deg, GAST = 13h 10m 46.1351s = 197.692230 deg
        val gmst = JulianTime.greenwichMeanSiderealTimeDeg(2446895.5)
        val gast = JulianTime.greenwichApparentSiderealTimeDeg(2446895.5)
        assertEquals(197.693195, gmst, 0.0001)
        assertEquals(197.692230, gast, 0.0001)

        // Meeus Example 22.a: 1987 April 10, 0h TD (JDE = 2446895.5)
        val nut = SolarPosition.computeNutation(2446895.5)
        assertEquals(-3.788, nut.deltaPsiDeg * 3600.0, 0.005)
        assertEquals(9.443, nut.deltaEpsilonDeg * 3600.0, 0.005)
        assertEquals(23.440946, nut.meanObliquityDeg, 0.00001)
    }

    @Test
    fun `lunar position matches Meeus Example 47a`() {
        // Meeus Example 47.a: 1992 April 12, 0h TD (JDE = 2448724.5)
        val moon = LunarPosition.computeGeocentric(2448724.5)
        assertEquals(133.162655, moon.meanLongitudeDeg, 0.00005)
        assertEquals(133.167269, moon.apparentLongitudeDeg, 0.00005)
        assertEquals(-3.229126, moon.latitudeDeg, 0.00005)
        assertEquals(368409.7, moon.distanceKm, 0.2)
    }

    @Test
    fun `matches NASA JPL Horizons DE441 geocentric reference values`() {
        data class HorizonsCase(
            val label: String,
            val instant: Instant,
            val expectedMoonLon: Double,
            val expectedMoonLat: Double,
            val expectedSot: Double,
            val expectedSunLon: Double
        )

        val cases = listOf(
            HorizonsCase(
                label = "2026-06-01 00:00 UT Geocentric",
                instant = Instant.parse("2026-06-01T00:00:00Z"),
                expectedMoonLon = 257.4787202,
                expectedMoonLat = -4.8482923,
                expectedSot = 171.5406,
                expectedSunLon = 70.5383000
            ),
            HorizonsCase(
                label = "2026-06-15 00:00 UT Geocentric (near New Moon)",
                instant = Instant.parse("2026-06-15T00:00:00Z"),
                expectedMoonLon = 82.1979687,
                expectedMoonLat = 4.7379043,
                expectedSot = 5.0453,
                expectedSunLon = 83.9346096
            ),
            HorizonsCase(
                label = "2026-06-30 00:00 UT Geocentric (near Full Moon)",
                instant = Instant.parse("2026-06-30T00:00:00Z"),
                expectedMoonLon = 278.2747794,
                expectedMoonLat = -4.0548397,
                expectedSot = 175.9450,
                expectedSunLon = 98.2495595
            ),
            HorizonsCase(
                label = "2024-06-09 09:00 UT Geocentric",
                instant = Instant.parse("2024-06-09T09:00:00Z"),
                expectedMoonLon = 114.4012713,
                expectedMoonLat = 4.9611715,
                expectedSot = 35.6808,
                expectedSunLon = 79.0216563
            ),
            HorizonsCase(
                label = "2026-12-11 06:00 UT Geocentric",
                instant = Instant.parse("2026-12-11T06:00:00Z"),
                expectedMoonLon = 283.2459659,
                expectedMoonLat = -3.2012965,
                expectedSot = 24.2487,
                expectedSunLon = 259.1976886
            )
        )

        for (c in cases) {
            val moon = LunarPosition.computePosition(c.instant)
            val sun = SolarPosition.computeSolarPosition(c.instant)
            val elongation = TithiAstronomy.computeElongationAt(c.instant)
            val expectedElongation = JulianTime.normalizeDegrees(
                moon.apparentLongitudeDeg - sun.apparentLongitudeDeg
            )
            // Horizons S-O-T is a separate spherical angular separation validation quantity in [0, 180]
            val sot = TithiAstronomy.computeSphericalSotDeg(
                lambdaMoonDeg = moon.apparentLongitudeDeg,
                betaMoonDeg = moon.latitudeDeg,
                lambdaSunDeg = sun.apparentLongitudeDeg
            )

            val moonLonErr = abs(JulianTime.wrapSigned180(moon.apparentLongitudeDeg - c.expectedMoonLon))
            val moonLatErr = abs(moon.latitudeDeg - c.expectedMoonLat)
            val sunLonErr = abs(JulianTime.wrapSigned180(sun.apparentLongitudeDeg - c.expectedSunLon))
            val sotErr = abs(sot - c.expectedSot)

            assertEquals(expectedElongation, elongation, 1e-12)
            assertTrue("${c.label} Moon lon err=$moonLonErr deg", moonLonErr < 0.005)
            assertTrue("${c.label} Moon lat err=$moonLatErr deg", moonLatErr < 0.005)
            assertTrue("${c.label} Sun lon err=$sunLonErr deg", sunLonErr < 0.008)
            assertTrue("${c.label} S-O-T err=$sotErr deg", sotErr < 0.008)
        }
    }

    @Test
    fun `sunrise matches DrikPanchang reference on 2026-12-11 and handles extreme latitudes and longitudes`() {
        val date = LocalDate.of(2026, 12, 11)
        val ist = ZoneId.of("Asia/Kolkata")

        val mumbaiSunrise = SolarPosition.computeSunriseUtc(
            date = date,
            latitudeDeg = mumbai.latitudeDeg,
            longitudeDeg = mumbai.longitudeDeg
        )
        assertNotNull(mumbaiSunrise)
        val mumbaiLocal = ZonedDateTime.ofInstant(mumbaiSunrise, ist)
        val mumbaiExpected = ZonedDateTime.of(date, LocalTime.of(7, 1, 0), ist)
        val mumbaiDiffSec = abs(Duration.between(mumbaiExpected, mumbaiLocal).seconds)
        assertTrue("Mumbai sunrise diff ${mumbaiDiffSec}s > 120s", mumbaiDiffSec <= 120L)

        val blrSunrise = SolarPosition.computeSunriseUtc(
            date = date,
            latitudeDeg = bengaluru.latitudeDeg,
            longitudeDeg = bengaluru.longitudeDeg
        )
        assertNotNull(blrSunrise)
        val blrLocal = ZonedDateTime.ofInstant(blrSunrise, ist)
        val blrExpected = ZonedDateTime.of(date, LocalTime.of(6, 31, 0), ist)
        val blrDiffSec = abs(Duration.between(blrExpected, blrLocal).seconds)
        assertTrue("Bengaluru sunrise diff ${blrDiffSec}s > 120s", blrDiffSec <= 120L)

        // Tokyo (+139.6917E) sunrise on local date 2026-12-11 occurs on 2026-12-10 UTC (~21:40Z)
        val tokyoSunrise = SolarPosition.computeSunriseUtc(date, 35.6762, 139.6917)
        assertNotNull(tokyoSunrise)
        val tokyoLocal = ZonedDateTime.ofInstant(tokyoSunrise, ZoneId.of("Asia/Tokyo"))
        assertEquals(date, tokyoLocal.toLocalDate())
        assertEquals(6, tokyoLocal.hour)

        // Polar night / midnight sun at Svalbard (78.22N)
        assertNull(SolarPosition.computeSunriseUtc(LocalDate.of(2026, 12, 11), 78.22, 15.65))
        assertNull(SolarPosition.computeSunriseUtc(LocalDate.of(2026, 6, 11), 78.22, 15.65))
    }

    @Test
    fun `spherical S-O-T differs from ecliptic elongation near New Moon and Full Moon`() {
        val newMoonInst = Instant.parse("2026-06-15T00:00:00Z")
        val moonNm = LunarPosition.computePosition(newMoonInst)
        val sunNm = SolarPosition.computeSolarPosition(newMoonInst)
        val eNm = TithiAstronomy.computeElongationDeg(
            moonNm.apparentLongitudeDeg,
            sunNm.apparentLongitudeDeg
        )
        assertEquals(
            JulianTime.normalizeDegrees(moonNm.apparentLongitudeDeg - sunNm.apparentLongitudeDeg),
            eNm,
            1e-12
        )
        val sotWithBetaNm = TithiAstronomy.computeSphericalSotDeg(
            moonNm.apparentLongitudeDeg,
            moonNm.latitudeDeg,
            sunNm.apparentLongitudeDeg
        )
        val sotNoBetaNm = TithiAstronomy.computeSphericalSotDeg(
            moonNm.apparentLongitudeDeg,
            0.0,
            sunNm.apparentLongitudeDeg
        )
        assertTrue(
            "Expected beta to change near-New-Moon S-O-T by > 2 deg (with=$sotWithBetaNm, without=$sotNoBetaNm)",
            abs(sotWithBetaNm - sotNoBetaNm) > 2.0
        )

        val fullMoonInst = Instant.parse("2026-06-30T00:00:00Z")
        val moonFm = LunarPosition.computePosition(fullMoonInst)
        val sunFm = SolarPosition.computeSolarPosition(fullMoonInst)
        val eFm = TithiAstronomy.computeElongationDeg(
            moonFm.apparentLongitudeDeg,
            sunFm.apparentLongitudeDeg
        )
        assertEquals(
            JulianTime.normalizeDegrees(moonFm.apparentLongitudeDeg - sunFm.apparentLongitudeDeg),
            eFm,
            1e-12
        )
        val sotWithBetaFm = TithiAstronomy.computeSphericalSotDeg(
            moonFm.apparentLongitudeDeg,
            moonFm.latitudeDeg,
            sunFm.apparentLongitudeDeg
        )
        val sotNoBetaFm = TithiAstronomy.computeSphericalSotDeg(
            moonFm.apparentLongitudeDeg,
            0.0,
            sunFm.apparentLongitudeDeg
        )
        assertTrue(
            "Expected beta to change near-Full-Moon S-O-T by > 2 deg (with=$sotWithBetaFm, without=$sotNoBetaFm)",
            abs(sotWithBetaFm - sotNoBetaFm) > 2.0
        )
    }

    @Test
    fun `elongation bounds, tithi labels, sunrise tithi, and transitions hold`() {
        for (t in 1..15) {
            assertEquals("Sud $t", TithiAstronomy.formatTithiLabel(t))
        }
        for (t in 16..30) {
            assertEquals("Vad ${t - 15}", TithiAstronomy.formatTithiLabel(t))
        }

        val ym = YearMonth.of(2026, 6)
        val geoGraph = TithiAstronomy.computeMonthGraphData(ym, mumbai, sampleStepMinutes = 10)

        assertEquals(30, geoGraph.sunriseInstants.size)
        assertEquals(30, geoGraph.sunriseTithis.size)
        assertTrue(geoGraph.sunriseInstants.all { it != null })

        // Verify standalone sunriseTithi matches graph entry
        val sampleDay = LocalDate.of(2026, 6, 15)
        assertEquals(
            TithiAstronomy.sunriseTithi(sampleDay, mumbai),
            geoGraph.sunriseTithis[14]
        )

        val ist = mumbai.zoneId()
        val firstZdt = ZonedDateTime.ofInstant(geoGraph.samples.first().instant, ist)
        val lastZdt = ZonedDateTime.ofInstant(geoGraph.samples.last().instant, ist)
        assertEquals(LocalDate.of(2026, 6, 1), firstZdt.toLocalDate())
        assertEquals(LocalTime.of(0, 0), firstZdt.toLocalTime())
        assertEquals(LocalDate.of(2026, 6, 30), lastZdt.toLocalDate())
        assertEquals(LocalTime.of(23, 50), lastZdt.toLocalTime())
        assertTrue(geoGraph.samples.first().isHourly)
        assertEquals(30 * 24, geoGraph.samples.count { it.isHourly })

        for (s in geoGraph.samples) {
            assertTrue("E out of [0, 360): ${s.elongationDeg}", s.elongationDeg >= 0.0 && s.elongationDeg < 360.0)
            assertTrue("tithiValue out of [0, 30): ${s.tithiValue}", s.tithiValue >= 0.0 && s.tithiValue < 30.0)
            assertTrue("tithiNumber out of 1..30: ${s.tithiNumber}", s.tithiNumber in 1..30)
        }

        // Root-finding accuracy verification across all boundaries including k=0 and k=15
        assertTrue("Expected ~28-32 transitions in a month, got ${geoGraph.transitions.size}", geoGraph.transitions.size in 27..33)
        assertTrue("Expected k=0 transition in June 2026", geoGraph.transitions.any { it.k == 0 })
        assertTrue("Expected k=15 transition in June 2026", geoGraph.transitions.any { it.k == 15 })

        for (tr in geoGraph.transitions) {
            val targetDeg = tr.k * 12.0
            val eBefore = TithiAstronomy.computeElongationAt(tr.instant.minusSeconds(1))
            val eAt = TithiAstronomy.computeElongationAt(tr.instant)
            val eAfter = TithiAstronomy.computeElongationAt(tr.instant.plusSeconds(1))

            val dBefore = JulianTime.wrapSigned180(eBefore - targetDeg)
            val dAt = JulianTime.wrapSigned180(eAt - targetDeg)
            val dAfter = JulianTime.wrapSigned180(eAfter - targetDeg)

            assertTrue(
                "Transition k=${tr.k} at ${tr.instant} did not bracket sign change within 1s: dBefore=$dBefore, dAfter=$dAfter",
                dBefore <= 0.0 && dAfter >= 0.0
            )
            assertEquals(tr.fromTithi, TithiAstronomy.tithiNumberFromElongation(eBefore))
            assertEquals(tr.toTithi, TithiAstronomy.tithiNumberFromElongation(eAfter))
            assertTrue(
                "Transition k=${tr.k} error too large: |dAt|=${abs(dAt)} deg",
                abs(dAt) < 0.001
            )
        }
    }

    @Test
    fun `sunset, tithi start-end bounds, and new moon search match DrikPanchang reference`() {
        val ist = bengaluru.zoneId()
        val dec30 = LocalDate.of(2026, 12, 30)

        val sunsetUtc = SolarPosition.computeSunsetUtc(dec30, bengaluru.latitudeDeg, bengaluru.longitudeDeg)
        assertNotNull(sunsetUtc)
        val sunsetLocal = ZonedDateTime.ofInstant(sunsetUtc, ist)
        val sunsetDiffSec = abs(Duration.between(ZonedDateTime.of(dec30, LocalTime.of(18, 3), ist), sunsetLocal).seconds)
        assertTrue("Bengaluru Dec 30 sunset diff ${sunsetDiffSec}s > 120s", sunsetDiffSec <= 120L)

        // Dec 30, 2026 sunrise is Vad 7 (tithiNumber = 22), ending ~12:37 PM IST
        val sunriseUtc = SolarPosition.computeSunriseUtc(dec30, bengaluru.latitudeDeg, bengaluru.longitudeDeg)!!
        assertEquals(22, TithiAstronomy.tithiNumberAt(sunriseUtc))
        val endVad7 = TithiAstronomy.findTithiEndInstant(sunriseUtc, 22)
        val endVad7Local = ZonedDateTime.ofInstant(endVad7, ist)
        val expectedVad7End = ZonedDateTime.of(dec30, LocalTime.of(12, 37), ist)
        assertTrue(
            "Vad 7 end mismatch: $endVad7Local vs $expectedVad7End",
            abs(Duration.between(expectedVad7End, endVad7Local).seconds) <= 120L
        )

        // Preceding New Moon before Dec 30 is Dec 9, 2026 ~00:52 UTC (06:22 IST)
        val prevNm = TithiAstronomy.findPrecedingNewMoon(sunriseUtc)
        val expectedDec9Nm = Instant.parse("2026-12-09T00:52:00Z")
        assertTrue(
            "Dec 9 New Moon mismatch: $prevNm vs $expectedDec9Nm",
            abs(Duration.between(expectedDec9Nm, prevNm).seconds) <= 120L
        )
        val nextNm = TithiAstronomy.findNextNewMoon(prevNm)
        val expectedJan7Nm = Instant.parse("2027-01-07T20:24:00Z")
        assertTrue(
            "Jan 7 New Moon mismatch: $nextNm vs $expectedJan7Nm",
            abs(Duration.between(expectedJan7Nm, nextNm).seconds) <= 120L
        )
    }
}
