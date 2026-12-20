package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.data.model.TripCatalogDecisionItem
import com.majyd.casa.data.model.TripCatalogStates
import com.majyd.casa.data.model.TripPreparationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripCatalogBulkRulesTest {
    @Test
    fun categoryAndSubcategoryBulkScopesAlwaysUseTheirCompleteCatalogEntries() {
        val category = TripCatalog.categories.first { it.subcategories.size > 1 }
        val subcategory = category.subcategories.first { it.entries.size > 1 }
        val filters = listOf(
            category.entries,
            category.entries.filterIndexed { index, _ -> index % 2 == 0 },
            category.entries.take(1),
            emptyList(),
        )

        filters.forEach { visibleEntries ->
            assertTrue(visibleEntries.size <= categoryBulkEntries(category).size)
            assertEquals(category.entries, categoryBulkEntries(category))
            assertEquals(subcategory.entries, subcategoryBulkEntries(subcategory))
        }
    }

    @Test
    fun bulkPreviewCountsChangedDecisionsWithdrawalsCompletedAndPersonalData() {
        val entries = TripCatalog.categories.first().entries.take(3)
        val decisions = listOf(
            TripCatalogDecisionItem("trip", entries[0].id, TripCatalogStates.REQUIRED),
            TripCatalogDecisionItem("trip", entries[1].id, TripCatalogStates.NOT_REQUIRED),
        )
        val tasks = listOf(
            TripPreparationItem("pending", "trip", "Pendiente", entries[0].category, false, entries[0].id, dueDate = 20, assignedPersonId = "person", notes = "Nota"),
            TripPreparationItem("done", "trip", "Completada", entries[1].category, true, entries[1].id),
            TripPreparationItem("custom", "trip", "Independiente", "Personalizado", false, notes = "No retirar"),
        )

        val summary = catalogBulkSummary(entries, decisions, tasks, TripCatalogStates.UNREVIEWED)

        assertEquals(3, summary.totalChecks)
        assertEquals(2, summary.decisionsToChange)
        assertEquals(2, summary.activeTasksToWithdraw)
        assertEquals(1, summary.completedTasksAffected)
        assertTrue(summary.hasPersonalData)
        assertFalse(tasks.single { it.id == "custom" }.catalogId in entries.map { it.id })
    }

    @Test
    fun resettingAlreadyUnreviewedEntriesDoesNotReportDecisionChanges() {
        val entries = TripCatalog.categories.first().entries.take(2)
        val summary = catalogBulkSummary(entries, emptyList(), emptyList(), TripCatalogStates.UNREVIEWED)
        assertEquals(0, summary.decisionsToChange)
        assertEquals(0, summary.activeTasksToWithdraw)
    }
}

private fun categoryBulkEntries(category: com.majyd.casa.data.model.TripCatalogCategory) = catalogBulkScope(category)
private fun subcategoryBulkEntries(subcategory: com.majyd.casa.data.model.TripCatalogSubcategory) = catalogBulkScope(subcategory)
