package com.example.jainpanchang.data

import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * User-selectable calendar tithi calculation mode.
 *
 * - [UDAYA]: Standard sunrise-to-sunrise (Ek-Tithi) calculation.
 * - [BE_TITHI]: Shwetambar Be-Tithi post-processing layer applied on top of Udaya Tithi output.
 */
enum class TithiCalculationMode(
    val storageValue: String,
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    UDAYA(
        storageValue = "UDAYA",
        shortLabel = "Ek-Tithi",
        displayName = "Udaya Tithi (Standard)",
        description = "Standard sunrise-to-sunrise tithi"
    ),
    BE_TITHI(
        storageValue = "BE_TITHI",
        shortLabel = "Be-Tithi",
        displayName = "Shwetambar Be-Tithi",
        description = "Parva-priority & Pradosh aligned"
    );

    companion object {
        fun fromStorageValue(raw: String?): TithiCalculationMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: UDAYA
    }
}

/**
 * Represents a Kshay (skipped) tithi that begins after sunrise of one civil date
 * and ends before sunrise of the following civil date.
 */
data class KshayTithiSpan(
    val monthName: String,
    val paksha: String,
    val tithiIndex: Int, // 1..30 (1..15 Sud, 16..30 Vad)
    val tithiName: String, // "1".."14", "15" (Poonam), "30" (Amas)
    val start: ZonedDateTime,
    val end: ZonedDateTime
) {
    val fullLabel: String get() = "$monthName $paksha $tithiName"
    val shortLabel: String get() = "$paksha $tithiName"
}

/**
 * Backward-compatible daily Panchang record holding the base Udaya Tithi data
 * and exact astronomical timestamps, plus optional Shwetambar Be-Tithi display overrides.
 */
data class PanchangDayRecord(
    val date: LocalDate,
    val jainTithi: String,                 // Display tithi string, e.g. "Jeth Sud 14"
    val monthName: String,                 // Display month name, e.g. "Jeth"
    val paksha: String,                    // Display paksha, "Sud" or "Vad"
    val tithiNumber: Int,                  // Display canonical tithi index 1..30 (1..15 Sud, 16..30 Vad)
    val tithiName: String,                 // Display tithi token: "1".."14", "15", or "30"
    val vsYear: Int,
    val sunrise: ZonedDateTime,
    val sunset: ZonedDateTime,
    val tithiStart: ZonedDateTime,         // Exact start of the original Udaya tithi
    val tithiEnd: ZonedDateTime,           // Exact end of the original Udaya tithi
    val sunriseFormatted: String,
    val sunsetFormatted: String,
    val isParva: Boolean,                  // True for primary major Parva (8, 14, 15, 30)
    // Original Udaya Tithi preserved untouched across Be-Tithi transformations
    val originalUdayaTithi: String = jainTithi,
    val kshayTithiRanges: List<KshayTithiSpan> = emptyList(),
    // Optional Be-Tithi post-processing fields
    val secondaryTithiLabel: String? = null,
    val observanceNote: String? = null,
    val isVriddhiSecondDay: Boolean = false,
    val isAdjustedForBeTithi: Boolean = false
) {
    val shortLabel: String get() = "$paksha $tithiName"
    val pakshaTithiNumber: Int get() = BeTithiAdapter.pakshaTithiNumber(tithiNumber)
}

/**
 * Pure, stateless post-processing adapter that transforms pre-computed Udaya Tithi day records
 * into Shwetambar Be-Tithi adjusted records without modifying astronomical calculations.
 */
object BeTithiAdapter {

    const val VRIDDHI_LABEL = "Be-Tithi / Vriddhi"

    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

    /** Maps canonical tithi index (1..30) to its paksha-local number (1..15). */
    fun pakshaTithiNumber(tithiIndex: Int): Int {
        val normalized = ((tithiIndex - 1) % 30 + 30) % 30 + 1
        return if (normalized <= 15) normalized else normalized - 15
    }

    /** Formats canonical tithi index (1..30) using the app's display token convention. */
    fun displayTithiToken(tithiIndex: Int): String {
        val normalized = ((tithiIndex - 1) % 30 + 30) % 30 + 1
        return when {
            normalized <= 15 -> normalized.toString()
            normalized == 30 -> "30"
            else -> (normalized - 15).toString()
        }
    }

