package com.majyd.casa.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.majyd.casa.data.local.database.CasaDatabase
import com.majyd.casa.data.local.entities.DeviceIdentityEntity
import com.majyd.casa.data.local.entities.EconomySettingsEntity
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
}
