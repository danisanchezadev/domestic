package com.majyd.casa.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.majyd.casa.data.files.StoredTripAttachment
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.local.dao.ActivityCaptureDao
import com.majyd.casa.data.local.dao.TripDao
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.ActivityCaptureStoredRow
import com.majyd.casa.data.local.entities.PlanActivityCaptureEntity
import com.majyd.casa.data.local.entities.TripActivityCaptureEntity
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import com.majyd.casa.data.model.ActivityCaptureCount
import com.majyd.casa.data.model.ActivityCaptureDraft
import com.majyd.casa.data.model.ActivityCaptureFileResult
import com.majyd.casa.data.model.ActivityCaptureItem
import com.majyd.casa.data.model.ActivityCaptureOwner
import com.majyd.casa.sync.DeviceManager
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class RoomActivityCaptureRepository @Inject constructor(
    private val database: CasaDatabase,
    private val captureDao: ActivityCaptureDao,
    private val tripDao: TripDao,
    private val deviceManager: DeviceManager,
    private val store: TripAttachmentStore,
) : ActivityCaptureRepository {

    override suspend fun stage(uri: Uri, displayName: String, mimeType: String): ActivityCaptureDraft {
        require(mimeType.lowercase().substringBefore(';').trim().startsWith("image/")) {
            "Las capturas de entradas deben ser imágenes."
        }
        val original = store.importUri(uri, displayName, mimeType)
        try {
            val thumbnail = store.createCaptureThumbnail(original)
            return ActivityCaptureDraft(UUID.randomUUID().toString(), original, thumbnail)
        } catch (cancelled: CancellationException) {
            runCatching { store.delete(original.localPath) }
            throw cancelled
        } catch (error: Exception) {
            runCatching { store.delete(original.localPath) }
            throw error
        }
    }

    override suspend fun discard(draft: ActivityCaptureDraft) {
        for (file in listOf(draft.original, draft.thumbnail)) {
            if (tripDao.countAnyAttachmentReferences(file.id) == 0) store.delete(file.localPath)
        }
    }

    override fun observe(owner: ActivityCaptureOwner): Flow<List<ActivityCaptureItem>> = deviceManager.observeDevice().flatMapLatest { device ->
        if (device == null) flowOf(emptyList()) else when (owner) {
            is ActivityCaptureOwner.Plan -> captureDao.observePlanCaptures(owner.activityId, device.householdId)
            is ActivityCaptureOwner.Trip -> captureDao.observeTripCaptures(owner.activityId, device.householdId)
        }.map { rows -> rows.map { it.toItem(owner) } }
    }

    override fun observeCounts(): Flow<List<ActivityCaptureCount>> = deviceManager.observeDevice().flatMapLatest { device ->
        if (device == null) flowOf(emptyList()) else captureDao.observeCounts(device.householdId).map { rows ->
            rows.mapNotNull { row ->
                val owner = when (row.ownerType) {
                    PLAN_OWNER -> ActivityCaptureOwner.Plan(row.activityId)
                    TRIP_OWNER -> ActivityCaptureOwner.Trip(row.activityId)
                    else -> null
                }
                owner?.let { ActivityCaptureCount(it, row.count) }
            }
        }
    }

    override suspend fun add(owner: ActivityCaptureOwner, drafts: List<ActivityCaptureDraft>): Boolean {
        require(drafts.map { it.id }.toSet().size == drafts.size) { "La selección contiene una captura repetida." }
        if (drafts.isEmpty()) return true
        val device = deviceManager.ensureDevice()
        return database.withTransaction {
            val householdId = activeOwnerHousehold(owner) ?: return@withTransaction false
            if (householdId != device.householdId) return@withTransaction false
            for (draft in drafts) {
                val existing = getCapture(owner, draft.id)
                if (existing != null) {
                    if (existing.deleted || existing.activityId != owner.activityId ||
                        existing.attachmentId != draft.original.id || existing.thumbnailAttachmentId != draft.thumbnail.id
                    ) return@withTransaction false
                    continue
                }
                if (!isUnregistered(draft.original) || !isUnregistered(draft.thumbnail)) return@withTransaction false
                saveFile(draft.original, householdId)
                saveFile(draft.thumbnail, householdId)
                val now = System.currentTimeMillis()
                when (owner) {
                    is ActivityCaptureOwner.Plan -> captureDao.upsertPlanCapture(
                        PlanActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                            captureDao.nextPlanPosition(owner.activityId), false, now, now, 1L, device.deviceId),
                    )
                    is ActivityCaptureOwner.Trip -> captureDao.upsertTripCapture(
                        TripActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                            captureDao.nextTripPosition(owner.activityId), false, now, now, 1L, device.deviceId),
                    )
                }
            }
            true
        }
    }

    override suspend fun replace(owner: ActivityCaptureOwner, current: ActivityCaptureItem, draft: ActivityCaptureDraft): Boolean {
        require(current.owner == owner) { "La captura no pertenece a esta actividad." }
        val device = deviceManager.ensureDevice()
        val oldFiles = database.withTransaction {
            if (activeOwnerHousehold(owner) != device.householdId) return@withTransaction null
            val row = getCapture(owner, current.id) ?: return@withTransaction null
            if (row.deleted || row.activityId != owner.activityId || row.version != current.version ||
                !isUnregistered(draft.original) || !isUnregistered(draft.thumbnail)
            ) return@withTransaction null
            val householdId = device.householdId
            saveFile(draft.original, householdId)
            saveFile(draft.thumbnail, householdId)
            val updatedAt = System.currentTimeMillis()
            when (row) {
                is CaptureState.Plan -> captureDao.upsertPlanCapture(row.entity.copy(
                    attachmentId = draft.original.id, thumbnailAttachmentId = draft.thumbnail.id,
                    updatedAt = updatedAt, version = row.version + 1L, updatedByDevice = device.deviceId,
                ))
                is CaptureState.Trip -> captureDao.upsertTripCapture(row.entity.copy(
                    attachmentId = draft.original.id, thumbnailAttachmentId = draft.thumbnail.id,
                    updatedAt = updatedAt, version = row.version + 1L, updatedByDevice = device.deviceId,
                ))
            }
            listOf(row.attachmentId, row.thumbnailAttachmentId).distinct().filter { tripDao.countActiveAttachmentReferences(it) == 0 }
                .onEach { tripDao.markAttachmentCleanupPending(it) }
        } ?: return false
        cleanupFiles(oldFiles)
        return true
    }

    override suspend fun delete(owner: ActivityCaptureOwner, current: ActivityCaptureItem): Boolean {
        require(current.owner == owner) { "La captura no pertenece a esta actividad." }
        val device = deviceManager.ensureDevice()
        val oldFiles = database.withTransaction {
            if (activeOwnerHousehold(owner) != device.householdId) return@withTransaction null
            val row = getCapture(owner, current.id) ?: return@withTransaction null
            if (row.deleted || row.activityId != owner.activityId || row.version != current.version) return@withTransaction null
            val now = System.currentTimeMillis()
            when (row) {
                is CaptureState.Plan -> captureDao.upsertPlanCapture(row.entity.copy(deleted = true, updatedAt = now, version = row.version + 1L, updatedByDevice = device.deviceId))
                is CaptureState.Trip -> captureDao.upsertTripCapture(row.entity.copy(deleted = true, updatedAt = now, version = row.version + 1L, updatedByDevice = device.deviceId))
            }
            listOf(row.attachmentId, row.thumbnailAttachmentId).distinct().filter { tripDao.countActiveAttachmentReferences(it) == 0 }
                .onEach { tripDao.markAttachmentCleanupPending(it) }
        } ?: return false
        cleanupFiles(oldFiles)
        return true
    }

    override suspend fun openOriginal(owner: ActivityCaptureOwner, captureId: String): ActivityCaptureFileResult = open(owner, captureId, thumbnail = false)

    override suspend fun openThumbnail(owner: ActivityCaptureOwner, captureId: String): ActivityCaptureFileResult = open(owner, captureId, thumbnail = true)

    /** Called inside the parent's Room transaction so removing an activity also tombstones its captures. */
    suspend fun tombstoneForActivity(owner: ActivityCaptureOwner, deviceId: String, now: Long): List<String> =
        tombstoneRows(activeRows(owner), deviceId, now)

    /** Called inside the parent's Room transaction so deleting a parent cannot orphan active captures. */
    suspend fun tombstoneForPlan(planId: String, deviceId: String, now: Long): List<String> =
        activePlanCaptures(planId).flatMap { row -> tombstoneRow(row, deviceId, now) }.distinct()

    suspend fun tombstoneForTrip(tripId: String, deviceId: String, now: Long): List<String> =
        activeTripCaptures(tripId).flatMap { row -> tombstoneRow(row, deviceId, now) }.distinct()

    suspend fun cleanupFiles(ids: List<String>) {
        for (id in ids.distinct()) {
            val attachment = tripDao.getAttachment(id) ?: continue
            if (!attachment.cleanupPending || tripDao.countActiveAttachmentReferences(id) != 0) continue
            try {
                store.delete(attachment.localReference)
                database.withTransaction {
                    tripDao.clearAttachmentCleanupPending(id)
                    tripDao.clearDocumentCleanupPending(id)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the durable cleanup marker for the next repository cleanup pass.
            }
        }
    }

    private suspend fun open(owner: ActivityCaptureOwner, captureId: String, thumbnail: Boolean): ActivityCaptureFileResult {
        val device = deviceManager.ensureDevice()
        val row = when (owner) {
            is ActivityCaptureOwner.Plan -> captureDao.getPlanCaptureFiles(captureId, owner.activityId, device.householdId)
            is ActivityCaptureOwner.Trip -> captureDao.getTripCaptureFiles(captureId, owner.activityId, device.householdId)
        } ?: return ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.NOT_FOUND)
        val file = if (thumbnail) row.thumbnail else row.original
        if (file.householdId != device.householdId) return ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.NOT_AUTHORIZED)
        return try {
            when {
                !store.exists(file.localReference) -> ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.MISSING)
                !store.verifyIntegrity(file.localReference, file.byteSize, file.sha256) -> ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.DAMAGED)
                else -> ActivityCaptureFileResult.Ready(store.contentUri(file.localReference))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.INVALID_REFERENCE)
        } catch (_: Exception) {
            ActivityCaptureFileResult.Failed(ActivityCaptureFileResult.Reason.READ_ERROR)
        }
    }

    private suspend fun activeOwnerHousehold(owner: ActivityCaptureOwner): String? = when (owner) {
        is ActivityCaptureOwner.Plan -> captureDao.activePlanActivityHousehold(owner.activityId)
        is ActivityCaptureOwner.Trip -> captureDao.activeTripActivityHousehold(owner.activityId)
    }

    private suspend fun isUnregistered(file: StoredTripAttachment): Boolean =
        tripDao.getAttachment(file.id) == null && tripDao.countAnyAttachmentReferences(file.id) == 0

    private suspend fun saveFile(file: StoredTripAttachment, householdId: String) {
        require(store.verifyIntegrity(file.localPath, file.byteSize, file.sha256)) { "El archivo de captura ya no está disponible o está dañado." }
        tripDao.upsertAttachment(
            TripAttachmentEntity(file.id, householdId, file.displayName, file.mimeType, file.byteSize,
                file.sha256, file.localPath, System.currentTimeMillis(), false, false),
        )
    }

    private suspend fun getCapture(owner: ActivityCaptureOwner, id: String): CaptureState? = when (owner) {
        is ActivityCaptureOwner.Plan -> captureDao.getPlanCapture(id)?.let(CaptureState::Plan)
        is ActivityCaptureOwner.Trip -> captureDao.getTripCapture(id)?.let(CaptureState::Trip)
    }

    private suspend fun activeRows(owner: ActivityCaptureOwner): List<CaptureState> = when (owner) {
        is ActivityCaptureOwner.Plan -> captureDao.activePlanCaptures(owner.activityId).map(CaptureState::Plan)
        is ActivityCaptureOwner.Trip -> captureDao.activeTripCaptures(owner.activityId).map(CaptureState::Trip)
    }

    private suspend fun activePlanCaptures(planId: String) = captureDao.activePlanCapturesForPlan(planId).map(CaptureState::Plan)
    private suspend fun activeTripCaptures(tripId: String) = captureDao.activeTripCapturesForTrip(tripId).map(CaptureState::Trip)

    private suspend fun tombstoneRows(rows: List<CaptureState>, deviceId: String, now: Long): List<String> =
        rows.flatMap { tombstoneRow(it, deviceId, now) }.distinct()

    private suspend fun tombstoneRow(row: CaptureState, deviceId: String, now: Long): List<String> {
        when (row) {
            is CaptureState.Plan -> captureDao.upsertPlanCapture(row.entity.copy(deleted = true, updatedAt = now, version = row.version + 1L, updatedByDevice = deviceId))
            is CaptureState.Trip -> captureDao.upsertTripCapture(row.entity.copy(deleted = true, updatedAt = now, version = row.version + 1L, updatedByDevice = deviceId))
        }
        return listOf(row.attachmentId, row.thumbnailAttachmentId).distinct().filter { tripDao.countActiveAttachmentReferences(it) == 0 }
            .onEach { tripDao.markAttachmentCleanupPending(it) }
    }

    private fun ActivityCaptureStoredRow.toItem(owner: ActivityCaptureOwner) = ActivityCaptureItem(
        id, owner, original.displayName, original.mimeType, original.byteSize, original.sha256,
        position, createdAt, version,
    )

    private sealed interface CaptureState {
        val id: String
        val activityId: String
        val attachmentId: String
        val thumbnailAttachmentId: String
        val version: Long
        val deleted: Boolean

        data class Plan(val entity: PlanActivityCaptureEntity) : CaptureState {
            override val id get() = entity.id
            override val activityId get() = entity.activityId
            override val attachmentId get() = entity.attachmentId
            override val thumbnailAttachmentId get() = entity.thumbnailAttachmentId
            override val version get() = entity.version
            override val deleted get() = entity.deleted
        }

        data class Trip(val entity: TripActivityCaptureEntity) : CaptureState {
            override val id get() = entity.id
            override val activityId get() = entity.activityId
            override val attachmentId get() = entity.attachmentId
            override val thumbnailAttachmentId get() = entity.thumbnailAttachmentId
            override val version get() = entity.version
            override val deleted get() = entity.deleted
        }
    }

    private companion object {
        const val PLAN_OWNER = "PLAN"
        const val TRIP_OWNER = "TRIP"
    }
}
