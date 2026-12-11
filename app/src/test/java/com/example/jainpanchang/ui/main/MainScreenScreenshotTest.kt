@file:OptIn(ExperimentalRoborazziApi::class)

package com.example.jainpanchang.ui.main

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.data.PanchangCalculator
import com.example.jainpanchang.screenshotFile
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.ui.PanchangViewModel
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [35],
    qualifiers = RobolectricDeviceQualifiers.Pixel8,
)
class MainScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val fixedDate = LocalDate.of(2024, 6, 9)

    @Test
    fun captureMainCalendar() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app).apply {
            setFixedDateForTesting(fixedDate)
        }
        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                MainScreen(onItemClick = {}, viewModel = viewModel)
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("June 2024").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("15").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(screenshotFile("calendar.png"))
    }

    @Test
    fun captureDailyDetails() {
        val location = LocationStore.DEFAULT_LOCATION
        val fixedNow = ZonedDateTime.of(2024, 6, 9, 14, 30, 0, 0, ZoneId.of(location.timezone))
        val details = PanchangCalculator.calculateDayDetails(
            date = fixedDate,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
            nowOverride = fixedNow,
        )

        captureRoboImage(screenshotFile("details.png")) {
            JainPanchangTheme(darkTheme = false) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    DailyDetailsContent(dayDetails = details)
                }
            }
        }
    }
}
