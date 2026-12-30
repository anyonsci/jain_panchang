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
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class UserLocation(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String
)

fun locationsMatch(a: UserLocation, b: UserLocation): Boolean =
    kotlin.math.abs(a.latitude - b.latitude) < 0.0001 &&
        kotlin.math.abs(a.longitude - b.longitude) < 0.0001 &&
        a.timezone == b.timezone

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "location_settings",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() },
    ),
)

internal object CustomLocationsCodec {
    private const val RECORD_SEP = "\n"
    private const val FIELD_SEP = "|"

    fun encode(locations: List<UserLocation>): String =
        locations.joinToString(RECORD_SEP) { loc ->
            listOf(
                urlEncode(loc.cityName),
                loc.latitude.toString(),
                loc.longitude.toString(),
                urlEncode(loc.timezone),
            ).joinToString(FIELD_SEP)
        }

    fun decode(raw: String?): List<UserLocation> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP)
                if (parts.size != 4) return@mapNotNull null
                val cityName = runCatching { urlDecode(parts[0]) }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val lat = parts[1].toDoubleOrNull() ?: return@mapNotNull null
                val lon = parts[2].toDoubleOrNull() ?: return@mapNotNull null
                val tz = runCatching { urlDecode(parts[3]) }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                UserLocation(cityName = cityName, latitude = lat, longitude = lon, timezone = tz)
            }
            .toList()
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun urlDecode(value: String): String =
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
}

class LocationStore(private val context: Context) {
    companion object {
        val KEY_CITY_NAME = stringPreferencesKey("city_name")
        val KEY_LATITUDE = doublePreferencesKey("latitude")
        val KEY_LONGITUDE = doublePreferencesKey("longitude")
        val KEY_TIMEZONE = stringPreferencesKey("timezone")
        val KEY_CUSTOM_LOCATIONS = stringPreferencesKey("custom_locations")
        val KEY_TITHI_CALCULATION_MODE = stringPreferencesKey("tithi_calculation_mode")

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

    val customLocationsFlow: Flow<List<UserLocation>> = context.dataStore.data.map { preferences ->
        CustomLocationsCodec.decode(preferences[KEY_CUSTOM_LOCATIONS])
    }

    val tithiCalculationModeFlow: Flow<TithiCalculationMode> = context.dataStore.data.map { preferences ->
        TithiCalculationMode.fromStorageValue(preferences[KEY_TITHI_CALCULATION_MODE])
    }

    suspend fun saveTithiCalculationMode(mode: TithiCalculationMode) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TITHI_CALCULATION_MODE] = mode.storageValue
        }
    }

    suspend fun saveLocation(location: UserLocation) {
        context.dataStore.edit { preferences ->
            writeActiveLocation(preferences, location)
        }
    }

    suspend fun saveCustomLocation(location: UserLocation) {
        context.dataStore.edit { preferences ->
            writeActiveLocation(preferences, location)
            val existing = CustomLocationsCodec.decode(preferences[KEY_CUSTOM_LOCATIONS])
            val updated = listOf(location) + existing.filterNot { isSameCustomLocation(it, location) }
            preferences[KEY_CUSTOM_LOCATIONS] = CustomLocationsCodec.encode(updated)
        }
    }

    suspend fun removeCustomLocation(location: UserLocation) {
        context.dataStore.edit { preferences ->
            val existing = CustomLocationsCodec.decode(preferences[KEY_CUSTOM_LOCATIONS])
            val updated = existing.filterNot { isSameCustomLocation(it, location) }
            preferences[KEY_CUSTOM_LOCATIONS] = CustomLocationsCodec.encode(updated)
        }
    }

    private fun writeActiveLocation(preferences: MutablePreferences, location: UserLocation) {
        preferences[KEY_CITY_NAME] = location.cityName
        preferences[KEY_LATITUDE] = location.latitude
        preferences[KEY_LONGITUDE] = location.longitude
        preferences[KEY_TIMEZONE] = location.timezone
    }

    private fun isSameCustomLocation(a: UserLocation, b: UserLocation): Boolean =
        a.cityName.equals(b.cityName, ignoreCase = true) ||
            locationsMatch(a, b)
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

    suspend fun resolveTithiCalculationMode(context: Context): TithiCalculationMode {
        return try {
            withTimeoutOrNull(DATASTORE_TIMEOUT_MS) {
                LocationStore(context).tithiCalculationModeFlow.first()
            } ?: TithiCalculationMode.EK_TITHI
        } catch (_: Exception) {
            TithiCalculationMode.EK_TITHI
        }
    }

    suspend fun warm(context: Context) {
        resolve(context)
    }
}
