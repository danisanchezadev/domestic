package com.majyd.casa.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.data.model.EconomyMovement
import com.majyd.casa.data.model.EconomyMovementOrigin
import com.majyd.casa.data.model.EconomyMovementType
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EconomyMonthlyBalanceDaoTest {
    private lateinit var database: CasaDatabase
    private lateinit var dao: EconomyDao

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CasaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.economyDao()
        database.deviceDao().upsert(DeviceIdentityEntity("device-a", "household-a", displayName = "QA", createdAt = 1, updatedAt = 1))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun monthlyAggregateUsesExistingBalanceFormulaAndObservesEditsAndDeletes() = runBlocking {
        val month = YearMonth.of(2027, 7)
        val epochDay = month.atDay(5).toEpochDay()
        dao.upsertMovement(movement("income", "INCOME", 80_000, epochDay))
        dao.upsertMovement(movement("expense", "EXPENSE", 10_000, epochDay))
        dao.upsertMovement(movement("investment", "INVESTMENT", 5_000, epochDay))
        dao.upsertMovement(movement("deleted", "INCOME", 900_000, epochDay).copy(deleted = true))
        dao.upsertMovement(movement("other-household", "INCOME", 700_000, epochDay, household = "household-b"))

        val first = dao.observeMonthlyBalances(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).first().single()
        assertEquals("2027-07", first.monthKey)
        assertEquals(80_000L, first.incomeCents)
        assertEquals(10_000L, first.expenseCents)
        assertEquals(5_000L, first.investmentCents)

        dao.upsertMovement(movement("expense", "EXPENSE", 35_000, epochDay))
        val edited = dao.observeMonthlyBalances(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).first().single()
        assertEquals(35_000L, edited.expenseCents)

        dao.upsertMovement(movement("expense", "EXPENSE", 35_000, epochDay).copy(deleted = true))
        val afterDelete = dao.observeMonthlyBalances(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).first().single()
        assertEquals(0L, afterDelete.expenseCents)
    }

    @Test
    fun extraordinaryExpensesAndRefundsStayOutOfMonthlyAggregatesAndRemainReactive() = runBlocking {
        val july = YearMonth.of(2027, 7)
        dao.upsertMovement(movement("ordinary-expense", "EXPENSE", 10_000, july.atDay(1).toEpochDay()))
        dao.upsertMovement(
            movement("extra-expense", "EXPENSE", 140_000, july.atDay(1).toEpochDay())
                .copy(origin = "EXTRAORDINARY", effectiveDateEpochDay = LocalDate.of(2027, 7, 18).toEpochDay()),
        )
        dao.upsertMovement(
            movement("extra-refund", "EXPENSE", 20_000, july.atDay(1).toEpochDay())
                .copy(origin = "EXTRAORDINARY", refundOfMovementId = "extra-expense", effectiveDateEpochDay = LocalDate.of(2027, 7, 29).toEpochDay()),
        )

        val ordinary = dao.observeMonthlyBalances(july.atDay(1).toEpochDay(), july.atEndOfMonth().toEpochDay()).first().single()
        assertEquals(10_000L, ordinary.expenseCents)

        val allExtra = dao.observeExtraordinaryMovementGraph().first()
        val models = allExtra.map {
            EconomyMovement(
                it.id,
                EconomyMovementType.valueOf(it.type),
                it.amountCents,
                it.categoryId,
                it.dateEpochDay,
                it.deleted,
                EconomyMovementOrigin.valueOf(it.origin),
                it.refundOfMovementId,
                it.effectiveDateEpochDay,
            )
        }
        assertEquals(-120_000L, EconomyCalculations.extraordinaryDeltaCents(models, july, LocalDate.of(2027, 7, 31)))

        dao.upsertMovement(
            movement("extra-refund", "EXPENSE", 60_000, july.atDay(1).toEpochDay())
                .copy(origin = "EXTRAORDINARY", refundOfMovementId = "extra-expense", effectiveDateEpochDay = LocalDate.of(2027, 7, 29).toEpochDay()),
        )
        val updated = dao.observeExtraordinaryMovementGraph().first().map {
            EconomyMovement(it.id, EconomyMovementType.valueOf(it.type), it.amountCents, it.categoryId, it.dateEpochDay, it.deleted, EconomyMovementOrigin.valueOf(it.origin), it.refundOfMovementId, it.effectiveDateEpochDay)
        }
        assertEquals(-80_000L, EconomyCalculations.extraordinaryDeltaCents(updated, july, LocalDate.of(2027, 7, 31)))
        assertEquals(10_000L, dao.observeMonthlyBalances(july.atDay(1).toEpochDay(), july.atEndOfMonth().toEpochDay()).first().single().expenseCents)
    }

    @Test
    fun extraordinaryGraphRetainsKnownParentWhenItIsReclassifiedOrDeleted() = runBlocking {
        val day = YearMonth.of(2027, 7).atDay(1).toEpochDay()
        dao.upsertMovement(movement("parent", "EXPENSE", 10_000, day))
        dao.upsertMovement(movement("refund", "EXPENSE", 2_000, day).copy(origin = "EXTRAORDINARY", refundOfMovementId = "parent"))

        assertTrue(dao.observeExtraordinaryMovementGraph().first().map { it.id }.toSet() == setOf("parent", "refund"))
        dao.upsertMovement(movement("parent", "EXPENSE", 10_000, day).copy(deleted = true))
        val afterTombstone = dao.observeExtraordinaryMovementGraph().first()
        assertTrue(afterTombstone.any { it.id == "parent" && it.deleted })
        assertTrue(afterTombstone.any { it.id == "refund" && !it.deleted })
    }

    private fun movement(id: String, type: String, amount: Long, day: Long, household: String = "household-a") =
        EconomyMovementEntity(id, household, type, amount, "category", day, false, 1, 1, 1, "device-a")
}
