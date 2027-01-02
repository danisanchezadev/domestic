package com.majyd.casa.ui.calendar

import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.CalendarEventItem
import com.majyd.casa.data.model.CalendarOccurrence
import com.majyd.casa.data.model.CalendarRecurrenceType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarAgendaProjectionTest {
    @Test
    fun visiblePlanProjectsOnceWithStableIdentityAndNoInventedTime() {
        val today = LocalDate.of(2027, 1, 2)
        val plan = plan("plan-id", "Día en Madrid", today, departureMinutes = null)

        val result = buildUpcomingAgendaItems(emptyList(), listOf(plan, plan), emptyMap(), today, today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())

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

        assertTrue(buildUpcomingAgendaItems(emptyList(), plans, emptyMap(), today, 0).isEmpty())
    }

    @Test
    fun changingProjectedPlanFieldsUpdatesProjectionWithoutCreatingCalendarEvents() {
        val today = LocalDate.of(2027, 1, 2)
        val original = plan("stable-id", "Nombre original", today, 600)
        val updated = original.copy(name = "Nombre actualizado", dateEpochDay = today.plusDays(2).toEpochDay(), departureMinutes = 630)

        val originalProjection = buildUpcomingAgendaItems(emptyList(), listOf(original), emptyMap(), today, 0).single()
        val updatedProjection = buildUpcomingAgendaItems(emptyList(), listOf(updated), emptyMap(), today, 0).single()

        assertEquals(originalProjection.id, updatedProjection.id)
        assertEquals("Nombre actualizado", updatedProjection.title)
        assertEquals(today.plusDays(2), updatedProjection.date)
        assertEquals("Salida 10:30", updatedProjection.timeLabel)
        assertNull(updatedProjection.occurrence)
    }

    @Test
    fun itineraryStartIsAgendaReferenceUnlessDepartureExists() {
        val today = LocalDate.of(2027, 1, 2)
        val noDeparture = plan("activity-time", "Con actividad", today, null)
        val withDeparture = plan("departure-time", "Con salida", today, 630)
        val now = today.atTime(8, 0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()

        val projected = buildUpcomingAgendaItems(
            events = emptyList(),
            plans = listOf(noDeparture, withDeparture),
            activityStarts = mapOf(noDeparture.id to 720, withDeparture.id to 720),
            today = today,
            nowMillis = now,
            zone = ZoneId.of("UTC"),
        ).associateBy { it.planId }

        assertEquals("Primera actividad 12:00", projected[noDeparture.id]?.timeLabel)
        assertEquals("Salida 10:30", projected[withDeparture.id]?.timeLabel)
        assertEquals(720, projected[noDeparture.id]?.sortMinutes)
        assertEquals(630, projected[withDeparture.id]?.sortMinutes)
    }

    @Test
    fun pastTimedPlansDoNotDisplaceUpcomingItemsButUntimedPlansRemainForToday() {
        val today = LocalDate.of(2027, 1, 2)
        val past = plan("past-today", "Actividad pasada", today, null)
        val untimed = plan("untimed-today", "Sin hora", today, null)
        val event = occurrence("future-event", today, 13 * 60, ZoneId.of("UTC"))
        val now = today.atTime(12, 1).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()

        val result = buildUpcomingAgendaItems(
            events = listOf(event),
            plans = listOf(past, untimed),
            activityStarts = mapOf(past.id to 12 * 60),
            today = today,
            nowMillis = now,
            zone = ZoneId.of("UTC"),
        )

        assertEquals(listOf("event:future-event:$today", "plan:untimed-today"), result.map { it.id })
    }

    @Test
    fun dayItemsMixPlansAndEventsInTimeOrderAndPutUntimedPlansLast() {
        val date = LocalDate.of(2027, 1, 2)
        val earlyEvent = occurrence("early", date, 9 * 60, ZoneId.of("UTC"))
        val lateEvent = occurrence("late", date, 18 * 60, ZoneId.of("UTC"))
        val plan = plan("middle", "Plan", date, null)
        val untimed = plan("untimed", "Sin hora", date, null)

        val items = buildCalendarAgendaDayItems(
            occurrences = listOf(lateEvent, earlyEvent),
            plans = listOf(untimed, plan),
            activityStarts = mapOf(plan.id to 10 * 60 + 30),
            date = date,
        )

        assertEquals(
            listOf("event:early:$date", "plan:middle", "event:late:$date", "plan:untimed"),
            items.map { it.id },
        )
    }

    private fun occurrence(id: String, date: LocalDate, minute: Int, zone: ZoneId): CalendarOccurrence {
        val dateTime = date.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone)
        val startAt = dateTime.toInstant().toEpochMilli()
        val source = CalendarEventItem(
            id = id,
            title = id,
            normalizedTitle = id,
            notes = "",
            location = "",
            startAt = startAt,
            endAt = startAt + 3_600_000,
            allDay = false,
            reminderDaysBefore = null,
            deleted = false,
            createdAt = 0,
            updatedAt = 0,
            version = 1,
            recurrenceType = CalendarRecurrenceType.NONE,
        )
        return CalendarOccurrence(source, date, startAt, source.endAt)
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
