package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripInProgressPresentationSettingsTest {
    @Test fun defaultsMatchTheApprovedCleanPresentation() {
        val settings = TripInProgressPresentationSettings()
        assertTrue(settings.showCurrentDay)
        assertTrue(settings.highlightCurrentOrNext)
        assertTrue(settings.showCompletionCheckboxes)
        assertTrue(settings.showTimelineLocations)
        assertTrue(settings.showFullItineraryAccess)
        assertTrue(settings.showQuickAccessPanel)
        assertEquals(TripInProgressPresentationSettings.DEFAULT_QUICK_ACCESS, settings.quickAccess)
        assertFalse(settings.showTemporalProgress)
        assertFalse(settings.showDaysRemaining)
        assertFalse(settings.showCurrentActivityCard)
        assertFalse(settings.showNextActivityCard)
        assertFalse(settings.showActivityCompletionCount)
    }

    @Test fun quickAccessUpdatesAndNormalizationKeepOnlyKnownKeys() {
        val defaults = TripInProgressPresentationSettings()
        val updated = defaults.withQuickAccess("luggage", false).withQuickAccess("future-feature", true)
        assertFalse("luggage" in updated.quickAccess)
        assertEquals(defaults.quickAccess - "luggage", updated.normalized().quickAccess)
        assertEquals(setOf("costs"), updated.copy(quickAccess = setOf("costs", "unknown")).normalized().quickAccess)
    }
}
