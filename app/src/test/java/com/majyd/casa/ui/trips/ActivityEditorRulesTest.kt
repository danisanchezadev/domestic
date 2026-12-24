package com.majyd.casa.ui.trips

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ActivityEditorRulesTest {
    @Test
    fun combinesOptionalTimePartsWithoutTurningBlankIntoMidnight() {
        assertEquals("", ActivityEditorRules.timeFromParts("", ""))
        assertEquals("09:03", ActivityEditorRules.timeFromParts("9", "3"))
        assertEquals("00:00", ActivityEditorRules.timeFromParts("00", "00"))
        assertNull(ActivityEditorRules.timeFromParts("9", ""))
        assertNull(ActivityEditorRules.timeFromParts("24", "00"))
        assertNull(ActivityEditorRules.timeFromParts("09", "60"))
    }

    @Test
    fun parsesClockBoundsAndMidnight() {
        assertNull(ActivityEditorRules.parseTime(""))
        assertNull(ActivityEditorRules.parseTime("9:"))
        assertEquals(0, ActivityEditorRules.parseTime("00:00"))
        assertEquals(9 * 60 + 30, ActivityEditorRules.parseTime("09:30"))
        assertNull(ActivityEditorRules.parseTime("24:00"))
        assertNull(ActivityEditorRules.parseTime("23:60"))
    }

    @Test
    fun searchIgnoresCaseAndAccents() {
        assertEquals("visita turistica", ActivityEditorRules.normalizeSearch("Visita Turística"))
        assertEquals(true, ActivityEditorRules.normalizeSearch("vis").let { ActivityEditorRules.normalizeSearch("Visita turística").contains(it) })
    }

    @Test
    fun durationUsesSpanishCompactUnits() {
        assertEquals("35 min", ActivityEditorRules.formatDuration(35))
        assertEquals("2 h", ActivityEditorRules.formatDuration(120))
        assertEquals("2 h 15 min", ActivityEditorRules.formatDuration(135))
    }

    @Test
    fun sharedTimeInputNormalizesOnlyWhenConfirmedAndKeepsAbsenceDistinct() {
        assertEquals("08" to "05", TripTimeRules.normalizedParts("8", "5"))
        assertEquals(8 * 60 + 5, TripTimeRules.toMinutes("8", "5"))
        assertEquals(0, TripTimeRules.toMinutes("0", "0"))
        assertEquals(23 * 60 + 59, TripTimeRules.toMinutes("23", "59"))
        assertNull(TripTimeRules.toMinutes("", ""))
        assertNull(TripTimeRules.normalizedParts("8", ""))
        assertNull(TripTimeRules.normalizedParts("24", "00"))
        assertNull(TripTimeRules.normalizedParts("23", "60"))
        assertEquals("17:45", TripTimeRules.format(17 * 60 + 45))
    }
}
