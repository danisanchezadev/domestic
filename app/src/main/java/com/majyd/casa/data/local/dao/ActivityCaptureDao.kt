package com.majyd.casa.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.majyd.casa.data.local.entities.ActivityCaptureCountRow
import com.majyd.casa.data.local.entities.ActivityCaptureStoredRow
import com.majyd.casa.data.local.entities.PlanActivityCaptureEntity
import com.majyd.casa.data.local.entities.TripActivityCaptureEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityCaptureDao {
    @Query("SELECT (SELECT COUNT(*) FROM plan_activities WHERE id = :activityId) + (SELECT COUNT(*) FROM trip_activities WHERE id = :activityId) > 0")
    suspend fun activityIdExists(activityId: String): Boolean

    @Query("SELECT p.householdId FROM plan_activities a JOIN plans p ON p.id = a.planId WHERE a.id = :activityId AND a.deleted = 0 AND p.deleted = 0 LIMIT 1")
    suspend fun activePlanActivityHousehold(activityId: String): String?

    @Query("SELECT t.householdId FROM trip_activities a JOIN trips t ON t.id = a.tripId WHERE a.id = :activityId AND a.deleted = 0 AND t.deleted = 0 LIMIT 1")
    suspend fun activeTripActivityHousehold(activityId: String): String?

    @Query("SELECT * FROM plan_activity_captures WHERE id = :id LIMIT 1")
    suspend fun getPlanCapture(id: String): PlanActivityCaptureEntity?

    @Query("SELECT * FROM trip_activity_captures WHERE id = :id LIMIT 1")
    suspend fun getTripCapture(id: String): TripActivityCaptureEntity?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM plan_activity_captures WHERE activityId = :activityId AND deleted = 0")
    suspend fun nextPlanPosition(activityId: String): Int

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM trip_activity_captures WHERE activityId = :activityId AND deleted = 0")
    suspend fun nextTripPosition(activityId: String): Int

    @Query("SELECT c.id, c.activityId, c.attachmentId, c.thumbnailAttachmentId, c.position, c.createdAt, c.updatedAt, c.version, c.updatedByDevice, " +
        "a.id AS original_id, a.householdId AS original_householdId, a.displayName AS original_displayName, a.mimeType AS original_mimeType, a.byteSize AS original_byteSize, a.sha256 AS original_sha256, a.localReference AS original_localReference, a.createdAt AS original_createdAt, a.deleted AS original_deleted, a.cleanupPending AS original_cleanupPending, " +
        "m.id AS thumbnail_id, m.householdId AS thumbnail_householdId, m.displayName AS thumbnail_displayName, m.mimeType AS thumbnail_mimeType, m.byteSize AS thumbnail_byteSize, m.sha256 AS thumbnail_sha256, m.localReference AS thumbnail_localReference, m.createdAt AS thumbnail_createdAt, m.deleted AS thumbnail_deleted, m.cleanupPending AS thumbnail_cleanupPending " +
        "FROM plan_activity_captures c JOIN plan_activities x ON x.id = c.activityId JOIN plans p ON p.id = x.planId JOIN trip_attachments a ON a.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId " +
        "WHERE c.activityId = :activityId AND p.householdId = :householdId AND x.deleted = 0 AND p.deleted = 0 AND c.deleted = 0 AND a.householdId = :householdId AND m.householdId = :householdId AND a.deleted = 0 AND m.deleted = 0 AND a.cleanupPending = 0 AND m.cleanupPending = 0 ORDER BY c.position, c.createdAt, c.id")
    fun observePlanCaptures(activityId: String, householdId: String): Flow<List<ActivityCaptureStoredRow>>

    @Query("SELECT c.id, c.activityId, c.attachmentId, c.thumbnailAttachmentId, c.position, c.createdAt, c.updatedAt, c.version, c.updatedByDevice, " +
        "a.id AS original_id, a.householdId AS original_householdId, a.displayName AS original_displayName, a.mimeType AS original_mimeType, a.byteSize AS original_byteSize, a.sha256 AS original_sha256, a.localReference AS original_localReference, a.createdAt AS original_createdAt, a.deleted AS original_deleted, a.cleanupPending AS original_cleanupPending, " +
        "m.id AS thumbnail_id, m.householdId AS thumbnail_householdId, m.displayName AS thumbnail_displayName, m.mimeType AS thumbnail_mimeType, m.byteSize AS thumbnail_byteSize, m.sha256 AS thumbnail_sha256, m.localReference AS thumbnail_localReference, m.createdAt AS thumbnail_createdAt, m.deleted AS thumbnail_deleted, m.cleanupPending AS thumbnail_cleanupPending " +
        "FROM trip_activity_captures c JOIN trip_activities x ON x.id = c.activityId JOIN trips t ON t.id = x.tripId JOIN trip_attachments a ON a.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId " +
        "WHERE c.activityId = :activityId AND t.householdId = :householdId AND x.deleted = 0 AND t.deleted = 0 AND c.deleted = 0 AND a.householdId = :householdId AND m.householdId = :householdId AND a.deleted = 0 AND m.deleted = 0 AND a.cleanupPending = 0 AND m.cleanupPending = 0 ORDER BY c.position, c.createdAt, c.id")
    fun observeTripCaptures(activityId: String, householdId: String): Flow<List<ActivityCaptureStoredRow>>

    @Query("SELECT c.id, c.activityId, c.attachmentId, c.thumbnailAttachmentId, c.position, c.createdAt, c.updatedAt, c.version, c.updatedByDevice, " +
        "a.id AS original_id, a.householdId AS original_householdId, a.displayName AS original_displayName, a.mimeType AS original_mimeType, a.byteSize AS original_byteSize, a.sha256 AS original_sha256, a.localReference AS original_localReference, a.createdAt AS original_createdAt, a.deleted AS original_deleted, a.cleanupPending AS original_cleanupPending, " +
        "m.id AS thumbnail_id, m.householdId AS thumbnail_householdId, m.displayName AS thumbnail_displayName, m.mimeType AS thumbnail_mimeType, m.byteSize AS thumbnail_byteSize, m.sha256 AS thumbnail_sha256, m.localReference AS thumbnail_localReference, m.createdAt AS thumbnail_createdAt, m.deleted AS thumbnail_deleted, m.cleanupPending AS thumbnail_cleanupPending " +
        "FROM plan_activity_captures c JOIN plan_activities x ON x.id = c.activityId JOIN plans p ON p.id = x.planId JOIN trip_attachments a ON a.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId " +
        "WHERE c.id = :captureId AND c.activityId = :activityId AND p.householdId = :householdId AND x.deleted = 0 AND p.deleted = 0 AND c.deleted = 0 AND a.householdId = :householdId AND m.householdId = :householdId AND a.deleted = 0 AND m.deleted = 0 AND a.cleanupPending = 0 AND m.cleanupPending = 0 LIMIT 1")
    suspend fun getPlanCaptureFiles(captureId: String, activityId: String, householdId: String): ActivityCaptureStoredRow?

    @Query("SELECT c.id, c.activityId, c.attachmentId, c.thumbnailAttachmentId, c.position, c.createdAt, c.updatedAt, c.version, c.updatedByDevice, " +
        "a.id AS original_id, a.householdId AS original_householdId, a.displayName AS original_displayName, a.mimeType AS original_mimeType, a.byteSize AS original_byteSize, a.sha256 AS original_sha256, a.localReference AS original_localReference, a.createdAt AS original_createdAt, a.deleted AS original_deleted, a.cleanupPending AS original_cleanupPending, " +
        "m.id AS thumbnail_id, m.householdId AS thumbnail_householdId, m.displayName AS thumbnail_displayName, m.mimeType AS thumbnail_mimeType, m.byteSize AS thumbnail_byteSize, m.sha256 AS thumbnail_sha256, m.localReference AS thumbnail_localReference, m.createdAt AS thumbnail_createdAt, m.deleted AS thumbnail_deleted, m.cleanupPending AS thumbnail_cleanupPending " +
        "FROM trip_activity_captures c JOIN trip_activities x ON x.id = c.activityId JOIN trips t ON t.id = x.tripId JOIN trip_attachments a ON a.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId " +
        "WHERE c.id = :captureId AND c.activityId = :activityId AND t.householdId = :householdId AND x.deleted = 0 AND t.deleted = 0 AND c.deleted = 0 AND a.householdId = :householdId AND m.householdId = :householdId AND a.deleted = 0 AND m.deleted = 0 AND a.cleanupPending = 0 AND m.cleanupPending = 0 LIMIT 1")
    suspend fun getTripCaptureFiles(captureId: String, activityId: String, householdId: String): ActivityCaptureStoredRow?

    @Query("SELECT * FROM plan_activity_captures WHERE activityId = :activityId AND deleted = 0 ORDER BY position, createdAt, id")
    suspend fun activePlanCaptures(activityId: String): List<PlanActivityCaptureEntity>

    @Query("SELECT c.* FROM plan_activity_captures c JOIN plan_activities a ON a.id = c.activityId WHERE a.planId = :planId AND c.deleted = 0")
    suspend fun activePlanCapturesForPlan(planId: String): List<PlanActivityCaptureEntity>

    @Query("SELECT * FROM trip_activity_captures WHERE activityId = :activityId AND deleted = 0 ORDER BY position, createdAt, id")
    suspend fun activeTripCaptures(activityId: String): List<TripActivityCaptureEntity>

    @Query("SELECT c.* FROM trip_activity_captures c JOIN trip_activities a ON a.id = c.activityId WHERE a.tripId = :tripId AND c.deleted = 0")
    suspend fun activeTripCapturesForTrip(tripId: String): List<TripActivityCaptureEntity>

    @Query("SELECT 'PLAN' AS ownerType, c.activityId AS activityId, COUNT(*) AS count FROM plan_activity_captures c JOIN plan_activities a ON a.id = c.activityId JOIN plans p ON p.id = a.planId JOIN trip_attachments f ON f.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId WHERE p.householdId = :householdId AND p.deleted = 0 AND a.deleted = 0 AND c.deleted = 0 AND f.householdId = :householdId AND f.deleted = 0 AND f.cleanupPending = 0 AND m.householdId = :householdId AND m.deleted = 0 AND m.cleanupPending = 0 GROUP BY c.activityId " +
        "UNION ALL SELECT 'TRIP' AS ownerType, c.activityId AS activityId, COUNT(*) AS count FROM trip_activity_captures c JOIN trip_activities a ON a.id = c.activityId JOIN trips t ON t.id = a.tripId JOIN trip_attachments f ON f.id = c.attachmentId JOIN trip_attachments m ON m.id = c.thumbnailAttachmentId WHERE t.householdId = :householdId AND t.deleted = 0 AND a.deleted = 0 AND c.deleted = 0 AND f.householdId = :householdId AND f.deleted = 0 AND f.cleanupPending = 0 AND m.householdId = :householdId AND m.deleted = 0 AND m.cleanupPending = 0 GROUP BY c.activityId")
    fun observeCounts(householdId: String): Flow<List<ActivityCaptureCountRow>>

    @Upsert suspend fun upsertPlanCapture(capture: PlanActivityCaptureEntity)
    @Upsert suspend fun upsertTripCapture(capture: TripActivityCaptureEntity)
}
