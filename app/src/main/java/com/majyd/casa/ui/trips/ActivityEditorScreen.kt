package com.majyd.casa.ui.trips

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripActivityItem
import com.majyd.casa.data.model.TripActivityRules
import com.majyd.casa.data.model.TripActivityTypes
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.data.model.TripServiceItem
import com.majyd.casa.data.files.TripAttachmentStore
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ActivityEditorScreen(
    trip: TripItem,
    theme: ColorTheme,
    existing: TripActivityItem?,
    initialDate: Long?,
    activities: List<TripActivityItem>,
    modifier: Modifier = Modifier,
    saving: Boolean,
    viewModel: TripsViewModel,
    onBack: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, String, String, String, String, String, Long?, Int?, Boolean, Boolean, String?, Double?, Double?, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    val initialStart = existing?.startMinutes?.let { it / 60 to it % 60 }
    val initialEnd = existing?.endMinutes?.let { it / 60 to it % 60 }
    var startHour by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialStart?.first?.toString()?.padStart(2, '0').orEmpty()) }
    var startMinute by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialStart?.second?.toString()?.padStart(2, '0').orEmpty()) }
    var endHour by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialEnd?.first?.toString()?.padStart(2, '0').orEmpty()) }
    var endMinute by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialEnd?.second?.toString()?.padStart(2, '0').orEmpty()) }
    var date by rememberSaveable(trip.id, existing?.id) { mutableStateOf(initialDate) }
    val availableTypes = remember(existing?.type) { (TripActivityTypes.values + listOfNotNull(existing?.type)).distinct() }
    var type by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.type ?: availableTypes.first()) }
    var location by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var latitude by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.locationLatitude) }
    var longitude by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.locationLongitude) }
    var notes by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var manualDurationEnabled by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.durationIsManual == true) }
    var durationText by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.durationMinutes?.takeIf { existing.durationIsManual }?.toString().orEmpty()) }
    var endsNextDay by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.endsNextDay ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable(trip.id, existing?.id) { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<ActivityEditorPendingSave?>(null) }
    var choosingLocation by rememberSaveable(trip.id, existing?.id) { mutableStateOf(false) }
    var photoId by rememberSaveable(trip.id, existing?.id) { mutableStateOf(existing?.photoAttachmentId) }
    var photoDraftId by rememberSaveable(trip.id, existing?.id) { mutableStateOf<String?>(null) }
    var cropSourceId by rememberSaveable(trip.id, existing?.id) { mutableStateOf<String?>(null) }
    var cropDialogOpen by rememberSaveable(trip.id, existing?.id) { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var photoProcessing by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    fun cancelEditor() {
        if (saving || photoProcessing) return
        if (cropDialogOpen) {
            cropDialogOpen = false
            cropSource = null
            cropSourceId?.let(viewModel::discardTripCoverDraft)
            cropSourceId = null
        }
        photoDraftId?.let(viewModel::discardTripCoverDraft)
        photoDraftId = null
        onBack()
    }
    BackHandler(enabled = !saving && !photoProcessing && !choosingLocation) { cancelEditor() }

    LaunchedEffect(photoDraftId, cropSourceId) {
        val owned = setOfNotNull(photoDraftId, cropSourceId)
        if (owned.isNotEmpty()) {
            val renewalPeriod = TripAttachmentStore.STALE_FILE_AGE_MS / 3
            while (true) {
                owned.forEach(viewModel::retainTripCoverDraft)
                kotlinx.coroutines.delay(renewalPeriod)
            }
        }
    }
    LaunchedEffect(cropDialogOpen, cropSourceId) {
        val id = cropSourceId
        if (cropDialogOpen && id != null && cropSource == null) {
            try {
                viewModel.retainTripCoverDraft(id)
                val uri = viewModel.localTripCoverDraftUri(id) ?: error("El borrador de fotografía ya no está disponible.")
                cropSource = decodeTripCover(context, uri)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                photoError = failure.message ?: "No se pudo recuperar la fotografía."
                cropDialogOpen = false
                cropSourceId = null
                viewModel.discardTripCoverDraft(id)
            }
        }
    }
    fun processSelectedPhoto(uri: Uri?) {
        if (uri == null || photoProcessing || saving) return
        scope.launch {
            photoProcessing = true
            photoError = null
            var decoded: Bitmap? = null
            var draftId: String? = null
            try {
                decoded = decodeTripCover(context, uri)
                draftId = viewModel.persistTripCoverDraft(encodeTripCoverSource(decoded))
                cropSourceId = draftId
                cropSource = decoded
                decoded = null
                cropDialogOpen = true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                draftId?.let { withContext(kotlinx.coroutines.NonCancellable) { viewModel.discardTripCoverDraftNow(it) } }
                decoded?.recycle()
                throw cancelled
            } catch (failure: Exception) {
                draftId?.let { viewModel.discardTripCoverDraft(it) }
                decoded?.recycle()
                photoError = failure.message ?: "No se pudo preparar la fotografía."
            } finally { photoProcessing = false }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), onResult = ::processSelectedPhoto)

    if (choosingLocation) {
        ActivityLocationPickerScreen(
            initialLatitude = latitude,
            initialLongitude = longitude,
            initialLabel = location,
            onBack = { choosingLocation = false },
            onConfirm = { place, lat, lon -> location = place; latitude = lat; longitude = lon; choosingLocation = false },
        )
        return
    }

    val headerImage = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    val startTime = ActivityEditorRules.timeFromParts(startHour, startMinute)
    val endTime = ActivityEditorRules.timeFromParts(endHour, endMinute)
    val startMinutes = startTime?.takeIf(String::isNotBlank)?.let(ActivityEditorRules::parseTime)
    val endMinutes = endTime?.takeIf(String::isNotBlank)?.let(ActivityEditorRules::parseTime)
    val overnightAvailable = startMinutes != null && endMinutes != null && endMinutes < startMinutes
    LaunchedEffect(overnightAvailable) { if (!overnightAvailable) endsNextDay = false }
    val automaticDuration = if (startTime?.isNotBlank() == true && endTime?.isNotBlank() == true) {
        TripActivityRules.calculatedDuration(startMinutes, endMinutes, endsNextDay)
    } else null

    Column(modifier.fillMaxSize().testTag("trip-activity-editor")) {
        Box(Modifier.fillMaxWidth().height(166.dp).clip(RoundedCornerShape(22.dp))) {
            if (photoDraftId != null) LocalTripCoverImage(photoDraftId!!, viewModel, 1f, 0f, 0f, Modifier.fillMaxSize(), isDraft = true)
            else if (photoId != null) LocalTripCoverImage(photoId!!, viewModel, 1f, 0f, 0f, Modifier.fillMaxSize())
            else Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = .88f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::cancelEditor, enabled = !saving && !photoProcessing) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column(Modifier.weight(1f)) {
                    Text(if (existing == null) "Nueva actividad" else "Editar actividad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(trip.destination.ifBlank { trip.name }, style = MaterialTheme.typography.bodyMedium)
                }
                if (onDelete != null) IconButton(onClick = { confirmDelete = true }, enabled = !saving) { DomesticIcon(DomesticIcons.Delete, "Eliminar actividad", tint = MaterialTheme.colorScheme.error) }
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (photoId != null || photoDraftId != null) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                        IconButton(onClick = {
                            photoDraftId?.let(viewModel::discardTripCoverDraft)
                            photoDraftId = null
                            photoId = null
                            photoError = null
                        }, enabled = !photoProcessing && !saving) { DomesticIcon(DomesticIcons.Delete, "Quitar fotografía", tint = MaterialTheme.colorScheme.error) }
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f)) {
                    IconButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !photoProcessing && !saving) {
                        DomesticIcon(DomesticIcons.Camera, "Elegir fotografía")
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val availableWidth = maxWidth
            Column(
                Modifier.widthIn(max = 680.dp).fillMaxWidth().align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth().testTag("trip-activity-title"), label = { Text("Nombre *") }, singleLine = true)
                Text("Tipo de actividad *", style = MaterialTheme.typography.labelLarge)
                ActivityTypeSelector(type, availableTypes, onTypeSelected = { type = it })
                ActivityDateChoice(date, trip.startDate, trip.endDate, onSelect = { date = it })
                if (availableWidth >= 500.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ActivityTimeInput("Hora de inicio", startHour, startMinute, { startHour = it }, { startMinute = it }, Modifier.weight(1f), "inicio")
                        ActivityTimeInput("Hora de finalización", endHour, endMinute, { endHour = it }, { endMinute = it }, Modifier.weight(1f), "fin")
                    }
                } else {
                    ActivityTimeInput("Hora de inicio", startHour, startMinute, { startHour = it }, { startMinute = it }, Modifier.fillMaxWidth(), "inicio")
                    ActivityTimeInput("Hora de finalización", endHour, endMinute, { endHour = it }, { endMinute = it }, Modifier.fillMaxWidth(), "fin")
                }
                if (overnightAvailable) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(endsNextDay, { endsNextDay = it })
                    Text("Termina al día siguiente")
                }
                if (automaticDuration != null) {
                    Text("Duración calculada: ${ActivityEditorRules.formatDuration(automaticDuration)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { manualDurationEnabled = !manualDurationEnabled; if (!manualDurationEnabled) durationText = "" }) {
                    Text(if (manualDurationEnabled) "Usar duración calculada" else "Indicar duración manual")
                }
                if (manualDurationEnabled) {
                    OutlinedTextField(
                        durationText,
                        { durationText = it.filter(Char::isDigit).take(5) },
                        Modifier.fillMaxWidth(),
                        label = { Text("Duración en minutos") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(location, { location = it; latitude = null; longitude = null }, Modifier.weight(1f), label = { Text("Ubicación") }, singleLine = true)
                    IconButton(onClick = { choosingLocation = true }, modifier = Modifier.size(52.dp)) { DomesticIcon(DomesticIcons.Map, "Elegir ubicación en mapa", tint = MaterialTheme.colorScheme.primary) }
                }
                OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Descripción o notas") }, minLines = 3)
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = ::cancelEditor, modifier = Modifier.weight(1f).height(52.dp), enabled = !saving && !photoProcessing) {
                DomesticIcon(DomesticIcons.Back, null)
                Text("Volver", Modifier.padding(start = 6.dp))
            }
            Button(
                onClick = {
                    val start = startTime?.takeIf(String::isNotBlank)?.let(ActivityEditorRules::parseTime)
                    val end = endTime?.takeIf(String::isNotBlank)?.let(ActivityEditorRules::parseTime)
                    val manualDuration = durationText.toIntOrNull()?.takeIf { manualDurationEnabled }
                    error = when {
                        title.isBlank() -> "El nombre es obligatorio."
                        startTime == null || endTime == null -> "Completa o borra las dos partes de cada hora."
                        startTime.isNotBlank() && start == null -> "La hora de inicio debe estar entre 00:00 y 23:59."
                        endTime.isNotBlank() && end == null -> "La hora de finalización debe estar entre 00:00 y 23:59."
                        manualDurationEnabled && (manualDuration == null || manualDuration !in 1..10080) -> "La duración debe estar entre 1 y 10080 minutos."
                        start != null && end != null && end < start && !endsNextDay -> "Indica si termina al día siguiente."
                        endsNextDay && (start == null || end == null || end >= start) -> "La hora final debe ser anterior a la inicial para terminar al día siguiente."
                        !manualDurationEnabled && start != null && end != null && automaticDuration == null -> "Indica si termina al día siguiente o activa una duración manual."
                        date == null -> "Selecciona una fecha dentro del viaje."
                        trip.startDate == null || trip.endDate == null || date !in trip.startDate..trip.endDate -> "La fecha debe estar dentro de las fechas del viaje."
                        else -> null
                    }
                    if (error == null) {
                        val selectedDate = requireNotNull(date)
                        val selectedType = type
                        val selectedLocation = location.trim()
                        val selectedNotes = notes.trim()
                        val selectedStart = startTime.orEmpty()
                        val selectedEnd = endTime.orEmpty()
                        val selectedDuration = manualDuration
                        val candidate = TripActivityItem(
                            id = existing?.id ?: "draft", tripId = trip.id,
                            dayIndex = ((selectedDate - (trip.startDate ?: selectedDate)).toInt()).coerceAtLeast(0),
                            startMinutes = start, title = title.trim(), type = selectedType, location = selectedLocation,
                            dateEpochDay = selectedDate, endMinutes = end,
                            durationMinutes = if (manualDurationEnabled) manualDuration else automaticDuration,
                            notes = selectedNotes, endsNextDay = endsNextDay, durationIsManual = manualDurationEnabled,
                            photoAttachmentId = photoId, locationLatitude = latitude, locationLongitude = longitude,
                        )
                        val conflicts = TripActivityRules.overlapping(candidate, activities, trip.startDate)
                        val draft = ActivityEditorPendingSave(title.trim(), selectedStart, selectedEnd, selectedType, selectedLocation, selectedNotes, selectedDate, selectedDuration, endsNextDay, manualDurationEnabled, photoId, photoDraftId, latitude, longitude)
                        if (conflicts.isEmpty()) onSave(draft.title, draft.start, draft.end, draft.type, draft.location, draft.notes, draft.date, draft.duration, draft.endsNextDay, draft.durationIsManual, draft.photoId, draft.latitude, draft.longitude, draft.photoDraftId)
                        else pendingSave = draft.copy(conflicts = conflicts.map { it.title })
                    }
                },
                modifier = Modifier.weight(1.3f).height(52.dp).testTag("trip-activity-save"),
                enabled = !saving && !photoProcessing,
            ) {
                DomesticIcon(DomesticIcons.Confirm, null)
                Text(if (saving) "Guardando…" else if (existing == null) "Crear actividad" else "Guardar cambios", Modifier.padding(start = 6.dp))
            }
        }
    }

    if (cropDialogOpen) cropSource?.let { source ->
        TripCoverCropDialog(
            sessionKey = cropSourceId.orEmpty(),
            bitmap = source,
            initialScale = 1f,
            initialOffsetX = 0f,
            initialOffsetY = 0f,
            onAccept = { crop ->
                photoProcessing = true
                try {
                    val panorama = withContext(Dispatchers.Default) { TripCoverBitmapCache.render(source, crop.scale, crop.offsetX, crop.offsetY, 1440) }
                    val nextDraftId = try { viewModel.persistTripCoverDraft(encodeTripCoverSource(panorama)) } finally { panorama.recycle() }
                    val formerDraft = photoDraftId
                    photoDraftId = nextDraftId
                    cropSourceId?.let { runCatching { viewModel.discardTripCoverDraftNow(it) } }
                    cropSourceId = null
                    cropSource = null
                    cropDialogOpen = false
                    formerDraft?.let(viewModel::discardTripCoverDraft)
                    photoError = null
                } finally { photoProcessing = false }
            },
            onDismiss = {
                cropDialogOpen = false
                cropSource = null
                cropSourceId?.let(viewModel::discardTripCoverDraft)
                cropSourceId = null
            },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Eliminar actividad") },
        text = { Text("¿Quieres eliminar ${existing?.title.orEmpty()} del itinerario?") },
        confirmButton = { TextButton(onClick = {
            confirmDelete = false
            photoDraftId?.let(viewModel::discardTripCoverDraft)
            photoDraftId = null
            onDelete?.invoke()
        }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
    pendingSave?.let { draft ->
        AlertDialog(
            onDismissRequest = { pendingSave = null },
            title = { Text("Posible solapamiento") },
            text = { Text("Esta actividad coincide temporalmente con: ${draft.conflicts.joinToString()}. Puedes guardarla igualmente si son actividades alternativas o simultáneas.") },
            confirmButton = { TextButton(onClick = { pendingSave = null; onSave(draft.title, draft.start, draft.end, draft.type, draft.location, draft.notes, draft.date, draft.duration, draft.endsNextDay, draft.durationIsManual, draft.photoId, draft.latitude, draft.longitude, draft.photoDraftId) }) { Text("Guardar igualmente") } },
            dismissButton = { TextButton(onClick = { pendingSave = null }) { Text("Revisar") } },
        )
    }
}

@Composable
private fun ActivityTypeSelector(selected: String, values: List<String>, onTypeSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember(expanded) { mutableStateOf("") }
    val filtered = remember(query, values) {
        val normalized = ActivityEditorRules.normalizeSearch(query)
        values.filter { ActivityEditorRules.normalizeSearch(activityTypeLabel(it)).contains(normalized) }
    }
    Box {
        Surface(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                DomesticIcon(activityTypeIcon(selected), null, tint = MaterialTheme.colorScheme.primary)
                Text(activityTypeLabel(selected), Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.bodyLarge)
                DomesticIcon(DomesticIcons.Expand, "Elegir tipo")
            }
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.widthIn(min = 260.dp, max = 360.dp).heightIn(max = 360.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp), label = { Text("Buscar tipo") }, singleLine = true)
            Column(Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState())) {
                if (filtered.isEmpty()) Text("No hay tipos que coincidan.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                filtered.forEach { value ->
                    DropdownMenuItem(
                        text = { Text(activityTypeLabel(value)) },
                        leadingIcon = { DomesticIcon(activityTypeIcon(value), null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = if (value == selected) ({ DomesticIcon(DomesticIcons.Confirm, "Seleccionado", tint = MaterialTheme.colorScheme.primary) }) else null,
                        onClick = { onTypeSelected(value); expanded = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityDateChoice(date: Long?, tripStart: Long?, tripEnd: Long?, onSelect: (Long) -> Unit) {
    val context = LocalContext.current
    val locale = Locale("es", "ES")
    val formatted = date?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy", locale)).replaceFirstChar { c -> c.titlecase(locale) } }
    Surface(
        onClick = {
            val initial = date ?: tripStart ?: LocalDate.now().toEpochDay()
            val initialDate = LocalDate.ofEpochDay(initial)
            DatePickerDialog(context, { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day).toEpochDay()) }, initialDate.year, initialDate.monthValue - 1, initialDate.dayOfMonth).apply {
                if (tripStart != null) datePicker.minDate = LocalDate.ofEpochDay(tripStart).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                if (tripEnd != null) datePicker.maxDate = LocalDate.ofEpochDay(tripEnd).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.show()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DomesticIcon(DomesticIcons.Calendar, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Fecha *", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatted ?: "Elegir fecha", style = MaterialTheme.typography.bodyLarge)
            }
            DomesticIcon(DomesticIcons.Expand, "Cambiar fecha")
        }
    }
}

@Composable
private fun ActivityTimeInput(
    label: String,
    hour: String,
    minute: String,
    onHour: (String) -> Unit,
    onMinute: (String) -> Unit,
    modifier: Modifier,
    testSuffix: String,
) {
    val minuteFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                hour,
                { value ->
                    val next = value.filter(Char::isDigit).take(2)
                    onHour(next)
                    if (next.length == 2 && next.toIntOrNull() in 0..23) minuteFocus.requestFocus()
                },
                Modifier.width(64.dp).testTag("activity-$testSuffix-hour").onFocusChanged { state ->
                    if (!state.isFocused && hour.length == 1) onHour(hour.padStart(2, '0'))
                },
                singleLine = true,
                label = { Text("HH") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { minuteFocus.requestFocus() }),
            )
            Text(":", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                minute,
                { value ->
                    val next = value.filter(Char::isDigit).take(2)
                    onMinute(next)
                    if (next.length == 2) focusManager.clearFocus()
                },
                Modifier.width(64.dp).focusRequester(minuteFocus).testTag("activity-$testSuffix-minute").onFocusChanged { state ->
                    if (!state.isFocused && minute.length == 1) onMinute(minute.padStart(2, '0'))
                },
                singleLine = true,
                label = { Text("MM") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
        }
    }
}

@Composable
internal fun ActivityDetailsScreen(
    activity: TripActivityItem,
    dateEpochDay: Long?,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    relatedServices: List<TripServiceItem>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenLocation: () -> Unit,
) {
    val headerImage = when (theme) {
        ColorTheme.GREEN -> com.majyd.casa.R.drawable.travel_header_green
        ColorTheme.PURPLE -> com.majyd.casa.R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> com.majyd.casa.R.drawable.travel_header_ultramar
    }
    val locale = Locale("es", "ES")
    Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))) {
            if (activity.photoAttachmentId != null) LocalTripCoverImage(activity.photoAttachmentId, viewModel, 1f, 0f, 0f, Modifier.fillMaxSize())
            else Image(painterResource(headerImage), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Surface(Modifier.align(Alignment.TopStart).padding(8.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = .92f)) {
                IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
            }
            Surface(Modifier.align(Alignment.BottomStart).padding(12.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .9f)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DomesticIcon(activityTypeIcon(activity.type), null, tint = MaterialTheme.colorScheme.primary)
                        Text(activityTypeLabel(activity.type), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(activity.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            dateEpochDay?.let { day ->
                val date = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
                ActivityDetailRow("Fecha", date)
            }
            activityTimeLabel(activity)?.let { ActivityDetailRow("Horario", it) }
            activity.durationMinutes?.takeIf { it > 0 }?.let { ActivityDetailRow("Duración", ActivityEditorRules.formatDuration(it)) }
            if (activity.location.isNotBlank() || (activity.locationLatitude != null && activity.locationLongitude != null)) {
                ActivityDetailRow("Ubicación", activity.location.ifBlank { "${"%.5f".format(Locale.ROOT, activity.locationLatitude)}, ${"%.5f".format(Locale.ROOT, activity.locationLongitude)}" })
            }
            if (activity.location.isNotBlank() || (activity.locationLatitude != null && activity.locationLongitude != null)) {
                OutlinedButton(onClick = onOpenLocation, modifier = Modifier.fillMaxWidth()) {
                    DomesticIcon(DomesticIcons.Map, null)
                    Text("Abrir ubicación en mapas", Modifier.padding(start = 8.dp))
                }
            }
            activity.notes.takeIf(String::isNotBlank)?.let { ActivityDetailRow("Descripción o notas", it) }
            relatedServices.forEach { ActivityDetailRow("Reserva o servicio vinculado", it.title) }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f).height(52.dp)) {
                DomesticIcon(DomesticIcons.Delete, null, tint = MaterialTheme.colorScheme.error)
                Text("Eliminar", Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = onEdit, modifier = Modifier.weight(1f).height(52.dp)) {
                DomesticIcon(DomesticIcons.Edit, null)
                Text("Editar", Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun ActivityDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private data class ActivityEditorPendingSave(
    val title: String,
    val start: String,
    val end: String,
    val type: String,
    val location: String,
    val notes: String,
    val date: Long,
    val duration: Int?,
    val endsNextDay: Boolean,
    val durationIsManual: Boolean,
    val photoId: String?,
    val photoDraftId: String?,
    val latitude: Double?,
    val longitude: Double?,
    val conflicts: List<String> = emptyList(),
)

internal object ActivityEditorRules {
    fun timeFromParts(hour: String, minute: String): String? {
        if (hour.isBlank() && minute.isBlank()) return ""
        if (hour.length !in 1..2 || minute.length !in 1..2) return null
        val h = hour.toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = minute.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return "%02d:%02d".format(Locale.ROOT, h, m)
    }

    fun parseTime(value: String): Int? {
        val match = Regex("^([01]?[0-9]|2[0-3]):([0-5][0-9])$").matchEntire(value) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        return hour * 60 + minute
    }

    fun normalizeSearch(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

    fun formatDuration(minutes: Int): String {
        val hours = minutes / 60
        val remainder = minutes % 60
        return when {
            hours == 0 -> "$remainder min"
            remainder == 0 -> "$hours h"
            else -> "$hours h $remainder min"
        }
    }
}
