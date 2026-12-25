package com.majyd.casa.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripCostCalculationsTest {
    @Test
    fun registeredCostsDoNotDoubleCountServicePayments() {
        val result = TripCostCalculations.summarize(
            services = listOf(
                service("flight", TripServiceType.FLIGHT, 38_000, 0),
                service("hotel", TripServiceType.HOTEL, 60_000, 0),
                service("activity", TripServiceType.TICKET, 10_000, 0),
            ),
            additionalExpenses = emptyList(),
            travelMovements = listOf(
                servicePayment("flight-payment", "flight", 38_000),
                servicePayment("hotel-payment", "hotel", 20_000),
                servicePayment("activity-payment", "activity", 5_000),
                expenseMovement("food", 6_500), expenseMovement("transit", 2_500), expenseMovement("souvenir", 1_000),
            ),
        ).getValue("EUR")

        assertEquals(108_000L, result.contractedKnownMinor)
        assertEquals(63_000L, result.servicesPaidKnownMinor)
        assertEquals(45_000L, result.pendingKnownMinor)
        assertEquals(10_000L, result.additionalExpensesMinor)
        assertEquals(73_000L, result.totalPaidKnownMinor)
        assertEquals(118_000L, result.costTotalKnownMinor)
        assertFalse(result.costTotalIncomplete)
    }

    @Test
    fun unknownContractAndPaidValuesStayExplicitAndCostTotalIsPartialKnownMinimum() {
        val result = TripCostCalculations.summarize(
            services = listOf(
                service("unknown-total", TripServiceType.HOTEL, null, 10_000),
                service("unknown-paid", TripServiceType.FLIGHT, 25_000, null),
            ),
            additionalExpenses = emptyList(),
        ).getValue("EUR")

        assertEquals(25_000L, result.contractedKnownMinor)
        assertEquals(0L, result.servicesPaidKnownMinor)
        assertEquals(25_000L, result.pendingKnownMinor)
        assertEquals(25_000L, result.costTotalKnownMinor)
        assertEquals(1, result.unknownContractedServices)
        assertEquals(1, result.unknownPaidServices)
        assertEquals(2, result.unknownPendingServices)
        assertTrue(result.costTotalIncomplete)
        assertTrue(result.totalPaidIncomplete)
    }

    @Test
    fun differentCurrenciesRemainInSeparateSummariesWithoutConversion() {
        val result = TripCostCalculations.summarize(
            services = listOf(service("eur", TripServiceType.FLIGHT, 10_000, 0), service("gbp", TripServiceType.HOTEL, 3_000, 0, "GBP")),
            additionalExpenses = emptyList(),
            travelMovements = listOf(servicePayment("gbp-pay", "gbp", 3_000, "GBP", 4_000)),
        )
        assertEquals(setOf("EUR", "GBP"), result.keys)
        assertEquals(10_000L, result.getValue("EUR").costTotalKnownMinor)
        assertEquals(3_000L, result.getValue("GBP").costTotalKnownMinor)
    }

    @Test
    fun dublinAcceptanceScenarioShowsRegisteredTotalWithoutBudgetOrForecast() {
        val result = TripCostCalculations.summarize(
            services = listOf(
                service("flight", TripServiceType.FLIGHT, 52_200, 0),
                service("hotel", TripServiceType.HOTEL, 90_000, 0),
            ),
            additionalExpenses = emptyList(),
            travelMovements = listOf(
                servicePayment("flight-payment", "flight", 52_200), servicePayment("hotel-payment", "hotel", 90_000),
                expenseMovement("food", 32_000), expenseMovement("museums", 8_500),
                expenseMovement("transport", 6_000), expenseMovement("souvenirs", 4_500),
            ),
        ).getValue("EUR")

        assertEquals(142_200L, result.contractedKnownMinor)
        assertEquals(193_200L, result.costTotalKnownMinor)
        assertEquals(193_200L, result.totalPaidKnownMinor)
        assertEquals(0L, result.pendingKnownMinor)
        assertEquals(51_000L, result.additionalExpensesMinor)
    }

    @Test
    fun historicalAdditionalExpenseIsExcludedUntilExplicitlyLinkedToEconomyMovement() {
        val historical = expense("old-expense", 4_500)
        val notRegularized = TripCostCalculations.summarize(emptyList(), listOf(historical)).getValue("EUR")
        assertEquals(0L, notRegularized.costTotalKnownMinor)
        assertEquals(1, notRegularized.unlinkedHistoricalExpenses)
        assertTrue(notRegularized.costTotalIncomplete)

        val movement = expenseMovement("old-expense", 4_500).copy(legacyTripExpenseId = historical.id)
        val regularized = TripCostCalculations.summarize(emptyList(), listOf(historical), listOf(movement)).getValue("EUR")
        assertEquals(4_500L, regularized.costTotalKnownMinor)
        assertEquals(0, regularized.unlinkedHistoricalExpenses)
    }

    @Test
    fun historicalDeclaredPaymentReducesPendingWithoutBecomingAnEffectiveEconomyPayment() {
        val result = TripCostCalculations.summarize(
            services = listOf(service("hotel", TripServiceType.HOTEL, 90_000, 20_000)),
            additionalExpenses = emptyList(),
        ).getValue("EUR")

        assertEquals(0L, result.servicesPaidKnownMinor)
        assertEquals(70_000L, result.pendingKnownMinor)
        assertTrue(result.totalPaidIncomplete)
        assertEquals(1, result.unreconciledHistoricalServicePayments)
    }

    private fun service(id: String, type: TripServiceType, total: Long?, paid: Long?, currency: String = "EUR") =
        TripServiceItem(id, "trip", type, id, currencyCode = currency, totalAmountMinor = total, paidAmountMinor = paid)

    private fun expense(id: String, amount: Long) = TripAdditionalExpenseItem(id, "trip", id, amount, "EUR", 20_000L)

    private fun servicePayment(id: String, serviceId: String, sourceMinor: Long, currency: String = "EUR", eurCents: Long = sourceMinor) =
        EconomyMovement(id, EconomyMovementType.EXPENSE, eurCents, "cat", 20_000L, origin = EconomyMovementOrigin.EXTRAORDINARY,
            effectiveDateEpochDay = 20_000L, concept = id, tripId = "trip", tripServiceId = serviceId,
            tripOriginalAmountMinor = sourceMinor, tripOriginalCurrencyCode = currency)

    private fun expenseMovement(id: String, sourceMinor: Long, currency: String = "EUR", eurCents: Long = sourceMinor) =
        EconomyMovement(id, EconomyMovementType.EXPENSE, eurCents, "cat", 20_000L, origin = EconomyMovementOrigin.EXTRAORDINARY,
            effectiveDateEpochDay = 20_000L, concept = id, tripId = "trip", tripOriginalAmountMinor = sourceMinor,
            tripOriginalCurrencyCode = currency)
}
