package com.majyd.casa.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.EconomyMovementEntity
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

    private fun movement(id: String, type: String, amount: Long, day: Long, household: String = "household-a") =
        EconomyMovementEntity(id, household, type, amount, "category", day, false, 1, 1, 1, "device-a")
}
