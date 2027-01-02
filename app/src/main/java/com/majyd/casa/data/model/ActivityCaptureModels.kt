package com.majyd.casa.data.model

import android.net.Uri

sealed interface ActivityCaptureOwner {
    val activityId: String

    data class Plan(override val activityId: String) : ActivityCaptureOwner
    data class Trip(override val activityId: String) : ActivityCaptureOwner
}

enum class ActivityCaptureActivityType { PLAN, TRIP }

data class ActivityCaptureRevision(val id: String, val expectedVersion: Long)

data class ActivityCaptureReplacement(
    val current: ActivityCaptureRevision,
    val draft: ActivityCaptureDraft,
)

/** Complete capture state intended by one activity-form save. */
data class ActivityCaptureChanges(
    val retained: List<ActivityCaptureRevision> = emptyList(),
    val added: List<ActivityCaptureDraft> = emptyList(),
    val replaced: List<ActivityCaptureReplacement> = emptyList(),
    val removed: List<ActivityCaptureRevision> = emptyList(),
)

sealed interface ActivityCaptureCommit<out T> {
    data class Committed<T>(val activityId: String, val activityResult: T) : ActivityCaptureCommit<T>
    data class Rejected<T>(val reason: Reason, val activityId: String?, val activityResult: T?) : ActivityCaptureCommit<T>

    enum class Reason { ACTIVITY_REJECTED, INVALID_CAPTURES, CONFLICT, OWNER_UNAVAILABLE }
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
