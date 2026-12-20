package com.majyd.casa.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.model.DeviceIdentity
import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripPreparationSaveResult
import com.majyd.casa.sync.DeviceManager
import com.majyd.casa.sync.RoomSyncOperationRepository
import com.majyd.casa.sync.SyncChangeNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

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
        repository = RoomTripRepository(database, database.tripDao(), deviceManager, RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier()))
        database.tripDao().upsertTrip(TripEntity("trip-integrity", HOUSEHOLD, "Viaje", "Destino", 20_000, 20_002, "[\"person-1\"]", null, "", false, 1, 1, 1, "device-local"))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun savingAnEditedTaskAfterRemoteWithdrawalCannotReactivateIt() = runBlocking {
        val catalog = TripCatalog.entries.first()
        assertTrue(repository.setCatalogDecision(TRIP_ID, catalog.id, TripCatalogStates.REQUIRED))
        val original = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, catalog.id))
        val edited = repository.savePreparation(
            id = original.id,
            expectedVersion = original.version,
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
        val current = requireNotNull(database.tripDao().getActivePreparationByCatalogId(TRIP_ID, firstCatalog.id))
        val remotelyUpdated = current.copy(name = "Actualizado remotamente", description = "Nota remota", version = current.version + 1)
        database.tripDao().upsertPreparation(remotelyUpdated)

        val stale = repository.savePreparation(
            id = current.id,
            expectedVersion = current.version,
            tripId = TRIP_ID,
            name = "Valor obsoleto",
            category = current.category,
            catalogId = current.catalogId,
            notes = "Nota obsoleta",
        )
        val changedLink = repository.savePreparation(
            id = current.id,
            expectedVersion = remotelyUpdated.version,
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

    companion object {
        private const val HOUSEHOLD = "household-default"
        private const val TRIP_ID = "trip-integrity"
    }
}
