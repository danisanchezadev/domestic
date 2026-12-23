package com.majyd.casa.data.model

data class TripCatalogEntry(
    val id: String,
    val category: String,
    val name: String,
    val categoryId: String = TripCatalog.categoryId(category),
    val subcategoryId: String? = null,
    val subcategory: String? = null,
)

data class TripCatalogSubcategory(
    val id: String?,
    val name: String?,
    val entries: List<TripCatalogEntry>,
)

data class TripCatalogCategory(
    val id: String,
    val name: String,
    val subcategories: List<TripCatalogSubcategory>,
) {
    val entries: List<TripCatalogEntry> get() = subcategories.flatMap { it.entries }
}

data class TripCatalogDecisionItem(val tripId: String, val catalogId: String, val state: String, val version: Long = 0L)

object TripCatalogStates {
    const val UNREVIEWED = "UNREVIEWED"
    const val REQUIRED = "REQUIRED"
    const val NOT_REQUIRED = "NOT_REQUIRED"
}

object TripCatalog {
    private fun group(id: String?, title: String?, vararg names: String) = id to (title to names.toList())

    private fun category(
        id: String,
        title: String,
        legacyTitle: String,
        vararg groups: Pair<String?, Pair<String?, List<String>>>,
    ) = TripCatalogCategory(
        id,
        title,
        groups.map { (subcategoryId, value) ->
            val (subcategoryName, names) = value
            TripCatalogSubcategory(
                subcategoryId,
                subcategoryName,
                names.map { name -> TripCatalogEntry(entryId(legacyTitle, name), title, name, id, subcategoryId, subcategoryName) },
            )
        },
    )

    private val directLegacyAliases = mapOf(
        "Documentacion personal|Preparar DNI o pasaportes de los participantes" to "DNI de los participantes",
        "Documentacion personal|Guardar documentación y reservas sin conexión" to "Documentacion de reservas",
        "Transporte principal|Reservar vuelos de ida y vuelta" to "Reservar vuelos",
        "Actividades y visitas|Investigar lugares de interés" to "Investigar lugares de interes",
        "Tecnologia y comunicaciones|Descargar mapas" to "Descargar mapas sin conexion",
        "Preparacion del hogar|Organizar cuidado y riego de plantas" to "Organizar cuidado de plantas",
        "Preparacion del hogar|Informar a personas de confianza y facilitar contactos" to "Informar a personas de confianza",
        "Organizacion personal|Compartir información e itinerario con participantes" to "Compartir informacion con participantes",
        "Comprobaciones finales|Cargar dispositivos y baterías externas" to "Confirmar dispositivos cargados",
    )