    /** Returns "Sud" for tithi indices 1..15 and "Vad" for 16..30. */
    fun pakshaForIndex(tithiIndex: Int): String {
        val normalized = ((tithiIndex - 1) % 30 + 30) % 30 + 1
        return if (normalized <= 15) "Sud" else "Vad"
    }

    /**
     * Major Parva tithis given separation and Pradosh priority: 8, 14, 15 (Poonam), and 30 (Amas).
     */
    fun isMajorParva(tithiIndex: Int): Boolean {
        val pt = pakshaTithiNumber(tithiIndex)
        return pt == 8 || pt == 14 || pt == 15
    }

    /**
     * Returns whether a tithi starting at [tithiStart] and ending at [tithiEnd] starts after
     * [sunrise] and prevails across afternoon/sunset (Pradosh) on that civil date.
     */
    fun coversDaytimePradosh(
        tithiStart: ZonedDateTime,
        tithiEnd: ZonedDateTime,
        sunrise: ZonedDateTime,
        sunset: ZonedDateTime
    ): Boolean =
        tithiStart.isAfter(sunrise) &&
            !tithiStart.isAfter(sunset) &&
            !tithiEnd.isBefore(sunset)

    /**
     * Resolves whether a record should be highlighted in the UI for the active [mode].
     *
     * Uses the app's highlighted Parva set (`Sud 5`, `8`, `14`) in both modes; `Sud 15` (Poonam)
     * and `Vad 30` (Amas) keep their scheduling priority inside [transformToBeTithi] without
     * receiving the Parva star/banner highlight. In [TithiCalculationMode.BE_TITHI], duplicate
     * highlights on Vriddhi 2nd days are suppressed.
     */
    fun isHighlightedForMode(record: PanchangDayRecord, mode: TithiCalculationMode): Boolean =
        when (mode) {
            TithiCalculationMode.UDAYA -> PanchangCalculator.isHighlightedTithi(record.jainTithi)
            TithiCalculationMode.BE_TITHI ->
                !record.isVriddhiSecondDay &&
                    PanchangCalculator.isHighlightedTithi(record.jainTithi)
        }

