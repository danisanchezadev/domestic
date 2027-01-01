package com.majyd.casa.data.model

data class PlanActivityFocus(
    val currentActivityId: String? = null,
    val nextActivityId: String? = null,
)

object PlanActivityRules {
    fun sort(activities: List<PlanActivityItem>): List<PlanActivityItem> = activities.sortedWith(
        compareBy<PlanActivityItem> { it.startMinutes ?: Int.MAX_VALUE }
            .thenBy { it.createdAt }
            .thenBy { it.id },
    )

    fun focusForToday(
        activities: List<PlanActivityItem>,
        planDateEpochDay: Long,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): PlanActivityFocus {
        if (planDateEpochDay != todayEpochDay || minuteOfDay !in 0..1439) return PlanActivityFocus()

        val ordered = sort(activities)
        val current = ordered.firstOrNull { activity ->
            !activity.completed &&
                activity.startMinutes != null &&
                activity.endMinutes != null &&
                minuteOfDay >= activity.startMinutes && minuteOfDay < activity.endMinutes
        }
        if (current != null) return PlanActivityFocus(currentActivityId = current.id)

        val next = ordered.firstOrNull { activity ->
            !activity.completed && activity.startMinutes?.let { it > minuteOfDay } == true
        }
        return PlanActivityFocus(nextActivityId = next?.id)
    }
}
