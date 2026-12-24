package com.majyd.casa.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val DomesticDatePickerYearRange = 1..9999

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DomesticDatePickerDialog(
    initialDateEpochDay: Long?,
    minDateEpochDay: Long? = null,
    maxDateEpochDay: Long? = null,
    onDateSelected: (Long) -> Unit,
    onClear: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val validBounds = minDateEpochDay == null || maxDateEpochDay == null || minDateEpochDay <= maxDateEpochDay
    val minDate = minDateEpochDay?.takeIf { validBounds }?.let(LocalDate::ofEpochDay)
    val maxDate = maxDateEpochDay?.takeIf { validBounds }?.let(LocalDate::ofEpochDay)
    val selectableDates = remember(minDate, maxDate) {
        object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return (minDate == null || date >= minDate) && (maxDate == null || date <= maxDate)
            }

            override fun isSelectableYear(year: Int): Boolean =
                year in DomesticDatePickerYearRange &&
                    (minDate == null || year >= minDate.year) && (maxDate == null || year <= maxDate.year)
        }
    }
    val initialDate = initialDateEpochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
    val boundedInitialDate = when {
        minDate != null && initialDate < minDate -> minDate
        maxDate != null && initialDate > maxDate -> maxDate
        else -> initialDate
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = boundedInitialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = selectableDates,
        yearRange = DomesticDatePickerYearRange,
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("domestic-date-picker-dialog"),
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                    }
                    onDismiss()
                },
                enabled = state.selectedDateMillis != null,
            ) { Text("Aceptar") }
        },
        dismissButton = {
            if (onClear == null) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            } else {
                Row {
                    TextButton(onClick = onClear) { Text("Quitar fecha") }
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                }
            }
        },
    ) {
        DatePicker(
            state = state,
            modifier = Modifier.testTag("domestic-date-picker-calendar"),
            showModeToggle = false,
        )
    }
}
