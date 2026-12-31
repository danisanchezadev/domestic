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
        assertEquals(emptySet<String>(), updated.copy(quickAccess = setOf("costs", "unknown")).normalized().quickAccess)
    }

    @Test fun quickAccessSelectionsSurviveHidingAndRestoringThePanel() {
        val customized = TripInProgressPresentationSettings()
            .withQuickAccess("reservations", false)
            .copy(showQuickAccessPanel = false)
            .copy(showQuickAccessPanel = true)
        assertEquals(TripInProgressPresentationSettings.DEFAULT_QUICK_ACCESS, customized.quickAccess)
        assertTrue(customized.showQuickAccessPanel)
        assertEquals(
            TripInProgressPresentationSettings.DEFAULT_QUICK_ACCESS,
            customized.copy(quickAccess = setOf("reservations", "accommodation", "preparation", "luggage")).normalized().quickAccess,
        )
    }

    @Test fun togglesAreIndependentAndUnknownKeysDoNotChangeSettings() {
        val defaults = TripInProgressPresentationSettings()
        val changed = defaults
            .toggled("showTemporalProgress")
            .toggled("showCompletionCheckboxes")
            .toggled("quick:costs")
        assertTrue(changed.showTemporalProgress)
        assertFalse(changed.showCompletionCheckboxes)
        assertFalse("costs" in changed.quickAccess)
        assertEquals(changed, changed.toggled("unknown"))
        assertEquals(TripInProgressPresentationSettings(), TripInProgressPresentationSettings().normalized())
    }
}
