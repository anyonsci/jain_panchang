package com.example.jainpanchang.ui.main

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Scuba (visual regression) tests for [MainScreen].
 * Captures screenshots of each major page and dialog state.
 */
@RunWith(AndroidJUnit4::class)
class MainScreenScubaTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun captureScreenshot(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Use uiAutomation to take a full-screen screenshot, ensuring dialogs, popups,
        // and bottom sheets are correctly captured.
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        val context = instrumentation.targetContext
        
        val dir = File(context.getExternalFilesDir(null), "screenshots")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("Scuba screenshot saved to: ${file.absolutePath}")
    }

    @Test
    fun testScreenshotMainCalendar() {
        composeTestRule.setContent {
            MainScreen(onItemClick = {})
        }
        composeTestRule.waitForIdle()
        captureScreenshot("main_calendar_screen")
    }

    @Test
    fun testScreenshotMonthYearPicker() {
        composeTestRule.setContent {
            MainScreen(onItemClick = {})
        }
        composeTestRule.waitForIdle()
        
        // Open Month/Year picker dialog
        composeTestRule.onNodeWithContentDescription("Select Month/Year").performClick()
        composeTestRule.waitForIdle()
        
        captureScreenshot("month_year_picker_dialog")
    }

    @Test
    fun testScreenshotLocationSettings() {
        composeTestRule.setContent {
            MainScreen(onItemClick = {})
        }
        composeTestRule.waitForIdle()
        
        // Open Settings dialog
        composeTestRule.onNodeWithContentDescription("Settings").performClick()
        composeTestRule.waitForIdle()
        
        captureScreenshot("location_settings_dialog")
    }

    @Test
    fun testScreenshotDailyDetails() {
        composeTestRule.setContent {
            MainScreen(onItemClick = {})
        }
        composeTestRule.waitForIdle()
        
        // Click on cell 15 in the calendar grid to open daily details bottom sheet
        composeTestRule.onNodeWithText("15").performClick()
        composeTestRule.waitForIdle()
        
        captureScreenshot("daily_details_sheet")
    }
}
