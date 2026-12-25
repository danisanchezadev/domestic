package com.majyd.casa.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TripItem(
    val id: String,
    val name: String,
    val destination: String,
    val startDate: Long?,
    val endDate: Long?,
    val participantIds: Set<String>,
    val notes: String,
    val coverAttachmentId: String? = null,
    val coverCropScale: Float = 1f,
    val coverCropOffsetX: Float = 0f,
    val coverCropOffsetY: Float = 0f,
    val version: Long = 0L,
)

object TripCoverCropRules {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f
    // Stored offsets are viewport-width/height units; this safely bounds every normalized source (max side 2048) at max zoom.
    const val MAX_ABS_OFFSET = 16_384f
}

data class TripPreparationItem(
    val id: String,
    val tripId: String,
    val name: String,
    val category: String,
    val completed: Boolean,
    val catalogId: String? = null,
    val dueDate: Long? = null,
    val assignedPersonId: String? = null,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val version: Long = 0L,
    val catalogDecisionVersion: Long? = null,
)

enum class TripPreparationSaveResult { SAVED, INVALID, STALE }
enum class TripLuggageSaveResult { SAVED, INVALID, STALE, ALREADY_EXISTS }
data class TripLuggageItem(
    val id: String,
    val tripId: String,
    val name: String,
    val quantity: Int,
    val prepared: Boolean,
    val sourceKey: String? = null,
    val category: String = "Otros",
    val version: Long = 0L,
)
data class TripActivityItem(
    val id: String,
    val tripId: String,
    val dayIndex: Int,
    val startMinutes: Int?,
    val title: String,
    val type: String,
    val location: String,
    val dateEpochDay: Long? = null,
    val endMinutes: Int? = null,
    val durationMinutes: Int? = null,
    val notes: String = "",
    val version: Long = 0L,
    val completed: Boolean = false,
    val endsNextDay: Boolean = false,
    val durationIsManual: Boolean = false,
    val photoAttachmentId: String? = null,
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
)
enum class TripActivitySaveResult { SAVED, INVALID, STALE }

enum class TripServiceType(val label: String, val group: String) {
    FLIGHT("Vuelo", "Transporte"), TRAIN("Tren", "Transporte"), BUS("Autobús", "Transporte"), BOAT("Barco", "Transporte"), TRANSFER("Traslado", "Transporte"), RENTAL_CAR("Vehículo de alquiler", "Transporte"), PARKING("Aparcamiento", "Transporte"),
    HOTEL("Hotel", "Alojamiento"), APARTMENT("Apartamento", "Alojamiento"), OTHER_STAY("Otro alojamiento", "Alojamiento"),
    RESTAURANT("Restaurante", "Restauración"), TICKET("Entrada", "Actividades y entradas"), EXCURSION("Excursión", "Actividades y entradas"), GUIDED_TOUR("Visita guiada", "Actividades y entradas"), SHOW("Espectáculo", "Actividades y entradas"), BOOKED_ACTIVITY("Otra actividad contratada", "Actividades y entradas"),
    INSURANCE("Seguro", "Otra información"), PASS("Pase o abono", "Otra información"), GENERAL_INFO("Información general", "Otra información"), OTHER("Otro servicio", "Otra información");

    companion object { fun fromId(id: String): TripServiceType = entries.firstOrNull { it.name == id } ?: OTHER }
}

@Serializable data class TripServiceLink(val id: String, val title: String, val url: String)
data class TripServiceItem(
    val id: String,
    val tripId: String,
    val type: TripServiceType,
    val title: String,
    val provider: String = "",
    val confirmationCode: String = "",
    val startDate: Long? = null,
    val endDate: Long? = null,
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
    val location: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val notes: String = "",
    val participantIds: Set<String> = emptySet(),
    val currencyCode: String = "EUR",
    val totalAmountMinor: Long? = null,
    val paidAmountMinor: Long? = null,
    val paymentDueDate: Long? = null,
    val cancellationInfo: String = "",
    val links: List<TripServiceLink> = emptyList(),
    val relatedActivityIds: Set<String> = emptySet(),
    val relatedPreparationIds: Set<String> = emptySet(),
    val documentCount: Int = 0,
    val version: Long = 0,
    val details: Map<String, String> = emptyMap(),
    val cancelled: Boolean = false,
    val legacyPaidReconciledMinor: Long = 0L,
)

