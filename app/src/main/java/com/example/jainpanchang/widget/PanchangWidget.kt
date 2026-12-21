package com.example.jainpanchang.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.jainpanchang.MainActivity
import com.example.jainpanchang.data.BeTithiAdapter
import com.example.jainpanchang.data.LocationStore
import com.example.jainpanchang.data.PanchangCalculator
import com.example.jainpanchang.data.PanchangResult
import com.example.jainpanchang.data.TithiCalculationMode
import com.example.jainpanchang.data.UserLocation
import com.example.jainpanchang.data.WidgetLocationCache
import com.example.jainpanchang.theme.DarkBackground
import com.example.jainpanchang.theme.SoftCream
import com.example.jainpanchang.theme.SoftGray
import com.example.jainpanchang.theme.WarmAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val WidgetDividerColor = Color(0x3394A3B8)

internal data class WidgetSnapshot(
    val result: PanchangResult,
    val cityName: String,
    val isHighlighted: Boolean,
    val failed: Boolean = false,
    val tithiMode: TithiCalculationMode = TithiCalculationMode.UDAYA,
    val secondaryTithiLabel: String? = null,
    val isVriddhiSecondDay: Boolean = false,
)

class PanchangWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 120.dp),
            DpSize(200.dp, 160.dp),
            DpSize(300.dp, 200.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = PanchangWidgetUpdater.loadSnapshotWithTimeout(context)

        provideContent {
            PanchangWidgetContent(snapshot)
        }
    }

    companion object {
        private const val TAG = "PanchangWidget"
    }
}

object PanchangWidgetUpdater {
    private const val TAG = "PanchangWidgetUpdater"
    private const val LOAD_TIMEOUT_MS = 5000L
    private val updateMutex = Mutex()

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private val glanceRemoteViews = GlanceRemoteViews()

