@file:OptIn(ExperimentalRoborazziApi::class)

package com.example.jainpanchang.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.data.PanchangCalculator
import com.example.jainpanchang.screenshotFile
import com.example.jainpanchang.theme.JainPanchangTheme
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

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [35],
    qualifiers = RobolectricDeviceQualifiers.Pixel8,
)
class MainScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun captureMainCalendar() {
        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                MainScreen(onItemClick = {})
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("15").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(screenshotFile("calendar.png"))
    }

    @Test
    fun captureDailyDetails() {
        val location = LocationStore.DEFAULT_LOCATION
        val today = LocalDate.now(ZoneId.of(location.timezone))
        val details = PanchangCalculator.calculateDayDetails(
            date = today,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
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
