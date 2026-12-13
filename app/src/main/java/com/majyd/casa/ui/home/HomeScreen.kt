package com.majyd.casa.ui.home

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.ui.navigation.AppDestination
import com.majyd.casa.ui.navigation.toDestination
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    preferences: AppPreferences,
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val summary by viewModel.state.collectAsStateWithLifecycle()
    var syncing by remember { mutableStateOf(false) }
    val orderedCards = remember(preferences.dashboardCards) {
        AppPreferences.normalizeDashboardCards(preferences.dashboardCards)
            .map { it.toDestination() }
            .distinct()
    }
    LaunchedEffect(summary.lastSyncAt) { syncing = false }
    LaunchedEffect(syncing) {
        if (syncing) {
            delay(15_000L)
            syncing = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HomeHeader(
            homeName = preferences.homeName,
            syncing = syncing,
            feedback = summary.syncError ?: summary.syncMessage,
            onSync = { syncing = true; viewModel.synchronizeNow() },
            onSettings = { onNavigate(AppDestination.Settings.route) },
        )
        TodayPanel(summary, onAgenda = { onNavigate(AppDestination.Calendar.route) }, onMenu = { onNavigate(AppDestination.WeeklyMenu.route) })
        PendingPanel(summary, onNavigate)
        if (!preferences.hideEconomyOnHome) {
            EconomyHomeCard(summary.economy, onClick = { onNavigate(AppDestination.Economy.route) })
        } else {
            CompactAccessCard(AppDestination.Economy, onClick = { onNavigate(AppDestination.Economy.route) })
        }
        Text("Funciones del hogar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        val functionCards = orderedCards.filterNot {
            it == AppDestination.Shopping || it == AppDestination.Tasks || it == AppDestination.Calendar || it == AppDestination.Economy
        }
        FunctionGrid(functionCards, onNavigate)
    }
}

@Composable
private fun HomeHeader(homeName: String, syncing: Boolean, feedback: String?, onSync: () -> Unit, onSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Home, contentDescription = "Hogar", tint = MaterialTheme.colorScheme.primary)
            Text(homeName, Modifier.weight(1f).padding(start = 9.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = onSync, enabled = !syncing) {
                val rotation = if (syncing) {
                    rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "rotation").value
                } else 0f
                Icon(Icons.Filled.Sync, contentDescription = if (syncing) "Sincronizando" else "Sincronizar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp).rotate(rotation))
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ajustes", tint = MaterialTheme.colorScheme.primary) }
        }
        if (feedback != null) {
            Text(feedback, Modifier.fillMaxWidth().padding(start = 48.dp, end = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun TodayPanel(summary: HomeSummaryState, onAgenda: () -> Unit, onMenu: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Hoy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(summary.today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale("es", "ES"))), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = onAgenda) { Icon(Icons.Filled.CalendarMonth, contentDescription = "Abrir agenda") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MealCard("Comida", summary.lunch, onMenu, Modifier.weight(1f))
                MealCard("Cena", summary.dinner, onMenu, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MealCard(label: String, meal: HomeMenuSlot?, onClick: () -> Unit, modifier: Modifier) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.RestaurantMenu, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            meal?.imageBase64?.let { encoded ->
                decodeImage(encoded)?.let { image -> Image(image.asImageBitmap(), meal.title, Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
            }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(meal?.title ?: "Sin planificar", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PendingPanel(summary: HomeSummaryState, onNavigate: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PendingCard("Compra", summary.pendingShopping, Icons.Filled.ShoppingCart, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onNavigate(AppDestination.Shopping.route) }
        PendingCard("Tareas", summary.pendingTasks, Icons.Filled.TaskAlt, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { onNavigate(AppDestination.Tasks.route) }
        PendingCard("Agenda", summary.upcomingEvents, Icons.Filled.CalendarMonth, MaterialTheme.colorScheme.secondary, Modifier.weight(1f)) { onNavigate(AppDestination.Calendar.route) }
    }
}

@Composable
private fun PendingCard(title: String, count: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.13f)), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = title, tint = tint)
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun EconomyHomeCard(economy: HomeEconomyState, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Economía", tint = MaterialTheme.colorScheme.primary)
                Text("Economía del mes", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MoneyLabel("Gastos", economy.expenseCents, MaterialTheme.colorScheme.error)
                MoneyLabel("Balance", economy.balanceCents, MaterialTheme.colorScheme.primary)
                MoneyLabel("Objetivo", economy.targetCents, MaterialTheme.colorScheme.secondary)
            }
            val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            val progressColor = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))) {
                val scale = if (economy.targetCents > 0) (economy.balanceCents.toFloat() / economy.targetCents).coerceIn(0f, 1f) else 0f
                drawRoundRect(trackColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawRoundRect(progressColor, size = androidx.compose.ui.geometry.Size(size.width * scale, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
            }
        }
    }
}

@Composable
private fun MoneyLabel(label: String, cents: Long, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(formatEuro(cents), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
    }
}

@Composable
private fun CompactAccessCard(destination: AppDestination, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(destination.icon, contentDescription = destination.title, tint = MaterialTheme.colorScheme.primary)
            Text("Abrir ${destination.title}", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FunctionGrid(destinations: List<AppDestination>, onNavigate: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 520.dp) 3 else if (maxWidth >= 340.dp) 2 else 1
        destinations.chunked(columns).forEach { rowDestinations ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                rowDestinations.forEach { destination ->
                    FunctionCard(destination, Modifier.weight(1f), onClick = { onNavigate(destination.route) })
                }
                repeat(columns - rowDestinations.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun FunctionCard(destination: AppDestination, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.aspectRatio(1.45f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(destination.icon, contentDescription = destination.title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(destination.title, Modifier.padding(top = 6.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun formatEuro(cents: Long): String = NumberFormat.getCurrencyInstance(Locale("es", "ES")).format(cents / 100.0)

private fun decodeImage(value: String) = runCatching {
    val bytes = Base64.decode(value, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
