package com.majyd.casa.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.EconomySettingsEntity
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import com.majyd.casa.data.model.EconomyRefundIssue
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EconomySyncApplierSavingsTest {
    private lateinit var database: CasaDatabase
    private lateinit var applier: EconomySyncApplier

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java).allowMainThreadQueries().build()
        database.deviceDao().upsert(DeviceIdentityEntity("local-device", "household-a", displayName = "QA", createdAt = 1, updatedAt = 1))
        applier = EconomySyncApplier(database, RoomSyncOperationRepository(database.syncOperationDao(), SyncChangeNotifier()))
    }

    @After
    fun tearDown() { database.close() }

    @Test
    fun legacySettingsPayloadDoesNotEraseSavingsConfigurationAndModernPayloadUpdatesIt() = runTest {
        database.economyDao().upsertSettings(
            EconomySettingsEntity("household-a", 7, "EUR", 0, 0, 1, 1, "local-device", 900_000, "2027-07"),
        )

        val legacy = EconomySettingsSyncPayload("household-a", 6, "EUR", updatedAt = 2, version = 2, updatedByDevice = "remote-device")
        assertTrue(applier.apply(operation("legacy", legacy, 2)))
        var stored = database.economyDao().getSettings("household-a")!!
        assertEquals(6, stored.fiscalStartMonth)
        assertEquals(900_000L, stored.initialSavingsCents)
        assertEquals("2027-07", stored.savingsStartMonthKey)

        val modern = legacy.copy(
            updatedAt = 3,
            version = 3,
            initialSavingsCents = 1_000_000,
            savingsStartMonthKey = "2027-08",
            savingsConfigIncluded = true,
        )
        assertTrue(applier.apply(operation("modern", modern, 3)))
        stored = database.economyDao().getSettings("household-a")!!
        assertEquals(1_000_000L, stored.initialSavingsCents)
        assertEquals("2027-08", stored.savingsStartMonthKey)
    }

    @Test
    fun legacyMovementPayloadPreservesLocalOriginAndEffectiveDate() = runTest {
        val effectiveDay = LocalDate.of(2027, 10, 12).toEpochDay()
        database.economyDao().upsertMovement(
            com.majyd.casa.data.local.entities.EconomyMovementEntity(
                id = "extra-1", householdId = "household-a", type = "EXPENSE", amountCents = 140_000,
                categoryId = "cat", dateEpochDay = YearMonth.of(2027, 10).atDay(1).toEpochDay(), deleted = false,
                createdAt = 1, updatedAt = 1, version = 1, updatedByDevice = "local-device",
                origin = "EXTRAORDINARY", effectiveDateEpochDay = effectiveDay, concept = "Aire acondicionado",
            ),
        )
        val legacy = EconomyMovementSyncPayload(
            "extra-1", "household-a", "EXPENSE", 150_000, "cat", YearMonth.of(2027, 11).atDay(1).toEpochDay(),
            deleted = false, createdAt = 1, updatedAt = 2, version = 2, updatedByDevice = "remote-device",
        )
        assertTrue(applier.apply(movementOperation("legacy-extra", legacy, 2)))
        val stored = database.economyDao().getMovement("extra-1")!!
        assertEquals("EXTRAORDINARY", stored.origin)
        assertEquals(effectiveDay, stored.effectiveDateEpochDay)
        assertEquals(YearMonth.of(2027, 10).atDay(1).toEpochDay(), stored.dateEpochDay)
        assertEquals(150_000L, stored.amountCents)
        assertEquals("Aire acondicionado", stored.concept)
    }

    @Test
    fun refundArrivingBeforeItsOriginalIsRetainedAndAppliedAfterOriginalArrives() = runTest {
        val october = YearMonth.of(2027, 10)
        val originalDate = LocalDate.of(2027, 10, 20)
        val refundDate = LocalDate.of(2027, 10, 28)
        val refund = EconomyMovementSyncPayload(
            id = "refund-1", householdId = "household-a", type = "EXPENSE", amountCents = 30_000,
            categoryId = "cat", dateEpochDay = october.atDay(1).toEpochDay(), deleted = false,
            createdAt = 2, updatedAt = 2, version = 1, updatedByDevice = "remote-device",
            origin = "EXTRAORDINARY", refundOfMovementId = "extra-1", classificationIncluded = true,
            effectiveDateEpochDay = refundDate.toEpochDay(),
        )
        assertTrue(applier.apply(movementOperation("refund-op", refund, 1)))
        assertEquals(1, database.economyDao().observeExtraordinaryMovementGraph().first().size)
        assertEquals(0L, savingsDelta(october))

        val original = refund.copy(
            id = "extra-1", amountCents = 100_000, updatedAt = 3, version = 1,
            refundOfMovementId = null, effectiveDateEpochDay = originalDate.toEpochDay(),
        )
        assertTrue(applier.apply(movementOperation("expense-op", original, 1)))
        assertEquals(-70_000L, savingsDelta(october))
    }

    @Test
    fun concurrentRefundPayloadsRemainCappedAndDiagnosedInEitherArrivalOrder() = runTest {
        val month = YearMonth.of(2027, 10)
        val expenseDate = LocalDate.of(2027, 10, 10)
        val firstRefundDate = expenseDate.plusDays(2)
        val secondRefundDate = expenseDate.plusDays(3)
        val parentFirst = extraordinaryPayload("parent-first", 100_000, expenseDate, null, 1, 1)
        val refundFirst600 = extraordinaryPayload("first-600", 60_000, firstRefundDate, parentFirst.id, 1, 2)
        val refundFirst700 = extraordinaryPayload("first-700", 70_000, secondRefundDate, parentFirst.id, 1, 3)
        val parentSecond = extraordinaryPayload("parent-second", 100_000, expenseDate, null, 1, 4)
        val refundSecond600 = extraordinaryPayload("second-600", 60_000, firstRefundDate, parentSecond.id, 1, 5)
        val refundSecond700 = extraordinaryPayload("second-700", 70_000, secondRefundDate, parentSecond.id, 1, 6)

        listOf(parentFirst, refundFirst600, refundFirst700, refundSecond700, refundSecond600, parentSecond).forEachIndexed { index, payload ->
            assertTrue(applier.apply(movementOperation("concurrent-${index + 1}", payload, payload.version)))
        }

        val movements = database.economyDao().observeExtraordinaryMovementGraph().first().map {
            EconomyMovement(it.id, EconomyMovementType.valueOf(it.type), it.amountCents, it.categoryId, it.dateEpochDay, it.deleted, EconomyMovementOrigin.valueOf(it.origin), it.refundOfMovementId, it.effectiveDateEpochDay)
        }
        assertEquals(6, movements.size)
        val contributions = EconomyCalculations.extraordinaryContributions(movements, month, LocalDate.of(2027, 10, 31))
        assertEquals(100_000L, listOf("first-600", "first-700").sumOf { contributions[it] ?: 0L })
        assertEquals(100_000L, listOf("second-600", "second-700").sumOf { contributions[it] ?: 0L })
        val issues = EconomyCalculations.refundDiagnostics(movements, contributions)
        assertEquals(2, issues.size)
        assertTrue(issues.all { it.issue == EconomyRefundIssue.OVER_REFUNDED && it.excessCents == 30_000L && it.appliedRefundCents == 100_000L })

        val corrected = refundFirst700.copy(amountCents = 40_000, version = 2, updatedAt = 20)
        assertTrue(applier.apply(movementOperation("correct-first-refund", corrected, corrected.version)))
        val correctedMovements = database.economyDao().observeExtraordinaryMovementGraph().first().map {
            EconomyMovement(it.id, EconomyMovementType.valueOf(it.type), it.amountCents, it.categoryId, it.dateEpochDay, it.deleted, EconomyMovementOrigin.valueOf(it.origin), it.refundOfMovementId, it.effectiveDateEpochDay)
        }
        val remaining = EconomyCalculations.refundDiagnostics(
            correctedMovements,
            EconomyCalculations.extraordinaryContributions(correctedMovements, month, LocalDate.of(2027, 10, 31)),
        )
        assertEquals(listOf(parentSecond.id), remaining.map { it.originalId })
    }

    private fun extraordinaryPayload(
        id: String,
        amountCents: Long,
        date: LocalDate,
        parentId: String?,
        version: Long,
        updatedAt: Long,
    ) = EconomyMovementSyncPayload(
        id = id,
        householdId = "household-a",
        type = "EXPENSE",
        amountCents = amountCents,
        categoryId = "cat",
        dateEpochDay = YearMonth.from(date).atDay(1).toEpochDay(),
        deleted = false,
        createdAt = 1,
        updatedAt = updatedAt,
        version = version,
        updatedByDevice = "remote-device",
        origin = "EXTRAORDINARY",
        refundOfMovementId = parentId,
        classificationIncluded = true,
        effectiveDateEpochDay = date.toEpochDay(),
    )

    private suspend fun savingsDelta(reference: YearMonth): Long {
        val movements = database.economyDao().observeExtraordinaryMovementGraph().first().map {
            EconomyMovement(
                it.id, EconomyMovementType.valueOf(it.type), it.amountCents, it.categoryId, it.dateEpochDay, it.deleted,
                EconomyMovementOrigin.valueOf(it.origin), it.refundOfMovementId, it.effectiveDateEpochDay,
            )
        }
        return EconomyCalculations.extraordinaryDeltaCents(movements, reference, LocalDate.of(2027, 10, 31))
    }

    private fun operation(id: String, payload: EconomySettingsSyncPayload, version: Long) = SyncOperation(
        operationId = id,
        householdId = payload.householdId,
        entityType = "economy_settings",
        entityId = payload.householdId,
        payload = EconomySyncPayloadCodec.encode(payload),
        version = version,
        updatedAt = payload.updatedAt,
        deviceId = "remote-device",
        deleted = false,
        applied = false,
    )

    private fun movementOperation(id: String, payload: EconomyMovementSyncPayload, version: Long) = SyncOperation(
        operationId = id,
        householdId = payload.householdId,
        entityType = "economy_movement",
        entityId = payload.id,
        payload = EconomySyncPayloadCodec.encode(payload),
        version = version,
        updatedAt = payload.updatedAt,
        deviceId = payload.updatedByDevice,
        deleted = payload.deleted,
        applied = false,
    )
}
