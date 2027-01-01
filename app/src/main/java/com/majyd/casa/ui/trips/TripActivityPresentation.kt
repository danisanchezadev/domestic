package com.majyd.casa.ui.trips

import com.majyd.casa.ui.icons.DomesticIcons
import java.util.Locale

internal data class TripActivityPresentation(
    val id: String,
    val label: String,
    val category: String,
    val icon: DomesticIcons,
)

internal object TripActivityCatalog {
    val entries = listOf(
        TripActivityPresentation("FLIGHT", "Vuelo", "Transporte", DomesticIcons.ActivityAirplane),
        TripActivityPresentation("TRAIN", "Tren", "Transporte", DomesticIcons.ActivityTrain),
        TripActivityPresentation("BUS", "Autobús", "Transporte", DomesticIcons.ActivityBus),
        TripActivityPresentation("BOAT", "Barco", "Transporte", DomesticIcons.ActivityBoat),
        TripActivityPresentation("CAR", "Coche", "Transporte", DomesticIcons.ActivityCar),
        TripActivityPresentation("TAXI_TRANSFER", "Taxi o traslado", "Transporte", DomesticIcons.ActivityTaxi),
        TripActivityPresentation("OTHER_TRANSPORT", "Otro transporte", "Transporte", DomesticIcons.ActivityBus),
        TripActivityPresentation("WALK", "Paseo", "Ocio y naturaleza", DomesticIcons.ActivityWalk),
        TripActivityPresentation("TRANSPORT", "Otro transporte", "Transporte", DomesticIcons.ActivityBus),
        TripActivityPresentation("ACCOMMODATION", "Alojamiento", "Compras y otros", DomesticIcons.ActivityBed),
        TripActivityPresentation("LODGING", "Alojamiento", "Compras y otros", DomesticIcons.ActivityBed),
        TripActivityPresentation("CHECK_IN", "Entrada", "Compras y otros", DomesticIcons.ActivityDoorOpen),
        TripActivityPresentation("CHECK_OUT", "Salida", "Compras y otros", DomesticIcons.ActivityDoor),
        TripActivityPresentation("RESTAURANT", "Restaurante", "Restauración", DomesticIcons.Lunch),
        TripActivityPresentation("CULTURAL_VISIT", "Visita cultural", "Cultura y espectáculos", DomesticIcons.ActivityMuseum),
        TripActivityPresentation("TOURIST_VISIT", "Visita", "Ocio y naturaleza", DomesticIcons.Location),
        TripActivityPresentation("GUIDED_TOUR", "Visita guiada", "Cultura y espectáculos", DomesticIcons.ActivitySignpost),
        TripActivityPresentation("EXCURSION", "Excursión", "Ocio y naturaleza", DomesticIcons.ActivityMountains),
        TripActivityPresentation("SHOW", "Espectáculo", "Cultura y espectáculos", DomesticIcons.ActivityStage),
        TripActivityPresentation("SHOPPING", "Compras", "Compras y otros", DomesticIcons.Shopping),
        TripActivityPresentation("REST", "Descanso", "Deporte y bienestar", DomesticIcons.ActivityBed),
        TripActivityPresentation("FREE_TIME", "Tiempo libre", "Deporte y bienestar", DomesticIcons.ActivityClock),
        TripActivityPresentation("OTHER", "Actividad", "Compras y otros", DomesticIcons.ActivityOther),
        TripActivityPresentation("THEATER", "Teatro", "Cultura y espectáculos", DomesticIcons.ActivityTheater),
        TripActivityPresentation("CINEMA", "Cine", "Cultura y espectáculos", DomesticIcons.ActivityCinema),
        TripActivityPresentation("MUSEUM", "Museo", "Cultura y espectáculos", DomesticIcons.ActivityMuseum),
        TripActivityPresentation("CONCERT", "Concierto", "Cultura y espectáculos", DomesticIcons.ActivityMusic),
        TripActivityPresentation("EXHIBITION", "Exposición", "Cultura y espectáculos", DomesticIcons.ActivityExhibition),
        TripActivityPresentation("CAFETERIA", "Cafetería", "Restauración", DomesticIcons.ActivityCoffee),
        TripActivityPresentation("BAR", "Bar", "Restauración", DomesticIcons.ActivityWine),
        TripActivityPresentation("FAST_FOOD", "Comida rápida", "Restauración", DomesticIcons.ActivityHamburger),
        TripActivityPresentation("PARK", "Parque", "Ocio y naturaleza", DomesticIcons.ActivityTree),
        TripActivityPresentation("HIKING", "Senderismo", "Ocio y naturaleza", DomesticIcons.ActivityHiking),
        TripActivityPresentation("ZOO", "Zoo", "Ocio y naturaleza", DomesticIcons.ActivityPaw),
        TripActivityPresentation("AQUARIUM", "Acuario", "Ocio y naturaleza", DomesticIcons.ActivityFish),
        TripActivityPresentation("THEME_PARK", "Parque temático", "Ocio y naturaleza", DomesticIcons.Plans),
        TripActivityPresentation("BEACH", "Playa", "Ocio y naturaleza", DomesticIcons.ActivityUmbrella),
        TripActivityPresentation("GAMES", "Juegos", "Ocio y naturaleza", DomesticIcons.ActivityGameController),
        TripActivityPresentation("SPORT", "Deporte", "Deporte y bienestar", DomesticIcons.ActivitySport),
        TripActivityPresentation("CYCLING", "Ciclismo", "Deporte y bienestar", DomesticIcons.ActivityBicycle),
        TripActivityPresentation("POOL", "Piscina", "Deporte y bienestar", DomesticIcons.ActivitySwimmingPool),
        TripActivityPresentation("SPA", "Spa", "Deporte y bienestar", DomesticIcons.ActivitySpa),
        TripActivityPresentation("METRO", "Metro", "Transporte", DomesticIcons.ActivityTram),
        TripActivityPresentation("MARKET", "Mercado", "Compras y otros", DomesticIcons.ActivityBasket),
        TripActivityPresentation("MEETING", "Reunión", "Compras y otros", DomesticIcons.Groups),
        TripActivityPresentation("CELEBRATION", "Celebración", "Compras y otros", DomesticIcons.ActivityBalloon),
    )

    val ids: List<String> = entries.map(TripActivityPresentation::id)

    private val byId = entries.associateBy(TripActivityPresentation::id)

    fun presentation(type: String): TripActivityPresentation =
        byId[type.uppercase(Locale.ROOT)]
            ?: TripActivityPresentation(type, "Actividad", "Compras y otros", DomesticIcons.Calendar)
}

internal fun activityTypeCategory(type: String): String = TripActivityCatalog.presentation(type).category
internal fun activityTypeIcon(type: String): DomesticIcons = TripActivityCatalog.presentation(type).icon
internal fun activityTypeLabel(type: String): String = TripActivityCatalog.presentation(type).label
