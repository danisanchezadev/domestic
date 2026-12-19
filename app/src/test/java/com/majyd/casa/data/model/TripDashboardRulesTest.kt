package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TripDashboardRulesTest {
    private val today = 20_000L

    @Test fun classifiesInclusiveStartAndEndDays() {
        assertEquals(TripStatus.IN_PROGRESS, TripDashboardRules.status(trip("start", today, today + 2), today))
        assertEquals(TripStatus.IN_PROGRESS, TripDashboardRules.status(trip("end", today - 2, today), today))
        assertEquals(TripStatus.UPCOMING, TripDashboardRules.status(trip("future", today + 1, today + 4), today))
        assertEquals(TripStatus.COMPLETED, TripDashboardRules.status(trip("past", today - 4, today - 1), today))
    }

    @Test fun incompleteDatesStayInPlanningAndPastEndMeansCompleted() {
        assertEquals(TripStatus.PLANNING, TripDashboardRules.status(trip("none", null, null), today))
        assertEquals(TripStatus.PLANNING, TripDashboardRules.status(trip("one", today + 2, null), today))
        assertEquals(TripStatus.COMPLETED, TripDashboardRules.status(trip("pastEnd", null, today - 1), today))
    }

    @Test fun sortsUpcomingBeforeIncompleteAndCompletedNewestFirst() {
        val later = trip("later", today + 5, today + 6)
        val earlier = trip("earlier", today + 2, today + 3)
        val incomplete = trip("incomplete", null, null)
        assertEquals(listOf("earlier", "later", "incomplete"),
            TripDashboardRules.planningOrder(listOf(incomplete, later, earlier)).map { it.id })
        val old = trip("old", today - 8, today - 6)
        val recent = trip("recent", today - 4, today - 1)
        assertEquals(listOf("recent", "old"),
            TripDashboardRules.completedOrder(listOf(old, recent)).map { it.id })
    }

    @Test fun calculatesInclusiveDurationDayAndCountdown() {
        assertEquals(1L, TripDashboardRules.inclusiveDuration(today, today))
        assertEquals(5L, TripDashboardRules.inclusiveDuration(today - 2, today + 2))
        assertEquals(1L, TripDashboardRules.currentDay(today, today))
        assertEquals(3L, TripDashboardRules.currentDay(today - 2, today))
        assertEquals(2L, TripDashboardRules.countdown(today + 2, today))
        assertEquals(null, TripDashboardRules.countdown(today, today))
    }

    private fun trip(id: String, start: Long?, end: Long?) =
        TripItem(id, id, id, start, end, emptySet(), "")
}
