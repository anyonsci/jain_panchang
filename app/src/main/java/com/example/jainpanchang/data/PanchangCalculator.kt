package com.example.jainpanchang.data

import org.shredzone.commons.suncalc.SunTimes
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.*

data class PanchangResult(
    val dateString: String,           // e.g., "21 May 2026"
    val jainTithi: String,            // e.g., "Jeth Sud 6"
    val vsYear: Int,                 // e.g., 2082
    val sunrise: String,             // e.g., "06:02 AM"
    val sunset: String               // e.g., "07:11 PM"
)

enum class ChoghadiyaType(val displayName: String, val nature: String, val colorHex: Long) {
    AMRIT("Amrit", "Very Good", 0xFF2E7D32),
    LABH("Labh", "Good", 0xFF4CAF50),
    SHUBH("Shubh", "Good", 0xFF8BC34A),
    CHAR("Char", "Neutral", 0xFF0288D1),
    UDVEG("Udveg", "Bad", 0xFFD32F2F),
    KAAL("Kaal", "Bad", 0xFF37474F),
    ROG("Rog", "Bad", 0xFFE65100)
}

data class ChoghadiyaTimeSlot(
    val name: String,
    val startTime: String,
    val endTime: String,
    val type: ChoghadiyaType,
    val isCurrent: Boolean = false
)

data class DayDetails(
    val date: LocalDate,
    val jainTithi: String,
    val vsYear: Int,
    val sunrise: String,
    val sunset: String,
    val navkarshi: String,
    val porshi: String,
    val sadhPorshi: String,
    val dayChoghadiyas: List<ChoghadiyaTimeSlot>,
    val nightChoghadiyas: List<ChoghadiyaTimeSlot>,
    val isHighlightedTithi: Boolean
)

object PanchangCalculator {

    private data class CachedDayDetails(
        val details: DayDetails,
        val daySlotRanges: List<Pair<ZonedDateTime, ZonedDateTime>>,
        val nightSlotRanges: List<Pair<ZonedDateTime, ZonedDateTime>>
    ) {
        fun withCurrentTime(now: ZonedDateTime): DayDetails = details.copy(
            dayChoghadiyas = details.dayChoghadiyas.mapIndexed { index, slot ->
                val (start, end) = daySlotRanges[index]
                slot.copy(isCurrent = !now.isBefore(start) && now.isBefore(end))
            },
            nightChoghadiyas = details.nightChoghadiyas.mapIndexed { index, slot ->
                val (start, end) = nightSlotRanges[index]
                slot.copy(isCurrent = !now.isBefore(start) && now.isBefore(end))
            }
        )
    }

    private val resultCache = java.util.concurrent.ConcurrentHashMap<String, PanchangResult>()
    private val detailsCache = java.util.concurrent.ConcurrentHashMap<String, CachedDayDetails>()

    private val MONTH_NAMES = listOf(
        "Vaishakh", "Jeth", "Ashadh", "Shravan", "Bhadarvo", "Aaso",
        "Kartak", "Magsar", "Posh", "Maha", "Fagan", "Chaitra"
    )

    private val DAY_CHOGHADIYA_SEQUENCES = mapOf(
        java.time.DayOfWeek.SUNDAY to listOf(ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG),
        java.time.DayOfWeek.MONDAY to listOf(ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT),
        java.time.DayOfWeek.TUESDAY to listOf(ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG),
        java.time.DayOfWeek.WEDNESDAY to listOf(ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH),
        java.time.DayOfWeek.THURSDAY to listOf(ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH),
        java.time.DayOfWeek.FRIDAY to listOf(ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR),
        java.time.DayOfWeek.SATURDAY to listOf(ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL)
    )

    private val NIGHT_CHOGHADIYA_SEQUENCES = mapOf(
        java.time.DayOfWeek.SUNDAY to listOf(ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH),
        java.time.DayOfWeek.MONDAY to listOf(ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR),
        java.time.DayOfWeek.TUESDAY to listOf(ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL),
        java.time.DayOfWeek.WEDNESDAY to listOf(ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG),
        java.time.DayOfWeek.THURSDAY to listOf(ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT),
        java.time.DayOfWeek.FRIDAY to listOf(ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG),
        java.time.DayOfWeek.SATURDAY to listOf(ChoghadiyaType.LABH, ChoghadiyaType.AMRIT, ChoghadiyaType.KAAL, ChoghadiyaType.SHUBH, ChoghadiyaType.ROG, ChoghadiyaType.UDVEG, ChoghadiyaType.CHAR, ChoghadiyaType.LABH)
    )

