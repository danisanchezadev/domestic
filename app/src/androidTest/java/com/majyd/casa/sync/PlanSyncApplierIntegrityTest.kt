package com.majyd.casa.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.PlanPreparationEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanSyncApplierIntegrityTest {
    private lateinit var database: CasaDatabase
    private lateinit var operations: RoomSyncOperationRepository
    private lateinit var applier: PlanSyncApplier

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        operations = RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier())
        applier = PlanSyncApplier(database, operations)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun parentTombstoneKeepsLateOldChildrenOutOfActiveQueries() = runTest {
        database.planDao().upsertPlan(plan(version = 2, updatedAt = 200, deleted = false))
        database.planDao().upsertActivity(activity(version = 1, updatedAt = 100, deleted = false))
        database.planDao().upsertPreparation(preparation(version = 1, updatedAt = 100, deleted = false))

        val deletion = operation(
            type = "plan",
            id = PLAN_ID,
            version = 3,
            updatedAt = 300,
            deleted = true,
            payload = PlanSyncPayloadCodec.encode(planPayload(version = 3, updatedAt = 300, deleted = true)),
        )
        assertTrue(applier.apply(deletion))
        assertTrue(applier.apply(deletion))

        val staleActivity = operation(
            type = "plan_activity",
            id = ACTIVITY_ID,
            version = 1,
            updatedAt = 100,
            deleted = false,
            payload = PlanSyncPayloadCodec.encode(activityPayload(version = 1, updatedAt = 100, deleted = false)),
        )
        val stalePreparation = operation(
            type = "plan_preparation",
            id = PREPARATION_ID,
            version = 1,
            updatedAt = 100,
            deleted = false,
            payload = PlanSyncPayloadCodec.encode(preparationPayload(version = 1, updatedAt = 100, deleted = false)),
        )

        assertTrue(applier.apply(staleActivity))
        assertTrue(applier.apply(stalePreparation))
        assertTrue(database.planDao().getPlan(PLAN_ID)?.deleted == true)
        assertTrue(database.planDao().observeActivities(PLAN_ID, HOUSEHOLD_ID).first().isEmpty())
        assertTrue(database.planDao().observePreparation(PLAN_ID, HOUSEHOLD_ID).first().isEmpty())
        assertEquals(3, operations.observeAll(HOUSEHOLD_ID).first().size)
    }

    @Test
    fun staleUpdatesCannotReplaceActivityOrPreparationTombstones() = runTest {
        database.planDao().upsertPlan(plan(version = 1, updatedAt = 100, deleted = false))
        database.planDao().upsertActivity(activity(version = 3, updatedAt = 300, deleted = true))
        database.planDao().upsertPreparation(preparation(version = 3, updatedAt = 300, deleted = true))

        assertTrue(applier.apply(operation("plan_activity", ACTIVITY_ID, 2, 200, false, PlanSyncPayloadCodec.encode(activityPayload(2, 200, false)))))
        assertTrue(applier.apply(operation("plan_preparation", PREPARATION_ID, 2, 200, false, PlanSyncPayloadCodec.encode(preparationPayload(2, 200, false)))))

        assertTrue(database.planDao().getActivity(ACTIVITY_ID)?.deleted == true)
        assertTrue(database.planDao().getPreparation(PREPARATION_ID)?.deleted == true)
    }

    private fun operation(
        type: String,
        id: String,
        version: Long,
        updatedAt: Long,
        deleted: Boolean,
        payload: String,
    ) = SyncOperation("$type:$id:$version", HOUSEHOLD_ID, type, id, "UPDATE", payload, version, updatedAt, updatedAt, DEVICE_ID, deleted, false)

    private fun plan(version: Long, updatedAt: Long, deleted: Boolean) = PlanEntity(
        PLAN_ID, HOUSEHOLD_ID, "Plan", 20_000, "[]", null, null, true, deleted, 50, updatedAt, version, DEVICE_ID,
    )

    private fun activity(version: Long, updatedAt: Long, deleted: Boolean) = PlanActivityEntity(
        ACTIVITY_ID, PLAN_ID, "Actividad", "OTHER", 600, null, "", null, null, "", false, deleted, 60, updatedAt, version, DEVICE_ID,
    )

    private fun preparation(version: Long, updatedAt: Long, deleted: Boolean) = PlanPreparationEntity(
        PREPARATION_ID, PLAN_ID, "Preparar", false, deleted, 70, updatedAt, version, DEVICE_ID,
    )

    private fun planPayload(version: Long, updatedAt: Long, deleted: Boolean) = PlanSyncPayload(
        kind = "plan", id = PLAN_ID, householdId = HOUSEHOLD_ID, name = "Plan", dateEpochDay = 20_000,
        participantIdsJson = "[]", departureMinutes = null, showInAgenda = true, deleted = deleted,
        createdAt = 50, updatedAt = updatedAt, version = version, updatedByDevice = DEVICE_ID,
    )

    private fun activityPayload(version: Long, updatedAt: Long, deleted: Boolean) = PlanSyncPayload(
        kind = "activity", id = ACTIVITY_ID, householdId = HOUSEHOLD_ID, planId = PLAN_ID, name = "Actividad",
        activityType = "OTHER", startMinutes = 600, endMinutes = null, location = "", latitude = null,
        longitude = null, notes = "", completed = false, deleted = deleted, createdAt = 60,
        updatedAt = updatedAt, version = version, updatedByDevice = DEVICE_ID,
    )

    private fun preparationPayload(version: Long, updatedAt: Long, deleted: Boolean) = PlanSyncPayload(
        kind = "preparation", id = PREPARATION_ID, householdId = HOUSEHOLD_ID, planId = PLAN_ID,
        name = "Preparar", completed = false, deleted = deleted, createdAt = 70, updatedAt = updatedAt,
        version = version, updatedByDevice = DEVICE_ID,
    )

    private companion object {
        const val HOUSEHOLD_ID = "household-a"
        const val DEVICE_ID = "device-a"
        const val PLAN_ID = "plan-a"
        const val ACTIVITY_ID = "activity-a"
        const val PREPARATION_ID = "preparation-a"
    }
}
