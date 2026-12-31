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
        assertFalse(settings.showTemporalProgress)
        assertFalse(settings.showDaysRemaining)
        assertFalse(settings.showCurrentActivityCard)
        assertFalse(settings.showNextActivityCard)
        assertFalse(settings.showActivityCompletionCount)
    }

    @Test fun togglesAreIndependentAndUnknownKeysDoNotChangeSettings() {
        val defaults = TripInProgressPresentationSettings()
        val changed = defaults
            .toggled("showTemporalProgress")
            .toggled("showCompletionCheckboxes")
        assertTrue(changed.showTemporalProgress)
        assertFalse(changed.showCompletionCheckboxes)
        assertEquals(changed, changed.toggled("unknown"))
        assertEquals(defaults, defaults.toggled("showFullItineraryAccess"))
    }
}
