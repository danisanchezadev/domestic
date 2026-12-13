package com.majyd.casa.ui.home

import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.MealSlot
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
}