    val categories: List<TripCatalogCategory> = listOf(
        category("documentacion_personal", "Documentación personal", "Documentacion personal",
            group("identificacion", "Identificación", "Preparar DNI o pasaportes de los participantes", "Comprobar caducidad y validez exigida", "Preparar copias de documentación importante"),
            group("requisitos_entrada", "Requisitos de entrada", "Consultar requisitos de entrada y tránsito", "Tramitar visados o autorizaciones electrónicas"),
            group("documentacion_especial", "Documentación especial", "Preparar documentación y autorizaciones de menores", "Preparar permiso de conducir", "Obtener permiso internacional de conducir", "Preparar documentación del vehículo", "Preparar documentación de mascotas que viajen", "Preparar certificados y documentación especial", "Guardar documentación y reservas sin conexión"),
        ),
        category("salud_y_seguros", "Salud y seguros", "Salud y seguros",
            group("cobertura_sanitaria", "Cobertura sanitaria", "Consultar cobertura sanitaria en destino", "Preparar tarjeta sanitaria o Tarjeta Sanitaria Europea", "Consultar recomendaciones y requisitos sanitarios", "Gestionar vacunas necesarias"),
            group("seguros", "Seguros", "Contratar seguro de viaje", "Valorar seguro de cancelación", "Revisar coberturas y exclusiones", "Guardar datos de asistencia"),
            group("medicacion", "Medicación y necesidades especiales", "Preparar medicación habitual", "Preparar botiquín", "Preparar recetas e informes médicos", "Revisar transporte y conservación de medicamentos", "Preparar ayudas técnicas y dispositivos médicos", "Organizar asistencia y necesidades especiales"),
        ),
        category("transporte_principal", "Transporte principal", "Transporte principal",
            group("avion", "Avión", "Reservar vuelos de ida y vuelta", "Comprobar escalas y conexiones", "Comprobar datos de pasajeros", "Realizar check-in y obtener tarjetas de embarque"),
            group("tren", "Tren", "Reservar billetes de tren"), group("autobus", "Autobús", "Reservar billetes de autobús"),
            group("barco", "Barco", "Reservar billetes de barco", "Reservar transporte del vehículo"),
            group("vehiculo_particular", "Vehículo particular", "Revisar mantenimiento y elementos de seguridad", "Preparar documentación del vehículo", "Consultar peajes y restricciones", "Planificar paradas y repostajes o recargas", "Comprobar asistencia en carretera"),
            group("comprobaciones_comunes", "Comprobaciones comunes", "Revisar horarios", "Comprobar terminales, estaciones o puertos", "Revisar condiciones de equipaje", "Contratar equipaje adicional", "Seleccionar asientos", "Revisar documentación exigida", "Revisar condiciones de cambios y cancelaciones", "Gestionar asistencia especial"),
        ),
        category("desplazamientos_en_destino", "Desplazamientos", "Desplazamientos en destino",
            group("traslados", "Traslados", "Organizar traslado al punto de salida", "Organizar traslado desde el punto de llegada", "Organizar traslados de regreso", "Planificar desplazamientos entre alojamientos"),
            group("movilidad_en_destino", "Movilidad en destino", "Consultar transporte público y abonos", "Consultar taxis y transporte privado", "Planificar rutas y alternativas", "Preparar aplicaciones de transporte", "Organizar movilidad accesible"),
            group("vehiculos", "Vehículos", "Reservar vehículo de alquiler", "Revisar condiciones, seguros y documentación del alquiler", "Organizar aparcamiento y restricciones de circulación", "Preparar sillas infantiles cuando proceda"),
        ),
        category("alojamiento", "Alojamiento", "Alojamiento",
            group(null, null, "Reservar y confirmar alojamiento", "Comprobar ubicación", "Revisar horarios de entrada y salida", "Consultar instrucciones de acceso", "Gestionar llegada fuera de horario", "Revisar servicios incluidos y aparcamiento", "Revisar pagos, tasas, depósitos y fianzas", "Revisar condiciones de cancelación", "Organizar necesidades especiales, infantiles y de mascotas", "Guardar contacto del alojamiento"),
        ),
        category("actividades_y_visitas", "Actividades y visitas", "Actividades y visitas",
            group("planificacion", "Planificación", "Investigar lugares de interés", "Organizar itinerario diario", "Consultar festividades y eventos", "Consultar horarios y días de cierre", "Revisar restricciones y requisitos de acceso", "Preparar alternativas según el tiempo", "Reservar tiempo libre y descansos"),
            group("reservas", "Reservas", "Reservar entradas y espectáculos", "Reservar excursiones y visitas guiadas", "Reservar restaurantes", "Revisar condiciones de cancelación"),
        ),
        category("dinero_y_pagos", "Dinero y pagos", "Dinero y pagos",
            group(null, null, "Establecer presupuesto", "Consultar moneda y medios de pago en destino", "Preparar efectivo", "Revisar tarjetas y límites bancarios", "Consultar comisiones bancarias", "Preparar medios de pago alternativos y fondo para imprevistos", "Revisar gastos contratados, pagos pendientes y depósitos", "Organizar gastos compartidos", "Guardar contacto bancario para incidencias"),
        ),
        category("tecnologia_y_comunicaciones", "Tecnología", "Tecnologia y comunicaciones",
            group("conectividad", "Conectividad", "Organizar conexión a internet, roaming o SIM", "Preparar adaptadores y comprobar compatibilidad eléctrica"),
            group("dispositivos", "Dispositivos", "Preparar cargadores y batería externa", "Revisar restricciones de transporte de baterías", "Realizar copias de seguridad de dispositivos", "Comprobar acceso a cuentas importantes", "Revisar almacenamiento disponible"),
            group("informacion_sin_conexion", "Información sin conexión", "Descargar mapas", "Descargar aplicaciones necesarias", "Guardar contactos importantes", "Descargar recursos de traducción"),
        ),
        category("equipaje_y_compras", "Equipaje", "Equipaje y compras",
            group(null, null, "Preparar equipaje", "Consultar previsión meteorológica", "Seleccionar maletas y equipaje de mano", "Comprar artículos pendientes", "Revisar peso y dimensiones permitidas", "Comprobar restricciones de líquidos y otros artículos", "Identificar equipaje", "Preparar equipamiento especial", "Reservar espacio para el regreso"),
        ),
        category("preparacion_del_hogar", "Lo que dejamos en casa", "Preparacion del hogar",
            group("mascotas", "Mascotas", "Organizar cuidador o residencia", "Preparar alimentación suficiente", "Preparar medicación e instrucciones", "Entregar llaves y contactos al cuidador", "Facilitar datos del veterinario", "Organizar entrega y recogida"),
            group("plantas_jardin", "Plantas y jardín", "Organizar cuidado y riego de plantas", "Programar riego automático", "Organizar mantenimiento del jardín", "Proteger plantas frente al frío o calor"),
            group("climatizacion_suministros", "Climatización y suministros", "Programar calefacción, caldera o aire acondicionado", "Configurar modo vacaciones", "Revisar suministros que convenga cerrar", "Programar climatización para el regreso"),
            group("seguridad_hogar", "Seguridad del hogar", "Comprobar alarma, cámaras y sensores", "Configurar alarma para la ausencia", "Programar simulación de presencia", "Organizar custodia de llaves", "Informar a personas de confianza y facilitar contactos"),
            group("correo_entregas", "Correo y entregas", "Organizar recogida del correo", "Reprogramar entregas y pedidos pendientes", "Suspender entregas periódicas"),
            group("alimentacion_limpieza", "Alimentación y limpieza", "Consumir o conservar alimentos perecederos", "Gestionar residuos", "Dejar limpia la vajilla", "Gestionar ropa pendiente de lavar", "Preparar alimentos para el regreso"),
            group("automatizaciones_dispositivos", "Automatizaciones y dispositivos", "Revisar y programar rutinas domóticas", "Revisar enchufes inteligentes y temporizadores", "Revisar alarmas y despertadores"),
            group("obligaciones_servicios", "Obligaciones y servicios", "Reprogramar citas", "Avisar al personal de limpieza o mantenimiento", "Organizar pagos durante la ausencia", "Delegar responsabilidades y cuidado de dependientes", "Resolver gestiones pendientes"),
        ),
        category("organizacion_personal", "Organización", "Organizacion personal",
            group(null, null, "Confirmar vacaciones y permisos", "Revisar compromisos previos", "Coordinar disponibilidad y horarios familiares", "Distribuir responsabilidades", "Compartir información e itinerario con participantes", "Preparar contactos de emergencia", "Consultar costumbres y normativa local", "Consultar diferencias horarias", "Consultar festividades y horarios comerciales", "Organizar necesidades particulares de los participantes", "Coordinar regreso y reincorporación"),
        ),
        category("comprobaciones_finales", "Comprobaciones finales", "Comprobaciones finales",
            group("documentacion_reservas", "Documentación y reservas", "Comprobar documentación personal", "Confirmar billetes y tarjetas de embarque", "Confirmar reservas", "Comprobar documentación disponible sin conexión"),
            group("transporte_salida", "Transporte", "Confirmar hora de salida y traslado", "Comprobar estado del transporte y posibles cambios", "Comprobar combustible o carga del vehículo"),
            group("equipaje_dispositivos", "Equipaje y dispositivos", "Realizar revisión final del equipaje", "Comprobar peso y dimensiones finales", "Comprobar medicación", "Comprobar medios de pago", "Cargar dispositivos y baterías externas"),
            group("antes_de_cerrar", "Antes de cerrar la puerta", "Revisar preparativos pendientes", "Comprobar puertas, ventanas, persianas y toldos", "Comprobar cocina y electrodomésticos", "Desconectar aparatos innecesarios", "Comprobar suministros y climatización", "Comprobar automatizaciones y atención de mascotas", "Sacar la basura", "Comprobar llaves y activar alarma cuando proceda"),
        ),
    )

