package com.majyd.casa.ui.trips

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import com.majyd.casa.R
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.TripInProgressPresentationSettings
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons

@Composable
internal fun TripInProgressSettingsScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onUpdate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = preferences.tripInProgressPresentation
    val header = when (preferences.colorTheme) {
        ColorTheme.GREEN -> R.drawable.travel_header_green
        ColorTheme.PURPLE -> R.drawable.travel_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.travel_header_ultramar
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp))) {
            Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
                Column(Modifier.weight(1f)) {
                    Text("Configuración", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Viajes en curso", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        InformationSettingsGroup(settings, onUpdate)
        ActivitySettingsGroup(settings, onUpdate)
        NavigationSettingsGroup(settings, onUpdate)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { onUpdate("reset") }) {
                Text("Restablecer configuración")
            }
        }
    }
}

@Composable
private fun InformationSettingsGroup(settings: TripInProgressPresentationSettings, onUpdate: (String) -> Unit) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("Información del viaje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 5.dp))
            SettingToggle("Mostrar día actual del viaje", settings.showCurrentDay) { onUpdate("showCurrentDay") }
            SettingToggle("Mostrar barra de progreso de días", settings.showTemporalProgress) { onUpdate("showTemporalProgress") }
            SettingToggle("Mostrar días restantes", settings.showDaysRemaining) { onUpdate("showDaysRemaining") }
        }
    }
}

@Composable
private fun ActivitySettingsGroup(settings: TripInProgressPresentationSettings, onUpdate: (String) -> Unit) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("Actividades", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 5.dp))
            SettingToggle("Mostrar tarjeta de actividad en curso", settings.showCurrentActivityCard) { onUpdate("showCurrentActivityCard") }
            SettingToggle("Mostrar tarjeta de próxima actividad", settings.showNextActivityCard) { onUpdate("showNextActivityCard") }
            SettingToggle("Resaltar actividad actual o próxima", settings.highlightCurrentOrNext) { onUpdate("highlightCurrentOrNext") }
            SettingToggle("Mostrar casillas de actividad realizada", settings.showCompletionCheckboxes) { onUpdate("showCompletionCheckboxes") }
            SettingToggle("Mostrar contador de actividades realizadas", settings.showActivityCompletionCount) { onUpdate("showActivityCompletionCount") }
            SettingToggle("Mostrar ubicaciones en la línea temporal", settings.showTimelineLocations) { onUpdate("showTimelineLocations") }
        }
    }
}

@Composable
private fun NavigationSettingsGroup(settings: TripInProgressPresentationSettings, onUpdate: (String) -> Unit) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("Navegación", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 5.dp))
            SettingToggle("Mostrar acceso al itinerario completo", settings.showFullItineraryAccess) { onUpdate("showFullItineraryAccess") }
            SettingToggle("Mostrar panel de accesos rápidos", settings.showQuickAccessPanel) { onUpdate("showQuickAccessPanel") }
            if (settings.showQuickAccessPanel) {
                QuickAccessOption("Reservas", "reservations", settings, onUpdate)
                QuickAccessOption("Alojamiento", "accommodation", settings, onUpdate)
                QuickAccessOption("Costes", "costs", settings, onUpdate)
                QuickAccessOption("Preparación", "preparation", settings, onUpdate)
                QuickAccessOption("Equipaje", "luggage", settings, onUpdate)
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.testTag("trip-settings-$label").toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            ),
        )
    }
}

@Composable
private fun QuickAccessOption(
    label: String,
    key: String,
    settings: TripInProgressPresentationSettings,
    onUpdate: (String) -> Unit,
) {
    SettingToggle(label, key in settings.quickAccess) {
        onUpdate("quick:$key")
    }
}