    fun isHighlightedTithi(jainTithi: String): Boolean {
        val parts = jainTithi.split(" ")
        if (parts.size >= 3) {
            val paksha = parts[1] // "Sud" or "Vad"
            val tithiName = parts[2] // "5", "8", "14", "Poonam", "Amas" etc.
            if (paksha == "Sud" && tithiName == "5") return true
            if (tithiName == "8") return true
            if (tithiName == "14") return true
        }
        return false
    }

    fun calculateDayDetails(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String,
        nowOverride: ZonedDateTime? = null
    ): DayDetails {
        val zoneId = try {
            ZoneId.of(timezone)
        } catch (e: Exception) {
            ZoneId.of("Asia/Kolkata")
        }
        val now = (nowOverride ?: ZonedDateTime.now(zoneId)).withZoneSameInstant(zoneId)

        val key = "${date}_${latitude}_${longitude}_${timezone}"
        detailsCache[key]?.let { cached ->
            return cached.withCurrentTime(now)
        }

        val sunTimesToday = try {
            SunTimes.compute().timezone(zoneId).on(date).at(latitude, longitude).execute()
        } catch (e: Exception) { null }

        val sunTimesTomorrow = try {
            SunTimes.compute().timezone(zoneId).on(date.plusDays(1)).at(latitude, longitude).execute()
        } catch (e: Exception) { null }

        val sunrise = sunTimesToday?.rise ?: ZonedDateTime.of(date, java.time.LocalTime.of(6, 0), zoneId)
        val sunset = sunTimesToday?.set ?: ZonedDateTime.of(date, java.time.LocalTime.of(18, 30), zoneId)
        val nextSunrise = sunTimesTomorrow?.rise ?: ZonedDateTime.of(date.plusDays(1), java.time.LocalTime.of(6, 0), zoneId)

        val dayDurationSeconds = max(0L, java.time.Duration.between(sunrise, sunset).seconds)
        val nightDurationSeconds = max(0L, java.time.Duration.between(sunset, nextSunrise).seconds)

        val navkarshiTime = sunrise.plusMinutes(48)
        val porshiTime = sunrise.plusSeconds(dayDurationSeconds / 4)
        val sadhPorshiTime = sunrise.plusSeconds((3 * dayDurationSeconds) / 8)

        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a")
        val sunriseStr = sunrise.format(timeFormatter).uppercase()
        val sunsetStr = sunset.format(timeFormatter).uppercase()
        val navkarshiStr = navkarshiTime.format(timeFormatter).uppercase()
        val porshiStr = porshiTime.format(timeFormatter).uppercase()
        val sadhPorshiStr = sadhPorshiTime.format(timeFormatter).uppercase()

        val panchang = calculate(date, latitude, longitude, timezone, useCache = true)
        val isAuspicious = isHighlightedTithi(panchang.jainTithi)

        val dayOfWeek = date.dayOfWeek
        val daySeq = DAY_CHOGHADIYA_SEQUENCES[dayOfWeek] ?: DAY_CHOGHADIYA_SEQUENCES.values.first()
        val nightSeq = NIGHT_CHOGHADIYA_SEQUENCES[dayOfWeek] ?: NIGHT_CHOGHADIYA_SEQUENCES.values.first()

        val dayChoghadiyas = mutableListOf<ChoghadiyaTimeSlot>()
        val daySlotRanges = mutableListOf<Pair<ZonedDateTime, ZonedDateTime>>()
        val daySlotDuration = dayDurationSeconds / 8
        for (i in 0 until 8) {
            val start = sunrise.plusSeconds(i * daySlotDuration)
            val end = if (i == 7) sunset else sunrise.plusSeconds((i + 1) * daySlotDuration)
            val type = daySeq[i]
            daySlotRanges.add(start to end)
            dayChoghadiyas.add(
                ChoghadiyaTimeSlot(
                    name = type.displayName,
                    startTime = start.format(timeFormatter).uppercase(),
                    endTime = end.format(timeFormatter).uppercase(),
                    type = type,
                    isCurrent = false
                )
            )
        }

        val nightChoghadiyas = mutableListOf<ChoghadiyaTimeSlot>()
        val nightSlotRanges = mutableListOf<Pair<ZonedDateTime, ZonedDateTime>>()
        val nightSlotDuration = nightDurationSeconds / 8
        for (i in 0 until 8) {
            val start = sunset.plusSeconds(i * nightSlotDuration)
            val end = if (i == 7) nextSunrise else sunset.plusSeconds((i + 1) * nightSlotDuration)
            val type = nightSeq[i]
            nightSlotRanges.add(start to end)
            nightChoghadiyas.add(
                ChoghadiyaTimeSlot(
                    name = type.displayName,
                    startTime = start.format(timeFormatter).uppercase(),
                    endTime = end.format(timeFormatter).uppercase(),
                    type = type,
                    isCurrent = false
                )
            )
        }

        val cached = CachedDayDetails(
            details = DayDetails(
                date = date,
                jainTithi = panchang.jainTithi,
                vsYear = panchang.vsYear,
                sunrise = sunriseStr,
                sunset = sunsetStr,
                navkarshi = navkarshiStr,
                porshi = porshiStr,
                sadhPorshi = sadhPorshiStr,
                dayChoghadiyas = dayChoghadiyas,
                nightChoghadiyas = nightChoghadiyas,
                isHighlightedTithi = isAuspicious
            ),
            daySlotRanges = daySlotRanges,
            nightSlotRanges = nightSlotRanges
        )
        detailsCache[key] = cached
        return cached.withCurrentTime(now)
    }

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String,
        useCache: Boolean = false
    ): PanchangResult {
        val key = "${date}_${latitude}_${longitude}_${timezone}"
        if (useCache) {
            resultCache[key]?.let { return it }
        }

        val zoneId = try {
            ZoneId.of(timezone)
        } catch (e: Exception) {
            ZoneId.of("Asia/Kolkata")
        }

        // 1. Calculate Sunrise and Sunset times using commons-suncalc
        val sunTimes = try {
            SunTimes.compute()
                .timezone(zoneId)
                .on(date)
                .at(latitude, longitude)
                .execute()
        } catch (e: Exception) {
            null
        }

        val sunriseZonedDateTime = sunTimes?.rise ?: ZonedDateTime.of(date, java.time.LocalTime.of(6, 0), zoneId)
        val sunsetZonedDateTime = sunTimes?.set ?: ZonedDateTime.of(date, java.time.LocalTime.of(18, 30), zoneId)

        val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a")
        val sunriseStr = sunriseZonedDateTime.format(timeFormatter).uppercase()
        val sunsetStr = sunsetZonedDateTime.format(timeFormatter).uppercase()

        // 2. Calculate Tithi at Sunrise (traditional Hindu/Jain rule)
        val sunriseUtc = sunriseZonedDateTime.withZoneSameInstant(ZoneId.of("UTC"))
        val jdSunrise = getJulianDate(
            sunriseUtc.year,
            sunriseUtc.monthValue,
            sunriseUtc.dayOfMonth,
            sunriseUtc.hour + sunriseUtc.minute / 60.0 + sunriseUtc.second / 3600.0
        )

        val (sunLon, moonLon) = getSunMoonLongitudes(jdSunrise)
        val diff = (moonLon - sunLon + 360.0) % 360.0
        val tithiIndex = floor(diff / 12.0).toInt().coerceIn(0, 29)

        val paksha = if (tithiIndex < 15) "Sud" else "Vad"
        val tithiNo = if (tithiIndex < 15) tithiIndex + 1 else tithiIndex - 15 + 1

        val tithiName = when (tithiNo) {
            15 -> if (paksha == "Sud") "15" else "30"
            else -> "$tithiNo"
        }

        // 3. Calculate Hindu/Jain Month at Sunrise
        val jdNewMoon = findPrecedingNewMoon(jdSunrise)
        val (sunLonNm, _) = getSunMoonLongitudes(jdNewMoon)
        val ayanamsa = getAyanamsa(jdNewMoon)
        val siderealSunLon = (sunLonNm - ayanamsa + 360.0) % 360.0

        val monthIdx = floor(siderealSunLon / 30.0).toInt().coerceIn(0, 11)
        val monthName = MONTH_NAMES[monthIdx]

        // 4. Calculate Vikram Samvat Year
        val vsYear = calculateVsYear(date.year, date.monthValue, monthIdx)

        // 5. Format Gregorian Date: "21 May 2026"
        val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
        val dateString = date.format(dateFormatter)

        val jainTithiStr = "$monthName $paksha $tithiName"

        val result = PanchangResult(
            dateString = dateString,
            jainTithi = jainTithiStr,
            vsYear = vsYear,
            sunrise = sunriseStr,
            sunset = sunsetStr
        )
        resultCache[key] = result
        return result
    }

    private fun getJulianDate(year: Int, month: Int, day: Int, hour: Double): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
        return jd + hour / 24.0
    }

    private fun getSunMoonLongitudes(jd: Double): Pair<Double, Double> {
        val t = (jd - 2451545.0) / 36525.0

        // Sun mean longitude and anomaly
        val lSun = 280.466 + 36000.770 * t
        val gSun = 357.528 + 35999.050 * t
        var lambdaSun = lSun + 1.915 * sin(Math.toRadians(gSun)) + 0.020 * sin(Math.toRadians(2.0 * gSun))
        lambdaSun = (lambdaSun % 360.0 + 360.0) % 360.0

        // Moon mean parameters
        val lMoon = 218.316 + 481267.881 * t
        val mMoon = 134.963 + 477198.868 * t
        val dMoon = 297.850 + 445267.111 * t
        val fMoon = 93.272 + 483202.018 * t

        // Moon true longitude (simplified Meeus)
        var lambdaMoon = lMoon +
                6.289 * sin(Math.toRadians(mMoon)) +
                1.274 * sin(Math.toRadians(2.0 * dMoon - mMoon)) +
                0.658 * sin(Math.toRadians(2.0 * dMoon)) +
                0.214 * sin(Math.toRadians(2.0 * mMoon)) -
                0.186 * sin(Math.toRadians(gSun)) -
                0.114 * sin(Math.toRadians(2.0 * fMoon)) +
                0.080 * sin(Math.toRadians(2.0 * dMoon + mMoon))
        lambdaMoon = (lambdaMoon % 360.0 + 360.0) % 360.0

        return Pair(lambdaSun, lambdaMoon)
    }

    private fun getAyanamsa(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val year = 2000.0 + t * 100.0
        return 23.85 + 0.01396 * (year - 2000.0) // Simplified Lahiri Ayanamsa
    }

    private fun findPrecedingNewMoon(jdStart: Double): Double {
        var jd = jdStart
        val step = 0.05

        var (sLon, mLon) = getSunMoonLongitudes(jd)
        var lastDiff = (mLon - sLon + 360.0) % 360.0

        while (true) {
            jd -= step
            val (s, m) = getSunMoonLongitudes(jd)
            val diff = (m - s + 360.0) % 360.0

            if (lastDiff < 15.0 && diff > 345.0) {
                var lowJd = jd
                var highJd = jd + step
                for (i in 0 until 15) {
                    val midJd = (lowJd + highJd) / 2.0
                    val (sRef, mRef) = getSunMoonLongitudes(midJd)
                    val dRef = (mRef - sRef + 360.0) % 360.0
                    if (dRef < 180.0) {
                        highJd = midJd
                    } else {
                        lowJd = midJd
                    }
                }
                return (lowJd + highJd) / 2.0
            }
            lastDiff = diff
            if (jdStart - jd > 40.0) {
                return jdStart - 29.53
            }
        }
    }

    private fun calculateVsYear(gregorianYear: Int, gregorianMonth: Int, monthIdx: Int): Int {
        return if (monthIdx >= 6) {
            if (gregorianMonth >= 10) {
                gregorianYear + 57
            } else {
                gregorianYear + 56
            }
        } else {
            gregorianYear + 56
        }
    }
}

