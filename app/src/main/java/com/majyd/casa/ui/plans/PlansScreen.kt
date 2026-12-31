package com.majyd.casa.ui.plans

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.R
import com.majyd.casa.data.model.PlanActivityItem
import com.majyd.casa.data.model.PlanItem
import com.majyd.casa.data.model.PlanPreparationItem
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.ui.components.DomesticDatePickerDialog
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PlansScreen(preferences: AppPreferences, onBack: () -> Unit, viewModel: PlansViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<PlanItem?>(null) }
    var editor by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var departure by remember { mutableStateOf("") }
    var agenda by remember { mutableStateOf(true) }
    var participants by remember { mutableStateOf(emptySet<String>()) }
    var datePicker by remember { mutableStateOf(false) }
    var quickText by remember { mutableStateOf("") }
    var activityEditor by remember { mutableStateOf(false) }
    var prepEditor by remember { mutableStateOf(false) }
    val theme = MaterialTheme.colorScheme
    val header = when (preferences.colorTheme) { ColorTheme.PURPLE -> R.drawable.travel_header_purple; ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar; else -> R.drawable.travel_header_green }
    fun beginEdit(plan: PlanItem?) { selected = plan; title = plan?.name.orEmpty(); date = plan?.dateEpochDay ?: LocalDate.now().toEpochDay(); departure = plan?.departureMinutes?.let { "%02d:%02d".format(it/60,it%60) }.orEmpty(); agenda = plan?.showInAgenda ?: true; participants = plan?.participantIds.orEmpty(); editor = true }
    val today = LocalDate.now().toEpochDay()
    val todayPlans = state.plans.filter { it.dateEpochDay == today }.sortedWith(compareBy<PlanItem> { it.departureMinutes ?: Int.MAX_VALUE }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
    val upcoming = state.plans.filter { it.dateEpochDay > today }.sortedWith(compareBy<PlanItem> { it.dateEpochDay }.thenBy { it.departureMinutes ?: Int.MAX_VALUE }.thenBy { it.id })
    val completed = state.plans.filter { it.dateEpochDay < today }.sortedWith(compareByDescending<PlanItem> { it.dateEpochDay }.thenBy { it.id })
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) { DomesticIcon(DomesticIcons.Back, "Volver", tint = Color.White) }
            Text("Planes", Modifier.align(Alignment.TopStart).padding(start = 58.dp, top = 24.dp), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
            FilledIconButton(onClick = { beginEdit(null) }, modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) { DomesticIcon(DomesticIcons.Add, "Nuevo plan") }
        }
        if (selected == null) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.plans.isEmpty()) item { Text("Todavía no hay planes. Pulsa + para crear uno.", color = theme.onSurfaceVariant, modifier = Modifier.padding(vertical = 18.dp)) }
                if (todayPlans.isNotEmpty()) item { SectionTitle("Hoy") }
                items(todayPlans, key = { it.id }) { PlanCard(it, state, viewModel, onClick = { selected = it }) }
                if (upcoming.isNotEmpty()) item { SectionTitle("Próximos") }
                items(upcoming, key = { it.id }) { PlanCard(it, state, viewModel, onClick = { selected = it }) }
                if (completed.isNotEmpty()) item { SectionTitle("Realizados") }
                items(completed, key = { it.id }) { PlanCard(it, state, viewModel, onClick = { selected = it }) }
            }
        } else {
            val plan = state.plans.firstOrNull { it.id == selected?.id }
            if (plan == null) { selected = null } else {
                val activities by viewModelActivities(viewModel, plan.id)
                val preparation by viewModelPreparation(viewModel, plan.id)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { beginEdit(plan) }) { DomesticIcon(DomesticIcons.Edit, "Editar plan") }
                    IconButton(onClick = { delete = true }) { DomesticIcon(DomesticIcons.Delete, "Eliminar plan", tint = theme.error) }
                }
                Text(LocalDate.ofEpochDay(plan.dateEpochDay).format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy", Locale("es"))).replaceFirstChar { it.titlecase(Locale("es")) }, Modifier.padding(horizontal = 16.dp), color = theme.onSurfaceVariant)
                if (plan.participantIds.isNotEmpty()) Text(state.household.people.filter { it.id in plan.participantIds }.joinToString { it.name }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = theme.onSurfaceVariant)
                if (preparation.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) { Text("Preparación", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); TextButton(onClick = { quickText = ""; prepEditor = true }) { Text("Añadir") } }
                    preparation.forEach { PrepRow(it, { viewModel.togglePreparation(it) }, { viewModel.removePreparation(it.id) }) }
                } else TextButton(onClick = { quickText = ""; prepEditor = true }, Modifier.padding(start = 8.dp, top = 8.dp)) { Text("Añadir preparación") }
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) { Text("Itinerario", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); TextButton(onClick = { quickText = ""; activityEditor = true }) { DomesticIcon(DomesticIcons.Add, null); Text("Añadir actividad") } }
                if (plan.departureMinutes != null) Text("${"%02d:%02d".format(plan.departureMinutes/60,plan.departureMinutes%60)}  ·  Salida", Modifier.padding(start = 22.dp, top = 5.dp), color = theme.primary, fontWeight = FontWeight.Bold)
                if (activities.isEmpty()) Text("Todavía no hay actividades", Modifier.padding(22.dp), color = theme.onSurfaceVariant)
                activities.forEach { ActivityRow(it, { viewModel.toggleActivity(it) }, { viewModel.removeActivity(it.id) }) }
            }
        }
    }
    if (editor) AlertDialog(onDismissRequest = { editor = false }, title = { Text(if (selected == null) "Nuevo plan" else "Editar plan") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Nombre del plan") }, singleLine = true)
            OutlinedButton(onClick = { datePicker = true }) { Text(LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
            OutlinedTextField(departure, { departure = it.take(5) }, label = { Text("Hora de salida (opcional)") }, singleLine = true)
            Text("Participantes", style = MaterialTheme.typography.labelLarge)
            state.household.people.forEach { person -> Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(person.id in participants, { participants = if (person.id in participants) participants - person.id else participants + person.id }); Text(person.name) } }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(agenda, { agenda = it }); Text("Mostrar en Agenda") }
        }
    }, confirmButton = { TextButton(onClick = { val mins = departure.takeIf { it.isNotBlank() }?.let { runCatching { val p=it.split(':'); p[0].toInt()*60+p[1].toInt() }.getOrNull() }; viewModel.save(selected,title,date,participants,mins,agenda) { editor=false } }) { Text("Guardar") } }, dismissButton = { TextButton(onClick = { editor = false }) { Text("Cancelar") } })
    if (datePicker) DomesticDatePickerDialog(date, onDateSelected = { date = it; datePicker = false }, onDismiss = { datePicker = false })
    if (activityEditor) QuickNameDialog("Nueva actividad", "Nombre", quickText, { quickText=it }, { if (quickText.isNotBlank()) viewModel.addActivity(selected!!.id,quickText,null,null); activityEditor=false }, { activityEditor=false })
    if (prepEditor) QuickNameDialog("Añadir preparación", "Tarea", quickText, { quickText=it }, { if (quickText.isNotBlank()) viewModel.addPreparation(selected!!.id,quickText); prepEditor=false }, { prepEditor=false })
    if (delete && selected != null) AlertDialog(onDismissRequest = { delete=false }, title = { Text("Eliminar plan") }, text = { Text("Se eliminará el plan. ¿Continuar?") }, confirmButton = { TextButton(onClick = { viewModel.delete(selected!!.id) { selected=null }; delete=false }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { delete=false }) { Text("Cancelar") } })
}

