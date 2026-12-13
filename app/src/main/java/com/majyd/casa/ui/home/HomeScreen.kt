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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.majyd.casa.data.model.AppPreferences
import com.majyd.casa.data.model.ColorTheme
import com.majyd.casa.data.model.EconomyCalculations
import com.majyd.casa.R
import com.majyd.casa.ui.navigation.AppDestination
import com.majyd.casa.ui.navigation.toDestination
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

private data class HomePalette(
    val background: Color,
    val surface: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentMuted: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val border: Color,
    val onSurface: Color,
)

private fun homePalette(theme: ColorTheme, dark: Boolean): HomePalette = when (theme) {
    ColorTheme.GREEN -> if (dark) HomePalette(
        background = Color(0xFF121A15), surface = Color(0xFF1B241E), accent = Color(0xFFA8D5AE),
        accentSoft = Color(0xFF29402E), accentMuted = Color(0xFF35563C), secondary = Color(0xFFB9E0BE),
        secondarySoft = Color(0xFF304935), border = Color(0xFF587B5E), onSurface = Color(0xFFF0F7F1),
    ) else HomePalette(
        background = Color(0xFFF0F6EF), surface = Color(0xFFFCFAF6), accent = Color(0xFF35643C),
        accentSoft = Color(0xFFE1F0E2), accentMuted = Color(0xFFD5E7D7), secondary = Color(0xFF5C8F61),
        secondarySoft = Color(0xFFDCEBDD), border = Color(0xFF9ABB9D), onSurface = Color(0xFF1B241E),
    )
    ColorTheme.PURPLE -> if (dark) HomePalette(
        background = Color(0xFF19151D), surface = Color(0xFF241E2B), accent = Color(0xFFD1B9EA),
        accentSoft = Color(0xFF3C304A), accentMuted = Color(0xFF514064), secondary = Color(0xFFD6BCEB),
        secondarySoft = Color(0xFF3E304D), border = Color(0xFF80669B), onSurface = Color(0xFFF8F1FC),
    ) else HomePalette(
        background = Color(0xFFF5F0FA), surface = Color(0xFFFCFAF6), accent = Color(0xFF68518D),
        accentSoft = Color(0xFFE9E2F3), accentMuted = Color(0xFFE1D6EF), secondary = Color(0xFF8A6BB0),
        secondarySoft = Color(0xFFEEE6F7), border = Color(0xFFB8A7D0), onSurface = Color(0xFF241E2B),
    )
    ColorTheme.ULTRAMAR -> if (dark) HomePalette(
        background = Color(0xFF121A24), surface = Color(0xFF1B2633), accent = Color(0xFFAECBF0),
        accentSoft = Color(0xFF263B52), accentMuted = Color(0xFF345473), secondary = Color(0xFFB8D3F2),
        secondarySoft = Color(0xFF293B52), border = Color(0xFF5C83AB), onSurface = Color(0xFFF0F6FF),
    ) else HomePalette(
        background = Color(0xFFF0F5FB), surface = Color(0xFFFCFAF6), accent = Color(0xFF315D8C),
        accentSoft = Color(0xFFDDEAF6), accentMuted = Color(0xFFD2E1F1), secondary = Color(0xFF4770A1),
        secondarySoft = Color(0xFFE1EBF7), border = Color(0xFF96B5D3), onSurface = Color(0xFF172333),
    )
}

