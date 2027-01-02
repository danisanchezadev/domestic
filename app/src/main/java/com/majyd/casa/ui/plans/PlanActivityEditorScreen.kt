package com.majyd.casa.ui.plans

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.trips.ActivityLocationPickerScreen
import com.majyd.casa.ui.trips.ActivityTypeSelector
import com.majyd.casa.ui.trips.TripActivityCatalog
import com.majyd.casa.ui.trips.TripTimeInput
import com.majyd.casa.ui.trips.TripTimeRules

@Composable
internal fun PlanActivityEditorScreen(
    original: PlanActivityItem?,
    saving: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onCancel: () -> Unit,
    onSave: (PlanActivityItem?, String, String, Int?, Int?, String, Double?, Double?) -> Unit,
) {
    var title by rememberSaveable(original?.id) { mutableStateOf(original?.name.orEmpty()) }
    var type by rememberSaveable(original?.id) { mutableStateOf(original?.type.orEmpty()) }
    var startHour by rememberSaveable(original?.id) { mutableStateOf(original?.startMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var startMinute by rememberSaveable(original?.id) { mutableStateOf(original?.startMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var endHour by rememberSaveable(original?.id) { mutableStateOf(original?.endMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var endMinute by rememberSaveable(original?.id) { mutableStateOf(original?.endMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var location by rememberSaveable(original?.id) { mutableStateOf(original?.location.orEmpty()) }
    var latitude by rememberSaveable(original?.id) { mutableStateOf(original?.latitude) }
    var longitude by rememberSaveable(original?.id) { mutableStateOf(original?.longitude) }
    var localError by remember { mutableStateOf<String?>(null) }
    var choosingLocation by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (choosingLocation) {
        ActivityLocationPickerScreen(
            initialLatitude = latitude,
            initialLongitude = longitude,
            initialLabel = location,
            onBack = { choosingLocation = false },
            onConfirm = { label, lat, lon ->
                location = label
                latitude = lat
                longitude = lon
                choosingLocation = false
            },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), horizontalAlignment = Alignment.CenterHorizontally) {
        PlansFormHeader(if (original == null) "Nueva actividad" else "Editar actividad", onCancel)
        Column(
            Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; localError = null; onClearError() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nombre *") },
                singleLine = true,
                isError = localError != null && title.isBlank(),
                shape = RoundedCornerShape(16.dp),
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tipo de actividad *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    ActivityTypeSelector(
                        selected = type,
                        values = TripActivityCatalog.ids,
                        onTypeSelected = { type = it; localError = null },
                        emptySelectionLabel = "Seleccionar tipo",
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Horario (opcional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TripTimeInput(
                            "Inicio",
                            startHour,
                            startMinute,
                            { startHour = it; onClearError() },
                            { startMinute = it; onClearError() },
                            modifier = Modifier.weight(1f),
                            testPrefix = "plan-activity-start",
                            errorMessage = TripTimeRules.validationMessage(startHour, startMinute),
                            compactFields = true,
                        )
                        TripTimeInput(
                            "Finalización",
                            endHour,
                            endMinute,
                            { endHour = it; onClearError() },
                            { endMinute = it; onClearError() },
                            modifier = Modifier.weight(1f),
                            testPrefix = "plan-activity-end",
                            errorMessage = TripTimeRules.validationMessage(endHour, endMinute),
                            compactFields = true,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ubicación (opcional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it; latitude = null; longitude = null; onClearError() },
                            modifier = Modifier.weight(1f),
                            label = { Text("Lugar") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )
                        androidx.compose.material3.FilledTonalIconButton(
                            onClick = { choosingLocation = true },
                            enabled = !saving,
                        ) { DomesticIcon(DomesticIcons.Map, "Elegir ubicación en mapa", tint = MaterialTheme.colorScheme.primary) }
                        if (location.isNotBlank()) {
                            androidx.compose.material3.IconButton(onClick = { location = ""; latitude = null; longitude = null }) {
                                DomesticIcon(DomesticIcons.Delete, "Eliminar ubicación", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (location.isNotBlank()) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val uri = if (latitude != null && longitude != null) {
                                    Uri.parse("geo:$latitude,$longitude?q=${Uri.encode(location)}")
                                } else Uri.parse("geo:0,0?q=${Uri.encode(location)}")
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                } catch (_: ActivityNotFoundException) {
                                    localError = "No hay una aplicación de mapas disponible."
                                }
                            },
                        ) {
                            DomesticIcon(DomesticIcons.Location, null)
                            Text("  Abrir ubicación")
                        }
                    }
                }
            }

            (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(4.dp))
        }

        PlansFormActions(
            cancelEnabled = !saving,
            saveEnabled = !saving,
            saving = saving,
            saveLabel = "Guardar",
            onCancel = onCancel,
            onSave = {
                val startError = TripTimeRules.validationMessage(startHour, startMinute)
                val endError = TripTimeRules.validationMessage(endHour, endMinute)
                val start = TripTimeRules.toMinutes(startHour, startMinute)
                val end = TripTimeRules.toMinutes(endHour, endMinute)
                localError = when {
                    title.isBlank() -> "Escribe el nombre de la actividad."
                    title.trim().length > 160 -> "El nombre no puede superar 160 caracteres."
                    type.isBlank() -> "Selecciona un tipo de actividad."
                    startError != null -> startError
                    endError != null -> endError
                    end != null && start == null -> "Indica una hora de inicio para usar la hora de finalización."
                    start != null && end != null && end <= start -> "La hora de finalización debe ser posterior al inicio."
                    else -> null
                }
                if (localError == null) onSave(original, title.trim(), type, start, end, location.trim(), latitude, longitude)
            },
        )
    }
}
