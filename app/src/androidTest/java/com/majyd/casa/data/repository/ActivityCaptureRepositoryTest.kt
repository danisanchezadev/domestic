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
import com.majyd.casa.data.model.DeviceIdentity
import com.majyd.casa.sync.DeviceManager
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

    private companion object {
        const val HOUSEHOLD_ID = "capture-household"
    }
}
