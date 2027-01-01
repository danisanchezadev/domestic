package com.majyd.casa.ui.trips

import com.majyd.casa.ui.icons.DomesticIcons
import java.util.Locale

internal data class TripActivityPresentation(val label: String, val icon: DomesticIcons)

internal fun tripActivityPresentation(type: String): TripActivityPresentation = when (type.uppercase(Locale.ROOT)) {
    "FLIGHT" -> TripActivityPresentation("Vuelo", DomesticIcons.Trips)
    "TRAIN" -> TripActivityPresentation("Tren", DomesticIcons.Trips)
    "BUS" -> TripActivityPresentation("Autobús", DomesticIcons.Trips)
    "BOAT" -> TripActivityPresentation("Barco", DomesticIcons.Trips)
    "CAR" -> TripActivityPresentation("Coche", DomesticIcons.Trips)
    "TAXI_TRANSFER" -> TripActivityPresentation("Taxi o traslado", DomesticIcons.Trips)
    "OTHER_TRANSPORT", "TRANSPORT" -> TripActivityPresentation("Otro transporte", DomesticIcons.Trips)
    "WALK" -> TripActivityPresentation("Paseo", DomesticIcons.Map)
    "ACCOMMODATION", "LODGING" -> TripActivityPresentation("Alojamiento", DomesticIcons.Household)
    "CHECK_IN" -> TripActivityPresentation("Entrada", DomesticIcons.Calendar)
    "CHECK_OUT" -> TripActivityPresentation("Salida", DomesticIcons.Calendar)
    "RESTAURANT" -> TripActivityPresentation("Restaurante", DomesticIcons.Lunch)
    "THEATER" -> TripActivityPresentation("Teatro", DomesticIcons.Plans)
    "CINEMA" -> TripActivityPresentation("Cine", DomesticIcons.Calendar)
    "MUSEUM" -> TripActivityPresentation("Museo", DomesticIcons.RecipeBook)
    "CONCERT" -> TripActivityPresentation("Concierto", DomesticIcons.Groups)
    "EXHIBITION" -> TripActivityPresentation("Exposición", DomesticIcons.Information)
    "CAFETERIA" -> TripActivityPresentation("Cafetería", DomesticIcons.Lunch)
    "BAR" -> TripActivityPresentation("Bar", DomesticIcons.Dinner)
    "FAST_FOOD" -> TripActivityPresentation("Comida rápida", DomesticIcons.Shopping)
    "PARK" -> TripActivityPresentation("Parque", DomesticIcons.Home)
    "HIKING" -> TripActivityPresentation("Senderismo", DomesticIcons.Map)
    "ZOO" -> TripActivityPresentation("Zoo", DomesticIcons.People)
    "AQUARIUM" -> TripActivityPresentation("Acuario", DomesticIcons.Wifi)
    "THEME_PARK" -> TripActivityPresentation("Parque temático", DomesticIcons.Plans)
    "BEACH" -> TripActivityPresentation("Playa", DomesticIcons.Map)
    "GAMES" -> TripActivityPresentation("Juegos", DomesticIcons.Shopping)
    "SPORT" -> TripActivityPresentation("Deporte", DomesticIcons.Timer)
    "CYCLING" -> TripActivityPresentation("Ciclismo", DomesticIcons.Trips)
    "POOL" -> TripActivityPresentation("Piscina", DomesticIcons.Wifi)
    "SPA" -> TripActivityPresentation("Spa", DomesticIcons.Timer)
    "METRO" -> TripActivityPresentation("Metro", DomesticIcons.Map)
    "MARKET" -> TripActivityPresentation("Mercado", DomesticIcons.Shopping)
    "MEETING" -> TripActivityPresentation("Reunión", DomesticIcons.People)
    "CELEBRATION" -> TripActivityPresentation("Celebración", DomesticIcons.Groups)
    "CULTURAL_VISIT" -> TripActivityPresentation("Visita cultural", DomesticIcons.Map)
    "TOURIST_VISIT" -> TripActivityPresentation("Visita", DomesticIcons.Map)
    "GUIDED_TOUR" -> TripActivityPresentation("Visita guiada", DomesticIcons.Map)
    "EXCURSION" -> TripActivityPresentation("Excursión", DomesticIcons.Map)
    "SHOW" -> TripActivityPresentation("Espectáculo", DomesticIcons.Plans)
    "SHOPPING" -> TripActivityPresentation("Compras", DomesticIcons.Shopping)
    "REST" -> TripActivityPresentation("Descanso", DomesticIcons.Calendar)
    "FREE_TIME" -> TripActivityPresentation("Tiempo libre", DomesticIcons.Calendar)
    else -> TripActivityPresentation("Actividad", DomesticIcons.Calendar)
}

internal fun activityTypeCategory(type: String): String = when (type.uppercase(Locale.ROOT)) {
    "THEATER", "CINEMA", "MUSEUM", "CONCERT", "EXHIBITION", "SHOW", "CULTURAL_VISIT", "GUIDED_TOUR" -> "Cultura y espectáculos"
    "CAFETERIA", "RESTAURANT", "BAR", "FAST_FOOD" -> "Restauración"
    "WALK", "PARK", "HIKING", "ZOO", "AQUARIUM", "THEME_PARK", "BEACH", "GAMES", "EXCURSION", "TOURIST_VISIT" -> "Ocio y naturaleza"
    "SPORT", "CYCLING", "POOL", "SPA", "REST", "FREE_TIME" -> "Deporte y bienestar"
    "FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "TAXI_TRANSFER", "OTHER_TRANSPORT", "TRANSPORT", "METRO" -> "Transporte"
    "SHOPPING", "MARKET", "MEETING", "CELEBRATION", "OTHER" -> "Compras y otros"
    else -> "Compras y otros"
}

internal fun activityTypeIcon(type: String): DomesticIcons = tripActivityPresentation(type).icon
internal fun activityTypeLabel(type: String): String = tripActivityPresentation(type).label
