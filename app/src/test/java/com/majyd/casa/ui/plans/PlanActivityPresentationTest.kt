package com.majyd.casa.ui.plans

import com.majyd.casa.ui.icons.DomesticIcons
import org.junit.Assert.assertEquals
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
}
