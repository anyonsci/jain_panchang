package com.example.jainpanchang.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.jainpanchang.data.UserLocation

class PanchangWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = PanchangWidget()

    companion object {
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