    /**
     * Pure, stateless mapping function transforming an ordered list of Udaya Tithi day records
     * into Shwetambar Be-Tithi adjusted records.
     *
     * Rules applied per Paksha fortnight:
     * 1. **Vriddhi deduplication:** On repeated consecutive tithis, anchor the primary Parva to
     *    the first date and mark the second with [VRIDDHI_LABEL] and `isParva = false`.
     * 2. **Kshay Parva separation & promotion:** Never allow two major Parvas (`8`, `14`, `15`, `30`)
     *    to compress onto one date; separate them onto consecutive dates and absorb compression
     *    onto an earlier Vriddhi slot or non-Parva pair within the same Paksha.
     * 3. **Daytime / Pradosh alignment:** When a major Parva starts after sunrise and covers
     *    afternoon/sunset on the preceding date (without colliding with another major Parva),
     *    assign it to that current civil date and mark the following sunrise occurrence as Vriddhi.
     *
     * All original Udaya fields ([PanchangDayRecord.originalUdayaTithi], sunrise, sunset,
     * tithiStart, tithiEnd, vsYear, kshayTithiRanges) are preserved intact.
     */
    fun transformToBeTithi(udayaDaysList: List<PanchangDayRecord>): List<PanchangDayRecord> {
        if (udayaDaysList.isEmpty()) return emptyList()

        val days = udayaDaysList
            .sortedBy { it.date }
            .map { record ->
                record.copy(
                    isParva = isMajorParva(record.tithiNumber),
                    originalUdayaTithi = record.originalUdayaTithi
                )
            }
            .toMutableList()

        // Pass 1: Vriddhi (repeated tithi across consecutive dates)
        for (i in 1 until days.size) {
            val prev = days[i - 1]
            val curr = days[i]
            if (isConsecutive(prev, curr) && curr.tithiNumber == prev.tithiNumber) {
                days[i] = curr.copy(
                    isParva = false,
                    isVriddhiSecondDay = true,
                    secondaryTithiLabel = VRIDDHI_LABEL,
                    observanceNote = "$VRIDDHI_LABEL: primary observance on ${prev.date.format(SHORT_DATE_FMT)}",
                    isAdjustedForBeTithi = true
                )
            }
        }

        // Pass 2: Kshay Parva separation & promotion within each Paksha
        for (i in days.indices) {
            if (i + 1 >= days.size || !isConsecutive(days[i], days[i + 1])) continue
            val host = days[i]
            val parvaKshay = host.kshayTithiRanges.lastOrNull { isMajorParva(it.tithiIndex) } ?: continue

            val hostIsParva = host.isParva
            if (hostIsParva) {
                // Collision of two major Parvas (e.g., Sud 14 + Kshay Sud 15, or Vad 14 + Kshay Vad 30).
                // Separate them by shifting host's Parva (and preceding non-Parvas) 1 day earlier.
                val vriddhiAbsorbIdx = findEarlierSamePakshaSlot(days, i) { idx ->
                    days[idx].isVriddhiSecondDay && !days[idx].isParva
                }
                val nonParvaPairIdx = if (vriddhiAbsorbIdx == null) {
                    findEarlierSamePakshaSlot(days, i) { idx ->
                        idx + 1 <= i &&
                            !days[idx].isParva &&
                            !days[idx + 1].isParva &&
                            samePaksha(days[idx], days[idx + 1])
                    }
                } else {
                    null
                }
                val fallbackNonParvaIdx = if (vriddhiAbsorbIdx == null && nonParvaPairIdx == null) {
                    findEarlierSamePakshaSlot(days, i) { idx -> !days[idx].isParva }
                } else {
                    null
                }

                when {
                    vriddhiAbsorbIdx != null -> {
                        for (j in vriddhiAbsorbIdx until i) {
                            val src = days[j + 1]
                            days[j] = days[j].withAssignedTithi(
                                monthName = src.monthName,
                                paksha = src.paksha,
                                tithiIndex = src.tithiNumber,
                                tithiName = src.tithiName,
                                isParva = src.isParva,
                                isVriddhiSecondDay = false,
                                secondaryTithiLabel = null,
                                observanceNote = if (src.isParva) {
                                    "Shifted earlier to keep ${src.shortLabel} and ${parvaKshay.shortLabel} separate"
                                } else {
                                    "Shifted earlier for Be-Tithi alignment"
                                }
                            )
                        }
                        days[i] = days[i].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Kshay ${parvaKshay.shortLabel} separated onto ${days[i].date.format(SHORT_DATE_FMT)} (starts ${formatTime(parvaKshay.start)})"
                        )
                    }

                    nonParvaPairIdx != null -> {
                        val base = days[nonParvaPairIdx]
                        val absorbed = days[nonParvaPairIdx + 1]
                        days[nonParvaPairIdx] = base.copy(
                            secondaryTithiLabel = appendSecondary(base.secondaryTithiLabel, absorbed.shortLabel),
                            observanceNote = "Be-Tithi: ${base.shortLabel}–${absorbed.shortLabel} combined to separate ${host.shortLabel} and ${parvaKshay.shortLabel}",
                            isAdjustedForBeTithi = true
                        )
                        for (j in (nonParvaPairIdx + 1) until i) {
                            val src = days[j + 1]
                            days[j] = days[j].withAssignedTithi(
                                monthName = src.monthName,
                                paksha = src.paksha,
                                tithiIndex = src.tithiNumber,
                                tithiName = src.tithiName,
                                isParva = src.isParva,
                                isVriddhiSecondDay = false,
                                secondaryTithiLabel = null,
                                observanceNote = if (src.isParva) {
                                    "Shifted earlier to keep ${src.shortLabel} and ${parvaKshay.shortLabel} separate"
                                } else {
                                    "Shifted earlier for Be-Tithi alignment"
                                }
                            )
                        }
                        days[i] = days[i].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Kshay ${parvaKshay.shortLabel} separated onto ${days[i].date.format(SHORT_DATE_FMT)} (starts ${formatTime(parvaKshay.start)})"
                        )
                    }

                    fallbackNonParvaIdx != null -> {
                        val base = days[fallbackNonParvaIdx]
                        val nextSrc = days[fallbackNonParvaIdx + 1]
                        if (nextSrc.isParva) {
                            days[fallbackNonParvaIdx] = base.withAssignedTithi(
                                monthName = nextSrc.monthName,
                                paksha = nextSrc.paksha,
                                tithiIndex = nextSrc.tithiNumber,
                                tithiName = nextSrc.tithiName,
                                isParva = true,
                                isVriddhiSecondDay = false,
                                secondaryTithiLabel = appendSecondary(base.secondaryTithiLabel, base.shortLabel),
                                observanceNote = "Be-Tithi: ${nextSrc.shortLabel} shifted earlier (${base.shortLabel} secondary) to separate ${parvaKshay.shortLabel}"
                            )
                        } else {
                            days[fallbackNonParvaIdx] = base.copy(
                                secondaryTithiLabel = appendSecondary(base.secondaryTithiLabel, nextSrc.shortLabel),
                                observanceNote = "Be-Tithi: combined to separate ${host.shortLabel} and ${parvaKshay.shortLabel}",
                                isAdjustedForBeTithi = true
                            )
                        }
                        for (j in (fallbackNonParvaIdx + 1) until i) {
                            val src = days[j + 1]
                            days[j] = days[j].withAssignedTithi(
                                monthName = src.monthName,
                                paksha = src.paksha,
                                tithiIndex = src.tithiNumber,
                                tithiName = src.tithiName,
                                isParva = src.isParva,
                                isVriddhiSecondDay = false,
                                secondaryTithiLabel = null,
                                observanceNote = "Shifted earlier for Be-Tithi Parva separation"
                            )
                        }
                        days[i] = days[i].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Kshay ${parvaKshay.shortLabel} separated onto ${days[i].date.format(SHORT_DATE_FMT)}"
                        )
                    }
                }
            } else {
                // Non-Parva host day + Kshay major Parva (e.g., Sud 7 + Kshay Sud 8, or Sud 13 + Kshay Sud 14).
                val displaced = host
                var absorbedIntoPrev = false
                if (!displaced.isVriddhiSecondDay && i > 0 && isConsecutive(days[i - 1], displaced) &&
                    samePaksha(days[i - 1], displaced) && !days[i - 1].isParva
                ) {
                    val prev = days[i - 1]
                    if (prev.isVriddhiSecondDay) {
                        days[i - 1] = prev.withAssignedTithi(
                            monthName = displaced.monthName,
                            paksha = displaced.paksha,
                            tithiIndex = displaced.tithiNumber,
                            tithiName = displaced.tithiName,
                            isParva = false,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Shifted earlier for Kshay ${parvaKshay.shortLabel}"
                        )
                        absorbedIntoPrev = true
                    } else if (prev.secondaryTithiLabel == null) {
                        days[i - 1] = prev.copy(
                            secondaryTithiLabel = displaced.shortLabel,
                            observanceNote = "Be-Tithi: ${prev.shortLabel}–${displaced.shortLabel} combined for Kshay ${parvaKshay.shortLabel}",
                            isAdjustedForBeTithi = true
                        )
                        absorbedIntoPrev = true
                    }
                }

                val hostSecondary = if (!absorbedIntoPrev && !displaced.isVriddhiSecondDay) {
                    appendSecondary(host.secondaryTithiLabel, displaced.shortLabel)
                } else {
                    null
                }
                days[i] = host.withAssignedTithi(
                    monthName = parvaKshay.monthName,
                    paksha = parvaKshay.paksha,
                    tithiIndex = parvaKshay.tithiIndex,
                    tithiName = parvaKshay.tithiName,
                    isParva = true,
                    isVriddhiSecondDay = false,
                    secondaryTithiLabel = hostSecondary,
                    observanceNote = "Kshay ${parvaKshay.shortLabel} assigned to ${host.date.format(SHORT_DATE_FMT)} (starts ${formatTime(parvaKshay.start)})"
                )
            }
        }

        // Pass 3: Daytime / Pradosh alignment for non-Kshay major Parvas
        for (i in 0 until days.lastIndex) {
            val curr = days[i]
            val next = days[i + 1]
            if (!isConsecutive(curr, next)) continue
            if (!next.isParva || next.isVriddhiSecondDay || next.isAdjustedForBeTithi) continue
            if (curr.isParva) continue

            if (coversDaytimePradosh(next.tithiStart, next.tithiEnd, curr.sunrise, curr.sunset)) {
                var absorbedIntoPrev = false
                if (!curr.isVriddhiSecondDay && i > 0 && isConsecutive(days[i - 1], curr) &&
                    samePaksha(days[i - 1], curr) && !days[i - 1].isParva
                ) {
                    val prev = days[i - 1]
                    if (prev.isVriddhiSecondDay) {
                        days[i - 1] = prev.withAssignedTithi(
                            monthName = curr.monthName,
                            paksha = curr.paksha,
                            tithiIndex = curr.tithiNumber,
                            tithiName = curr.tithiName,
                            isParva = false,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Shifted earlier for Pradosh ${next.shortLabel}"
                        )
                        absorbedIntoPrev = true
                    } else if (prev.secondaryTithiLabel == null) {
                        days[i - 1] = prev.copy(
                            secondaryTithiLabel = curr.shortLabel,
                            observanceNote = "Be-Tithi: ${prev.shortLabel}–${curr.shortLabel} combined for Pradosh ${next.shortLabel}",
                            isAdjustedForBeTithi = true
                        )
                        absorbedIntoPrev = true
                    }
                }

                val currSecondary = if (!absorbedIntoPrev && !curr.isVriddhiSecondDay) {
                    appendSecondary(curr.secondaryTithiLabel, curr.shortLabel)
                } else {
                    null
                }
                days[i] = curr.withAssignedTithi(
                    monthName = next.monthName,
                    paksha = next.paksha,
                    tithiIndex = next.tithiNumber,
                    tithiName = next.tithiName,
                    isParva = true,
                    isVriddhiSecondDay = false,
                    secondaryTithiLabel = currSecondary,
                    observanceNote = "Pradosh-aligned: ${next.shortLabel} starts ${formatTime(next.tithiStart)}"
                )
                days[i + 1] = next.copy(
                    isParva = false,
                    isVriddhiSecondDay = true,
                    secondaryTithiLabel = VRIDDHI_LABEL,
                    observanceNote = "$VRIDDHI_LABEL: primary observance on ${curr.date.format(SHORT_DATE_FMT)}",
                    isAdjustedForBeTithi = true
                )
            }
        }

        return days.toList()
    }

    private fun isConsecutive(a: PanchangDayRecord, b: PanchangDayRecord): Boolean =
        b.date == a.date.plusDays(1)

    private fun samePaksha(a: PanchangDayRecord, b: PanchangDayRecord): Boolean =
        a.monthName == b.monthName && a.paksha == b.paksha

    private fun findEarlierSamePakshaSlot(
        days: List<PanchangDayRecord>,
        endExclusive: Int,
        predicate: (Int) -> Boolean
    ): Int? {
        val anchor = days[endExclusive]
        var k = endExclusive - 1
        while (k >= 0) {
            if (!isConsecutive(days[k], days[k + 1]) || !samePaksha(days[k], anchor)) {
                return null
            }
            if (predicate(k)) return k
            k--
        }
        return null
    }

    private fun appendSecondary(existing: String?, addition: String): String =
        when {
            existing.isNullOrBlank() -> addition
            existing.contains(addition) -> existing
            else -> "$existing · $addition"
        }

    private fun formatTime(zdt: ZonedDateTime): String =
        zdt.format(TIME_FMT).uppercase(Locale.ENGLISH)

    private fun PanchangDayRecord.withAssignedTithi(
        monthName: String,
        paksha: String,
        tithiIndex: Int,
        tithiName: String,
        isParva: Boolean,
        isVriddhiSecondDay: Boolean,
        secondaryTithiLabel: String?,
        observanceNote: String?
    ): PanchangDayRecord = copy(
        jainTithi = "$monthName $paksha $tithiName",
        monthName = monthName,
        paksha = paksha,
        tithiNumber = tithiIndex,
        tithiName = tithiName,
        isParva = isParva,
        isVriddhiSecondDay = isVriddhiSecondDay,
        secondaryTithiLabel = secondaryTithiLabel,
        observanceNote = observanceNote,
        isAdjustedForBeTithi = true
    )
}
