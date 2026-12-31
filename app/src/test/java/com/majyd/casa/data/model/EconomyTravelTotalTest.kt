package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EconomyTravelTotalTest {
    @Test
    fun netTravelCostUsesEffectiveEuroMovementsAndCapsHistoricalRefunds() {
        val movements = listOf(
            EconomyMovement(
                id = "expense-flight", type = EconomyMovementType.EXPENSE, amountCents = 52_200,
                categoryId = "travel", dateEpochDay = 20_000, origin = EconomyMovementOrigin.EXTRAORDINARY,
                effectiveDateEpochDay = 20_000, concept = "Vuelos", tripId = "trip-1",
            ),
            EconomyMovement(
                id = "expense-meal", type = EconomyMovementType.EXPENSE, amountCents = 8_500,
                categoryId = "travel", dateEpochDay = 20_001, origin = EconomyMovementOrigin.EXTRAORDINARY,
                effectiveDateEpochDay = 20_001, concept = "Comida", tripId = "trip-1",
            ),
            EconomyMovement(
                id = "refund-meal", type = EconomyMovementType.EXPENSE, amountCents = 2_500,
                categoryId = "travel", dateEpochDay = 20_002, origin = EconomyMovementOrigin.EXTRAORDINARY,
                refundOfMovementId = "expense-meal", effectiveDateEpochDay = 20_002,
                concept = "Devolución histórica", tripId = "trip-1",
            ),
            EconomyMovement(
                id = "refund-overflow", type = EconomyMovementType.EXPENSE, amountCents = 99_000,
                categoryId = "travel", dateEpochDay = 20_003, origin = EconomyMovementOrigin.EXTRAORDINARY,
                refundOfMovementId = "expense-meal", effectiveDateEpochDay = 20_003,
                concept = "Exceso histórico", tripId = "trip-1",
            ),
            EconomyMovement(
                id = "ordinary", type = EconomyMovementType.EXPENSE, amountCents = 70_000,
                categoryId = "ordinary", dateEpochDay = 20_000, origin = EconomyMovementOrigin.ORDINARY,
                concept = "No es extraordinario", tripId = "trip-1",
            ),
        )

        assertEquals(52_200L, EconomyCalculations.extraordinaryNetExpenseCents(movements))
    }

    @Test
    fun netTravelCostExcludesDeletedOriginalAndItsRefund() {
        val movements = listOf(
            EconomyMovement(
                id = "expense", type = EconomyMovementType.EXPENSE, amountCents = 10_000,
                categoryId = "travel", dateEpochDay = 20_000, deleted = true,
                origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = 20_000,
                concept = "Anulado", tripId = "trip-1",
            ),
            EconomyMovement(
                id = "refund", type = EconomyMovementType.EXPENSE, amountCents = 4_000,
                categoryId = "travel", dateEpochDay = 20_001, origin = EconomyMovementOrigin.EXTRAORDINARY,
                refundOfMovementId = "expense", effectiveDateEpochDay = 20_001,
                concept = "Pendiente de original", tripId = "trip-1",
            ),
        )

        assertEquals(0L, EconomyCalculations.extraordinaryNetExpenseCents(movements))
    }
}
