package com.majyd.casa.data.model

import com.majyd.casa.ui.navigation.AppDestination
import com.majyd.casa.ui.navigation.toDestination
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppPreferencesDashboardCardsTest {
    @Test
    fun normalizerRemovesLegacyCardsAndKeepsConfiguredOrderWithoutReaddingEconomy() {
        val cards = AppPreferences.normalizeDashboardCards(
            listOf(DashboardCard.TASKS, DashboardCard.TRASH, DashboardCard.SHOPPING, DashboardCard.TASKS),
        )

        assertEquals(listOf(DashboardCard.TASKS, DashboardCard.SHOPPING), cards)
    }

    @Test
    fun normalizerAllowsAnEmptyConfiguredList() {
        assertTrue(AppPreferences.normalizeDashboardCards(emptyList()).isEmpty())
    }

    @Test
    fun defaultsDoNotExposeTrashAndIncludeEconomyAsARegularOption() {
        val defaults = AppPreferences.defaultDashboardCards()

        assertFalse(DashboardCard.TRASH in defaults)
        assertTrue(DashboardCard.ECONOMY in defaults)
    }

    @Test
    fun legacyHomeCardOpensAppliancesModule() {
        assertEquals(AppDestination.Appliances, DashboardCard.HOME.toDestination())
    }
}