data class TripAdditionalExpenseItem(
    val id: String,
    val tripId: String,
    val concept: String,
    val amountMinor: Long,
    val currencyCode: String,
    val dateEpochDay: Long,
    val notes: String = "",
    val version: Long = 0L,
)

enum class TripAdditionalExpenseSaveResult { SAVED, INVALID, STALE }

data class TripServiceDocumentItem(
    val id: String,
    val serviceId: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val localPath: String,
    val availableLocal: Boolean,
    val availability: TripAttachmentAvailability = if (availableLocal) TripAttachmentAvailability.LOCAL else TripAttachmentAvailability.PENDING,
)

enum class TripAttachmentAvailability { LOCAL, PENDING, DAMAGED }
enum class TripServiceSaveResult { SAVED, INVALID, STALE }

object TripServiceRules {
    fun hasValidStructure(
        title: String,
        currencyCode: String,
        startDate: Long?,
        endDate: Long?,
        startMinutes: Int?,
        endMinutes: Int?,
        totalAmountMinor: Long?,
        paidAmountMinor: Long?,
        paymentDueDate: Long?,
        links: List<TripServiceLink>,
    ): Boolean {
        val normalizedCurrency = currencyCode.trim().uppercase()
        val currencyValid = normalizedCurrency.length == 3 &&
            java.util.Currency.getAvailableCurrencies().any { it.currencyCode == normalizedCurrency }
        val linksValid = links.all { link ->
            link.title.isNotBlank() && runCatching {
                val uri = java.net.URI(link.url.trim())
                uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()
            }.getOrDefault(false)
        }
        return title.isNotBlank() && currencyValid &&
            (startDate == null || TripDateRules.isValidEpochDay(startDate)) &&
            (endDate == null || TripDateRules.isValidEpochDay(endDate)) &&
            (paymentDueDate == null || TripDateRules.isValidEpochDay(paymentDueDate)) &&
            (startDate == null || endDate == null || endDate >= startDate) &&
            (startMinutes == null || startMinutes in 0..1439) &&
            (endMinutes == null || endMinutes in 0..1439) &&
            (totalAmountMinor == null || totalAmountMinor >= 0) &&
            (paidAmountMinor == null || paidAmountMinor >= 0) &&
            linksValid
    }
}

data class TripCurrencyCostSummary(
    val currencyCode: String,
    val contractedKnownMinor: Long,
    val unknownContractedServices: Int,
    val servicesPaidKnownMinor: Long,
    val unknownPaidServices: Int,
    val pendingKnownMinor: Long,
    val unknownPendingServices: Int,
    val additionalExpensesMinor: Long,
    val costTotalKnownMinor: Long,
    val unlinkedHistoricalExpenses: Int = 0,
    val unreconciledHistoricalServicePayments: Int = 0,
) {
    val costTotalIncomplete: Boolean get() = unknownContractedServices > 0 || unlinkedHistoricalExpenses > 0 || unreconciledHistoricalServicePayments > 0
    val totalPaidKnownMinor: Long get() = servicesPaidKnownMinor + additionalExpensesMinor
    val totalPaidIncomplete: Boolean get() = unknownPaidServices > 0 || unreconciledHistoricalServicePayments > 0
}

