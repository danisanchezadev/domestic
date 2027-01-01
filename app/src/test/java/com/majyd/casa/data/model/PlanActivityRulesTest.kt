package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PlanActivityRulesTest {
    @Test
    fun highlightsCurrentActivityOnlyWithinItsValidInterval() {
        val activity = activity("museum", start = 600, end = 720)

        assertEquals("museum", PlanActivityRules.focusForToday(listOf(activity), 20, 20, 600).currentActivityId)
        assertEquals("museum", PlanActivityRules.focusForToday(listOf(activity), 20, 20, 719).currentActivityId)
        assertEquals(null, PlanActivityRules.focusForToday(listOf(activity), 20, 20, 720).currentActivityId)
    }

    @Test
    fun selectsTheNextFutureTimedActivityWithoutConsultingCompletionState() {
        val activities = listOf(
            activity("past", start = 500, end = 550),
            activity("done", start = 610, end = 660, completed = true),
            activity("next", start = 700, end = null),
            activity("untimed", start = null, end = null),
        )

        assertEquals("done", PlanActivityRules.focusForToday(activities, 20, 20, 600).nextActivityId)
        assertEquals(null, PlanActivityRules.focusForToday(activities, 21, 20, 600).nextActivityId)
        assertEquals(null, PlanActivityRules.focusForToday(activities, 20, 20, 720).nextActivityId)
    }

    @Test
    fun completionStateDoesNotAffectTheCurrentActivity() {
        val activities = listOf(
            activity("current-done", start = 600, end = 720, completed = true),
            activity("later", start = 750, end = 810),
        )

        assertEquals("current-done", PlanActivityRules.focusForToday(activities, 20, 20, 660).currentActivityId)
    }

    @Test
    fun overlappingCurrentActivitiesUseStableStartCreationAndIdOrder() {
        val activities = listOf(
            activity("z-tie", start = 600, end = 680).copy(createdAt = 10),
            activity("later-start", start = 620, end = 700).copy(createdAt = 1),
            activity("a-tie", start = 600, end = 670).copy(createdAt = 10),
        )

        assertEquals("a-tie", PlanActivityRules.focusForToday(activities, 20, 20, 630).currentActivityId)
    }

    @Test
    fun sortKeepsTimedActivitiesChronologicalAndUntimedCreationStable() {
        val activities = listOf(
            activity("late", start = 800, end = 840),
            activity("untimed-newer", start = null, end = null).copy(createdAt = 20),
            activity("early", start = 600, end = 640),
            activity("untimed-older", start = null, end = null).copy(createdAt = 10),
        )

        assertEquals(listOf("early", "late", "untimed-older", "untimed-newer"), PlanActivityRules.sort(activities).map { it.id })
    }

    private fun activity(
        id: String,
        start: Int?,
        end: Int?,
        completed: Boolean = false,
    ) = PlanActivityItem(
        id = id,
        planId = "plan",
        name = id,
        type = "OTHER",
        startMinutes = start,
        endMinutes = end,
        location = "",
        latitude = null,
        longitude = null,
        notes = "",
        completed = completed,
        version = 1,
    )
}
