package com.majyd.casa.data.repository

import android.net.Uri
import com.majyd.casa.data.model.ActivityCaptureCount
import com.majyd.casa.data.model.ActivityCaptureActivityType
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.ActivityCaptureCommit
import com.majyd.casa.data.model.ActivityCaptureDraft
import com.majyd.casa.data.model.ActivityCaptureFileResult
import com.majyd.casa.data.model.ActivityCaptureItem
import com.majyd.casa.data.model.ActivityCaptureOwner
import kotlinx.coroutines.flow.Flow

/** Local infrastructure for ticket/reservation images. Binary synchronization is intentionally deferred to PLA06-C. */
interface ActivityCaptureRepository {
    suspend fun stage(uri: Uri, displayName: String, mimeType: String): ActivityCaptureDraft
    suspend fun discard(draft: ActivityCaptureDraft)
    fun observe(owner: ActivityCaptureOwner): Flow<List<ActivityCaptureItem>>
    fun observeCounts(): Flow<List<ActivityCaptureCount>>
    suspend fun add(owner: ActivityCaptureOwner, drafts: List<ActivityCaptureDraft>): Boolean
    suspend fun <T> commitActivity(
        type: ActivityCaptureActivityType,
        existingActivityId: String?,
        changes: ActivityCaptureChanges?,
        saveActivity: suspend (activityId: String) -> T,
        activityWasSaved: (T) -> Boolean,
    ): ActivityCaptureCommit<T>
    suspend fun replace(owner: ActivityCaptureOwner, current: ActivityCaptureItem, draft: ActivityCaptureDraft): Boolean
    suspend fun delete(owner: ActivityCaptureOwner, current: ActivityCaptureItem): Boolean
    suspend fun openOriginal(owner: ActivityCaptureOwner, captureId: String): ActivityCaptureFileResult
    suspend fun openThumbnail(owner: ActivityCaptureOwner, captureId: String): ActivityCaptureFileResult
}
