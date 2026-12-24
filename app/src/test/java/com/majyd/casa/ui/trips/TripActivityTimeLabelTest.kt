package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripActivityItem
import org.junit.Assert.assertEquals
import org.junit.Test

class TripActivityTimeLabelTest {
    @Test
    fun doesNotInventStartTimeForEndOnlyOrUntimedActivity() {
        assertEquals("Fin 12:30", activity(start = null, end = 750).let(::activityTimeLabel))
        assertEquals(null, activity(start = null, end = null).let(::activityTimeLabel))
    }

    @Test
    fun indicatesOnlyExplicitOvernightEnd() {
        assertEquals("23:00 – 01:00 (+1 día)", activity(start = 1380, end = 60, overnight = true).let(::activityTimeLabel))
        assertEquals("10:00 – 11:00", activity(start = 600, end = 660).let(::activityTimeLabel))
    }

    private fun activity(start: Int?, end: Int?, overnight: Boolean = false) = TripActivityItem(
        id = "activity",
        tripId = "trip",
        dayIndex = 0,
        startMinutes = start,
        title = "Actividad",
        type = "OTHER",
        location = "",
        endMinutes = end,
        endsNextDay = overnight,
    )
}
