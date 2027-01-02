package com.majyd.casa.ui.home

import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.CalendarEventItem
import com.majyd.casa.data.model.MealSlot
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.WeeklyMenuItem
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun menuReadsLunchAndDinnerIndependently() {
        val date = LocalDate.of(2026, 12, 14)
        val result = buildHomeMenu(
            date,
            listOf(
                menuItem("lunch", date, MealSlot.LUNCH, "Comida"),
                menuItem("dinner", date, MealSlot.DINNER, "Cena"),
            ),
            mapOf("lunch" to "lunch-image", "dinner" to null),
        )

        assertEquals("Comida", result.lunch?.title)
        assertEquals("lunch-image", result.lunch?.imageBase64)
        assertEquals("Cena", result.dinner?.title)
        assertNull(result.dinner?.imageBase64)
    }

    @Test
    fun menuWithNoAssignmentsReturnsEmptySlots() {
        val date = LocalDate.of(2026, 12, 14)
        val result = buildHomeMenu(date, emptyList(), emptyMap())

        assertNull(result.lunch)
        assertNull(result.dinner)
    }

    @Test
    fun economySummaryUsesOnlyTheCurrentMonthFlowValues() {
        val month = java.time.YearMonth.of(2026, 12)
        val result = buildHomeEconomy(
            month,
            listOf(
                EconomyMovement("income", EconomyMovementType.INCOME, 200_000, "income", 0),
                EconomyMovement("expense", EconomyMovementType.EXPENSE, 75_000, "expense", 0),
                EconomyMovement("investment", EconomyMovementType.INVESTMENT, 25_000, "investment", 0),
            ),
            targetCents = 80_000,
        )

        assertEquals(month, result.month)
        assertEquals(75_000L, result.expenseCents)
        assertEquals(100_000L, result.balanceCents)
        assertEquals(80_000L, result.targetCents)
    }

    @Test
    fun agendaHorizonUsesNaturalDaysAndExcludesFinishedEvents() {
        val today = LocalDate.of(2026, 12, 13)
        val now = today.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = listOf(
            calendarEvent("today", today, 13, 0, 14, 0),
            calendarEvent("last-included", today.plusDays(6), 10, 0, 11, 0),
            calendarEvent("outside", today.plusDays(7), 10, 0, 11, 0),
            calendarEvent("finished", today, 8, 0, 9, 0),
        )

        assertEquals(2, countUpcomingAgendaEvents(events, emptyList(), today, now, "7", 30))
    }

    @Test
    fun customAgendaHorizonKeepsOneBasedMinimumAndIncludesCurrentEvents() {
        val today = LocalDate.of(2026, 12, 13)
        val now = today.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val event = calendarEvent("in-progress", today, 11, 0, 13, 0)

        assertEquals(1, countUpcomingAgendaEvents(listOf(event), emptyList(), today, now, "CUSTOM", 1))
    }

    @Test
    fun agendaCounterIncludesVisiblePlansByLocalDateWithoutInventingAnEndTime() {
        val today = LocalDate.of(2026, 12, 13)
        val now = today.atTime(22, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val plans = listOf(
            plan("today-untimed", today, departureMinutes = null),
            plan("tomorrow", today.plusDays(1), departureMinutes = 630),
            plan("hidden", today, departureMinutes = 600, showInAgenda = false),
            plan("past", today.minusDays(1), departureMinutes = 600),
            plan("outside", today.plusDays(7), departureMinutes = null),
        )

        assertEquals(1, countUpcomingAgendaEvents(emptyList(), emptyList(), today, now, "1", 30, plans))
        assertEquals(2, countUpcomingAgendaEvents(emptyList(), emptyList(), today, now, "7", 30, plans))
        assertEquals(3, countUpcomingAgendaEvents(emptyList(), emptyList(), today, now, "ALL", 30, plans))
    }

    private fun plan(
        id: String,
        date: LocalDate,
        departureMinutes: Int?,
        showInAgenda: Boolean = true,
    ) = PlanItem(
        id = id,
        householdId = "household",
        name = id,
        dateEpochDay = date.toEpochDay(),
        participantIds = emptySet(),
        departureMinutes = departureMinutes,
        coverAttachmentId = null,
        showInAgenda = showInAgenda,
        version = 1,
    )

    private fun menuItem(id: String, date: LocalDate, slot: MealSlot, title: String) = WeeklyMenuItem(
        id = id,
        dayOfWeek = date.dayOfWeek.value,
        mealSlot = slot,
        dishId = id,
        variantId = null,
        title = title,
        normalizedTitle = title.lowercase(),
        notes = "",
        deleted = false,
        createdAt = 0L,
        updatedAt = 0L,
        version = 1L,
    )

    private fun calendarEvent(id: String, date: LocalDate, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) = CalendarEventItem(
        id = id,
        title = id,
        normalizedTitle = id,
        notes = "",
        location = "",
        startAt = date.atTime(startHour, startMinute).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
        endAt = date.atTime(endHour, endMinute).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
        allDay = false,
        reminderDaysBefore = null,
        deleted = false,
        createdAt = 0L,
        updatedAt = 0L,
        version = 1L,
    )
}
