package com.majyd.casa.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.majyd.casa.data.model.TripDashboardSettings
import java.io.File
import kotlinx.coroutines.flow.first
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
        val store = PreferenceDataStoreFactory.create(
            produceFile = { tempFile }
        )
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
    }
}
