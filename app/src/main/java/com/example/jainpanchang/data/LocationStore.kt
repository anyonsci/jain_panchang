package com.example.jainpanchang.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

data class UserLocation(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String
)

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "location_settings",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() },
    ),
)

class LocationStore(private val context: Context) {
    companion object {
        val KEY_CITY_NAME = stringPreferencesKey("city_name")
        val KEY_LATITUDE = doublePreferencesKey("latitude")
        val KEY_LONGITUDE = doublePreferencesKey("longitude")
        val KEY_TIMEZONE = stringPreferencesKey("timezone")

        val DEFAULT_LOCATION = UserLocation(
            cityName = "Mumbai",
            latitude = 19.0760,
            longitude = 72.8777,
            timezone = "Asia/Kolkata"
        )
    }

    val locationFlow: Flow<UserLocation> = context.dataStore.data.map { preferences ->
        UserLocation(
            cityName = preferences[KEY_CITY_NAME] ?: DEFAULT_LOCATION.cityName,
            latitude = preferences[KEY_LATITUDE] ?: DEFAULT_LOCATION.latitude,
            longitude = preferences[KEY_LONGITUDE] ?: DEFAULT_LOCATION.longitude,
            timezone = preferences[KEY_TIMEZONE] ?: DEFAULT_LOCATION.timezone
        )
    }

    suspend fun saveLocation(location: UserLocation) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CITY_NAME] = location.cityName
            preferences[KEY_LATITUDE] = location.latitude
            preferences[KEY_LONGITUDE] = location.longitude
            preferences[KEY_TIMEZONE] = location.timezone
        }
    }
}

object WidgetLocationCache {
    private const val DATASTORE_TIMEOUT_MS = 2_000L

    /**
     * Resolves the current location for the widget by always reading DataStore, which is the
     * single source of truth. Never blocks indefinitely on DataStore.
     */
    suspend fun resolve(context: Context): UserLocation {
        return try {
            withTimeoutOrNull(DATASTORE_TIMEOUT_MS) {
                LocationStore(context).locationFlow.first()
            } ?: LocationStore.DEFAULT_LOCATION
        } catch (_: Exception) {
            LocationStore.DEFAULT_LOCATION
        }
    }

    suspend fun warm(context: Context) {
        resolve(context)
    }
}
