package com.majyd.casa.ui.plans

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanActivityRules
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.ui.home.HomePalette
import com.majyd.casa.ui.home.homePalette
import com.majyd.casa.ui.components.ActivityTimelineColors
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import com.majyd.casa.ui.trips.TripTimeInput
import com.majyd.casa.ui.trips.TripTimeRules
import com.majyd.casa.ui.trips.activityTypeIcon
import com.majyd.casa.ui.trips.LocalTripCoverImage
import com.majyd.casa.ui.trips.TripCoverCropDialog
import com.majyd.casa.ui.trips.decodeTripCover
import com.majyd.casa.ui.trips.encodeTripCoverSource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlansScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    initialPlanId: String? = null,
    viewModel: PlansViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    var selectedPlanId by rememberSaveable(initialPlanId) { mutableStateOf(initialPlanId) }
    val openedDirectly = initialPlanId != null
    var editingPlan by remember { mutableStateOf<PlanItem?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var currentDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var currentMinute by remember { mutableStateOf(java.time.LocalTime.now().toSecondOfDay() / 60) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = java.time.ZonedDateTime.now()
                currentDay = now.toLocalDate().toEpochDay()
                currentMinute = now.hour * 60 + now.minute
                delay(60_000)
            }
        }
    }
    val selectedPlan = state.plans.firstOrNull { it.id == selectedPlanId }
    val scope = rememberCoroutineScope()
    var routeError by remember(selectedPlanId, creating, editingPlan?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(editingPlan?.id, state.plans) {
        val original = editingPlan ?: return@LaunchedEffect
        val latest = state.plans.firstOrNull { it.id == original.id }
        routeError = when {
            latest == null -> "Este plan ya no está disponible. No se creará otro plan al guardar."
            latest.version != original.version -> "Este plan cambió en otro dispositivo. Cancela y vuelve a abrirlo para revisar los cambios."
            else -> null
        }
    }

    BackHandler(enabled = !saving && selectedPlanId != null && !creating && editingPlan == null) {
        if (openedDirectly) onBack() else selectedPlanId = null
    }

    PlansTheme(preferences.colorTheme) {
      when {
        openedDirectly && selectedPlanId != null && selectedPlan == null -> {
            Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (state.loading) {
                    CircularProgressIndicator()
                    Text("Cargando plan…", Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurface)
                } else {
                    Text(
                        state.loadError ?: "Este plan ya no está disponible.",
                        Modifier.padding(horizontal = 24.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    if (state.loadError != null) {
                        TextButton(onClick = viewModel::retryOverview) { Text("Reintentar") }
                    } else {
                        TextButton(onClick = onBack) { Text("Volver a Agenda") }
                    }
                }
            }
        }
        creating || editingPlan != null -> PlanFormScreen(
            plan = editingPlan,
            people = state.household.people,
            saving = saving,
            viewModel = viewModel,
            error = operationError,
            onClearError = viewModel::clearError,
            onCancel = { creating = false; editingPlan = null },
            onSave = { name, date, participants, departure, agenda, coverId, draftId, scale, offsetX, offsetY ->
                val original = editingPlan
                val retainedParticipants = participants + original?.participantIds.orEmpty().filter { id -> state.household.people.none { it.id == id } }
                scope.launch {
                    if (viewModel.savePlan(original, name, date, retainedParticipants, departure, agenda, coverId, draftId, scale, offsetX, offsetY)) {
                        creating = false
                        editingPlan = null
                        routeError = null
                    } else if (original != null) {
                        val latest = state.plans.firstOrNull { it.id == original.id }
                        routeError = if (latest == null) {
                            "Este plan ya no está disponible. No se ha creado otro plan."
                        } else if (latest.version != original.version) {
                            "El plan cambió mientras lo editabas. Cancela y vuelve a abrirlo para evitar sobrescribir cambios."
                        } else null
                    }
                }
            },
            routeError = routeError,
            colorTheme = preferences.colorTheme,
        )
        selectedPlan != null -> PlanDetailScreen(
            plan = selectedPlan,
            activities = viewModel.activities(selectedPlan.id),
            preparation = viewModel.preparation(selectedPlan.id),
            saving = saving,
            error = operationError,
            onClearError = viewModel::clearError,
            onBack = { if (openedDirectly) onBack() else selectedPlanId = null },
            onEdit = { editingPlan = selectedPlan },
            onDelete = { scope.launch { if (viewModel.deletePlan(selectedPlan)) { if (openedDirectly) onBack() else selectedPlanId = null } } },
            onRetry = viewModel::retryDetails,
            onRetryOverview = viewModel::retryOverview,
            today = currentDay,
            minuteOfDay = currentMinute,
            people = state.household.people,
            householdLoading = state.householdLoading,
            householdError = state.householdError,
            viewModel = viewModel,
            colorTheme = preferences.colorTheme,
        )
        else -> PlanListScreen(
            plans = state.plans,
            activitySummaries = state.activitySummaries,
            people = state.household.people,
            today = currentDay,
            loading = state.loading,
            loaded = state.loaded,
            loadError = state.loadError,
            summariesError = state.summariesError,
            householdError = state.householdError,
            viewModel = viewModel,
            onRetry = viewModel::retryOverview,
            colorTheme = preferences.colorTheme,
            onBack = onBack,
            onCreate = { creating = true },
            onOpen = { selectedPlanId = it.id },
        )
      }
    }
}

@Composable
private fun PlanListScreen(
    plans: List<PlanItem>,
    activitySummaries: Map<String, com.majyd.casa.data.model.PlanActivitySummary>,
    people: List<com.majyd.casa.data.model.Person>,
    today: Long,
    loading: Boolean,
    loaded: Boolean,
    loadError: String?,
    summariesError: String?,
    householdError: String?,
    viewModel: PlansViewModel,
    onRetry: () -> Unit,
    colorTheme: ColorTheme,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (PlanItem) -> Unit,
) {
    val header = themedHeader(colorTheme)
    val palette = homePalette(colorTheme, MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val headerPalette = homePalette(colorTheme, dark = false)
    val todayPlans = plans.filter { it.dateEpochDay == today }.sortedWith(
        compareBy<PlanItem> { relevantStart(it, activitySummaries) ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    val upcoming = plans.filter { it.dateEpochDay > today }.sortedWith(
        compareBy<PlanItem> { it.dateEpochDay }
            .thenBy { relevantStart(it, activitySummaries) ?: Int.MAX_VALUE }
            .thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    val completed = plans.filter { it.dateEpochDay < today }.sortedWith(
        compareByDescending<PlanItem> { it.dateEpochDay }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id },
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp))) {
                Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    DomesticIcon(DomesticIcons.Back, "Volver", tint = headerPalette.accent)
                }
                Text("Planes", Modifier.align(Alignment.TopStart).padding(start = 58.dp, top = 24.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = headerPalette.accent)
                FilledIconButton(onClick = onCreate, modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    DomesticIcon(DomesticIcons.Add, "Nuevo plan")
                }
            }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        loadError?.let { message -> item { Column(Modifier.fillMaxWidth()) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text("Reintentar") } } } }
        summariesError?.let { message -> item { Column(Modifier.fillMaxWidth()) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text("Reintentar") } } } }
        householdError?.let { message -> item { Column(Modifier.fillMaxWidth()) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text("Reintentar participantes") } } } }
        if (loaded && loadError == null && plans.isEmpty()) item {
            Text("Todavía no hay planes. Pulsa + para crear uno.", Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (todayPlans.isNotEmpty()) item { SectionTitle("Hoy", palette) }
        items(todayPlans, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], viewModel, colorTheme, palette, onClick = { onOpen(plan) }) }
        if (upcoming.isNotEmpty()) item { SectionTitle("Próximos", palette) }
        items(upcoming, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], viewModel, colorTheme, palette, onClick = { onOpen(plan) }) }
        if (completed.isNotEmpty()) item { SectionTitle("Realizados", palette) }
        items(completed, key = { it.id }) { plan -> PlanCard(plan, people, activitySummaries[plan.id], viewModel, colorTheme, palette, compact = true, onClick = { onOpen(plan) }) }
    }
}

