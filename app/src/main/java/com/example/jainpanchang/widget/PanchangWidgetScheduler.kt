package com.example.jainpanchang.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

object PanchangWidgetScheduler {

    const val ACTION_DAILY_UPDATE = "com.example.jainpanchang.widget.PanchangWidgetScheduler.ACTION_DAILY_UPDATE"
    private const val REQUEST_CODE = 1001
    private const val TAG = "PanchangScheduler"

    fun scheduleDailyUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e(TAG, "AlarmManager not available")
            return
        }

        val intent = Intent(context, PanchangWidgetRefreshReceiver::class.java).apply {
            action = ACTION_DAILY_UPDATE
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Calculate time for next midnight (00:00:05)
        val calendar = Calendar.getInstance().apply {
            // Move to tomorrow
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }

        var triggerAtMillis = calendar.timeInMillis
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now) {
            Log.w(TAG, "Calculated alarm time is in the past ($triggerAtMillis <= $now). Adding another day.")
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            triggerAtMillis = calendar.timeInMillis
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // setAndAllowWhileIdle ensures it runs even when the device is in Doze/idle mode.
                // We use setAndAllowWhileIdle instead of setExactAndAllowWhileIdle to avoid needing the SCHEDULE_EXACT_ALARM permission
                // while still maintaining daily wakeup delivery.
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Log.d(TAG, "Daily update scheduled for: ${calendar.time}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule daily update alarm", e)
        }
    }
}
