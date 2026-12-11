@file:OptIn(ExperimentalRoborazziApi::class)

package com.example.jainpanchang.ui.graph

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.astronomy.GeoLocation
import com.example.jainpanchang.astronomy.ObservationMode
import com.example.jainpanchang.astronomy.TithiAstronomy
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.screenshotFile
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.theme.SaffronGold
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [35],
    qualifiers = RobolectricDeviceQualifiers.Pixel8,
)
class MonthGraphScreenshotTest {

    @Test
    fun captureMonthTithiGraph() {
        RuntimeEnvironment.setQualifiers("w980dp-h580dp-xhdpi")
        val location = LocationStore.DEFAULT_LOCATION
        val zoneId = ZoneId.of(location.timezone)
        val currentMonth = YearMonth.now(zoneId)
        val graphData = TithiAstronomy.computeMonthGraphData(
            yearMonth = currentMonth,
            location = GeoLocation(
                latitudeDeg = location.latitude,
                longitudeDeg = location.longitude,
                elevationMeters = 0.0,
                timezoneId = location.timezone
            ),
            mode = ObservationMode.GEOCENTRIC
        )
        val monthTitle = currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))

        captureRoboImage(screenshotFile("month_graph.png")) {
            JainPanchangTheme(darkTheme = false) {
                Box(modifier = Modifier.wrapContentSize(unbounded = true)) {
                    MonthGraphScreenshotCard(
                        title = "Jain Tithi Graph • $monthTitle",
                        subtitle = "${location.cityName} (${location.timezone}) • Geocentric",
                        graphData = graphData
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthGraphScreenshotCard(
    title: String,
    subtitle: String,
    graphData: com.example.jainpanchang.astronomy.MonthGraphData
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.requiredSize(width = 960.dp, height = 560.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SaffronGold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                MonthGraphLegend()
                Spacer(modifier = Modifier.height(8.dp))
                MonthTithiGraph(
                    graphData = graphData,
                    fitWholeMonth = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}
