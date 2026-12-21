package com.example.jainpanchang.ui.graph

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.edit
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.MonthGraph
import com.example.jainpanchang.data.dataStore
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
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { app.dataStore.edit { it.clear() } }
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
    fun viewModel_monthGraphDataUpdatesCorrectly() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PanchangViewModel(app).apply {
            setFixedDateForTesting(LocalDate.of(2026, 6, 15))
        }

        val geoData = viewModel.monthGraphData.filterNotNull().first()
        assertEquals(YearMonth.of(2026, 6), geoData.yearMonth)
        assertTrue(geoData.samples.isNotEmpty())
        assertEquals(30, geoData.sunriseInstants.size)
        assertEquals(30, geoData.sunriseTithis.size)
        assertTrue(geoData.transitions.isNotEmpty())
    }

    @Test
    fun monthGraphScreen_rendersControlsAndGraphWithoutModeToggle() {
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
                composeTestRule.onAllNodesWithText("Udaya Tithis (30)").fetchSemanticsNodes().isNotEmpty() &&
                viewModel.monthGraphData.value != null
        }

        composeTestRule.onNodeWithText("Tithi Graph").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mumbai").assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedMonth).assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Geocentric").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Topocentric").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("Sud (Warm)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vad (Cool)").assertIsDisplayed()

        // Verify Udaya Tithis tab is selectable
        val udayaTabNodes = composeTestRule.onAllNodesWithText("Udaya Tithis (30)")
        assertTrue(udayaTabNodes.fetchSemanticsNodes().isNotEmpty())
        udayaTabNodes[0].performClick()
        composeTestRule.waitForIdle()
    }
}
