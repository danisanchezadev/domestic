package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.model.TripCatalogStates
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
                        dao.upsertTrip(TripEntity(payload.id, payload.householdId, payload.name, payload.destination, payload.startDate, payload.endDate, payload.participantIdsJson, null, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
                    }
                    true
                }
                "preparation" -> applyPreparation(dao, operation, payload)
                "luggage" -> applyLuggage(dao, operation, payload)
                "activity" -> applyActivity(dao, operation, payload)
                "catalog_decision" -> applyCatalogDecision(dao, operation, payload)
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
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyLuggage(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        val local = dao.getLuggage(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertLuggage(TripLuggageEntity(payload.id, payload.tripId, payload.name, payload.quantity, payload.prepared, payload.sourceKey, payload.sourceKey?.takeUnless { payload.deleted }, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyActivity(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        val trip = dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        if (trip.deleted && !payload.deleted) return false
        if (payload.dayIndex < 0 || (payload.startMinutes != null && payload.startMinutes !in 0..1439) || (payload.activityEndMinutes != null && payload.activityEndMinutes !in 0..1439) || !TripDateRules.isValidInterval(trip.startDate, trip.endDate) || !TripDateRules.isWithinTrip(trip.startDate, trip.endDate, payload.activityDateEpochDay) || (TripDateRules.dayCount(trip.startDate, trip.endDate)?.let { payload.dayIndex.toLong() >= it } == true)) return false
        val local = dao.getActivity(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertActivity(TripActivityEntity(payload.id, payload.tripId, payload.dayIndex, payload.startMinutes, payload.title, payload.type, payload.location, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }, payload.activityDateEpochDay, payload.activityEndMinutes, payload.activityDurationMinutes))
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
        return true
    }

    private suspend fun record(operation: SyncOperation) {
        operationRepository.record(operation.copy(applied = true))
    }
}
