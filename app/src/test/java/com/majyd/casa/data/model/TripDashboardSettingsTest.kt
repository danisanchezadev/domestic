package com.majyd.casa.data.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TripDashboardSettingsTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun oldPreferencesKeepDefaultsAndNewPreferencesRoundTrip() {
        val old = json.decodeFromString<AppPreferences>("""{"homeName":"Casa"}""")
        assertEquals(TripDashboardSettings(), old.tripDashboard)
        assertEquals(TripInProgressPresentationSettings(), old.tripInProgressPresentation)

        val legacyPresentation = json.decodeFromString<AppPreferences>(
            """{"tripInProgressPresentation":{"showCurrentDay":false,"showFullItineraryAccess":false,"showQuickAccessPanel":false,"quickAccess":["luggage"]}}""",
        ).tripInProgressPresentation
        assertFalse(legacyPresentation.showCurrentDay)

        val configured = old.copy(
            tripDashboard = TripDashboardSettings(
                planningLimit = 10,
                planningInfo = setOf("dates", "countdown"),
                inProgressInfo = setOf("day", "timeline"),
                completedLimit = 0,
                completedInfo = setOf("participants"),
            ),
            tripInProgressPresentation = TripInProgressPresentationSettings(
                showTemporalProgress = true,
                showCompletionCheckboxes = false,
            ),
        )
        assertEquals(configured, json.decodeFromString<AppPreferences>(json.encodeToString(configured)))
    }

    @Test fun unsupportedStoredLimitsNormalizeToValidDefaults() {
        val settings = TripDashboardSettings(planningLimit = 0, completedLimit = 7).normalized()
        assertEquals(TripDashboardSettings.DEFAULT_PLANNING_LIMIT, settings.planningLimit)
        assertEquals(TripDashboardSettings.DEFAULT_COMPLETED_LIMIT, settings.completedLimit)
    }

    @Test fun successiveCheckboxUpdatesPreserveEarlierChangesInEachSection() {
        val settings = TripDashboardSettings()
            .withInfoOption("planning", "dates", false)
            .withInfoOption("planning", "participants", false)
            .withInfoOption("active", "timeline", false)
            .withInfoOption("completed", "duration", false)
        assertEquals(false, "dates" in settings.planningInfo)
        assertEquals(false, "participants" in settings.planningInfo)
        assertEquals(true, "countdown" in settings.planningInfo)
        assertEquals(false, "timeline" in settings.inProgressInfo)
        assertEquals(false, "duration" in settings.completedInfo)
    }
}
