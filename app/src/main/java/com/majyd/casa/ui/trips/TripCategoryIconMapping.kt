package com.majyd.casa.ui.trips

import com.majyd.casa.data.model.TripCatalog
import com.majyd.casa.ui.icons.DomesticIcons

internal object TripCategoryIconMapping {
    private val byCategoryId = mapOf(
        "documentacion_personal" to DomesticIcons.Calendar,
        "salud_y_seguros" to DomesticIcons.Information,
        "transporte_principal" to DomesticIcons.Trips,
        "desplazamientos_en_destino" to DomesticIcons.Map,
        "alojamiento" to DomesticIcons.Household,
        "actividades_y_visitas" to DomesticIcons.Plans,
        "dinero_y_pagos" to DomesticIcons.Economy,
        "tecnologia_y_comunicaciones" to DomesticIcons.Wifi,
        "equipaje_y_compras" to DomesticIcons.Shopping,
        "preparacion_del_hogar" to DomesticIcons.Home,
        "organizacion_personal" to DomesticIcons.People,
        "comprobaciones_finales" to DomesticIcons.Confirm,
    )

    fun forCategory(category: String): DomesticIcons = byCategoryId[TripCatalog.categoryId(category)] ?: DomesticIcons.Tasks
    fun forCategoryId(categoryId: String): DomesticIcons = byCategoryId[categoryId] ?: DomesticIcons.Tasks
}
