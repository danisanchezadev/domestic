package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripDateRules
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TripSyncApplier @Inject constructor(
    private val database: CasaDatabase,
    private val operationRepository: SyncOperationRepository,
) {
    private val conflictResolver = DeterministicConflictResolver()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun apply(operation: SyncOperation): Boolean {
        if (operationRepository.get(operation.operationId) != null) return true
        return database.withTransaction {
            val payload = TripSyncPayloadCodec.decode(operation.payload) ?: return@withTransaction false
            if (payload.householdId != operation.householdId || payload.id != operation.entityId) return@withTransaction false
            val expectedType = when (payload.kind) {
                "trip" -> "trip"
                "preparation" -> "trip_preparation"
                "luggage" -> "trip_luggage"
                "activity" -> "trip_activity"
                "catalog_decision" -> "trip_catalog_decision"
                "service" -> "trip_service"
                else -> return@withTransaction false
            }
            if (operation.entityType != expectedType) return@withTransaction false
            val dao = database.tripDao()
            val accepted = when (payload.kind) {
                "trip" -> {
                    if (!TripDateRules.isValidInterval(payload.startDate, payload.endDate)) return@withTransaction false
                    val local = dao.getTrip(payload.id)
                    if (local != null && local.householdId != payload.householdId) return@withTransaction false
                    if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
                        dao.upsertTrip(TripEntity(payload.id, payload.householdId, payload.name, payload.destination, payload.startDate, payload.endDate, payload.participantIdsJson, local?.coverImageBase64, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, local?.coverAttachmentId, local?.coverCropScale ?: 1f, local?.coverCropOffsetX ?: 0f, local?.coverCropOffsetY ?: 0f))
                        if (payload.deleted && local != null) {
                            dao.getActiveServiceDocumentsForTrip(payload.id).forEach { document ->
                                dao.upsertServiceDocument(document.copy(deleted = true, cleanupPending = true))
                                if (dao.countActiveAttachmentReferences(document.attachmentId) == 0) dao.markAttachmentCleanupPending(document.attachmentId)
                            }
                            local.coverAttachmentId?.let { attachmentId ->
                                if (dao.countActiveAttachmentReferences(attachmentId) == 0) dao.markAttachmentCleanupPending(attachmentId)
                            }
                        }
                    }
                    true
                }
                "preparation" -> applyPreparation(dao, operation, payload)
                "luggage" -> applyLuggage(dao, operation, payload)
                "activity" -> applyActivity(dao, operation, payload)
                "catalog_decision" -> applyCatalogDecision(dao, operation, payload)
                "service" -> applyService(dao, operation, payload)
                else -> return@withTransaction false
            }
            if (accepted) record(operation)
            accepted
        }
    }

    private suspend fun applyPreparation(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getPreparation(payload.id)
        val assignedPersonId = if (payload.assignedPersonIdSpecified) payload.assignedPersonId else local?.assignedPersonId
        val participantIds = runCatching { json.decodeFromString(ListSerializer(String.serializer()), trip.participantIdsJson).toSet() }.getOrDefault(emptySet())
        if (assignedPersonId != null && assignedPersonId != local?.assignedPersonId && assignedPersonId !in participantIds) return false
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertPreparation(TripPreparationEntity(
                id = payload.id,
                tripId = payload.tripId,
                name = payload.name,
                category = payload.category,
                description = payload.notes,
                dueDate = payload.dueDate,
                completed = payload.completed,
                catalogId = payload.catalogId,
                activeCatalogKey = payload.catalogId?.takeUnless { payload.deleted },
                deleted = payload.deleted,
                createdAt = payload.createdAt,
                updatedAt = payload.updatedAt,
                version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
                assignedPersonId = assignedPersonId,
            ))
        }
        val accepted = local == null || local.tripId == payload.tripId
        if (accepted && payload.catalogId != null) reconcileCatalogPreparation(dao, payload.tripId, payload.catalogId)
        return accepted
    }

    private suspend fun applyLuggage(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getLuggage(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertLuggage(TripLuggageEntity(payload.id, payload.tripId, payload.name, payload.quantity, payload.prepared, payload.sourceKey, payload.sourceKey?.takeUnless { payload.deleted }, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, payload.luggageCategory ?: local?.category ?: "Otros"))
        }
        val accepted = local == null || local.tripId == payload.tripId
        if (accepted) reconcilePackingCompletion(dao, payload.tripId)
        return accepted
    }

    private suspend fun applyActivity(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        if (payload.dayIndex < 0 || (payload.startMinutes != null && payload.startMinutes !in 0..1439) || (payload.activityEndMinutes != null && payload.activityEndMinutes !in 0..1439) || (payload.activityDurationMinutes != null && payload.activityDurationMinutes !in 1..10080)) return false
        val activityDate = payload.activityDateEpochDay ?: trip.startDate?.plus(payload.dayIndex)
        if (!payload.deleted) {
            if (TripDateRules.isValidInterval(trip.startDate, trip.endDate) && (activityDate == null || !TripDateRules.isWithinTrip(trip.startDate, trip.endDate, activityDate) || trip.startDate?.plus(payload.dayIndex) != activityDate || (TripDateRules.dayCount(trip.startDate, trip.endDate)?.let { payload.dayIndex.toLong() >= it } == true))) return false
            if (payload.startMinutes == null && payload.activityEndMinutes != null) return false
            if (payload.startMinutes != null && payload.activityEndMinutes != null && payload.activityDurationMinutes != null) {
                val calculated = if (payload.activityEndMinutes > payload.startMinutes) payload.activityEndMinutes - payload.startMinutes else 1440 - payload.startMinutes + payload.activityEndMinutes
                if (calculated != payload.activityDurationMinutes) return false
            }
        }
        val local = dao.getActivity(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertActivity(TripActivityEntity(payload.id, payload.tripId, payload.dayIndex, payload.startMinutes, payload.title, payload.type, payload.location, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, activityDate, payload.activityEndMinutes, payload.activityDurationMinutes))
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyCatalogDecision(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val catalogId = payload.catalogId ?: return false
        val state = payload.decisionState ?: return false
        if (state !in setOf(TripCatalogStates.UNREVIEWED, TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED)) return false
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getCatalogDecision(payload.tripId, catalogId)
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertCatalogDecision(TripCatalogDecisionEntity(payload.tripId, catalogId, state, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        reconcileCatalogPreparation(dao, payload.tripId, catalogId)
        return true
    }

    private suspend fun applyService(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val serviceType = payload.serviceType ?: return false
        if (serviceType !in com.majyd.casa.data.model.TripServiceType.entries.map { it.name }) return false
        if (!payload.deleted) {
            if (trip.deleted) return false
            val links = runCatching {
                json.decodeFromString(ListSerializer(com.majyd.casa.data.model.TripServiceLink.serializer()), payload.linksJson)
            }.getOrNull() ?: return false
            if (!com.majyd.casa.data.model.TripServiceRules.hasValidStructure(
                    payload.title, payload.currencyCode, payload.serviceStartDate, payload.serviceEndDate,
                    payload.serviceStartMinutes, payload.serviceEndMinutes, payload.totalAmountMinor,
                    payload.paidAmountMinor, payload.paymentDueDate, links,
                )) return false
            val participants = runCatching { json.decodeFromString(ListSerializer(String.serializer()), trip.participantIdsJson).toSet() }.getOrDefault(emptySet())
            val serviceParticipants = runCatching { json.decodeFromString(ListSerializer(String.serializer()), payload.serviceParticipantIdsJson).toSet() }.getOrNull() ?: return false
            if (serviceParticipants.any { it !in participants }) return false
        }
        val local = dao.getService(payload.id)
        if (local != null && local.tripId != payload.tripId) return false
        if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
            dao.upsertService(TripServiceEntity(
                id = payload.id, tripId = payload.tripId, serviceType = serviceType, title = payload.title, provider = payload.provider,
                confirmationCode = payload.confirmationCode, startDate = payload.serviceStartDate, endDate = payload.serviceEndDate,
                startMinutes = payload.serviceStartMinutes, endMinutes = payload.serviceEndMinutes, location = payload.location,
                contactPhone = payload.contactPhone, contactEmail = payload.contactEmail, notes = payload.notes,
                participantsJson = payload.serviceParticipantIdsJson, currencyCode = payload.currencyCode.uppercase(),
                totalAmountMinor = payload.totalAmountMinor, paidAmountMinor = payload.paidAmountMinor, paymentDueDate = payload.paymentDueDate,
                cancellationInfo = payload.cancellationInfo, linksJson = payload.linksJson,
                relatedActivityIdsJson = payload.relatedActivityIdsJson, relatedPreparationIdsJson = payload.relatedPreparationIdsJson,
                deleted = payload.deleted, createdAt = payload.createdAt, updatedAt = payload.updatedAt, version = payload.version,
                updatedByDevice = payload.updatedByDevice.ifBlank { operation.deviceId },
            ))
            if (payload.deleted) {
                dao.getActiveServiceDocuments(payload.id).forEach { document ->
                    dao.upsertServiceDocument(document.copy(deleted = true, cleanupPending = true))
                    if (dao.countActiveAttachmentReferences(document.attachmentId) == 0) dao.markAttachmentCleanupPending(document.attachmentId)
                }
            }
        }
        return true
    }

    /** Catalog decisions define whether a linked task is active; the catalog operation remains the sync source of truth. */
    private suspend fun reconcileCatalogPreparation(
        dao: com.majyd.casa.data.local.dao.TripDao,
        tripId: String,
        catalogId: String,
    ) {
        val entry = TripCatalog.entryById[catalogId] ?: return
        val decision = dao.getCatalogDecision(tripId, catalogId)
        val required = decision != null && !decision.deleted && decision.state == TripCatalogStates.REQUIRED
        val active = dao.getActivePreparationByCatalogId(tripId, catalogId)
        val stored = active ?: dao.getPreparationByCatalogId(tripId, catalogId)
        if (!required) {
            if (active != null) dao.upsertPreparation(active.copy(deleted = true, activeCatalogKey = null))
            return
        }

        if (stored == null) {
            val source = requireNotNull(decision)
            dao.upsertPreparation(
                TripPreparationEntity(
                    id = "prep:$tripId:$catalogId",
                    tripId = tripId,
                    name = entry.name,
                    category = entry.category,
                    description = "",
                    dueDate = null,
                    completed = catalogId == TripCatalog.PACKING_PREPARATION_ID && isPackingComplete(dao, tripId),
                    catalogId = catalogId,
                    activeCatalogKey = catalogId,
                    deleted = false,
                    createdAt = source.createdAt,
                    updatedAt = source.updatedAt,
                    version = 0,
                    updatedByDevice = source.updatedByDevice,
                ),
            )
        } else if (stored.deleted || stored.activeCatalogKey != catalogId) {
            dao.upsertPreparation(stored.copy(deleted = false, activeCatalogKey = catalogId))
        }
        if (catalogId == TripCatalog.PACKING_PREPARATION_ID) reconcilePackingCompletion(dao, tripId)
    }

    /** Completion is a deterministic projection of the merged active luggage rows, not a second user conflict. */
    private suspend fun reconcilePackingCompletion(dao: com.majyd.casa.data.local.dao.TripDao, tripId: String) {
        val decision = dao.getCatalogDecision(tripId, TripCatalog.PACKING_PREPARATION_ID)
        if (decision == null || decision.deleted || decision.state != TripCatalogStates.REQUIRED) return
        val task = dao.getActivePreparationByCatalogId(tripId, TripCatalog.PACKING_PREPARATION_ID) ?: return
        val completed = isPackingComplete(dao, tripId)
        if (task.completed != completed) dao.upsertPreparation(task.copy(completed = completed))
    }

    private suspend fun isPackingComplete(dao: com.majyd.casa.data.local.dao.TripDao, tripId: String): Boolean {
        val active = dao.getAllLuggage(tripId).filterNot { it.deleted }
        return active.isNotEmpty() && active.all { it.prepared }
    }

    private suspend fun record(operation: SyncOperation) {
        operationRepository.record(operation.copy(applied = true))
    }
}
