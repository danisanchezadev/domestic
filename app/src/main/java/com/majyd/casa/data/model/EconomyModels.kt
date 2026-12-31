package com.majyd.casa.data.model

import java.time.YearMonth

enum class EconomyMovementType { INCOME, EXPENSE, INVESTMENT }
enum class EconomyMovementOrigin { ORDINARY, EXTRAORDINARY }
enum class EconomyRefundIssue { PENDING_ORIGINAL, OVER_REFUNDED, ORIGINAL_NOT_VALID, REFUND_BEFORE_ORIGINAL }

data class EconomyRefundDiagnostic(
    val originalId: String,
    val issue: EconomyRefundIssue,
    val refundIds: List<String>,
    val originalAmountCents: Long? = null,
    val registeredRefundCents: Long,
    val appliedRefundCents: Long? = null,
    val excessCents: Long = 0L,
)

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
    val origin: EconomyMovementOrigin = EconomyMovementOrigin.ORDINARY,
    val refundOfMovementId: String? = null,
    val effectiveDateEpochDay: Long? = null,
    val concept: String = "",
    val tripId: String? = null,
    val tripServiceId: String? = null,
    val tripNameSnapshot: String? = null,
    val tripServiceTitleSnapshot: String? = null,
    val tripOriginalAmountMinor: Long? = null,
    val tripOriginalCurrencyCode: String? = null,
    val legacyTripExpenseId: String? = null,
    val legacyServicePaidMinor: Long = 0L,
    val createdAt: Long = 0L,
)