object TripCostCalculations {
    fun summarize(
        services: Iterable<TripServiceItem>,
        additionalExpenses: Iterable<TripAdditionalExpenseItem>,
        travelMovements: Iterable<EconomyMovement> = emptyList(),
    ): Map<String, TripCurrencyCostSummary> {
        val allServices = services.filter { it.type != TripServiceType.GENERAL_INFO }.toList()
        val movements = travelMovements.filter { !it.deleted && it.origin == EconomyMovementOrigin.EXTRAORDINARY }
        val legacyExpenses = additionalExpenses.filter { expense -> movements.none { it.legacyTripExpenseId == expense.id } }
        val currencies = allServices.map { it.currencyCode } + movements.map { it.tripOriginalCurrencyCode ?: "EUR" } + legacyExpenses.map { it.currencyCode }
        return currencies.toSet().associateWith { currency ->
            val currencyServices = allServices.filter { !it.cancelled && it.currencyCode == currency }
            val activeContracts = currencyServices.sumOf { it.totalAmountMinor ?: 0L }
            val linkedForCurrency = movements.filter { (it.tripOriginalCurrencyCode ?: "EUR") == currency }
            val servicePayments = linkedForCurrency.filter { movement ->
                movement.tripServiceId?.let { serviceId -> allServices.firstOrNull { it.id == serviceId }?.currencyCode == currency } == true
            }
            val signedOriginalAmount: (EconomyMovement) -> Long = { movement ->
                val value = movement.tripOriginalAmountMinor ?: movement.amountCents
                if (movement.refundOfMovementId == null) value else -value
            }
            val paidByService = servicePayments.groupBy { it.tripServiceId }.mapValues { (_, rows) -> rows.sumOf(signedOriginalAmount) }
            val paid = servicePayments.sumOf(signedOriginalAmount)
            val uncontractedMovementExpenses = linkedForCurrency.filter { movement ->
                movement.tripServiceId == null || allServices.firstOrNull { it.id == movement.tripServiceId }?.let { service ->
                    service.cancelled || service.currencyCode != currency
                } != false
            }.sumOf(signedOriginalAmount)
            val knownPending = currencyServices.sumOf { service ->
                service.totalAmountMinor?.let {
                    val knownPaid = maxOf(paidByService[service.id] ?: 0L, service.paidAmountMinor ?: 0L)
                    (it - knownPaid).coerceAtLeast(0L)
                } ?: 0L
            }
            val contractedCost = currencyServices.sumOf { service ->
                val contract = service.totalAmountMinor ?: 0L
                maxOf(contract, paidByService[service.id] ?: 0L)
            }
            val movementAdditional = uncontractedMovementExpenses
            val unlinkedHistorical = legacyExpenses.count { it.currencyCode == currency }
            val unreconciledHistoricalServices = currencyServices.count { (it.paidAmountMinor ?: 0L) > it.legacyPaidReconciledMinor }
            val unknownContracted = currencyServices.count { it.totalAmountMinor == null }
            TripCurrencyCostSummary(
                currencyCode = currency,
                contractedKnownMinor = activeContracts,
                unknownContractedServices = unknownContracted,
                servicesPaidKnownMinor = paid,
                unknownPaidServices = currencyServices.count { it.paidAmountMinor == null },
                pendingKnownMinor = knownPending,
                unknownPendingServices = currencyServices.count { it.totalAmountMinor == null || it.paidAmountMinor == null },
                additionalExpensesMinor = movementAdditional,
                costTotalKnownMinor = contractedCost + movementAdditional,
                unlinkedHistoricalExpenses = unlinkedHistorical,
                unreconciledHistoricalServicePayments = unreconciledHistoricalServices,
            )
        }
    }
}

object TripActivityTypes {
    val values = listOf("FLIGHT", "TRAIN", "BUS", "BOAT", "CAR", "TAXI_TRANSFER", "OTHER_TRANSPORT", "WALK", "TRANSPORT", "ACCOMMODATION", "LODGING", "CHECK_IN", "CHECK_OUT", "RESTAURANT", "CULTURAL_VISIT", "TOURIST_VISIT", "GUIDED_TOUR", "EXCURSION", "SHOW", "SHOPPING", "REST", "FREE_TIME", "OTHER")
}

object TripPreparationRules {
    fun canAdd(existing: List<TripPreparationItem>, name: String): Boolean =
        name.isNotBlank()

