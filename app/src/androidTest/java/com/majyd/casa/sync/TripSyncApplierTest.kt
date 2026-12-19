package com.majyd.casa.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.model.TripStatus
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripDashboardRules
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
    fun repeatedOperationIsIdempotent() = runTest {
        val operation = operation("prep-repeat", "trip_preparation", preparationPayload(1, "Pasaportes"), 1)
        assertTrue(applier.apply(operation))
        assertTrue(applier.apply(operation))
        assertEquals(1, database.tripDao().getAllPreparation("trip-1").size)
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
