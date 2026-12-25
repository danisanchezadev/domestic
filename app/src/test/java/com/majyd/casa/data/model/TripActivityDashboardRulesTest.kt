package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripActivityDashboardRulesTest {
    private val today = 20_000L
    private val trip = TripItem("trip", "Trip", "Destination", today - 1, today + 2, emptySet(), "")

    @Test fun selectsCurrentActivityOnlyWhenItsDurationCanBeEstablished() {
        val inProgress = activity("current", today, 9 * 60, end = 11 * 60)
        val result = evaluate(listOf(inProgress), minute = 10 * 60)
        assertEquals("current", result.highlight?.activity?.id)
        assertEquals(TripActivityPhase.CURRENT, result.highlight?.phase)

        val withoutEnd = activity("open-ended", today, 9 * 60)
        val noLongerUpcoming = evaluate(listOf(withoutEnd), minute = 10 * 60)
        assertNull(noLongerUpcoming.highlight)
        assertTrue(noLongerUpcoming.hasValidActivities)
    }

    @Test fun selectsNextSameDayBeforeLaterDateAndUsesStableOrderForSimultaneousItems() {
        val laterToday = activity("later", today, 14 * 60)
        val simultaneousB = activity("b", today, 12 * 60)
        val simultaneousA = activity("a", today, 12 * 60)
        val tomorrow = activity("tomorrow", today + 1, 8 * 60)
        val result = evaluate(listOf(tomorrow, laterToday, simultaneousB, simultaneousA), minute = 10 * 60)
        assertEquals("a", result.highlight?.activity?.id)
        assertEquals(TripActivityPhase.NEXT, result.highlight?.phase)
    }

    @Test fun excludesUntimedItemsFromCurrentAndNextSelection() {
        val untimed = activity("untimed", today, null)
        val futureTime = activity("future", today + 1, 8 * 60)
        val result = evaluate(listOf(futureTime, untimed), minute = 10 * 60)
        assertEquals("future", result.highlight?.activity?.id)
        assertEquals(8 * 60, result.highlight?.activity?.startMinutes)
    }

    @Test fun identifiesActivityOnAnotherDayAndExcludesDatesOutsideTrip() {
        val outside = activity("outside", today + 5, 11 * 60)
        val nextDay = activity("next-day", today + 1, 9 * 60)
        val result = evaluate(listOf(outside, nextDay), minute = 15 * 60)
        assertEquals("next-day", result.highlight?.activity?.id)
        assertEquals(today + 1, result.highlight?.dateEpochDay)
    }

    @Test fun supportsOvernightActivityAndUsesItsEndExclusively() {
        val overnight = activity("overnight", today - 1, 23 * 60 + 30, end = 30)
        assertEquals("overnight", evaluate(listOf(overnight), minute = 15).highlight?.activity?.id)
        val afterEnd = evaluate(listOf(overnight), minute = 31)
        assertNull(afterEnd.highlight)
        assertTrue(afterEnd.hasValidActivities)
    }

    @Test fun honorsExplicitNextDayEndEvenWhenEndClockIsLaterThanStart() {
        val overnight = activity("overnight", today - 1, 23 * 60, end = 60).copy(endsNextDay = true)
        assertEquals("overnight", evaluate(listOf(overnight), 30).highlight?.activity?.id)
        assertNull(evaluate(listOf(overnight), 61).highlight)
    }

    @Test fun ignoresUntimedActivitiesFromEarlierDaysWhenSelectingNext() {
        val yesterdayUntimed = activity("yesterday-untimed", today - 1, null)
        val todayScheduled = activity("today-scheduled", today, 13 * 60)
        assertEquals("today-scheduled", evaluate(listOf(yesterdayUntimed, todayScheduled), 10 * 60).highlight?.activity?.id)

        val onlyYesterday = evaluate(listOf(yesterdayUntimed), 10 * 60)
        assertNull(onlyYesterday.highlight)
        assertTrue(onlyYesterday.hasValidActivities)

        val severalPastUntimed = evaluate(
            listOf(activity("old-a", today - 2, null), yesterdayUntimed),
            10 * 60,
        )
        assertNull(severalPastUntimed.highlight)
        assertTrue(severalPastUntimed.hasValidActivities)
    }

    @Test fun neverUsesUntimedItemsAsNextActivity() {
        val todayUntimed = activity("today-untimed", today, null)
        val tomorrowUntimed = activity("tomorrow-untimed", today + 1, null)
        val todayTimed = activity("today-timed", today, 12 * 60)

        assertNull(evaluate(listOf(tomorrowUntimed, todayUntimed), 10 * 60).highlight)
        assertNull(evaluate(listOf(tomorrowUntimed), 23 * 60).highlight)
        assertEquals("today-timed", evaluate(listOf(todayUntimed, todayTimed), 10 * 60).highlight?.activity?.id)
    }

    @Test fun completedActivitiesAreExcludedAndCurrentAndNextCanBeSelectedIndependently() {
        val completedCurrent = activity("completed", today, 9 * 60, end = 12 * 60).copy(completed = true)
        val current = activity("current", today, 10 * 60, end = 12 * 60)
        val next = activity("next", today, 13 * 60, end = 14 * 60)
        assertEquals("current", TripActivityDashboardRules.currentActivity(trip, listOf(completedCurrent, current, next), today, 11 * 60)?.activity?.id)
        assertEquals("next", TripActivityDashboardRules.nextActivity(trip, listOf(completedCurrent, current, next), today, 11 * 60)?.activity?.id)
        assertNull(TripActivityDashboardRules.currentActivity(trip, listOf(completedCurrent), today, 10 * 60))
        assertNull(TripActivityDashboardRules.nextActivity(trip, listOf(completedCurrent), today, 10 * 60))
    }

    @Test fun distinguishesNoActivitiesFromAllActivitiesAlreadyElapsed() {
        val none = evaluate(emptyList(), minute = 10 * 60)
        assertNull(none.highlight)
        assertFalse(none.hasValidActivities)

        val passed = activity("passed", today, 8 * 60, end = 9 * 60)
        val allElapsed = evaluate(listOf(passed), minute = 10 * 60)
        assertNull(allElapsed.highlight)
        assertTrue(allElapsed.hasValidActivities)
    }

    @Test fun recalculatesAtStartAndEndBoundariesWithoutRestarting() {
        val scheduled = activity("scheduled", today, 10 * 60, end = 11 * 60)
        assertEquals(TripActivityPhase.NEXT, evaluate(listOf(scheduled), 10 * 60 - 1).highlight?.phase)
        assertEquals(TripActivityPhase.CURRENT, evaluate(listOf(scheduled), 10 * 60).highlight?.phase)
        assertNull(evaluate(listOf(scheduled), 11 * 60).highlight)
    }

    @Test fun invalidTripDatesDoNotProduceUpcomingActivity() {
        val invalidTrip = trip.copy(endDate = null)
        val result = TripActivityDashboardRules.evaluate(invalidTrip, listOf(activity("x", today + 1, 10)), today, 0)
        assertNull(result.highlight)
        assertFalse(result.hasValidActivities)
    }

    @Test fun selectsCurrentAndNextWithoutTreatingElapsedOrCompletedItemsAsCurrent() {
        val activities = listOf(
            activity("past", today, 8 * 60, end = 9 * 60),
            activity("current", today, 10 * 60, end = 11 * 60),
            activity("completed-next", today, 10 * 60 + 15, end = 11 * 60).copy(completed = true),
            activity("next", today, 12 * 60, end = 13 * 60),
        )
        val selection = TripActivityDashboardRules.select(trip, activities, today, 10 * 60 + 30)
        assertEquals("current", selection.current?.activity?.id)
        assertEquals("next", selection.next?.activity?.id)
    }

    @Test fun resolvesOvernightActivityAcrossMidnightAndUsesStableTieBreak() {
        val activities = listOf(
            activity("b", today, 23 * 60, end = 30).copy(endsNextDay = true),
            activity("a", today, 23 * 60, end = 30).copy(endsNextDay = true),
        )
        val selection = TripActivityDashboardRules.select(trip, activities, today + 1, 15)
        assertEquals("a", selection.current?.activity?.id)
        assertNull(selection.next)
    }

    private fun evaluate(activities: List<TripActivityItem>, minute: Int) =
        TripActivityDashboardRules.evaluate(trip, activities, today, minute)

    private fun activity(id: String, date: Long, start: Int?, end: Int? = null, duration: Int? = null) =
        TripActivityItem(id, trip.id, (date - trip.startDate!!).toInt(), start, id, "OTHER", "", date, end, duration)
}
