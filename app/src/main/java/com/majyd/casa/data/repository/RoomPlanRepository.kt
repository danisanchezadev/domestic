package com.majyd.casa.data.repository

import androidx.room.withTransaction
import android.net.Uri
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import com.majyd.casa.data.model.TripCoverCropRules
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.PlanActivitySummary
import com.majyd.casa.data.model.PlanAgendaItem
import com.majyd.casa.data.model.ActivityCaptureActivityType
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.ActivityCaptureCommit
import com.majyd.casa.data.model.PlanRules
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.PlanSyncPayload
import com.majyd.casa.sync.PlanSyncPayloadCodec
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class RoomPlanRepository @Inject constructor(
    private val database: CasaDatabase,
    private val deviceManager: DeviceManager,
    private val operations: SyncOperationRepository,
    private val householdRepository: HouseholdRepository,
    private val attachmentStore: TripAttachmentStore,
    private val captureRepository: RoomActivityCaptureRepository,
) : PlanRepository {
    private val dao get() = database.planDao()
    private val json = Json
    override fun observePlans(): Flow<List<PlanItem>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList())
            else dao.observePlans(householdId).map { rows -> rows.map(::toItem) }
        }

    override fun observeAgendaPlans(): Flow<List<PlanAgendaItem>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList())
            else dao.observeAgendaPlans(householdId).map { rows ->
                rows.map { PlanAgendaItem(toItem(it.plan), it.firstActivityStartMinutes) }
            }
        }

    override fun observeActivities(planId: String): Flow<List<PlanActivityItem>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList())
            else dao.observeActivities(planId, householdId).map { rows ->
                rows.map { row ->
                    PlanActivityItem(
                        id = row.id,
                        planId = row.planId,
                        name = row.name,
                        type = row.type,
                        startMinutes = row.startMinutes,
                        endMinutes = row.endMinutes,
                        location = row.location,
                        latitude = row.latitude,
                        longitude = row.longitude,
                        notes = row.notes,
                        completed = row.completed,
                        version = row.version,
                        createdAt = row.createdAt,
                    )
                }
            }
        }

    override fun observePreparation(planId: String): Flow<List<PlanPreparationItem>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList())
            else dao.observePreparation(planId, householdId).map { rows ->
                rows.map { row -> PlanPreparationItem(row.id, row.planId, row.name, row.completed, row.version) }
            }
        }

    override fun observeActivitySummaries(): Flow<List<PlanActivitySummary>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList()) else dao.observeActivitySummaries(householdId)
        }

    override suspend fun savePlan(
        existing: PlanItem?,
        name: String,
        epochDay: Long,
        participantIds: Set<String>,
        departureMinutes: Int?,
        showInAgenda: Boolean,
        coverAttachmentId: String?,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float,
    ): PlanItem? {
        if (coverAttachmentId != null && coverAttachmentId != existing?.coverAttachmentId && !verifyCover(coverAttachmentId)) return null
        var oldCoverToClean: String? = null
        val saved = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val current = existing?.id?.let { dao.getPlan(it) }
        if (existing != null && (current == null || current.deleted || current.householdId != device.householdId || current.version != existing.version)) return@withTransaction null
        val activePeople = householdRepository.observeState().first().people.mapTo(mutableSetOf()) { it.id }
        val previousIds = current?.participantIdsJson?.let { raw -> runCatching { json.decodeFromString(ListSerializer(String.serializer()), raw).toSet() }.getOrDefault(emptySet()) }.orEmpty()
        if (
            name.isBlank() ||
            name.trim().length > PlanRules.NAME_LIMIT ||
            !PlanRules.isValidTime(departureMinutes) ||
            !PlanRules.isValidEpochDay(epochDay) ||
            cropScale !in TripCoverCropRules.MIN_SCALE..TripCoverCropRules.MAX_SCALE ||
            cropOffsetX !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET ||
            cropOffsetY !in -TripCoverCropRules.MAX_ABS_OFFSET..TripCoverCropRules.MAX_ABS_OFFSET ||
            participantIds.any { it !in activePeople && it !in previousIds }
        ) return@withTransaction null
        val cover = coverAttachmentId?.let { database.tripDao().getAttachment(it) }
        if (coverAttachmentId != null && (cover == null || cover.householdId != device.householdId || cover.deleted)) return@withTransaction null
        val now = System.currentTimeMillis()
        val row = PlanEntity(
            id = current?.id ?: UUID.randomUUID().toString(),
            householdId = device.householdId,
            name = name.trim(),
            dateEpochDay = epochDay,
            participantIdsJson = json.encodeToString(ListSerializer(String.serializer()), participantIds.sorted()),
            departureMinutes = departureMinutes,
            coverAttachmentId = coverAttachmentId,
            coverCropScale = cropScale,
            coverCropOffsetX = cropOffsetX,
            coverCropOffsetY = cropOffsetY,
            showInAgenda = showInAgenda,
            deleted = false,
            createdAt = current?.createdAt ?: now,
            updatedAt = now,
            version = (current?.version ?: 0) + 1,
            updatedByDevice = device.deviceId,
        )
        dao.upsertPlan(row)
        val oldCover = current?.coverAttachmentId?.takeIf { it != coverAttachmentId }
        oldCoverToClean = oldCover
        if (oldCover != null && database.tripDao().countActiveAttachmentReferences(oldCover) == 0) database.tripDao().markAttachmentCleanupPending(oldCover)
        enqueue(row, if (current == null) "CREATE" else "UPDATE")
        toItem(row)
        }
        oldCoverToClean?.let { releaseCoverFile(it) }
        return saved
    }

    override suspend fun persistCoverDraft(bytes: ByteArray): String = attachmentStore.writeCoverDraft(bytes)
    override fun localCoverDraftUri(id: String): Uri? = runCatching { attachmentStore.coverDraftUri(id) }.getOrNull()
    override fun retainCoverDraft(id: String) = attachmentStore.retainCoverDraft(id)
    override suspend fun discardCoverDraft(id: String) = attachmentStore.deleteCoverDraft(id)
    override suspend fun importCoverDraft(id: String): String {
        val stored = attachmentStore.importImageBytes(attachmentStore.readCoverDraft(id), "Carátula del plan.jpg")
        try {
            val device = deviceManager.ensureDevice()
            database.withTransaction {
                database.tripDao().upsertAttachment(TripAttachmentEntity(stored.id, device.householdId, stored.displayName, stored.mimeType, stored.byteSize, stored.sha256, stored.localPath, System.currentTimeMillis(), false, false))
            }
            return stored.id
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw cancelled
        } catch (error: Exception) {
            runCatching { attachmentStore.delete(stored.localPath) }
            throw error
        }
    }
    override fun localCoverUri(id: String): Uri? = runCatching { attachmentStore.contentUri(id) }.getOrNull()
    override suspend fun verifyCover(id: String): Boolean {
        val device = deviceManager.ensureDevice()
        val attachment = database.tripDao().getAttachment(id) ?: return false
        return attachment.householdId == device.householdId && !attachment.deleted && attachmentStore.verifyIntegrity(attachment.localReference, attachment.byteSize, attachment.sha256)
    }
    override suspend fun discardCover(id: String) {
        database.withTransaction {
            if (database.tripDao().countActiveAttachmentReferences(id) == 0) database.tripDao().markAttachmentCleanupPending(id)
        }
        releaseCoverFile(id)
    }
    private suspend fun releaseCoverFile(id: String) {
        val tripDao = database.tripDao()
        val attachment = tripDao.getAttachment(id) ?: return
        if (!attachment.cleanupPending || tripDao.countActiveAttachmentReferences(id) != 0) return
        try {
            attachmentStore.delete(attachment.localReference)
            database.withTransaction { tripDao.clearAttachmentCleanupPending(id) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A cleanup marker remains for the existing attachment cleanup flow.
        }
    }
    override suspend fun deletePlan(plan: PlanItem): Boolean {
        val result = database.withTransaction {
            val device = deviceManager.ensureDevice()
            val row = dao.getPlan(plan.id) ?: return@withTransaction false to null
            if (row.deleted || row.householdId != device.householdId || row.version != plan.version) return@withTransaction false to null
            val tombstone = row.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
            dao.upsertPlan(tombstone)
            enqueue(tombstone, "DELETE")
            val captureFiles = captureRepository.tombstoneForPlan(row.id, device.deviceId, tombstone.updatedAt)
            val coverFile = row.coverAttachmentId?.takeIf { database.tripDao().countActiveAttachmentReferences(it) == 0 }?.also {
                database.tripDao().markAttachmentCleanupPending(it)
            }
            true to (captureFiles + listOfNotNull(coverFile)).distinct()
        }
        result.second?.let { captureRepository.cleanupFiles(it) }
        return result.first
    }
    override suspend fun saveActivity(
        existing: PlanActivityItem?, planId: String, name: String, type: String, start: Int?, end: Int?,
        location: String, latitude: Double?, longitude: Double?, notes: String, captureChanges: ActivityCaptureChanges?,
    ): Boolean {
        val result = captureRepository.commitActivity(
            type = ActivityCaptureActivityType.PLAN,
            existingActivityId = existing?.id,
            changes = captureChanges,
            saveActivity = { activityId ->
                saveActivityInTransaction(existing, activityId, planId, name, type, start, end, location, latitude, longitude, notes)
            },
            activityWasSaved = { it },
        )
        return result is ActivityCaptureCommit.Committed
    }

    private suspend fun saveActivityInTransaction(
        existing: PlanActivityItem?, activityId: String, planId: String, name: String, type: String,
        start: Int?, end: Int?, location: String, latitude: Double?, longitude: Double?, notes: String,
    ): Boolean {
        val plan = dao.getPlan(planId) ?: return false
        val device = deviceManager.ensureDevice()
        val normalizedLocation = location.trim()
        if (
            plan.deleted ||
            plan.householdId != device.householdId ||
            name.isBlank() ||
            name.trim().length > PlanRules.ACTIVITY_NAME_LIMIT ||
            type.isBlank() ||
            !PlanRules.isValidActivityTimes(start, end) ||
            !PlanRules.hasCoherentLocation(normalizedLocation, latitude, longitude)
        ) return false
        val stored = existing?.let { dao.getActivity(it.id) }
        if (existing != null && (stored == null || stored.deleted || stored.planId != planId || stored.version != existing.version)) return false
        if (existing == null && dao.getActivity(activityId) != null) return false
        val now = System.currentTimeMillis()
        val updated = PlanActivityEntity(
            id = stored?.id ?: activityId, planId = planId, name = name.trim(), type = type,
            startMinutes = start, endMinutes = end, location = normalizedLocation, latitude = latitude,
            longitude = longitude, notes = notes.trim(), completed = stored?.completed ?: false, deleted = false,
            createdAt = stored?.createdAt ?: now, updatedAt = now, version = (stored?.version ?: 0) + 1,
            updatedByDevice = device.deviceId,
        )
        dao.upsertActivity(updated)
        enqueue(updated, plan.householdId, if (stored == null) "CREATE" else "UPDATE")
        return true
    }
    override suspend fun deleteActivity(item: PlanActivityItem): Boolean {
        val cleanup = database.withTransaction {
            val row = dao.getActivity(item.id) ?: return@withTransaction null
            val device = deviceManager.ensureDevice()
            val plan = dao.getPlan(row.planId) ?: return@withTransaction null
            if (row.deleted || row.planId != item.planId || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction null
            val deleted = row.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
            dao.upsertActivity(deleted)
            enqueue(deleted, plan.householdId, "DELETE")
            captureRepository.tombstoneForActivity(com.majyd.casa.data.model.ActivityCaptureOwner.Plan(row.id), device.deviceId, deleted.updatedAt)
        } ?: return false
        captureRepository.cleanupFiles(cleanup)
        return true
    }

    override suspend fun savePreparation(existing: PlanPreparationItem?, planId: String, name: String): Boolean = database.withTransaction {
        val plan = dao.getPlan(planId) ?: return@withTransaction false
        val device = deviceManager.ensureDevice()
        if (plan.deleted || plan.householdId != device.householdId || name.isBlank() || name.trim().length > PlanRules.PREPARATION_NAME_LIMIT) return@withTransaction false
        val stored = existing?.let { dao.getPreparation(it.id) }
        if (existing != null && (stored == null || stored.deleted || stored.planId != planId || stored.version != existing.version)) return@withTransaction false
        val now = System.currentTimeMillis()
        val updated = PlanPreparationEntity(
            id = stored?.id ?: UUID.randomUUID().toString(), planId = planId, name = name.trim(),
            completed = stored?.completed ?: false, deleted = false, createdAt = stored?.createdAt ?: now,
            updatedAt = now, version = (stored?.version ?: 0) + 1, updatedByDevice = device.deviceId,
        )
        dao.upsertPreparation(updated)
        enqueue(updated, plan.householdId, if (stored == null) "CREATE" else "UPDATE")
        true
    }

    override suspend fun togglePreparation(item: PlanPreparationItem): Boolean = database.withTransaction {
        val row = dao.getPreparation(item.id) ?: return@withTransaction false
        val device = deviceManager.ensureDevice()
        val plan = dao.getPlan(row.planId) ?: return@withTransaction false
        if (row.deleted || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction false
        val updated = row.copy(completed = !row.completed, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueue(updated, plan.householdId, "UPDATE")
        true
    }

    override suspend fun deletePreparation(item: PlanPreparationItem): Boolean = database.withTransaction {
        val row = dao.getPreparation(item.id) ?: return@withTransaction false
        val device = deviceManager.ensureDevice()
        val plan = dao.getPlan(row.planId) ?: return@withTransaction false
        if (row.deleted || row.planId != item.planId || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction false
        val deleted = row.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(deleted)
        enqueue(deleted, plan.householdId, "DELETE")
        true
    }

    private suspend fun enqueue(row: PlanEntity, op: String) {
        val attachment = row.coverAttachmentId?.let { database.tripDao().getAttachment(it) }
        val payload = PlanSyncPayload(
            kind = "plan", id = row.id, householdId = row.householdId, name = row.name,
            dateEpochDay = row.dateEpochDay, participantIdsJson = row.participantIdsJson,
            departureMinutes = row.departureMinutes, showInAgenda = row.showInAgenda,
            coverAttachmentSpecified = true,
            coverAttachmentId = if (row.deleted) null else row.coverAttachmentId,
            coverDisplayName = attachment?.displayName.orEmpty(),
            coverMimeType = attachment?.mimeType.orEmpty(),
            coverByteSize = attachment?.byteSize ?: 0L,
            coverSha256 = attachment?.sha256.orEmpty(),
            coverCropScale = row.coverCropScale,
            coverCropOffsetX = row.coverCropOffsetX,
            coverCropOffsetY = row.coverCropOffsetY,
            deleted = row.deleted, createdAt = row.createdAt, updatedAt = row.updatedAt,
            version = row.version, updatedByDevice = row.updatedByDevice,
        )
        operations.enqueue(row.householdId, row.updatedByDevice, "plan", row.id, PlanSyncPayloadCodec.encode(payload), row.version, row.updatedAt, row.deleted, op, row.createdAt)
    }
    private suspend fun enqueue(row: PlanActivityEntity, householdId: String, op: String) {
        val payload = PlanSyncPayload(
            kind = "activity", id = row.id, householdId = householdId, planId = row.planId,
            name = row.name, activityType = row.type, startMinutes = row.startMinutes, endMinutes = row.endMinutes,
            location = row.location, latitude = row.latitude, longitude = row.longitude, notes = row.notes,
            completed = row.completed, deleted = row.deleted, createdAt = row.createdAt, updatedAt = row.updatedAt,
            version = row.version, updatedByDevice = row.updatedByDevice,
        )
        operations.enqueue(householdId, row.updatedByDevice, "plan_activity", row.id, PlanSyncPayloadCodec.encode(payload), row.version, row.updatedAt, row.deleted, op, row.createdAt)
    }
    private suspend fun enqueue(row: PlanPreparationEntity, householdId: String, op: String) {
        val payload = PlanSyncPayload(
            kind = "preparation", id = row.id, householdId = householdId, planId = row.planId,
            name = row.name, completed = row.completed, deleted = row.deleted,
            createdAt = row.createdAt, updatedAt = row.updatedAt, version = row.version,
            updatedByDevice = row.updatedByDevice,
        )
        operations.enqueue(householdId, row.updatedByDevice, "plan_preparation", row.id, PlanSyncPayloadCodec.encode(payload), row.version, row.updatedAt, row.deleted, op, row.createdAt)
    }
    private fun toItem(row: PlanEntity) = PlanItem(row.id,row.householdId,row.name,row.dateEpochDay,runCatching { json.decodeFromString(ListSerializer(String.serializer()),row.participantIdsJson).toSet() }.getOrDefault(emptySet()),row.departureMinutes,row.coverAttachmentId,row.showInAgenda,row.version,row.coverCropScale,row.coverCropOffsetX,row.coverCropOffsetY)
}
