package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripPreparationItem
import com.majyd.casa.data.model.TripDashboardRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripPreparationCatalogRulesTest {
    @Test
    fun catalogUsesTwelveCategoriesAndRetainsPackingIdentityWithoutProjectBudgetTask() {
        assertEquals(12, TripCatalog.categories.size)
        assertEquals(175, TripCatalog.entries.size)
        assertEquals(TripCatalog.id("Equipaje y compras", "Preparar equipaje"), TripCatalog.PACKING_PREPARATION_ID)
        assertTrue(TripCatalog.categories.all { it.entries.isNotEmpty() })
        assertEquals(TripCatalog.entries.size, TripCatalog.entries.map { it.id }.distinct().size)
        assertFalse(TripCatalog.entries.any { it.name.contains("presupuesto", ignoreCase = true) })
    }

    @Test
    fun preparationProgressCountsSelectedCustomAndHistoricalTasksButNotUnselectedOrWithdrawn() {
        val known = TripCatalog.entries.first()
        val withdrawnEntry = TripCatalog.entries.first { it.id != known.id }
        val unselectedEntry = TripCatalog.entries.first { it.id != known.id && it.id != withdrawnEntry.id }
        val selected = TripPreparationItem("selected", "trip", known.name, known.category, false, known.id)
        val unselected = TripPreparationItem("unselected", "trip", "No activa", unselectedEntry.category, false, unselectedEntry.id)
        val historical = TripPreparationItem("historical", "trip", "Antiguo", "Histórico", true, "removed-id")
        val custom = TripPreparationItem("custom", "trip", "Personalizado", "Personalizados", false)
        val withdrawn = TripPreparationItem("withdrawn", "trip", "Retirado", withdrawnEntry.category, false, withdrawnEntry.id)
        val decisions = listOf(
            TripCatalogDecisionItem("trip", known.id, TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem("trip", withdrawnEntry.id, TripCatalogStates.NOT_REQUIRED),
        )

        val progress = TripDashboardRules.preparationProgress(
            listOf(selected, unselected, historical, custom, withdrawn),
            decisions,
            setOf(known.id, withdrawnEntry.id, unselectedEntry.id),
        )

        assertEquals(3, progress.totalTasks)
        assertEquals(1, progress.completedTasks)
        assertEquals(2, progress.pendingTasks)
    }
}
