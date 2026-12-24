package com.majyd.casa.ui.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons

/** A shared-surface, vertically connected activity list. Data and navigation stay with the caller. */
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
    if (activities.isEmpty()) return
    val connectorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f), MaterialTheme.shapes.large)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        activities.forEachIndexed { index, activity ->
            val isPast = activity.id in pastActivityIds
            val isHighlighted = activity.id == highlightedActivityId
            var actionsExpanded by remember(activity.id) { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clickable(onClick = { onActivityClick(activity) })
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(if (reserveHighlightSpace) 54.dp else 36.dp)
                        .fillMaxHeight()
                        .drawBehind {
                            if (index > 0) {
                                drawLine(
                                    connectorColor,
                                    Offset(size.width / 2f, 0f),
                                    Offset(size.width / 2f, size.height / 2f),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                            if (index < activities.lastIndex) {
                                drawLine(
                                    connectorColor,
                                    Offset(size.width / 2f, size.height / 2f),
                                    Offset(size.width / 2f, size.height),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .size(if (isHighlighted) 54.dp else 36.dp)
                            .then(if (isHighlighted) Modifier.semantics { contentDescription = highlightedActivityLabel ?: "Actividad actual o próxima" } else Modifier),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DomesticIcon(
                                activityTypeIcon(activity.type),
                                contentDescription = null,
                                modifier = Modifier.size(if (isHighlighted) 32.dp else 21.dp),
                                tint = if (isHighlighted) MaterialTheme.colorScheme.onPrimary else if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                val timeLabel = activityTimeLabel(activity)
                if (timeLabel == null) Spacer(Modifier.width(68.dp)) else Text(
                    text = timeLabel,
                    modifier = Modifier.width(68.dp).padding(vertical = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Column(
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = activity.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    val supporting = listOfNotNull(
                        activityTypeLabel(activity.type),
                        activity.durationMinutes?.takeIf { it > 0 && (activity.durationIsManual || activity.endMinutes == null) }?.let { "$it min" },
                        activity.location.takeIf { showLocationInSupportingInfo && it.isNotBlank() },
                        activity.notes.takeIf(String::isNotBlank),
                    ).joinToString(" · ")
                    if (supporting.isNotBlank()) {
                        Text(
                            text = supporting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!activity.location.isNullOrBlank() && onLocationClick != null) {
                    androidx.compose.material3.IconButton(onClick = { onLocationClick(activity) }) {
                        DomesticIcon(
                            DomesticIcons.Location,
                            "Ver ubicación",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (showCompletionControl && onCompletedChange != null) {
                    Checkbox(
                        checked = activity.completed,
                        onCheckedChange = { onCompletedChange(activity, it) },
                        modifier = Modifier.size(48.dp).testTag("trip-activity-completion-${activity.id}"),
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                    )
                }
                if (onEditClick != null || onDeleteClick != null || (showCompletionMenuAction && onCompletedChange != null)) {
                    Box {
                        IconButton(onClick = { actionsExpanded = true }) {
                            DomesticIcon(DomesticIcons.More, "Acciones de ${activity.title}")
                        }
                        DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            onCompletedChange?.takeIf { showCompletionMenuAction }?.let { complete ->
                                DropdownMenuItem(
                                    text = { Text(if (activity.completed) "Marcar como pendiente" else "Marcar como realizada") },
                                    onClick = { actionsExpanded = false; complete(activity, !activity.completed) },
                                )
                            }
                            onEditClick?.let { edit ->
                                DropdownMenuItem(text = { Text("Editar") }, onClick = { actionsExpanded = false; edit(activity) })
                                DropdownMenuItem(text = { Text("Cambiar día") }, onClick = { actionsExpanded = false; edit(activity) })
                            }
                            onDeleteClick?.let { delete ->
                                DropdownMenuItem(text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) }, onClick = { actionsExpanded = false; delete(activity) })
                            }
                        }
                    }
                }
                if (isHighlighted) {
                    DomesticIcon(DomesticIcons.ChevronRight, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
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
