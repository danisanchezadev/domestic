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
}
