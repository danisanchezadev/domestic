package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripItem
import org.junit.Assert.assertEquals
import org.junit.Test

class TripEditorConflictTest {
    @Test
    fun untouchedFieldsAndCoverTakeTheLatestRemoteValues() {
        val base = trip("base-city", cover = "cover-old", start = 10, end = 12)
        val latest = trip("remote-city", cover = "cover-new", start = 20, end = 22, participants = setOf("remote-person"))
        val merged = reconcileTripEditorDraft(latest, snapshot(base))

        assertEquals("remote-city", merged.destination)
        assertEquals(20L, merged.startDate)
        assertEquals(22L, merged.endDate)
        assertEquals(setOf("remote-person"), merged.participantIds)
        assertEquals("cover-new", merged.coverAttachmentId)
        assertEquals(TripCoverEditIntent.UNMODIFIED, merged.coverIntent())
    }

    @Test
    fun onlyEditedTripFieldsAreKeptAndOtherFieldsTakeLatest() {
        val base = trip("base-city", start = 10, end = 12, participants = setOf("person-a"))
        val latest = trip("remote-city", start = 20, end = 22, participants = setOf("person-b"))
        val edited = snapshot(base).copy(destination = "my-city", startDate = 11)
        val merged = reconcileTripEditorDraft(latest, edited)

        assertEquals("my-city", merged.destination)
        assertEquals(11L, merged.startDate)
        assertEquals(22L, merged.endDate)
        assertEquals(setOf("person-b"), merged.participantIds)
    }

    @Test
    fun addedAndReplacedCoversRetainDraftWithoutRevertingRemoteCover() {
        val addedBase = trip("city")
        val latestWithRemote = trip("remote-city", cover = "remote-cover")
        val added = snapshot(addedBase).copy(pendingCoverDraftId = "draft-added")
        val replacedBase = trip("city", cover = "base-cover")
        val replaced = snapshot(replacedBase).copy(pendingCoverDraftId = "draft-replacement")

        val mergedAdded = reconcileTripEditorDraft(latestWithRemote, added)
        val mergedReplaced = reconcileTripEditorDraft(latestWithRemote, replaced)

        assertEquals(TripCoverEditIntent.ADDED, added.coverIntent())
        assertEquals(TripCoverEditIntent.REPLACED, replaced.coverIntent())
        assertEquals("remote-cover", mergedAdded.coverAttachmentId)
        assertEquals("draft-added", mergedAdded.pendingCoverDraftId)
        assertEquals("draft-replacement", mergedReplaced.pendingCoverDraftId)
    }

    @Test
    fun deliberatelyRemovedCoverStaysRemovedAfterConflictReload() {
        val base = trip("city", cover = "old-cover")
        val latest = trip("remote-city", cover = "remote-cover")
        val removed = snapshot(base).copy(coverAttachmentId = null)

        val merged = reconcileTripEditorDraft(latest, removed)

        assertEquals(TripCoverEditIntent.REMOVED, removed.coverIntent())
        assertEquals(null, merged.coverAttachmentId)
        assertEquals(1f, merged.cropScale)
        assertEquals(0f, merged.cropOffsetX)
        assertEquals(0f, merged.cropOffsetY)
    }

    @Test
    fun cropIntentKeepsUserTransformButUsesLatestCoverReference() {
        val base = trip("city", cover = "same-local-cover")
        val latest = trip("remote-city", cover = "same-local-cover", scale = 2f, x = .5f)
        val cropEdited = snapshot(base).copy(cropScale = 1.8f, cropOffsetX = -.25f)

        val merged = reconcileTripEditorDraft(latest, cropEdited)

        assertEquals(TripCoverEditIntent.CROP_CHANGED, cropEdited.coverIntent())
        assertEquals(latest.coverAttachmentId, merged.coverAttachmentId)
        assertEquals(1.8f, merged.cropScale)
        assertEquals(-.25f, merged.cropOffsetX)
    }

    private fun snapshot(base: TripItem) = TripEditorDraftSnapshot(
        baseTrip = base,
        destination = base.destination,
        startDate = base.startDate,
        endDate = base.endDate,
        participantIds = base.participantIds,
        coverAttachmentId = base.coverAttachmentId,
        pendingCoverDraftId = null,
        cropScale = base.coverCropScale,
        cropOffsetX = base.coverCropOffsetX,
        cropOffsetY = base.coverCropOffsetY,
    )

    private fun trip(
        destination: String,
        cover: String? = null,
        start: Long? = null,
        end: Long? = null,
        participants: Set<String> = emptySet(),
        scale: Float = 1f,
        x: Float = 0f,
    ) = TripItem("trip-id", "trip-name", destination, start, end, participants, "", cover, scale, x, 0f, 4L)
}
