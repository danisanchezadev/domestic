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
            val dao = database.tripDao()
            when (payload.kind) {
                "trip" -> {
                    val local = dao.getTrip(payload.id)
                    if (local == null || conflictResolver.incomingWins(local.version, local.updatedAt, local.updatedByDevice, payload.version, payload.updatedAt, payload.updatedByDevice)) {
                        dao.upsertTrip(TripEntity(payload.id, payload.householdId, payload.name, payload.destination, payload.startDate, payload.endDate, payload.participantIdsJson, null, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice))
                    }
                }
                "preparation" -> dao.upsertPreparation(TripPreparationEntity(payload.id, payload.tripId, payload.name, payload.category, payload.notes, payload.dueDate, payload.completed, payload.catalogId, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice))
                "luggage" -> dao.upsertLuggage(TripLuggageEntity(payload.id, payload.tripId, payload.name, payload.quantity, payload.prepared, payload.sourceKey, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice))
                "activity" -> dao.upsertActivity(TripActivityEntity(payload.id, payload.tripId, payload.dayIndex, payload.startMinutes, payload.title, payload.type, payload.location, payload.notes, payload.deleted, payload.createdAt, payload.updatedAt, payload.version, payload.updatedByDevice))
                else -> return@withTransaction false
            }
            operationRepository.record(operation.copy(applied = true))
            true
        }
    }
}
