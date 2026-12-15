package com.majyd.casa.data.model

data class TripCatalogEntry(val id: String, val category: String, val name: String)

data class TripCatalogDecisionItem(val tripId: String, val catalogId: String, val state: String)

object TripCatalogStates {
    const val UNREVIEWED = "UNREVIEWED"
    const val REQUIRED = "REQUIRED"
    const val NOT_REQUIRED = "NOT_REQUIRED"
}

object TripCatalog {
    val entries: List<TripCatalogEntry> = listOf(
        "Documentacion personal" to listOf("DNI de los participantes", "Pasaportes", "Caducidad de los documentos", "Visados", "Autorizaciones de viaje de menores", "Permiso de conducir", "Permiso internacional de conducir", "Documentacion de vehiculos", "Documentacion de animales de compania", "Certificados necesarios", "Copias digitales de documentos", "Copias fisicas de documentos", "Requisitos de entrada al destino", "Requisitos de transito", "Documentacion de reservas"),
        "Salud y seguros" to listOf("Tarjeta sanitaria", "Tarjeta Sanitaria Europea", "Seguro medico de viaje", "Seguro de cancelacion", "Coberturas y exclusiones del seguro", "Medicacion habitual", "Recetas medicas", "Botiquin", "Vacunas o requisitos sanitarios", "Alergias e intolerancias", "Necesidades medicas especiales", "Telefonos de asistencia", "Informacion sanitaria del destino"),
        "Transporte principal" to listOf("Reservar vuelos", "Reservar trenes", "Reservar autobuses", "Reservar ferris", "Revisar horarios", "Revisar escalas", "Revisar terminales", "Revisar condiciones de equipaje", "Contratar equipaje adicional", "Seleccionar asientos", "Realizar check-in", "Obtener tarjetas de embarque", "Revisar documentacion exigida", "Planificar la llegada al punto de salida"),
        "Desplazamientos en destino" to listOf("Traslado desde el aeropuerto", "Traslado al aeropuerto de regreso", "Alquiler de vehiculo", "Aparcamiento", "Transporte publico", "Abonos de transporte", "Aplicaciones de transporte", "Rutas principales", "Peajes", "Restricciones de circulacion", "Combustible o recarga", "Sillas infantiles", "Alternativas de transporte"),
        "Alojamiento" to listOf("Reservar alojamiento", "Confirmar reserva", "Revisar ubicacion", "Revisar horarios de entrada", "Revisar horarios de salida", "Revisar instrucciones de acceso", "Revisar servicios incluidos", "Revisar condiciones de cancelacion", "Revisar depositos y fianzas", "Revisar tasas turisticas", "Confirmar necesidades infantiles", "Confirmar necesidades especiales", "Guardar contacto del alojamiento"),
        "Actividades y visitas" to listOf("Investigar lugares de interes", "Reservar entradas", "Reservar excursiones", "Reservar visitas guiadas", "Reservar espectaculos", "Reservar restaurantes", "Revisar horarios de apertura", "Revisar dias de cierre", "Revisar restricciones de acceso", "Revisar condiciones meteorologicas previstas", "Preparar alternativas para lluvia", "Planificar tiempos de descanso"),
        "Dinero y pagos" to listOf("Establecer presupuesto", "Revisar moneda del destino", "Preparar efectivo", "Revisar tarjetas bancarias", "Revisar comisiones", "Revisar limites de pago", "Comprobar pagos pendientes", "Preparar fondo para imprevistos", "Revisar gastos contratados"),
        "Tecnologia y comunicaciones" to listOf("Revisar roaming", "Contratar SIM o eSIM", "Descargar mapas sin conexion", "Descargar documentacion", "Preparar cargadores", "Preparar adaptadores de enchufe", "Preparar bateria externa", "Descargar aplicaciones necesarias", "Revisar almacenamiento disponible", "Guardar contactos importantes"),
        "Equipaje y compras" to listOf("Preparar equipaje", "Revisar prevision meteorologica", "Revisar ropa necesaria", "Revisar calzado", "Preparar productos de higiene", "Preparar articulos infantiles", "Preparar accesorios especiales", "Comprar articulos pendientes", "Revisar peso del equipaje", "Revisar dimensiones permitidas"),
        "Preparacion del hogar" to listOf("Organizar cuidado de animales", "Organizar cuidado de plantas", "Revisar alimentos perecederos", "Gestionar residuos", "Revisar ventanas y puertas", "Revisar aparatos electricos", "Revisar calefaccion o climatizacion", "Organizar recogida de correspondencia", "Informar a personas de confianza"),
        "Organizacion personal" to listOf("Solicitar vacaciones o permisos", "Revisar compromisos previos", "Organizar horarios familiares", "Organizar desplazamiento de salida", "Compartir informacion con participantes", "Distribuir responsabilidades", "Preparar contactos de emergencia", "Revisar necesidades particulares"),
        "Comprobaciones finales" to listOf("Confirmar documentacion", "Confirmar billetes", "Confirmar reservas", "Confirmar equipaje", "Confirmar medicacion", "Confirmar dinero y tarjetas", "Confirmar dispositivos cargados", "Confirmar hora de salida", "Revisar preparativos pendientes"),
    ).flatMap { (category, names) -> names.map { name -> TripCatalogEntry(id(category, name), category, name) } }

    fun id(category: String, name: String): String = "catalog:${key(category)}:${key(name)}"
    private fun key(value: String) = value.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
