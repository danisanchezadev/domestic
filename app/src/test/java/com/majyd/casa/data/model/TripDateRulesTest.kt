package com.majyd.casa.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripDateRulesTest {
    @Test
    fun rejectsExtremeAndInvertedIntervals() {
        assertFalse(TripDateRules.isValidEpochDay(Long.MIN_VALUE))
        assertFalse(TripDateRules.isValidEpochDay(Long.MAX_VALUE))
        assertFalse(TripDateRules.isValidInterval(20L, 19L))
        assertTrue(TripDateRules.isValidInterval(null, null))
    }

    @Test
    fun acceptsLocalDateBoundsAndRejectsDatesOutsideTrip() {
        val min = java.time.LocalDate.MIN.toEpochDay()
        val max = java.time.LocalDate.MAX.toEpochDay()
        assertTrue(TripDateRules.isValidEpochDay(min))
        assertTrue(TripDateRules.isValidEpochDay(max))
        assertTrue(TripDateRules.isWithinTrip(10L, 20L, 15L))
        assertFalse(TripDateRules.isWithinTrip(10L, 20L, 21L))
    }
}
