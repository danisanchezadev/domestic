package com.majyd.casa.data.model

object TripActivityRules {
    fun calculatedDuration(startMinutes: Int?, endMinutes: Int?, endsNextDay: Boolean): Int? {
        if (startMinutes == null || endMinutes == null) return null
        return when {
            endsNextDay && endMinutes < startMinutes -> 24 * 60 - startMinutes + endMinutes
            !endsNextDay && endMinutes > startMinutes -> endMinutes - startMinutes
            else -> null
        }
    }

    fun overlapping(
        candidate: TripActivityItem,
        activities: List<TripActivityItem>,
        tripStartDate: Long?,
    ): List<TripActivityItem> {
        val candidateInterval = interval(candidate, tripStartDate) ?: return emptyList()
        return activities.asSequence()
            .filter { it.id != candidate.id }
            .filter { activity -> interval(activity, tripStartDate)?.let { candidateInterval.overlaps(it) } == true }
            .sortedWith(compareBy<TripActivityItem> { it.dateEpochDay ?: tripStartDate?.plus(it.dayIndex) ?: Long.MAX_VALUE }
                .thenBy { it.startMinutes ?: Int.MAX_VALUE }
                .thenBy { it.id })
            .toList()
    }

    private fun interval(activity: TripActivityItem, tripStartDate: Long?): Interval? {
        val date = activity.dateEpochDay ?: tripStartDate?.plus(activity.dayIndex) ?: return null
        val start = activity.startMinutes ?: return null
        val duration = activity.durationMinutes?.takeIf { it > 0 } ?: return null
        if (activity.durationIsManual && activity.endMinutes != null) {
            val localClockDuration = calculatedDuration(start, activity.endMinutes, activity.endsNextDay)
            if (localClockDuration == null || localClockDuration != duration) return null
        }
        val startAbsolute = date * MINUTES_PER_DAY + start
        val endAbsolute = startAbsolute + duration
        return Interval(startAbsolute, endAbsolute)
    }

    private data class Interval(val start: Long, val end: Long) {
        fun overlaps(other: Interval): Boolean = start < other.end && other.start < end
    }

    private const val MINUTES_PER_DAY = 24L * 60L
}
