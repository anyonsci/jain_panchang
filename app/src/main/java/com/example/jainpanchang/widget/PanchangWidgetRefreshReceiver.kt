package com.example.jainpanchang.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.jainpanchang.data.PanchangCacheStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles widget refresh broadcasts without overriding [PanchangWidgetReceiver.onReceive],
 * so Glance can process [AppWidgetManager.ACTION_APPWIDGET_UPDATE] on its own.
 */
class PanchangWidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Received action: $action")

        // Always re-schedule to ensure the next alarm is set correctly
        PanchangWidgetScheduler.scheduleDailyUpdate(context)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val location = if (action == PanchangWidgetReceiver.ACTION_LOCATION_UPDATED) {
                    PanchangWidgetReceiver.locationFromIntent(intent)
                } else {
                    null
                }

                // Ensure current day's data is calculated and cached if missing.
                PanchangCacheStore.getTodayWithLocation(appContext, location)

                // Push RemoteViews directly via AppWidgetManager so power-save/Doze
                // cannot defer a WorkManager Glance SessionWorker and leave widget_loading stuck.
                PanchangWidgetUpdater.updateAll(appContext, locationOverride = location)
                Log.d(TAG, "Widgets updated successfully via $action")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh widgets", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PanchangWidgetRefresh"
    }
}
