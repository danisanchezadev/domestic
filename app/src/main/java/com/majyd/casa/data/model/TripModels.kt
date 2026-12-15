package com.majyd.casa.data.model

data class TripItem(
    val id: String,
    val name: String,
    val destination: String,
    val startDate: Long?,
    val endDate: Long?,
    val participantIds: Set<String>,
    val notes: String,
)

data class TripPreparationItem(val id: String, val tripId: String, val name: String, val category: String, val completed: Boolean, val catalogId: String? = null)
data class TripLuggageItem(val id: String, val tripId: String, val name: String, val quantity: Int, val prepared: Boolean, val sourceKey: String? = null)
data class TripActivityItem(val id: String, val tripId: String, val dayIndex: Int, val startMinutes: Int?, val title: String, val type: String, val location: String, val dateEpochDay: Long? = null, val endMinutes: Int? = null, val durationMinutes: Int? = null, val notes: String = "")

object TripActivityTypes {
    val values = listOf("FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "WALK", "TRANSPORT", "ACCOMMODATION", "CHECK_IN", "CHECK_OUT", "RESTAURANT", "CULTURAL_VISIT", "TOURIST_VISIT", "EXCURSION", "SHOW", "SHOPPING", "REST", "FREE_TIME", "OTHER")
}

object TripPreparationRules {
    fun canAdd(existing: List<TripPreparationItem>, name: String): Boolean =
        name.isNotBlank()

    fun canAddCatalog(existing: List<TripPreparationItem>, catalogId: String): Boolean =
        existing.none { it.catalogId == catalogId }

    fun catalogId(category: String, name: String): String =
        "catalog:${category.trim().lowercase()}:${name.trim().lowercase()}"
}

enum class TripStatus { PLANNING, UPCOMING, IN_PROGRESS, COMPLETED }
