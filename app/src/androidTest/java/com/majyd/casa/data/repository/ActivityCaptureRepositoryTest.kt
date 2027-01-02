package com.majyd.casa.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.PlanActivityEntity
import com.majyd.casa.data.local.entities.PlanEntity
import com.majyd.casa.data.local.entities.TripActivityEntity
import com.majyd.casa.data.local.entities.TripEntity
import com.majyd.casa.data.model.ActivityCaptureFileResult
import com.majyd.casa.data.model.ActivityCaptureOwner
import com.majyd.casa.data.model.ActivityCaptureChanges
import com.majyd.casa.data.model.ActivityCaptureRevision
import com.majyd.casa.data.model.ActivityCaptureReplacement
import com.majyd.casa.data.model.DeviceIdentity
import com.majyd.casa.data.model.HouseholdGroup
import com.majyd.casa.data.model.HouseholdState
import com.majyd.casa.data.model.Person
import com.majyd.casa.data.model.PersonDeletionResult
import com.majyd.casa.data.model.TripActivitySaveResult
import com.majyd.casa.sync.RoomSyncOperationRepository
import com.majyd.casa.sync.SyncChangeNotifier
import com.majyd.casa.sync.SyncOperationRepository
import com.majyd.casa.sync.DeviceManager
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ActivityCaptureRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: CasaDatabase
    private lateinit var repository: RoomActivityCaptureRepository
    private lateinit var store: TripAttachmentStore
    private val identity = DeviceIdentity("capture-device", HOUSEHOLD_ID, null, "Prueba", 1L, 1L)
    private val deviceManager = object : DeviceManager {
        private val state = MutableStateFlow<DeviceIdentity?>(identity)
        override fun observeDevice(): Flow<DeviceIdentity?> = state
        override suspend fun ensureDevice() = identity
        override suspend fun renameDevice(displayName: String) = identity.copy(displayName = displayName)
        override suspend fun assignPerson(personId: String?) = identity.copy(assignedPersonId = personId)
        override suspend fun joinHousehold(householdId: String) = identity.copy(householdId = householdId)
    }

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        store = TripAttachmentStore(context)
        repository = RoomActivityCaptureRepository(database, database.activityCaptureDao(), database.tripDao(), deviceManager, store)
        database.planDao().upsertPlan(PlanEntity("plan-capture", HOUSEHOLD_ID, "Plan", 20_000, "[]", null, null, true, false, 1, 1, 1, identity.deviceId))
        database.planDao().upsertActivity(PlanActivityEntity("plan-activity-capture", "plan-capture", "Teatro", "theater", 720, null, "", null, null, "", false, false, 1, 1, 1, identity.deviceId))
        database.tripDao().upsertTrip(TripEntity("trip-capture", HOUSEHOLD_ID, "Viaje", "Destino", 20_000, 20_002, "[]", null, "", false, 1, 1, 1, identity.deviceId))
        database.tripDao().upsertActivity(TripActivityEntity("trip-activity-capture", "trip-capture", 0, 720, "Museo", "museum", "", "", false, 1, 1, 1, identity.deviceId))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun capturesAreOrderedIsolatedAndReadableAtOriginalResolution() = runBlocking {
        val planOwner = ActivityCaptureOwner.Plan("plan-activity-capture")
        val tripOwner = ActivityCaptureOwner.Trip("trip-activity-capture")
        val sources = List(3) { createPng(it) }
        val planDrafts = sources.mapIndexed { index, file -> repository.stage(Uri.fromFile(file), "Entrada $index.png", "image/png") }
        val tripDraft = repository.stage(Uri.fromFile(sources.first()), "Reserva.png", "image/png")
        try {
            assertTrue(repository.add(planOwner, planDrafts))
            assertTrue("Repeating the same completed batch must be idempotent.", repository.add(planOwner, planDrafts))
            assertTrue(repository.add(tripOwner, listOf(tripDraft)))
            val captures = repository.observe(planOwner).first()
            assertEquals(3, captures.size)
            assertEquals(listOf(0, 1, 2), captures.map { it.position })
            assertEquals(1, repository.observe(tripOwner).first().size)
            assertEquals(3, repository.observeCounts().first().first { it.owner == planOwner }.count)

            val opened = repository.openOriginal(planOwner, captures.first().id)
            assertTrue(opened is ActivityCaptureFileResult.Ready)
            val persisted = (opened as ActivityCaptureFileResult.Ready).uri
            val actual = context.contentResolver.openInputStream(persisted)!!.use { it.readBytes() }
            assertArrayEquals(sources.first().readBytes(), actual)

            assertTrue(repository.delete(planOwner, captures[1]))
            assertEquals(listOf(0, 2), repository.observe(planOwner).first().map { it.position })
            assertEquals(2, repository.observeCounts().first().first { it.owner == planOwner }.count)

            val replacementSource = createPng(8)
            val replacement = repository.stage(Uri.fromFile(replacementSource), "Reemplazo.png", "image/png")
            try {
                assertTrue(repository.replace(planOwner, captures.first(), replacement))
                assertEquals(2, repository.observe(planOwner).first().size)
                assertTrue(repository.openThumbnail(planOwner, captures.first().id) is ActivityCaptureFileResult.Ready)
            } finally {
                sources.forEach(File::delete)
                replacementSource.delete()
            }
        } finally {
            for (draft in planDrafts + tripDraft) repository.discard(draft)
            sources.forEach(File::delete)
        }
    }

    @Test
    fun cancelledDraftDoesNotCreateAnAssociationAndWrongOwnerIsRejected() = runBlocking {
        val source = createPng(4)
        val draft = repository.stage(Uri.fromFile(source), "Entrada.png", "image/png")
        try {
            assertFalse(repository.add(ActivityCaptureOwner.Plan("missing-activity"), listOf(draft)))
            assertTrue(repository.observe(ActivityCaptureOwner.Plan("plan-activity-capture")).first().isEmpty())
        } finally {
            repository.discard(draft)
            source.delete()
        }
    }

    @Test
    fun ownerDeletionTombstonesItsCapturesWithoutTouchingOtherActivities() = runBlocking {
        val source = createPng(11)
        val draft = repository.stage(Uri.fromFile(source), "Entrada.png", "image/png")
        val owner = ActivityCaptureOwner.Plan("plan-activity-capture")
        try {
            assertTrue(repository.add(owner, listOf(draft)))
            val capture = repository.observe(owner).first().single()
            val cleanup = database.withTransaction {
                repository.tombstoneForActivity(owner, identity.deviceId, 10L)
            }
            repository.cleanupFiles(cleanup)
            assertTrue(repository.observe(owner).first().isEmpty())
            val tombstone = requireNotNull(database.activityCaptureDao().getPlanCapture(capture.id))
            assertTrue(tombstone.deleted)
            assertEquals(0, database.tripDao().countActiveAttachmentReferences(tombstone.attachmentId))
            assertTrue(repository.openOriginal(owner, capture.id) is ActivityCaptureFileResult.Failed)
            assertEquals(1, repository.observe(ActivityCaptureOwner.Trip("trip-activity-capture")).first().size)
        } finally {
            repository.discard(draft)
            source.delete()
        }
    }

    @Test
    fun multiAddRollsBackEveryWriteWhenADatabaseFailureOccursAfterTheFirstInsert() = runBlocking {
        val sourceFiles = List(3) { createPng(it + 20) }
        val drafts = sourceFiles.mapIndexed { index, file -> repository.stage(Uri.fromFile(file), "Rollback $index.png", "image/png") }
        val failedId = drafts[1].id
        try {
            database.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER reject_second_capture BEFORE INSERT ON plan_activity_captures " +
                    "WHEN NEW.id = '$failedId' BEGIN SELECT RAISE(ABORT, 'synthetic capture failure'); END",
            )
            var threw = false
            try {
                repository.add(ActivityCaptureOwner.Plan("plan-activity-capture"), drafts)
            } catch (_: android.database.sqlite.SQLiteException) {
                threw = true
            }
            assertTrue("The injected SQL failure should escape the transaction.", threw)
            assertTrue(repository.observe(ActivityCaptureOwner.Plan("plan-activity-capture")).first().isEmpty())
            for (draft in drafts) {
                assertEquals(0, database.tripDao().countAnyAttachmentReferences(draft.original.id))
                assertEquals(0, database.tripDao().countAnyAttachmentReferences(draft.thumbnail.id))
                assertEquals(null, database.tripDao().getAttachment(draft.original.id))
                assertEquals(null, database.tripDao().getAttachment(draft.thumbnail.id))
            }
            database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_second_capture")
            assertTrue(repository.add(ActivityCaptureOwner.Plan("plan-activity-capture"), drafts))
            assertEquals(3, repository.observe(ActivityCaptureOwner.Plan("plan-activity-capture")).first().size)
        } finally {
            runCatching { database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS reject_second_capture") }
            drafts.forEach { repository.discard(it) }
            sourceFiles.forEach(File::delete)
        }
    }

    @Test
    fun invalidCaptureInTheMiddleOrAtTheEndPreventsEveryBatchWrite() = runBlocking {
        val owner = ActivityCaptureOwner.Plan("plan-activity-capture")
        val cases = listOf(1, 2)
        for ((caseIndex, invalidIndex) in cases.withIndex()) {
            val files = List(3) { createPng(caseIndex * 10 + it + 50) }
            val drafts = files.mapIndexed { index, file -> repository.stage(Uri.fromFile(file), "Invalid $caseIndex-$index.png", "image/png") }
            try {
                store.delete(drafts[invalidIndex].original.localPath)
                assertFalse(repository.add(owner, drafts))
                assertTrue(repository.observe(owner).first().isEmpty())
                for (draft in drafts) {
                    assertEquals(0, database.tripDao().countAnyAttachmentReferences(draft.original.id))
                    assertEquals(0, database.tripDao().countAnyAttachmentReferences(draft.thumbnail.id))
                }
            } finally {
                drafts.forEach { repository.discard(it) }
                files.forEach(File::delete)
            }
        }
    }

    @Test
    fun planAndTripActivityAndCaptureChangesRollbackTogether() = runBlocking {
        val sync = RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier())
        val plans = RoomPlanRepository(database, deviceManager, sync, unusedHouseholdRepository, store, repository)
        val trips = RoomTripRepository(database, database.tripDao(), deviceManager, sync, store, repository)

        val planFiles = List(3) { createPng(it + 30) }
        val planDrafts = planFiles.mapIndexed { index, file -> repository.stage(Uri.fromFile(file), "Plan $index.png", "image/png") }
        try {
            database.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER reject_plan_commit BEFORE INSERT ON plan_activity_captures " +
                    "WHEN NEW.id = '${planDrafts.last().id}' BEGIN SELECT RAISE(ABORT, 'synthetic plan failure'); END",
            )
            var threw = false
            try {
                plans.saveActivity(null, "plan-capture", "Actividad nueva", "theater", 600, null, "", null, null, "", ActivityCaptureChanges(added = planDrafts))
            } catch (_: android.database.sqlite.SQLiteException) {
                threw = true
            }
            assertTrue(threw)
            assertTrue(database.planDao().observeActivities("plan-capture", HOUSEHOLD_ID).first().isEmpty())
            assertTrue(sync.observeAll(HOUSEHOLD_ID).first().isEmpty())
            assertTrue(repository.observeCounts().first().isEmpty())

            database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_plan_commit")
            assertTrue(plans.saveActivity(null, "plan-capture", "Actividad nueva", "theater", 600, null, "", null, null, "", ActivityCaptureChanges(added = planDrafts)))
            assertEquals(1, database.planDao().observeActivities("plan-capture", HOUSEHOLD_ID).first().size)
            assertEquals(1, sync.observeAll(HOUSEHOLD_ID).first().size)
            val activity = plans.observeActivities("plan-capture").first().single()
            val owner = ActivityCaptureOwner.Plan(activity.id)
            val before = repository.observe(owner).first()
            assertEquals(3, before.size)

            val replacementFile = createPng(90)
            val addedFile = createPng(91)
            val replacementDraft = repository.stage(Uri.fromFile(replacementFile), "Replacement.png", "image/png")
            val addedDraft = repository.stage(Uri.fromFile(addedFile), "Added.png", "image/png")
            try {
                val changes = ActivityCaptureChanges(
                    retained = listOf(ActivityCaptureRevision(before[0].id, before[0].version)),
                    added = listOf(addedDraft),
                    replaced = listOf(ActivityCaptureReplacement(ActivityCaptureRevision(before[1].id, before[1].version), replacementDraft)),
                    removed = listOf(ActivityCaptureRevision(before[2].id, before[2].version)),
                )
                database.openHelper.writableDatabase.execSQL(
                    "CREATE TRIGGER reject_plan_edit BEFORE UPDATE ON plan_activity_captures " +
                        "WHEN NEW.id = '${before[1].id}' BEGIN SELECT RAISE(ABORT, 'synthetic edit failure'); END",
                )
                var editThrew = false
                try {
                    plans.saveActivity(activity, activity.planId, "Nombre no confirmado", activity.type, activity.startMinutes,
                        activity.endMinutes, activity.location, activity.latitude, activity.longitude, activity.notes, changes)
                } catch (_: android.database.sqlite.SQLiteException) {
                    editThrew = true
                }
                assertTrue(editThrew)
                assertEquals("Actividad nueva", plans.observeActivities("plan-capture").first().single().name)
                assertEquals(before.map { it.id to it.version }, repository.observe(owner).first().map { it.id to it.version })
                assertTrue(repository.openOriginal(owner, before[1].id) is ActivityCaptureFileResult.Ready)
                assertEquals(1, sync.observeAll(HOUSEHOLD_ID).first().size)
                assertEquals(0, database.tripDao().countAnyAttachmentReferences(replacementDraft.original.id))
                assertEquals(0, database.tripDao().countAnyAttachmentReferences(addedDraft.original.id))

                database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_plan_edit")
                assertTrue(plans.saveActivity(activity, activity.planId, "Nombre confirmado", activity.type, activity.startMinutes,
                    activity.endMinutes, activity.location, activity.latitude, activity.longitude, activity.notes, changes))
                val after = repository.observe(owner).first()
                assertEquals("Nombre confirmado", plans.observeActivities("plan-capture").first().single().name)
                assertEquals(3, after.size)
                assertEquals(before[0].id, after[0].id)
                assertEquals(before[0].version, after[0].version)
                assertEquals(before[1].id, after[1].id)
                assertEquals(before[1].position, after[1].position)
                assertEquals(before[1].version + 1L, after[1].version)
                assertEquals(addedDraft.id, after.last().id)
                assertEquals(3, after.last().position)
                assertEquals(2, sync.observeAll(HOUSEHOLD_ID).first().size)
            } finally {
                runCatching { database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS reject_plan_edit") }
                repository.discard(replacementDraft)
                repository.discard(addedDraft)
                replacementFile.delete()
                addedFile.delete()
            }
        } finally {
            runCatching { database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS reject_plan_commit") }
            planDrafts.forEach { repository.discard(it) }
            planFiles.forEach(File::delete)
        }

        val tripFiles = List(2) { createPng(it + 40) }
        val tripDrafts = tripFiles.mapIndexed { index, file -> repository.stage(Uri.fromFile(file), "Trip $index.png", "image/png") }
        try {
            database.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER reject_trip_commit BEFORE INSERT ON trip_activity_captures " +
                    "WHEN NEW.id = '${tripDrafts.last().id}' BEGIN SELECT RAISE(ABORT, 'synthetic trip failure'); END",
            )
            val saveTrip = suspend { trips.saveActivity(null, "trip-capture", 0, 600, "Actividad nueva", "theater", "", 20_000, notes = "", captureChanges = ActivityCaptureChanges(added = tripDrafts)) }
            var threw = false
            try {
                saveTrip()
            } catch (_: android.database.sqlite.SQLiteException) {
                threw = true
            }
            assertTrue(threw)
            assertTrue(database.tripDao().observeActivities("trip-capture").first().isEmpty())
            assertEquals(2, sync.observeAll(HOUSEHOLD_ID).first().size)

            database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_trip_commit")
            assertEquals(TripActivitySaveResult.SAVED, saveTrip())
            assertEquals(1, database.tripDao().observeActivities("trip-capture").first().size)
            assertEquals(2, repository.observe(ActivityCaptureOwner.Trip(database.tripDao().observeActivities("trip-capture").first().single().id)).first().size)
            assertEquals(3, sync.observeAll(HOUSEHOLD_ID).first().size)
        } finally {
            runCatching { database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS reject_trip_commit") }
            tripDrafts.forEach { repository.discard(it) }
            tripFiles.forEach(File::delete)
        }
    }

    private fun createPng(seed: Int): File {
        val file = File(context.cacheDir, "capture-test-${System.nanoTime()}-$seed.png")
        val bitmap = Bitmap.createBitmap(48, 36, Bitmap.Config.ARGB_8888)
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            bitmap.setPixel(x, y, if ((x + y + seed) % 2 == 0) 0xff000000.toInt() else 0xffffffff.toInt())
        }
        try { FileOutputStream(file).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
        finally { bitmap.recycle() }
        return file
    }

    private val unusedHouseholdRepository = object : HouseholdRepository {
        override fun observeState() = emptyFlow<HouseholdState>()
        override suspend fun ensureDefaults(): HouseholdState = error("Not used in activity-save tests")
        override suspend fun addPerson(name: String): Person? = error("Not used in activity-save tests")
        override suspend fun renamePerson(personId: String, name: String): Person? = error("Not used in activity-save tests")
        override suspend fun deletePerson(personId: String): PersonDeletionResult = error("Not used in activity-save tests")
        override suspend fun resolvePersonTasks(personId: String, replacementPersonId: String?): PersonDeletionResult = error("Not used in activity-save tests")
        override suspend fun addGroup(name: String, memberIds: Set<String>): HouseholdGroup? = error("Not used in activity-save tests")
        override suspend fun renameGroup(groupId: String, name: String): HouseholdGroup? = error("Not used in activity-save tests")
        override suspend fun setGroupMembers(groupId: String, memberIds: Set<String>): HouseholdGroup? = error("Not used in activity-save tests")
        override suspend fun deleteGroup(groupId: String): HouseholdGroup? = error("Not used in activity-save tests")
    }

    private companion object {
        const val HOUSEHOLD_ID = "capture-household"
    }
}