    fun canAddCatalog(existing: List<TripPreparationItem>, catalogId: String): Boolean =
        existing.none { it.catalogId == catalogId }

    fun catalogId(category: String, name: String): String =
        "catalog:${category.trim().lowercase()}:${name.trim().lowercase()}"

    fun isOverdue(item: TripPreparationItem, todayEpochDay: Long): Boolean =
        !item.completed && item.dueDate?.let { it < todayEpochDay } == true

    fun nextDue(items: List<TripPreparationItem>, todayEpochDay: Long): TripPreparationItem? = items
        .asSequence()
        .filter { !it.completed && it.dueDate != null }
        .sortedWith(compareBy<TripPreparationItem> { !isOverdue(it, todayEpochDay) }
            .thenBy { it.dueDate }
            .thenBy { it.id })
        .firstOrNull()

    fun sort(items: List<TripPreparationItem>, order: TripPreparationSort, todayEpochDay: Long): List<TripPreparationItem> = when (order) {
        TripPreparationSort.DUE_DATE -> items.sortedWith(
            compareBy<TripPreparationItem> { if (it.completed) 2 else if (isOverdue(it, todayEpochDay)) 0 else 1 }
                .thenBy { if (it.completed || it.dueDate == null) Long.MAX_VALUE else it.dueDate }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id },
        )
        TripPreparationSort.NAME -> items.sortedWith(compareBy<TripPreparationItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id })
        TripPreparationSort.CREATED -> items.sortedWith(compareBy<TripPreparationItem> { it.createdAt }.thenBy { it.id })
    }

    fun categoryFilter(items: List<TripPreparationItem>, categoryId: String?): List<TripPreparationItem> =
        if (categoryId == null) items else items.filter { TripCatalog.categoryId(it.category) == categoryId }
}

enum class TripStatus { PLANNING, UPCOMING, IN_PROGRESS, COMPLETED }
enum class TripDashboardSection { HEADER, IN_PROGRESS, NEW_TRIP, PLANNING, COMPLETED }

@Serializable
data class TripDashboardSettings(
    val planningLimit: Int = 3,
    val planningInfo: Set<String> = setOf("dates", "participants", "countdown", "review", "completed"),
    val inProgressInfo: Set<String> = setOf("dates", "participants", "day", "timeline", "nextActivity"),
    val completedLimit: Int = 3,
    val completedInfo: Set<String> = setOf("dates", "duration"),
    val showPlanningCover: Boolean = true,
    val showInProgressCover: Boolean = true,
    val showCompletedCover: Boolean = true,
) {
    fun normalized(): TripDashboardSettings = copy(
        planningLimit = planningLimit.takeIf { it in PLANNING_LIMITS } ?: DEFAULT_PLANNING_LIMIT,
        completedLimit = completedLimit.takeIf { it in COMPLETED_LIMITS } ?: DEFAULT_COMPLETED_LIMIT,
    )

    fun withInfoOption(section: String, key: String, enabled: Boolean): TripDashboardSettings {
        val update: (Set<String>) -> Set<String> = { values -> if (enabled) values + key else values - key }
        return when (section) {
            "planning" -> copy(planningInfo = update(planningInfo))
            "active" -> copy(inProgressInfo = update(inProgressInfo))
            "completed" -> copy(completedInfo = update(completedInfo))
            else -> this
        }
    }

    companion object {
        const val DEFAULT_PLANNING_LIMIT = 3
        const val DEFAULT_COMPLETED_LIMIT = 3
        val PLANNING_LIMITS = setOf(1, 2, 3, 4, 5, 10, -1)
        val COMPLETED_LIMITS = setOf(0, 1, 2, 3, 4, 5, 10, -1)
    }
}

