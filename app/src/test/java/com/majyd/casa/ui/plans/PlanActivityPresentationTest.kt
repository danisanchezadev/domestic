package com.majyd.casa.ui.plans

import com.majyd.casa.data.model.TripActivityTypes
import com.majyd.casa.ui.icons.DomesticIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanActivityPresentationTest {
    @Test
    fun mapsPlanTypesToTheirExistingDomesticIcons() {
        assertEquals(DomesticIcons.Plans, planActivityIcon("SHOW"))
        assertEquals(DomesticIcons.Lunch, planActivityIcon("RESTAURANT"))
        assertEquals(DomesticIcons.Map, planActivityIcon("CULTURAL_VISIT"))
        assertEquals(DomesticIcons.Location, planActivityIcon("TOURIST_VISIT"))
        assertEquals(DomesticIcons.People, planActivityIcon("GUIDED_TOUR"))
        assertEquals(DomesticIcons.Trips, planActivityIcon("EXCURSION"))
        assertEquals(DomesticIcons.Calendar, planActivityIcon("OTHER"))
    }

    @Test
    fun unrelatedTypesAreNotAllRenderedAsTheSameGenericIcon() {
        val icons = listOf(
            planActivityIcon("SHOW"),
            planActivityIcon("RESTAURANT"),
            planActivityIcon("CULTURAL_VISIT"),
            planActivityIcon("TOURIST_VISIT"),
            planActivityIcon("GUIDED_TOUR"),
        )

        assertEquals(icons.size, icons.distinct().size)
        assertEquals(DomesticIcons.Calendar, planActivityIcon("UNKNOWN_FROM_SYNC"))
    }

    @Test
    fun allApprovedActivityTypesAreAvailableWithoutReplacingLegacyTypes() {
        val required = listOf(
            "THEATER", "CINEMA", "MUSEUM", "CONCERT", "EXHIBITION", "SHOW",
            "CAFETERIA", "RESTAURANT", "BAR", "FAST_FOOD", "WALK", "PARK", "HIKING", "ZOO",
            "AQUARIUM", "THEME_PARK", "BEACH", "GAMES", "SPORT", "CYCLING", "POOL", "SPA",
            "CAR", "TRAIN", "BUS", "FLIGHT", "BOAT", "METRO", "SHOPPING", "MARKET", "MEETING",
            "CELEBRATION", "TOURIST_VISIT", "OTHER",
        )

        assertTrue(TripActivityTypes.values.containsAll(required))
        assertEquals(46, TripActivityTypes.values.distinct().size)
    }

    @Test
    fun newActivityTypesHaveLocalizedLabelsAndCategorizedSelectorGroups() {
        assertEquals("Teatro", com.majyd.casa.ui.trips.activityTypeLabel("THEATER"))
        assertEquals("Cine", com.majyd.casa.ui.trips.activityTypeLabel("CINEMA"))
        assertEquals("Cultura y espectáculos", com.majyd.casa.ui.trips.activityTypeCategory("MUSEUM"))
        assertEquals("Restauración", com.majyd.casa.ui.trips.activityTypeCategory("CAFETERIA"))
        assertEquals("Ocio y naturaleza", com.majyd.casa.ui.trips.activityTypeCategory("HIKING"))
        assertEquals("Deporte y bienestar", com.majyd.casa.ui.trips.activityTypeCategory("CYCLING"))
        assertEquals("Transporte", com.majyd.casa.ui.trips.activityTypeCategory("METRO"))
        assertEquals("Compras y otros", com.majyd.casa.ui.trips.activityTypeCategory("MARKET"))
    }
}
