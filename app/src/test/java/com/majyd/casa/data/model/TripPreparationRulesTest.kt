package com.majyd.casa.data.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

    @Test
    fun `overdue tasks sort before upcoming and completed tasks`() {
        val overdue = TripPreparationItem("late", "trip", "Late", "Salud y seguros", false, dueDate = 10)
        val upcoming = TripPreparationItem("soon", "trip", "Soon", "Salud y seguros", false, dueDate = 12)
        val noDate = TripPreparationItem("none", "trip", "No date", "Salud y seguros", false)
        val completed = TripPreparationItem("done", "trip", "Done", "Salud y seguros", true, dueDate = 1)

        assertTrue(TripPreparationRules.isOverdue(overdue, 11))
        assertFalse(TripPreparationRules.isOverdue(completed, 11))
        assertEquals("late", TripPreparationRules.nextDue(listOf(noDate, upcoming, overdue, completed), 11)?.id)
        assertEquals(listOf("late", "soon", "none", "done"), TripPreparationRules.sort(listOf(noDate, completed, upcoming, overdue), TripPreparationSort.DUE_DATE, 11).map { it.id })
        assertNull(TripPreparationRules.nextDue(listOf(noDate, completed), 11))
    }

    @Test
    fun `expanded catalog preserves stable ids and contains no duplicate identifiers`() {
        assertEquals(TripCatalog.entries.size, TripCatalog.entries.map { it.id }.distinct().size)
        val legacyIds = listOf(
            "Documentacion personal" to "DNI de los participantes",
            "Documentacion personal" to "Documentacion de reservas",
            "Transporte principal" to "Reservar vuelos",
            "Actividades y visitas" to "Investigar lugares de interes",
            "Tecnologia y comunicaciones" to "Descargar mapas sin conexion",
            "Equipaje y compras" to "Preparar equipaje",
            "Preparacion del hogar" to "Organizar cuidado de plantas",
            "Preparacion del hogar" to "Informar a personas de confianza",
            "Organizacion personal" to "Distribuir responsabilidades",
            "Comprobaciones finales" to "Confirmar dispositivos cargados",
        ).map { (category, name) -> TripCatalog.id(category, name) }
        assertTrue(legacyIds.all { id -> id in TripCatalog.entryById }, legacyIds.filterNot { id -> id in TripCatalog.entryById }.toString())
    }
}