@Serializable
data class TripInProgressPresentationSettings(
    val showCurrentDay: Boolean = true,
    val showTemporalProgress: Boolean = false,
    val showDaysRemaining: Boolean = false,
    val showCurrentActivityCard: Boolean = false,
    val showNextActivityCard: Boolean = false,
    val highlightCurrentOrNext: Boolean = true,
    val showCompletionCheckboxes: Boolean = true,
    val showActivityCompletionCount: Boolean = false,
    val showTimelineLocations: Boolean = true,
    val showFullItineraryAccess: Boolean = true,
    val showQuickAccessPanel: Boolean = true,
    val quickAccess: Set<String> = DEFAULT_QUICK_ACCESS,
) {
    fun normalized() = copy(quickAccess = quickAccess intersect DEFAULT_QUICK_ACCESS)

    fun withQuickAccess(key: String, enabled: Boolean): TripInProgressPresentationSettings {
        if (key !in DEFAULT_QUICK_ACCESS) return this
        return copy(quickAccess = if (enabled) quickAccess + key else quickAccess - key)
    }

    fun toggled(option: String): TripInProgressPresentationSettings {
        if (option.startsWith("quick:")) {
            val key = option.substringAfter("quick:")
            return withQuickAccess(key, key !in quickAccess)
        }
        return when (option) {
        "showCurrentDay" -> copy(showCurrentDay = !showCurrentDay)
        "showTemporalProgress" -> copy(showTemporalProgress = !showTemporalProgress)
        "showDaysRemaining" -> copy(showDaysRemaining = !showDaysRemaining)
        "showCurrentActivityCard" -> copy(showCurrentActivityCard = !showCurrentActivityCard)
        "showNextActivityCard" -> copy(showNextActivityCard = !showNextActivityCard)
        "highlightCurrentOrNext" -> copy(highlightCurrentOrNext = !highlightCurrentOrNext)
        "showCompletionCheckboxes" -> copy(showCompletionCheckboxes = !showCompletionCheckboxes)
        "showActivityCompletionCount" -> copy(showActivityCompletionCount = !showActivityCompletionCount)
        "showTimelineLocations" -> copy(showTimelineLocations = !showTimelineLocations)
        "showFullItineraryAccess" -> copy(showFullItineraryAccess = !showFullItineraryAccess)
        "showQuickAccessPanel" -> copy(showQuickAccessPanel = !showQuickAccessPanel)
            else -> this
        }
    }

    companion object {
        val DEFAULT_QUICK_ACCESS = setOf("reservations", "accommodation", "costs", "preparation", "luggage")
    }
}

data class TripPreparationProgress(
    val completedTasks: Int,
    val totalTasks: Int,
    val pendingTasks: Int = 0,
    val overdueTasks: Int = 0,
)

enum class TripPreparationStatusFilter { PENDING, COMPLETED, ALL }
enum class TripPreparationSort { DUE_DATE, NAME, CREATED }
enum class TripPreparationGrouping { NONE, CATEGORY, ASSIGNEE }

enum class TripActivityPhase { CURRENT, NEXT }

data class TripActivityHighlight(
    val activity: TripActivityItem,
    val dateEpochDay: Long,
    val phase: TripActivityPhase,
)

data class TripActivityDashboardState(
    val highlight: TripActivityHighlight?,
    val hasValidActivities: Boolean,
)

data class TripActivityDashboardSelection(
    val current: TripActivityHighlight?,
    val next: TripActivityHighlight?,
    val hasValidActivities: Boolean,
)

object TripDashboardRules {
    fun visibleSections(hasActiveTrips: Boolean): List<TripDashboardSection> = buildList {
        add(TripDashboardSection.HEADER)
        if (hasActiveTrips) add(TripDashboardSection.IN_PROGRESS)
        add(TripDashboardSection.NEW_TRIP)
        add(TripDashboardSection.PLANNING)
        add(TripDashboardSection.COMPLETED)
    }

    fun <T> applyLimit(items: List<T>, limit: Int, showAll: Boolean, allowedLimits: Set<Int>, defaultLimit: Int): List<T> {
        val effectiveLimit = limit.takeIf { it in allowedLimits } ?: defaultLimit
        return if (showAll || effectiveLimit == -1) items else items.take(effectiveLimit)
    }

