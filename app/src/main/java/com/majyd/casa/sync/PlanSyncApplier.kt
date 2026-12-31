package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlanSyncApplier @Inject constructor(private val database: CasaDatabase, private val operations: SyncOperationRepository) {
    suspend fun apply(operation: SyncOperation): Boolean {
        if (operations.get(operation.operationId) != null) return true
        return database.withTransaction {
            val payload = PlanSyncPayloadCodec.decode(operation.payload) ?: return@withTransaction false
            if (payload.householdId != operation.householdId || payload.id != operation.entityId) return@withTransaction false
            val expected = when (payload.kind) { "plan" -> "plan"; "activity" -> "plan_activity"; "preparation" -> "plan_preparation"; else -> return@withTransaction false }
            if (expected != operation.entityType) return@withTransaction false
            val dao = database.planDao()
            val accepted = when (payload.kind) {
                "plan" -> {
                    if (payload.name.isBlank() || payload.dateEpochDay < 0 || payload.departureMinutes?.let { it !in 0..1439 } == true) return@withTransaction false
                    val local = dao.getPlan(payload.id)
                    if (local != null && local.householdId != payload.householdId) return@withTransaction false
                    if (local == null || wins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice)) {
                        dao.upsertPlan(PlanEntity(payload.id,payload.householdId,payload.name,payload.dateEpochDay,payload.participantIdsJson,payload.departureMinutes,local?.coverAttachmentId,payload.showInAgenda,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice))
                        if (payload.deleted) {
                            dao.activeActivities(payload.id).forEach { dao.upsertActivity(it.copy(deleted = true, updatedAt = payload.updatedAt, version = it.version + 1, updatedByDevice = payload.updatedByDevice)) }
                            dao.activePreparation(payload.id).forEach { dao.upsertPreparation(it.copy(deleted = true, updatedAt = payload.updatedAt, version = it.version + 1, updatedByDevice = payload.updatedByDevice)) }
                        }
                    }
                    true
                }
                "activity" -> {
                    val parent = dao.getPlan(payload.planId) ?: return@withTransaction false
                    if (parent.householdId != payload.householdId || (parent.deleted && !payload.deleted)) return@withTransaction false
                    if (payload.name.isBlank() || payload.startMinutes?.let { it !in 0..1439 } == true || payload.endMinutes?.let { it !in 0..1439 || payload.startMinutes == null || it <= payload.startMinutes } == true) return@withTransaction false
                    val local=dao.getActivity(payload.id)
                    if (local != null && local.planId != payload.planId) return@withTransaction false
                    if (local == null || wins(local.version,local.updatedAt,local.updatedByDevice,payload.version,payload.updatedAt,payload.updatedByDevice)) dao.upsertActivity(PlanActivityEntity(payload.id,payload.planId,payload.name,payload.activityType,payload.startMinutes,payload.endMinutes,payload.location,payload.latitude,payload.longitude,payload.notes,payload.completed,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice))
                    true
                }
                "preparation" -> {
                    val parent=dao.getPlan(payload.planId) ?: return@withTransaction false
                    if(parent.householdId != payload.householdId || (parent.deleted && !payload.deleted) || payload.name.isBlank()) return@withTransaction false
                    val local=dao.getPreparation(payload.id)
                    if(local != null && local.planId != payload.planId) return@withTransaction false
                    if(local == null || wins(local.version,local.updatedAt,local.updatedByDevice,payload.version,payload.updatedAt,payload.updatedByDevice)) dao.upsertPreparation(PlanPreparationEntity(payload.id,payload.planId,payload.name,payload.completed,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice))
                    true
                }
                else -> false
            }
            if (accepted) operations.record(operation.copy(applied = true))
            accepted
        }
    }

    private fun wins(lv: Long, lt: Long, ld: String, rv: Long, rt: Long, rd: String): Boolean =
        rv > lv || (rv == lv && (rt > lt || (rt == lt && rd > ld)) )
}