@Composable
private fun PlanCard(
    plan: PlanItem,
    people: List<com.majyd.casa.data.model.Person>,
    summary: com.majyd.casa.data.model.PlanActivitySummary?,
    viewModel: PlansViewModel,
    colorTheme: ColorTheme,
    palette: HomePalette,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val start = relevantStart(plan, mapOfNotNull(plan.id, summary))
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (compact && plan.coverAttachmentId != null) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LocalTripCoverImage(plan.coverAttachmentId, viewModel, plan.coverCropScale, plan.coverCropOffsetX, plan.coverCropOffsetY, Modifier.size(76.dp), fallbackRes = themedHeader(colorTheme))
                    PlanCardText(plan, people, summary, start, palette, Modifier.weight(1f))
                }
            } else {
                if (!compact && plan.coverAttachmentId != null) LocalTripCoverImage(plan.coverAttachmentId, viewModel, plan.coverCropScale, plan.coverCropOffsetX, plan.coverCropOffsetY, Modifier.fillMaxWidth().height(104.dp), fallbackRes = themedHeader(colorTheme))
                PlanCardText(plan, people, summary, start, palette, Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
private fun PlanCardText(
    plan: PlanItem,
    people: List<com.majyd.casa.data.model.Person>,
    summary: com.majyd.casa.data.model.PlanActivitySummary?,
    start: Int?,
    palette: HomePalette,
    modifier: Modifier,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = palette.onSurface)
            Text(LocalDate.ofEpochDay(plan.dateEpochDay).format(formatter), color = palette.onSurface.copy(alpha = 0.76f))
            val names = people.filter { it.id in plan.participantIds }.joinToString { it.name }
            if (names.isNotBlank()) Text(names, color = palette.onSurface.copy(alpha = 0.76f))
            val detail = buildList {
                if (summary != null && summary.count > 0) add("${summary.count} actividades")
                if (start != null) add("${if (plan.departureMinutes != null) "Salida" else "Inicio de actividades"} ${TripTimeRules.format(start)}")
            }.joinToString(" · ")
            if (detail.isNotEmpty()) Text(detail, color = palette.onSurface.copy(alpha = 0.76f))
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PlanFormScreen(
    plan: PlanItem?,
    viewModel: PlansViewModel,
    people: List<com.majyd.casa.data.model.Person>,
    saving: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onCancel: () -> Unit,
    onSave: (String, Long, Set<String>, Int?, Boolean, String?, String?, Float, Float, Float) -> Unit,
    routeError: String?,
    colorTheme: ColorTheme,
) {
    var name by rememberSaveable(plan?.id) { mutableStateOf(plan?.name.orEmpty()) }
    var date by rememberSaveable(plan?.id) { mutableLongStateOf(plan?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var participants by rememberSaveable(plan?.id) { mutableStateOf(plan?.participantIds.orEmpty()) }
    var departureHour by rememberSaveable(plan?.id) { mutableStateOf(plan?.departureMinutes?.let { "%02d".format(it / 60) }.orEmpty()) }
    var departureMinute by rememberSaveable(plan?.id) { mutableStateOf(plan?.departureMinutes?.let { "%02d".format(it % 60) }.orEmpty()) }
    var agenda by rememberSaveable(plan?.id) { mutableStateOf(plan?.showInAgenda ?: true) }
    var pendingCoverDraftId by rememberSaveable(plan?.id) { mutableStateOf<String?>(null) }
    var coverId by rememberSaveable(plan?.id) { mutableStateOf(plan?.coverAttachmentId) }
    var cropScale by rememberSaveable(plan?.id) { androidx.compose.runtime.mutableFloatStateOf(plan?.coverCropScale ?: 1f) }
    var cropOffsetX by rememberSaveable(plan?.id) { androidx.compose.runtime.mutableFloatStateOf(plan?.coverCropOffsetX ?: 0f) }
    var cropOffsetY by rememberSaveable(plan?.id) { androidx.compose.runtime.mutableFloatStateOf(plan?.coverCropOffsetY ?: 0f) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropSourceId by remember { mutableStateOf<String?>(null) }
    var cropSourceIsDraft by remember { mutableStateOf(false) }
    var cropSourceUsesCurrentTransform by remember { mutableStateOf(false) }
    var coverProcessing by remember { mutableStateOf(false) }
    var coverError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            coverProcessing = true
            var createdDraftId: String? = null
            try {
                val bitmap = decodeTripCover(context, uri)
                val bytes = try { encodeTripCoverSource(bitmap) } finally { bitmap.recycle() }
                val draftId = viewModel.persistTripCoverDraft(bytes)
                createdDraftId = draftId
                cropBitmap = decodeTripCover(context, viewModel.localTripCoverDraftUri(draftId) ?: error("El borrador de fotografía no está disponible."))
                cropSourceId = draftId
                cropSourceIsDraft = true
                cropSourceUsesCurrentTransform = false
                coverError = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                createdDraftId?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { runCatching { viewModel.discardTripCoverDraftNow(it) } } }
                throw cancelled
            } catch (failure: Exception) {
                createdDraftId?.let { runCatching { viewModel.discardTripCoverDraftNow(it) } }
                coverError = failure.message ?: "No se pudo preparar la fotografía."
            } finally { coverProcessing = false }
        }
    }
    fun openCrop(sourceId: String, isDraft: Boolean, useCurrentTransform: Boolean) {
        scope.launch {
            coverProcessing = true
            try {
                val uri = if (isDraft) viewModel.localTripCoverDraftUri(sourceId) else viewModel.localAttachmentUri(sourceId)
                cropBitmap = decodeTripCover(context, uri ?: error("La fotografía no está disponible en este dispositivo."))
                cropSourceId = sourceId
                cropSourceIsDraft = isDraft
                cropSourceUsesCurrentTransform = useCurrentTransform
                coverError = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                coverError = failure.message ?: "No se pudo abrir la fotografía."
            } finally { coverProcessing = false }
        }
    }
    fun cancelForm() {
        if (saving) return
        val draft = pendingCoverDraftId
        scope.launch { draft?.let { runCatching { viewModel.discardTripCoverDraftNow(it) } }; onCancel() }
    }
    BackHandler(enabled = !saving) { cancelForm() }
    var datePicker by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val timeError = TripTimeRules.validationMessage(departureHour, departureMinute)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), horizontalAlignment = Alignment.CenterHorizontally) {
        PlansFormHeader(if (plan == null) "Nuevo plan" else "Editar plan", ::cancelForm)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxSize().widthIn(max = 680.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            OutlinedTextField(name, { name = it; localError = null; onClearError() }, modifier = Modifier.fillMaxWidth(), label = { Text("Nombre del plan") }, singleLine = true, isError = localError != null, shape = RoundedCornerShape(16.dp))
            if (pendingCoverDraftId != null || coverId != null) {
                LocalTripCoverImage(pendingCoverDraftId ?: coverId ?: "", viewModel, cropScale, cropOffsetX, cropOffsetY, Modifier.fillMaxWidth().height(116.dp), fallbackRes = themedHeader(colorTheme), isDraft = pendingCoverDraftId != null)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { (pendingCoverDraftId ?: coverId)?.let { openCrop(it, pendingCoverDraftId != null, true) } }, enabled = !saving && !coverProcessing) { DomesticIcon(DomesticIcons.Edit, "Ajustar encuadre"); Text("Ajustar") }
                    TextButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !saving && !coverProcessing) { DomesticIcon(DomesticIcons.AttachImage, "Cambiar fotografía"); Text("Cambiar") }
                    TextButton(onClick = {
                        pendingCoverDraftId?.let(viewModel::discardTripCoverDraft)
                        pendingCoverDraftId = null
                        coverId = null
                        cropScale = 1f
                        cropOffsetX = 0f
                        cropOffsetY = 0f
                        coverError = null
                    }, enabled = !saving && !coverProcessing) { DomesticIcon(DomesticIcons.Delete, "Quitar fotografía", tint = MaterialTheme.colorScheme.error); Text("Quitar") }
                }
            } else {
                OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !saving && !coverProcessing, modifier = Modifier.fillMaxWidth()) {
                    DomesticIcon(DomesticIcons.AttachImage, null); Text(if (coverProcessing) "Preparando fotografía…" else "Agregar foto")
                }
            }
            coverError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Surface(
                onClick = { datePicker = true },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DomesticIcon(DomesticIcons.Calendar, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Fecha", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val locale = Locale("es", "ES")
                        val dateLabel = LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
                        Text(dateLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    DomesticIcon(DomesticIcons.Expand, "Cambiar fecha", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TripTimeInput("Hora de salida (opcional)", departureHour, departureMinute, { departureHour = it; onClearError() }, { departureMinute = it; onClearError() }, testPrefix = "plan-departure", errorMessage = timeError, compactFields = true)
                }
            }
            if (people.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Participantes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            people.forEach { person ->
                                FilterChip(
                                    selected = person.id in participants,
                                    onClick = { participants = if (person.id in participants) participants - person.id else participants + person.id },
                                    label = { Text(person.name) },
                                )
                            }
                        }
                    }
                }
            }
            if (plan?.participantIds?.any { id -> people.none { it.id == id } } == true) {
                Text("Hay participantes guardados que ya no están disponibles. Se conservarán si no los modificas.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar en Agenda", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(agenda, { agenda = it })
                }
            }
            (localError ?: routeError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))
            }
        }
        PlansFormActions(
            cancelEnabled = !saving,
            saveEnabled = !saving && !coverProcessing,
            saving = saving,
            saveLabel = "Guardar",
            onCancel = ::cancelForm,
            onSave = {
                val normalized = name.trim()
                val minutes = TripTimeRules.toMinutes(departureHour, departureMinute)
                localError = when {
                    normalized.isEmpty() -> "Escribe el nombre del plan."
                    normalized.length > 120 -> "El nombre no puede superar 120 caracteres."
                    timeError != null -> timeError
                    else -> null
                }
                if (localError == null) onSave(normalized, date, participants, minutes, agenda, coverId, pendingCoverDraftId, cropScale, cropOffsetX, cropOffsetY)
            },
        )
    }
    if (datePicker) DomesticDatePickerDialog(date, onDateSelected = { date = it; datePicker = false }, onDismiss = { datePicker = false })
    cropBitmap?.let { bitmap ->
        TripCoverCropDialog(
            sessionKey = cropSourceId.orEmpty(),
            bitmap = bitmap,
            initialScale = if (cropSourceUsesCurrentTransform) cropScale else 1f,
            initialOffsetX = if (cropSourceUsesCurrentTransform) cropOffsetX else 0f,
            initialOffsetY = if (cropSourceUsesCurrentTransform) cropOffsetY else 0f,
            onAccept = { crop ->
                val sourceId = cropSourceId
                if (sourceId != null) {
                    val priorDraftId = pendingCoverDraftId
                    if (cropSourceIsDraft) pendingCoverDraftId = sourceId
                    cropScale = crop.scale
                    cropOffsetX = crop.offsetX
                    cropOffsetY = crop.offsetY
                    if (priorDraftId != null && priorDraftId != pendingCoverDraftId) viewModel.discardTripCoverDraft(priorDraftId)
                }
                cropBitmap = null
                cropSourceId = null
                cropSourceIsDraft = false
                cropSourceUsesCurrentTransform = false
                coverError = null
            },
            onDismiss = {
                val sourceId = cropSourceId
                if (cropSourceIsDraft && sourceId != null && sourceId != pendingCoverDraftId) viewModel.discardTripCoverDraft(sourceId)
                cropBitmap = null
                cropSourceId = null
                cropSourceIsDraft = false
                cropSourceUsesCurrentTransform = false
            },
        )
    }
}

