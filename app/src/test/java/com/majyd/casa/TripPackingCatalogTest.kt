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
    fun luggageCategoriesUseApprovedLabelsAndKeepLegacyStoredValuesReadable() {
        assertEquals(
            listOf("Ropa", "Calzado", "Higiene", "Salud", "Documentación", "Tecnología", "Accesorios", "Equipamiento especial", "Otros"),
            TripLuggageCategories.values,
        )
        assertEquals("Higiene", TripLuggageCategories.canonical("Higiene personal"))
        assertEquals("Salud", TripLuggageCategories.canonical("Salud y medicación"))
        assertEquals("Otros", TripLuggageCategories.canonical("Categoría desconocida"))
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

    @Test
    fun equivalentTemplatePresetHasOneCanonicalIdentityAndKeepsLegacyAlias() {
        val canonical = TripPackingCatalog.entryBySourceKey.getValue("general:gafas de sol")
        val legacy = TripPackingCatalog.entryBySourceKey.getValue("calor:gafas de sol")

        assertEquals(canonical, legacy)
        assertTrue(TripPackingTemplate.GENERAL in canonical.templates)
        assertTrue(TripPackingTemplate.WARM in canonical.templates)
        assertEquals("general:gafas de sol", TripPackingCatalog.canonicalSourceKey("calor:gafas de sol"))
        assertEquals(setOf("general:gafas de sol", "calor:gafas de sol"), TripPackingCatalog.compatibleSourceKeys("calor:gafas de sol"))
    }

    @Test
    fun templateRecognizesLegacyKeysAndManuallyCreatedItemsByName() {
        val preset = TripPackingCatalog.entryBySourceKey.getValue("general:gafas de sol")
        assertTrue(TripPackingCatalog.matchesExistingItem(preset, "Gafas de sol", null))
        assertTrue(TripPackingCatalog.matchesExistingItem(preset, "Gafas de sol", "calor:gafas de sol"))
    }
}
