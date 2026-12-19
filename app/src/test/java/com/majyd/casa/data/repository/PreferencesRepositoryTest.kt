package com.majyd.casa.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.majyd.casa.data.model.TripDashboardSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

class PreferencesRepositoryTest {
    @Test
    fun update_persistsPreferences() = runTest {
        val tempFile = File.createTempFile("preferences", ".preferences_pb").apply {
            delete()
            deleteOnExit()
        }
        val firstJob = SupervisorJob()
        val firstScope = CoroutineScope(firstJob + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(produceFile = { tempFile }, scope = firstScope)
        val repository = PreferencesRepository(store)

        val tripDashboard = TripDashboardSettings(
            planningLimit = 5,
            planningInfo = setOf("dates", "countdown"),
            completedLimit = 0,
            completedInfo = emptySet(),
        )
        repository.update {
            it.copy(
                homeName = "Mi casa",
                domesticWifiSsid = "Casa-5G",
                lastSyncAt = 1234L,
                tripDashboard = tripDashboard,
            )
        }

        assertEquals("Mi casa", repository.preferences.first().homeName)
        assertEquals("Casa-5G", repository.preferences.first().domesticWifiSsid)
        assertEquals(1234L, repository.preferences.first().lastSyncAt)
        assertEquals(tripDashboard, repository.preferences.first().tripDashboard)

        firstJob.cancelAndJoin()
        val restartedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val reopenedStore = PreferenceDataStoreFactory.create(produceFile = { tempFile }, scope = restartedScope)
            val restored = PreferencesRepository(reopenedStore).preferences.first()
            assertEquals("Mi casa", restored.homeName)
            assertEquals("Casa-5G", restored.domesticWifiSsid)
            assertEquals(1234L, restored.lastSyncAt)
            assertEquals(tripDashboard, restored.tripDashboard)
        } finally {
            restartedScope.coroutineContext[kotlinx.coroutines.Job]?.cancelAndJoin()
        }
    }
}