@Composable
private fun PlanDetailScreen(
    plan: PlanItem,
    activities: kotlinx.coroutines.flow.StateFlow<ObservedData<List<PlanActivityItem>>>,
    preparation: kotlinx.coroutines.flow.StateFlow<ObservedData<List<PlanPreparationItem>>>,
    saving: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    onRetryOverview: () -> Unit,
    today: Long,
    minuteOfDay: Int,
    people: List<com.majyd.casa.data.model.Person>,
    householdLoading: Boolean,
    householdError: String?,
    viewModel: PlansViewModel,
    colorTheme: ColorTheme,
) {
    DisposableEffect(plan.id, viewModel) {
        onDispose { viewModel.releaseDetails(plan.id) }
    }
    val palette = homePalette(colorTheme, MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val observedActivities by activities.collectAsStateWithLifecycle()
    val observedPreparation by preparation.collectAsStateWithLifecycle()
    val activityItems = observedActivities.value
    val preparationItems = observedPreparation.value
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var deleteConfirmation by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<PlanActivityItem?>(null) }
    var activityEditorOpen by remember { mutableStateOf(false) }
    var viewingActivityId by remember { mutableStateOf<String?>(null) }
    var deletingActivity by remember { mutableStateOf<PlanActivityItem?>(null) }
    var editingTask by remember { mutableStateOf<PlanPreparationItem?>(null) }
    var taskEditorOpen by remember { mutableStateOf(false) }
    val activityConflict = editingActivity?.let { original ->
        val latest = activityItems?.firstOrNull { it.id == original.id }
        when {
            latest == null && activityItems != null -> "Esta actividad ya no está disponible. No se creará otra actividad al guardar."
            latest != null && latest.version != original.version -> "Esta actividad cambió en otro dispositivo. Cancela y vuelve a abrirla para revisar los cambios."
            else -> null
        }
    }
    val preparationConflict = editingTask?.let { original ->
        val latest = preparationItems?.firstOrNull { it.id == original.id }
        when {
            latest == null && preparationItems != null -> "Esta tarea ya no está disponible."
            latest != null && latest.version != original.version -> "Esta tarea cambió en otro dispositivo. Cancela y vuelve a abrirla."
            else -> null
        }
    }
    BackHandler(enabled = activityEditorOpen || taskEditorOpen || viewingActivityId != null || deleteConfirmation) {
        when {
            deleteConfirmation -> deleteConfirmation = false
            activityEditorOpen && !saving -> activityEditorOpen = false
            taskEditorOpen && !saving -> taskEditorOpen = false
            viewingActivityId != null -> viewingActivityId = null
        }
    }
    if (activityEditorOpen) {
        PlanActivityEditorScreen(
            original = editingActivity,
            saving = saving,
            error = activityConflict ?: error,
            onClearError = onClearError,
            onCancel = { if (!saving) activityEditorOpen = false },
            onSave = { original, title, type, start, end, location, latitude, longitude ->
                scope.launch {
                    if (viewModel.saveActivity(original, plan.id, title, type, start, end, location, latitude, longitude)) {
                        activityEditorOpen = false
                    }
                }
            },
        )
        return
    }
    if (viewingActivityId != null) {
        val viewed = activityItems?.firstOrNull { it.id == viewingActivityId }
        if (viewed != null) {
            ActivityDetailsForPlan(
                item = viewed,
                saving = saving,
                error = error,
                colorTheme = colorTheme,
                onBack = { viewingActivityId = null },
                onEdit = { editingActivity = viewed; activityEditorOpen = true },
                onDelete = { deletingActivity = viewed },
            )
            if (deletingActivity != null) AlertDialog(
                onDismissRequest = { deletingActivity = null },
                title = { Text("Eliminar actividad") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("¿Quieres eliminar esta actividad?"); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } } },
                confirmButton = { TextButton(enabled = !saving, onClick = { val item = deletingActivity; scope.launch { if (item != null && viewModel.removeActivity(item)) { viewingActivityId = null; deletingActivity = null } } }) { Text("Eliminar") } },
                dismissButton = { TextButton(enabled = !saving, onClick = { deletingActivity = null }) { Text("Cancelar") } },
            )
            return
        }
        viewingActivityId = null
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(24.dp))) {
                if (plan.coverAttachmentId != null) {
                    LocalTripCoverImage(plan.coverAttachmentId, viewModel, plan.coverCropScale, plan.coverCropOffsetX, plan.coverCropOffsetY, Modifier.fillMaxSize(), fallbackRes = themedHeader(colorTheme))
                } else {
                    Image(painterResource(themedHeader(colorTheme)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    shape = CircleShape,
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver a Planes", tint = palette.accent) }
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Row {
                        IconButton(onClick = onEdit, enabled = !saving) { DomesticIcon(DomesticIcons.Edit, "Editar plan", tint = palette.accent) }
                        IconButton(onClick = { deleteConfirmation = true }, enabled = !saving) { DomesticIcon(DomesticIcons.Delete, "Eliminar plan", tint = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(plan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = palette.onSurface)
                Text(LocalDate.ofEpochDay(plan.dateEpochDay).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale("es"))).replaceFirstChar { it.titlecase(Locale("es")) }, color = palette.onSurface.copy(alpha = 0.76f))
                val participantNames = plan.participantIds.mapNotNull { id -> people.firstOrNull { it.id == id }?.name }.distinct()
                if (participantNames.isNotEmpty()) {
                    Text(participantNames.joinToString(" · "), color = palette.onSurface.copy(alpha = 0.76f), style = MaterialTheme.typography.bodyMedium)
                }
                if (plan.participantIds.isNotEmpty() && !householdLoading && householdError == null) {
                    val missingCount = (plan.participantIds - people.map { it.id }.toSet()).size
                    if (missingCount > 0) Text("$missingCount participante(s) anterior(es)", color = palette.onSurface.copy(alpha = 0.76f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(key = "plan-primary-actions") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlanActionCard(
                    label = "Añadir preparación",
                    palette = palette,
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                    onClick = { editingTask = null; taskEditorOpen = true },
                )
                PlanActionCard(
                    label = "Añadir actividad",
                    palette = palette,
                    enabled = !saving,
                    modifier = Modifier.weight(1f),
                    onClick = { editingActivity = null; activityEditorOpen = true },
                )
            }
        }
        householdError?.let { message -> item { Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetryOverview, colors = ButtonDefaults.textButtonColors(contentColor = palette.accent)) { Text("Reintentar participantes") } } } }
        if (observedPreparation.loading && preparationItems == null) item { Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) } }
        observedPreparation.error?.let { message -> item { Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry, colors = ButtonDefaults.textButtonColors(contentColor = palette.accent)) { Text("Reintentar preparación") } } } }
        if (!preparationItems.isNullOrEmpty()) {
            item { SectionTitle("Preparación", palette) }
            itemsIndexed(preparationItems, key = { _, item -> item.id }) { index, item ->
                val first = index == 0
                val last = index == preparationItems.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 22.dp else 0.dp,
                    topEnd = if (first) 22.dp else 0.dp,
                    bottomStart = if (last) 22.dp else 0.dp,
                    bottomEnd = if (last) 22.dp else 0.dp,
                )
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).clip(shape).background(palette.surface)
                        .drawBehind {
                            val stroke = 1.dp.toPx()
                            drawLine(palette.border, Offset(0f, 0f), Offset(0f, size.height), stroke)
                            drawLine(palette.border, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                            if (first) drawLine(palette.border, Offset(0f, 0f), Offset(size.width, 0f), stroke)
                            if (last) drawLine(palette.border, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                            else drawLine(palette.border.copy(alpha = 0.5f), Offset(16.dp.toPx(), size.height), Offset(size.width - 16.dp.toPx(), size.height), stroke)
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = item.completed,
                        onCheckedChange = { scope.launch { viewModel.togglePreparation(item) } },
                        modifier = Modifier.size(48.dp),
                        enabled = !saving,
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            uncheckedColor = palette.border,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    Text(item.name, Modifier.weight(1f), color = palette.onSurface)
                    IconButton(onClick = { editingTask = item; taskEditorOpen = true }, enabled = !saving) {
                        DomesticIcon(DomesticIcons.Edit, "Editar tarea", tint = palette.accent)
                    }
                }
            }
        }
        item { SectionTitle("Itinerario", palette) }
        if (observedActivities.loading && activityItems == null) item { Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) } }
        observedActivities.error?.let { message -> item { Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry, colors = ButtonDefaults.textButtonColors(contentColor = palette.accent)) { Text("Reintentar itinerario") } } } }
        val ordered = PlanActivityRules.sort(activityItems.orEmpty())
        if (activityItems?.isEmpty() == true && plan.departureMinutes == null) item {
            Surface(shape = RoundedCornerShape(22.dp), color = palette.surface, border = BorderStroke(1.dp, palette.border)) {
                Text("Todavía no hay actividades", Modifier.fillMaxWidth().padding(14.dp), color = palette.onSurface.copy(alpha = 0.76f))
            }
        }
        if (ordered.isNotEmpty() || plan.departureMinutes != null) item {
            val focus = PlanActivityRules.focusForToday(ordered, plan.dateEpochDay, today, minuteOfDay)
            val focusId = focus.currentActivityId ?: focus.nextActivityId
            val entries = buildList {
                plan.departureMinutes?.let { add(com.majyd.casa.ui.components.ActivityTimelineEntry("departure-${plan.id}", "Salida", DomesticIcons.ChevronRight, TripTimeRules.format(it), null, null, false, interactive = false)) }
                ordered.forEach { activity ->
                    add(
                        com.majyd.casa.ui.components.ActivityTimelineEntry(
                            id = activity.id,
                            title = activity.name,
                            icon = activityTypeIcon(activity.type),
                            timeLabel = activity.startMinutes?.let(TripTimeRules::format),
                            supportingText = activity.endMinutes?.let { "Hasta ${TripTimeRules.format(it)}" },
                            location = activity.location.takeIf(String::isNotBlank),
                        ),
                    )
                }
            }
            com.majyd.casa.ui.components.ActivityTimeline(
                entries = entries,
                highlightedId = focusId,
                pastIds = emptySet(),
                onEntryClick = { entry -> if (entry.interactive) viewingActivityId = entry.id },
                onLocationClick = { entry -> openPlanLocation(context, ordered.firstOrNull { it.id == entry.id }) },
                reserveHighlightSpace = false,
                highlightedIconSize = 36.dp,
                highlightedLabel = if (focus.currentActivityId != null) "Actividad actual" else "Siguiente actividad",
                enabled = !saving,
                modifier = Modifier,
                colors = ActivityTimelineColors(
                    container = palette.surface,
                    containerBorder = palette.border,
                    connector = palette.accent.copy(alpha = 0.38f),
                    highlighted = palette.accent,
                    onHighlighted = MaterialTheme.colorScheme.onPrimary,
                    iconSurface = palette.accentSoft,
                    content = palette.onSurface,
                    supportingContent = palette.onSurface.copy(alpha = 0.76f),
                    accent = palette.accent,
                ),
            )
        }
        error?.let { message -> item { Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) } }
    }
    if (deleteConfirmation) AlertDialog(onDismissRequest = { if (!saving) deleteConfirmation = false }, title = { Text("Eliminar plan") }, text = { Text("Se eliminará este plan y dejará de mostrarse en Planes.") }, confirmButton = { TextButton(enabled = !saving, onClick = onDelete) { Text("Eliminar") } }, dismissButton = { TextButton(enabled = !saving, onClick = { deleteConfirmation = false }) { Text("Cancelar") } })
    if (taskEditorOpen) PreparationEditorDialog(editingTask, saving, preparationConflict ?: error, onClearError, onCancel = { if (!saving) taskEditorOpen = false }, onDelete = { item -> scope.launch { if (viewModel.removePreparation(item)) taskEditorOpen = false } }, onSave = { name -> scope.launch { if (viewModel.savePreparation(editingTask, plan.id, name)) taskEditorOpen = false } })
}

