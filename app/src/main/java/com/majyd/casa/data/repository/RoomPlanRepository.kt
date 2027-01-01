package com.majyd.casa.data.repository

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.repository.HouseholdRepository
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.PlanActivitySummary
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
) : PlanRepository {
    private val dao get() = database.planDao()
    private val json = Json
    override fun observePlans(): Flow<List<PlanItem>> = deviceManager.observeDevice()
        .map { it?.householdId }
        .flatMapLatest { householdId ->
            if (householdId == null) flowOf(emptyList())
            else dao.observePlans(householdId).map { rows -> rows.map(::toItem) }
        }

    override fun observeActivities(planId: String): Flow<List<PlanActivityItem>> =
        dao.observeActivities(planId).map { rows ->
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

    override fun observePreparation(planId: String): Flow<List<PlanPreparationItem>> =
        dao.observePreparation(planId).map { rows ->
            rows.map { row -> PlanPreparationItem(row.id, row.planId, row.name, row.completed, row.version) }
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
    ): PlanItem? = database.withTransaction {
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
            participantIds.any { it !in activePeople && it !in previousIds }
        ) return@withTransaction null
        val now = System.currentTimeMillis()
        val row = PlanEntity(
            id = current?.id ?: UUID.randomUUID().toString(),
            householdId = device.householdId,
            name = name.trim(),
            dateEpochDay = epochDay,
            participantIdsJson = json.encodeToString(ListSerializer(String.serializer()), participantIds.sorted()),
            departureMinutes = departureMinutes,
            coverAttachmentId = current?.coverAttachmentId,
            showInAgenda = showInAgenda,
            deleted = false,
            createdAt = current?.createdAt ?: now,
            updatedAt = now,
            version = (current?.version ?: 0) + 1,
            updatedByDevice = device.deviceId,
        )
        dao.upsertPlan(row)
        enqueue(row, if (current == null) "CREATE" else "UPDATE")
        toItem(row)
    }
    override suspend fun deletePlan(plan: PlanItem): Boolean = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val row = dao.getPlan(plan.id) ?: return@withTransaction false
        if (row.deleted || row.householdId != device.householdId || row.version != plan.version) return@withTransaction false
        val now = System.currentTimeMillis()
        val tombstone = row.copy(deleted = true, updatedAt = now, version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPlan(tombstone)
        enqueue(tombstone, "DELETE")
        // The parent tombstone owns deletion semantics. Retaining child versions avoids
        // device-local version increments diverging when both devices delete concurrently.
        true
    }
    override suspend fun saveActivity(
        existing: PlanActivityItem?, planId: String, name: String, type: String, start: Int?, end: Int?,
        location: String, latitude: Double?, longitude: Double?, notes: String,
    ): Boolean = database.withTransaction {
        val plan = dao.getPlan(planId) ?: return@withTransaction false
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
        ) return@withTransaction false
        val stored = existing?.let { dao.getActivity(it.id) }
        if (existing != null && (stored == null || stored.deleted || stored.planId != planId || stored.version != existing.version)) return@withTransaction false
        val now = System.currentTimeMillis()
        val updated = PlanActivityEntity(
            id = stored?.id ?: UUID.randomUUID().toString(), planId = planId, name = name.trim(), type = type,
            startMinutes = start, endMinutes = end, location = normalizedLocation, latitude = latitude,
            longitude = longitude, notes = notes.trim(), completed = stored?.completed ?: false, deleted = false,
            createdAt = stored?.createdAt ?: now, updatedAt = now, version = (stored?.version ?: 0) + 1,
            updatedByDevice = device.deviceId,
        )
        dao.upsertActivity(updated)
        enqueue(updated, plan.householdId, if (stored == null) "CREATE" else "UPDATE")
        true
    }
    override suspend fun toggleActivity(item: PlanActivityItem): Boolean = database.withTransaction {
        val device = deviceManager.ensureDevice(); val row = dao.getActivity(item.id) ?: return@withTransaction false
        val plan = dao.getPlan(row.planId) ?: return@withTransaction false
        if (row.deleted || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction false
        val updated = row.copy(completed = !row.completed, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(updated)
        enqueue(updated, plan.householdId, "UPDATE")
        true
    }
    override suspend fun deleteActivity(item: PlanActivityItem): Boolean = database.withTransaction {
        val row = dao.getActivity(item.id) ?: return@withTransaction false
        val device = deviceManager.ensureDevice()
        val plan = dao.getPlan(row.planId) ?: return@withTransaction false
        if (row.deleted || row.planId != item.planId || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction false
        val deleted = row.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(deleted)
        enqueue(deleted, plan.householdId, "DELETE")
        true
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
        val payload = PlanSyncPayload(
            kind = "plan", id = row.id, householdId = row.householdId, name = row.name,
            dateEpochDay = row.dateEpochDay, participantIdsJson = row.participantIdsJson,
            departureMinutes = row.departureMinutes, showInAgenda = row.showInAgenda,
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
    private fun toItem(row: PlanEntity) = PlanItem(row.id,row.householdId,row.name,row.dateEpochDay,runCatching { json.decodeFromString(ListSerializer(String.serializer()),row.participantIdsJson).toSet() }.getOrDefault(emptySet()),row.departureMinutes,row.coverAttachmentId,row.showInAgenda,row.version)
}