    val entries: List<TripCatalogEntry> = categories.flatMap { it.entries }
    val categoryById: Map<String, TripCatalogCategory> = categories.associateBy { it.id }
    val entryById: Map<String, TripCatalogEntry> = entries.associateBy { it.id }
    val PACKING_PREPARATION_ID: String = id("Equipaje y compras", "Preparar equipaje")

    private fun entryId(legacyCategory: String, name: String): String =
        id(legacyCategory, directLegacyAliases["$legacyCategory|$name"] ?: name)

    fun categoryId(category: String): String = when (category) {
        "Documentación personal", "Documentacion personal" -> "documentacion_personal"
        "Salud y seguros" -> "salud_y_seguros"
        "Transporte principal" -> "transporte_principal"
        "Desplazamientos", "Desplazamientos en destino" -> "desplazamientos_en_destino"
        "Alojamiento" -> "alojamiento"
        "Actividades", "Actividades y visitas" -> "actividades_y_visitas"
        "Dinero y pagos", "Dinero" -> "dinero_y_pagos"
        "Tecnología", "Tecnologia", "Tecnologia y comunicaciones" -> "tecnologia_y_comunicaciones"
        "Equipaje", "Equipaje y compras" -> "equipaje_y_compras"
        "Hogar y gestión de la ausencia", "Preparacion del hogar" -> "preparacion_del_hogar"
        "Organización", "Organizacion personal" -> "organizacion_personal"
        "Comprobaciones finales" -> "comprobaciones_finales"
        else -> key(category)
    }

    fun id(category: String, name: String): String = "catalog:${key(category)}:${key(name)}"
    private fun key(value: String) = value.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
