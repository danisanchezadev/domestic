package com.majyd.casa.ui.calendar

import com.majyd.casa.data.model.PlanItem
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAgendaProjectionTest {
    @Test
    fun visiblePlanProjectsOnceWithStableIdentityAndNoInventedTime() {
        val today = LocalDate.of(2027, 1, 2)
        val plan = plan("plan-id", "Día en Madrid", today, departureMinutes = null)

        val result = buildUpcomingAgendaItems(emptyList(), listOf(plan, plan), today, today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())

        assertEquals(1, result.size)
        assertEquals("plan:plan-id", result.single().id)
        assertEquals("plan-id", result.single().planId)
        assertEquals("Día en Madrid", result.single().title)
        assertEquals("Sin hora definida", result.single().timeLabel)
        assertNull(result.single().sortMinutes)
        assertNull(result.single().occurrence)
    }

    @Test
    fun disabledAndPastPlansAreNotProjected() {
        val today = LocalDate.of(2027, 1, 2)
        val plans = listOf(
            plan("disabled", "Oculto", today, 600, showInAgenda = false),
            plan("past", "Anterior", today.minusDays(1), 600),
        )

        assertTrue(buildUpcomingAgendaItems(emptyList(), plans, today, 0).isEmpty())
    }

    @Test
    fun changingProjectedPlanFieldsUpdatesProjectionWithoutCreatingCalendarEvents() {
        val today = LocalDate.of(2027, 1, 2)
        val original = plan("stable-id", "Nombre original", today, 600)
        val updated = original.copy(name = "Nombre actualizado", dateEpochDay = today.plusDays(2).toEpochDay(), departureMinutes = 630)

        val originalProjection = buildUpcomingAgendaItems(emptyList(), listOf(original), today, 0).single()
        val updatedProjection = buildUpcomingAgendaItems(emptyList(), listOf(updated), today, 0).single()

        assertEquals(originalProjection.id, updatedProjection.id)
        assertEquals("Nombre actualizado", updatedProjection.title)
        assertEquals(today.plusDays(2), updatedProjection.date)
        assertEquals("Salida 10:30", updatedProjection.timeLabel)
        assertNull(updatedProjection.occurrence)
    }

    private fun plan(
        id: String,
        name: String,
        date: LocalDate,
        departureMinutes: Int?,
        showInAgenda: Boolean = true,
    ) = PlanItem(
        id = id,
        householdId = "household",
        name = name,
        dateEpochDay = date.toEpochDay(),
        participantIds = setOf("person-a", "person-b"),
        departureMinutes = departureMinutes,
        coverAttachmentId = "cover-id",
        showInAgenda = showInAgenda,
        version = 1,
    )
}
