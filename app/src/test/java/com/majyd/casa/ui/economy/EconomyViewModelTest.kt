package com.majyd.casa.ui.economy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyMonthlyBalance

class EconomyViewModelTest {
    @Test
    fun accumulatedSavingsUsesReferenceMonthAndExcludesCurrentAndFutureMonths() {
        val reference = YearMonth.of(2027, 7)
        val current = YearMonth.of(2027, 10)
        val balances = listOf(
            EconomyMonthlyBalance(YearMonth.of(2027, 6), 90_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 7), 80_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 8), 0, 20_000, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 9), 65_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 10), 40_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 11), 50_000, 0, 0),
        )

        assertEquals(1_125_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, current, balances))
        assertEquals(
            1_100_000L,
            EconomyCalculations.accumulatedSavings(
                1_000_000L,
                reference,
                current,
                balances.map { if (it.month == reference) it.copy(expenseCents = 25_000) else it },
            ),
        )
        val retroactivelyCorrected = balances.map { if (it.month == reference) it.copy(expenseCents = 25_000) else it }
        assertEquals(1_140_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, current.plusMonths(1), retroactivelyCorrected))
    }

    @Test
    fun accumulatedSavingsPreservesNegativeMonthsAndZeroConfiguration() {
        val start = YearMonth.of(2027, 1)
        val current = YearMonth.of(2027, 3)
        val balances = listOf(
            EconomyMonthlyBalance(start, 0, 0, 0),
            EconomyMonthlyBalance(start.plusMonths(1), 0, 300_000, 0),
        )
        assertEquals(-300_000L, EconomyCalculations.accumulatedSavings(0L, start, current, balances))
        assertEquals(50_000L, EconomyCalculations.accumulatedSavings(50_000L, current, current, balances))
        assertEquals(50_000L, EconomyCalculations.accumulatedSavings(50_000L, current.plusMonths(2), current, balances))
    }

    @Test
    fun accumulatedSavingsCrossesYearBoundaryWithoutFiscalYearInput() {
        val balances = listOf(
            EconomyMonthlyBalance(YearMonth.of(2027, 12), 10_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2028, 1), 0, 2_500, 0),
        )
        assertEquals(
            107_500L,
            EconomyCalculations.accumulatedSavings(100_000L, YearMonth.of(2027, 12), YearMonth.of(2028, 2), balances),
        )
    }

    @Test
    fun parsesSpanishDecimalAmountsAsCents() {
        assertEquals(12345L, EconomyViewModel.parseCents("123,45"))
        assertEquals(100000L, EconomyViewModel.parseCents("1.000,00"))
    }

    @Test
    fun rejectsInvalidOrImpreciseAmounts() {
        assertEquals(0L, EconomyViewModel.parseCents("0"))
        assertNull(EconomyViewModel.parseCents("12,345"))
        assertNull(EconomyViewModel.parseCents("abc"))
    }

    @Test
    fun rejectsInvalidAccountingYearsWithoutFallback() {
        assertNull(EconomyViewModel.parseAccountingYear(""))
        assertNull(EconomyViewModel.parseAccountingYear("0"))
        assertNull(EconomyViewModel.parseAccountingYear("10000"))
        assertEquals(2026, EconomyViewModel.parseAccountingYear("2026"))
    }

    @Test
    fun calculatesLiquidityIncludingInvestments() {
        val movements = listOf(
            EconomyMovement("income", EconomyMovementType.INCOME, 500_000, "income", 0),
            EconomyMovement("expense", EconomyMovementType.EXPENSE, 300_000, "expense", 0),
            EconomyMovement("investment", EconomyMovementType.INVESTMENT, 50_000, "investment", 0),
        )

        val totals = EconomyCalculations.totals(movements)

        assertEquals(500_000L, totals.incomeCents)
        assertEquals(300_000L, totals.expenseCents)
        assertEquals(50_000L, totals.investmentCents)
        assertEquals(150_000L, totals.liquidityCents)
        assertEquals(-50_000L, EconomyCalculations.marginToTarget(totals, 200_000L))
    }

    @Test
    fun zeroIncomeWithExpensesProducesNegativeLiquidity() {
        val totals = EconomyCalculations.totals(
            listOf(EconomyMovement("expense", EconomyMovementType.EXPENSE, 1_000, "expense", 0)),
        )

        assertEquals(-1_000L, totals.liquidityCents)
    }

    @Test
    fun negativeLiquidityScaleGrowsWithoutSaturatingAtIncome() {
        val small = EconomyCalculations.negativeLiquidityScale(-1_000L)
        val large = EconomyCalculations.negativeLiquidityScale(-100_000L)
        val veryLarge = EconomyCalculations.negativeLiquidityScale(-1_000_000L)

        assertEquals(0f, EconomyCalculations.negativeLiquidityScale(0L))
        assertEquals(0f, EconomyCalculations.negativeLiquidityScale(1_000L))
        assertTrue(small > 0f)
        assertTrue(small < large)
        assertTrue(large < veryLarge)
        assertTrue(veryLarge < 1f)
    }

    @Test
    fun movementOrderUsesDateThenStableIdDescending() {
        val movements = listOf(
            EconomyMovement("b", EconomyMovementType.EXPENSE, 100, "expense", 10),
            EconomyMovement("a", EconomyMovementType.INCOME, 200, "income", 10),
            EconomyMovement("c", EconomyMovementType.EXPENSE, 300, "expense", 11),
        )

        assertEquals(listOf("c", "b", "a"), sortEconomyMovements(movements).map { it.id })
    }

    @Test
    fun latestMovementsAreLimitedToFiveAfterSorting() {
        val movements = (1..7).map { day ->
            EconomyMovement("movement-$day", EconomyMovementType.EXPENSE, day.toLong(), "expense", day.toLong())
        }

        assertEquals(listOf("movement-7", "movement-6", "movement-5", "movement-4", "movement-3"), latestEconomyMovements(movements).map { it.id })
    }

    @Test
    fun futureEmptyMonthsAreExcludedButFutureMonthsWithMovementsRemain() {
        val current = YearMonth.of(2026, 6)
        val groups = linkedMapOf(
            YearMonth.of(2026, 5) to emptyList(),
            YearMonth.of(2026, 6) to emptyList(),
            YearMonth.of(2026, 7) to listOf(EconomyMovement("future", EconomyMovementType.INCOME, 100, "income", 1)),
            YearMonth.of(2026, 8) to emptyList(),
        )

        assertEquals(listOf(5, 6, 7), displayableEconomyMonths(groups, current).keys.map { it.monthValue })
    }

    @Test
    fun futureMonthPresentationDependsOnlyOnYearMonth() {
        val current = YearMonth.of(2026, 11)
        assertTrue(isFutureEconomyMonth(YearMonth.of(2026, 12), current))
        assertTrue(!isFutureEconomyMonth(current, current))
        assertTrue(!isFutureEconomyMonth(YearMonth.of(2026, 10), current))
    }
}
