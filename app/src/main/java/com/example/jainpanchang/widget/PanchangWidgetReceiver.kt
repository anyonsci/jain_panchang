package com.example.jainpanchang.widget

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.jainpanchang.data.UserLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PanchangWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = PanchangWidget()

    // Intentionally bypasses super.onUpdate so we do not invoke goAsync() twice or defer
    // updates to Glance's WorkManager SessionWorker during battery saver / Doze transitions.
    @SuppressLint("MissingSuperCall")
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        PanchangWidgetScheduler.scheduleDailyUpdate(context)
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val ids = appWidgetIds.copyOf()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PanchangWidgetUpdater.updateIds(appContext, ids)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update widgets in onUpdate", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    // Intentionally bypasses super.onAppWidgetOptionsChanged for the same single-goAsync direct push.
    @SuppressLint("MissingSuperCall")
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PanchangWidgetUpdater.updateIds(appContext, intArrayOf(appWidgetId))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update widget on options change", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PanchangWidgetReceiver"
        const val ACTION_LOCATION_UPDATED = "com.example.jainpanchang.ACTION_LOCATION_UPDATED"

        private const val EXTRA_CITY_NAME = "extra_city_name"
        private const val EXTRA_LATITUDE = "extra_latitude"
        private const val EXTRA_LONGITUDE = "extra_longitude"
        private const val EXTRA_TIMEZONE = "extra_timezone"

        fun locationUpdatedIntent(context: Context, location: UserLocation): Intent =
            Intent(context, PanchangWidgetRefreshReceiver::class.java).apply {
                action = ACTION_LOCATION_UPDATED
                putExtra(EXTRA_CITY_NAME, location.cityName)
                putExtra(EXTRA_LATITUDE, location.latitude)
                putExtra(EXTRA_LONGITUDE, location.longitude)
                putExtra(EXTRA_TIMEZONE, location.timezone)
            }

        fun locationFromIntent(intent: Intent): UserLocation? {
            if (!intent.hasExtra(EXTRA_LATITUDE) || !intent.hasExtra(EXTRA_LONGITUDE)) {
                return null
            }
            return UserLocation(
                cityName = intent.getStringExtra(EXTRA_CITY_NAME).orEmpty(),
                latitude = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0),
                longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0),
                timezone = intent.getStringExtra(EXTRA_TIMEZONE) ?: "Asia/Kolkata",
            )
        }
    }
}
