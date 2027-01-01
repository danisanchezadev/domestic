package com.majyd.casa.ui.plans

import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.trips.TripActivityCatalog
import com.majyd.casa.ui.trips.activityTypeCategory
import com.majyd.casa.ui.trips.activityTypeIcon
import com.majyd.casa.ui.trips.activityTypeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripActivityCatalogTest {
    @Test
    fun allFortySixStableTypesHaveExplicitSemanticallyChosenIcons() {
        val expected = mapOf(
            "FLIGHT" to DomesticIcons.ActivityAirplane,
            "TRAIN" to DomesticIcons.ActivityTrain,
            "BUS" to DomesticIcons.ActivityBus,
            "BOAT" to DomesticIcons.ActivityBoat,
            "CAR" to DomesticIcons.ActivityCar,
            "TAXI_TRANSFER" to DomesticIcons.ActivityTaxi,
            "OTHER_TRANSPORT" to DomesticIcons.ActivityBus,
            "WALK" to DomesticIcons.ActivityWalk,
            "TRANSPORT" to DomesticIcons.ActivityBus,
            "ACCOMMODATION" to DomesticIcons.ActivityBed,
            "LODGING" to DomesticIcons.ActivityBed,
            "CHECK_IN" to DomesticIcons.ActivityDoorOpen,
            "CHECK_OUT" to DomesticIcons.ActivityDoor,
            "RESTAURANT" to DomesticIcons.Lunch,
            "CULTURAL_VISIT" to DomesticIcons.ActivityMuseum,
            "TOURIST_VISIT" to DomesticIcons.Location,
            "GUIDED_TOUR" to DomesticIcons.ActivitySignpost,
            "EXCURSION" to DomesticIcons.ActivityMountains,
            "SHOW" to DomesticIcons.ActivityStage,
            "SHOPPING" to DomesticIcons.Shopping,
            "REST" to DomesticIcons.ActivityBed,
            "FREE_TIME" to DomesticIcons.ActivityClock,
            "OTHER" to DomesticIcons.ActivityOther,
            "THEATER" to DomesticIcons.ActivityTheater,
            "CINEMA" to DomesticIcons.ActivityCinema,
            "MUSEUM" to DomesticIcons.ActivityMuseum,
            "CONCERT" to DomesticIcons.ActivityMusic,
            "EXHIBITION" to DomesticIcons.ActivityExhibition,
            "CAFETERIA" to DomesticIcons.ActivityCoffee,
            "BAR" to DomesticIcons.ActivityWine,
            "FAST_FOOD" to DomesticIcons.ActivityHamburger,
            "PARK" to DomesticIcons.ActivityTree,
            "HIKING" to DomesticIcons.ActivityHiking,
            "ZOO" to DomesticIcons.ActivityPaw,
            "AQUARIUM" to DomesticIcons.ActivityFish,
            "THEME_PARK" to DomesticIcons.Plans,
            "BEACH" to DomesticIcons.ActivityUmbrella,
            "GAMES" to DomesticIcons.ActivityGameController,
            "SPORT" to DomesticIcons.ActivitySport,
            "CYCLING" to DomesticIcons.ActivityBicycle,
            "POOL" to DomesticIcons.ActivitySwimmingPool,
            "SPA" to DomesticIcons.ActivitySpa,
            "METRO" to DomesticIcons.ActivityTram,
            "MARKET" to DomesticIcons.ActivityBasket,
            "MEETING" to DomesticIcons.Groups,
            "CELEBRATION" to DomesticIcons.ActivityBalloon,
        )

        assertEquals(46, TripActivityCatalog.entries.size)
        assertEquals(46, TripActivityCatalog.ids.distinct().size)
        assertEquals(expected.keys, TripActivityCatalog.ids.toSet())
        expected.forEach { (id, icon) ->
            assertEquals("Wrong icon for $id", icon, TripActivityCatalog.presentation(id).icon)
            assertEquals("Selector/timeline lookup diverged for $id", icon, activityTypeIcon(id))
        }
    }

    @Test
    fun selectorAndDetailsResolveLabelsAndCategoriesFromTheSameCatalog() {
        assertEquals("Teatro", activityTypeLabel("THEATER"))
        assertEquals("Cine", activityTypeLabel("CINEMA"))
        assertEquals("Cultura y espectáculos", activityTypeCategory("MUSEUM"))
        assertEquals("Restauración", activityTypeCategory("CAFETERIA"))
        assertEquals("Ocio y naturaleza", activityTypeCategory("HIKING"))
        assertEquals("Deporte y bienestar", activityTypeCategory("CYCLING"))
        assertEquals("Transporte", activityTypeCategory("METRO"))
        assertEquals("Compras y otros", activityTypeCategory("MARKET"))
    }

    @Test
    fun unknownSynchronizedTypeKeepsGenericFallback() {
        assertEquals(DomesticIcons.Calendar, activityTypeIcon("UNKNOWN_FROM_SYNC"))
        assertEquals("Actividad", activityTypeLabel("UNKNOWN_FROM_SYNC"))
        assertTrue(activityTypeCategory("UNKNOWN_FROM_SYNC").isNotBlank())
        assertNotEquals("UNKNOWN_FROM_SYNC", TripActivityCatalog.ids.first())
    }
}
