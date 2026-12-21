package com.example.jainpanchang.ui.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.data.TithiCalculationMode
import com.example.jainpanchang.data.dataStore
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.ui.PanchangViewModel
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { app.dataStore.edit { it.clear() } }
    }

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking {
            withTimeoutOrNull(3_000) {
                app.dataStore.edit { it.clear() }
            }
        }
        Dispatchers.resetMain()
    }

    @Test
    @Config(qualifiers = "w360dp-h600dp-xhdpi")
    fun compactScreen_startsWithLocationCollapsed_andExpandsOnTap() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app)

        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                Box(modifier = Modifier.size(width = 360.dp, height = 600.dp)) {
                    SettingsScreen(onBack = {}, viewModel = viewModel)
                }
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onAllNodesWithText("CALENDAR CALCULATION").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Change").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Cities").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithText("Change").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Hide").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cities").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xhdpi")
    fun tallScreen_startsExpanded_togglesBeTithiAndShowsContextualSave() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app)
        var backCalled = false

        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                Box(modifier = Modifier.size(width = 412.dp, height = 915.dp)) {
                    SettingsScreen(onBack = { backCalled = true }, viewModel = viewModel)
                }
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onAllNodesWithText("Hide").fetchSemanticsNodes().isNotEmpty()
        }

        // Toggle Be-Tithi immediately
        composeTestRule.onNodeWithText("Be-Tithi").performClick()
        assertEquals(TithiCalculationMode.BE_TITHI, viewModel.tithiCalculationMode.value)
        runBlocking {
            withTimeoutOrNull(5_000) {
                LocationStore(app).tithiCalculationModeFlow.first { it == TithiCalculationMode.BE_TITHI }
            }
        }

        // Contextual Save bar appears only after selecting a different city
        assertTrue(composeTestRule.onAllNodesWithText("Save Delhi").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("Delhi").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Save Delhi").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Delhi").performClick()
        assertTrue(backCalled)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.currentLocation.value?.cityName == "Delhi"
        }
    }
}
