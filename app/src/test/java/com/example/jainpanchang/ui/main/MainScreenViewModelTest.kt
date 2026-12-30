package com.example.jainpanchang.ui.main

import com.example.jainpanchang.data.PanchangCalculator
import com.example.jainpanchang.data.ChoghadiyaType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class MainScreenViewModelTest {

  @Test
  fun testHighlightedTithis() {
    // Sud 5 should be highlighted (including Adhik months)
    assertTrue(PanchangCalculator.isHighlightedTithi("Jeth Sud 5"))
    assertTrue(PanchangCalculator.isHighlightedTithi("Vaishakh Sud 5"))
    assertTrue(PanchangCalculator.isHighlightedTithi("Adhik Jeth Sud 5"))

    // Vad/Sud 8 should be highlighted
    assertTrue(PanchangCalculator.isHighlightedTithi("Kartak Vad 8"))
    assertTrue(PanchangCalculator.isHighlightedTithi("Kartak Sud 8"))

    // Vad/Sud 14 should be highlighted
    assertTrue(PanchangCalculator.isHighlightedTithi("Maha Sud 14"))
    assertTrue(PanchangCalculator.isHighlightedTithi("Maha Vad 14"))

    // Non-auspicious tithis should not be highlighted
    assertFalse(PanchangCalculator.isHighlightedTithi("Jeth Sud 1"))
    assertFalse(PanchangCalculator.isHighlightedTithi("Ashadh Vad 11"))
    assertFalse(PanchangCalculator.isHighlightedTithi("Posh Sud 2"))
    assertFalse(PanchangCalculator.isHighlightedTithi("Jeth Sud 15"))
    assertFalse(PanchangCalculator.isHighlightedTithi("Jeth Vad 30"))
  }

  @Test
  fun testNavkarshiCalculation() {
    // Navkarshi should be exactly 48 minutes after Sunrise.
    // Let's calculate day details for a specific date and coordinate.
    val date = LocalDate.of(2026, 5, 21)
    val details = PanchangCalculator.calculateDayDetails(
      date = date,
      latitude = 19.0760,
      longitude = 72.8777,
      timezone = "Asia/Kolkata"
    )
    
    // We want to ensure it calculates valid, non-empty times
    assertTrue(details.sunrise.isNotEmpty())
    assertTrue(details.sunset.isNotEmpty())
    assertTrue(details.navkarshi.isNotEmpty())
    assertTrue(details.porshi.isNotEmpty())
    assertTrue(details.sadhPorshi.isNotEmpty())
  }

  @Test
  fun testChoghadiyaSequences() {
    val date = LocalDate.of(2026, 5, 24) // Sunday
    val details = PanchangCalculator.calculateDayDetails(
      date = date,
      latitude = 19.0760,
      longitude = 72.8777,
      timezone = "Asia/Kolkata"
    )

    // Sunday Day sequence starts with Udveg, then Char, Labh, Amrit, Kaal, Shubh, Rog, Udveg
    assertEquals("Udveg", details.dayChoghadiyas[0].name)
    assertEquals("Char", details.dayChoghadiyas[1].name)
    assertEquals("Labh", details.dayChoghadiyas[2].name)
    assertEquals("Amrit", details.dayChoghadiyas[3].name)

    // Sunday Night sequence: Shubh, Amrit, Char, Rog, Kaal, Labh, Udveg, Shubh
    assertEquals(
      listOf("Shubh", "Amrit", "Char", "Rog", "Kaal", "Labh", "Udveg", "Shubh"),
      details.nightChoghadiyas.map { it.name }
    )
  }
}

