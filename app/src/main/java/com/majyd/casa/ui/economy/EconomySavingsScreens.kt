package com.majyd.casa.ui.economy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import java.time.YearMonth
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun EconomyAccumulatedSavingsCard(
    state: EconomyUiState,
    onBreakdown: () -> Unit,
    onConfigure: () -> Unit,
) {
    val reference = state.settings.savingsStartMonth
    val savings = state.savings
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Ahorro acumulado", fontWeight = FontWeight.ExtraBold)
            when {
                reference == null -> Text("Configura el saldo inicial y el mes desde el que quieres comenzar a acumular tus ahorros.")
                savings == null -> Text("Calculando el ahorro acumulado…")
                else -> Text(EconomyViewModel.formatCents(savings.accumulatedCents), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (reference != null) TextButton(onClick = onBreakdown) { Text("Ver desglose") }
                TextButton(onClick = onConfigure) { Text(if (reference == null) "Configurar" else "Ajustes") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EconomySavingsSettingsScreen(
    state: EconomyUiState,
    viewModel: EconomyViewModel,
    onBack: () -> Unit,
) {
    val config = state.settings
    val selected = config.savingsStartMonth
    var amount by remember(config.initialSavingsCents) { mutableStateOf(EconomyViewModel.formatCentsInput(config.initialSavingsCents)) }
    var month by remember(selected) { mutableStateOf(selected?.monthValue ?: YearMonth.now().monthValue) }
    var year by remember(selected) { mutableStateOf((selected?.year ?: YearMonth.now().year).toString()) }
    var monthMenu by remember { mutableStateOf(false) }
    var confirmChange by remember { mutableStateOf(false) }

    fun save() = viewModel.saveSavingsConfiguration(amount, month, year, onSaved = onBack)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Ahorro acumulado", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        EconomyBackground {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Saldo inicial antes de incorporar el mes de referencia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Cada balance se incorpora cuando termina su mes. El mes actual queda fuera del acumulado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Saldo inicial (€)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Text("Mes desde el que se acumula", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, Locale("es", "ES"))
                                .replaceFirstChar { it.uppercase(Locale("es", "ES")) },
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Mes") },
                            readOnly = true,
                        )
                        androidx.compose.foundation.layout.Box(Modifier.matchParentSize().clickable { monthMenu = true })
                        DropdownMenu(expanded = monthMenu, onDismissRequest = { monthMenu = false }) {
                            (1..12).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text(java.time.Month.of(value).getDisplayName(java.time.format.TextStyle.FULL, Locale("es", "ES")).replaceFirstChar { it.uppercase(Locale("es", "ES")) }) },
                                    onClick = { month = value; monthMenu = false },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = year,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) year = it },
                        modifier = Modifier.weight(0.7f),
                        label = { Text("Año") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
                if (selected != null) {
                    Text("Cambiar esta configuración recalculará el acumulado. Los movimientos económicos no se modificarán.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = { if (selected == null) save() else confirmChange = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (selected == null) "Configurar ahorro" else "Guardar cambios", fontWeight = FontWeight.Bold) }
            }
        }
    }
    if (confirmChange) {
        AlertDialog(
            onDismissRequest = { confirmChange = false },
            title = { Text("Recalcular ahorro acumulado", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Se volverá a calcular el total con el saldo inicial y el periodo indicados. Ningún movimiento económico cambiará.") },
            confirmButton = { Button(onClick = { confirmChange = false; save() }) { Text("Guardar cambios") } },
            dismissButton = { TextButton(onClick = { confirmChange = false }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EconomySavingsBreakdownScreen(
    state: EconomyUiState,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onReviewRefunds: (String) -> Unit,
) {
    val savings = state.savings
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Desglose del ahorro", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        EconomyBackground {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (savings == null) {
                    item { Text("El ahorro acumulado no está configurado.", Modifier.padding(vertical = 12.dp), fontWeight = FontWeight.Bold) }
                    item { Button(onClick = onSettings, Modifier.fillMaxWidth()) { Text("Configurar ahorro") } }
                } else {
                    val extraordinaryContributions = savings.extraordinaryContributions
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Saldo inicial · ${EconomyViewModel.formatMonth(savings.referenceMonth)}", fontWeight = FontWeight.Bold)
                                Text(EconomyViewModel.formatCents(savings.initialCents), style = MaterialTheme.typography.titleMedium)
                                Text("Ahorro acumulado", fontWeight = FontWeight.Bold)
                                Text(EconomyViewModel.formatCents(savings.accumulatedCents), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Balances mensuales", Modifier.weight(1f), fontWeight = FontWeight.ExtraBold)
                            TextButton(onClick = onSettings) { Text("Configurar") }
                        }
                    }
                    val monthCount = java.time.temporal.ChronoUnit.MONTHS.between(savings.referenceMonth, YearMonth.from(savings.currentDate)).toInt().coerceAtLeast(0)
                    if (monthCount == 0) {
                        item { Text("Todavía no hay meses cerrados desde la referencia.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(monthCount) { index ->
                        val month = savings.referenceMonth.plusMonths(index.toLong())
                        val cents = savings.monthlyBalances[month]?.balanceCents ?: 0L
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenMonth(month) }.padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(EconomyViewModel.formatMonth(month), fontWeight = FontWeight.Bold)
                                Text("Contribución al ahorro", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                EconomyViewModel.formatCents(cents),
                                color = when { cents > 0L -> MaterialTheme.colorScheme.primary; cents < 0L -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    item { Text("Gastos extraordinarios y devoluciones", Modifier.padding(top = 8.dp), fontWeight = FontWeight.ExtraBold) }
                    state.refundDiagnostics.filter { it.issue == com.majyd.casa.data.model.EconomyRefundIssue.OVER_REFUNDED }.forEach { diagnostic ->
                        item(key = "refund-warning-${diagnostic.originalId}") {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Las devoluciones registradas superan en ${EconomyViewModel.formatCents(diagnostic.excessCents)} el importe del gasto original. Revisa los movimientos asociados.", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.SemiBold)
                                    Text("Original: ${EconomyViewModel.formatCents(diagnostic.originalAmountCents ?: 0L)} · Registradas: ${EconomyViewModel.formatCents(diagnostic.registeredRefundCents)} · Aplicado al ahorro: ${EconomyViewModel.formatCents(diagnostic.appliedRefundCents ?: 0L)}", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { onReviewRefunds(diagnostic.originalId) }) { Text("Revisar devoluciones") }
                                }
                            }
                        }
                    }
                    val includedExtraordinary = savings.extraordinaryMovements.filter { it.id in extraordinaryContributions }
                    if (includedExtraordinary.isEmpty()) {
                        item { Text("Sin gastos extraordinarios efectivos desde la referencia.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(includedExtraordinary, key = { it.id }) { movement ->
                        val contribution = extraordinaryContributions.getValue(movement.id)
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenMonth(YearMonth.from(LocalDate.ofEpochDay(movement.effectiveDateEpochDay ?: movement.dateEpochDay))) }.padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    movement.concept.takeIf { it.isNotBlank() }
                                        ?: if (movement.refundOfMovementId == null) "Gasto extraordinario" else "Devolución extraordinaria",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(EconomyViewModel.formatDate(movement.effectiveDateEpochDay ?: movement.dateEpochDay), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                EconomyViewModel.formatCents(contribution),
                                color = if (contribution >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    item { OutlinedButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("Volver a Economía") } }
                }
            }
        }
    }
}
