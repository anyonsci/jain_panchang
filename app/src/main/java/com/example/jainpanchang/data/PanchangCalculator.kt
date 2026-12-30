package com.example.jainpanchang.data

import com.example.jainpanchang.astronomy.SolarPosition
import com.example.jainpanchang.astronomy.TithiAstronomy
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.max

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
    val isHighlightedTithi: Boolean,
    val calculationMode: TithiCalculationMode = TithiCalculationMode.EK_TITHI,
    val originalUdayaTithi: String? = null,
    val secondaryTithiLabel: String? = null,
    val observanceNote: String? = null,
    val isVriddhiSecondDay: Boolean = false,
    val tithiEndFormatted: String? = null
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

    private data class LunarMonthSpan(
        val startInclusive: Instant,
        val endExclusive: Instant,
        val monthIdx: Int,
        val monthName: String
    )

    private val detailsCache = ConcurrentHashMap<String, CachedDayDetails>()
    private val udayaRecordCache = ConcurrentHashMap<String, PanchangDayRecord>()
    private val modeRecordCache = ConcurrentHashMap<String, PanchangDayRecord>()
    private val lunarMonthCache = java.util.concurrent.CopyOnWriteArrayList<LunarMonthSpan>()
    private const val MODE_PAD_DAYS = 20L

    private val TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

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
        java.time.DayOfWeek.SUNDAY to listOf(ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH),
        java.time.DayOfWeek.MONDAY to listOf(ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR),
        java.time.DayOfWeek.TUESDAY to listOf(ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL),
        java.time.DayOfWeek.WEDNESDAY to listOf(ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG),
        java.time.DayOfWeek.THURSDAY to listOf(ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT),
        java.time.DayOfWeek.FRIDAY to listOf(ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG),
        java.time.DayOfWeek.SATURDAY to listOf(ChoghadiyaType.LABH, ChoghadiyaType.UDVEG, ChoghadiyaType.SHUBH, ChoghadiyaType.AMRIT, ChoghadiyaType.CHAR, ChoghadiyaType.ROG, ChoghadiyaType.KAAL, ChoghadiyaType.LABH)
    )

    fun zoneId(timezone: String): ZoneId = try {
        ZoneId.of(timezone)
    } catch (_: Exception) {
        ZoneId.of("Asia/Kolkata")
    }

    /**
     * Parses `"Month Paksha Tithi"` (including two-word Adhik months like `"Adhik Jeth Sud 5"`)
     * into `(month, paksha, tithi)`.
     */
    fun parseTithiDisplayParts(jainTithi: String): Triple<String, String, String> {
        val parts = jainTithi.trim().split(" ").filter { it.isNotEmpty() }
        return if (parts.size >= 3) {
            val month = parts.dropLast(2).joinToString(" ")
            val paksha = parts[parts.size - 2]
            val tithiName = parts[parts.size - 1]
            Triple(month, paksha, tithiName)
        } else {
            Triple("", "", jainTithi)
        }
    }

    fun isHighlightedTithi(jainTithi: String): Boolean {
        val (_, paksha, tithiName) = parseTithiDisplayParts(jainTithi)
        if (paksha == "Sud" && tithiName == "5") return true
        if (tithiName == "8") return true
        if (tithiName == "14") return true
        return false
    }

    fun calculateDayDetails(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String,
        nowOverride: ZonedDateTime? = null,
        calculationMode: TithiCalculationMode = TithiCalculationMode.EK_TITHI
    ): DayDetails {
        val zoneId = zoneId(timezone)
        val now = (nowOverride ?: ZonedDateTime.now(zoneId)).withZoneSameInstant(zoneId)

        val key = "${date}_${latitude}_${longitude}_${timezone}"
        val baseDetails = detailsCache[key]?.withCurrentTime(now) ?: run {
            val todayRecord = calculateUdayaDayRecord(date, latitude, longitude, timezone)
            val tomorrowSun = computeSunZonedTimes(date.plusDays(1), latitude, longitude, zoneId)
            val sunrise = todayRecord.sunrise
            val sunset = todayRecord.sunset
            val nextSunrise = tomorrowSun.first

            val dayDurationSeconds = max(0L, Duration.between(sunrise, sunset).seconds)
            val nightDurationSeconds = max(0L, Duration.between(sunset, nextSunrise).seconds)

            val navkarshiTime = sunrise.plusMinutes(48)
            val porshiTime = sunrise.plusSeconds(dayDurationSeconds / 4)
            val sadhPorshiTime = sunrise.plusSeconds((3 * dayDurationSeconds) / 8)

            val sunriseStr = formatTimeRounded(sunrise)
            val sunsetStr = formatTimeRounded(sunset)
            val navkarshiStr = formatTimeRounded(navkarshiTime)
            val porshiStr = formatTimeRounded(porshiTime)
            val sadhPorshiStr = formatTimeRounded(sadhPorshiTime)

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
                        startTime = formatTimeRounded(start),
                        endTime = formatTimeRounded(end),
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
                        startTime = formatTimeRounded(start),
                        endTime = formatTimeRounded(end),
                        type = type,
                        isCurrent = false
                    )
                )
            }

            val cached = CachedDayDetails(
                details = DayDetails(
                    date = date,
                    jainTithi = todayRecord.jainTithi,
                    vsYear = todayRecord.vsYear,
                    sunrise = sunriseStr,
                    sunset = sunsetStr,
                    navkarshi = navkarshiStr,
                    porshi = porshiStr,
                    sadhPorshi = sadhPorshiStr,
                    dayChoghadiyas = dayChoghadiyas,
                    nightChoghadiyas = nightChoghadiyas,
                    isHighlightedTithi = isHighlightedTithi(todayRecord.jainTithi),
                    tithiEndFormatted = formatTithiEnd(date, todayRecord.tithiEnd)
                ),
                daySlotRanges = daySlotRanges,
                nightSlotRanges = nightSlotRanges
            )
            detailsCache[key] = cached
            cached.withCurrentTime(now)
        }

        val adjusted = calculateForMode(date, latitude, longitude, timezone, calculationMode)
        return baseDetails.copy(
            jainTithi = adjusted.jainTithi,
            vsYear = adjusted.vsYear,
            isHighlightedTithi = BeTithiAdapter.isHighlightedForMode(adjusted, calculationMode),
            calculationMode = calculationMode,
            originalUdayaTithi = adjusted.originalUdayaTithi,
            secondaryTithiLabel = adjusted.secondaryTithiLabel,
            observanceNote = adjusted.observanceNote,
            isVriddhiSecondDay = adjusted.isVriddhiSecondDay,
            tithiEndFormatted = formatTithiEnd(date, adjusted.tithiEnd)
        )
    }

    /**
     * Computes the astronomical Udaya Tithi record (with exact sunrise, sunset, tithi start/end,
     * Adhika Masa handling, and any Kshay tithi spans) for [date] using [TithiAstronomy], cached
     * per date and location.
     */
    fun calculateUdayaDayRecord(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String
    ): PanchangDayRecord {
        val key = "${date}_${latitude}_${longitude}_${timezone}"
        udayaRecordCache[key]?.let { return it }

        val zoneId = zoneId(timezone)
        val (sunrise, sunset) = computeSunZonedTimes(date, latitude, longitude, zoneId)
        val (nextSunrise, _) = computeSunZonedTimes(date.plusDays(1), latitude, longitude, zoneId)

        val sunriseStr = formatTimeRounded(sunrise)
        val sunsetStr = formatTimeRounded(sunset)

        val sunriseInstant = sunrise.toInstant()
        val nextSunriseInstant = nextSunrise.toInstant()

        val tithiNumber = TithiAstronomy.tithiNumberAt(sunriseInstant)
        val tithiNumberNext = TithiAstronomy.tithiNumberAt(nextSunriseInstant)
        val paksha = BeTithiAdapter.pakshaForIndex(tithiNumber)
        val tithiName = BeTithiAdapter.displayTithiToken(tithiNumber)
        val (monthIdx, monthName) = monthInfoAtInstant(sunriseInstant)
        val vsYear = calculateVsYear(date.year, date.monthValue, monthIdx)
        val jainTithiStr = "$monthName $paksha $tithiName"

        val tithiStartInstant = TithiAstronomy.findTithiStartInstant(sunriseInstant, tithiNumber)
        val transitions = TithiAstronomy.findTithiTransitions(sunriseInstant, nextSunriseInstant)
        val tithiEndInstant = transitions.firstOrNull { it.fromTithi == tithiNumber }?.instant
            ?: TithiAstronomy.findTithiEndInstant(sunriseInstant, tithiNumber)

        val kshaySpans = mutableListOf<KshayTithiSpan>()
        for (i in 0 until transitions.lastIndex) {
            val startTr = transitions[i]
            val endTr = transitions[i + 1]
            val kshayNum = startTr.toTithi
            if (kshayNum != tithiNumber &&
                kshayNum != tithiNumberNext &&
                !endTr.instant.isAfter(nextSunriseInstant)
            ) {
                val midInstant = Instant.ofEpochMilli(
                    (startTr.instant.toEpochMilli() + endTr.instant.toEpochMilli()) ushr 1
                )
                val (_, kshayMonthName) = monthInfoAtInstant(midInstant)
                kshaySpans.add(
                    KshayTithiSpan(
                        monthName = kshayMonthName,
                        paksha = BeTithiAdapter.pakshaForIndex(kshayNum),
                        tithiIndex = kshayNum,
                        tithiName = BeTithiAdapter.displayTithiToken(kshayNum),
                        start = startTr.instant.atZone(zoneId),
                        end = endTr.instant.atZone(zoneId)
                    )
                )
            }
        }

        val record = PanchangDayRecord(
            date = date,
            jainTithi = jainTithiStr,
            monthName = monthName,
            paksha = paksha,
            tithiNumber = tithiNumber,
            tithiName = tithiName,
            vsYear = vsYear,
            sunrise = sunrise,
            sunset = sunset,
            tithiStart = tithiStartInstant.atZone(zoneId),
            tithiEnd = tithiEndInstant.atZone(zoneId),
            sunriseFormatted = sunriseStr,
            sunsetFormatted = sunsetStr,
            isParva = BeTithiAdapter.isMajorParva(tithiNumber),
            originalUdayaTithi = jainTithiStr,
            kshayTithiRanges = kshaySpans
        )
        udayaRecordCache[key] = record
        return record
    }

    /** Computes a single day's record under the selected [mode] (with Paksha padding). */
    fun calculateForMode(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String,
        mode: TithiCalculationMode
    ): PanchangDayRecord {
        val cacheKey = "${mode.storageValue}_${date}_${latitude}_${longitude}_${timezone}"
        modeRecordCache[cacheKey]?.let { return it }

        val padded = calculateUdayaDayRecords(
            startDate = date.minusDays(MODE_PAD_DAYS),
            endDate = date.plusDays(MODE_PAD_DAYS),
            latitude = latitude,
            longitude = longitude,
            timezone = timezone
        )
        val transformed = BeTithiAdapter.transformForMode(padded, mode)
        for (record in transformed) {
            if (!record.date.isBefore(date.minusDays(10)) && !record.date.isAfter(date.plusDays(10))) {
                val k = "${mode.storageValue}_${record.date}_${latitude}_${longitude}_${timezone}"
                modeRecordCache[k] = record
            }
        }
        return transformed.firstOrNull { it.date == date }
            ?: calculateUdayaDayRecord(date, latitude, longitude, timezone)
    }

    /** Computes grid day records under the selected [mode] without re-running astronomical math. */
    fun calculateGridForMode(
        dates: List<LocalDate>,
        latitude: Double,
        longitude: Double,
        timezone: String,
        mode: TithiCalculationMode
    ): List<PanchangDayRecord> {
        if (dates.isEmpty()) return emptyList()
        val minDate = dates.minOrNull()!!.minusDays(MODE_PAD_DAYS)
        val maxDate = dates.maxOrNull()!!.plusDays(MODE_PAD_DAYS)
        val padded = calculateUdayaDayRecords(minDate, maxDate, latitude, longitude, timezone)
        val transformed = BeTithiAdapter.transformForMode(padded, mode)
        val mapped = transformed.associateBy { it.date }
        val innerStart = dates.minOrNull()!!
        val innerEnd = dates.maxOrNull()!!
        for (record in transformed) {
            if (!record.date.isBefore(innerStart) && !record.date.isAfter(innerEnd)) {
                val k = "${mode.storageValue}_${record.date}_${latitude}_${longitude}_${timezone}"
                modeRecordCache[k] = record
            }
        }
        return dates.map { date ->
            mapped[date] ?: calculateUdayaDayRecord(date, latitude, longitude, timezone)
        }
    }

    fun calculateUdayaDayRecords(
        startDate: LocalDate,
        endDate: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String
    ): List<PanchangDayRecord> {
        val result = mutableListOf<PanchangDayRecord>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            result.add(calculateUdayaDayRecord(cursor, latitude, longitude, timezone))
            cursor = cursor.plusDays(1)
        }
        return result
    }

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezone: String,
        useCache: Boolean = true
    ): PanchangResult {
        val record = calculateUdayaDayRecord(date, latitude, longitude, timezone)
        return PanchangResult(
            dateString = date.format(DISPLAY_DATE_FMT),
            jainTithi = record.jainTithi,
            vsYear = record.vsYear,
            sunrise = record.sunriseFormatted,
            sunset = record.sunsetFormatted
        )
    }

    private fun computeSunZonedTimes(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId
    ): Pair<ZonedDateTime, ZonedDateTime> {
        val riseInstant = SolarPosition.computeSunriseUtc(
            date = date,
            latitudeDeg = latitude,
            longitudeDeg = longitude
        )
        val setInstant = SolarPosition.computeSunsetUtc(
            date = date,
            latitudeDeg = latitude,
            longitudeDeg = longitude
        )
        val rise = riseInstant?.atZone(zoneId) ?: ZonedDateTime.of(date, LocalTime.of(6, 0), zoneId)
        val set = setInstant?.atZone(zoneId) ?: ZonedDateTime.of(date, LocalTime.of(18, 30), zoneId)
        return rise to set
    }

    private fun monthInfoAtInstant(instant: Instant): Pair<Int, String> {
        lunarMonthCache.firstOrNull {
            !instant.isBefore(it.startInclusive) && instant.isBefore(it.endExclusive)
        }?.let { return it.monthIdx to it.monthName }

        val prevNewMoon = TithiAstronomy.findPrecedingNewMoon(instant)
        val nextNewMoon = TithiAstronomy.findNextNewMoon(prevNewMoon)
        val rasiStart = floor(TithiAstronomy.computeSiderealSolarLongitudeDeg(prevNewMoon) / 30.0)
            .toInt()
            .coerceIn(0, 11)
        val rasiEnd = floor(TithiAstronomy.computeSiderealSolarLongitudeDeg(nextNewMoon) / 30.0)
            .toInt()
            .coerceIn(0, 11)
        val name = if (rasiStart == rasiEnd) {
            "Adhik ${MONTH_NAMES[rasiStart]}"
        } else {
            MONTH_NAMES[rasiStart]
        }
        lunarMonthCache.add(LunarMonthSpan(prevNewMoon, nextNewMoon, rasiStart, name))
        return rasiStart to name
    }

    private fun formatTimeRounded(zdt: ZonedDateTime): String {
        val rounded = if (zdt.second >= 30) zdt.plusMinutes(1).withSecond(0).withNano(0) else zdt.withSecond(0).withNano(0)
        return rounded.format(TIME_FMT).uppercase(Locale.ENGLISH)
    }

    private fun formatTithiEnd(date: LocalDate, tithiEnd: ZonedDateTime): String {
        val timePart = formatTimeRounded(tithiEnd)
        return if (tithiEnd.toLocalDate() == date) {
            "Ends $timePart"
        } else {
            "Ends ${tithiEnd.format(SHORT_DATE_FMT)}, $timePart"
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
