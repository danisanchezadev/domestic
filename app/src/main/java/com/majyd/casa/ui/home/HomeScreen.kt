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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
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
import com.majyd.casa.ui.navigation.moduleDestinations
import com.majyd.casa.ui.navigation.toDestination
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

private val HomeSurface = Color(0xFFFCFAF6)
private val HomeBackground = Color(0xFFF7F3E9)
private val HomeGreen = Color(0xFF35643C)
private val HomePurple = Color(0xFF68518D)
private val HomeUltramar = Color(0xFF315D8C)
private val HomeBlue = Color(0xFFDCECF3)
private val HomePink = Color(0xFFF5C9C6)
private val HomeYellow = Color(0xFFF6E2AE)
private val HomeLavender = Color(0xFFDDD2F4)

@Composable
fun HomeScreen(
    preferences: AppPreferences,
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val summary by viewModel.state.collectAsStateWithLifecycle()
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
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HomeHeader(
            homeName = preferences.homeName,
            theme = preferences.colorTheme,
            syncing = syncing,
            feedback = syncFeedback,
            onSync = { syncRequested = true; syncFeedback = null; syncing = true; viewModel.synchronizeNow() },
            onSettings = { onNavigate(AppDestination.Settings.route) },
        )
        TodayPanel(summary, Modifier.offset(y = (-18).dp), onMenu = { onNavigate(AppDestination.WeeklyMenu.route) })
        PendingPanel(summary, onNavigate)
        if (!preferences.hideEconomyOnHome) {
            EconomyHomeCard(summary.economy, onClick = { onNavigate(AppDestination.Economy.route) })
        } else {
            CompactAccessCard(AppDestination.Economy, onClick = { onNavigate(AppDestination.Economy.route) })
        }
        Text("Funciones del hogar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        val functionCards = (orderedCards + moduleDestinations).distinct().filterNot {
            it == AppDestination.Shopping || it == AppDestination.Tasks || it == AppDestination.Calendar || it == AppDestination.Economy
                || it == AppDestination.Home || it == AppDestination.Settings
        }
        FunctionGrid(functionCards, onNavigate)
    }
}

@Composable
private fun HomeHeader(homeName: String, theme: ColorTheme, syncing: Boolean, feedback: String?, onSync: () -> Unit, onSettings: () -> Unit) {
    val headerInk = when (theme) {
        ColorTheme.PURPLE -> HomePurple
        ColorTheme.ULTRAMAR -> HomeUltramar
        ColorTheme.GREEN -> HomeGreen
    }
    val headerImage = when (theme) {
        ColorTheme.PURPLE -> R.drawable.home_header_purple
        ColorTheme.ULTRAMAR -> R.drawable.home_header_ultramar
        ColorTheme.GREEN -> R.drawable.home_header_green
    }
    Box(Modifier.fillMaxWidth().height(132.dp)) {
        Image(
            painter = painterResource(headerImage),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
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
private fun TodayPanel(summary: HomeSummaryState, modifier: Modifier = Modifier, onMenu: () -> Unit) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = HomeSurface), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Color(0xFFD8D8D0)), elevation = CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF2F6EE))
                    .border(BorderStroke(1.dp, HomeGreen), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Fecha actual", tint = HomeGreen, modifier = Modifier.size(36.dp))
                Text(
                    summary.today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale("es", "ES"))),
                    Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MealCard("Comida", summary.lunch, Icons.Filled.Restaurant, onMenu)
            MealCard("Cena", summary.dinner, Icons.Filled.DarkMode, onMenu)
        }
    }
}

@Composable
private fun MealCard(label: String, meal: HomeMenuSlot?, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val tint = if (label == "Cena") HomePurple else HomeGreen
    val container = if (label == "Cena") Color(0xFFE9E2F3) else Color(0xFFE1F0E2)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(3.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(8.dp).height(92.dp).clip(RoundedCornerShape(10.dp)).background(tint))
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
                        Modifier.fillMaxWidth(0.36f).aspectRatio(1.3f).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingPanel(summary: HomeSummaryState, onNavigate: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PendingCard("Compra", "productos pendientes", summary.pendingShopping, Icons.Filled.ShoppingCart, HomeGreen, HomePink, Modifier.weight(1f)) { onNavigate(AppDestination.Shopping.route) }
        PendingCard("Tareas", "tareas pendientes", summary.pendingTasks, Icons.Filled.TaskAlt, HomeGreen, HomeYellow, Modifier.weight(1f)) { onNavigate(AppDestination.Tasks.route) }
        PendingCard("Agenda", "próximos eventos", summary.upcomingEvents, Icons.Filled.CalendarMonth, HomePurple, HomeLavender, Modifier.weight(1f)) { onNavigate(AppDestination.Calendar.route) }
    }
}

@Composable
private fun PendingCard(title: String, description: String, count: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, countBackground: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.height(108.dp), colors = CardDefaults.cardColors(containerColor = HomeSurface), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Color(0xFFE0DED8)), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(31.dp))
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(if (count == 0) Color(0xFFE9E9E5) else countBackground), contentAlignment = Alignment.Center) {
                    Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column {
                Text(title, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun EconomyHomeCard(economy: HomeEconomyState, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = HomeBlue), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Color(0xFFC5DDE6)), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Economía", tint = MaterialTheme.colorScheme.primary)
                Text("Economía del mes", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("Ver detalle", color = HomeGreen, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = HomeGreen)
            }
            }
            val trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            val progressColor = HomeGreen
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
        val columns = if (maxWidth >= 340.dp) 3 else if (maxWidth >= 260.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            destinations.chunked(columns).forEach { rowDestinations ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    rowDestinations.forEach { destination ->
                        FunctionCard(destination, Modifier.weight(1f), onClick = { onNavigate(destination.route) })
                    }
                    repeat(columns - rowDestinations.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun FunctionCard(destination: AppDestination, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.height(76.dp), colors = CardDefaults.cardColors(containerColor = HomeSurface), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Color(0xFFE0DED8)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Row(Modifier.fillMaxSize().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(destinationTint(destination)), contentAlignment = Alignment.Center) {
                Icon(destination.icon, contentDescription = destination.title, tint = destinationIconTint(destination), modifier = Modifier.size(23.dp))
            }
            Text(destination.title, Modifier.padding(start = 5.dp).weight(1f), textAlign = TextAlign.Start, fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun destinationTint(destination: AppDestination): Color = when (destination) {
    AppDestination.Contacts -> HomeLavender
    AppDestination.Plans -> HomeYellow
    AppDestination.Trips -> Color(0xFFD8EEF0)
    AppDestination.RecipeBook -> Color(0xFFFBE0C9)
    AppDestination.Economy -> HomeBlue
    else -> Color(0xFFDCEBD9)
}

private fun destinationIconTint(destination: AppDestination): Color = when (destination) {
    AppDestination.Contacts -> HomePurple
    AppDestination.Plans -> Color(0xFF9B741A)
    AppDestination.Trips -> Color(0xFF246B76)
    AppDestination.RecipeBook -> Color(0xFFC16A29)
    else -> HomeGreen
}

private fun formatEuro(cents: Long): String = NumberFormat.getCurrencyInstance(Locale("es", "ES")).format(cents / 100.0)

private fun decodeImage(value: String) = runCatching {
    val bytes = Base64.decode(value, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
