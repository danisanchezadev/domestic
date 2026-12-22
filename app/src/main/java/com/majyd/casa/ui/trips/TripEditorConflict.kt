package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripItem

internal enum class TripCoverEditIntent { UNMODIFIED, ADDED, REPLACED, CROP_CHANGED, REMOVED }

internal data class TripEditorDraftSnapshot(
    val baseTrip: TripItem,
    val destination: String,
    val startDate: Long?,
    val endDate: Long?,
    val participantIds: Set<String>,
    val coverAttachmentId: String?,
    val pendingCoverDraftId: String?,
    val cropScale: Float,
    val cropOffsetX: Float,
    val cropOffsetY: Float,
) {
    fun coverIntent(): TripCoverEditIntent = when {
        pendingCoverDraftId != null && baseTrip.coverAttachmentId == null -> TripCoverEditIntent.ADDED
        pendingCoverDraftId != null -> TripCoverEditIntent.REPLACED
        baseTrip.coverAttachmentId != null && coverAttachmentId == null -> TripCoverEditIntent.REMOVED
        cropScale != baseTrip.coverCropScale || cropOffsetX != baseTrip.coverCropOffsetX || cropOffsetY != baseTrip.coverCropOffsetY -> TripCoverEditIntent.CROP_CHANGED
        coverAttachmentId != baseTrip.coverAttachmentId -> if (coverAttachmentId == null) TripCoverEditIntent.REMOVED else TripCoverEditIntent.ADDED
        else -> TripCoverEditIntent.UNMODIFIED
    }
}

private data class ReconciledCoverDraft(
    val attachmentId: String?,
    val pendingDraftId: String?,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

internal fun reconcileTripEditorDraft(latest: TripItem, draft: TripEditorDraftSnapshot): TripEditorDraftSnapshot {
    val base = draft.baseTrip
    val coverIntent = draft.coverIntent()
    val latestDestination = latest.destination.ifBlank { latest.name }
    val cover = when (coverIntent) {
        TripCoverEditIntent.UNMODIFIED -> ReconciledCoverDraft(latest.coverAttachmentId, null, latest.coverCropScale, latest.coverCropOffsetX, latest.coverCropOffsetY)
        TripCoverEditIntent.ADDED, TripCoverEditIntent.REPLACED -> ReconciledCoverDraft(latest.coverAttachmentId, draft.pendingCoverDraftId, draft.cropScale, draft.cropOffsetX, draft.cropOffsetY)
        TripCoverEditIntent.CROP_CHANGED -> ReconciledCoverDraft(latest.coverAttachmentId, null, draft.cropScale, draft.cropOffsetX, draft.cropOffsetY)
        TripCoverEditIntent.REMOVED -> ReconciledCoverDraft(null, null, 1f, 0f, 0f)
    }
    return TripEditorDraftSnapshot(
        baseTrip = latest,
        destination = if (draft.destination != base.destination.ifBlank { base.name }) draft.destination else latestDestination,
        startDate = if (draft.startDate != base.startDate) draft.startDate else latest.startDate,
        endDate = if (draft.endDate != base.endDate) draft.endDate else latest.endDate,
        participantIds = if (draft.participantIds != base.participantIds) draft.participantIds else latest.participantIds,
        coverAttachmentId = cover.attachmentId,
        pendingCoverDraftId = cover.pendingDraftId,
        cropScale = cover.scale,
        cropOffsetX = cover.offsetX,
        cropOffsetY = cover.offsetY,
    )
}
