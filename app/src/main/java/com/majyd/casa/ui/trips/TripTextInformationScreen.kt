package com.majyd.casa.ui.trips

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripInformationItem
import com.majyd.casa.data.model.TripItem
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun TripTextInformationScreen(
    trip: TripItem,
    theme: ColorTheme,
    viewModel: TripsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    var loadRevision by remember(trip.id) { mutableStateOf(0) }
    val source by remember(trip.id, loadRevision) { viewModel.information(trip.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val error by viewModel.operationError.collectAsStateWithLifecycle()
    val saving by viewModel.savingInformation.collectAsStateWithLifecycle()
    var entries by remember(trip.id) { mutableStateOf(emptyList<TripInformationItem>()) }
    var observedEntries by remember(trip.id) { mutableStateOf(emptyList<TripInformationItem>()) }
    var isLoaded by remember(trip.id) { mutableStateOf(false) }
    var draggingId by remember(trip.id) { mutableStateOf<String?>(null) }
    var pendingOrderIds by remember(trip.id) { mutableStateOf<List<String>?>(null) }
    var editing by remember(trip.id) { mutableStateOf<TripInformationItem?>(null) }
    var adding by remember(trip.id) { mutableStateOf(false) }
    var deleteCandidate by remember(trip.id) { mutableStateOf<TripInformationItem?>(null) }
    LaunchedEffect(source, draggingId, pendingOrderIds) {
        observedEntries = source
        isLoaded = true
        val persistedOrder = pendingOrderIds
        if (persistedOrder == null && draggingId == null) {
            entries = source
        } else if (persistedOrder != null && source.map { it.id } == persistedOrder) {
            entries = source
            pendingOrderIds = null
        }
    }

    if (adding || editing != null) {
        InformationEditor(
            item = editing,
            saving = saving,
            error = error,
            onBack = { adding = false; editing = null; viewModel.clearOperationError() },
            onSave = { name, information ->
                viewModel.clearOperationError()
                viewModel.saveInformation(editing, trip.id, name, information) {
                    adding = false
                    editing = null
                }
            },
            onDelete = { editing?.let { deleteCandidate = it } },
            modifier = modifier,
        )
        deleteCandidate?.let { item ->
            AlertDialog(
                onDismissRequest = { deleteCandidate = null },
                title = { Text("Eliminar información") },
                text = { Text("Se eliminará esta entrada del viaje.") },
                confirmButton = {
                    TextButton(onClick = {
                        deleteCandidate = null
                        viewModel.deleteInformation(item) { editing = null }
                    }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancelar") } },
            )
        }
        return
    }

    val header = when (theme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latestEntries by rememberUpdatedState(entries)
    val latestObserved by rememberUpdatedState(observedEntries)
    val latestPendingOrder by rememberUpdatedState(pendingOrderIds)
    val density = LocalDensity.current
    val edge = with(density) { 52.dp.toPx() }
    var listRootY by remember { mutableFloatStateOf(0f) }
    val handleRootY = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
    val themedCanvas = MaterialTheme.colorScheme.primary.copy(
        alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.10f else 0.14f,
    )

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().background(themedCanvas).testTag("trip-information-screen")
            .onGloballyPositioned { listRootY = it.positionInRoot().y },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "trip-information-header") {
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp))) {
                if (trip.coverAttachmentId != null) {
                    LocalTripCoverImage(
                        trip.coverAttachmentId,
                        viewModel,
                        trip.coverCropScale,
                        trip.coverCropOffsetX,
                        trip.coverCropOffsetY,
                        Modifier.fillMaxSize(),
                        fallbackRes = header,
                    )
                } else Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a la ficha del viaje") }
                    Column(Modifier.weight(1f)) {
                        Text("Información", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(trip.destination.ifBlank { trip.name }, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item(key = "trip-information-add") {
            Button(onClick = { viewModel.clearOperationError(); adding = true }, modifier = Modifier.fillMaxWidth().testTag("trip-information-add")) {
                DomesticIcon(DomesticIcons.Add, null, Modifier.size(18.dp))
                Text("Añadir información", Modifier.padding(start = 8.dp))
            }
        }
        when {
            !isLoaded -> item(key = "trip-information-loading") { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            entries.isEmpty() -> item(key = "trip-information-empty") {
                Text("Aún no hay información para este viaje.", Modifier.fillMaxWidth().padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        error?.let { message ->
            item(key = "trip-information-error") {
                Text(message, Modifier.fillMaxWidth().testTag("trip-information-error"), color = MaterialTheme.colorScheme.error)
            }
        }
        itemsIndexed(entries, key = { _, item -> item.id }) { _, item ->
            InformationRow(
                item = item,
                dragging = draggingId == item.id,
                onEdit = { editing = item },
                dragHandle = Modifier
                    .testTag("trip-information-drag-${item.id}")
                    .onGloballyPositioned { handleRootY[item.id] = it.positionInRoot().y }
                    .pointerInput(item.id, latestPendingOrder) {
                    var pointerY = 0f
                    var startOrderIds = emptyList<String>()
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start ->
                            if (latestPendingOrder == null) {
                                pointerY = (handleRootY[item.id] ?: listRootY) - listRootY + start.y
                                startOrderIds = latestEntries.map { it.id }
                                draggingId = item.id
                                viewModel.clearOperationError()
                            }
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            pointerY += amount.y
                            val layout = listState.layoutInfo
                            val moving = latestEntries.firstOrNull { it.id == item.id } ?: return@detectDragGesturesAfterLongPress
                            val visible = layout.visibleItemsInfo.filter { row -> latestEntries.any { it.id == row.key } }
                            val target = visible.minByOrNull { row -> kotlin.math.abs((row.offset + row.size / 2f) - pointerY) }
                            val targetIndex = target?.let { row -> latestEntries.indexOfFirst { it.id == row.key } } ?: -1
                            val currentIndex = latestEntries.indexOfFirst { it.id == moving.id }
                            if (targetIndex >= 0 && currentIndex >= 0 && targetIndex != currentIndex) {
                                entries = latestEntries.toMutableList().apply { add(targetIndex, removeAt(currentIndex)) }
                            }
                            when {
                                pointerY < layout.viewportStartOffset + edge -> scope.launch { listState.scrollBy(-12f) }
                                pointerY > layout.viewportEndOffset - edge -> scope.launch { listState.scrollBy(12f) }
                            }
                        },
                        onDragEnd = {
                            val reordered = latestEntries
                            draggingId = null
                            if (reordered.map { it.id } != startOrderIds) {
                                pendingOrderIds = reordered.map { it.id }
                                viewModel.reorderInformation(trip.id, reordered) { persisted ->
                                    if (!persisted) {
                                        pendingOrderIds = null
                                        entries = latestObserved
                                    }
                                }
                            }
                        },
                        onDragCancel = { draggingId = null; entries = latestObserved },
                    )
                },
            )
        }
    }
}

@Composable
private fun InformationRow(item: TripInformationItem, dragging: Boolean, onEdit: () -> Unit, dragHandle: Modifier) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (dragging) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(dragHandle.size(48.dp), contentAlignment = Alignment.Center) {
                DomesticIcon(DomesticIcons.DragHandle, "Mantén pulsado y arrastra ${item.name} para reordenar")
            }
            Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(item.information, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                DomesticIcon(DomesticIcons.Edit, "Editar ${item.name}")
            }
        }
    }
}

@Composable
private fun InformationEditor(
    item: TripInformationItem?,
    saving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    var name by remember(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var information by remember(item?.id) { mutableStateOf(item?.information.orEmpty()) }
    var attempted by remember(item?.id) { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a Información") }
            Text(if (item == null) "Añadir información" else "Editar información", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (item != null) IconButton(onClick = onDelete) { DomesticIcon(DomesticIcons.Delete, "Eliminar información", tint = MaterialTheme.colorScheme.error) }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre") },
            singleLine = true,
            isError = attempted && name.isBlank(),
            supportingText = { if (attempted && name.isBlank()) Text("Escribe un nombre.") },
            modifier = Modifier.fillMaxWidth().testTag("trip-information-name"),
        )
        OutlinedTextField(
            value = information,
            onValueChange = { information = it },
            label = { Text("Información") },
            minLines = 4,
            isError = attempted && information.isBlank(),
            supportingText = { if (attempted && information.isBlank()) Text("Escribe la información.") },
            modifier = Modifier.fillMaxWidth().testTag("trip-information-value"),
        )
        if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("trip-information-error"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack, enabled = !saving, modifier = Modifier.weight(1f)) { Text("Cancelar") }
            Button(
                onClick = {
                    attempted = true
                    if (name.isNotBlank() && information.isNotBlank()) onSave(name, information)
                },
                enabled = !saving,
                modifier = Modifier.weight(1f).testTag("trip-information-save"),
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("Guardar")
            }
        }
    }
}
