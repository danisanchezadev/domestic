package com.majyd.casa

import com.majyd.casa.data.model.TripLuggageCategories
import com.majyd.casa.data.model.TripPackingCatalog
import com.majyd.casa.data.model.TripPackingTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripPackingCatalogTest {
    @Test
    fun catalogueHasStableUniqueKeysAndValidCategories() {
        val keys = TripPackingCatalog.entries.map { it.sourceKey }
        assertEquals(keys.size, keys.distinct().size)
        assertTrue(TripPackingCatalog.entries.all { it.category in TripLuggageCategories.values })
        assertTrue(TripPackingCatalog.entries.all { it.templates.isNotEmpty() })
    }

    @Test
    fun legacyPresetKeysRemainStable() {
        val expected = setOf(
            "general:ropa interior", "general:camisetas", "general:pijama", "general:cepillo de dientes",
            "general:documentacion", "general:cargadores", "frio:abrigo", "frio:guantes", "frio:gorro",
            "frio:calzado impermeable", "calor:ropa ligera", "calor:bañador", "calor:gafas de sol", "calor:protector solar",
        )
        assertTrue(TripPackingCatalog.entryBySourceKey.keys.containsAll(expected))
        assertEquals(setOf(TripPackingTemplate.GENERAL), TripPackingCatalog.entryBySourceKey.getValue("general:documentacion").templates)
    }
}
