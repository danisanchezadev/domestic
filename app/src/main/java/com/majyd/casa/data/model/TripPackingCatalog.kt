package com.majyd.casa.data.model

enum class TripPackingTemplate(val label: String) {
    GENERAL("General"),
    COLD("Clima frío"),
    WARM("Clima cálido"),
}

object TripLuggageCategories {
    val values = listOf(
        "Ropa",
        "Calzado",
        "Higiene",
        "Salud",
        "Documentación",
        "Tecnología",
        "Accesorios",
        "Equipamiento especial",
        "Otros",
    )

    fun canonical(value: String): String = when (value) {
        "Higiene personal" -> "Higiene"
        "Salud y medicación" -> "Salud"
        else -> value.takeIf { it in values } ?: "Otros"
    }
}

data class TripPackingPreset(
    val sourceKey: String,
    val name: String,
    val category: String,
    val templates: Set<TripPackingTemplate>,
)

object TripPackingCatalog {
    val entries: List<TripPackingPreset> = buildList {
        fun add(sourceKey: String, name: String, category: String, vararg templates: TripPackingTemplate) {
            add(TripPackingPreset(sourceKey, name, category, templates.toSet()))
        }

        add("general:ropa interior", "Ropa interior", "Ropa", TripPackingTemplate.GENERAL)
        add("general:calcetines", "Calcetines", "Ropa", TripPackingTemplate.GENERAL)
        add("general:camisetas", "Camisetas", "Ropa", TripPackingTemplate.GENERAL)
        add("general:pantalones", "Pantalones", "Ropa", TripPackingTemplate.GENERAL)
        add("general:pijama", "Pijama", "Ropa", TripPackingTemplate.GENERAL)
        add("general:ropa comoda", "Ropa cómoda", "Ropa", TripPackingTemplate.GENERAL)
        add("general:prendas de cambio", "Prendas de cambio", "Ropa", TripPackingTemplate.GENERAL)
        add("general:calzado habitual", "Calzado habitual", "Calzado", TripPackingTemplate.GENERAL)
        add("general:calzado comodo", "Calzado cómodo", "Calzado", TripPackingTemplate.GENERAL)
        add("general:calzado adicional", "Calzado adicional", "Calzado", TripPackingTemplate.GENERAL)
        add("general:cepillo de dientes", "Cepillo de dientes", "Higiene", TripPackingTemplate.GENERAL)
        add("general:pasta de dientes", "Pasta de dientes", "Higiene", TripPackingTemplate.GENERAL)
        add("general:desodorante", "Desodorante", "Higiene", TripPackingTemplate.GENERAL)
        add("general:gel", "Gel", "Higiene", TripPackingTemplate.GENERAL)
        add("general:champu", "Champú", "Higiene", TripPackingTemplate.GENERAL)
        add("general:peine o cepillo", "Peine o cepillo", "Higiene", TripPackingTemplate.GENERAL)
        add("general:productos de higiene personal", "Productos de higiene personal", "Higiene", TripPackingTemplate.GENERAL)
        add("general:panuelos", "Pañuelos", "Higiene", TripPackingTemplate.GENERAL)
        add("general:toalla", "Toalla", "Higiene", TripPackingTemplate.GENERAL)
        add("general:medicacion habitual", "Medicación habitual", "Salud", TripPackingTemplate.GENERAL)
        add("general:botiquin", "Botiquín", "Salud", TripPackingTemplate.GENERAL)
        add("general:gafas graduadas", "Gafas graduadas", "Salud", TripPackingTemplate.GENERAL)
        add("general:lentillas y accesorios", "Lentillas y accesorios", "Salud", TripPackingTemplate.GENERAL)
        add("general:productos sanitarios personales", "Productos sanitarios personales", "Salud", TripPackingTemplate.GENERAL)
        add("general:documentacion", "Documentación", "Documentación", TripPackingTemplate.GENERAL)
        add("general:dni", "DNI", "Documentación", TripPackingTemplate.GENERAL)
        add("general:pasaporte", "Pasaporte", "Documentación", TripPackingTemplate.GENERAL)
        add("general:permiso de conducir", "Permiso de conducir", "Documentación", TripPackingTemplate.GENERAL)
        add("general:billetes", "Billetes", "Documentación", TripPackingTemplate.GENERAL)
        add("general:reservas", "Reservas", "Documentación", TripPackingTemplate.GENERAL)
        add("general:documentacion sanitaria", "Documentación sanitaria", "Documentación", TripPackingTemplate.GENERAL)
        add("general:documentacion del seguro", "Documentación del seguro", "Documentación", TripPackingTemplate.GENERAL)
        add("general:cargadores", "Cargadores", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:telefono", "Teléfono", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:cables", "Cables", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:bateria externa", "Batería externa", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:adaptador de enchufe", "Adaptador de enchufe", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:auriculares", "Auriculares", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:camara", "Cámara", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:tarjetas de memoria", "Tarjetas de memoria", "Tecnología", TripPackingTemplate.GENERAL)
        add("general:mochila", "Mochila", "Accesorios", TripPackingTemplate.GENERAL)
        add("general:gafas de sol", "Gafas de sol", "Accesorios", TripPackingTemplate.GENERAL, TripPackingTemplate.WARM)
        add("general:paraguas", "Paraguas", "Accesorios", TripPackingTemplate.GENERAL)
        add("general:botella reutilizable", "Botella reutilizable", "Accesorios", TripPackingTemplate.GENERAL)
        add("general:bolsas para ropa sucia", "Bolsas para ropa sucia", "Accesorios", TripPackingTemplate.GENERAL)
        add("general:llaves", "Llaves", "Accesorios", TripPackingTemplate.GENERAL)
        add("general:cartera", "Cartera", "Accesorios", TripPackingTemplate.GENERAL)

        add("frio:abrigo", "Abrigo", "Ropa", TripPackingTemplate.COLD)
        add("frio:chaqueta impermeable", "Chaqueta impermeable", "Ropa", TripPackingTemplate.COLD)
        add("frio:ropa termica", "Ropa térmica", "Ropa", TripPackingTemplate.COLD)
        add("frio:jerseis", "Jerséis", "Ropa", TripPackingTemplate.COLD)
        add("frio:guantes", "Guantes", "Accesorios", TripPackingTemplate.COLD)
        add("frio:bufanda", "Bufanda", "Accesorios", TripPackingTemplate.COLD)
        add("frio:gorro", "Gorro", "Accesorios", TripPackingTemplate.COLD)
        add("frio:calcetines termicos", "Calcetines térmicos", "Ropa", TripPackingTemplate.COLD)
        add("frio:calzado impermeable", "Calzado para frío", "Calzado", TripPackingTemplate.COLD)
        add("frio:proteccion labial", "Protección labial", "Higiene", TripPackingTemplate.COLD)
        add("frio:equipamiento de invierno", "Equipamiento de invierno", "Equipamiento especial", TripPackingTemplate.COLD)

        add("calor:ropa ligera", "Ropa ligera", "Ropa", TripPackingTemplate.WARM)
        add("calor:pantalones cortos", "Pantalones cortos", "Ropa", TripPackingTemplate.WARM)
        add("calor:bañador", "Bañador", "Ropa", TripPackingTemplate.WARM)
        add("calor:sandalias", "Sandalias", "Calzado", TripPackingTemplate.WARM)
        add("calor:gorra o sombrero", "Gorra o sombrero", "Accesorios", TripPackingTemplate.WARM)
        add("calor:protector solar", "Protector solar", "Higiene", TripPackingTemplate.WARM)
        add("calor:repelente de insectos", "Repelente de insectos", "Higiene", TripPackingTemplate.WARM)
        add("calor:toalla de playa", "Toalla de playa", "Accesorios", TripPackingTemplate.WARM)
        add("calor:bolsa impermeable", "Bolsa impermeable", "Accesorios", TripPackingTemplate.WARM)
        add("calor:equipamiento de playa o piscina", "Equipamiento de playa o piscina", "Equipamiento especial", TripPackingTemplate.WARM)
    }

    private val sourceKeyAliases = mapOf("calor:gafas de sol" to "general:gafas de sol")
    val entryBySourceKey: Map<String, TripPackingPreset> = buildMap {
        TripPackingCatalog.entries.forEach { put(it.sourceKey, it) }
        sourceKeyAliases.forEach { (legacy, canonical) -> TripPackingCatalog.entries.firstOrNull { it.sourceKey == canonical }?.let { put(legacy, it) } }
    }

    fun canonicalSourceKey(sourceKey: String): String = sourceKeyAliases[sourceKey] ?: sourceKey

    fun compatibleSourceKeys(sourceKey: String): Set<String> {
        val canonical = canonicalSourceKey(sourceKey)
        return sourceKeyAliases.filterValues { it == canonical }.keys + canonical
    }

    fun matchesExistingItem(preset: TripPackingPreset, itemName: String, itemSourceKey: String?): Boolean =
        (itemSourceKey != null && itemSourceKey in compatibleSourceKeys(preset.sourceKey)) ||
            itemName.trim().equals(preset.name.trim(), ignoreCase = true)
}