fun EconomyMovement.effectiveDateEpochDayOrAccountingDate(): Long = effectiveDateEpochDay ?: dateEpochDay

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
    fun canAcceptExtraordinaryRefund(
        original: EconomyMovement,
        amountCents: Long,
        effectiveDateEpochDay: Long,
        alreadyRefundedCents: Long,
        currentlyEditedRefundCents: Long? = null,
    ): Boolean {
        if (amountCents <= 0L || original.type != EconomyMovementType.EXPENSE ||
            original.origin != EconomyMovementOrigin.EXTRAORDINARY || original.refundOfMovementId != null || original.deleted ||
            effectiveDateEpochDay < original.effectiveDateEpochDayOrAccountingDate() || alreadyRefundedCents < 0L
        ) return false

        val editedAmount = currentlyEditedRefundCents ?: return alreadyRefundedCents <= original.amountCents &&
            amountCents <= original.amountCents - alreadyRefundedCents
        if (editedAmount <= 0L) return false

        val wasAlreadyOverRefunded = alreadyRefundedCents > original.amountCents ||
            editedAmount > original.amountCents - alreadyRefundedCents
        return if (wasAlreadyOverRefunded) {
            amountCents <= editedAmount
        } else {
            amountCents <= original.amountCents - alreadyRefundedCents
        }
    }

    fun canEditExtraordinaryExpenseWithRefunds(
        origin: EconomyMovementOrigin,
        type: EconomyMovementType,
        amountCents: Long,
        effectiveDateEpochDay: Long,
        refundedCents: Long,
        earliestRefundEpochDay: Long,
    ): Boolean = origin == EconomyMovementOrigin.EXTRAORDINARY && type == EconomyMovementType.EXPENSE &&
        amountCents >= refundedCents && effectiveDateEpochDay <= earliestRefundEpochDay

    fun canDeleteMovement(movement: EconomyMovement, activeRefundCount: Int): Boolean =
        !(movement.refundOfMovementId == null && activeRefundCount > 0)

    fun refundDiagnostics(
        movements: Iterable<EconomyMovement>,
        appliedContributions: Map<String, Long>? = null,
    ): List<EconomyRefundDiagnostic> {
        val all = movements.toList()
        val active = all.filterNot { it.deleted }
        val byId = all.associateBy { it.id }
        return active.asSequence()
            .filter { it.refundOfMovementId != null }
            .groupBy { it.refundOfMovementId!! }
            .mapNotNull { (originalId, refunds) ->
                val registered = refunds.sumOf { it.amountCents }
                val original = byId[originalId]
                when {
                    original == null -> EconomyRefundDiagnostic(
                        originalId, EconomyRefundIssue.PENDING_ORIGINAL, refunds.map { it.id },
                        registeredRefundCents = registered,
                    )
                    original.deleted || original.origin != EconomyMovementOrigin.EXTRAORDINARY || original.refundOfMovementId != null || original.type != EconomyMovementType.EXPENSE -> EconomyRefundDiagnostic(
                        originalId, EconomyRefundIssue.ORIGINAL_NOT_VALID, refunds.map { it.id }, original.amountCents,
                        registered, appliedContributions?.let { values -> refunds.sumOf { values[it.id] ?: 0L } },
                    )
                    registered > original.amountCents -> EconomyRefundDiagnostic(
                        originalId, EconomyRefundIssue.OVER_REFUNDED, refunds.map { it.id }, original.amountCents,
                        registered, appliedContributions?.let { values -> refunds.sumOf { values[it.id] ?: 0L } },
                        registered - original.amountCents,
                    )
                    refunds.any { it.effectiveDateEpochDayOrAccountingDate() < original.effectiveDateEpochDayOrAccountingDate() } -> EconomyRefundDiagnostic(
                        originalId, EconomyRefundIssue.REFUND_BEFORE_ORIGINAL, refunds.map { it.id }, original.amountCents,
                        registered, appliedContributions?.let { values -> refunds.sumOf { values[it.id] ?: 0L } },
                    )
                    else -> null
                }
            }
            .sortedBy { it.originalId }
    }

    fun totals(movements: Iterable<EconomyMovement>): EconomyTotals = EconomyTotals(
        incomeCents = movements.filter { isOrdinary(it) && it.type == EconomyMovementType.INCOME }.sumOf { it.amountCents },
        expenseCents = movements.filter { isOrdinary(it) && it.type == EconomyMovementType.EXPENSE }.sumOf { it.amountCents },
        investmentCents = movements.filter { isOrdinary(it) && it.type == EconomyMovementType.INVESTMENT }.sumOf { it.amountCents },
    )

    fun isOrdinary(movement: EconomyMovement): Boolean =
        movement.origin == EconomyMovementOrigin.ORDINARY && movement.refundOfMovementId == null

    fun extraordinaryDeltaCents(
        movements: Iterable<EconomyMovement>,
        referenceMonth: YearMonth,
        currentDate: java.time.LocalDate,
    ): Long = extraordinaryContributions(movements, referenceMonth, currentDate).values.sum()

    /** Net effective amount for a complete extraordinary-movement history, independent of savings period. */
    fun extraordinaryNetExpenseCents(movements: Iterable<EconomyMovement>): Long = -extraordinaryContributions(
        movements,
        YearMonth.of(1, 1),
        java.time.LocalDate.of(9999, 12, 31),
    ).values.sum()

    fun extraordinaryContributions(
        movements: Iterable<EconomyMovement>,
        referenceMonth: YearMonth,
        currentDate: java.time.LocalDate,
    ): Map<String, Long> {
        val active = movements.filter { !it.deleted && it.origin == EconomyMovementOrigin.EXTRAORDINARY }
        val byId = active.associateBy { it.id }
        val start = referenceMonth.atDay(1).toEpochDay()
        val end = currentDate.toEpochDay()
        val contributions = linkedMapOf<String, Long>()
        active.filter {
            it.refundOfMovementId == null && it.type == EconomyMovementType.EXPENSE &&
                it.effectiveDateEpochDayOrAccountingDate() in start..end
        }.forEach { contributions[it.id] = -it.amountCents }
        val refundGroups = active.asSequence()
            .filter { it.refundOfMovementId != null }
            .groupBy { it.refundOfMovementId }
            .values
        refundGroups.forEach parentLoop@{ linkedRefunds ->
                val original = byId[linkedRefunds.first().refundOfMovementId]
                    ?.takeIf { it.refundOfMovementId == null && it.type == EconomyMovementType.EXPENSE }
                    ?: return@parentLoop
                var remainingCents = original.amountCents
                linkedRefunds.sortedWith(compareBy<EconomyMovement> { it.effectiveDateEpochDayOrAccountingDate() }.thenBy { it.id }).forEach refundLoop@{ refund ->
                    val effectiveDay = refund.effectiveDateEpochDayOrAccountingDate()
                    if (effectiveDay < original.effectiveDateEpochDayOrAccountingDate() || effectiveDay > end) return@refundLoop
                    val appliedCents = minOf(refund.amountCents, remainingCents)
                    remainingCents -= appliedCents
                    if (effectiveDay >= start && appliedCents > 0L) contributions[refund.id] = appliedCents
                }
            }
        return contributions
    }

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

    fun accumulatedSavings(
        initialCents: Long,
        referenceMonth: YearMonth,
        currentMonth: YearMonth,
        currentDate: java.time.LocalDate,
        monthlyBalances: Iterable<EconomyMonthlyBalance>,
        extraordinaryMovements: Iterable<EconomyMovement>,
    ): Long = accumulatedSavings(initialCents, referenceMonth, currentMonth, monthlyBalances) +
        extraordinaryDeltaCents(extraordinaryMovements, referenceMonth, currentDate)

    fun accumulatedSavings(
        initialCents: Long,
        referenceMonth: YearMonth,
        currentMonth: YearMonth,
        monthlyBalances: Iterable<EconomyMonthlyBalance>,
        extraordinaryContributions: Map<String, Long>,
    ): Long = accumulatedSavings(initialCents, referenceMonth, currentMonth, monthlyBalances) + extraordinaryContributions.values.sum()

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
