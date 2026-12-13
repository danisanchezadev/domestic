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
    override fun observePreparation(tripId: String): Flow<List<TripPreparationItem>> = dao.observePreparation(tripId).map { list -> list.map { TripPreparationItem(it.id, it.tripId, it.name, it.category, it.completed) } }
    override fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>> = dao.observeLuggage(tripId).map { list -> list.map { TripLuggageItem(it.id, it.tripId, it.name, it.quantity, it.prepared) } }
    override fun observeActivities(tripId: String): Flow<List<TripActivityItem>> = dao.observeActivities(tripId).map { list -> list.map { TripActivityItem(it.id, it.tripId, it.dayIndex, it.startMinutes, it.title, it.type, it.location) } }

    override suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem? = database.withTransaction {
        if (name.isBlank() || (startDate != null && endDate != null && endDate < startDate)) return@withTransaction null
        val device = deviceManager.ensureDevice()
        val current = id?.let { dao.getTrip(it) }
        val now = System.currentTimeMillis()
        val entity = TripEntity(current?.id ?: UUID.randomUUID().toString(), device.householdId, name.trim(), destination.trim(), startDate, endDate, encode(participantIds), null, notes.trim(), false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId)
        dao.upsertTrip(entity)
        enqueueTrip(entity, if (current == null) "CREATE" else "UPDATE")
        entity.toModel()
    }

    override suspend fun deleteTrip(id: String) { dao.getTrip(id)?.let { val updated = it.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = it.version + 1, updatedByDevice = deviceManager.ensureDevice().deviceId); dao.upsertTrip(updated); enqueueTrip(updated, "DELETE") } }

    override suspend fun savePreparation(id: String?, tripId: String, name: String, category: String, completed: Boolean) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        if (id == null && dao.getActivePreparationByName(tripId, cleanName) != null) return
        val now = System.currentTimeMillis()
        val device = deviceManager.ensureDevice()
        val item = TripPreparationEntity(id ?: UUID.randomUUID().toString(), tripId, cleanName, category, "", null, completed, null, false, now, now, 1, device.deviceId)
        dao.upsertPreparation(item)
        enqueuePreparation(item, if (id == null) "CREATE" else "UPDATE")
    }
    override suspend fun setPreparationCompleted(id: String, completed: Boolean) { dao.setPreparationCompleted(id, completed, System.currentTimeMillis()) }
    override suspend fun saveLuggage(id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean) { val now = System.currentTimeMillis(); val device = deviceManager.ensureDevice(); val item = TripLuggageEntity(id ?: UUID.randomUUID().toString(), tripId, name.trim(), quantity.coerceAtLeast(1), prepared, null, false, now, now, 1, device.deviceId); dao.upsertLuggage(item); enqueueLuggage(item, "CREATE") }
    override suspend fun setLuggagePrepared(id: String, prepared: Boolean) { dao.setLuggagePrepared(id, prepared, System.currentTimeMillis()) }
    override suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String) { val now = System.currentTimeMillis(); val device = deviceManager.ensureDevice(); val item = TripActivityEntity(id ?: UUID.randomUUID().toString(), tripId, dayIndex, startMinutes, title.trim(), type, location.trim(), "", false, now, now, 1, device.deviceId); dao.upsertActivity(item); enqueueActivity(item, "CREATE") }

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
