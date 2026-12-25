package com.majyd.casa.data.model

import java.time.YearMonth

enum class EconomyMovementType { INCOME, EXPENSE, INVESTMENT }

data class EconomyCategory(
    val id: String,
    val type: EconomyMovementType,
    val name: String,
    val deleted: Boolean = false,
)

data class EconomyMovement(
    val id: String,
    val type: EconomyMovementType,
    val amountCents: Long,
    val categoryId: String,
    val dateEpochDay: Long,
    val deleted: Boolean = false,
)

data class EconomyMonthlyTarget(
    val monthKey: String,
    val targetCents: Long,
    val minimumCents: Long,
)

data class EconomySettings(
    val fiscalStartMonth: Int = 1,
    val currency: String = "EUR",
    val targetCents: Long = 0L,
    val minimumCents: Long = 0L,
    val initialSavingsCents: Long = 0L,
    val savingsStartMonth: YearMonth? = null,
)

data class EconomyMonthlyBalance(
    val month: YearMonth,
    val incomeCents: Long,
    val expenseCents: Long,
    val investmentCents: Long,
) {
    val balanceCents: Long get() = EconomyCalculations.monthlyBalance(incomeCents, expenseCents, investmentCents)
}

data class EconomyTotals(
    val incomeCents: Long,
    val expenseCents: Long,
    val investmentCents: Long,
) {
    val liquidityCents: Long get() = incomeCents - expenseCents - investmentCents
}

object EconomyCalculations {
    fun totals(movements: Iterable<EconomyMovement>): EconomyTotals = EconomyTotals(
        incomeCents = movements.filter { it.type == EconomyMovementType.INCOME }.sumOf { it.amountCents },
        expenseCents = movements.filter { it.type == EconomyMovementType.EXPENSE }.sumOf { it.amountCents },
        investmentCents = movements.filter { it.type == EconomyMovementType.INVESTMENT }.sumOf { it.amountCents },
    )

    fun marginToTarget(totals: EconomyTotals, targetCents: Long): Long = totals.liquidityCents - targetCents

    fun monthlyBalance(incomeCents: Long, expenseCents: Long, investmentCents: Long): Long =
        incomeCents - expenseCents - investmentCents

    fun accumulatedSavings(initialCents: Long, monthlyBalances: Iterable<Long>): Long =
        monthlyBalances.fold(initialCents) { total, month -> total + month }

    fun accumulatedSavings(
        initialCents: Long,
        referenceMonth: YearMonth,
        currentMonth: YearMonth,
        monthlyBalances: Iterable<EconomyMonthlyBalance>,
    ): Long = accumulatedSavings(
        initialCents,
        monthlyBalances.asSequence()
            .filter { it.month >= referenceMonth && it.month < currentMonth }
            .map { it.balanceCents }
            .asIterable(),
    )

    /** Logarithmic visual scale: unlike a percentage of income it keeps growing for larger deficits. */
    fun negativeLiquidityScale(balanceCents: Long): Float {
        if (balanceCents >= 0L) return 0f
        val magnitude = kotlin.math.abs(balanceCents).toDouble()
        val reference = 100_000.0
        return (kotlin.math.ln(1.0 + magnitude / 100.0) /
            (kotlin.math.ln(1.0 + magnitude / 100.0) + kotlin.math.ln(1.0 + reference / 100.0)))
            .toFloat()
            .coerceIn(0f, 0.99f)
    }
}

enum class EconomyBalanceStatus { TARGET, MINIMUM, POSITIVE, NEGATIVE }
