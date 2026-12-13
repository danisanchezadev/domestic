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

data class TripPreparationItem(val id: String, val tripId: String, val name: String, val category: String, val completed: Boolean)
data class TripLuggageItem(val id: String, val tripId: String, val name: String, val quantity: Int, val prepared: Boolean)
data class TripActivityItem(val id: String, val tripId: String, val dayIndex: Int, val startMinutes: Int?, val title: String, val type: String, val location: String)

object TripPreparationRules {
    fun canAdd(existing: List<TripPreparationItem>, name: String): Boolean =
        name.isNotBlank() && existing.none { it.name.equals(name.trim(), ignoreCase = true) }
}

enum class TripStatus { PLANNING, UPCOMING, IN_PROGRESS, COMPLETED }