    fun canShowAll(totalCount: Int, visibleCount: Int, showAll: Boolean, limit: Int): Boolean =
        !showAll && limit >= 0 && totalCount > visibleCount

    fun canShowLess(totalCount: Int, showAll: Boolean, limit: Int): Boolean =
        showAll && limit >= 0 && totalCount > limit

    fun preparationProgress(
        preparations: List<TripPreparationItem>,
        decisions: List<TripCatalogDecisionItem>,
        validCatalogIds: Set<String>,
        todayEpochDay: Long = today(),
    ): TripPreparationProgress {
        val validDecisions = decisions
            .asSequence()
            .filter { it.catalogId in validCatalogIds }
            .filter { it.state == TripCatalogStates.REQUIRED || it.state == TripCatalogStates.NOT_REQUIRED }
            .distinctBy { it.catalogId }
            .associateBy { it.catalogId }
        val uniqueTasks = preparations.distinctBy { it.catalogId?.let { id -> "catalog:$id" } ?: "custom:${it.id}" }
            .filter { item ->
                val catalogId = item.catalogId
                catalogId == null || catalogId !in validCatalogIds || validDecisions[catalogId]?.state == TripCatalogStates.REQUIRED
            }
        return TripPreparationProgress(
            completedTasks = uniqueTasks.count { it.completed },
            totalTasks = uniqueTasks.size,
            pendingTasks = uniqueTasks.count { !it.completed },
            overdueTasks = uniqueTasks.count { TripPreparationRules.isOverdue(it, todayEpochDay) },
        )
    }

    fun visiblePlanningLimit(value: Int): Int = value.takeIf { it in TripDashboardSettings.PLANNING_LIMITS }
        ?: TripDashboardSettings.DEFAULT_PLANNING_LIMIT

    fun visibleCompletedLimit(value: Int): Int = value.takeIf { it in TripDashboardSettings.COMPLETED_LIMITS }
        ?: TripDashboardSettings.DEFAULT_COMPLETED_LIMIT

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

    fun dateLabel(trip: TripItem): String {
        val locale = Locale("es", "ES")
        val full = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", locale)
        val dayMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", locale)
        val start = trip.startDate?.let(LocalDate::ofEpochDay)
        val end = trip.endDate?.let(LocalDate::ofEpochDay)
        return when {
            start == null && end == null -> "Fechas pendientes"
            start == null -> "Vuelta: ${end!!.format(full)}"
            end == null -> "Ida: ${start.format(full)}"
            start == end -> start.format(full)
            start.year == end.year && start.month == end.month ->
                "${start.dayOfMonth} – ${end.dayOfMonth} de ${end.month.getDisplayName(java.time.format.TextStyle.FULL, locale)} de ${end.year}"
            start.year == end.year -> "${start.format(dayMonth)} – ${end.format(full)}"
            else -> "${start.format(full)} – ${end.format(full)}"
        }
    }
}

object TripActivityDashboardRules {
    fun evaluate(
        trip: TripItem,
        activities: List<TripActivityItem>,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): TripActivityDashboardState {
        val selection = select(trip, activities, todayEpochDay, minuteOfDay)
        return TripActivityDashboardState(
            selection.current ?: selection.next,
            selection.hasValidActivities,
        )
    }

    fun select(
        trip: TripItem,
        activities: List<TripActivityItem>,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): TripActivityDashboardSelection {
        val (entries, now) = entriesFor(trip, activities, todayEpochDay, minuteOfDay)
            ?: return TripActivityDashboardSelection(null, null, false)
        val current = currentEntry(entries, now)?.let { TripActivityHighlight(it.activity, it.dateEpochDay, TripActivityPhase.CURRENT) }
        val next = nextEntry(entries, now)?.let { TripActivityHighlight(it.activity, it.dateEpochDay, TripActivityPhase.NEXT) }
        return TripActivityDashboardSelection(current, next, entries.isNotEmpty())
    }

