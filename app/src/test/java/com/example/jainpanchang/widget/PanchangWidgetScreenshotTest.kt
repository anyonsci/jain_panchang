@file:OptIn(ExperimentalGlanceRemoteViewsApi::class, ExperimentalRoborazziApi::class)

package com.example.jainpanchang.widget

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.data.PanchangCalculator
import com.example.jainpanchang.screenshotFile
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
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
class PanchangWidgetScreenshotTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun captureWidget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val location = LocationStore.DEFAULT_LOCATION
        val today = LocalDate.now(ZoneId.of(location.timezone))
        val result = PanchangCalculator.calculate(
            date = today,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
        )
        val snapshot = WidgetSnapshot(
            result = result,
            cityName = location.cityName,
            isHighlighted = PanchangCalculator.isHighlightedTithi(result.jainTithi),
        )

        val composition = runBlocking {
            GlanceRemoteViews().compose(
                context = context,
                size = DpSize(220.dp, 180.dp),
            ) {
                PanchangWidgetContent(snapshot)
            }
        }

        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .testTag("widget_preview")
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF312E81),
                                Color(0xFF7C2D12),
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val child = composition.remoteViews.apply(ctx, this)
                            addView(
                                child,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    modifier = Modifier
                        .size(220.dp, 180.dp)
                        .shadow(12.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_preview").captureRoboImage(screenshotFile("widget.png"))
    }
}
