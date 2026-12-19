package com.majyd.casa.data.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TripDashboardSettingsTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun oldPreferencesKeepDefaultsAndNewPreferencesRoundTrip() {
        val old = json.decodeFromString<AppPreferences>("""{"homeName":"Casa"}""")
        assertEquals(TripDashboardSettings(), old.tripDashboard)

        val configured = old.copy(
            tripDashboard = TripDashboardSettings(
                planningLimit = 10,
                planningInfo = setOf("dates", "countdown"),
                inProgressInfo = setOf("day", "timeline"),
                completedLimit = 0,
                completedInfo = setOf("participants"),
            ),
        )
        assertEquals(configured, json.decodeFromString<AppPreferences>(json.encodeToString(configured)))
    }
}