@Composable
private fun ActivityDetailsForPlan(
    item: PlanActivityItem,
    saving: Boolean,
    error: String?,
    colorTheme: ColorTheme,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val palette = homePalette(colorTheme, MaterialTheme.colorScheme.background.luminance() < 0.5f)
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ThemedIconAction(DomesticIcons.Back, "Volver", palette, enabled = true, onClick = onBack)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemedIconAction(DomesticIcons.Edit, "Editar actividad", palette, enabled = !saving, onClick = onEdit)
                ThemedIconAction(DomesticIcons.Delete, "Eliminar actividad", palette, enabled = !saving, destructive = true, onClick = onDelete)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).widthIn(max = 680.dp).align(Alignment.CenterHorizontally)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(shape = CircleShape, color = palette.accentSoft, border = BorderStroke(1.dp, palette.border)) {
                Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                    DomesticIcon(activityTypeIcon(item.type), null, Modifier.size(38.dp), tint = palette.accent)
                }
            }
            Text(item.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)

            val hasTime = item.startMinutes != null || item.endMinutes != null
            val hasLocation = item.location.isNotBlank()
            if (hasTime || hasLocation) {
                Surface(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (hasTime) {
                            ActivityInfoRow(
                                icon = DomesticIcons.ActivityClock,
                                label = "Horario",
                                value = when {
                                    item.startMinutes != null && item.endMinutes != null -> "${TripTimeRules.format(item.startMinutes)} – ${TripTimeRules.format(item.endMinutes)}"
                                    item.startMinutes != null -> TripTimeRules.format(item.startMinutes)
                                    else -> item.endMinutes?.let(TripTimeRules::format).orEmpty()
                                },
                                palette = palette,
                            )
                        }
                        if (hasTime && hasLocation) Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border.copy(alpha = 0.65f)))
                        if (hasLocation) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ActivityInfoRow(DomesticIcons.Location, "Ubicación", item.location, palette)
                                Surface(
                                    onClick = { openPlanLocation(context, item) },
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.accentSoft,
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                        DomesticIcon(DomesticIcons.Location, null, tint = palette.accent)
                                        Text("Abrir ubicación", Modifier.padding(start = 8.dp), color = palette.accent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun ActivityInfoRow(icon: DomesticIcons, label: String, value: String, palette: HomePalette) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        DomesticIcon(icon, null, Modifier.padding(top = 2.dp).size(22.dp), tint = palette.accent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = palette.onSurface.copy(alpha = 0.76f))
            Text(value, style = MaterialTheme.typography.bodyLarge, color = palette.onSurface)
        }
    }
}

