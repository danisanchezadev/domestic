package com.majyd.casa.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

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

@Serializable
data class TripDashboardSettings(
    val planningLimit: Int = 3,
    val planningInfo: Set<String> = setOf("dates", "participants", "countdown", "review", "completed"),
    val inProgressInfo: Set<String> = setOf("dates", "participants", "day", "timeline", "nextActivity"),
    val completedLimit: Int = 3,
    val completedInfo: Set<String> = setOf("dates", "duration"),
)

object TripDashboardRules {
    fun status(trip: TripItem, todayEpochDay: Long): TripStatus = when {
        trip.endDate != null && trip.endDate < todayEpochDay -> TripStatus.COMPLETED
        trip.startDate != null && trip.endDate != null &&
            todayEpochDay >= trip.startDate && todayEpochDay <= trip.endDate -> TripStatus.IN_PROGRESS
        trip.startDate != null && trip.endDate != null && trip.startDate > todayEpochDay -> TripStatus.UPCOMING
        else -> TripStatus.PLANNING
    }

    fun planningOrder(trips: List<TripItem>): List<TripItem> = trips.sortedWith(
        compareBy<TripItem> { it.startDate == null || it.endDate == null }
            .thenBy { if (it.startDate != null && it.endDate != null) it.startDate else Long.MAX_VALUE }
            .thenBy { it.id },
    )

    fun completedOrder(trips: List<TripItem>): List<TripItem> = trips.sortedWith(
        compareByDescending<TripItem> { it.endDate ?: Long.MIN_VALUE }.thenBy { it.id },
    )

    fun inclusiveDuration(start: Long?, end: Long?): Long? =
        if (start == null || end == null || end < start) null else end - start + 1

    fun currentDay(start: Long?, todayEpochDay: Long): Long? =
        start?.let { (todayEpochDay - it + 1).takeIf { day -> day > 0 } }

    fun countdown(start: Long?, todayEpochDay: Long): Long? =
        start?.let { (it - todayEpochDay).takeIf { days -> days > 0 } }

    fun today(): Long = LocalDate.now().toEpochDay()
}
