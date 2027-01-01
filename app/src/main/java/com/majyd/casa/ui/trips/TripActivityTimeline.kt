package com.majyd.casa.ui.trips

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.ui.components.ActivityTimeline
import com.majyd.casa.ui.components.ActivityTimelineEntry

/** Adapts the shared timeline surface to the independent trip activity model. */
@Composable
internal fun TripActivityTimeline(
    activities: List<TripActivityItem>,
    highlightedActivityId: String?,
    pastActivityIds: Set<String>,
    onActivityClick: (TripActivityItem) -> Unit,
    onLocationClick: ((TripActivityItem) -> Unit)? = null,
    onEditClick: ((TripActivityItem) -> Unit)? = null,
    onDeleteClick: ((TripActivityItem) -> Unit)? = null,
    showCompletionControl: Boolean = false,
    onCompletedChange: ((TripActivityItem, Boolean) -> Unit)? = null,
    showLocationInSupportingInfo: Boolean = true,
    reserveHighlightSpace: Boolean = false,
    highlightedActivityLabel: String? = null,
    showCompletionMenuAction: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val sourceById = activities.associateBy { it.id }
    val entries = activities.map { activity ->
        val supporting = listOfNotNull(
            activityTypeLabel(activity.type),
            activity.durationMinutes
                ?.takeIf { it > 0 && (activity.durationIsManual || activity.endMinutes == null) }
                ?.let { "$it min" },
            activity.location.takeIf { showLocationInSupportingInfo && it.isNotBlank() },
            activity.notes.takeIf(String::isNotBlank),
        ).joinToString(" · ").ifBlank { null }

        ActivityTimelineEntry(
            id = activity.id,
            title = activity.title,
            icon = activityTypeIcon(activity.type),
            timeLabel = activityTimeLabel(activity),
            supportingText = supporting,
            location = activity.location,
            completed = activity.completed,
        )
    }
    fun source(entry: ActivityTimelineEntry): TripActivityItem? = sourceById[entry.id]

    ActivityTimeline(
        entries = entries,
        highlightedId = highlightedActivityId,
        pastIds = pastActivityIds,
        onEntryClick = { entry -> source(entry)?.let(onActivityClick) },
        onLocationClick = onLocationClick?.let { action -> { entry -> source(entry)?.let(action) } },
        onEditClick = onEditClick?.let { action -> { entry -> source(entry)?.let(action) } },
        onDeleteClick = onDeleteClick?.let { action -> { entry -> source(entry)?.let(action) } },
        showCompletionControl = showCompletionControl,
        onCompletedChange = onCompletedChange?.let { action -> { entry, checked -> source(entry)?.let { action(it, checked) } } },
        reserveHighlightSpace = reserveHighlightSpace,
        highlightedLabel = highlightedActivityLabel,
        showCompletionMenuAction = showCompletionMenuAction,
        modifier = modifier,
    )
}

internal fun activityTimeLabel(activity: TripActivityItem): String? {
    fun format(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
    val start = activity.startMinutes?.let(::format)
    val end = activity.endMinutes?.let(::format)
    return when {
        start != null && end != null -> "$start – $end${if (activity.endsNextDay) " (+1 día)" else ""}"
        start != null -> start
        end != null -> "Fin $end"
        else -> null
    }
}