@Composable
private fun ThemedIconAction(
    icon: DomesticIcons,
    label: String,
    palette: HomePalette,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else palette.accent
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Box(contentAlignment = Alignment.Center) { DomesticIcon(icon, label, tint = tint) }
    }
}

@Composable
private fun PlanActionCard(
    label: String,
    palette: HomePalette,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.accentSoft,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = palette.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

private fun openPlanLocation(context: android.content.Context, item: PlanActivityItem?) {
    item ?: return
    val label = item.location.trim()
    if (label.isEmpty()) return
    val uri = if (item.latitude != null && item.longitude != null) {
        android.net.Uri.parse("geo:${item.latitude},${item.longitude}?q=${android.net.Uri.encode(label)}")
    } else android.net.Uri.parse("geo:0,0?q=${android.net.Uri.encode(label)}")
    try {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No hay una aplicación de mapas disponible.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun PreparationEditorDialog(
    item: PlanPreparationItem?, saving: Boolean, error: String?, clearError: () -> Unit,
    onCancel: () -> Unit, onDelete: (PlanPreparationItem) -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) onCancel() },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(if (item == null) "Añadir preparación" else "Editar tarea", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it; localError = null; clearError() }, modifier = Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true, shape = RoundedCornerShape(16.dp), isError = localError != null && name.isBlank())
            (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        },
        confirmButton = {
            androidx.compose.material3.Button(
                enabled = !saving,
                onClick = { if (name.isBlank()) localError = "Escribe el nombre de la tarea." else onSave(name.trim()) },
                shape = RoundedCornerShape(14.dp),
            ) { Text(if (saving) "Guardando…" else "Guardar") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item != null) {
                    IconButton(enabled = !saving, onClick = { confirmDelete = true }) {
                        DomesticIcon(DomesticIcons.Delete, "Eliminar tarea", tint = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(enabled = !saving, onClick = onCancel) { Text("Cancelar") }
            }
        },
    )
    if (confirmDelete && item != null) AlertDialog(
        onDismissRequest = { if (!saving) confirmDelete = false },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Eliminar tarea", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = { Text("¿Quieres eliminar esta tarea de preparación?") },
        confirmButton = { androidx.compose.material3.Button(enabled = !saving, onClick = { onDelete(item); confirmDelete = false }, shape = RoundedCornerShape(14.dp)) { Text("Eliminar") } },
        dismissButton = { TextButton(enabled = !saving, onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun SectionTitle(value: String, palette: HomePalette) {
    Text(value, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = palette.onSurface)
}

private fun relevantStart(plan: PlanItem, summaries: Map<String, com.majyd.casa.data.model.PlanActivitySummary>): Int? =
    plan.departureMinutes ?: summaries[plan.id]?.firstStartMinutes

private fun mapOfNotNull(key: String, value: com.majyd.casa.data.model.PlanActivitySummary?): Map<String, com.majyd.casa.data.model.PlanActivitySummary> =
    if (value == null) emptyMap() else mapOf(key to value)

private fun themedHeader(theme: ColorTheme): Int = planHeaderResource(theme)

private fun planHeaderResource(theme: ColorTheme): Int = when (theme) {
    ColorTheme.PURPLE -> R.drawable.travel_header_purple
    ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    else -> R.drawable.travel_header_green
}
