package com.example.jainpanchang.ui.graph

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.MonthGraph
import com.example.jainpanchang.astronomy.ObservationMode
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.ui.PanchangViewModel
import com.example.jainpanchang.ui.main.MainScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MonthGraphUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun mainScreen_showsGraphButton_andNavigatesToMonthGraph() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app).apply {
            setFixedDateForTesting(LocalDate.of(2026, 6, 15))
        }
        var navigatedKey: NavKey? = null

        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                MainScreen(
                    onItemClick = { navigatedKey = it },
                    viewModel = viewModel
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("Show graph").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Show graph").assertIsDisplayed().performClick()
        assertEquals(MonthGraph, navigatedKey)
    }

    @Test
    fun viewModel_observationModeAndMonthGraphDataUpdateCorrectly() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app).apply {
            setFixedDateForTesting(LocalDate.of(2026, 6, 15))
        }

        assertEquals(ObservationMode.GEOCENTRIC, viewModel.observationMode.value)

        val geoData = viewModel.monthGraphData.filterNotNull().first { it.mode == ObservationMode.GEOCENTRIC }
        assertEquals(YearMonth.of(2026, 6), geoData.yearMonth)
        assertTrue(geoData.samples.isNotEmpty())
        assertEquals(30, geoData.sunriseInstants.size)
        assertEquals(30, geoData.sunriseTithis.size)
        assertTrue(geoData.transitions.isNotEmpty())

        viewModel.setObservationMode(ObservationMode.TOPOCENTRIC)
        assertEquals(ObservationMode.TOPOCENTRIC, viewModel.observationMode.value)

        val topoData = viewModel.monthGraphData.filterNotNull().first { it.mode == ObservationMode.TOPOCENTRIC }
        assertEquals(YearMonth.of(2026, 6), topoData.yearMonth)
        assertNotNull(topoData.transitions.firstOrNull())
    }

    @Test
    fun monthGraphScreen_rendersControlsGraphAndModeToggle() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val fixedDate = LocalDate.of(2026, 6, 15)
        val viewModel = PanchangViewModel(app).apply {
            setFixedDateForTesting(fixedDate)
        }
        val expectedMonth = fixedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))

        composeTestRule.setContent {
            JainPanchangTheme(darkTheme = false) {
                MonthGraphScreen(
                    onBack = {},
                    viewModel = viewModel
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("Tithi Graph").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("Mumbai").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText(expectedMonth).fetchSemanticsNodes().isNotEmpty() &&
                viewModel.monthGraphData.value != null
        }

        composeTestRule.onNodeWithText("Tithi Graph").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mumbai").assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedMonth).assertIsDisplayed()
        composeTestRule.onNodeWithText("Geocentric").assertIsDisplayed()
        composeTestRule.onNodeWithText("Topocentric").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sud (Warm)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vad (Cool)").assertIsDisplayed()

        // Toggle observation mode to Topocentric
        composeTestRule.onNodeWithText("Topocentric").performClick()
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            viewModel.observationMode.value == ObservationMode.TOPOCENTRIC &&
                viewModel.monthGraphData.value?.mode == ObservationMode.TOPOCENTRIC
        }
        assertEquals(ObservationMode.TOPOCENTRIC, viewModel.observationMode.value)

        // Verify Udaya Tithis tab is selectable
        val udayaTabNodes = composeTestRule.onAllNodesWithText("Udaya Tithis (30)")
        assertTrue(udayaTabNodes.fetchSemanticsNodes().isNotEmpty())
        udayaTabNodes[0].performClick()
        composeTestRule.waitForIdle()
    }
}