    fun currentActivity(
        trip: TripItem,
        activities: List<TripActivityItem>,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): TripActivityHighlight? = select(trip, activities, todayEpochDay, minuteOfDay).current

    fun nextActivity(
        trip: TripItem,
        activities: List<TripActivityItem>,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): TripActivityHighlight? = select(trip, activities, todayEpochDay, minuteOfDay).next

    private fun currentEntry(entries: List<DashboardActivityEntry>, now: Long): DashboardActivityEntry? {
        var selected: DashboardActivityEntry? = null
        for (entry in entries) {
            if (entry.activity.completed) continue
            val begins = entry.startAbsoluteMinutes
            val duration = entry.durationMinutes
            if (begins == null || duration == null) continue
            if (now < begins || now >= begins + duration) continue
            val previous = selected
            if (previous == null) {
                selected = entry
            } else {
                val previousStart = previous.startAbsoluteMinutes
                if (previousStart == null || begins < previousStart ||
                    (begins == previousStart && entry.activity.id < previous.activity.id)
                ) selected = entry
            }
        }
        return selected
    }

    private fun nextEntry(entries: List<DashboardActivityEntry>, now: Long): DashboardActivityEntry? {
        var selected: DashboardActivityEntry? = null
        for (entry in entries) {
            if (entry.activity.completed) continue
            val begins = entry.startAbsoluteMinutes
            if (begins == null) continue
            if (begins < now) continue
            val duration = entry.durationMinutes
            if (duration != null && now >= begins && now < begins + duration) continue
            val previous = selected
            if (previous == null || entry.dateEpochDay < previous.dateEpochDay ||
                (entry.dateEpochDay == previous.dateEpochDay &&
                    (entry.startMinute.orMax() < previous.startMinute.orMax() ||
                        (entry.startMinute.orMax() == previous.startMinute.orMax() && entry.activity.id < previous.activity.id)))
            ) {
                selected = entry
            }
        }
        return selected
    }

    private fun Int?.orMax(): Int = this ?: Int.MAX_VALUE

    private fun entriesFor(
        trip: TripItem,
        activities: List<TripActivityItem>,
        todayEpochDay: Long,
        minuteOfDay: Int,
    ): Pair<List<DashboardActivityEntry>, Long>? {
        val startDate = trip.startDate ?: return null
        val endDate = trip.endDate ?: return null
        if (endDate < startDate || todayEpochDay !in startDate..endDate) return null
        val now = (todayEpochDay - startDate) * MINUTES_PER_DAY + minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val entries = ArrayList<DashboardActivityEntry>(activities.size)
        for (activity in activities) {
            val date = activity.dateEpochDay ?: startDate + activity.dayIndex
            if (date < startDate || date > endDate) continue
            val rawStartMinute = activity.startMinutes
            val startMinute = if (rawStartMinute != null && rawStartMinute >= 0 && rawStartMinute < MINUTES_PER_DAY) rawStartMinute else null
            var duration: Int? = activity.durationMinutes
            if (duration != null && duration <= 0) duration = null
            if (duration == null && startMinute != null) {
                val endMinute = activity.endMinutes
                if (endMinute != null && endMinute >= 0 && endMinute < MINUTES_PER_DAY) {
                    duration = when {
                        activity.endsNextDay -> MINUTES_PER_DAY - startMinute + endMinute
                        endMinute > startMinute -> endMinute - startMinute
                        endMinute < startMinute -> MINUTES_PER_DAY - startMinute + endMinute
                        else -> null
                    }
                }
            }
            val startAbsolute = if (startMinute == null) null else (date - startDate) * MINUTES_PER_DAY + startMinute
            entries.add(DashboardActivityEntry(activity, date, startMinute, startAbsolute, duration))
        }
        return entries to now
    }

    private data class DashboardActivityEntry(
        val activity: TripActivityItem,
        val dateEpochDay: Long,
        val startMinute: Int?,
        val startAbsoluteMinutes: Long?,
        val durationMinutes: Int?,
    )

    private const val MINUTES_PER_DAY = 24 * 60
}
