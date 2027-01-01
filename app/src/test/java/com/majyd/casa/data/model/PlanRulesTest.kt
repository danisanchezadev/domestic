package com.majyd.casa.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanRulesTest {
    @Test fun epochDayMustMapToSupportedDatePickerRange() {
        assertTrue(PlanRules.isValidEpochDay(LocalDate.of(1, 1, 1).toEpochDay()))
        assertTrue(PlanRules.isValidEpochDay(LocalDate.of(9999, 12, 31).toEpochDay()))
        assertFalse(PlanRules.isValidEpochDay(LocalDate.of(0, 12, 31).toEpochDay()))
        assertFalse(PlanRules.isValidEpochDay(LocalDate.of(10000, 1, 1).toEpochDay()))
    }

    @Test fun activityEndNeedsValidLaterStart() {
        assertTrue(PlanRules.isValidActivityTimes(null, null))
        assertTrue(PlanRules.isValidActivityTimes(600, 660))
        assertFalse(PlanRules.isValidActivityTimes(null, 660))
        assertFalse(PlanRules.isValidActivityTimes(660, 600))
        assertFalse(PlanRules.isValidActivityTimes(600, 1440))
    }

    @Test fun coordinatesMustBePairedFiniteAndGeographicallyValid() {
        assertTrue(PlanRules.areValidCoordinates(null, null))
        assertTrue(PlanRules.areValidCoordinates(90.0, 180.0))
        assertFalse(PlanRules.areValidCoordinates(10.0, null))
        assertFalse(PlanRules.areValidCoordinates(Double.NaN, 0.0))
        assertFalse(PlanRules.areValidCoordinates(91.0, 0.0))
        assertFalse(PlanRules.areValidCoordinates(0.0, -181.0))
        assertFalse(PlanRules.hasCoherentLocation("", 10.0, 20.0))
        assertTrue(PlanRules.hasCoherentLocation("Lugar", 10.0, 20.0))
    }
}
