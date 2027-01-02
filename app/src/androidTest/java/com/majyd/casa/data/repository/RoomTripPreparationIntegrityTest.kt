package com.majyd.casa.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripAdditionalExpenseEntity
import com.majyd.casa.data.local.entities.TripServiceEntity
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.model.DeviceIdentity
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.data.model.TripLuggageSaveResult
import com.majyd.casa.data.model.TripActivitySaveResult
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.model.TripServiceType
import com.majyd.casa.data.model.TripServiceSaveResult
import com.majyd.casa.data.model.TripAdditionalExpenseSaveResult
import com.majyd.casa.data.model.TripInformationItem
import com.majyd.casa.data.model.TripInformationSaveResult
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.RoomSyncOperationRepository
import com.majyd.casa.sync.SyncChangeNotifier
import com.majyd.casa.sync.TripSyncPayloadCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomTripPreparationIntegrityTest {
    private lateinit var database: CasaDatabase
    private lateinit var repository: RoomTripRepository

    private val identity = DeviceIdentity("device-local", HOUSEHOLD, null, "Prueba", 1, 1)
    private val deviceManager = object : DeviceManager {
        private val state = MutableStateFlow<DeviceIdentity?>(identity)
        override fun observeDevice(): Flow<DeviceIdentity?> = state
        override suspend fun ensureDevice(): DeviceIdentity = identity
        override suspend fun renameDevice(displayName: String) = identity.copy(displayName = displayName)
        override suspend fun assignPerson(personId: String?) = identity.copy(assignedPersonId = personId)
        override suspend fun joinHousehold(householdId: String) = identity.copy(householdId = householdId)
    }

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        val attachmentStore = TripAttachmentStore(context)
        val captureRepository = RoomActivityCaptureRepository(database, database.activityCaptureDao(), database.tripDao(), deviceManager, attachmentStore)
        repository = RoomTripRepository(database, database.tripDao(), deviceManager, RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier()), attachmentStore, captureRepository)
        database.tripDao().upsertTrip(TripEntity("trip-integrity", HOUSEHOLD, "Viaje", "Destino", 20_000, 20_002, "[\"person-1\"]", null, "", false, 1, 1, 1, "device-local"))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun freeTextInformationAppendsEditsReordersAndDeletesWithoutChangingOtherTripData() = runBlocking {
        assertEquals(TripInformationSaveResult.SAVED, repository.saveInformation(null, TRIP_ID, "Localizador", "ABC123"))
        assertEquals(TripInformationSaveResult.SAVED, repository.saveInformation(null, TRIP_ID, "Hotel", "Entrada desde las 15:00"))
        val initial = database.tripDao().getActiveInformation(TRIP_ID).map {
            TripInformationItem(it.id, it.tripId, it.name, it.information, it.position, it.version)
        }
        assertEquals(listOf("Localizador", "Hotel"), initial.map { it.name })
        assertEquals(listOf(0, 1), initial.map { it.position })

        val edited = initial[0].copy(name = "Código de reserva", information = "ABC123\nConservar línea", version = initial[0].version)
        assertEquals(TripInformationSaveResult.SAVED, repository.saveInformation(edited, TRIP_ID, edited.name, edited.information))
        assertEquals(TripInformationSaveResult.STALE, repository.saveInformation(edited, TRIP_ID, "Obsoleto", "No debe guardar"))

        val current = database.tripDao().getActiveInformation(TRIP_ID).map {
            TripInformationItem(it.id, it.tripId, it.name, it.information, it.position, it.version)
        }
        assertTrue(repository.reorderInformation(TRIP_ID, current.reversed()))
        assertEquals(listOf("Hotel", "Código de reserva"), database.tripDao().getActiveInformation(TRIP_ID).map { it.name })
        val toDelete = database.tripDao().getActiveInformation(TRIP_ID).first()
        assertEquals(TripInformationSaveResult.SAVED, repository.deleteInformation(TripInformationItem(toDelete.id, toDelete.tripId, toDelete.name, toDelete.information, toDelete.position, toDelete.version)))
        assertEquals(listOf("Código de reserva"), database.tripDao().getActiveInformation(TRIP_ID).map { it.name })
        assertFalse(database.tripDao().getInformation(toDelete.id)?.deleted == false)
    }

    @Test
    fun savingAnEditedTaskAfterRemoteWithdrawalCannotReactivateIt() = runBlocking {
        val catalog = TripCatalog.entries.first()
        assertTrue(repository.setCatalogDecision(TRIP_ID, catalog.id, TripCatalogStates.REQUIRED))
        val decisionVersion = requireNotNull(database.tripDao().getCatalogDecision(TRIP_ID, catalog.id)).version
        val original = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, catalog.id))
        val edited = repository.savePreparation(
            id = original.id,
            expectedVersion = original.version,
            expectedCatalogDecisionVersion = decisionVersion,
            tripId = TRIP_ID,
            name = "Preparativo editado",
            category = original.category,
            catalogId = original.catalogId,
            assignedPersonId = "person-1",
            dueDate = 20_001,
            notes = "Nota que se conserva",
        )
        assertEquals(TripPreparationSaveResult.SAVED, edited)
        val beforeWithdrawal = requireNotNull(database.tripDao().getPreparation(original.id))
        assertTrue(repository.setCatalogDecision(TRIP_ID, catalog.id, TripCatalogStates.NOT_REQUIRED))

        val staleSave = repository.savePreparation(
            id = original.id,
            expectedVersion = beforeWithdrawal.version,
            expectedCatalogDecisionVersion = decisionVersion,
            tripId = TRIP_ID,
            name = "Texto que no debe resucitar",
            category = original.category,
            catalogId = original.catalogId,
            assignedPersonId = "person-1",
            dueDate = 20_002,
            notes = "No sobrescribir",
        )

        assertEquals(TripPreparationSaveResult.STALE, staleSave)
        val withdrawn = requireNotNull(database.tripDao().getPreparation(original.id))
        assertTrue(withdrawn.deleted)
        assertEquals("Preparativo editado", withdrawn.name)
        assertEquals("Nota que se conserva", withdrawn.description)
        assertEquals(20_001L, withdrawn.dueDate)
        assertEquals("person-1", withdrawn.assignedPersonId)
    }

    @Test
    fun staleVersionAndCatalogIdentityMismatchAreRejectedWithoutOverwritingRemoteFields() = runBlocking {
        val firstCatalog = TripCatalog.entries.first()
        val secondCatalog = TripCatalog.entries.first { it.id != firstCatalog.id }
        assertTrue(repository.setCatalogDecision(TRIP_ID, firstCatalog.id, TripCatalogStates.REQUIRED))
        val decisionVersion = requireNotNull(database.tripDao().getCatalogDecision(TRIP_ID, firstCatalog.id)).version
        val current = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, firstCatalog.id))
        val remotelyUpdated = current.copy(name = "Actualizado remotamente", description = "Nota remota", version = current.version + 1)
        database.tripDao().upsertPreparation(remotelyUpdated)

        val stale = repository.savePreparation(
            id = current.id,
            expectedVersion = current.version,
            expectedCatalogDecisionVersion = decisionVersion,
            tripId = TRIP_ID,
            name = "Valor obsoleto",
            category = current.category,
            catalogId = current.catalogId,
            notes = "Nota obsoleta",
        )
        val changedLink = repository.savePreparation(
            id = current.id,
            expectedVersion = remotelyUpdated.version,
            expectedCatalogDecisionVersion = decisionVersion,
            tripId = TRIP_ID,
            name = current.name,
            category = secondCatalog.category,
            catalogId = secondCatalog.id,
        )

        assertEquals(TripPreparationSaveResult.STALE, stale)
        assertEquals(TripPreparationSaveResult.INVALID, changedLink)
        val preserved = requireNotNull(database.tripDao().getPreparation(current.id))
        assertEquals("Actualizado remotamente", preserved.name)
        assertEquals("Nota remota", preserved.description)
        assertEquals(firstCatalog.id, preserved.catalogId)
    }

    @Test
    fun withdrawalThenRecoveryMakesAnAlreadyOpenCatalogTaskFormStale() = runBlocking {
        val entry = TripCatalog.entries.first()
        assertTrue(repository.setCatalogDecision(TRIP_ID, entry.id, TripCatalogStates.REQUIRED))
        val openedDecision = requireNotNull(database.tripDao().getCatalogDecision(TRIP_ID, entry.id))
        val openedTask = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, entry.id))

        database.tripDao().upsertCatalogDecision(openedDecision.copy(state = TripCatalogStates.NOT_REQUIRED, version = openedDecision.version + 1))
        database.tripDao().upsertPreparation(openedTask.copy(deleted = true, activeCatalogKey = null))
        database.tripDao().upsertCatalogDecision(openedDecision.copy(state = TripCatalogStates.REQUIRED, version = openedDecision.version + 2))
        database.tripDao().upsertPreparation(openedTask.copy(deleted = false, activeCatalogKey = entry.id))

        val stale = repository.savePreparation(
            id = openedTask.id,
            expectedVersion = openedTask.version,
            expectedCatalogDecisionVersion = openedDecision.version,
            tripId = TRIP_ID,
            name = "Texto del formulario antiguo",
            category = openedTask.category,
            catalogId = openedTask.catalogId,
            notes = "No sobrescribir",
        )

        assertEquals(TripPreparationSaveResult.STALE, stale)
        assertEquals(openedTask.name, database.tripDao().getPreparation(openedTask.id)?.name)
    }

    @Test
    fun legacyRenamedCategoryAliasCanBeEditedAndIsNormalized() = runBlocking {
        val entry = TripCatalog.entries.first { it.category == "Documentación personal" }
        assertTrue(repository.setCatalogDecision(TRIP_ID, entry.id, TripCatalogStates.REQUIRED))
        val decisionVersion = requireNotNull(database.tripDao().getCatalogDecision(TRIP_ID, entry.id)).version
        val original = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, entry.id))
        database.tripDao().upsertPreparation(original.copy(category = "Documentacion personal"))

        val result = repository.savePreparation(
            id = original.id,
            expectedVersion = original.version,
            expectedCatalogDecisionVersion = decisionVersion,
            tripId = TRIP_ID,
            name = "Nombre histórico conservado",
            category = "Documentacion personal",
            catalogId = entry.id,
        )

        assertEquals(TripPreparationSaveResult.SAVED, result)
        assertEquals(entry.category, database.tripDao().getPreparation(original.id)?.category)
    }

    @Test
    fun savingAndDeletingAServiceActivityUpdatesTheSyncedRelationshipAtomically() = runBlocking {
        val stay = TripServiceItem(
            id = "",
            tripId = TRIP_ID,
            type = TripServiceType.HOTEL,
            title = "Hotel de prueba",
            startDate = 20_000,
            endDate = 20_002,
            startMinutes = 15 * 60,
            endMinutes = 11 * 60,
            location = "Centro",
        )
        assertEquals(TripServiceSaveResult.SAVED, repository.saveService(null, stay))
        val persistedService = requireNotNull(database.tripDao().getAllServicesForTrip(TRIP_ID).singleOrNull())

        assertEquals(
            TripActivitySaveResult.SAVED,
            repository.saveActivity(
                id = null,
                tripId = TRIP_ID,
                dayIndex = 0,
                startMinutes = 15 * 60,
                title = "Check-in · Hotel de prueba",
                type = "CHECK_IN",
                location = "Centro",
                dateEpochDay = 20_000,
                linkedServiceId = persistedService.id,
            ),
        )
        val activity = requireNotNull(database.tripDao().getAllActivities(TRIP_ID).singleOrNull())
        val linkedService = requireNotNull(database.tripDao().getService(persistedService.id))
        assertTrue(linkedService.relatedActivityIdsJson.contains(activity.id))
        assertEquals(2L, linkedService.version)

        assertTrue(repository.deleteActivity(activity.id))
        val unlinkedService = requireNotNull(database.tripDao().getService(persistedService.id))
        assertFalse(unlinkedService.relatedActivityIdsJson.contains(activity.id))
        assertEquals(3L, unlinkedService.version)
    }

    @Test
    fun explicitCatalogRecoveryPreservesIdentityAndCustomData() = runBlocking {
        val entry = TripCatalog.entries.first()
        assertTrue(repository.setCatalogDecision(TRIP_ID, entry.id, TripCatalogStates.REQUIRED))
        val original = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, entry.id))
        val edited = original.copy(description = "Histórico", dueDate = 20_001, assignedPersonId = "person-1", version = original.version + 1)
        database.tripDao().upsertPreparation(edited)
        assertTrue(repository.setCatalogDecision(TRIP_ID, entry.id, TripCatalogStates.NOT_REQUIRED))
        assertTrue(requireNotNull(database.tripDao().getPreparation(original.id)).deleted)

        assertTrue(repository.setCatalogDecision(TRIP_ID, entry.id, TripCatalogStates.REQUIRED))
        val recovered = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, entry.id))

        assertEquals(original.id, recovered.id)
        assertEquals("Histórico", recovered.description)
        assertEquals(20_001L, recovered.dueDate)
        assertEquals("person-1", recovered.assignedPersonId)
        assertTrue(recovered.version > edited.version)
    }

    @Test
    fun luggageImportDoesNotOverwriteExistingCustomChangesOrPreparedState() = runBlocking {
        assertEquals(TripLuggageSaveResult.SAVED, repository.saveLuggage(null, TRIP_ID, "Camisas", 4, sourceKey = "general:camisetas", category = "Ropa"))
        val saved = requireNotNull(database.tripDao().getActiveLuggageBySourceKey(TRIP_ID, "general:camisetas"))
        repository.setLuggagePrepared(saved.id, true)
        val current = requireNotNull(database.tripDao().getLuggage(saved.id))
        val duplicateImport = repository.saveLuggage(null, TRIP_ID, "Camisetas", 1, sourceKey = "general:camisetas", category = "Otros")
        assertEquals(TripLuggageSaveResult.ALREADY_EXISTS, duplicateImport)
        val preserved = requireNotNull(database.tripDao().getLuggage(saved.id))
        assertEquals("Camisas", preserved.name)
        assertEquals(4, preserved.quantity)
        assertEquals("Ropa", preserved.category)
        assertTrue(preserved.prepared)

        assertEquals(TripLuggageSaveResult.STALE, repository.saveLuggage(saved.id, TRIP_ID, "Obsoleto", 2, category = "Ropa", expectedVersion = current.version - 1))
        assertEquals("Camisas", database.tripDao().getLuggage(saved.id)?.name)
    }

    @Test
    fun staleLuggageEditorCannotResurrectDeletedItem() = runBlocking {
        assertEquals(TripLuggageSaveResult.SAVED, repository.saveLuggage(null, TRIP_ID, "Pasaporte", 1, sourceKey = "general:pasaporte", category = "Documentación"))
        val item = requireNotNull(database.tripDao().getActiveLuggageBySourceKey(TRIP_ID, "general:pasaporte"))
        repository.deleteLuggage(item.id)
        assertEquals(TripLuggageSaveResult.STALE, repository.saveLuggage(item.id, TRIP_ID, "Pasaporte editado", 1, category = "Documentación", expectedVersion = item.version))
        val deleted = requireNotNull(database.tripDao().getLuggage(item.id))
        assertTrue(deleted.deleted)
        assertEquals("Pasaporte", deleted.name)
    }

    @Test
    fun serviceSavePreservesTypedFieldsAndRejectsStaleEdits() = runBlocking {
        val draft = TripServiceItem("", TRIP_ID, TripServiceType.HOTEL, "Hotel de prueba", provider = "Proveedor", confirmationCode = "ABC123", location = "Calle 1", currencyCode = "EUR", totalAmountMinor = 12550, paidAmountMinor = 5000, details = mapOf("roomType" to "Doble", "checkInInstructions" to "Caja junto a la puerta"))
        assertEquals(TripServiceSaveResult.SAVED, repository.saveService(null, draft))
        val saved = database.tripDao().observeServices(TRIP_ID).first().single().service
        assertEquals("Hotel de prueba", saved.title)
        assertEquals("ABC123", saved.confirmationCode)
        assertEquals(12550L, saved.totalAmountMinor)
        assertEquals("Doble", saved.detailsJson.let { kotlinx.serialization.json.Json.decodeFromString<Map<String, String>>(it)["roomType"] })
        val editable = TripServiceItem(saved.id, saved.tripId, TripServiceType.fromId(saved.serviceType), saved.title, saved.provider, saved.confirmationCode, saved.startDate, saved.endDate, saved.startMinutes, saved.endMinutes, saved.location, saved.contactPhone, saved.contactEmail, saved.notes, emptySet(), saved.currencyCode, saved.totalAmountMinor, saved.paidAmountMinor, saved.paymentDueDate, saved.cancellationInfo, version = saved.version)
        database.tripDao().upsertService(saved.copy(title = "Hotel actualizado", version = saved.version + 1))
        assertEquals(TripServiceSaveResult.STALE, repository.saveService(editable, editable.copy(title = "Edición antigua")))
        assertEquals("Hotel actualizado", database.tripDao().getService(saved.id)?.title)
    }

    @Test
    fun legacyForeignServiceCannotBeReclassifiedWhenItHasDeclaredHistoricalPayments() = runBlocking {
        database.tripDao().upsertService(
            TripServiceEntity(
                id = "legacy-paid-service", tripId = TRIP_ID, serviceType = "HOTEL", title = "Hotel histórico",
                provider = "", confirmationCode = "", startDate = null, endDate = null, startMinutes = null,
                endMinutes = null, location = "", contactPhone = "", contactEmail = "", notes = "", participantsJson = "[]",
                currencyCode = "GBP", totalAmountMinor = 9_000L, paidAmountMinor = 2_000L, paymentDueDate = null,
                cancellationInfo = "", linksJson = "[]", relatedActivityIdsJson = "[]", relatedPreparationIdsJson = "[]",
                deleted = false, createdAt = 1L, updatedAt = 1L, version = 1L, updatedByDevice = "device-local",
            ),
        )
        val service = repository.observeServices(TRIP_ID).first().single()
        assertEquals(TripServiceSaveResult.INVALID, repository.saveService(service, service.copy(currencyCode = "EUR", totalAmountMinor = 12_000L)))
        assertEquals("GBP", database.tripDao().getService(service.id)?.currencyCode)
        assertEquals(2_000L, database.tripDao().getService(service.id)?.paidAmountMinor)
    }

    @Test
    fun serviceDocumentOpenRequiresAnActiveServiceAndReturnsOnlyVerifiedLocalUri() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File(context.cacheDir, "service-document-${System.nanoTime()}.pdf")
        source.writeText("%PDF-1.4\nDomestic integration fixture\n%%EOF\n")
        try {
            val service = TripServiceItem("", TRIP_ID, TripServiceType.HOTEL, "Alojamiento")
            assertEquals(TripServiceSaveResult.SAVED, repository.saveService(null, service))
            val savedService = database.tripDao().observeServices(TRIP_ID).first().single().service
            val document = requireNotNull(repository.addServiceDocument(savedService.id, Uri.fromFile(source), "Reserva.pdf", "application/pdf"))

            val opened = repository.openServiceDocument(document.id)
            assertTrue(opened is TripRepository.ServiceDocumentOpenResult.Ready)

            assertTrue(repository.deleteService(savedService.id))
            val denied = repository.openServiceDocument(document.id)
            assertEquals(
                TripRepository.ServiceDocumentOpenResult.Reason.NOT_FOUND,
                (denied as TripRepository.ServiceDocumentOpenResult.Failed).reason,
            )
        } finally {
            source.delete()
        }
    }

    @Test
    fun editingTripWithoutExpectedVersionIsRejectedButCreateAndVersionedEditRemainValid() = runBlocking {
        val rejected = repository.saveTripWithCover(
            id = "trip-integrity",
            expectedVersion = null,
            name = "Edición sin versión",
            destination = "Destino",
            startDate = 20_000,
            endDate = 20_002,
            participantIds = emptySet(),
            notes = "",
            coverAttachmentId = null,
            cropScale = 1f,
            cropOffsetX = 0f,
            cropOffsetY = 0f,
        )
        assertNull(rejected)
        assertEquals("Viaje", database.tripDao().getTrip("trip-integrity")?.name)

        val created = repository.saveTripWithCover(
            id = null,
            expectedVersion = null,
            name = "Viaje nuevo",
            destination = "Destino nuevo",
            startDate = null,
            endDate = null,
            participantIds = emptySet(),
            notes = "",
            coverAttachmentId = null,
            cropScale = 1f,
            cropOffsetX = 0f,
            cropOffsetY = 0f,
        )
        assertNotNull(created)

        val current = requireNotNull(database.tripDao().getTrip("trip-integrity"))
        val versioned = repository.saveTripWithCover(
            id = current.id,
            expectedVersion = current.version,
            name = "Edición válida",
            destination = current.destination,
            startDate = current.startDate,
            endDate = current.endDate,
            participantIds = emptySet(),
            notes = "",
            coverAttachmentId = null,
            cropScale = 1f,
            cropOffsetX = 0f,
            cropOffsetY = 0f,
        )
        assertEquals("Edición válida", versioned?.name)
    }

    @Test
    fun tripDatesRemainEpochDaysFromSaveThroughRoomObservationAndDashboardRules() = runBlocking {
        val start = LocalDate.now().plusDays(3).toEpochDay()
        val end = LocalDate.now().plusDays(5).toEpochDay()
        val saved = requireNotNull(repository.saveTripWithCover(
            id = null,
            expectedVersion = null,
            name = "Viaje con fechas",
            destination = "Destino de prueba",
            startDate = start,
            endDate = end,
            participantIds = emptySet(),
            notes = "",
            coverAttachmentId = null,
            cropScale = 1f,
            cropOffsetX = 0f,
            cropOffsetY = 0f,
        ))

        assertEquals(start, saved.startDate)
        assertEquals(end, saved.endDate)
        assertEquals(start, database.tripDao().getTrip(saved.id)?.startDate)
        assertEquals(end, database.tripDao().getTrip(saved.id)?.endDate)

        val observed = requireNotNull(repository.observeTrips().first().single { it.id == saved.id })
        assertEquals(start, observed.startDate)
        assertEquals(end, observed.endDate)
        assertEquals(TripStatus.UPCOMING, TripDashboardRules.status(observed, LocalDate.now().toEpochDay()))
        assertEquals(3L, TripDashboardRules.inclusiveDuration(observed.startDate, observed.endDate))
        assertFalse(TripDashboardRules.dateLabel(observed).contains("pendientes"))
    }

    @Test
    fun deletingTripAlsoTombstonesItsServices() = runBlocking {
        val service = TripServiceItem("", TRIP_ID, TripServiceType.HOTEL, "Alojamiento")
        assertEquals(TripServiceSaveResult.SAVED, repository.saveService(null, service))
        val serviceId = database.tripDao().observeServices(TRIP_ID).first().single().service.id

        repository.deleteTrip(TRIP_ID)

        assertTrue(database.tripDao().getTrip(TRIP_ID)?.deleted == true)
        assertTrue(database.tripDao().getService(serviceId)?.deleted == true)
    }

    @Test
    fun serviceRejectsUnknownCurrency() = runBlocking {
        val invalid = TripServiceItem("", TRIP_ID, TripServiceType.HOTEL, "Alojamiento", currencyCode = "ZZZ")
        assertEquals(TripServiceSaveResult.INVALID, repository.saveService(null, invalid))
    }

    @Test
    fun existingAdditionalExpensesRemainEditableAndNewIndependentExpensesAreRejected() = runBlocking {
        val existingTrip = requireNotNull(database.tripDao().getTrip(TRIP_ID)).copy(
            legacyBudgetAmountMinor = 150_000L,
            legacyBudgetCurrencyCode = "EUR",
        )
        database.tripDao().upsertTrip(existingTrip)
        repository.saveTrip(TRIP_ID, "Viaje corregido", "Destino", 20_000, 20_002, setOf("person-1"), "")
        assertEquals(150_000L, database.tripDao().getTrip(TRIP_ID)?.legacyBudgetAmountMinor)
        val tripOperation = database.syncOperationDao().observeAll(HOUSEHOLD).first().first { it.entityType == "trip" }
        val outgoingPayload = requireNotNull(TripSyncPayloadCodec.decode(tripOperation.payload))
        assertNull(outgoingPayload.legacyTripBudgetAmountMinor)
        assertFalse(outgoingPayload.legacyTripBudgetSpecified)

        database.tripDao().upsertAdditionalExpense(
            TripAdditionalExpenseEntity("expense-existing", TRIP_ID, "Metro", 2_500L, "EUR", 20_001L, "", false, 1L, 1L, 1L, "device-local"),
        )
        val first = repository.observeAdditionalExpenses(TRIP_ID).first().single()
        assertEquals("Metro", first.concept)
        assertEquals(2_500L, first.amountMinor)
        assertEquals(TripAdditionalExpenseSaveResult.STALE, repository.saveAdditionalExpense(first.id, TRIP_ID, "Metro corregido", 3_000L, "EUR", 20_001L, expectedVersion = first.version - 1L))
        assertEquals(TripAdditionalExpenseSaveResult.SAVED, repository.saveAdditionalExpense(first.id, TRIP_ID, "Metro corregido", 3_000L, "EUR", 20_001L, expectedVersion = first.version))
        assertTrue(repository.deleteAdditionalExpense(first.id))
        assertTrue(database.tripDao().getAdditionalExpense(first.id)?.deleted == true)
        assertTrue(repository.observeAdditionalExpenses(TRIP_ID).first().isEmpty())
    }

    companion object {
        private const val HOUSEHOLD = "household-default"
        private const val TRIP_ID = "trip-integrity"
    }
}
