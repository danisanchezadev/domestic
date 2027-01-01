package com.majyd.casa.ui.plans

import com.majyd.casa.ui.icons.DomesticIcons
import java.util.Locale

internal fun planActivityIcon(type: String): DomesticIcons = when (type.uppercase(Locale.ROOT)) {
    "FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "TAXI_TRANSFER", "OTHER_TRANSPORT", "TRANSPORT" -> DomesticIcons.Trips
    "THEATER" -> DomesticIcons.Plans
    "CINEMA" -> DomesticIcons.Calendar
    "MUSEUM" -> DomesticIcons.RecipeBook
    "CONCERT" -> DomesticIcons.Groups
    "EXHIBITION" -> DomesticIcons.Information
    "CAFETERIA" -> DomesticIcons.Lunch
    "BAR" -> DomesticIcons.Dinner
    "FAST_FOOD" -> DomesticIcons.Shopping
    "PARK" -> DomesticIcons.Home
    "HIKING" -> DomesticIcons.Map
    "ZOO" -> DomesticIcons.People
    "AQUARIUM", "POOL" -> DomesticIcons.Wifi
    "THEME_PARK" -> DomesticIcons.Trips
    "BEACH" -> DomesticIcons.Map
    "GAMES" -> DomesticIcons.Shopping
    "SPORT", "SPA" -> DomesticIcons.Timer
    "CYCLING" -> DomesticIcons.Trips
    "METRO" -> DomesticIcons.Map
    "MARKET" -> DomesticIcons.Shopping
    "MEETING" -> DomesticIcons.Contacts
    "CELEBRATION" -> DomesticIcons.Groups
    "WALK", "CULTURAL_VISIT" -> DomesticIcons.Map
    "TOURIST_VISIT" -> DomesticIcons.Location
    "GUIDED_TOUR" -> DomesticIcons.People
    "EXCURSION" -> DomesticIcons.Trips
    "ACCOMMODATION", "LODGING" -> DomesticIcons.Household
    "CHECK_IN", "CHECK_OUT", "REST", "FREE_TIME", "OTHER" -> DomesticIcons.Calendar
    "RESTAURANT" -> DomesticIcons.Lunch
    "SHOW" -> DomesticIcons.Plans
    "SHOPPING" -> DomesticIcons.Shopping
    else -> DomesticIcons.Calendar
}
