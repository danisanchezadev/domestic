package com.majyd.casa.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TravelEconomySyncPayloadTest {
    @Test
    fun movementTravelLinkAndCurrencyRoundTripWithoutLosingStableIds() {
        val payload = EconomyMovementSyncPayload(
            id = "movement-a", householdId = "home-a", type = "EXPENSE", amountCents = 4_720L,
            categoryId = "food", dateEpochDay = 20_000L, deleted = false, createdAt = 1L, updatedAt = 2L,
            version = 3L, updatedByDevice = "device-a", origin = "EXTRAORDINARY",
            classificationIncluded = true, effectiveDateEpochDay = 20_014L, concept = "Comida",
            travelLinkIncluded = true, tripId = "trip-a", tripServiceId = "service-a", tripNameSnapshot = "Dublín",
            tripOriginalAmountMinor = 4_000L, tripOriginalCurrencyCode = "GBP", legacyTripExpenseId = "old-expense-a",
            legacyServicePaidMinor = 2_000L,
        )

        val restored = EconomySyncPayloadCodec.decodeMovement(EconomySyncPayloadCodec.encode(payload))
        assertNotNull(restored)
        assertEquals(payload, restored)
    }

    @Test
    fun serviceFinancialCompatibilityFieldsRoundTrip() {
        val payload = TripSyncPayload(
            kind = "trip_service", id = "service-a", householdId = "home-a", tripId = "trip-a",
            title = "Hotel", deleted = false, createdAt = 1L, updatedAt = 2L, version = 4L, updatedByDevice = "device-a",
            serviceFinancialMetadataIncluded = true, serviceCancelled = true, legacyPaidReconciledMinor = 20_000L,
        )

        assertEquals(payload, TripSyncPayloadCodec.decode(TripSyncPayloadCodec.encode(payload)))
    }
}
