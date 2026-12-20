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
                names.map { name -> TripCatalogEntry(id(legacyTitle, name), title, name, id, subcategoryId, subcategoryName) },
            )
        },
    )

    val categories: List<TripCatalogCategory> = listOf(
        category("documentacion_personal", "Documentación personal", "Documentacion personal",
            group("identificacion", "Identificación", "DNI de los participantes", "Pasaportes", "Caducidad de los documentos", "Copias digitales de documentos", "Copias fisicas de documentos"),
            group("requisitos_entrada", "Requisitos de entrada", "Visados", "Requisitos de entrada al destino", "Requisitos de transito", "Tramitar visados o autorizaciones electrónicas", "Consultar requisitos de entrada y tránsito", "Comprobar la validez mínima exigida del pasaporte", "Guardar documentación accesible sin conexión"),
            group("menores", "Documentación de menores", "Autorizaciones de viaje de menores", "Comprobar documentación de menores", "Gestionar autorizaciones de viaje para menores"),
            group("documentacion_especial", "Documentación especial", "Permiso de conducir", "Permiso internacional de conducir", "Documentacion de vehiculos", "Documentacion de animales de compania", "Certificados necesarios", "Documentacion profesional necesaria", "Documentación de mascotas que viajen", "Preparar copias de documentación importante", "Documentacion de reservas"),
        ),
        category("salud_y_seguros", "Salud y seguros", "Salud y seguros",
            group("cobertura_sanitaria", "Cobertura sanitaria", "Tarjeta sanitaria", "Tarjeta Sanitaria Europea", "Informacion sanitaria del destino", "Consultar cobertura sanitaria en destino", "Solicitar o renovar la tarjeta sanitaria europea cuando proceda", "Consultar requisitos y recomendaciones sanitarias", "Vacunas o requisitos sanitarios"),
            group("seguros", "Seguros", "Seguro medico de viaje", "Seguro de cancelacion", "Coberturas y exclusiones del seguro", "Telefonos de asistencia", "Contratar seguro de viaje", "Valorar seguro de cancelación", "Guardar datos de asistencia del seguro"),
            group("medicacion", "Medicación", "Medicacion habitual", "Recetas medicas", "Botiquin", "Comprobar restricciones de transporte de medicamentos", "Preparar recetas e informes médicos necesarios", "Organizar conservación de medicamentos especiales"),
            group("necesidades_especiales", "Necesidades especiales", "Alergias e intolerancias", "Necesidades medicas especiales", "Preparar ayudas técnicas y dispositivos médicos", "Consultar necesidades de accesibilidad", "Organizar asistencia sanitaria o especial"),
        ),
        category("transporte_principal", "Transporte principal", "Transporte principal",
            group("avion", "Avión", "Reservar vuelos", "Revisar escalas", "Revisar terminales", "Realizar check-in", "Obtener tarjetas de embarque", "Comprobar conexiones y escalas", "Comprobar datos de pasajeros", "Reservar transporte de ida", "Reservar transporte de vuelta"),
            group("tren", "Tren", "Reservar trenes", "Comprobar estaciones", "Reservar asientos de tren", "Revisar cambios y cancelaciones del tren"),
            group("autobus", "Autobús", "Reservar autobuses", "Comprobar estaciones de autobús", "Revisar condiciones del billete de autobús"),
            group("barco", "Barco", "Reservar ferris", "Comprobar puertos", "Reservar transporte de vehiculos", "Reservar transporte de vehículos en barco cuando proceda"),
            group("vehiculo_particular", "Vehículo particular", "Comprobar documentación del vehículo para circular", "Revisar mantenimiento del vehículo", "Comprobar neumáticos y elementos de seguridad", "Consultar peajes y restricciones de circulación", "Planificar paradas y repostajes o recargas", "Comprobar cobertura de asistencia en carretera", "Preparar documentación del vehículo"),
            group("condiciones_comunes", "Condiciones y asistencia", "Revisar horarios", "Revisar condiciones de equipaje", "Contratar equipaje adicional", "Seleccionar asientos", "Revisar documentacion exigida", "Planificar la llegada al punto de salida", "Gestionar asistencia especial", "Revisar condiciones de cambios y cancelaciones", "Comprobar terminales, estaciones o puertos"),
        ),
        category("desplazamientos_en_destino", "Desplazamientos", "Desplazamientos en destino",
            group("traslados", "Traslados", "Traslado desde el aeropuerto", "Traslado al aeropuerto de regreso", "Organizar traslado al punto de salida", "Organizar traslado desde el punto de llegada", "Organizar traslados de regreso", "Planificar desplazamientos entre alojamientos"),
            group("transporte_publico", "Transporte público", "Transporte publico", "Abonos de transporte", "Consultar transporte público", "Consultar abonos y tarjetas de transporte"),
            group("alquiler_vehiculos", "Alquiler de vehículos", "Alquiler de vehiculo", "Revisar condiciones del alquiler", "Comprobar seguros, franquicias y depósitos", "Comprobar documentación necesaria", "Organizar movilidad accesible"),
            group("aparcamiento_movilidad", "Aparcamiento y movilidad", "Aparcamiento", "Aplicaciones de transporte", "Rutas principales", "Peajes", "Restricciones de circulacion", "Combustible o recarga", "Sillas infantiles", "Alternativas de transporte", "Consultar opciones de taxi y transporte privado", "Reservar aparcamiento", "Consultar zonas de circulación restringida"),
        ),
        category("alojamiento", "Alojamiento", "Alojamiento",
            group(null, null, "Reservar alojamiento", "Confirmar reserva", "Revisar ubicacion", "Revisar horarios de entrada", "Revisar horarios de salida", "Revisar instrucciones de acceso", "Revisar servicios incluidos", "Revisar condiciones de cancelacion", "Revisar depositos y fianzas", "Revisar tasas turisticas", "Confirmar necesidades infantiles", "Confirmar necesidades especiales", "Guardar contacto del alojamiento", "Comprobar disponibilidad de aparcamiento", "Consultar condiciones para menores y mascotas", "Comprobar accesibilidad", "Solicitar equipamiento especial cuando proceda", "Comprobar condiciones de pago", "Gestionar llegada fuera de horario"),
        ),
        category("actividades_y_visitas", "Actividades", "Actividades y visitas",
            group(null, null, "Investigar lugares de interes", "Reservar entradas", "Reservar excursiones", "Reservar visitas guiadas", "Reservar espectaculos", "Reservar restaurantes", "Revisar horarios de apertura", "Revisar dias de cierre", "Revisar restricciones de acceso", "Revisar condiciones meteorologicas previstas", "Preparar alternativas para lluvia", "Planificar tiempos de descanso", "Consultar festividades y eventos", "Consultar requisitos de acceso", "Comprobar restricciones de edad o movilidad", "Consultar condiciones de cancelación", "Preparar equipamiento específico", "Organizar el itinerario diario", "Reservar tiempo libre y descansos"),
        ),
        category("dinero_y_pagos", "Dinero y pagos", "Dinero y pagos",
            group(null, null, "Establecer presupuesto", "Revisar moneda del destino", "Preparar efectivo", "Revisar tarjetas bancarias", "Revisar comisiones", "Revisar limites de pago", "Comprobar pagos pendientes", "Preparar fondo para imprevistos", "Revisar gastos contratados", "Consultar medios de pago habituales", "Consultar comisiones por cambio de moneda", "Consultar comisiones por retirada de efectivo", "Preparar medios de pago alternativos", "Comprobar depósitos y fianzas", "Organizar gastos compartidos", "Guardar datos de contacto bancario para incidencias"),
        ),
        category("tecnologia_y_comunicaciones", "Tecnología", "Tecnologia y comunicaciones",
            group("conectividad", "Conectividad", "Revisar roaming", "Contratar SIM o eSIM", "Organizar conexión a internet", "Valorar SIM o eSIM", "Preparar adaptadores de enchufe", "Comprobar compatibilidad eléctrica"),
            group("dispositivos", "Dispositivos", "Preparar cargadores", "Preparar bateria externa", "Comprobar restricciones de transporte de baterías", "Realizar copias de seguridad de dispositivos", "Comprobar acceso a cuentas importantes", "Preparar alternativas de autenticación", "Revisar almacenamiento disponible"),
            group("informacion_sin_conexion", "Información sin conexión", "Descargar mapas sin conexion", "Descargar documentacion", "Descargar aplicaciones necesarias", "Guardar contactos importantes", "Descargar documentación y reservas", "Descargar recursos de traducción", "Comprobar disponibilidad de espacio para fotografías"),
        ),
        category("equipaje_y_compras", "Equipaje", "Equipaje y compras",
            group(null, null, "Preparar equipaje", "Revisar prevision meteorologica", "Revisar ropa necesaria", "Revisar calzado", "Preparar productos de higiene", "Preparar articulos infantiles", "Preparar accesorios especiales", "Comprar articulos pendientes", "Revisar peso del equipaje", "Revisar dimensiones permitidas", "Seleccionar equipaje adecuado", "Preparar ropa según clima y actividades", "Preparar calzado adecuado", "Comprobar restricciones de líquidos", "Comprobar restricciones de artículos transportados", "Identificar el equipaje", "Preparar equipaje de mano", "Preparar equipamiento de mascotas que viajen", "Preparar equipamiento deportivo o especializado", "Organizar ropa sucia y artículos húmedos", "Reservar espacio para compras o necesidades del regreso"),
        ),
        category("preparacion_del_hogar", "Hogar y gestión de la ausencia", "Preparacion del hogar",
            group("mascotas", "Mascotas", "Organizar cuidado de animales", "Organizar el cuidado de las mascotas durante el viaje", "Reservar residencia u hotel para mascotas", "Acordar su cuidado con familiares o cuidadores", "Preparar alimentación suficiente", "Preparar medicación e instrucciones de cuidado", "Entregar llaves y datos de contacto al cuidador", "Facilitar datos del veterinario", "Organizar entrega y recogida de las mascotas"),
            group("plantas_jardin", "Plantas y jardín", "Organizar cuidado de plantas", "Organizar el riego de las plantas", "Programar el riego automático", "Organizar mantenimiento del jardín", "Proteger las plantas frente al frío o calor"),
            group("climatizacion_suministros", "Climatización y suministros", "Revisar calefaccion o climatizacion", "Revisar programación de la calefacción", "Revisar programación de la caldera", "Configurar modo vacaciones de equipos compatibles", "Revisar programación del aire acondicionado", "Revisar los suministros que convenga cerrar", "Programar climatización para el regreso"),
            group("seguridad_hogar", "Seguridad del hogar", "Revisar ventanas y puertas", "Revisar funcionamiento de la alarma", "Configurar alarma para el periodo de ausencia", "Comprobar cámaras y sensores", "Programar luces de simulación de presencia", "Organizar custodia de llaves", "Informar a personas de confianza", "Informar a una persona de confianza", "Facilitar un contacto para emergencias", "Revisar aparatos electricos", "Mantener conectados los equipos necesarios para la seguridad"),
            group("correo_entregas", "Correo y entregas", "Organizar recogida de correspondencia", "Organizar recogida del correo", "Reprogramar entregas de paquetes", "Suspender temporalmente entregas periódicas", "Gestionar pedidos pendientes de recepción"),
            group("alimentacion_limpieza", "Alimentación y limpieza", "Revisar alimentos perecederos", "Gestionar residuos", "Consumir o conservar alimentos perecederos", "Revisar alimentos que caducarán durante la ausencia", "Vaciar cubos de basura", "Dejar limpia la vajilla", "Gestionar ropa pendiente de lavar", "Preparar alimentos básicos para el regreso"),
            group("automatizaciones_dispositivos", "Automatizaciones y dispositivos", "Revisar rutinas domóticas habituales", "Desactivar automatizaciones innecesarias", "Programar dispositivos para el periodo de ausencia", "Revisar enchufes inteligentes y temporizadores", "Revisar alarmas y despertadores habituales"),
            group("obligaciones_servicios", "Obligaciones y servicios", "Reprogramar citas durante el viaje", "Avisar al personal de limpieza o mantenimiento", "Organizar pagos con vencimiento durante la ausencia", "Delegar responsabilidades domésticas", "Organizar cuidado de personas dependientes", "Resolver gestiones pendientes antes de salir"),
        ),
        category("organizacion_personal", "Organización", "Organizacion personal",
            group(null, null, "Solicitar vacaciones o permisos", "Revisar compromisos previos", "Organizar horarios familiares", "Organizar desplazamiento de salida", "Compartir informacion con participantes", "Distribuir responsabilidades", "Preparar contactos de emergencia", "Revisar necesidades particulares", "Confirmar vacaciones y permisos", "Coordinar disponibilidad de participantes", "Organizar responsabilidades de preparación", "Compartir información del viaje", "Compartir itinerario", "Organizar horarios de salida", "Consultar información general del destino", "Consultar costumbres y normativa local relevante", "Consultar diferencias horarias", "Consultar festividades y horarios comerciales", "Preparar necesidades específicas de menores", "Organizar asistencia para participantes que la necesiten", "Coordinar el regreso y la reincorporación a las obligaciones habituales"),
        ),
        category("comprobaciones_finales", "Comprobaciones finales", "Comprobaciones finales",
            group("documentacion_reservas", "Documentación y reservas", "Confirmar documentacion", "Confirmar billetes", "Confirmar reservas", "Revisar documentación personal", "Comprobar billetes", "Comprobar tarjetas de embarque", "Comprobar reservas de alojamiento", "Comprobar reservas de actividades", "Confirmar disponibilidad de documentación sin conexión"),
            group("transporte_salida", "Transporte y salida", "Confirmar hora de salida", "Comprobar estado del transporte", "Revisar horarios y posibles cambios", "Confirmar traslado al punto de salida", "Comprobar hora prevista de salida", "Comprobar combustible o carga del vehículo"),
            group("equipaje_dispositivos", "Equipaje y dispositivos", "Confirmar equipaje", "Confirmar medicacion", "Confirmar dinero y tarjetas", "Confirmar dispositivos cargados", "Realizar revisión final del equipaje", "Comprobar peso y dimensiones finales", "Comprobar medicación", "Comprobar cargadores y dispositivos", "Cargar teléfonos y baterías externas", "Comprobar medios de pago"),
            group("antes_de_cerrar", "Antes de cerrar la puerta", "Revisar preparativos pendientes", "Comprobar puertas y ventanas", "Comprobar estado de persianas y toldos", "Comprobar cocina, horno y electrodomésticos", "Desconectar aparatos innecesarios", "Comprobar los suministros que deban quedar cerrados", "Comprobar configuración de calefacción y climatización", "Comprobar automatizaciones programadas", "Confirmar que las mascotas quedan atendidas", "Sacar la basura", "Comprobar que llevamos las llaves", "Activar la alarma del hogar cuando proceda"),
        ),
    )

    val entries: List<TripCatalogEntry> = categories.flatMap { it.entries }
    val categoryById: Map<String, TripCatalogCategory> = categories.associateBy { it.id }
    val entryById: Map<String, TripCatalogEntry> = entries.associateBy { it.id }
    val PACKING_PREPARATION_ID: String = id("Equipaje y compras", "Preparar equipaje")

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
