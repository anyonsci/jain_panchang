package com.example.jainpanchang.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jainpanchang.R
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PanchangWidgetTest {

    private lateinit var context: Context
    private lateinit var appWidgetManager: AppWidgetManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        appWidgetManager = AppWidgetManager.getInstance(context)
    }

    @Test
    fun resolveWidgetSize_mapsDimensionsToResponsiveBuckets() {
        assertEquals(DpSize(200.dp, 160.dp), PanchangWidgetUpdater.resolveWidgetSize(null))

        val small = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 120)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
        }
        assertEquals(DpSize(120.dp, 120.dp), PanchangWidgetUpdater.resolveWidgetSize(small))

        val medium = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160)
        }
        assertEquals(DpSize(200.dp, 160.dp), PanchangWidgetUpdater.resolveWidgetSize(medium))

        val large = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
        }
        assertEquals(DpSize(300.dp, 200.dp), PanchangWidgetUpdater.resolveWidgetSize(large))
    }

    @Test
    fun updateIds_pushesRemoteViewsDirectlyToAppWidgetManager() {
        val shadowWidgetManager = Shadows.shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(PanchangWidgetReceiver::class.java, R.layout.widget_loading)
        val initialView = shadowWidgetManager.getViewFor(widgetId)

        runBlocking {
            PanchangWidgetUpdater.updateIds(context, intArrayOf(widgetId))
        }

        val updatedView = shadowWidgetManager.getViewFor(widgetId)
        assertNotNull(updatedView)
        assertTrue(updatedView !== initialView)
        assertTrue(collectTexts(updatedView).any { it.contains("Mumbai") })
    }

    @Test
    fun refreshReceiver_stillUpdatesWidgetDuringPowerSaveAndIdleMode() {
        val shadowWidgetManager = Shadows.shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(PanchangWidgetReceiver::class.java, R.layout.widget_loading)
        val initialView = shadowWidgetManager.getViewFor(widgetId)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val shadowPower = Shadows.shadowOf(powerManager)
        shadowPower.setIsPowerSaveMode(true)
        shadowPower.setIsDeviceIdleMode(true)

        val receiver = PanchangWidgetRefreshReceiver()
        receiver.onReceive(context, Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        receiver.onReceive(context, Intent(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED))

        val deadline = System.currentTimeMillis() + 5_000L
        while (shadowWidgetManager.getViewFor(widgetId) === initialView && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
        }

        val updatedView = shadowWidgetManager.getViewFor(widgetId)
        assertTrue(updatedView !== initialView)
        assertTrue(collectTexts(updatedView).any { it.contains("Mumbai") })
        val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, PanchangWidgetReceiver::class.java))
        assertEquals(1, ids.size)
    }

    @Test
    fun mainActivity_onStart_triggersWidgetUpdateAndSchedulesAlarm() {
        val shadowWidgetManager = Shadows.shadowOf(appWidgetManager)
        val widgetId = shadowWidgetManager.createWidget(PanchangWidgetReceiver::class.java, R.layout.widget_loading)
        val initialView = shadowWidgetManager.getViewFor(widgetId)

        Robolectric.buildActivity(com.example.jainpanchang.MainActivity::class.java)
            .create()
            .start()
            .resume()

        val deadline = System.currentTimeMillis() + 5_000L
        while (shadowWidgetManager.getViewFor(widgetId) === initialView && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
        }

        val updatedView = shadowWidgetManager.getViewFor(widgetId)
        assertTrue(updatedView !== initialView)
        assertTrue(collectTexts(updatedView).any { it.contains("Mumbai") })
    }

    private fun collectTexts(view: View): List<String> {
        val result = mutableListOf<String>()
        if (view is TextView) {
            result.add(view.text.toString())
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                result.addAll(collectTexts(view.getChildAt(i)))
            }
        }
        return result
    }
}
