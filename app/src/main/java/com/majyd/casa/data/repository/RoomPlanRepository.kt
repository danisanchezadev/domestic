package com.majyd.casa.data.repository

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.PlanSyncPayload
import com.majyd.casa.sync.PlanSyncPayloadCodec
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.encodeToString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomPlanRepository @Inject constructor(private val database: CasaDatabase, private val deviceManager: DeviceManager, private val operations: SyncOperationRepository) : PlanRepository {
    private val dao get() = database.planDao()
    private val json = Json
    override fun observePlans(): Flow<List<PlanItem>> = deviceManager.observeDevice().map { it?.householdId }.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else dao.observePlans(id).map { rows -> rows.map(::toItem) }
    }
    override fun observeActivities(planId: String) = dao.observeActivities(planId).map { rows -> rows.map { PlanActivityItem(it.id,it.planId,it.name,it.type,it.startMinutes,it.endMinutes,it.location,it.latitude,it.longitude,it.notes,it.completed,it.version) } }
    override fun observePreparation(planId: String) = dao.observePreparation(planId).map { rows -> rows.map { PlanPreparationItem(it.id,it.planId,it.name,it.completed,it.version) } }

    override suspend fun savePlan(existing: PlanItem?, name: String, epochDay: Long, participantIds: Set<String>, departureMinutes: Int?, showInAgenda: Boolean): PlanItem? = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val current = existing?.id?.let { dao.getPlan(it) }
        if (existing != null && (current == null || current.deleted || current.householdId != device.householdId || current.version != existing.version)) return@withTransaction null
        if (name.isBlank() || name.length > 120 || departureMinutes?.let { it !in 0..1439 } == true || epochDay < 0) return@withTransaction null
        val now = System.currentTimeMillis()
        val row = PlanEntity(current?.id ?: UUID.randomUUID().toString(), device.householdId, name.trim(), epochDay, json.encodeToString(ListSerializer(String.serializer()), participantIds.sorted()), departureMinutes, current?.coverAttachmentId, showInAgenda, false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId)
        dao.upsertPlan(row)
        enqueue(row, if (current == null) "CREATE" else "UPDATE")
        toItem(row)
    }
    override suspend fun deletePlan(id: String): Boolean = database.withTransaction {
        val device = deviceManager.ensureDevice(); val row = dao.getPlan(id) ?: return@withTransaction false
        if (row.deleted || row.householdId != device.householdId) return@withTransaction false
        val now = System.currentTimeMillis(); val tombstone = row.copy(deleted = true, updatedAt = now, version = row.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPlan(tombstone)
        enqueue(tombstone, "DELETE")
        dao.activeActivities(id).forEach { activity -> val removed = activity.copy(deleted = true, updatedAt = now, version = activity.version + 1, updatedByDevice = device.deviceId); dao.upsertActivity(removed); enqueue(removed, row.householdId, "DELETE") }
        dao.activePreparation(id).forEach { task -> val removed = task.copy(deleted = true, updatedAt = now, version = task.version + 1, updatedByDevice = device.deviceId); dao.upsertPreparation(removed); enqueue(removed, row.householdId, "DELETE") }
        true
    }
    override suspend fun saveActivity(existing: PlanActivityItem?, planId: String, name: String, type: String, start: Int?, end: Int?, location: String, latitude: Double?, longitude: Double?, notes: String): Boolean = database.withTransaction {
        val plan = dao.getPlan(planId) ?: return@withTransaction false; val device = deviceManager.ensureDevice()
        if (plan.deleted || plan.householdId != device.householdId || name.isBlank() || name.length > 160 || start?.let { it !in 0..1439 } == true || end?.let { it !in 0..1439 } == true || (end != null && (start == null || end <= start))) return@withTransaction false
        val stored = existing?.let { dao.getActivity(it.id) }
        if (existing != null && (stored == null || stored.deleted || stored.planId != planId || stored.version != existing.version)) return@withTransaction false
        val now = System.currentTimeMillis()
        val updated = PlanActivityEntity(stored?.id ?: UUID.randomUUID().toString(), planId, name.trim(), type, start, end, location.trim(), latitude, longitude, notes.trim(), stored?.completed ?: false, false, stored?.createdAt ?: now, now, (stored?.version ?: 0)+1, device.deviceId)
        dao.upsertActivity(updated); enqueue(updated, plan.householdId, if (stored == null) "CREATE" else "UPDATE"); true
    }
    override suspend fun toggleActivity(item: PlanActivityItem): Boolean = database.withTransaction {
        val device = deviceManager.ensureDevice(); val row = dao.getActivity(item.id) ?: return@withTransaction false
        val plan = dao.getPlan(row.planId) ?: return@withTransaction false
        if (row.deleted || row.version != item.version || plan.deleted || plan.householdId != device.householdId) return@withTransaction false
        val updated=row.copy(completed = !row.completed, updatedAt = System.currentTimeMillis(), version = row.version+1, updatedByDevice = device.deviceId); dao.upsertActivity(updated); enqueue(updated,p.householdId,"UPDATE"); true
    }
    override suspend fun deleteActivity(id: String) = database.withTransaction { val row=dao.getActivity(id) ?: return@withTransaction false; val d=deviceManager.ensureDevice(); val p=dao.getPlan(row.planId) ?: return@withTransaction false; if(row.deleted || p.householdId!=d.householdId) false else { val updated=row.copy(deleted=true,updatedAt=System.currentTimeMillis(),version=row.version+1,updatedByDevice=d.deviceId); dao.upsertActivity(updated); enqueue(updated,p.householdId,"DELETE"); true } }
    override suspend fun savePreparation(existing: PlanPreparationItem?, planId: String, name: String) = database.withTransaction {
        val plan=dao.getPlan(planId) ?: return@withTransaction false; val d=deviceManager.ensureDevice(); if(plan.deleted || plan.householdId!=d.householdId || name.isBlank() || name.length>160) return@withTransaction false
        val row=existing?.let { dao.getPreparation(it.id) }; if(existing!=null && (row==null || row.deleted || row.planId!=planId || row.version!=existing.version)) return@withTransaction false
        val now=System.currentTimeMillis(); val updated=PlanPreparationEntity(row?.id ?: UUID.randomUUID().toString(),planId,name.trim(),row?.completed ?: false,false,row?.createdAt ?: now,now,(row?.version ?: 0)+1,d.deviceId); dao.upsertPreparation(updated); enqueue(updated,plan.householdId,if(row==null) "CREATE" else "UPDATE"); true
    }
    override suspend fun togglePreparation(item: PlanPreparationItem)=database.withTransaction { val row=dao.getPreparation(item.id) ?: return@withTransaction false; val d=deviceManager.ensureDevice(); val p=dao.getPlan(row.planId) ?: return@withTransaction false; if(row.deleted || row.version!=item.version || p.deleted || p.householdId!=d.householdId) false else { val updated=row.copy(completed=!row.completed,updatedAt=System.currentTimeMillis(),version=row.version+1,updatedByDevice=d.deviceId); dao.upsertPreparation(updated); enqueue(updated,p.householdId,"UPDATE"); true } }
    override suspend fun deletePreparation(id: String)=database.withTransaction { val row=dao.getPreparation(id) ?: return@withTransaction false; val d=deviceManager.ensureDevice(); val p=dao.getPlan(row.planId) ?: return@withTransaction false; if(row.deleted || p.householdId!=d.householdId) false else { val updated=row.copy(deleted=true,updatedAt=System.currentTimeMillis(),version=row.version+1,updatedByDevice=d.deviceId); dao.upsertPreparation(updated); enqueue(updated,p.householdId,"DELETE"); true } }

    private suspend fun enqueue(row: PlanEntity, op: String) {
        val payload=PlanSyncPayload("plan",row.id,row.householdId,name=row.name,dateEpochDay=row.dateEpochDay,participantIdsJson=row.participantIdsJson,departureMinutes=row.departureMinutes,showInAgenda=row.showInAgenda,deleted=row.deleted,createdAt=row.createdAt,updatedAt=row.updatedAt,version=row.version,updatedByDevice=row.updatedByDevice)
        operations.enqueue(row.householdId,row.updatedByDevice,"plan",row.id,PlanSyncPayloadCodec.encode(payload),row.version,row.updatedAt,row.deleted,op,row.createdAt)
    }
    private suspend fun enqueue(row: PlanActivityEntity, householdId: String, op: String) {
        val payload=PlanSyncPayload("activity",row.id,householdId,planId=row.planId,name=row.name,activityType=row.type,startMinutes=row.startMinutes,endMinutes=row.endMinutes,location=row.location,latitude=row.latitude,longitude=row.longitude,notes=row.notes,completed=row.completed,deleted=row.deleted,createdAt=row.createdAt,updatedAt=row.updatedAt,version=row.version,updatedByDevice=row.updatedByDevice)
        operations.enqueue(householdId,row.updatedByDevice,"plan_activity",row.id,PlanSyncPayloadCodec.encode(payload),row.version,row.updatedAt,row.deleted,op,row.createdAt)
    }
    private suspend fun enqueue(row: PlanPreparationEntity, householdId: String, op: String) {
        val payload=PlanSyncPayload("preparation",row.id,householdId,planId=row.planId,name=row.name,completed=row.completed,deleted=row.deleted,createdAt=row.createdAt,updatedAt=row.updatedAt,version=row.version,updatedByDevice=row.updatedByDevice)
        operations.enqueue(householdId,row.updatedByDevice,"plan_preparation",row.id,PlanSyncPayloadCodec.encode(payload),row.version,row.updatedAt,row.deleted,op,row.createdAt)
    }
    private fun toItem(row: PlanEntity) = PlanItem(row.id,row.householdId,row.name,row.dateEpochDay,runCatching { json.decodeFromString(ListSerializer(String.serializer()),row.participantIdsJson).toSet() }.getOrDefault(emptySet()),row.departureMinutes,row.coverAttachmentId,row.showInAgenda,row.version)
}
