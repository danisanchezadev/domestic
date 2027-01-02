package com.majyd.casa.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/** A stable two-field time editor. It never advances focus or normalizes while text is being edited. */
@Composable
internal fun TripTimeInput(
    label: String,
    hour: String,
    minute: String,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testPrefix: String,
    errorMessage: String? = null,
    compactFields: Boolean = false,
) {
    val minimumFieldWidth = if (compactFields) 48.dp else 70.dp
    val hourValueState = rememberSaveable(testPrefix, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(hour, TextRange(hour.length)))
    }
    val minuteValueState = rememberSaveable(testPrefix, "minute", stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(minute, TextRange(minute.length)))
    }
    LaunchedEffect(hour) {
        if (hour != hourValueState.value.text) hourValueState.value = TextFieldValue(hour, TextRange(hour.length))
    }
    LaunchedEffect(minute) {
        if (minute != minuteValueState.value.text) minuteValueState.value = TextFieldValue(minute, TextRange(minute.length))
    }
    val focusManager = LocalFocusManager.current
    val minuteFocus = androidx.compose.runtime.remember { FocusRequester() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = hourValueState.value,
                onValueChange = { proposed ->
                    val digits = proposed.text.filter(Char::isDigit).take(2)
                    val cursor = proposed.text.take(proposed.selection.start.coerceIn(0, proposed.text.length)).count(Char::isDigit).coerceAtMost(digits.length)
                    val accepted = TextFieldValue(digits, TextRange(cursor))
                    hourValueState.value = accepted
                    onHourChange(digits)
                },
                modifier = Modifier.weight(1f).widthIn(min = minimumFieldWidth).defaultMinSize(minHeight = 56.dp).testTag("$testPrefix-hour"),
                singleLine = true,
                label = { Text("HH") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { minuteFocus.requestFocus() }),
            )
            Text(":")
            OutlinedTextField(
                value = minuteValueState.value,
                onValueChange = { proposed ->
                    val digits = proposed.text.filter(Char::isDigit).take(2)
                    val cursor = proposed.text.take(proposed.selection.start.coerceIn(0, proposed.text.length)).count(Char::isDigit).coerceAtMost(digits.length)
                    val accepted = TextFieldValue(digits, TextRange(cursor))
                    minuteValueState.value = accepted
                    onMinuteChange(digits)
                },
                modifier = Modifier.weight(1f).widthIn(min = minimumFieldWidth).defaultMinSize(minHeight = 56.dp).focusRequester(minuteFocus).testTag("$testPrefix-minute"),
                singleLine = true,
                label = { Text("MM") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

internal object TripTimeRules {
    fun validationMessage(hour: String, minute: String): String? {
        if (hour.isBlank() && minute.isBlank()) return null
        if (hour.isBlank() || minute.isBlank()) return "Completa HH y MM, o borra ambos campos."
        return if (normalizedParts(hour, minute) == null) "Usa una hora entre 00:00 y 23:59." else null
    }

    fun normalizedParts(hour: String, minute: String): Pair<String, String>? {
        if (hour.isBlank() && minute.isBlank()) return "" to ""
        if (hour.length !in 1..2 || minute.length !in 1..2) return null
        val h = hour.toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = minute.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return "%02d".format(java.util.Locale.ROOT, h) to "%02d".format(java.util.Locale.ROOT, m)
    }

    fun toMinutes(hour: String, minute: String): Int? = normalizedParts(hour, minute)?.takeIf { it.first.isNotEmpty() }?.let { (h, m) ->
        h.toInt() * 60 + m.toInt()
    }

    fun format(minutes: Int): String = "%02d:%02d".format(java.util.Locale.ROOT, minutes / 60, minutes % 60)
}
