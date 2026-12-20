package com.majyd.casa.data.repository

import androidx.room.withTransaction
import com.majyd.casa.data.local.dao.TripDao
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.local.entities.TripCatalogDecisionEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripLuggageItem
import com.majyd.casa.data.model.TripLuggageCategories
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceType
import com.majyd.casa.data.model.TripServiceLink
import com.majyd.casa.data.model.TripServiceSaveResult
import com.majyd.casa.data.model.TripDateRules
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.TripSyncPayload
import com.majyd.casa.sync.TripSyncPayloadCodec
import com.majyd.casa.util.Normalizer
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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
    override fun observeTrips(): Flow<List<TripItem>> = deviceManager.observeDevice().flatMapLatest { device ->
        if (device == null) flowOf(emptyList()) else dao.observeTrips(device.householdId).map { list -> list.map { it.toModel() } }
    }
    override fun observePreparation(tripId: String): Flow<List<TripPreparationItem>> = dao.observePreparation(tripId).map { list -> list.map { it.toModel() } }
    override fun observeLuggage(tripId: String): Flow<List<TripLuggageItem>> = dao.observeLuggage(tripId).map { list -> list.map { TripLuggageItem(it.id, it.tripId, it.name, it.quantity, it.prepared, it.sourceKey, it.category, it.version) } }
    override fun observeActivities(tripId: String): Flow<List<TripActivityItem>> = dao.observeActivities(tripId).map { list -> list.map { TripActivityItem(it.id, it.tripId, it.dayIndex, it.startMinutes, it.title, it.type, it.location, it.dateEpochDay, it.endMinutes, it.durationMinutes, it.notes) } }
    override fun observeCatalogDecisions(tripId: String): Flow<List<TripCatalogDecisionItem>> = dao.observeCatalogDecisions(tripId).map { list -> list.map { TripCatalogDecisionItem(it.tripId, it.catalogId, it.state, it.version) } }
    override fun observeServices(tripId: String): Flow<List<TripServiceItem>> = dao.observeServices(tripId).map { rows -> rows.map { it.toServiceItem() } }

    override suspend fun saveService(existing: TripServiceItem?, draft: TripServiceItem): TripServiceSaveResult = database.withTransaction {
        val title = draft.title.trim()
        val type = draft.type.name
        val currency = draft.currencyCode.trim().uppercase()
        if (title.isBlank() || currency.length != 3 || draft.startMinutes?.let { it !in 0..1439 } == true || draft.endMinutes?.let { it !in 0..1439 } == true || (draft.startDate != null && draft.endDate != null && draft.endDate < draft.startDate) || (draft.totalAmountMinor ?: 0L) < 0 || (draft.paidAmountMinor ?: 0L) < 0 || (draft.paidAmountMinor != null && draft.totalAmountMinor != null && draft.paidAmountMinor > draft.totalAmountMinor)) return@withTransaction TripServiceSaveResult.INVALID
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(draft.tripId, device.householdId) ?: return@withTransaction TripServiceSaveResult.INVALID
        val current = existing?.id?.let { dao.getService(it) }
        if (existing != null && (current == null || current.deleted || current.tripId != draft.tripId || current.version != existing.version)) return@withTransaction TripServiceSaveResult.STALE
        if (current != null && current.tripId != draft.tripId) return@withTransaction TripServiceSaveResult.INVALID
        val participants = decode(trip.participantIdsJson)
        if (draft.participantIds.any { it !in participants }) return@withTransaction TripServiceSaveResult.INVALID
        if (draft.relatedActivityIds.any { dao.getActiveActivityId(draft.tripId, it) == null } || draft.relatedPreparationIds.any { dao.getActivePreparationId(draft.tripId, it) == null }) return@withTransaction TripServiceSaveResult.INVALID
        if (draft.links.any { link -> link.title.isBlank() || runCatching { java.net.URI(link.url).let { it.scheme in setOf("http", "https") && !it.host.isNullOrBlank() } }.getOrDefault(false).not() }) return@withTransaction TripServiceSaveResult.INVALID
        val now = System.currentTimeMillis()
        val item = TripServiceEntity(
            id = current?.id ?: UUID.randomUUID().toString(), tripId = draft.tripId, serviceType = type, title = title,
            provider = draft.provider.trim(), confirmationCode = draft.confirmationCode.trim(), startDate = draft.startDate, endDate = draft.endDate,
            startMinutes = draft.startMinutes, endMinutes = draft.endMinutes, location = draft.location.trim(), contactPhone = draft.contactPhone.trim(),
            contactEmail = draft.contactEmail.trim(), notes = draft.notes.trim(), participantsJson = encode(draft.participantIds), currencyCode = currency,
            totalAmountMinor = draft.totalAmountMinor, paidAmountMinor = draft.paidAmountMinor, paymentDueDate = draft.paymentDueDate,
            cancellationInfo = draft.cancellationInfo.trim(), linksJson = Json.encodeToString(ListSerializer(TripServiceLink.serializer()), draft.links),
            relatedActivityIdsJson = encode(draft.relatedActivityIds), relatedPreparationIdsJson = encode(draft.relatedPreparationIds), deleted = false,
            createdAt = current?.createdAt ?: now, updatedAt = now, version = (current?.version ?: 0) + 1, updatedByDevice = device.deviceId,
        )
        dao.upsertService(item)
        enqueueService(item, if (current == null) "CREATE" else "UPDATE")
        TripServiceSaveResult.SAVED
    }

    override suspend fun deleteService(id: String): Boolean = database.withTransaction {
        val current = dao.getService(id) ?: return@withTransaction false
        if (current.deleted) return@withTransaction true
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction false
        val updated = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertService(updated)
        enqueueService(updated, "DELETE")
        true
    }

    override suspend fun saveTrip(id: String?, name: String, destination: String, startDate: Long?, endDate: Long?, participantIds: Set<String>, notes: String): TripItem? = database.withTransaction {
        if (name.isBlank() || destination.isBlank() || !TripDateRules.isValidInterval(startDate, endDate)) return@withTransaction null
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
            val deleted = item.copy(deleted = true, activeCatalogKey = null, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertPreparation(deleted)
            enqueuePreparation(deleted, "DELETE")
        }
        dao.getAllLuggage(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, activeSourceKey = null, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertLuggage(deleted)
            enqueueLuggage(deleted, "DELETE")
        }
        dao.getAllActivities(id).filterNot { it.deleted }.forEach { item ->
            val deleted = item.copy(deleted = true, updatedAt = now, version = item.version + 1, updatedByDevice = device.deviceId)
            dao.upsertActivity(deleted)
            enqueueActivity(deleted, "DELETE")
        }
    }

    override suspend fun savePreparation(
        id: String?,
        expectedVersion: Long?,
        expectedCatalogDecisionVersion: Long?,
        tripId: String,
        name: String,
        category: String,
        completed: Boolean,
        catalogId: String?,
        dueDate: Long?,
        assignedPersonId: String?,
        notes: String,
    ): TripPreparationSaveResult = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank() || (dueDate != null && !TripDateRules.isValidEpochDay(dueDate))) return@withTransaction TripPreparationSaveResult.INVALID
        val now = System.currentTimeMillis()
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId) ?: return@withTransaction TripPreparationSaveResult.INVALID
        val current = id?.let { dao.getPreparation(it) }
        if (id != null && (current == null || current.tripId != tripId || current.deleted || expectedVersion == null || current.version != expectedVersion)) {
            return@withTransaction TripPreparationSaveResult.STALE
        }
        if (id == null && (expectedVersion != null || catalogId != null)) return@withTransaction TripPreparationSaveResult.INVALID
        if (current != null && current.catalogId != catalogId) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId != null && current.catalogId != catalogId) return@withTransaction TripPreparationSaveResult.INVALID
        val selectedCatalogEntry = current?.catalogId?.let(TripCatalog.entryById::get)
        if (current?.catalogId != null && selectedCatalogEntry == null) return@withTransaction TripPreparationSaveResult.INVALID
        if (selectedCatalogEntry != null && (TripCatalog.categoryId(category) != selectedCatalogEntry.categoryId || TripCatalog.categoryId(current.category) != selectedCatalogEntry.categoryId)) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId == null && TripCatalog.categoryId(category) !in TripCatalog.categoryById) return@withTransaction TripPreparationSaveResult.INVALID
        val participantIds = decode(trip.participantIdsJson)
        if (assignedPersonId != null && assignedPersonId != current?.assignedPersonId && assignedPersonId !in participantIds) return@withTransaction TripPreparationSaveResult.INVALID
        if (current?.catalogId != null) {
            val decision = dao.getCatalogDecision(tripId, current.catalogId)
            if (decision == null || decision.deleted || decision.state != TripCatalogStates.REQUIRED || expectedCatalogDecisionVersion == null || decision.version != expectedCatalogDecisionVersion) {
                return@withTransaction TripPreparationSaveResult.STALE
            }
        }
        val effectiveCompleted = if (current?.catalogId == TripCatalog.PACKING_PREPARATION_ID) packingCompleted(tripId) else current?.completed ?: completed
        val item = if (current == null) {
            TripPreparationEntity(UUID.randomUUID().toString(), tripId, cleanName, category, notes.trim(), dueDate, effectiveCompleted, null, null, false, now, now, 1, device.deviceId, assignedPersonId)
        } else {
            current.copy(
                name = cleanName,
                category = selectedCatalogEntry?.category ?: category,
                description = notes.trim(),
                dueDate = dueDate,
                completed = effectiveCompleted,
                assignedPersonId = assignedPersonId,
                updatedAt = now,
                version = current.version + 1,
                updatedByDevice = device.deviceId,
            )
        }
        dao.upsertPreparation(item)
        enqueuePreparation(item, if (current == null) "CREATE" else "UPDATE")
        TripPreparationSaveResult.SAVED
    }
    override suspend fun setPreparationCompleted(id: String, completed: Boolean) = database.withTransaction {
        val current = dao.getPreparation(id) ?: return@withTransaction
        if (current.deleted || current.completed == completed) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        if (current.catalogId == TripCatalog.PACKING_PREPARATION_ID) return@withTransaction
        val updated = current.copy(completed = completed, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "UPDATE")
    }
    override suspend fun deletePreparation(id: String) = database.withTransaction {
        val current = dao.getPreparation(id) ?: return@withTransaction
        if (current.deleted || current.catalogId != null) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(deleted = true, activeCatalogKey = null, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "DELETE")
    }
    override suspend fun saveLuggage(
        id: String?, tripId: String, name: String, quantity: Int, prepared: Boolean, sourceKey: String?, category: String, expectedVersion: Long?,
    ): TripLuggageSaveResult = database.withTransaction {
        val cleanName = name.trim()
        if (cleanName.isBlank() || quantity <= 0 || category !in TripLuggageCategories.values) return@withTransaction TripLuggageSaveResult.INVALID
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(tripId, device.householdId) == null) return@withTransaction TripLuggageSaveResult.INVALID
        var current = id?.let { dao.getLuggage(it) }
        if (id != null && (current == null || current.tripId != tripId || current.deleted || expectedVersion == null || current.version != expectedVersion)) return@withTransaction TripLuggageSaveResult.STALE
        if (id == null && expectedVersion != null) return@withTransaction TripLuggageSaveResult.INVALID
        if (id == null && sourceKey != null) {
            current = dao.getLuggageBySourceKey(tripId, sourceKey)
            if (current != null && current.tripId != tripId) return@withTransaction TripLuggageSaveResult.INVALID
            if (current != null && !current.deleted) return@withTransaction TripLuggageSaveResult.ALREADY_EXISTS
        }
        if (current != null && current.tripId != tripId) return@withTransaction TripLuggageSaveResult.INVALID
        if (id != null && current?.sourceKey != sourceKey) return@withTransaction TripLuggageSaveResult.INVALID
        val now = System.currentTimeMillis()
        val item = if (current == null) {
            TripLuggageEntity(sourceKey?.let { "luggage:$tripId:$it" } ?: UUID.randomUUID().toString(), tripId, cleanName, quantity, prepared, sourceKey, sourceKey, false, now, now, 1, device.deviceId, category)
        } else if (current.deleted) {
            current.copy(name = cleanName, quantity = quantity, prepared = false, category = category, activeSourceKey = current.sourceKey, deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        } else {
            current.copy(name = cleanName, quantity = quantity, prepared = prepared, category = category, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        }
        dao.upsertLuggage(item)
        enqueueLuggage(item, if (current == null) "CREATE" else "UPDATE")
        reconcilePackingPreparation(tripId, device.deviceId)
        TripLuggageSaveResult.SAVED
    }
    override suspend fun setLuggagePrepared(id: String, prepared: Boolean) = database.withTransaction {
        val current = dao.getLuggage(id) ?: return@withTransaction
        if (current.deleted || current.prepared == prepared) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(prepared = prepared, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(updated)
        enqueueLuggage(updated, "UPDATE")
        reconcilePackingPreparation(current.tripId, device.deviceId)
    }
    override suspend fun deleteLuggage(id: String) = database.withTransaction {
        val current = dao.getLuggage(id) ?: return@withTransaction
        if (current.deleted) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(deleted = true, activeSourceKey = null, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertLuggage(updated)
        enqueueLuggage(updated, "DELETE")
        reconcilePackingPreparation(current.tripId, device.deviceId)
    }
    override suspend fun saveActivity(id: String?, tripId: String, dayIndex: Int, startMinutes: Int?, title: String, type: String, location: String, dateEpochDay: Long?, endMinutes: Int?, durationMinutes: Int?, notes: String) = database.withTransaction {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || dayIndex < 0 || (startMinutes != null && startMinutes !in 0..1439) || (endMinutes != null && endMinutes !in 0..1439) || (durationMinutes != null && durationMinutes <= 0) || !TripDateRules.isValidEpochDay(dateEpochDay)) return@withTransaction
        val device = deviceManager.ensureDevice()
        val trip = dao.getActiveTripForHousehold(tripId, device.householdId) ?: return@withTransaction
        if (!TripDateRules.isValidInterval(trip.startDate, trip.endDate) || !TripDateRules.isWithinTrip(trip.startDate, trip.endDate, dateEpochDay)) return@withTransaction
        val tripDayCount = TripDateRules.dayCount(trip.startDate, trip.endDate)
        if (tripDayCount != null && dayIndex.toLong() >= tripDayCount) return@withTransaction
        val current = id?.let { dao.getActivity(it) }
        if (current != null && (current.tripId != tripId || current.deleted)) return@withTransaction
        val now = System.currentTimeMillis()
        val item = if (current == null) TripActivityEntity(UUID.randomUUID().toString(), tripId, dayIndex, startMinutes, cleanTitle, type.trim().ifBlank { "Actividad" }, location.trim(), notes.trim(), false, now, now, 1, device.deviceId, dateEpochDay, endMinutes, durationMinutes) else current.copy(dayIndex = dayIndex, startMinutes = startMinutes, title = cleanTitle, type = type.trim().ifBlank { current.type }, location = location.trim(), notes = notes.trim(), dateEpochDay = dateEpochDay ?: current.dateEpochDay, endMinutes = endMinutes, durationMinutes = durationMinutes, deleted = false, updatedAt = now, version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(item)
        enqueueActivity(item, if (current == null) "CREATE" else "UPDATE")
    }
    override suspend fun deleteActivity(id: String) = database.withTransaction {
        val current = dao.getActivity(id) ?: return@withTransaction
        if (current.deleted) return@withTransaction
        val device = deviceManager.ensureDevice()
        if (dao.getTripForHousehold(current.tripId, device.householdId) == null) return@withTransaction
        val updated = current.copy(deleted = true, updatedAt = System.currentTimeMillis(), version = current.version + 1, updatedByDevice = device.deviceId)
        dao.upsertActivity(updated)
        enqueueActivity(updated, "DELETE")
    }

    override suspend fun setCatalogDecision(tripId: String, catalogId: String, state: String): Boolean =
        setCatalogDecisions(tripId, listOf(catalogId), state)

    override suspend fun setCatalogDecisions(tripId: String, catalogIds: List<String>, state: String): Boolean = database.withTransaction {
        if (state !in setOf(TripCatalogStates.UNREVIEWED, TripCatalogStates.REQUIRED, TripCatalogStates.NOT_REQUIRED)) return@withTransaction false
        val entries = catalogIds.distinct().map { id -> TripCatalog.entryById[id] ?: return@withTransaction false }
        val device = deviceManager.ensureDevice()
        if (dao.getActiveTripForHousehold(tripId, device.householdId) == null) return@withTransaction false
        val now = System.currentTimeMillis()
        for (entry in entries) {
            val catalogId = entry.id
            val current = dao.getCatalogDecision(tripId, catalogId)
            if (!(current == null && state == TripCatalogStates.UNREVIEWED) && (current == null || current.state != state || current.deleted)) {
                val decision = TripCatalogDecisionEntity(tripId, catalogId, state, false, current?.createdAt ?: now, now, (current?.version ?: 0) + 1, device.deviceId)
                dao.upsertCatalogDecision(decision)
                enqueueCatalogDecision(decision, device.householdId, if (current == null) "CREATE" else "UPDATE")
            }
            val linked = dao.getActivePreparationByCatalogId(tripId, catalogId)
                ?: dao.getPreparationByCatalogId(tripId, catalogId)
            if (state == TripCatalogStates.REQUIRED) {
                val completed = if (catalogId == TripCatalog.PACKING_PREPARATION_ID) packingCompleted(tripId) else linked?.completed ?: false
                val task = if (linked == null) {
                    TripPreparationEntity(
                        id = "prep:$tripId:$catalogId",
                        tripId = tripId,
                        name = entry.name,
                        category = entry.category,
                        description = "",
                        dueDate = null,
                        completed = completed,
                        catalogId = catalogId,
                        activeCatalogKey = catalogId,
                        deleted = false,
                        createdAt = now,
                        updatedAt = now,
                        version = 1,
                        updatedByDevice = device.deviceId,
                    )
                } else if (linked.deleted) {
                    linked.copy(
                        category = entry.category,
                        completed = completed,
                        activeCatalogKey = catalogId,
                        deleted = false,
                        updatedAt = now,
                        version = linked.version + 1,
                        updatedByDevice = device.deviceId,
                    )
                } else if (linked.category != entry.category || linked.completed != completed) {
                    linked.copy(
                        category = entry.category,
                        completed = completed,
                        updatedAt = now,
                        version = linked.version + 1,
                        updatedByDevice = device.deviceId,
                    )
                } else {
                    linked
                }
                if (linked == null || linked.deleted || task != linked) {
                    dao.upsertPreparation(task)
                    enqueuePreparation(task, if (linked == null) "CREATE" else "UPDATE")
                }
            } else if (linked != null && !linked.deleted) {
                val withdrawn = linked.copy(
                    deleted = true,
                    activeCatalogKey = null,
                    updatedAt = now,
                    version = linked.version + 1,
                    updatedByDevice = device.deviceId,
                )
                dao.upsertPreparation(withdrawn)
                enqueuePreparation(withdrawn, "DELETE")
            }
        }
        true
    }

    override suspend fun reconcileMigrationRepairs() = database.withTransaction {
        val device = deviceManager.ensureDevice()
        database.tripRepairPendingDao().all().forEach { pending ->
            val published = when (pending.entityType) {
                "trip_preparation" -> dao.getPreparation(pending.entityId)?.let { item ->
                    if (dao.getTripForHousehold(item.tripId, device.householdId) == null) false
                    else { enqueuePreparation(item, "REPAIR"); true }
                } ?: true
                "trip_luggage" -> dao.getLuggage(pending.entityId)?.let { item ->
                    if (dao.getTripForHousehold(item.tripId, device.householdId) == null) false
                    else { enqueueLuggage(item, "REPAIR"); true }
                } ?: true
                else -> true
            }
            if (published) database.tripRepairPendingDao().delete(pending.entityType, pending.entityId)
        }
    }

    private fun TripEntity.toModel() = TripItem(id, name, destination, startDate, endDate, decode(participantIdsJson), notes)
    private fun TripPreparationEntity.toModel() = TripPreparationItem(
        id = id,
        tripId = tripId,
        name = name,
        category = catalogId?.let(TripCatalog.entryById::get)?.category ?: category,
        completed = completed,
        catalogId = catalogId,
        dueDate = dueDate,
        assignedPersonId = assignedPersonId,
        notes = description,
        createdAt = createdAt,
        updatedAt = updatedAt,
        version = version,
    )

    private suspend fun packingCompleted(tripId: String): Boolean {
        val activeLuggage = dao.getAllLuggage(tripId).filterNot { it.deleted }
        return activeLuggage.isNotEmpty() && activeLuggage.all { it.prepared }
    }

    private suspend fun reconcilePackingPreparation(tripId: String, deviceId: String) {
        val decision = dao.getCatalogDecision(tripId, TripCatalog.PACKING_PREPARATION_ID)
        if (decision?.state != TripCatalogStates.REQUIRED || decision.deleted) return
        val linked = dao.getActivePreparationByCatalogId(tripId, TripCatalog.PACKING_PREPARATION_ID) ?: return
        val completed = packingCompleted(tripId)
        if (linked.completed == completed) return
        val updated = linked.copy(
            completed = completed,
            updatedAt = System.currentTimeMillis(),
            version = linked.version + 1,
            updatedByDevice = deviceId,
        )
        dao.upsertPreparation(updated)
        enqueuePreparation(updated, "UPDATE")
    }

    private fun encode(ids: Set<String>) = Json.encodeToString(ListSerializer(String.serializer()), ids.toList())
    private fun decode(value: String) = runCatching { Json.decodeFromString(ListSerializer(String.serializer()), value).toSet() }.getOrDefault(emptySet())

    private suspend fun enqueueTrip(item: TripEntity, operationType: String) {
        syncOperationRepository.enqueue(item.householdId, item.updatedByDevice, "trip", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("trip", item.id, item.householdId, name = item.name, destination = item.destination, startDate = item.startDate, endDate = item.endDate, participantIdsJson = item.participantIdsJson, notes = item.notes, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueuePreparation(item: TripPreparationEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_preparation", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("preparation", item.id, householdId, tripId = item.tripId, name = item.name, category = item.category, notes = item.description, dueDate = item.dueDate, completed = item.completed, catalogId = item.catalogId, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice, assignedPersonId = item.assignedPersonId, assignedPersonIdSpecified = true)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueCatalogDecision(item: TripCatalogDecisionEntity, householdId: String, operationType: String) {
        syncOperationRepository.enqueue(
            householdId,
            item.updatedByDevice,
            "trip_catalog_decision",
            "${item.tripId}:${item.catalogId}",
            TripSyncPayloadCodec.encode(TripSyncPayload("catalog_decision", "${item.tripId}:${item.catalogId}", householdId, tripId = item.tripId, catalogId = item.catalogId, decisionState = item.state, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)),
            item.version,
            item.updatedAt,
            item.deleted,
            operationType,
        )
    }

    private suspend fun enqueueLuggage(item: TripLuggageEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_luggage", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("luggage", item.id, householdId, tripId = item.tripId, name = item.name, quantity = item.quantity, prepared = item.prepared, sourceKey = item.sourceKey, luggageCategory = item.category, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueActivity(item: TripActivityEntity, operationType: String) {
        val householdId = deviceManager.ensureDevice().householdId
        syncOperationRepository.enqueue(householdId, item.updatedByDevice, "trip_activity", item.id, TripSyncPayloadCodec.encode(TripSyncPayload("activity", item.id, householdId, tripId = item.tripId, dayIndex = item.dayIndex, startMinutes = item.startMinutes, title = item.title, type = item.type, location = item.location, notes = item.notes, activityDateEpochDay = item.dateEpochDay, activityEndMinutes = item.endMinutes, activityDurationMinutes = item.durationMinutes, deleted = item.deleted, createdAt = item.createdAt, updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice)), item.version, item.updatedAt, item.deleted, operationType)
    }

    private suspend fun enqueueService(item: TripServiceEntity, operationType: String) {
        val trip = dao.getTrip(item.tripId) ?: return
        val payload = TripSyncPayload(
            kind = "service", id = item.id, householdId = trip.householdId, tripId = item.tripId, title = item.title,
            serviceType = item.serviceType, provider = item.provider, confirmationCode = item.confirmationCode,
            serviceStartDate = item.startDate, serviceEndDate = item.endDate, serviceStartMinutes = item.startMinutes,
            serviceEndMinutes = item.endMinutes, location = item.location, contactPhone = item.contactPhone, contactEmail = item.contactEmail,
            notes = item.notes, serviceParticipantIdsJson = item.participantsJson, currencyCode = item.currencyCode,
            totalAmountMinor = item.totalAmountMinor, paidAmountMinor = item.paidAmountMinor, paymentDueDate = item.paymentDueDate,
            cancellationInfo = item.cancellationInfo, linksJson = item.linksJson, relatedActivityIdsJson = item.relatedActivityIdsJson,
            relatedPreparationIdsJson = item.relatedPreparationIdsJson, deleted = item.deleted, createdAt = item.createdAt,
            updatedAt = item.updatedAt, version = item.version, updatedByDevice = item.updatedByDevice,
        )
        syncOperationRepository.enqueue(trip.householdId, item.updatedByDevice, "trip_service", item.id, TripSyncPayloadCodec.encode(payload), item.version, item.updatedAt, item.deleted, operationType)
    }

    private fun TripServiceEntity.toServiceItem() = TripServiceItem(
        id, tripId, TripServiceType.fromId(serviceType), title, provider, confirmationCode, startDate, endDate, startMinutes, endMinutes,
        location, contactPhone, contactEmail, notes, decode(participantsJson), currencyCode, totalAmountMinor, paidAmountMinor, paymentDueDate,
        cancellationInfo, runCatching { Json.decodeFromString(ListSerializer(TripServiceLink.serializer()), linksJson) }.getOrDefault(emptyList()),
        decode(relatedActivityIdsJson), decode(relatedPreparationIdsJson), version = version,
    )
}
