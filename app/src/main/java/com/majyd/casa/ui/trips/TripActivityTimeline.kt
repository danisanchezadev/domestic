package com.majyd.casa.ui.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(
                        color = if (isHighlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
                        shape = MaterialTheme.shapes.small,
                    )
                    .clickable(onClick = { onActivityClick(activity) })
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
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
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DomesticIcon(
                                activityTypeIcon(activity.type),
                                contentDescription = null,
                                modifier = Modifier.size(21.dp),
                                tint = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Text(
                    text = activity.startMinutes?.let { "%02d:%02d".format(it / 60, it % 60) } ?: "Sin hora",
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
                        activity.durationMinutes?.takeIf { it > 0 }?.let { "$it min" },
                        activity.location.takeIf(String::isNotBlank),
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
                if (isHighlighted) {
                    DomesticIcon(DomesticIcons.ChevronRight, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

internal fun activityTypeLabel(type: String): String = when (type.uppercase()) {
    "FLIGHT" -> "Vuelo"
    "TRAIN" -> "Tren"
    "BUS" -> "Autobús"
    "BOAT" -> "Barco"
    "CAR" -> "Coche"
    "WALK" -> "Paseo"
    "TRANSPORT" -> "Transporte"
    "ACCOMMODATION" -> "Alojamiento"
    "CHECK_IN" -> "Entrada"
    "CHECK_OUT" -> "Salida"
    "RESTAURANT" -> "Restaurante"
    "CULTURAL_VISIT" -> "Visita cultural"
    "TOURIST_VISIT" -> "Visita"
    "EXCURSION" -> "Excursión"
    "SHOW" -> "Espectáculo"
    "SHOPPING" -> "Compras"
    "REST" -> "Descanso"
    "FREE_TIME" -> "Tiempo libre"
    else -> "Actividad"
}
