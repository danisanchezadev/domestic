package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import com.majyd.casa.data.local.entities.TripAttachmentEntity
import com.majyd.casa.data.model.PlanRules
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlanSyncApplier @Inject constructor(private val database: CasaDatabase, private val operations: SyncOperationRepository) {
    private val json = Json { ignoreUnknownKeys = true }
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
                    if (payload.name.isBlank() || payload.name.length > PlanRules.NAME_LIMIT || !PlanRules.isValidEpochDay(payload.dateEpochDay) || !PlanRules.isValidTime(payload.departureMinutes)) return@withTransaction false
                    val people = runCatching { json.decodeFromString(ListSerializer(String.serializer()), payload.participantIdsJson) }.getOrNull()
                        ?: return@withTransaction false
                    if (people.distinct().size != people.size) return@withTransaction false
                    val peopleFromOtherHouseholds = people.any { id ->
                        database.householdDao().getPerson(id)?.let { person -> person.householdId != payload.householdId } == true
                    }
                    if (peopleFromOtherHouseholds) return@withTransaction false
                    val local = dao.getPlan(payload.id)
                    if (local != null && local.householdId != payload.householdId) return@withTransaction false
                    if (local == null || planSyncIncomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice)) {
                        val incomingCoverId = if (payload.coverAttachmentSpecified) payload.coverAttachmentId else local?.coverAttachmentId
                        if (!payload.deleted && payload.coverAttachmentSpecified && incomingCoverId != null) {
                            if (!isValidCoverMetadata(payload) || payload.coverMimeType != "image/jpeg" || payload.coverByteSize > com.majyd.casa.data.files.TripAttachmentStore.MAX_COVER_BYTES || !isSafeDisplayName(payload.coverDisplayName)) return@withTransaction false
                            val attachment = database.tripDao().getAttachment(incomingCoverId)
                            if (attachment != null && (attachment.householdId != payload.householdId || attachment.deleted || attachment.cleanupPending || attachment.byteSize != payload.coverByteSize || attachment.mimeType != payload.coverMimeType || !attachment.sha256.equals(payload.coverSha256, ignoreCase = true))) return@withTransaction false
                            if (attachment == null) database.tripDao().upsertAttachment(TripAttachmentEntity(incomingCoverId, payload.householdId, payload.coverDisplayName, payload.coverMimeType, payload.coverByteSize, payload.coverSha256, incomingCoverId, payload.createdAt, false, false))
                        }
                        val cropScale = if (payload.coverAttachmentSpecified) payload.coverCropScale else local?.coverCropScale ?: 1f
                        val cropOffsetX = if (payload.coverAttachmentSpecified) payload.coverCropOffsetX else local?.coverCropOffsetX ?: 0f
                        val cropOffsetY = if (payload.coverAttachmentSpecified) payload.coverCropOffsetY else local?.coverCropOffsetY ?: 0f
                        val oldCoverId = local?.coverAttachmentId?.takeIf { it != incomingCoverId }
                        dao.upsertPlan(PlanEntity(payload.id,payload.householdId,payload.name,payload.dateEpochDay,payload.participantIdsJson,payload.departureMinutes,incomingCoverId,payload.showInAgenda,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice,cropScale,cropOffsetX,cropOffsetY))
                        oldCoverId?.takeIf { database.tripDao().countActiveAttachmentReferences(it) == 0 }?.let { database.tripDao().markAttachmentCleanupPending(it) }
                    }
                    true
                }
                "activity" -> {
                    val parent = dao.getPlan(payload.planId) ?: return@withTransaction false
                    if (parent.householdId != payload.householdId) return@withTransaction false
                    if (parent.deleted && !payload.deleted) true else {
                        if (
                            payload.name.isBlank() ||
                            payload.name.length > PlanRules.ACTIVITY_NAME_LIMIT ||
                            payload.activityType.isBlank() ||
                            !PlanRules.isValidActivityTimes(payload.startMinutes, payload.endMinutes) ||
                            !PlanRules.hasCoherentLocation(payload.location, payload.latitude, payload.longitude)
                        ) return@withTransaction false
                        val local=dao.getActivity(payload.id)
                        if (local != null && local.planId != payload.planId) return@withTransaction false
                        if (local == null || planSyncIncomingWins(local.version,local.updatedAt,local.updatedByDevice,payload.version,payload.updatedAt,payload.updatedByDevice)) dao.upsertActivity(PlanActivityEntity(payload.id,payload.planId,payload.name,payload.activityType,payload.startMinutes,payload.endMinutes,payload.location,payload.latitude,payload.longitude,payload.notes,payload.completed,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice))
                        true
                    }
                }
                "preparation" -> {
                    val parent=dao.getPlan(payload.planId) ?: return@withTransaction false
                    if(parent.householdId != payload.householdId) return@withTransaction false
                    if (parent.deleted && !payload.deleted) true else {
                        if (payload.name.isBlank() || payload.name.length > PlanRules.PREPARATION_NAME_LIMIT) return@withTransaction false
                        val local=dao.getPreparation(payload.id)
                        if(local != null && local.planId != payload.planId) return@withTransaction false
                        if(local == null || planSyncIncomingWins(local.version,local.updatedAt,local.updatedByDevice,payload.version,payload.updatedAt,payload.updatedByDevice)) dao.upsertPreparation(PlanPreparationEntity(payload.id,payload.planId,payload.name,payload.completed,payload.deleted,payload.createdAt,payload.updatedAt,payload.version,payload.updatedByDevice))
                        true
                    }
                }
                else -> false
            }
            if (accepted) operations.record(operation.copy(applied = true))
            accepted
        }
    }

    private fun isValidCoverMetadata(payload: PlanSyncPayload): Boolean =
        payload.coverAttachmentId?.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) == true &&
            payload.coverByteSize in 1..com.majyd.casa.data.files.TripAttachmentStore.MAX_COVER_BYTES.toLong() &&
            payload.coverSha256.matches(Regex("[0-9a-fA-F]{64}")) &&
            payload.coverCropScale in com.majyd.casa.data.model.TripCoverCropRules.MIN_SCALE..com.majyd.casa.data.model.TripCoverCropRules.MAX_SCALE &&
            payload.coverCropOffsetX in -com.majyd.casa.data.model.TripCoverCropRules.MAX_ABS_OFFSET..com.majyd.casa.data.model.TripCoverCropRules.MAX_ABS_OFFSET &&
            payload.coverCropOffsetY in -com.majyd.casa.data.model.TripCoverCropRules.MAX_ABS_OFFSET..com.majyd.casa.data.model.TripCoverCropRules.MAX_ABS_OFFSET

    private fun isSafeDisplayName(value: String): Boolean = value.isNotBlank() && value.length <= 120 && '/' !in value && '\\' !in value
}

internal fun planSyncIncomingWins(
    localVersion: Long,
    localUpdatedAt: Long,
    localDeviceId: String,
    incomingVersion: Long,
    incomingUpdatedAt: Long,
    incomingDeviceId: String,
): Boolean = incomingVersion > localVersion ||
    (incomingVersion == localVersion &&
        (incomingUpdatedAt > localUpdatedAt ||
            (incomingUpdatedAt == localUpdatedAt && incomingDeviceId > localDeviceId)))
