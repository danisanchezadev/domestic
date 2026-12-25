package com.majyd.casa.ui.economy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyRefundIssue
import com.majyd.casa.data.model.EconomyMonthlyBalance
import java.time.LocalDate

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
    fun accumulatedSavingsIncludesExtraordinaryExpenseAndRefundWithoutChangingMonthlyBalance() {
        val reference = YearMonth.of(2027, 7)
        val october = YearMonth.of(2027, 10)
        val currentDate = LocalDate.of(2027, 10, 15)
        val balances = listOf(
            EconomyMonthlyBalance(YearMonth.of(2027, 7), 80_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 8), 0, 20_000, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 9), 65_000, 0, 0),
            EconomyMonthlyBalance(october, 40_000, 0, 0),
        )
        val original = EconomyMovement(
            "aircon", EconomyMovementType.EXPENSE, 140_000, "home", october.atDay(1).toEpochDay(),
            origin = EconomyMovementOrigin.EXTRAORDINARY,
            effectiveDateEpochDay = LocalDate.of(2027, 10, 10).toEpochDay(),
        )
        val refund = EconomyMovement(
            "refund", EconomyMovementType.EXPENSE, 20_000, "home", october.atDay(1).toEpochDay(),
            origin = EconomyMovementOrigin.EXTRAORDINARY,
            refundOfMovementId = original.id,
            effectiveDateEpochDay = LocalDate.of(2027, 10, 14).toEpochDay(),
        )

        assertEquals(985_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, october, currentDate, balances, listOf(original)))
        assertEquals(1_005_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, october, currentDate, balances, listOf(original, refund)))
        assertEquals(40_000L, EconomyCalculations.totals(listOf(original, refund, EconomyMovement("income-oct", EconomyMovementType.INCOME, 40_000, "income", october.atDay(1).toEpochDay()))).liquidityCents)
        assertEquals(-120_000L, EconomyCalculations.extraordinaryDeltaCents(listOf(original, refund), reference, currentDate))
    }

    @Test
    fun accumulatedSavingsRecalculatesRetroactiveOrdinaryChangesAndMonthRollover() {
        val reference = YearMonth.of(2027, 7)
        val current = YearMonth.of(2027, 10)
        val balances = listOf(
            EconomyMonthlyBalance(YearMonth.of(2027, 7), 80_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 8), 0, 20_000, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 9), 65_000, 0, 0),
            EconomyMonthlyBalance(YearMonth.of(2027, 10), 40_000, 0, 0),
        )
        val extraordinary = listOf(
            EconomyMovement("aircon", EconomyMovementType.EXPENSE, 140_000, "home", current.atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = LocalDate.of(2027, 10, 10).toEpochDay()),
            EconomyMovement("refund", EconomyMovementType.EXPENSE, 20_000, "home", current.atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "aircon", effectiveDateEpochDay = LocalDate.of(2027, 10, 14).toEpochDay()),
        )
        val retroactiveJuly = balances.map { if (it.month == reference) it.copy(expenseCents = 25_000) else it }

        assertEquals(1_005_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, current, LocalDate.of(2027, 10, 15), balances, extraordinary))
        assertEquals(980_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, current, LocalDate.of(2027, 10, 15), retroactiveJuly, extraordinary))
        assertEquals(1_020_000L, EconomyCalculations.accumulatedSavings(1_000_000L, reference, current.plusMonths(1), LocalDate.of(2027, 11, 1), retroactiveJuly, extraordinary))
    }

    @Test
    fun extraordinaryRefundsRespectReferenceDateFutureDateAndOriginalAmount() {
        val reference = YearMonth.of(2027, 7)
        val currentDate = LocalDate.of(2027, 10, 15)
        val oldExpense = EconomyMovement("old", EconomyMovementType.EXPENSE, 10_000, "home", YearMonth.of(2027, 6).atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = LocalDate.of(2027, 6, 20).toEpochDay())
        val beforeReferenceRefund = EconomyMovement("old-return", EconomyMovementType.EXPENSE, 3_000, "home", YearMonth.of(2027, 6).atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "old", effectiveDateEpochDay = LocalDate.of(2027, 6, 25).toEpochDay())
        val afterReferenceRefund = EconomyMovement("later-return", EconomyMovementType.EXPENSE, 2_000, "home", YearMonth.of(2027, 8).atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "old", effectiveDateEpochDay = LocalDate.of(2027, 8, 1).toEpochDay())
        val futureExpense = EconomyMovement("future", EconomyMovementType.EXPENSE, 50_000, "home", YearMonth.of(2027, 10).atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = LocalDate.of(2027, 11, 1).toEpochDay())
        val oversizedRefund = EconomyMovement("over-return", EconomyMovementType.EXPENSE, 20_000, "home", YearMonth.of(2027, 9).atDay(1).toEpochDay(), origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "old", effectiveDateEpochDay = LocalDate.of(2027, 9, 1).toEpochDay())

        assertEquals(7_000L, EconomyCalculations.extraordinaryDeltaCents(listOf(oldExpense, beforeReferenceRefund, afterReferenceRefund, futureExpense, oversizedRefund), reference, currentDate))
    }

    @Test
    fun extraordinaryMovementsNeverEnterOrdinaryTotalsOrCategoryExpenses() {
        val movements = listOf(
            EconomyMovement("ordinary", EconomyMovementType.EXPENSE, 1_000, "home", 1),
            EconomyMovement("extra", EconomyMovementType.EXPENSE, 8_000, "home", 1, origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = 1),
            EconomyMovement("refund", EconomyMovementType.EXPENSE, 1_000, "home", 1, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "extra", effectiveDateEpochDay = 1),
        )
        val totals = EconomyCalculations.totals(movements)
        assertEquals(1_000L, totals.expenseCents)
        assertEquals(0L, totals.incomeCents)
    }

    @Test
    fun refundValidationPreventsOverRefundAndLocksUnsafeOriginalEditsOrDeletion() {
        val purchaseDate = LocalDate.of(2027, 10, 10)
        val original = EconomyMovement(
            "purchase", EconomyMovementType.EXPENSE, 100_000, "home", YearMonth.of(2027, 10).atDay(1).toEpochDay(),
            origin = EconomyMovementOrigin.EXTRAORDINARY,
            effectiveDateEpochDay = purchaseDate.toEpochDay(),
        )
        assertTrue(EconomyCalculations.canAcceptExtraordinaryRefund(original, 30_000, purchaseDate.plusDays(2).toEpochDay(), 0))
        assertTrue(!EconomyCalculations.canAcceptExtraordinaryRefund(original, 80_000, purchaseDate.plusDays(2).toEpochDay(), 30_000))
        assertTrue(EconomyCalculations.canAcceptExtraordinaryRefund(original, 50_000, purchaseDate.plusDays(2).toEpochDay(), 60_000, 70_000))
        assertTrue(EconomyCalculations.canAcceptExtraordinaryRefund(original, 60_000, purchaseDate.plusDays(2).toEpochDay(), 60_000, 70_000))
        assertTrue(!EconomyCalculations.canAcceptExtraordinaryRefund(original, 80_000, purchaseDate.plusDays(2).toEpochDay(), 60_000, 70_000))
        assertTrue(!EconomyCalculations.canAcceptExtraordinaryRefund(original, 1_000, purchaseDate.minusDays(1).toEpochDay(), 0))
        assertTrue(!EconomyCalculations.canEditExtraordinaryExpenseWithRefunds(EconomyMovementOrigin.ORDINARY, EconomyMovementType.EXPENSE, 100_000, purchaseDate.toEpochDay(), 30_000, purchaseDate.plusDays(1).toEpochDay()))
        assertTrue(!EconomyCalculations.canEditExtraordinaryExpenseWithRefunds(EconomyMovementOrigin.EXTRAORDINARY, EconomyMovementType.EXPENSE, 20_000, purchaseDate.toEpochDay(), 30_000, purchaseDate.plusDays(1).toEpochDay()))
        assertTrue(!EconomyCalculations.canEditExtraordinaryExpenseWithRefunds(EconomyMovementOrigin.EXTRAORDINARY, EconomyMovementType.EXPENSE, 100_000, purchaseDate.plusDays(2).toEpochDay(), 30_000, purchaseDate.plusDays(1).toEpochDay()))
        assertTrue(!EconomyCalculations.canDeleteMovement(original, 1))
        assertTrue(EconomyCalculations.canDeleteMovement(original, 0))
        assertTrue(!EconomyCalculations.canDeleteMovement(original.copy(origin = EconomyMovementOrigin.ORDINARY), 1))
    }

    @Test
    fun concurrentRefundsRemainCappedAreDiagnosedAndCanBeCorrected() {
        val originalDate = LocalDate.of(2027, 10, 1)
        val original = EconomyMovement(
            "expense", EconomyMovementType.EXPENSE, 100_000, "home", YearMonth.of(2027, 10).atDay(1).toEpochDay(),
            origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = originalDate.toEpochDay(),
        )
        val refundA = EconomyMovement("refund-a", EconomyMovementType.EXPENSE, 60_000, "home", original.dateEpochDay, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = original.id, effectiveDateEpochDay = originalDate.plusDays(2).toEpochDay())
        val refundB = EconomyMovement("refund-b", EconomyMovementType.EXPENSE, 70_000, "home", original.dateEpochDay, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = original.id, effectiveDateEpochDay = originalDate.plusDays(3).toEpochDay())
        val reference = YearMonth.of(2027, 10)
        val today = LocalDate.of(2027, 10, 31)
        val movements = listOf(original, refundA, refundB)

        val forwardContributions = EconomyCalculations.extraordinaryContributions(movements, reference, today)
        val reverseContributions = EconomyCalculations.extraordinaryContributions(movements.reversed(), reference, today)
        val diagnostic = EconomyCalculations.refundDiagnostics(movements, forwardContributions).single()
        assertEquals(forwardContributions, reverseContributions)
        assertEquals(100_000L, listOf(refundA, refundB).sumOf { forwardContributions[it.id] ?: 0L })
        assertEquals(EconomyRefundIssue.OVER_REFUNDED, diagnostic.issue)
        assertEquals(130_000L, diagnostic.registeredRefundCents)
        assertEquals(100_000L, diagnostic.appliedRefundCents)
        assertEquals(30_000L, diagnostic.excessCents)

        val partlyCorrected = movements.map { if (it.id == refundB.id) it.copy(amountCents = 50_000) else it }
        val remainingIssue = EconomyCalculations.refundDiagnostics(
            partlyCorrected,
            EconomyCalculations.extraordinaryContributions(partlyCorrected, reference, today),
        ).single()
        assertEquals(10_000L, remainingIssue.excessCents)

        val corrected = partlyCorrected.map { if (it.id == refundB.id) it.copy(amountCents = 40_000) else it }
        val correctedContributions = EconomyCalculations.extraordinaryContributions(corrected, reference, today)
        assertTrue(EconomyCalculations.refundDiagnostics(corrected, correctedContributions).isEmpty())
        assertEquals(100_000L, corrected.filter { it.refundOfMovementId != null }.sumOf { it.amountCents })
        assertEquals(100_000L, corrected.filter { it.refundOfMovementId != null }.sumOf { correctedContributions[it.id] ?: 0L })
    }

    @Test
    fun missingOriginalIsPendingButKnownDeletedOrReclassifiedOriginalIsInvalid() {
        val refund = EconomyMovement("refund", EconomyMovementType.EXPENSE, 20_000, "home", 1, origin = EconomyMovementOrigin.EXTRAORDINARY, refundOfMovementId = "parent", effectiveDateEpochDay = 2)
        assertEquals(EconomyRefundIssue.PENDING_ORIGINAL, EconomyCalculations.refundDiagnostics(listOf(refund)).single().issue)
        val ordinaryParent = EconomyMovement("parent", EconomyMovementType.EXPENSE, 30_000, "home", 1)
        assertEquals(EconomyRefundIssue.ORIGINAL_NOT_VALID, EconomyCalculations.refundDiagnostics(listOf(ordinaryParent, refund)).single().issue)
        val earlierRefund = refund.copy(effectiveDateEpochDay = 0)
        val extraordinaryParent = ordinaryParent.copy(origin = EconomyMovementOrigin.EXTRAORDINARY, effectiveDateEpochDay = 1)
        assertEquals(EconomyRefundIssue.REFUND_BEFORE_ORIGINAL, EconomyCalculations.refundDiagnostics(listOf(extraordinaryParent, earlierRefund)).single().issue)
    }

    @Test
    fun historicalExpenseRequiresAnExplicitEffectiveDateWhenConvertedToExtraordinary() {
        val today = LocalDate.of(2027, 10, 15)
        val october = YearMonth.of(2027, 10)
        val july = YearMonth.of(2027, 7)

        assertEquals(today, defaultExtraordinaryEffectiveDate(null, true, october, october, today))
        assertNull(defaultExtraordinaryEffectiveDate(null, false, july, october, today))
        assertNull(defaultExtraordinaryEffectiveDate(null, true, july, october, today))
        assertEquals(
            LocalDate.of(2027, 7, 21),
            defaultExtraordinaryEffectiveDate(LocalDate.of(2027, 7, 21).toEpochDay(), false, july, october, today),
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
