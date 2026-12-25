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
                service("flight", TripServiceType.FLIGHT, 38_000, 38_000),
                service("hotel", TripServiceType.HOTEL, 60_000, 20_000),
                service("activity", TripServiceType.TICKET, 10_000, 5_000),
            ),
            additionalExpenses = listOf(
                expense("food", 6_500), expense("transit", 2_500), expense("souvenir", 1_000),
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
        assertEquals(10_000L, result.servicesPaidKnownMinor)
        assertEquals(0L, result.pendingKnownMinor)
        assertEquals(35_000L, result.costTotalKnownMinor)
        assertEquals(1, result.unknownContractedServices)
        assertEquals(1, result.unknownPaidServices)
        assertEquals(2, result.unknownPendingServices)
        assertTrue(result.costTotalIncomplete)
        assertTrue(result.totalPaidIncomplete)
    }

    @Test
    fun differentCurrenciesRemainInSeparateSummariesWithoutConversion() {
        val result = TripCostCalculations.summarize(
            services = listOf(service("eur", TripServiceType.FLIGHT, 10_000, 0), service("gbp", TripServiceType.HOTEL, 3_000, 3_000, "GBP")),
            additionalExpenses = emptyList(),
        )
        assertEquals(setOf("EUR", "GBP"), result.keys)
        assertEquals(10_000L, result.getValue("EUR").costTotalKnownMinor)
        assertEquals(3_000L, result.getValue("GBP").costTotalKnownMinor)
    }

    @Test
    fun dublinAcceptanceScenarioShowsRegisteredTotalWithoutBudgetOrForecast() {
        val result = TripCostCalculations.summarize(
            services = listOf(
                service("flight", TripServiceType.FLIGHT, 52_200, 52_200),
                service("hotel", TripServiceType.HOTEL, 90_000, 90_000),
            ),
            additionalExpenses = listOf(
                expense("food", 32_000), expense("museums", 8_500),
                expense("transport", 6_000), expense("souvenirs", 4_500),
            ),
        ).getValue("EUR")

        assertEquals(142_200L, result.contractedKnownMinor)
        assertEquals(193_200L, result.costTotalKnownMinor)
        assertEquals(193_200L, result.totalPaidKnownMinor)
        assertEquals(0L, result.pendingKnownMinor)
        assertEquals(51_000L, result.additionalExpensesMinor)
    }

    private fun service(id: String, type: TripServiceType, total: Long?, paid: Long?, currency: String = "EUR") =
        TripServiceItem(id, "trip", type, id, currencyCode = currency, totalAmountMinor = total, paidAmountMinor = paid)

    private fun expense(id: String, amount: Long) = TripAdditionalExpenseItem(id, "trip", id, amount, "EUR", 20_000L)
}
