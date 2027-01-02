package com.majyd.casa.data.model

import android.net.Uri

sealed interface ActivityCaptureOwner {
    val activityId: String

    data class Plan(override val activityId: String) : ActivityCaptureOwner
    data class Trip(override val activityId: String) : ActivityCaptureOwner
}

class ActivityCaptureDraft internal constructor(
    val id: String,
    internal val original: com.majyd.casa.data.files.StoredTripAttachment,
    internal val thumbnail: com.majyd.casa.data.files.StoredTripAttachment,
)

data class ActivityCaptureItem(
    val id: String,
    val owner: ActivityCaptureOwner,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val position: Int,
    val createdAt: Long,
    val version: Long,
)

data class ActivityCaptureCount(
    val owner: ActivityCaptureOwner,
    val count: Int,
)

sealed interface ActivityCaptureFileResult {
    data class Ready(val uri: Uri) : ActivityCaptureFileResult
    data class Failed(val reason: Reason) : ActivityCaptureFileResult

    enum class Reason { NOT_FOUND, NOT_AUTHORIZED, MISSING, DAMAGED, INVALID_REFERENCE, READ_ERROR }
}
