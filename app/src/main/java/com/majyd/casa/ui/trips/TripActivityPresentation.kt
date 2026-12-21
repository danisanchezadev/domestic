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

internal fun activityTypeIcon(type: String): DomesticIcons = tripActivityPresentation(type).icon
internal fun activityTypeLabel(type: String): String = tripActivityPresentation(type).label
