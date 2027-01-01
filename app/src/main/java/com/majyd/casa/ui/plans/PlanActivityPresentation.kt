package com.majyd.casa.ui.plans

import com.majyd.casa.ui.icons.DomesticIcons
import java.util.Locale

internal fun planActivityIcon(type: String): DomesticIcons = when (type.uppercase(Locale.ROOT)) {
    "FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "TAXI_TRANSFER", "OTHER_TRANSPORT", "TRANSPORT" -> DomesticIcons.Trips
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
