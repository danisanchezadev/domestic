package com.majyd.casa.sync

import androidx.room.withTransaction
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TripSyncApplier @Inject constructor(
    private val database: CasaDatabase,
    private val operationRepository: SyncOperationRepository,
) {
    private val conflictResolver = DeterministicConflictResolver()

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
                else -> return@withTransaction false
            }
            if (operation.entityType != expectedType) return@withTransaction false
            val dao = database.tripDao()
            val accepted = when (payload.kind) {
                "trip" -> {
                    val local = dao.getTrip(payload.id)
                    if (local == null || local.householdId != payload.householdId || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId })) {
                        dao.upsertTrip(TripEntity(payload.id, payload.householdId, payload.name, payload.destination, payload.startDate, payload.endDate, payload.participantIdsJson, null, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
                    }
                    true
                }
                "preparation" -> applyPreparation(dao, operation, payload)
                "luggage" -> applyLuggage(dao, operation, payload)
                "activity" -> applyActivity(dao, operation, payload)
                else -> return@withTransaction false
            }
            if (accepted) record(operation)
            accepted
        }
    }

    private suspend fun applyPreparation(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val local = dao.getPreparation(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertPreparation(TripPreparationEntity(payload.id, payload.tripId, payload.name, payload.category, payload.notes, payload.dueDate, payload.completed, payload.catalogId, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyLuggage(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val local = dao.getLuggage(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertLuggage(TripLuggageEntity(payload.id, payload.tripId, payload.name, payload.quantity, payload.prepared, payload.sourceKey, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun applyActivity(dao: com.majyd.casa.data.local.dao.TripDao, operation: SyncOperation, payload: TripSyncPayload): Boolean {
        dao.getTripForHousehold(payload.tripId, payload.householdId) ?: return false
        val local = dao.getActivity(payload.id)
        if (local == null || (local.tripId == payload.tripId && conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice.ifBlank { operation.deviceId }))) {
            dao.upsertActivity(TripActivityEntity(payload.id, payload.tripId, payload.dayIndex, payload.startMinutes, payload.title, payload.type, payload.location, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice.ifBlank { operation.deviceId }))
        }
        return local == null || local.tripId == payload.tripId
    }

    private suspend fun record(operation: SyncOperation) {
        operationRepository.record(operation.copy(applied = true))
    }
}
