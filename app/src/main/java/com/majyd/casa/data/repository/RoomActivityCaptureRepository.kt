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
import com.majyd.casa.data.model.ActivityCaptureActivityType
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.ActivityCaptureCommit
import com.majyd.casa.data.model.ActivityCaptureReplacement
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
        val files = listOf(draft.original, draft.thumbnail)
        store.withAttachmentLocks(files.map { it.localPath }) {
            for (file in files) {
                if (tripDao.countAnyAttachmentReferences(file.id) == 0) store.deleteUnderAttachmentLock(file.localPath)
            }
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
        if (drafts.isEmpty()) return true
        if (!isValidDraftSet(drafts) || !verifyDraftFiles(drafts)) return false
        val device = deviceManager.ensureDevice()
        val fileRefs = drafts.flatMap { listOf(it.original.localPath, it.thumbnail.localPath) }
        return store.withAttachmentLocks(fileRefs) {
            if (!verifyDraftFiles(drafts)) return@withAttachmentLocks false
            try {
                database.withTransaction {
                    val householdId = activeOwnerHousehold(owner)
                    if (householdId == null || householdId != device.householdId) abort(ActivityCaptureCommit.Reason.OWNER_UNAVAILABLE)

                    val statuses = drafts.map { draft ->
                        val existing = getCapture(owner, draft.id)
                        val otherDomainCollision = when (owner) {
                            is ActivityCaptureOwner.Plan -> captureDao.getTripCapture(draft.id)
                            is ActivityCaptureOwner.Trip -> captureDao.getPlanCapture(draft.id)
                        }
                        if (otherDomainCollision != null) abort(ActivityCaptureCommit.Reason.CONFLICT)
                        if (existing != null) {
                            if (existing.deleted || existing.activityId != owner.activityId ||
                                existing.attachmentId != draft.original.id || existing.thumbnailAttachmentId != draft.thumbnail.id ||
                                !existingFilesMatch(draft, householdId)
                            ) abort(ActivityCaptureCommit.Reason.CONFLICT)
                            DraftStatus.AlreadySaved
                        } else {
                            if (!isUnregistered(draft.original) || !isUnregistered(draft.thumbnail)) {
                                abort(ActivityCaptureCommit.Reason.INVALID_CAPTURES)
                            }
                            DraftStatus.New
                        }
                    }
                    var position = when (owner) {
                        is ActivityCaptureOwner.Plan -> captureDao.nextPlanPosition(owner.activityId)
                        is ActivityCaptureOwner.Trip -> captureDao.nextTripPosition(owner.activityId)
                    }
                    for ((draft, status) in drafts.zip(statuses)) {
                        if (status == DraftStatus.AlreadySaved) continue
                        saveFile(draft.original, householdId)
                        saveFile(draft.thumbnail, householdId)
                        val now = System.currentTimeMillis()
                        when (owner) {
                            is ActivityCaptureOwner.Plan -> captureDao.upsertPlanCapture(
                                PlanActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                                    position++, false, now, now, 1L, device.deviceId),
                            )
                            is ActivityCaptureOwner.Trip -> captureDao.upsertTripCapture(
                                TripActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                                    position++, false, now, now, 1L, device.deviceId),
                            )
                        }
                    }
                    true
                }
            } catch (_: CaptureTransactionAbort) {
                false
            }
        }
    }

    override suspend fun <T> commitActivity(
        type: ActivityCaptureActivityType,
        existingActivityId: String?,
        changes: ActivityCaptureChanges?,
        saveActivity: suspend (activityId: String) -> T,
        activityWasSaved: (T) -> Boolean,
    ): ActivityCaptureCommit<T> {
        val drafts = changes?.let { it.added + it.replaced.map(ActivityCaptureReplacement::draft) }.orEmpty()
        if (changes != null && !isValidChangeSet(changes) || !isValidDraftSet(drafts) || !verifyDraftFiles(drafts)) {
            return ActivityCaptureCommit.Rejected(ActivityCaptureCommit.Reason.INVALID_CAPTURES, existingActivityId, null)
        }
        val device = deviceManager.ensureDevice()
        val targetId = existingActivityId ?: UUID.randomUUID().toString()
        val owner = when (type) {
            ActivityCaptureActivityType.PLAN -> ActivityCaptureOwner.Plan(targetId)
            ActivityCaptureActivityType.TRIP -> ActivityCaptureOwner.Trip(targetId)
        }
        val fileRefs = drafts.flatMap { listOf(it.original.localPath, it.thumbnail.localPath) }
        return store.withAttachmentLocks(fileRefs) {
            if (!verifyDraftFiles(drafts)) {
                return@withAttachmentLocks ActivityCaptureCommit.Rejected(
                    ActivityCaptureCommit.Reason.INVALID_CAPTURES, targetId, null,
                )
            }
            var cleanupIds: List<String> = emptyList()
            try {
                val activityResult = database.withTransaction {
                    if (existingActivityId == null && captureDao.activityIdExists(targetId)) {
                        abort(ActivityCaptureCommit.Reason.CONFLICT, targetId)
                    }
                    if (changes != null && existingActivityId != null) {
                        val householdId = activeOwnerHousehold(owner)
                        if (householdId == null || householdId != device.householdId) {
                            abort(ActivityCaptureCommit.Reason.OWNER_UNAVAILABLE, targetId)
                        }
                        validateChangeSetInTransaction(owner, changes)
                    }
                    if (changes != null) {
                        if (existingActivityId == null &&
                            (changes.retained.isNotEmpty() || changes.replaced.isNotEmpty() || changes.removed.isNotEmpty())
                        ) abort(ActivityCaptureCommit.Reason.CONFLICT, targetId)
                        validateNewDraftsInTransaction(owner, drafts)
                    }

                    val result = saveActivity(targetId)
                    if (!activityWasSaved(result)) {
                        abort(ActivityCaptureCommit.Reason.ACTIVITY_REJECTED, targetId, result)
                    }

                    if (changes != null) {
                        val householdId = activeOwnerHousehold(owner)
                        if (householdId == null || householdId != device.householdId) {
                            abort(ActivityCaptureCommit.Reason.OWNER_UNAVAILABLE, targetId, result)
                        }
                        cleanupIds = applyChangeSetInTransaction(owner, changes, householdId, device.deviceId)
                    }
                    result
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { cleanupFiles(cleanupIds) }
                ActivityCaptureCommit.Committed(targetId, activityResult)
            } catch (abort: CaptureTransactionAbort) {
                @Suppress("UNCHECKED_CAST")
                ActivityCaptureCommit.Rejected(
                    abort.reason,
                    abort.activityId ?: targetId,
                    abort.activityResult as T?,
                )
            }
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

    private suspend fun validateChangeSetInTransaction(owner: ActivityCaptureOwner, changes: ActivityCaptureChanges) {
        val current = activeRows(owner)
        val expected = changes.retained + changes.replaced.map { it.current } + changes.removed
        val expectedIds = expected.map { it.id }
        if (expectedIds.size != expectedIds.toSet().size || expectedIds.toSet() != current.map { it.id }.toSet()) {
            abort(ActivityCaptureCommit.Reason.CONFLICT, owner.activityId)
        }
        val currentById = current.associateBy { it.id }
        for (reference in expected) {
            val row = currentById[reference.id]
            if (row == null || row.deleted || row.version != reference.expectedVersion) {
                abort(ActivityCaptureCommit.Reason.CONFLICT, owner.activityId)
            }
        }
    }

    private suspend fun applyChangeSetInTransaction(
        owner: ActivityCaptureOwner,
        changes: ActivityCaptureChanges,
        householdId: String,
        deviceId: String,
    ): List<String> {
        validateChangeSetInTransaction(owner, changes)
        val drafts = changes.added + changes.replaced.map { it.draft }
        validateNewDraftsInTransaction(owner, drafts)

        for (draft in drafts) {
            saveFile(draft.original, householdId)
            saveFile(draft.thumbnail, householdId)
        }

        val now = System.currentTimeMillis()
        var nextPosition = when (owner) {
            is ActivityCaptureOwner.Plan -> captureDao.nextPlanPosition(owner.activityId)
            is ActivityCaptureOwner.Trip -> captureDao.nextTripPosition(owner.activityId)
        }
        for (draft in changes.added) {
            when (owner) {
                is ActivityCaptureOwner.Plan -> captureDao.upsertPlanCapture(
                    PlanActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                        nextPosition++, false, now, now, 1L, deviceId),
                )
                is ActivityCaptureOwner.Trip -> captureDao.upsertTripCapture(
                    TripActivityCaptureEntity(draft.id, owner.activityId, draft.original.id, draft.thumbnail.id,
                        nextPosition++, false, now, now, 1L, deviceId),
                )
            }
        }

        val oldFileIds = mutableListOf<String>()
        for (replacement in changes.replaced) {
            val current = getCapture(owner, replacement.current.id)
            if (current == null || current.deleted || current.version != replacement.current.expectedVersion) {
                abort(ActivityCaptureCommit.Reason.CONFLICT, owner.activityId)
            }
            oldFileIds += current.attachmentId
            oldFileIds += current.thumbnailAttachmentId
            when (current) {
                is CaptureState.Plan -> captureDao.upsertPlanCapture(current.entity.copy(
                    attachmentId = replacement.draft.original.id,
                    thumbnailAttachmentId = replacement.draft.thumbnail.id,
                    updatedAt = now,
                    version = current.version + 1L,
                    updatedByDevice = deviceId,
                ))
                is CaptureState.Trip -> captureDao.upsertTripCapture(current.entity.copy(
                    attachmentId = replacement.draft.original.id,
                    thumbnailAttachmentId = replacement.draft.thumbnail.id,
                    updatedAt = now,
                    version = current.version + 1L,
                    updatedByDevice = deviceId,
                ))
            }
        }

        for (removed in changes.removed) {
            val current = getCapture(owner, removed.id)
            if (current == null || current.deleted || current.version != removed.expectedVersion) {
                abort(ActivityCaptureCommit.Reason.CONFLICT, owner.activityId)
            }
            oldFileIds += current.attachmentId
            oldFileIds += current.thumbnailAttachmentId
            when (current) {
                is CaptureState.Plan -> captureDao.upsertPlanCapture(current.entity.copy(
                    deleted = true, updatedAt = now, version = current.version + 1L, updatedByDevice = deviceId,
                ))
                is CaptureState.Trip -> captureDao.upsertTripCapture(current.entity.copy(
                    deleted = true, updatedAt = now, version = current.version + 1L, updatedByDevice = deviceId,
                ))
            }
        }
        return oldFileIds.distinct().filter { tripDao.countActiveAttachmentReferences(it) == 0 }
            .onEach { tripDao.markAttachmentCleanupPending(it) }
    }

    private suspend fun validateNewDraftsInTransaction(owner: ActivityCaptureOwner, drafts: List<ActivityCaptureDraft>) {
        for (draft in drafts) {
            val collision = when (owner) {
                is ActivityCaptureOwner.Plan -> captureDao.getPlanCapture(draft.id) ?: captureDao.getTripCapture(draft.id)
                is ActivityCaptureOwner.Trip -> captureDao.getTripCapture(draft.id) ?: captureDao.getPlanCapture(draft.id)
            }
            if (collision != null || !isUnregistered(draft.original) || !isUnregistered(draft.thumbnail)) {
                abort(ActivityCaptureCommit.Reason.INVALID_CAPTURES, owner.activityId)
            }
        }
    }

    private fun isValidChangeSet(changes: ActivityCaptureChanges): Boolean {
        val references = changes.retained + changes.replaced.map { it.current } + changes.removed
        if (references.any { it.id.isBlank() || it.expectedVersion < 1L }) return false
        if (references.map { it.id }.toSet().size != references.size) return false
        val drafts = changes.added + changes.replaced.map { it.draft }
        return isValidDraftSet(drafts)
    }

    private fun isValidDraftSet(drafts: List<ActivityCaptureDraft>): Boolean {
        if (drafts.map { it.id }.toSet().size != drafts.size) return false
        val files = drafts.flatMap { listOf(it.original, it.thumbnail) }
        if (files.map { it.id }.toSet().size != files.size) return false
        return drafts.all { draft ->
            isUuid(draft.id) && isValidStoredImage(draft.original) && isValidStoredImage(draft.thumbnail) &&
                draft.thumbnail.mimeType.equals("image/png", ignoreCase = true)
        }
    }

    private fun isValidStoredImage(file: StoredTripAttachment): Boolean =
        isUuid(file.id) && file.localPath == file.id && file.mimeType.lowercase().substringBefore(';').startsWith("image/") &&
            file.byteSize > 0L && file.sha256.matches(Regex("[0-9a-fA-F]{64}"))

    private fun isUuid(value: String): Boolean = try {
        UUID.fromString(value).toString().equals(value, ignoreCase = true)
    } catch (_: IllegalArgumentException) {
        false
    }

    private suspend fun verifyDraftFiles(drafts: List<ActivityCaptureDraft>): Boolean {
        for (draft in drafts) {
            try {
                if (!store.verifyIntegrity(draft.original.localPath, draft.original.byteSize, draft.original.sha256) ||
                    !store.verifyIntegrity(draft.thumbnail.localPath, draft.thumbnail.byteSize, draft.thumbnail.sha256)
                ) return false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return false
            }
        }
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

    private suspend fun existingFilesMatch(draft: ActivityCaptureDraft, householdId: String): Boolean {
        val original = tripDao.getAttachment(draft.original.id) ?: return false
        val thumbnail = tripDao.getAttachment(draft.thumbnail.id) ?: return false
        return original.householdId == householdId && thumbnail.householdId == householdId &&
            !original.deleted && !thumbnail.deleted && !original.cleanupPending && !thumbnail.cleanupPending &&
            original.localReference == draft.original.localPath && original.byteSize == draft.original.byteSize &&
            original.sha256.equals(draft.original.sha256, ignoreCase = true) && original.mimeType == draft.original.mimeType &&
            thumbnail.localReference == draft.thumbnail.localPath && thumbnail.byteSize == draft.thumbnail.byteSize &&
            thumbnail.sha256.equals(draft.thumbnail.sha256, ignoreCase = true) && thumbnail.mimeType == draft.thumbnail.mimeType
    }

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

    private fun abort(
        reason: ActivityCaptureCommit.Reason,
        activityId: String? = null,
        activityResult: Any? = null,
    ): Nothing = throw CaptureTransactionAbort(reason, activityId, activityResult)

    private enum class DraftStatus { New, AlreadySaved }

    private class CaptureTransactionAbort(
        val reason: ActivityCaptureCommit.Reason,
        val activityId: String?,
        val activityResult: Any?,
    ) : RuntimeException()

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
