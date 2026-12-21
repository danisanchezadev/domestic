package com.majyd.casa

import com.majyd.casa.data.model.TripServiceLink
import com.majyd.casa.data.model.TripServiceRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripServiceRulesTest {
    @Test
    fun acceptsValidHttpAndHttpsLinksAndIsoCurrency() {
        assertTrue(
            TripServiceRules.hasValidStructure(
                title = "Reserva",
                currencyCode = "EUR",
                startDate = null,
                endDate = null,
                startMinutes = null,
                endMinutes = null,
                totalAmountMinor = null,
                paidAmountMinor = null,
                paymentDueDate = null,
                links = listOf(
                    TripServiceLink("1", "HTTP", "http://example.test/booking"),
                    TripServiceLink("2", "HTTPS", "https://example.test/booking"),
                ),
            ),
        )
    }

    @Test
    fun rejectsInvalidCurrencyAndNonWebLinkSchemes() {
        assertFalse(
            TripServiceRules.hasValidStructure(
                title = "Reserva", currencyCode = "ZZZ", startDate = null, endDate = null,
                startMinutes = null, endMinutes = null, totalAmountMinor = null,
                paidAmountMinor = null, paymentDueDate = null, links = emptyList(),
            ),
        )
        assertFalse(
            TripServiceRules.hasValidStructure(
                title = "Reserva", currencyCode = "EUR", startDate = null, endDate = null,
                startMinutes = null, endMinutes = null, totalAmountMinor = null,
                paidAmountMinor = null, paymentDueDate = null,
                links = listOf(TripServiceLink("x", "Llamada", "tel:+34123456789")),
            ),
        )
    }
}