    internal suspend fun loadSnapshotWithTimeout(
        context: Context,
        locationOverride: UserLocation? = null,
        modeOverride: TithiCalculationMode? = null,
    ): WidgetSnapshot {
        return try {
            withTimeout(LOAD_TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    loadSnapshot(context, locationOverride, modeOverride)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load widget snapshot", e)
            widgetErrorSnapshot()
        }
    }

    private suspend fun loadSnapshot(
        context: Context,
        locationOverride: UserLocation? = null,
        modeOverride: TithiCalculationMode? = null,
    ): WidgetSnapshot {
        val location = locationOverride ?: WidgetLocationCache.resolve(context)
        val mode = modeOverride ?: WidgetLocationCache.resolveTithiCalculationMode(context)
        val today = LocalDate.now(PanchangCalculator.zoneId(location.timezone))
        val baseResult = PanchangCalculator.calculate(
            date = today,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
        )

        if (mode == TithiCalculationMode.UDAYA) {
            return WidgetSnapshot(
                result = baseResult,
                cityName = location.cityName,
                isHighlighted = PanchangCalculator.isHighlightedTithi(baseResult.jainTithi),
                tithiMode = mode,
            )
        }

        val adjusted = PanchangCalculator.calculateForMode(
            date = today,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = location.timezone,
            mode = mode,
        )
        return WidgetSnapshot(
            result = baseResult.copy(jainTithi = adjusted.jainTithi, vsYear = adjusted.vsYear),
            cityName = location.cityName,
            isHighlighted = BeTithiAdapter.isHighlightedForMode(adjusted, mode),
            tithiMode = mode,
            secondaryTithiLabel = adjusted.secondaryTithiLabel,
            isVriddhiSecondDay = adjusted.isVriddhiSecondDay,
        )
    }

    suspend fun updateAll(
        context: Context,
        locationOverride: UserLocation? = null,
        modeOverride: TithiCalculationMode? = null,
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(appContext, PanchangWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        updateIds(appContext, ids, locationOverride, modeOverride)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    suspend fun updateIds(
        context: Context,
        appWidgetIds: IntArray,
        locationOverride: UserLocation? = null,
        modeOverride: TithiCalculationMode? = null,
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return

        updateMutex.withLock {
            val snapshot = loadSnapshotWithTimeout(appContext, locationOverride, modeOverride)
            for (appWidgetId in appWidgetIds) {
                runCatching {
                    val size = resolveWidgetSize(manager.getAppWidgetOptions(appWidgetId))
                    val composition = glanceRemoteViews.compose(
                        context = appContext,
                        size = size,
                    ) {
                        PanchangWidgetContent(snapshot)
                    }
                    manager.updateAppWidget(appWidgetId, composition.remoteViews)
                }.onFailure { error ->
                    Log.e(TAG, "Direct update failed for appWidgetId=$appWidgetId", error)
                }
            }
        }
    }

    internal fun resolveWidgetSize(options: Bundle?): DpSize {
        val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        return when {
            minWidth <= 0 || minHeight <= 0 -> DpSize(200.dp, 160.dp)
            minWidth < 150 -> DpSize(120.dp, 120.dp)
            minWidth < 250 -> DpSize(200.dp, 160.dp)
            else -> DpSize(300.dp, 200.dp)
        }
    }
}

private fun widgetErrorSnapshot(
    cityName: String = LocationStore.DEFAULT_LOCATION.cityName,
    today: LocalDate = LocalDate.now(),
) = WidgetSnapshot(
    result = PanchangResult(
        dateString = today.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
        jainTithi = "Tithi Unavailable",
        vsYear = 2082,
        sunrise = "--:--",
        sunset = "--:--",
    ),
    cityName = cityName,
    isHighlighted = false,
    failed = true,
)

@Composable
internal fun PanchangWidgetContent(snapshot: WidgetSnapshot) {
    val size = LocalSize.current
    val result = snapshot.result
    val tithiDisplay = run {
        val parts = result.jainTithi.split(" ")
        if (parts.size >= 3) {
            Triple(parts[0], parts[1], parts.subList(2, parts.size).joinToString(" "))
        } else {
            Triple("", "", result.jainTithi)
        }
    }

    // Adaptive font sizes based on widget width
    val dateFontSize = if (size.width < 150.dp) 12.sp else 14.sp
    val tithiFontSize = if (size.width < 150.dp) 28.sp else 36.sp
    val labelFontSize = if (size.width < 150.dp) 10.sp else 12.sp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(DarkBackground))
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.Top,
    ) {
            Box(
                modifier = GlanceModifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                ) {
                    Text(
                        text = result.dateString,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(SoftCream),
                            fontSize = dateFontSize,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    val cityLabel = if (snapshot.tithiMode == TithiCalculationMode.BE_TITHI) {
                        "${snapshot.cityName} • Be-Tithi"
                    } else {
                        snapshot.cityName
                    }
                    Text(
                        text = cityLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(SoftGray),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }

                Box(
                    modifier = GlanceModifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Image(
                        provider = ImageProvider(com.example.jainpanchang.R.drawable.ic_refresh),
                        contentDescription = "Refresh",
                        modifier = GlanceModifier
                            .clickable(actionRunCallback<RefreshActionCallback>())
                            .padding(4.dp)
                            .width(20.dp)
                            .height(20.dp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.defaultWeight())
            
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (tithiDisplay.second.isNotEmpty()) {
                        Text(
                            text = tithiDisplay.second,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(SoftGray),
                                fontSize = labelFontSize,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                            ),
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Text(
                    text = tithiDisplay.third,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(if (snapshot.isHighlighted) WarmAmber else SoftCream),
                        fontSize = tithiFontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )

                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            if (!snapshot.failed && !snapshot.secondaryTithiLabel.isNullOrBlank()) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.secondaryTithiLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(SoftGray),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }

            if (snapshot.failed) {
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "Open app to refresh",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(SoftGray),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text(
                        text = "Sunrise",
                        style = TextStyle(
                            color = ColorProvider(SoftGray),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = result.sunrise,
                        style = TextStyle(
                            color = ColorProvider(SoftCream),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }

                Box(
                    modifier = GlanceModifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(ColorProvider(WidgetDividerColor)),
                ) {}

                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text(
                        text = "Sunset",
                        style = TextStyle(
                            color = ColorProvider(SoftGray),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = result.sunset,
                        style = TextStyle(
                            color = ColorProvider(SoftCream),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }
}

class RefreshActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.d("RefreshActionCallback", "Manual refresh triggered via widget button")
        withContext(Dispatchers.IO) {
            val location = WidgetLocationCache.resolve(context)
            PanchangWidgetUpdater.updateAll(context, locationOverride = location)
        }
    }
}
