package com.example.jainpanchang.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LocationStoreTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking {
            context.dataStore.edit { it.clear() }
        }
    }

    @Test
    fun customLocationsCodec_roundTrip_preservesSpecialCharacters() {
        val locations = listOf(
            UserLocation("Palitana | Hill", 21.5222, 71.8256, "Asia/Kolkata"),
            UserLocation("New York", 40.7128, -74.0060, "America/New_York"),
        )

        val encoded = CustomLocationsCodec.encode(locations)
        val decoded = CustomLocationsCodec.decode(encoded)

        assertEquals(locations, decoded)
    }

    @Test
    fun saveCustomLocation_persistsAcrossStoreInstancesAndCitySwitches() = runBlocking {
        val customLoc = UserLocation("Palitana", 21.5222, 71.8256, "Asia/Kolkata")
        val secondCustom = UserLocation("Udaipur", 24.5854, 73.7125, "Asia/Kolkata")

        val storeBeforeRestart = LocationStore(context)
        storeBeforeRestart.saveCustomLocation(customLoc)
        storeBeforeRestart.saveCustomLocation(secondCustom)

        // Simulate switching back to a predefined city
        storeBeforeRestart.saveLocation(LocationStore.DEFAULT_LOCATION)

        // Simulate app restart with a new LocationStore instance backed by DataStore
        val storeAfterRestart = LocationStore(context)
        assertEquals(LocationStore.DEFAULT_LOCATION, storeAfterRestart.locationFlow.first())

        val savedCustom = storeAfterRestart.customLocationsFlow.first()
        assertEquals(listOf(secondCustom, customLoc), savedCustom)

        storeAfterRestart.removeCustomLocation(customLoc)
        assertEquals(listOf(secondCustom), storeAfterRestart.customLocationsFlow.first())
    }

    @Test
    fun saveCustomLocation_deduplicatesSameCityName() = runBlocking {
        val initial = UserLocation("Shikharji", 23.9636, 86.1356, "Asia/Kolkata")
        val updated = UserLocation("Shikharji", 23.9640, 86.1360, "Asia/Kolkata")

        val store = LocationStore(context)
        store.saveCustomLocation(initial)
        store.saveCustomLocation(updated)

        val saved = store.customLocationsFlow.first()
        assertEquals(1, saved.size)
        assertEquals(updated, saved.first())
        assertTrue(locationsMatch(updated, store.locationFlow.first()))
    }
}
