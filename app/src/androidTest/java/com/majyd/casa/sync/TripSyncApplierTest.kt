package com.majyd.casa.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.local.entities.TripLuggageEntity
import com.majyd.casa.data.local.entities.TripPreparationEntity
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripDashboardRules
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogStates
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripSyncApplierTest {
    private lateinit var database: CasaDatabase
    private lateinit var applier: TripSyncApplier

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        applier = TripSyncApplier(database, RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier()))
        database.tripDao().upsertTrip(TripEntity("trip-1", HOUSEHOLD, "Viaje", "Madrid", 20_000, 20_002, "[\"person-1\"]", null, "", false, 1, 1, 1, "local"))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun informationWaitsForTripAndConvergesAcrossUpdatesAndDeletion() = runTest {
        val initial = TripSyncPayload(
            kind = "information", id = "info-1", householdId = HOUSEHOLD, tripId = "trip-1",
            informationName = "Localizador", informationText = "ABC123", informationPosition = 0,
            deleted = false, createdAt = 1, updatedAt = 2, version = 1, updatedByDevice = "remote",
        )
        assertTrue(applier.apply(operation("info-create", "trip_information", initial, 1)))
        assertEquals("ABC123", database.tripDao().getInformation("info-1")?.information)

        val changed = initial.copy(informationText = "XYZ789", updatedAt = 3, version = 2)
        assertTrue(applier.apply(operation("info-update", "trip_information", changed, 2)))
        assertTrue(applier.apply(operation("info-old-replay", "trip_information", initial, 1)))
        assertEquals("XYZ789", database.tripDao().getInformation("info-1")?.information)

        val deleted = changed.copy(deleted = true, updatedAt = 4, version = 3)
        assertTrue(applier.apply(operation("info-delete", "trip_information", deleted, 3)))
        assertTrue(applier.apply(operation("info-late-update", "trip_information", changed, 2)))
        assertTrue(database.tripDao().getInformation("info-1")?.deleted == true)
        assertTrue(database.tripDao().getActiveInformation("trip-1").isEmpty())
    }

    @Test
    fun informationFromAnotherHouseholdAndInvalidTextAreRejected() = runTest {
        val wrongHome = TripSyncPayload(
            kind = "information", id = "info-cross-home", householdId = "other-home", tripId = "trip-1",
            informationName = "Nombre", informationText = "Texto", deleted = false,
            createdAt = 1, updatedAt = 1, version = 1, updatedByDevice = "remote",
        )
        assertFalse(applier.apply(operation("info-cross-home", "trip_information", wrongHome, 1)))
        val invalid = wrongHome.copy(id = "info-invalid", householdId = HOUSEHOLD, informationText = " ")
        assertFalse(applier.apply(operation("info-invalid", "trip_information", invalid, 1)))
        assertNull(database.tripDao().getInformation("info-cross-home"))
        assertNull(database.tripDao().getInformation("info-invalid"))
    }

    @Test
    fun informationReceivedBeforeItsTripCanBeAppliedLater() = runTest {
        val payload = TripSyncPayload(
            kind = "information", id = "info-delayed", householdId = HOUSEHOLD, tripId = "trip-later",
            informationName = "Terminal", informationText = "Puerta 12", informationPosition = 3,
            deleted = false, createdAt = 1, updatedAt = 2, version = 1, updatedByDevice = "remote",
        )
        val operation = operation("info-delayed", "trip_information", payload, 1)
        assertFalse(applier.apply(operation))
        assertNull(database.tripDao().getInformation("info-delayed"))
        assertTrue(applier.apply(operation("trip-later-create", "trip", tripPayload("trip-later", 1, 20_000, 20_002), 1)))
        assertTrue(applier.apply(operation))
        assertEquals(3, database.tripDao().getInformation("info-delayed")?.position)
    }

    @Test
    fun appliesAllTripEntitiesAndRejectsOlderState() = runTest {
        assertTrue(applier.apply(operation("prep-1", "trip_preparation", preparationPayload(2, "Nuevo"), 2)))
        assertTrue(applier.apply(operation("luggage-1", "trip_luggage", luggagePayload(1, true), 1)))
        assertTrue(applier.apply(operation("activity-1", "trip_activity", activityPayload(1, "Plan inicial"), 1)))
        assertTrue(applier.apply(operation("prep-old", "trip_preparation", preparationPayload(1, "Antiguo"), 1)))

        assertEquals("Nuevo", database.tripDao().getPreparation("prep-1")?.name)
        assertTrue(database.tripDao().getLuggage("luggage-1")?.prepared == true)
        assertEquals("Plan inicial", database.tripDao().getActivity("activity-1")?.title)
    }

    @Test
    fun legacyTripFieldsSurviveCurrentUpdatesAndAdditionalExpensesKeepSyncing() = runTest {
        val legacyTripPayload = tripPayload("trip-1", 2, 20_000, 20_002).copy(
            legacyTripBudgetAmountMinor = 150_000L, legacyTripBudgetCurrencyCode = "EUR", legacyTripBudgetSpecified = true,
        )
        val encodedLegacy = TripSyncPayloadCodec.encode(legacyTripPayload)
        assertTrue(encodedLegacy.contains("tripBudgetAmountMinor"))
        assertTrue(applier.apply(operation("trip-legacy-fields", "trip", legacyTripPayload, 2)))
        assertEquals(150_000L, database.tripDao().getTrip("trip-1")?.legacyBudgetAmountMinor)

        val currentTripUpdate = tripPayload("trip-1", 3, 20_000, 20_002)
        assertTrue(applier.apply(operation("trip-current-update", "trip", currentTripUpdate, 3)))
        assertEquals(150_000L, database.tripDao().getTrip("trip-1")?.legacyBudgetAmountMinor)

        val expense = TripSyncPayload(
            kind = "additional_expense", id = "expense-1", householdId = HOUSEHOLD, tripId = "trip-1",
            additionalExpenseConcept = "Transporte urbano", additionalExpenseAmountMinor = 2_500L,
            additionalExpenseCurrencyCode = "EUR", additionalExpenseDateEpochDay = 20_001L,
            deleted = false, createdAt = 1, updatedAt = 4, version = 1, updatedByDevice = "remote",
        )
        val create = operation("expense-create", "trip_additional_expense", expense, 1)
        assertTrue(applier.apply(create))
        assertEquals("Transporte urbano", database.tripDao().getAdditionalExpense("expense-1")?.concept)
        assertTrue(applier.apply(create))

        val delete = expense.copy(deleted = true, updatedAt = 5, version = 2)
        assertTrue(applier.apply(operation("expense-delete", "trip_additional_expense", delete, 2)))
        assertTrue(database.tripDao().getAdditionalExpense("expense-1")?.deleted == true)
        assertTrue(applier.apply(operation("expense-old-replay", "trip_additional_expense", expense, 1)))
        assertTrue(database.tripDao().getAdditionalExpense("expense-1")?.deleted == true)
    }

    @Test
    fun additionalExpenseWaitsForTripDependencyThenApplies() = runTest {
        val expense = TripSyncPayload(
            kind = "additional_expense", id = "expense-delayed", householdId = HOUSEHOLD, tripId = "trip-later",
            additionalExpenseConcept = "Comida", additionalExpenseAmountMinor = 1_000L,
            additionalExpenseCurrencyCode = "EUR", additionalExpenseDateEpochDay = 20_001L,
            deleted = false, createdAt = 1, updatedAt = 2, version = 1, updatedByDevice = "remote",
        )
        val operation = operation("expense-delayed", "trip_additional_expense", expense, 1)
        assertFalse(applier.apply(operation))
        assertTrue(applier.apply(operation("trip-later-create", "trip", tripPayload("trip-later", 1, 20_000, 20_002), 1)))
        assertTrue(applier.apply(operation))
        assertEquals(1_000L, database.tripDao().getAdditionalExpense("expense-delayed")?.amountMinor)
    }

    @Test
    fun luggageCategorySyncPreservesCategoryForLegacyPayloads() = runTest {
        val newFormat = luggagePayload(1, false).copy(luggageCategory = "Tecnología")
        assertTrue(applier.apply(operation("bag-category-new", "trip_luggage", newFormat, 1)))
        assertEquals("Tecnología", database.tripDao().getLuggage("luggage-1")?.category)

        val oldFormat = luggagePayload(2, true).copy(luggageCategory = null)
        assertTrue(applier.apply(operation("bag-category-old", "trip_luggage", oldFormat, 2)))
        assertEquals("Tecnología", database.tripDao().getLuggage("luggage-1")?.category)
    }

    @Test
    fun activityCompletionSyncPersistsAndLegacyUpdatesDoNotClearIt() = runTest {
        val completed = activityPayload(1, "Visita").copy(activityCompleted = true)
        assertTrue(applier.apply(operation("activity-done", "trip_activity", completed, 1)))
        assertTrue(database.tripDao().getActivity("activity-1")?.completed == true)

        val legacyUpdate = activityPayload(2, "Visita editada")
        assertTrue(applier.apply(operation("activity-legacy-edit", "trip_activity", legacyUpdate, 2)))
        assertTrue(database.tripDao().getActivity("activity-1")?.completed == true)

        val reset = activityPayload(3, "Visita editada").copy(activityCompleted = false)
        assertTrue(applier.apply(operation("activity-uncheck", "trip_activity", reset, 3)))
        assertFalse(database.tripDao().getActivity("activity-1")?.completed == true)
    }

    @Test
    fun activitySyncAcceptsEndOnlyAndPreservesEventsOutsideChangedTripDates() = runTest {
        val endOnly = activityPayload(1, "Llegada").copy(startMinutes = null, activityEndMinutes = 500, activityDateEpochDay = 20_000)
        assertTrue(applier.apply(operation("activity-end-only", "trip_activity", endOnly, 1)))
        assertEquals(500, database.tripDao().getActivity("activity-1")?.endMinutes)

        val narrowedTrip = database.tripDao().getTrip("trip-1")!!.copy(startDate = 20_001, endDate = 20_002, version = 2)
        database.tripDao().upsertTrip(narrowedTrip)
        val outside = activityPayload(2, "Actividad conservada").copy(activityDateEpochDay = 20_000, startMinutes = 600)
        assertTrue(applier.apply(operation("activity-outside-range", "trip_activity", outside, 2)))
        assertEquals(20_000L, database.tripDao().getActivity("activity-1")?.dateEpochDay)
    }

    @Test
    fun activityCoordinatesSyncAndLegacyUpdatesPreserveCoordinates() = runTest {
        val located = activityPayload(1, "Museo").copy(
            location = "Museo central",
            activityLocationLatitude = 40.4168,
            activityLocationLongitude = -3.7038,
            activityLocationCoordinatesSpecified = true,
        )
        assertTrue(applier.apply(operation("activity-location", "trip_activity", located, 1)))
        assertEquals(40.4168, database.tripDao().getActivity("activity-1")?.locationLatitude!!, 0.000001)
        assertEquals(-3.7038, database.tripDao().getActivity("activity-1")?.locationLongitude!!, 0.000001)

        assertTrue(applier.apply(operation("activity-legacy-location", "trip_activity", activityPayload(2, "Museo editado"), 2)))
        assertEquals(40.4168, database.tripDao().getActivity("activity-1")?.locationLatitude!!, 0.000001)

        val cleared = activityPayload(3, "Museo editado").copy(activityLocationCoordinatesSpecified = true)
        assertTrue(applier.apply(operation("activity-location-cleared", "trip_activity", cleared, 3)))
        assertNull(database.tripDao().getActivity("activity-1")?.locationLatitude)
        assertNull(database.tripDao().getActivity("activity-1")?.locationLongitude)
    }

    @Test
    fun serviceSyncPersistsTypedFieldsAndRejectsCrossHouseholdReferences() = runTest {
        val service = TripSyncPayload(
            kind = "service", id = "service-1", householdId = HOUSEHOLD, tripId = "trip-1", title = "Hotel Centro",
            serviceType = "HOTEL", provider = "Proveedor", confirmationCode = "REF-1", location = "Madrid",
            serviceDetailsJson = "{\"roomType\":\"Doble\",\"checkInInstructions\":\"Caja junto a la puerta\"}",
            serviceParticipantIdsJson = "[\"person-1\"]", currencyCode = "EUR", totalAmountMinor = 45000,
            paidAmountMinor = 10000, deleted = false, createdAt = 1, updatedAt = 2, version = 2, updatedByDevice = "remote",
        )
        assertTrue(applier.apply(operation("service-new", "trip_service", service, 2)))
        assertEquals("Hotel Centro", database.tripDao().getService("service-1")?.title)
        assertEquals(45000L, database.tripDao().getService("service-1")?.totalAmountMinor)
        assertEquals("{\"roomType\":\"Doble\",\"checkInInstructions\":\"Caja junto a la puerta\"}", database.tripDao().getService("service-1")?.detailsJson)
        val stale = service.copy(title = "Nombre antiguo", version = 1, updatedAt = 1)
        assertTrue(applier.apply(operation("service-stale", "trip_service", stale, 1)))
        assertEquals("Hotel Centro", database.tripDao().getService("service-1")?.title)
        val invalidParticipant = service.copy(id = "service-invalid", serviceParticipantIdsJson = "[\"outside\"]")
        assertFalse(applier.apply(operation("service-invalid", "trip_service", invalidParticipant, 2)))
        assertNull(database.tripDao().getService("service-invalid"))
    }

    @Test
    fun serviceDocumentMetadataSyncsIdempotentlyAndDeletionCannotBeReversedByOldMetadata() = runTest {
        val service = TripSyncPayload(
            kind = "service", id = "service-doc", householdId = HOUSEHOLD, tripId = "trip-1",
            title = "Billetes", serviceType = "TRAIN", deleted = false,
            createdAt = 1, updatedAt = 2, version = 1, updatedByDevice = "remote",
        )
        assertTrue(applier.apply(operation("service-doc-parent", "trip_service", service, 1)))
        val id = "60c14b62-37d1-457f-8bf5-09cb2d61d192"
        val active = ServiceDocumentSyncRecord(
            id, "trip-1", "service-doc", "Billete.pdf", "application/pdf", 123,
            "a".repeat(64), false, 3, 3, 1, "remote",
        )
        val withDocument = service.copy(serviceDocument = active, version = 2, updatedAt = 3)
        assertTrue(applier.apply(operation("service-doc-add", "trip_service", withDocument, 2)))
        assertEquals("Billete.pdf", database.tripDao().getServiceDocument(id)?.displayName)
        assertEquals(id, database.tripDao().getAttachment(id)?.id)
        assertTrue(applier.apply(operation("service-doc-add-replayed", "trip_service", withDocument, 2)))
        assertEquals(1, database.tripDao().countServiceDocuments("service-doc"))

        val deleted = active.copy(deleted = true, updatedAt = 4, version = 2)
        val deletePayload = withDocument.copy(serviceDocument = deleted, updatedAt = 4)
        assertTrue(applier.apply(operation("service-doc-delete", "trip_service", deletePayload, 2)))
        assertTrue(database.tripDao().getServiceDocument(id)?.deleted == true)
        assertTrue(database.tripDao().getAttachment(id)?.deleted == true)
        assertTrue(applier.apply(operation("service-doc-old-after-delete", "trip_service", withDocument, 2)))
        assertTrue(database.tripDao().getServiceDocument(id)?.deleted == true)
    }

    @Test
    fun invalidNestedDocumentDoesNotPartiallyPersistItsService() = runTest {
        val nested = ServiceDocumentSyncRecord(
            id = "60c14b62-37d1-457f-8bf5-09cb2d61d192",
            tripId = "trip-1",
            serviceId = "service-atomic",
            displayName = "Documento.pdf",
            mimeType = "application/pdf",
            byteSize = 100,
            sha256 = "bad-hash",
            deleted = false,
            createdAt = 1,
            updatedAt = 1,
            version = 1,
            updatedByDevice = "remote",
        )
        val service = TripSyncPayload(
            kind = "service", id = "service-atomic", householdId = HOUSEHOLD, tripId = "trip-1",
            title = "Servicio inválido", serviceType = "HOTEL", currencyCode = "EUR",
            serviceDocument = nested, deleted = false, createdAt = 1, updatedAt = 1, version = 1, updatedByDevice = "remote",
        )

        assertFalse(applier.apply(operation("service-atomic-invalid", "trip_service", service, 1)))
        assertNull(database.tripDao().getService("service-atomic"))
        assertNull(database.tripDao().getServiceDocument(nested.id))
    }

    @Test
    fun repeatedOperationIsIdempotent() = runTest {
        val operation = operation("prep-repeat", "trip_preparation", preparationPayload(1, "Pasaportes"), 1)
        assertTrue(applier.apply(operation))
        assertTrue(applier.apply(operation))
        assertEquals(1, database.tripDao().getAllPreparation("trip-1").size)
    }

    @Test
    fun ordinaryRemoteTripUpdateDoesNotReplaceDeviceLocalCoverOrCrop() = runTest {
        val current = requireNotNull(database.tripDao().getTrip("trip-1")).copy(
            coverAttachmentId = "20c3e503-97e0-4dfb-9eb3-a0b178c842f8",
            coverCropScale = 1.8f,
            coverCropOffsetX = 0.12f,
            coverCropOffsetY = -0.08f,
        )
        database.tripDao().upsertTrip(current)

        assertTrue(applier.apply(operation("trip-update-preserves-cover", "trip", tripPayload("trip-1", 2, 20_000, 20_003), 2)))
        val updated = requireNotNull(database.tripDao().getTrip("trip-1"))
        assertEquals(current.coverAttachmentId, updated.coverAttachmentId)
        assertEquals(current.coverCropScale, updated.coverCropScale, 0f)
        assertEquals(current.coverCropOffsetX, updated.coverCropOffsetX, 0f)
        assertEquals(current.coverCropOffsetY, updated.coverCropOffsetY, 0f)
    }

    @Test
    fun preparationAssigneeSyncSupportsOldPayloadAndExplicitClear() = runTest {
        val assigned = preparationPayload(1, "Tarea").copy(
            assignedPersonId = "person-1",
            assignedPersonIdSpecified = true,
        )
        assertTrue(applier.apply(operation("prep-assigned", "trip_preparation", assigned, 1)))
        assertEquals("person-1", database.tripDao().getPreparation("prep-1")?.assignedPersonId)

        val oldFormatUpdate = preparationPayload(2, "Tarea editada")
        assertTrue(applier.apply(operation("prep-old-format", "trip_preparation", oldFormatUpdate, 2)))
        assertEquals("person-1", database.tripDao().getPreparation("prep-1")?.assignedPersonId)

        val clearAssignment = preparationPayload(3, "Tarea editada").copy(assignedPersonId = null, assignedPersonIdSpecified = true)
        assertTrue(applier.apply(operation("prep-clear-assignee", "trip_preparation", clearAssignment, 3)))
        assertNull(database.tripDao().getPreparation("prep-1")?.assignedPersonId)
    }

    @Test
    fun preparationSyncRejectsAssigneeOutsideTripParticipants() = runTest {
        val invalid = preparationPayload(1, "Tarea").copy(assignedPersonId = "outside", assignedPersonIdSpecified = true)
        assertFalse(applier.apply(operation("prep-invalid-assignee", "trip_preparation", invalid, 1)))
        assertNull(database.tripDao().getPreparation("prep-1"))
    }

    @Test
    fun twoIndependentDatabasesConvergeWithOutOfOrderOperations() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        val second = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val firstApplier = TripSyncApplier(first, RoomSyncOperationRepository(first.syncOperationDao(), SyncChangeNotifier()))
            val secondApplier = TripSyncApplier(second, RoomSyncOperationRepository(second.syncOperationDao(), SyncChangeNotifier()))
            val trip = TripEntity("trip-independent", HOUSEHOLD, "Viaje", "Madrid", 20_000, 20_002, "[]", null, "", false, 1, 1, 1, "local")
            first.tripDao().upsertTrip(trip)
            second.tripDao().upsertTrip(trip)
            val activeTripUpdate = operation(
                "trip-active-update",
                "trip",
                tripPayload("trip-independent", 2, 20_001, 20_004),
                2,
            )
            assertTrue(firstApplier.apply(activeTripUpdate))
            assertTrue(secondApplier.apply(activeTripUpdate))
            val firstActiveTrip = requireNotNull(first.tripDao().getTrip("trip-independent"))
            val secondActiveTrip = requireNotNull(second.tripDao().getTrip("trip-independent"))
            assertEquals(firstActiveTrip.startDate, secondActiveTrip.startDate)
            assertEquals(firstActiveTrip.endDate, secondActiveTrip.endDate)
            assertEquals(
                TripStatus.IN_PROGRESS,
                TripDashboardRules.status(
                    TripItem(firstActiveTrip.id, firstActiveTrip.name, firstActiveTrip.destination, firstActiveTrip.startDate, firstActiveTrip.endDate, emptySet(), firstActiveTrip.notes),
                    todayEpochDay = 20_002,
                ),
            )

            val old = operation("prep-old-independent", "trip_preparation", preparationPayload(1, "Antiguo").copy(id = "prep-independent", tripId = "trip-independent"), 1)
            val current = operation("prep-current-independent", "trip_preparation", preparationPayload(2, "Actual").copy(id = "prep-independent", tripId = "trip-independent"), 2)
            assertTrue(firstApplier.apply(current))
            assertTrue(firstApplier.apply(old))
            assertTrue(secondApplier.apply(old))
            assertTrue(secondApplier.apply(current))
            assertEquals(first.tripDao().getPreparation("prep-independent"), second.tripDao().getPreparation("prep-independent"))

            val completedTripUpdate = operation(
                "trip-completed-update",
                "trip",
                tripPayload("trip-independent", 3, 19_990, 19_999),
                3,
            )
            assertTrue(firstApplier.apply(completedTripUpdate))
            assertTrue(secondApplier.apply(completedTripUpdate))
            val firstCompletedTrip = requireNotNull(first.tripDao().getTrip("trip-independent"))
            val secondCompletedTrip = requireNotNull(second.tripDao().getTrip("trip-independent"))
            assertEquals(firstCompletedTrip.startDate, secondCompletedTrip.startDate)
            assertEquals(firstCompletedTrip.endDate, secondCompletedTrip.endDate)
            assertEquals(
                TripStatus.COMPLETED,
                TripDashboardRules.status(
                    TripItem(firstCompletedTrip.id, firstCompletedTrip.name, firstCompletedTrip.destination, firstCompletedTrip.startDate, firstCompletedTrip.endDate, emptySet(), firstCompletedTrip.notes),
                    todayEpochDay = 20_002,
                ),
            )
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun concurrentPackingCheckoffsConvergeAndCompleteTheLinkedPreparation() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        val second = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val firstApplier = TripSyncApplier(first, RoomSyncOperationRepository(first.syncOperationDao(), SyncChangeNotifier()))
            val secondApplier = TripSyncApplier(second, RoomSyncOperationRepository(second.syncOperationDao(), SyncChangeNotifier()))
            seedTripAndPackingDecision(first, firstApplier)
            seedTripAndPackingDecision(second, secondApplier)
            val one = TripLuggageEntity("bag-one", "trip-1", "Abrigo", 1, false, "source-one", "source-one", false, 1, 1, 1, "base")
            val two = TripLuggageEntity("bag-two", "trip-1", "Documentación", 1, false, "source-two", "source-two", false, 1, 1, 1, "base")
            listOf(first, second).forEach { db -> db.tripDao().upsertLuggage(one); db.tripDao().upsertLuggage(two) }

            val firstCheckoff = operation("device-a-bag-one", "trip_luggage", luggagePayload(2, true).copy(id = one.id, tripId = "trip-1", sourceKey = one.sourceKey, updatedByDevice = "device-a"), 2)
            val secondCheckoff = operation("device-b-bag-two", "trip_luggage", luggagePayload(2, true).copy(id = two.id, tripId = "trip-1", sourceKey = two.sourceKey, updatedByDevice = "device-b"), 2)
            assertTrue(firstApplier.apply(firstCheckoff))
            assertTrue(secondApplier.apply(secondCheckoff))
            assertTrue(firstApplier.apply(secondCheckoff))
            assertTrue(secondApplier.apply(firstCheckoff))

            listOf(first, second).forEach { db ->
                assertTrue(db.tripDao().getAllLuggage("trip-1").all { it.prepared && !it.deleted })
                assertTrue(requireNotNull(db.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID)).completed)
            }
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun concurrentNewPendingLuggageAndOutOfOrderDeletesKeepDerivedPreparationPending() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        val second = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val firstApplier = TripSyncApplier(first, RoomSyncOperationRepository(first.syncOperationDao(), SyncChangeNotifier()))
            val secondApplier = TripSyncApplier(second, RoomSyncOperationRepository(second.syncOperationDao(), SyncChangeNotifier()))
            seedTripAndPackingDecision(first, firstApplier)
            seedTripAndPackingDecision(second, secondApplier)
            val baseline = listOf(
                TripLuggageEntity("bag-a", "trip-1", "A", 1, false, "source-a", "source-a", false, 1, 1, 1, "base"),
                TripLuggageEntity("bag-b", "trip-1", "B", 1, false, "source-b", "source-b", false, 1, 1, 1, "base"),
            )
            listOf(first, second).forEach { db -> baseline.forEach { db.tripDao().upsertLuggage(it) } }

            val newPending = luggagePayload(1, false).copy(id = "bag-new", tripId = "trip-1", name = "Nuevo pendiente", sourceKey = "source-new", updatedByDevice = "device-a")
            val addNew = operation("add-new-bag", "trip_luggage", newPending, 1)
            val completeA = operation("complete-bag-a", "trip_luggage", luggagePayload(2, true).copy(id = "bag-a", tripId = "trip-1", sourceKey = "source-a", updatedByDevice = "device-b"), 2)
            val completeB = operation("complete-bag-b", "trip_luggage", luggagePayload(2, true).copy(id = "bag-b", tripId = "trip-1", sourceKey = "source-b", updatedByDevice = "device-b"), 2)
            assertTrue(first.tripDao().getLuggage("bag-new") == null)
            first.tripDao().upsertLuggage(TripLuggageEntity("bag-new", "trip-1", "Nuevo pendiente", 1, false, "source-new", "source-new", false, 3, 3, 1, "device-a"))
            second.tripDao().upsertLuggage(onePrepared("bag-a", "A", "source-a", "device-b"))
            second.tripDao().upsertLuggage(onePrepared("bag-b", "B", "source-b", "device-b"))
            listOf(completeA, completeB).forEach { assertTrue(firstApplier.apply(it)) }
            assertTrue(secondApplier.apply(addNew))

            assertFalse(requireNotNull(first.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID)).completed)
            assertFalse(requireNotNull(second.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID)).completed)

            val deleteNew = operation("delete-new-bag", "trip_luggage", newPending.copy(deleted = true, updatedAt = 4, version = 2, updatedByDevice = "device-a"), 2)
            val deleteA = operation("delete-bag-a", "trip_luggage", luggagePayload(3, true).copy(id = "bag-a", tripId = "trip-1", sourceKey = "source-a", deleted = true, updatedByDevice = "device-b"), 3)
            val deleteB = operation("delete-bag-b", "trip_luggage", luggagePayload(3, true).copy(id = "bag-b", tripId = "trip-1", sourceKey = "source-b", deleted = true, updatedByDevice = "device-b"), 3)
            assertTrue(firstApplier.apply(deleteA)); assertTrue(firstApplier.apply(deleteB)); assertTrue(firstApplier.apply(deleteNew))
            assertTrue(secondApplier.apply(deleteNew)); assertTrue(secondApplier.apply(deleteA)); assertTrue(secondApplier.apply(deleteB))
            val staleCheckoff = operation("stale-checkoff-after-delete", "trip_luggage", luggagePayload(2, true).copy(id = "bag-a", tripId = "trip-1", sourceKey = "source-a", updatedByDevice = "device-b"), 2)
            assertTrue(firstApplier.apply(staleCheckoff))

            listOf(first, second).forEach { db ->
                assertTrue(db.tripDao().getAllLuggage("trip-1").none { !it.deleted })
                assertFalse(requireNotNull(db.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID)).completed)
            }
            assertEquals(first.tripDao().getLuggage("bag-a"), second.tripDao().getLuggage("bag-a"))
        } finally {
            first.close()
            second.close()
        }
    }

    @Test
    fun catalogWithdrawalAndRecoveryConvergeWithLuggageChangesAndPreserveTaskHistory() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        val second = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val firstApplier = TripSyncApplier(first, RoomSyncOperationRepository(first.syncOperationDao(), SyncChangeNotifier()))
            val secondApplier = TripSyncApplier(second, RoomSyncOperationRepository(second.syncOperationDao(), SyncChangeNotifier()))
            seedTripAndPackingDecision(first, firstApplier)
            seedTripAndPackingDecision(second, secondApplier)
            listOf(first, second).forEach { db ->
                val task = requireNotNull(db.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID))
                db.tripDao().upsertPreparation(task.copy(description = "Nota guardada", dueDate = 20_001, assignedPersonId = "person-1"))
                db.tripDao().upsertLuggage(TripLuggageEntity("bag-race", "trip-1", "Maleta", 1, false, "race", "race", false, 1, 1, 1, "base"))
            }
            val removeCheck = catalogDecisionOperation(2, TripCatalogStates.NOT_REQUIRED)
            val luggageChange = operation("luggage-during-withdrawal", "trip_luggage", luggagePayload(2, true).copy(id = "bag-race", tripId = "trip-1", sourceKey = "race"), 2)
            assertTrue(firstApplier.apply(removeCheck))
            assertTrue(secondApplier.apply(luggageChange))
            assertTrue(firstApplier.apply(luggageChange))
            assertTrue(secondApplier.apply(removeCheck))
            listOf(first, second).forEach { db -> assertNull(db.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID)) }

            val restoreCheck = catalogDecisionOperation(3, TripCatalogStates.REQUIRED)
            assertTrue(firstApplier.apply(restoreCheck)); assertTrue(secondApplier.apply(restoreCheck))
            val recoveredA = requireNotNull(first.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID))
            val recoveredB = requireNotNull(second.tripDao().getActivePreparationByCatalogId("trip-1", TripCatalog.PACKING_PREPARATION_ID))
            assertEquals(recoveredA.id, recoveredB.id)
            assertEquals("Nota guardada", recoveredA.description)
            assertEquals(20_001L, recoveredA.dueDate)
            assertEquals("person-1", recoveredA.assignedPersonId)
            assertTrue(recoveredA.completed && recoveredB.completed)
        } finally {
            first.close()
            second.close()
        }
    }

    private suspend fun seedTripAndPackingDecision(database: CasaDatabase, applier: TripSyncApplier) {
        database.tripDao().upsertTrip(TripEntity("trip-1", HOUSEHOLD, "Viaje", "Madrid", 20_000, 20_002, "[\"person-1\"]", null, "", false, 1, 1, 1, "local"))
        assertTrue(applier.apply(catalogDecisionOperation(1, TripCatalogStates.REQUIRED)))
    }

    private fun catalogDecisionOperation(version: Long, state: String) = operation(
        "packing-decision-$version-$state",
        "trip_catalog_decision",
        TripSyncPayload(
            kind = "catalog_decision",
            id = "trip-1:${TripCatalog.PACKING_PREPARATION_ID}",
            householdId = HOUSEHOLD,
            tripId = "trip-1",
            catalogId = TripCatalog.PACKING_PREPARATION_ID,
            decisionState = state,
            deleted = false,
            createdAt = 1,
            updatedAt = version,
            version = version,
            updatedByDevice = "remote",
        ),
        version,
    )

    private fun onePrepared(id: String, name: String, source: String, device: String) =
        TripLuggageEntity(id, "trip-1", name, 1, true, source, source, false, 1, 2, 2, device)

    private fun operation(id: String, type: String, payload: TripSyncPayload, version: Long) = SyncOperation(
        operationId = id,
        householdId = HOUSEHOLD,
        entityType = type,
        entityId = payload.id,
        operationType = "UPDATE",
        payload = TripSyncPayloadCodec.encode(payload),
        version = version,
        createdAt = version.toLong(),
        updatedAt = version.toLong(),
        deviceId = "remote",
        deleted = payload.deleted,
        applied = false,
    )

    private fun tripPayload(id: String, version: Long, start: Long, end: Long) = TripSyncPayload(
        kind = "trip",
        id = id,
        householdId = HOUSEHOLD,
        name = "Viaje sincronizado",
        destination = "Destino",
        startDate = start,
        endDate = end,
        participantIdsJson = "[]",
        deleted = false,
        createdAt = 1,
        updatedAt = version,
        version = version,
        updatedByDevice = "remote",
    )

    private fun preparationPayload(version: Long, name: String) = TripSyncPayload("preparation", "prep-1", HOUSEHOLD, tripId = "trip-1", name = name, category = "Documentacion", catalogId = "catalog:documentacion:$name", deleted = false, createdAt = 1, updatedAt = version, version = version, updatedByDevice = "remote")
    private fun luggagePayload(version: Long, prepared: Boolean) = TripSyncPayload("luggage", "luggage-1", HOUSEHOLD, tripId = "trip-1", name = "Maleta", quantity = 1, prepared = prepared, sourceKey = "general:maleta", deleted = false, createdAt = 1, updatedAt = version, version = version, updatedByDevice = "remote")
    private fun activityPayload(version: Long, title: String) = TripSyncPayload("activity", "activity-1", HOUSEHOLD, tripId = "trip-1", dayIndex = 0, startMinutes = 600, title = title, type = "Visita", deleted = false, createdAt = 1, updatedAt = version, version = version, updatedByDevice = "remote")

    companion object {
        private const val HOUSEHOLD = "household-default"
    }
}
