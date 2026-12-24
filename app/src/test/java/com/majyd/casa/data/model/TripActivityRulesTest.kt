package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripActivityRulesTest {
    @Test
    fun durationRequiresExplicitOvernightFlagAndSupportsManualDurations() {
        assertEquals(120, TripActivityRules.calculatedDuration(600, 720, endsNextDay = false))
        assertEquals(null, TripActivityRules.calculatedDuration(1380, 60, endsNextDay = false))
        assertEquals(120, TripActivityRules.calculatedDuration(1380, 60, endsNextDay = true))
        assertEquals(null, TripActivityRules.calculatedDuration(null, 60, endsNextDay = true))
    }

    @Test
    fun overlappingOnlyReportsIntervalsWithReliableDurations() {
        val first = activity("first", start = 600, duration = 90)
        val exactBoundary = activity("boundary", start = 690, duration = 30)
        val overlapping = activity("overlap", start = 660, duration = 30)
        val unknownDuration = activity("unknown", start = 630, duration = null)

        assertEquals(listOf("overlap"), TripActivityRules.overlapping(first, listOf(exactBoundary, overlapping, unknownDuration), null).map { it.id })
    }

    @Test
    fun manuallyEnteredDurationWithDifferentLocalClocksIsNotUsedForOverlapWarning() {
        val candidate = activity("candidate", start = 600, duration = 180, end = 660, manual = true)
        val other = activity("other", start = 660, duration = 60)

        assertTrue(TripActivityRules.overlapping(candidate, listOf(other), null).isEmpty())
    }

    private fun activity(
        id: String,
        start: Int,
        duration: Int?,
        end: Int? = null,
        manual: Boolean = false,
    ) = TripActivityItem(
        id = id,
        tripId = "trip",
        dayIndex = 0,
        startMinutes = start,
        title = id,
        type = "OTHER",
        location = "",
        dateEpochDay = 20_000,
        endMinutes = end,
        durationMinutes = duration,
        durationIsManual = manual,
    )
}