@Composable private fun SectionTitle(text: String) { Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold) }
@Composable private fun PlanCard(plan: PlanItem, state: PlansState, viewModel: PlansViewModel, onClick: () -> Unit) {
    val activities by viewModelActivities(viewModel, plan.id)
    val date = LocalDate.ofEpochDay(plan.dateEpochDay).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) { Text(plan.name, fontWeight = FontWeight.Bold); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(date, color = MaterialTheme.colorScheme.onSurfaceVariant); val people=state.household.people.filter { it.id in plan.participantIds }; Text(buildList { if (people.isNotEmpty()) add(people.joinToString { it.name }); if (activities.isNotEmpty()) add("${activities.size} actividades"); if (plan.departureMinutes!=null) add("Salida %02d:%02d".format(plan.departureMinutes/60,plan.departureMinutes%60)) }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}
@Composable private fun PrepRow(item: PlanPreparationItem, toggle: () -> Unit, remove: () -> Unit) { Row(Modifier.fillMaxWidth().padding(horizontal=14.dp), verticalAlignment=Alignment.CenterVertically) { Checkbox(item.completed,toggle); Text(item.name,Modifier.weight(1f)); IconButton(onClick=remove) { DomesticIcon(DomesticIcons.Delete,"Eliminar preparación") } } }
@Composable private fun ActivityRow(item: PlanActivityItem, toggle: () -> Unit, remove: () -> Unit) { Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=3.dp), verticalAlignment=Alignment.CenterVertically) { Checkbox(item.completed,toggle); Column(Modifier.weight(1f)) { Text(item.startMinutes?.let { "%02d:%02d".format(it/60,it%60) } ?: "Sin hora", color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold); Text(item.name,fontWeight=FontWeight.SemiBold); if(item.location.isNotBlank()) Text(item.location,color=MaterialTheme.colorScheme.onSurfaceVariant) }; IconButton(onClick=remove) { DomesticIcon(DomesticIcons.Delete,"Eliminar actividad") } } }
@Composable private fun QuickNameDialog(title:String,label:String,value:String,onChange:(String)->Unit,onSave:()->Unit,onCancel:()->Unit) { AlertDialog(onDismissRequest=onCancel,title={Text(title)},text={OutlinedTextField(value,onChange,label={Text(label)},singleLine=true)},confirmButton={TextButton(onClick=onSave){Text("Guardar")}},dismissButton={TextButton(onClick=onCancel){Text("Cancelar")}}) }

@Composable private fun viewModelActivities(vm: PlansViewModel, id: String): State<List<PlanActivityItem>> = produceState(emptyList(), vm, id) { vm.activities(id).collect { value = it } }
@Composable private fun viewModelPreparation(vm: PlansViewModel, id: String): State<List<PlanPreparationItem>> = produceState(emptyList(), vm, id) { vm.preparation(id).collect { value = it } }
