package com.majyd.casa.data.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TripPreparationRulesTest {
    private val existing = listOf(TripPreparationItem("1", "trip", "Pasaportes", "Documentación personal", false))

    @Test
    fun `does not add the same catalog item twice`() {
        val catalogId = TripPreparationRules.catalogId("Documentación personal", "Pasaportes")
        assertFalse(TripPreparationRules.canAddCatalog(existing + TripPreparationItem("2", "trip", "Pasaportes", "Documentación personal", false, catalogId), catalogId))
    }

    @Test
    fun `allows new non blank preparation`() {
        assertTrue(TripPreparationRules.canAdd(existing, "Seguro médico"))
        assertTrue(TripPreparationRules.canAdd(existing, "Pasaportes"))
        assertFalse(TripPreparationRules.canAdd(existing, "   "))
    }
}
