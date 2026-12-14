package com.majyd.casa.data.repository

import androidx.room.withTransaction
import com.majyd.casa.data.local.dao.TripDao
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.TripSyncPayload
import com.majyd.casa.sync.TripSyncPayloadCodec
import com.majyd.casa.util.Normalizer
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomTripRepository @Inject constructor(
    private val database: CasaDatabase,
    private val dao: TripDao,
    private val deviceManager: DeviceManager,
    private val syncOperationRepository: SyncOperationRepository,
) : TripRepository {
    override fun observeTrips(): Flow<List<TripItem>> = dao.observeTrips().map { list -> list.map { it.toModel() } }
    override fun observePreparation(tripId: String): Flow<List<TripPreparationItem>> = dao.observePreparation(tripId).map { list -> list.map { TripPreparationItem(it.id, it.tripId, it.name, it.category, it.completed, it.catalogId) } }
    override fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>> = dao.observeLuggage(tripId).map { list -> list.map { TripLuggageItem(it.id, it.tripId, it.name, it.quantity, it.prepared, it.sourceKey) } }
    override fun observeActivities(tripId: String): Flow<List<TripActivityItem>> = dao.observeActivities(tripId).map { list -> list.map { TripActivityItem(it.id, it.tripId, it.dayIndex, it.startMinutes, it.title, it.type, it.location) } }

    override suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem? = database.withTransaction {
        if (name.isBlank() || (startDate != null && endDate != null && endDate < startDate)) return@withTransaction null
        val device = deviceManager.ensureDevice()
        val current = id?.let { dao.getTrip(it) }
        if (current != null && (current.householdId != device.householdId || current.deleted)) return@withTransaction null
        val now = System.currentTimeMillis()
        val entity = TripEntity(current?.id ?: UUID.randomUUID().toString(), device.householdId, name.trim(), destination.trim(), startDate, endDate, encode(participantIds), current?.coverImageBase64, notes.trim(), false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId)
        dao.upsertTrip(entity)
        enqueueTrip(entity, if (current == null) "CREATE" else "UPDATE")
        entity.toModel()
    }

    override suspend fun deleteTrip(id: String) = database.withTransaction {
        val device = deviceManager.ensureDevice()
        val trip = dao.getTripForHousehold(id, device.householdId) ?: return@withTransaction
        if (trip.deleted) return@withTransaction
        val now = System.currentTimeMillis()
        val updatedTrip = trip.copy(deleted = true, updatedAt = now, version = trip.version + 1, updatedByDevice = device.deviceId)
        dao.upsertTrip(updatedTrip)
        enqueueTrip(updatedTrip, "DELETE")
        dao.getAllPreparation(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertPreparation(deleted)
            enqueuePreparation(deleted, "DELETE")
        }
        dao.getAllLuggage(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertLuggage(deleted)
            enqueueLuggage(deleted, "DELETE")
        }
        dao.getAllActivities(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertActivity(deleted)
            enqueueActivity(deleted, "DELETE")
        }
    }

    override suspend fun savePreparation(id: String?, tripId: String, name: String, category: String, completed: Boolean, catalogId: String?): Boolean = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withTransaction false
        val now = System.currentTimeMillis()
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(tripId, device.householdId) == null) return@withTransaction false
        if (id == null && catalogId != null && dao.getActivePreparationByCatalogId(tripId, catalogId) != null) return@withTransaction false
        val current = id?.let { dao.getPreparation(it) }
        if (current != null && current.tripId != tripId) return@withTransaction false
        val item = if (current == null) {
            TripPreparationEntity(UUID.randomUUID().toString(), tripId, cleanName, category, "", null, completed, catalogId, false, now, now, 1, device.deviceId)
        } else {
            current.copy(name = cleanName, category = category, completed = completed, catalogId = catalogId ?: current.catalogId, deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        }
        dao.upsertPreparation(item)
        enqueuePreparation(item, if (current == null) "CREATE" else "UPDATE")
        true
    }
    override suspend fun setPreparationCompleted(id: String, completed: Boolean) = database.withTransaction {
        val current = dao.getPreparation(id) ?: return@withTransaction
        if (current.deleted || current.completed == completed) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(completed = completed, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "UPDATE")
    }
    override suspend fun saveLuggage(id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean, sourceKey: String?): Boolean = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withTransaction false
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(tripId, device.householdId) == null) return@withTransaction false
        if (id == null && sourceKey != null && dao.getActiveLuggageBySourceKey(tripId, sourceKey) != null) return@withTransaction false
        val current = id?.let { dao.getLuggage(it) }
        if (current != null && current.tripId != tripId) return@withTransaction false
        val now = System.currentTimeMillis()
        val item = if (current == null) TripLuggageEntity(UUID.randomUUID().toString(), tripId, cleanName, quantity.coerceAtLeast(1), prepared, sourceKey, false, now, now, 1, device.deviceId) else current.copy(name = cleanName, quantity = quantity.coerceAtLeast(1), prepared = prepared, sourceKey = sourceKey ?: current.sourceKey, deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(item)
        enqueueLuggage(item, if (current == null) "CREATE" else "UPDATE")
        true
    }
    override suspend fun setLuggagePrepared(id: String, prepared: Boolean) = database.withTransaction {
        val current = dao.getLuggage(id) ?: return@withTransaction
        if (current.deleted || current.prepared == prepared) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(prepared = prepared, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(updated)
        enqueueLuggage(updated, "UPDATE")
    }
    override suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String) = database.withTransaction {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || dayIndex < 0 || (startMinutes != null && startMinutes !in 0..1439)) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(tripId, device.householdId) == null) return@withTransaction
        val current = id?.let { dao.getActivity(it) }
        if (current != null && current.tripId != tripId) return@withTransaction
        val now = System.currentTimeMillis()
        val item = if (current == null) TripActivityEntity(UUID.randomUUID().toString(), tripId, dayIndex, startMinutes, cleanTitle, type.trim().ifBlank { "Actividad" }, location.trim(), "", false, now, now, 1, device.deviceId) else current.copy(dayIndex = dayIndex, startMinutes = startMinutes, title = cleanTitle, type = type.trim().ifBlank { current.type }, location = location.trim(), deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(item)
        enqueueActivity(item, if (current == null) "CREATE" else "UPDATE")
    }

    private fun TripEntity.toModel() = TripItem(id, name, destination, startDate, endDate, decode(participantIdsJson), notes)
    private fun encode(ids: Set<String>) = Json.encodeToString(ListSerializer(String.serializer()), ids.toList())
    private fun decode(value: String) = runCatching { Json.decodeFromString(ListSerializer(String.serializer()), value).toSet() }.getOrDefault(emptySet())

    private suspend fun enqueueTrip(item: TripEntity, operationType: String) {
        syncOperationRepository.enqueue(item.householdId, item.updatedByDevice, "trip", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("trip", item.id, item.householdId, name = item.name, destination = item.destination, startDate = item.startDate, endDate = item.endDate, participantIdsJson = item.participantIdsJson, notes = item.notes, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueuePreparation(item: TripPreparationEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_preparation", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("preparation", item.id, householdId, tripId = item.tripId, name = item.name, category = item.category, notes = item.description, dueDate = item.dueDate, completed = item.completed, catalogId = item.catalogId, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueLuggage(item: TripLuggageEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_luggage", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("luggage", item.id, householdId, tripId = item.tripId, name = item.name, quantity = item.quantity, prepared = item.prepared, sourceKey = item.sourceKey, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueActivity(item: TripActivityEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_activity", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("activity", item.id, householdId, tripId = item.tripId, dayIndex = item.dayIndex, startMinutes = item.startMinutes, title = item.title, type = item.type, location = item.location, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }
}
