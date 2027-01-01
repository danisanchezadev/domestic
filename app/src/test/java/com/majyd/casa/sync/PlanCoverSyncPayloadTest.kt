package com.majyd.casa.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlanCoverSyncPayloadTest {
    @Test
    fun coverMetadataAndCropRoundTrip() {
        val payload = PlanSyncPayload(
            kind = "plan",
            id = "plan-id",
            householdId = "home-id",
            deleted = false,
            createdAt = 1,
            updatedAt = 2,
            version = 3,
            updatedByDevice = "device-id",
            coverAttachmentSpecified = true,
            coverAttachmentId = "a0f3cb41-5658-4e8d-a5fc-f47bb957aa12",
            coverDisplayName = "Carátula del plan.jpg",
            coverMimeType = "image/jpeg",
            coverByteSize = 4000,
            coverSha256 = "a".repeat(64),
            coverCropScale = 1.8f,
            coverCropOffsetX = 0.1f,
            coverCropOffsetY = -0.1f,
        )

        val decoded = PlanSyncPayloadCodec.decode(PlanSyncPayloadCodec.encode(payload))

        assertEquals(payload, decoded)
    }

    @Test
    fun legacyPayloadDefaultsToUnspecifiedCover() {
        val decoded = PlanSyncPayloadCodec.decode(
            """{"kind":"plan","id":"plan-id","householdId":"home-id","deleted":false,"createdAt":1,"updatedAt":2,"version":3,"updatedByDevice":"device-id"}""",
        )

        val payload = checkNotNull(decoded)
        assertFalse(payload.coverAttachmentSpecified)
        assertEquals(null, payload.coverAttachmentId)
    }
}
