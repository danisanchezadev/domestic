package com.majyd.casa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons

internal data class ActivityTimelineEntry(
    val id: String,
    val title: String,
    val icon: DomesticIcons,
    val timeLabel: String?,
    val supportingText: String?,
    val location: String?,
    val completed: Boolean = false,
    val interactive: Boolean = true,
)

internal data class ActivityTimelineColors(
    val container: Color,
    val containerBorder: Color? = null,
    val connector: Color,
    val highlighted: Color,
    val onHighlighted: Color,
    val iconSurface: Color,
    val content: Color,
    val supportingContent: Color,
    val accent: Color,
)

@Composable
internal fun ActivityTimeline(
    entries: List<ActivityTimelineEntry>,
    highlightedId: String?,
    pastIds: Set<String>,
    onEntryClick: (ActivityTimelineEntry) -> Unit,
    onLocationClick: ((ActivityTimelineEntry) -> Unit)? = null,
    onEditClick: ((ActivityTimelineEntry) -> Unit)? = null,
    onDeleteClick: ((ActivityTimelineEntry) -> Unit)? = null,
    showCompletionControl: Boolean = false,
    onCompletedChange: ((ActivityTimelineEntry, Boolean) -> Unit)? = null,
    reserveHighlightSpace: Boolean = false,
    highlightedIconSize: androidx.compose.ui.unit.Dp = 54.dp,
    highlightedLabel: String? = null,
    showCompletionMenuAction: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    colors: ActivityTimelineColors? = null,
) {
    if (entries.isEmpty()) return

    val timelineColors = colors ?: ActivityTimelineColors(
        container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        connector = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
        highlighted = MaterialTheme.colorScheme.primary,
        onHighlighted = MaterialTheme.colorScheme.onPrimary,
        iconSurface = MaterialTheme.colorScheme.surface,
        content = MaterialTheme.colorScheme.onSurface,
        supportingContent = MaterialTheme.colorScheme.onSurfaceVariant,
        accent = MaterialTheme.colorScheme.primary,
    )
    val containerShape = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(timelineColors.container, containerShape)
            .then(timelineColors.containerBorder?.let { Modifier.border(1.dp, it, containerShape) } ?: Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        entries.forEachIndexed { index, entry ->
            val isPast = entry.id in pastIds
            val highlighted = entry.id == highlightedId
            var actionsExpanded by remember(entry.id) { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .then(if (enabled && entry.interactive) Modifier.clickable { onEntryClick(entry) } else Modifier)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(if (reserveHighlightSpace) maxOf(36.dp, highlightedIconSize) else 36.dp)
                        .fillMaxHeight()
                        .drawBehind {
                            if (index > 0) {
                                drawLine(
                                    timelineColors.connector,
                                    Offset(size.width / 2f, 0f),
                                    Offset(size.width / 2f, size.height / 2f),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                            if (index < entries.lastIndex) {
                                drawLine(
                                    timelineColors.connector,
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
                        color = if (highlighted) timelineColors.highlighted else timelineColors.iconSurface,
                        modifier = Modifier
                            .size(if (highlighted) highlightedIconSize else 36.dp)
                            .then(
                                if (highlighted) {
                                    Modifier.semantics {
                                        contentDescription = highlightedLabel ?: "Actividad actual o próxima"
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DomesticIcon(
                                entry.icon,
                                contentDescription = null,
                                modifier = Modifier.size(if (highlighted) highlightedIconSize * (32f / 54f) else 21.dp),
                                tint = if (highlighted) timelineColors.onHighlighted
                                else if (isPast) timelineColors.supportingContent
                                else timelineColors.accent,
                            )
                        }
                    }
                }

                if (entry.timeLabel == null) {
                    Spacer(Modifier.width(68.dp))
                } else {
                    Text(
                        entry.timeLabel,
                        modifier = Modifier.width(68.dp).padding(vertical = 12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPast) timelineColors.supportingContent else timelineColors.content,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPast) timelineColors.supportingContent else timelineColors.content,
                    )
                    entry.supportingText?.takeIf(String::isNotBlank)?.let { supporting ->
                        Text(
                            supporting,
                            style = MaterialTheme.typography.bodySmall,
                            color = timelineColors.supportingContent,
                        )
                    }
                }
                if (!entry.location.isNullOrBlank() && onLocationClick != null) {
                    IconButton(onClick = { onLocationClick(entry) }, enabled = enabled) {
                        DomesticIcon(
                            DomesticIcons.Location,
                            "Ver ubicación",
                            modifier = Modifier.size(20.dp),
                            tint = timelineColors.accent,
                        )
                    }
                }
                if (entry.interactive && showCompletionControl && onCompletedChange != null) {
                    Checkbox(
                        checked = entry.completed,
                        onCheckedChange = { onCompletedChange(entry, it) },
                        modifier = Modifier.size(48.dp),
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(checkedColor = timelineColors.accent),
                    )
                }
                if (onEditClick != null || onDeleteClick != null || (showCompletionMenuAction && onCompletedChange != null)) {
                    Box {
                        IconButton(onClick = { actionsExpanded = true }, enabled = enabled) {
                            DomesticIcon(DomesticIcons.More, "Acciones de ${entry.title}")
                        }
                        DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            if (showCompletionMenuAction && onCompletedChange != null) {
                                DropdownMenuItem(
                                    text = { Text(if (entry.completed) "Marcar como pendiente" else "Marcar como realizada") },
                                    onClick = { actionsExpanded = false; onCompletedChange(entry, !entry.completed) },
                                )
                            }
                            onEditClick?.let { edit ->
                                DropdownMenuItem(text = { Text("Editar") }, onClick = { actionsExpanded = false; edit(entry) })
                                DropdownMenuItem(text = { Text("Cambiar día") }, onClick = { actionsExpanded = false; edit(entry) })
                            }
                            onDeleteClick?.let { delete ->
                                DropdownMenuItem(
                                    text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
                                    onClick = { actionsExpanded = false; delete(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
