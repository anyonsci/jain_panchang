package com.example.jainpanchang.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.example.jainpanchang.data.PanchangCacheStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Handles widget refresh broadcasts without overriding [PanchangWidgetReceiver.onReceive],
 * so Glance can process [AppWidgetManager.ACTION_APPWIDGET_UPDATE] on its own.
 */
class PanchangWidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Received action: $action")

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        
        // Skip if we are entering power save or idle mode
        if (action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED && powerManager.isPowerSaveMode) return
        if (action == PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED && powerManager.isDeviceIdleMode) return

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

                // Give the system a moment to stabilize after low power mode or screen unlock
                if (action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED || 
                    action == PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED) {
                    delay(1000)
                }

                // Ensure current day's data is calculated and cached if missing (ensuring current day).
                // This piggybacks on existing month data and avoids a full month generation.
                PanchangCacheStore.getTodayWithLocation(appContext, location)

                PanchangWidget().updateAll(appContext)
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