@Composable
fun HomeScreen(
    preferences: AppPreferences,
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val summary by viewModel.state.collectAsStateWithLifecycle()
    val palette = homePalette(preferences.colorTheme, MaterialTheme.colorScheme.background.luminance() < 0.5f)
    var syncing by remember { mutableStateOf(false) }
    var syncRequested by remember { mutableStateOf(false) }
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var observedSyncAt by remember { mutableStateOf(summary.lastSyncAt) }
    val orderedCards = remember(preferences.dashboardCards) {
        AppPreferences.normalizeDashboardCards(preferences.dashboardCards)
            .map { it.toDestination() }
            .distinct()
    }
    LaunchedEffect(summary.lastSyncAt) {
        val changed = summary.lastSyncAt != observedSyncAt
        observedSyncAt = summary.lastSyncAt
        if (syncRequested && changed) {
            syncing = false
            syncRequested = false
            syncFeedback = summary.syncError ?: summary.syncMessage ?: "Sincronización completada"
            delay(4_000L)
            syncFeedback = null
        }
    }
    LaunchedEffect(syncing) {
        if (syncing) {
            delay(15_000L)
            if (syncing) {
                syncing = false
                if (syncRequested) {
                    syncRequested = false
                    syncFeedback = summary.syncError ?: summary.syncMessage ?: "Sincronización finalizada"
                    delay(4_000L)
                    syncFeedback = null
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HomeHeader(
            homeName = preferences.homeName,
            theme = preferences.colorTheme,
            palette = palette,
            syncing = syncing,
            feedback = syncFeedback,
            onSync = { syncRequested = true; syncFeedback = null; syncing = true; viewModel.synchronizeNow() },
            onSettings = { onNavigate(AppDestination.Settings.route) },
        )
        TodayPanel(summary, palette, onMenu = { onNavigate(AppDestination.WeeklyMenu.route) })
        val selectedDestinations = orderedCards.toSet()
        if (selectedDestinations.any { it == AppDestination.Shopping || it == AppDestination.Tasks || it == AppDestination.Calendar }) {
            PendingPanel(summary, palette, orderedCards, onNavigate)
        }
        if (AppDestination.Economy in selectedDestinations && !preferences.hideEconomyOnHome) {
            EconomyHomeCard(summary.economy, palette, onClick = { onNavigate(AppDestination.Economy.route) })
        } else if (AppDestination.Economy in selectedDestinations) {
            CompactAccessCard(AppDestination.Economy, palette, onClick = { onNavigate(AppDestination.Economy.route) })
        }
        val functionCards = orderedCards.filterNot {
            it == AppDestination.Shopping || it == AppDestination.Tasks || it == AppDestination.Calendar || it == AppDestination.Economy
                || it == AppDestination.Home || it == AppDestination.Settings
        }
        if (functionCards.isNotEmpty()) {
            Text("Funciones del hogar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            FunctionGrid(functionCards, palette, onNavigate)
        }
    }
}

@Composable
private fun HomeHeader(homeName: String, theme: ColorTheme, palette: HomePalette, syncing: Boolean, feedback: String?, onSync: () -> Unit, onSettings: () -> Unit) {
    val headerInk = palette.accent
    val headerImage = when (theme) {
        ColorTheme.PURPLE -> R.drawable.home_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.home_header_ultramar
        ColorTheme.GREEN -> R.drawable.home_header_green
    }
    Box(Modifier.fillMaxWidth().height(132.dp)) {
        Image(
            painter = painterResource(headerImage),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop,
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Home, contentDescription = "Hogar", tint = headerInk, modifier = Modifier.size(42.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(homeName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = headerInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Domestic", style = MaterialTheme.typography.titleMedium, color = headerInk)
            }
            IconButton(onClick = onSync, enabled = !syncing) {
                val rotation = if (syncing) rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "rotation").value else 0f
                Icon(Icons.Filled.Sync, contentDescription = if (syncing) "Sincronizando" else "Sincronizar", tint = headerInk, modifier = Modifier.size(30.dp).rotate(rotation))
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ajustes", tint = headerInk, modifier = Modifier.size(30.dp)) }
        }
        if (feedback != null) {
            Text(
                feedback,
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(headerInk.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                color = headerInk,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TodayPanel(summary: HomeSummaryState, palette: HomePalette, modifier: Modifier = Modifier, onMenu: () -> Unit) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, palette.border), elevation = CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.accentSoft)
                    .border(BorderStroke(1.dp, palette.accent), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Fecha actual", tint = palette.accent, modifier = Modifier.size(36.dp))
                Text(
                    formatHomeDate(summary.today),
                    Modifier.weight(1f).padding(start = 12.dp),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
            MealCard("Comida", summary.lunch, Icons.Filled.Restaurant, palette, onMenu)
            MealCard("Cena", summary.dinner, Icons.Filled.DarkMode, palette, onMenu)
        }
    }
}

@Composable
private fun MealCard(label: String, meal: HomeMenuSlot?, icon: androidx.compose.ui.graphics.vector.ImageVector, palette: HomePalette, onClick: () -> Unit) {
    val tint = if (label == "Cena") palette.secondary else palette.accent
    val container = if (label == "Cena") palette.secondarySoft else palette.accentSoft
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(3.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(18.dp)).background(container), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.fillMaxHeight().width(8.dp).background(tint))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
                    Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
                Text(meal?.title ?: "Sin planificar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            meal?.imageBase64?.let { encoded ->
                decodeImage(encoded)?.let { image ->
                    Image(
                        image.asImageBitmap(), meal.title,
                        Modifier.fillMaxWidth(0.36f).aspectRatio(1.3f).padding(end = 7.dp, top = 7.dp, bottom = 7.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingPanel(summary: HomeSummaryState, palette: HomePalette, configuredOrder: List<AppDestination>, onNavigate: (String) -> Unit) {
    val cards = listOf(
        PendingItem(AppDestination.Shopping, "Compra", summary.pendingShopping, Icons.Filled.ShoppingCart, palette.accent, palette.accentSoft),
        PendingItem(AppDestination.Tasks, "Tareas", summary.pendingTasks, Icons.Filled.TaskAlt, palette.accent, palette.accentMuted),
        PendingItem(AppDestination.Calendar, "Agenda", summary.upcomingEvents, Icons.Filled.CalendarMonth, palette.secondary, palette.secondarySoft),
    ).filter { it.destination in configuredOrder }.sortedBy { configuredOrder.indexOf(it.destination) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEach { card ->
            PendingCard(card.title, card.count, card.icon, card.tint, card.countBackground, Modifier.weight(1f)) {
                onNavigate(card.destination.route)
            }
        }
    }
}

private data class PendingItem(
    val destination: AppDestination,
    val title: String,
    val count: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: Color,
    val countBackground: Color,
)

@Composable
private fun PendingCard(title: String, count: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, countBackground: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.height(108.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, tint.copy(alpha = 0.3f)), elevation = CardDefaults.cardElevation(2.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(56.dp))
            if (count > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(27.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(countBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(count.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EconomyHomeCard(economy: HomeEconomyState, palette: HomePalette, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = palette.accentSoft), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, palette.border), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Economía", tint = MaterialTheme.colorScheme.primary)
                Text("Economía del mes", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("Ver detalle", color = palette.accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = palette.accent)
            }
            }
            val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            val progressColor = palette.accent
            Canvas(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))) {
                val scale = if (economy.balanceCents >= 0L) {
                    (economy.balanceCents.toFloat() / economy.incomeCents.coerceAtLeast(1L)).coerceIn(0f, 1f)
                } else EconomyCalculations.negativeLiquidityScale(economy.balanceCents)
                drawRoundRect(trackColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                drawRoundRect(if (economy.balanceCents < 0) Color(0xFFC44646) else progressColor, size = androidx.compose.ui.geometry.Size(size.width * scale, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                MoneyInline("Gastos", economy.expenseCents, MaterialTheme.colorScheme.error)
                MoneyInline("Ahorro", economy.balanceCents, MaterialTheme.colorScheme.primary)
                MoneyInline("Objetivo", economy.targetCents, MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun MoneyInline(label: String, cents: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(formatEuro(cents), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
    }
}

@Composable
private fun CompactAccessCard(destination: AppDestination, palette: HomePalette, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = palette.surface), border = BorderStroke(1.dp, palette.border)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(destination.icon, contentDescription = destination.title, tint = MaterialTheme.colorScheme.primary)
            Text("Abrir ${destination.title}", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FunctionGrid(destinations: List<AppDestination>, palette: HomePalette, onNavigate: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 340.dp) 3 else if (maxWidth >= 260.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            destinations.chunked(columns).forEach { rowDestinations ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    rowDestinations.forEach { destination ->
                        FunctionCard(destination, palette, Modifier.weight(1f), onClick = { onNavigate(destination.route) })
                    }
                    repeat(columns - rowDestinations.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun FunctionCard(destination: AppDestination, palette: HomePalette, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.height(76.dp), colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Row(Modifier.fillMaxSize().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(destinationTint(destination, palette)), contentAlignment = Alignment.Center) {
                Icon(destination.icon, contentDescription = destination.title, tint = destinationIconTint(destination, palette), modifier = Modifier.size(23.dp))
            }
            Text(destination.title, Modifier.padding(start = 5.dp).weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun destinationTint(destination: AppDestination, palette: HomePalette): Color = when (destination) {
    AppDestination.Contacts -> palette.secondarySoft
    AppDestination.Plans -> palette.accentMuted
    AppDestination.Trips -> palette.secondarySoft
    AppDestination.RecipeBook -> palette.accentMuted
    AppDestination.Economy -> palette.accentSoft
    else -> palette.accentMuted
}

private fun destinationIconTint(destination: AppDestination, palette: HomePalette): Color = when (destination) {
    AppDestination.Contacts -> palette.secondary
    AppDestination.Plans -> palette.accent
    AppDestination.Trips -> palette.secondary
    AppDestination.RecipeBook -> palette.accent
    else -> palette.accent
}

private fun formatEuro(cents: Long): String = NumberFormat.getCurrencyInstance(Locale("es", "ES")).format(cents / 100.0)

private fun formatHomeDate(date: java.time.LocalDate): String {
    val formatted = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale("es", "ES")))
    return formatted.replaceFirstChar { first -> first.titlecase(Locale("es", "ES")) }
}

private fun decodeImage(value: String) = runCatching {
    val bytes = Base64.decode(value, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
