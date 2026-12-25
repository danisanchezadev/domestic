package com.majyd.casa.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomySettingsSyncPayloadTest {
    @Test
    fun legacyPayloadRemainsUnconfiguredAndIsDistinguishable() {
        val payload = EconomySyncPayloadCodec.decodeSettings(
            """{"householdId":"household-a","fiscalStartMonth":7,"currency":"EUR","targetCents":100,"minimumCents":50,"updatedAt":10,"version":2,"updatedByDevice":"device-a"}""",
        )

        assertTrue(payload != null)
        assertEquals(0L, payload?.initialSavingsCents)
        assertNull(payload?.savingsStartMonthKey)
        assertFalse(payload?.savingsConfigIncluded ?: true)
    }

    @Test
    fun configuredZeroSavingsRoundTripsAsConfigured() {
        val encoded = EconomySyncPayloadCodec.encode(
            EconomySettingsSyncPayload(
                householdId = "household-a",
                fiscalStartMonth = 7,
                currency = "EUR",
                updatedAt = 10,
                version = 3,
                updatedByDevice = "device-a",
                initialSavingsCents = 0,
                savingsStartMonthKey = "2027-07",
                savingsConfigIncluded = true,
            ),
        )
        val payload = EconomySyncPayloadCodec.decodeSettings(encoded)

        assertEquals("2027-07", payload?.savingsStartMonthKey)
        assertEquals(0L, payload?.initialSavingsCents)
        assertTrue(payload?.savingsConfigIncluded == true)
    }
}
