package com.example.jainpanchang.data

import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * User-selectable Shwetambar calendar tithi calculation mode.
 *
 * - [EK_TITHI]: Shwetambar Ek-Tithi Paksha (Sagarānandasūri / majority Tapā Gaccha).
 *   Sunrise-anchored with Parva protection (*Parvatithi Kṣaya-Vṛddhi nā thāy*):
 *   Parva tithis (`2, 5, 8, 11, 14, 15/30`) are never skipped or doubled, shifting
 *   any *kṣaya* or *vṛddhi* onto the paired non-Parva (`1, 4, 7, 10, 13, 13`).
 * - [BE_TITHI]: Shwetambar Be-Tithi Paksha (Rāmachandrasūri Samudāya).
 *   Sunrise-anchored, accepting astronomical *kṣaya* and *vṛddhi* of Parva tithis
 *   under the classical rule *kṣaye pūrvā tithiḥ kāryā, vṛddhau kāryā tathottarā*:
 *   Vṛddhi tithis appear on both sunrise days (primary observance on the 2nd / *uttara* day),
 *   and Kṣaya Parvas attach to the preceding (*pūrva*) sunrise day.
 */
enum class TithiCalculationMode(
    val storageValue: String,
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    EK_TITHI(
        storageValue = "EK_TITHI",
        shortLabel = "Ek-Tithi",
        displayName = "Shwetambar Ek-Tithi",
        description = "Sunrise tithi with Parva protection"
    ),
    BE_TITHI(
        storageValue = "BE_TITHI",
        shortLabel = "Be-Tithi",
        displayName = "Shwetambar Be-Tithi",
        description = "Accepts Kshay & Vriddhi (Kshaye Purva, Vriddhau Uttara)"
    );

    companion object {
        fun fromStorageValue(raw: String?): TithiCalculationMode = when {
            raw.equals(BE_TITHI.storageValue, ignoreCase = true) -> BE_TITHI
            else -> EK_TITHI // Defaults and migrates legacy "UDAYA" / "EK_TITHI"
        }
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
 * Daily Panchang record holding the base astronomical Udaya Tithi data
 * and exact astronomical timestamps, plus optional Ek-Tithi / Be-Tithi mode adjustments.
 */
data class PanchangDayRecord(
    val date: LocalDate,
    val jainTithi: String,                 // Display tithi string, e.g. "Jeth Sud 14"
    val monthName: String,                 // Display month name, e.g. "Jeth" or "Adhik Jeth"
    val paksha: String,                    // Display paksha, "Sud" or "Vad"
    val tithiNumber: Int,                  // Display canonical tithi index 1..30 (1..15 Sud, 16..30 Vad)
    val tithiName: String,                 // Display tithi token: "1".."14", "15", or "30"
    val vsYear: Int,
    val sunrise: ZonedDateTime,
    val sunset: ZonedDateTime,
    val tithiStart: ZonedDateTime,         // Exact start of the displayed tithi
    val tithiEnd: ZonedDateTime,           // Exact end of the displayed tithi
    val sunriseFormatted: String,
    val sunsetFormatted: String,
    val isParva: Boolean,                  // True for primary Parva day (2, 5, 8, 11, 14, 15, 30)
    // Original Udaya Tithi preserved untouched across mode transformations
    val originalUdayaTithi: String = jainTithi,
    val kshayTithiRanges: List<KshayTithiSpan> = emptyList(),
    // Mode post-processing metadata
    val secondaryTithiLabel: String? = null,
    val observanceNote: String? = null,
    val isVriddhiSecondDay: Boolean = false,
    val isAdjustedForBeTithi: Boolean = false,
    val hasHighlightedKshayParva: Boolean = false
) {
    val shortLabel: String get() = "$paksha $tithiName"
    val pakshaTithiNumber: Int get() = BeTithiAdapter.pakshaTithiNumber(tithiNumber)
}

/**
 * Pure, stateless post-processing adapter transforming astronomical Udaya Tithi records
 * into either Shwetambar [TithiCalculationMode.EK_TITHI] or [TithiCalculationMode.BE_TITHI]
 * without altering the underlying astronomical engine.
 */
object BeTithiAdapter {

    const val VRIDDHI_LABEL = "Vriddhi"
    private val PROTECTED_PARVA_NUMBERS = setOf(2, 5, 8, 11, 14, 15)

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
     * Shwetambar Parva tithis protected from Kshay/Vriddhi in Ek-Tithi mode
     * (Bij 2, Pancham 5, Atham 8, Agiyaras 11, Chaudas 14, Poonam 15, Amas 30).
     */
    fun isMajorParva(tithiIndex: Int): Boolean =
        pakshaTithiNumber(tithiIndex) in PROTECTED_PARVA_NUMBERS

    /**
     * Resolves whether a record should receive the UI Parva highlight (`★`) for [mode].
     *
     * Preserves the app's highlighted set (`Sud 5`, `8`, `14`) while suppressing duplicate
     * highlights on secondary Vriddhi days and honoring Kshay Parvas attached via *Kshaye Purva*
     * in Be-Tithi mode.
     */
    fun isHighlightedForMode(record: PanchangDayRecord, mode: TithiCalculationMode): Boolean {
        if (record.isVriddhiSecondDay) return false
        if (PanchangCalculator.isHighlightedTithi(record.jainTithi)) return true
        return mode == TithiCalculationMode.BE_TITHI && record.hasHighlightedKshayParva
    }

    /** Dispatches transformation according to [mode]. */
    fun transformForMode(
        udayaDaysList: List<PanchangDayRecord>,
        mode: TithiCalculationMode
    ): List<PanchangDayRecord> = when (mode) {
        TithiCalculationMode.EK_TITHI -> transformToEkTithi(udayaDaysList)
        TithiCalculationMode.BE_TITHI -> transformToBeTithi(udayaDaysList)
    }

    /**
     * Transforms astronomical Udaya Tithi records into **Shwetambar Ek-Tithi** (*Sāgarānandasūri* /
     * majority Tapā Gaccha):
     * - Parva tithis (`2, 5, 8, 11, 14, 15/30`) never undergo *kṣaya* (omission) or *vṛddhi* (doubling).
     * - If a Parva tithi spans two consecutive sunrises, the extra occurrence is absorbed onto the
     *   paired preceding non-Parva (`1, 4, 7, 10, 13, 13`) within the same Paksha.
     * - If a Parva tithi is astronomically *kṣaya*, it is promoted onto a sunrise day and any
     *   compression is absorbed onto an earlier non-Parva slot in the same Paksha.
     * - Non-Parva *kṣaya* tithis remain skipped in the sequence and are surfaced in [observanceNote].
     */
    fun transformToEkTithi(udayaDaysList: List<PanchangDayRecord>): List<PanchangDayRecord> {
        if (udayaDaysList.isEmpty()) return emptyList()

        val days = udayaDaysList
            .sortedBy { it.date }
            .map { record ->
                record.copy(
                    isParva = isMajorParva(record.tithiNumber),
                    originalUdayaTithi = record.originalUdayaTithi,
                    observanceNote = record.observanceNote ?: nonParvaKshayNote(record)
                )
            }
            .toMutableList()

        // Pass 1: Vriddhi handling (protect Parva tithis from doubling; mark non-Parva Vriddhi)
        var i = 1
        while (i < days.size) {
            val prev = days[i - 1]
            val curr = days[i]
            if (isConsecutive(prev, curr) && curr.tithiNumber == prev.tithiNumber) {
                if (isMajorParva(curr.tithiNumber)) {
                    val nonParvaIdx = findEarlierSamePakshaSlot(days, i - 1) { idx ->
                        !days[idx].isParva && !days[idx].isVriddhiSecondDay
                    }
                    if (nonParvaIdx != null) {
                        val anchorNonParva = days[nonParvaIdx]
                        val pairedPrevNumber = curr.tithiNumber - 1
                        val missingPaired =
                            curr.pakshaTithiNumber in setOf(2, 5, 8, 11, 14) &&
                                anchorNonParva.tithiNumber < pairedPrevNumber

                        // Shift intervening days (e.g. Sud 14 before repeated Sud 15) 1 day later
                        // into the duplicated Parva slot [i-1], freeing [nonParvaIdx + 1].
                        for (j in (i - 1) downTo (nonParvaIdx + 2)) {
                            val src = days[j - 1]
                            days[j] = days[j].withAssignedRecord(src)
                        }

                        if (missingPaired) {
                            val pairedName = displayTithiToken(pairedPrevNumber)
                            val pairedPaksha = pakshaForIndex(pairedPrevNumber)
                            days[nonParvaIdx + 1] = days[nonParvaIdx + 1].withAssignedTithi(
                                monthName = curr.monthName,
                                paksha = pairedPaksha,
                                tithiIndex = pairedPrevNumber,
                                tithiName = pairedName,
                                isParva = false,
                                isVriddhiSecondDay = false,
                                secondaryTithiLabel = null,
                                observanceNote = "Ek-Tithi: ${curr.shortLabel} kept single by restoring $pairedPaksha $pairedName",
                                tithiStart = anchorNonParva.tithiEnd,
                                tithiEnd = prev.tithiStart
                            )
                        } else {
                            days[nonParvaIdx + 1] = days[nonParvaIdx + 1].withAssignedTithi(
                                monthName = anchorNonParva.monthName,
                                paksha = anchorNonParva.paksha,
                                tithiIndex = anchorNonParva.tithiNumber,
                                tithiName = anchorNonParva.tithiName,
                                isParva = false,
                                isVriddhiSecondDay = true,
                                secondaryTithiLabel = "$VRIDDHI_LABEL (Day 2 of 2)",
                                observanceNote = "Ek-Tithi: Vriddhi shifted to ${anchorNonParva.shortLabel} so ${curr.shortLabel} is not doubled",
                                tithiStart = anchorNonParva.tithiStart,
                                tithiEnd = anchorNonParva.tithiEnd
                            )
                        }
                        days[i] = curr.copy(
                            isParva = true,
                            isVriddhiSecondDay = false,
                            observanceNote = "Ek-Tithi: primary ${curr.shortLabel} observance",
                            isAdjustedForBeTithi = true
                        )
                    } else {
                        // Fallback only if no earlier same-Paksha non-Parva exists in window
                        days[i] = curr.copy(
                            isParva = false,
                            isVriddhiSecondDay = true,
                            secondaryTithiLabel = "$VRIDDHI_LABEL (Day 2 of 2)",
                            observanceNote = "Vriddhi: primary observance on ${prev.date.format(SHORT_DATE_FMT)}",
                            isAdjustedForBeTithi = true
                        )
                    }
                } else {
                    days[i] = curr.copy(
                        isParva = false,
                        isVriddhiSecondDay = true,
                        secondaryTithiLabel = "$VRIDDHI_LABEL (Day 2 of 2)",
                        observanceNote = "Vriddhi: continued from ${prev.date.format(SHORT_DATE_FMT)}",
                        isAdjustedForBeTithi = true
                    )
                }
            }
            i++
        }

        // Pass 2: Kshay Parva protection (2, 5, 8, 11, 14, 15, 30)
        for (idx in days.indices) {
            if (idx + 1 >= days.size || !isConsecutive(days[idx], days[idx + 1])) continue
            val host = days[idx]
            val parvaKshay = host.kshayTithiRanges.lastOrNull { isMajorParva(it.tithiIndex) } ?: continue

            if (host.isParva) {
                val vriddhiAbsorbIdx = findEarlierSamePakshaSlot(days, idx) { slot ->
                    days[slot].isVriddhiSecondDay && !days[slot].isParva
                }
                val cleanPairIdx = if (vriddhiAbsorbIdx == null) {
                    findEarlierSamePakshaSlot(days, idx) { slot ->
                        slot + 1 <= idx &&
                            !days[slot].isParva &&
                            !days[slot + 1].isParva &&
                            days[slot].secondaryTithiLabel == null &&
                            days[slot + 1].secondaryTithiLabel == null &&
                            samePaksha(days[slot], days[slot + 1])
                    }
                } else {
                    null
                }
                val anyPairIdx = if (vriddhiAbsorbIdx == null && cleanPairIdx == null) {
                    findEarlierSamePakshaSlot(days, idx) { slot ->
                        slot + 1 <= idx &&
                            !days[slot].isParva &&
                            !days[slot + 1].isParva &&
                            samePaksha(days[slot], days[slot + 1])
                    }
                } else {
                    null
                }
                val fallbackNonParvaIdx = if (vriddhiAbsorbIdx == null && cleanPairIdx == null && anyPairIdx == null) {
                    findEarlierSamePakshaSlot(days, idx) { slot ->
                        !days[slot].isParva && days[slot].secondaryTithiLabel == null
                    } ?: findEarlierSamePakshaSlot(days, idx) { slot -> !days[slot].isParva }
                } else {
                    null
                }

                val pairIdx = cleanPairIdx ?: anyPairIdx
                when {
                    vriddhiAbsorbIdx != null -> {
                        shiftBlockEarlier(days, vriddhiAbsorbIdx, idx, parvaKshay.shortLabel)
                        days[idx] = days[idx].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Ek-Tithi: Kshay ${parvaKshay.shortLabel} preserved (${formatTime(parvaKshay.start)} – ${formatTime(parvaKshay.end)})",
                            tithiStart = parvaKshay.start,
                            tithiEnd = parvaKshay.end
                        )
                    }

                    pairIdx != null -> {
                        val base = days[pairIdx]
                        val absorbed = days[pairIdx + 1]
                        days[pairIdx] = base.copy(
                            secondaryTithiLabel = appendSecondary(base.secondaryTithiLabel, absorbed.shortLabel),
                            observanceNote = "Ek-Tithi: ${base.shortLabel} & ${absorbed.shortLabel} combined to preserve ${host.shortLabel} and ${parvaKshay.shortLabel}",
                            isAdjustedForBeTithi = true
                        )
                        shiftBlockEarlier(days, pairIdx + 1, idx, parvaKshay.shortLabel)
                        days[idx] = days[idx].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Ek-Tithi: Kshay ${parvaKshay.shortLabel} preserved (${formatTime(parvaKshay.start)} – ${formatTime(parvaKshay.end)})",
                            tithiStart = parvaKshay.start,
                            tithiEnd = parvaKshay.end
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
                                observanceNote = "Ek-Tithi: ${nextSrc.shortLabel} shifted earlier (${base.shortLabel} secondary) to preserve ${parvaKshay.shortLabel}",
                                tithiStart = nextSrc.tithiStart,
                                tithiEnd = nextSrc.tithiEnd
                            )
                        } else {
                            days[fallbackNonParvaIdx] = base.copy(
                                secondaryTithiLabel = appendSecondary(base.secondaryTithiLabel, nextSrc.shortLabel),
                                observanceNote = "Ek-Tithi: combined to preserve ${host.shortLabel} and ${parvaKshay.shortLabel}",
                                isAdjustedForBeTithi = true
                            )
                        }
                        shiftBlockEarlier(days, fallbackNonParvaIdx + 1, idx, parvaKshay.shortLabel)
                        days[idx] = days[idx].withAssignedTithi(
                            monthName = parvaKshay.monthName,
                            paksha = parvaKshay.paksha,
                            tithiIndex = parvaKshay.tithiIndex,
                            tithiName = parvaKshay.tithiName,
                            isParva = true,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Ek-Tithi: Kshay ${parvaKshay.shortLabel} preserved (${formatTime(parvaKshay.start)} – ${formatTime(parvaKshay.end)})",
                            tithiStart = parvaKshay.start,
                            tithiEnd = parvaKshay.end
                        )
                    }

                    else -> {
                        days[idx] = host.copy(
                            secondaryTithiLabel = appendSecondary(host.secondaryTithiLabel, "Kshay ${parvaKshay.shortLabel}"),
                            observanceNote = "Ek-Tithi: ${host.shortLabel} with Kshay ${parvaKshay.shortLabel} (${formatTime(parvaKshay.start)} – ${formatTime(parvaKshay.end)})",
                            isAdjustedForBeTithi = true,
                            hasHighlightedKshayParva = host.hasHighlightedKshayParva || isHighlightedParvaIndex(parvaKshay.tithiIndex)
                        )
                    }
                }
            } else {
                // Non-Parva host day + Kshay Parva (e.g., Sud 7 + Kshay Sud 8, or Sud 13 + Kshay Sud 14)
                val displaced = host
                var absorbedIntoPrev = false
                if (!displaced.isVriddhiSecondDay && idx > 0 && isConsecutive(days[idx - 1], displaced) &&
                    samePaksha(days[idx - 1], displaced) && !days[idx - 1].isParva
                ) {
                    val prev = days[idx - 1]
                    if (prev.isVriddhiSecondDay) {
                        days[idx - 1] = prev.withAssignedTithi(
                            monthName = displaced.monthName,
                            paksha = displaced.paksha,
                            tithiIndex = displaced.tithiNumber,
                            tithiName = displaced.tithiName,
                            isParva = false,
                            isVriddhiSecondDay = false,
                            secondaryTithiLabel = null,
                            observanceNote = "Ek-Tithi: shifted earlier to preserve Kshay ${parvaKshay.shortLabel}",
                            tithiStart = displaced.tithiStart,
                            tithiEnd = displaced.tithiEnd
                        )
                        absorbedIntoPrev = true
                    } else if (prev.secondaryTithiLabel == null) {
                        days[idx - 1] = prev.copy(
                            secondaryTithiLabel = displaced.shortLabel,
                            observanceNote = "Ek-Tithi: ${prev.shortLabel} & ${displaced.shortLabel} combined to preserve Kshay ${parvaKshay.shortLabel}",
                            isAdjustedForBeTithi = true
                        )
                        absorbedIntoPrev = true
                    }
                }

                val preservedHostSecondary = when {
                    absorbedIntoPrev -> host.secondaryTithiLabel
                    !displaced.isVriddhiSecondDay -> appendSecondary(host.secondaryTithiLabel, displaced.shortLabel)
                    else -> host.secondaryTithiLabel
                }
                days[idx] = host.withAssignedTithi(
                    monthName = parvaKshay.monthName,
                    paksha = parvaKshay.paksha,
                    tithiIndex = parvaKshay.tithiIndex,
                    tithiName = parvaKshay.tithiName,
                    isParva = true,
                    isVriddhiSecondDay = false,
                    secondaryTithiLabel = preservedHostSecondary,
                    observanceNote = "Ek-Tithi: Kshay ${parvaKshay.shortLabel} preserved (${formatTime(parvaKshay.start)} – ${formatTime(parvaKshay.end)})",
                    tithiStart = parvaKshay.start,
                    tithiEnd = parvaKshay.end
                )
            }
        }

        return days.toList()
    }

    /**
     * Transforms astronomical Udaya Tithi records into **Shwetambar Be-Tithi** (*Rāmachandrasūri*):
     * - Strictly anchored to local sunrise (*Sūryodaya*); single-sunrise Parvas never shift backward.
     * - Accepts *Vṛddhi* (a tithi spanning two sunrises): both days keep the tithi, with the **second
     *   (*uttara*)** day primary (`vṛddhau kāryā tathottarā`) and the first day marked secondary.
     * - Accepts *Kṣaya* Parvas: under *kṣaye pūrvā tithiḥ kāryā*, a Kṣaya Parva is observed on the
     *   **preceding (*pūrva*)** sunrise day (surfaced via [secondaryTithiLabel] and [observanceNote]).
     */
    fun transformToBeTithi(udayaDaysList: List<PanchangDayRecord>): List<PanchangDayRecord> {
        if (udayaDaysList.isEmpty()) return emptyList()

        val days = udayaDaysList
            .sortedBy { it.date }
            .map { record ->
                record.copy(
                    isParva = isMajorParva(record.tithiNumber),
                    originalUdayaTithi = record.originalUdayaTithi,
                    observanceNote = record.observanceNote ?: nonParvaKshayNote(record)
                )
            }
            .toMutableList()

        // Pass 1: Vriddhi (Vriddhau Uttara — 2nd sunrise day is primary; 1st sunrise day is secondary)
        for (i in 1 until days.size) {
            val prev = days[i - 1]
            val curr = days[i]
            if (isConsecutive(prev, curr) && curr.tithiNumber == prev.tithiNumber) {
                days[i - 1] = prev.copy(
                    isParva = false,
                    isVriddhiSecondDay = true,
                    secondaryTithiLabel = "$VRIDDHI_LABEL (Day 1 of 2)",
                    observanceNote = "Be-Tithi Vriddhi (Day 1 of 2): primary observance on ${curr.date.format(SHORT_DATE_FMT)} (Vriddhau Uttara)",
                    isAdjustedForBeTithi = true
                )
                days[i] = curr.copy(
                    isParva = isMajorParva(curr.tithiNumber),
                    isVriddhiSecondDay = false,
                    secondaryTithiLabel = "$VRIDDHI_LABEL (Day 2 of 2)",
                    observanceNote = "Be-Tithi Vriddhi (Day 2 of 2): primary observance (Vriddhau Uttara)",
                    isAdjustedForBeTithi = true
                )
            }
        }

        // Pass 2: Kshay Parvas (Kshaye Purva — attach observance to the preceding sunrise day)
        for (i in days.indices) {
            val host = days[i]
            val parvaKshays = host.kshayTithiRanges.filter { isMajorParva(it.tithiIndex) }
            if (parvaKshays.isEmpty()) continue

            var updatedSecondary = host.secondaryTithiLabel
            var hasHighlighted = host.hasHighlightedKshayParva
            val notes = mutableListOf<String>()
            host.observanceNote?.let { notes.add(it) }

            for (kshay in parvaKshays) {
                updatedSecondary = appendSecondary(updatedSecondary, "Kshay ${kshay.shortLabel}")
                if (isHighlightedParvaIndex(kshay.tithiIndex)) {
                    hasHighlighted = true
                }
                notes.add(
                    "Kshaye Purva: ${kshay.shortLabel} (${formatTime(kshay.start)} – ${formatTime(kshay.end)}) observed with ${host.shortLabel}"
                )
            }

            days[i] = host.copy(
                isParva = true,
                secondaryTithiLabel = updatedSecondary,
                observanceNote = notes.distinct().joinToString("\n"),
                isAdjustedForBeTithi = true,
                hasHighlightedKshayParva = hasHighlighted
            )
        }

        return days.toList()
    }

    private fun shiftBlockEarlier(
        days: MutableList<PanchangDayRecord>,
        startIdx: Int,
        endIdxExclusive: Int,
        kshayParvaShortLabel: String
    ) {
        for (j in startIdx until endIdxExclusive) {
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
                    "Ek-Tithi: shifted earlier to keep ${src.shortLabel} and $kshayParvaShortLabel separate"
                } else {
                    "Ek-Tithi: shifted earlier for Parva protection"
                },
                tithiStart = src.tithiStart,
                tithiEnd = src.tithiEnd
            )
        }
    }

    private fun PanchangDayRecord.withAssignedRecord(src: PanchangDayRecord): PanchangDayRecord =
        withAssignedTithi(
            monthName = src.monthName,
            paksha = src.paksha,
            tithiIndex = src.tithiNumber,
            tithiName = src.tithiName,
            isParva = src.isParva,
            isVriddhiSecondDay = src.isVriddhiSecondDay,
            secondaryTithiLabel = src.secondaryTithiLabel,
            observanceNote = src.observanceNote,
            tithiStart = src.tithiStart,
            tithiEnd = src.tithiEnd
        )

    private fun isHighlightedParvaIndex(tithiIndex: Int): Boolean {
        val normalized = ((tithiIndex - 1) % 30 + 30) % 30 + 1
        val pt = pakshaTithiNumber(normalized)
        return normalized == 5 || pt == 8 || pt == 14
    }

    private fun nonParvaKshayNote(record: PanchangDayRecord): String? {
        val nonParvaKshays = record.kshayTithiRanges.filterNot { isMajorParva(it.tithiIndex) }
        if (nonParvaKshays.isEmpty()) return null
        return nonParvaKshays.joinToString("\n") { span ->
            "Kshay Tithi: ${span.fullLabel} (${formatTime(span.start)} – ${formatTime(span.end)})"
        }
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
        observanceNote: String?,
        tithiStart: ZonedDateTime = this.tithiStart,
        tithiEnd: ZonedDateTime = this.tithiEnd
    ): PanchangDayRecord = copy(
        jainTithi = "$monthName $paksha $tithiName",
        monthName = monthName,
        paksha = paksha,
        tithiNumber = tithiIndex,
        tithiName = tithiName,
        tithiStart = tithiStart,
        tithiEnd = tithiEnd,
        isParva = isParva,
        isVriddhiSecondDay = isVriddhiSecondDay,
        secondaryTithiLabel = secondaryTithiLabel,
        observanceNote = observanceNote,
        isAdjustedForBeTithi = true
    )
}
