package com.majyd.casa.data.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TripPreparationRulesTest {
    private val existing = listOf(TripPreparationItem("1", "trip", "Pasaportes", "Documentación personal", false))

    @Test
    fun `does not add duplicate ignoring case`() {
        assertFalse(TripPreparationRules.canAdd(existing, " pasaportes "))
    }

    @Test
    fun `allows new non blank preparation`() {
        assertTrue(TripPreparationRules.canAdd(existing, "Seguro médico"))
        assertFalse(TripPreparationRules.canAdd(existing, "   "))
    }
}
