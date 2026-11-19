package com.team11.monkeygsd

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The date/time the pickers should open at: the value already in the field if it
 * parses, otherwise [fallback] (normally "now"). Picker state uses whole minutes.
 */
internal fun pickerStart(text: String, fallback: LocalDateTime): LocalDateTime =
    parseDateTime(text)
        ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
        ?: fallback

/**
 * Material's DatePicker works in UTC midnight millis, independent of the device's
 * time zone. These two functions convert between that and a plain calendar date.
 */
internal fun toPickerMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun fromPickerMillis(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** The text written into the field after the user picks a date and a time. */
internal fun pickedText(date: LocalDate, hour: Int, minute: Int): String =
    formatInput(
        LocalDateTime.of(date, LocalTime.of(hour, minute))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    )

/**
 * A date/time text field with a calendar button. Typing still works, but the
 * button opens a date picker followed by a time picker and fills the field.
 * Cancelling either picker leaves the field unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateTimeField(
    label: String,
    text: String,
    onTextChange: (String) -> Unit,
    isError: Boolean,
    supportingText: String,
    modifier: Modifier = Modifier
) {
    // 0 = closed, 1 = date picker open, 2 = time picker open
    var step by rememberSaveable { mutableStateOf(0) }
    var pickedDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    val start = pickerStart(text, LocalDateTime.now())

    OutlinedTextField(
        shape = RoundedCornerShape(12.dp),
        value = text,
        onValueChange = onTextChange,
        label = { Text(label) },
        isError = isError,
        supportingText = { Text(supportingText) },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = { step = 1 }) {
                Icon(
                    painterResource(R.drawable.ic_calendar),
                    contentDescription = "Pick ${label.lowercase()}"
                )
            }
        },
        modifier = modifier.fillMaxWidth()
    )

    if (step == 1) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = toPickerMillis(start.toLocalDate())
        )
        DatePickerDialog(
            onDismissRequest = { step = 0 },
            confirmButton = {
                TextButton(onClick = {
                    pickedDateMillis = dateState.selectedDateMillis
                    step = if (pickedDateMillis != null) 2 else 0
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }

    if (step == 2) {
        val timeState = rememberTimePickerState(
            initialHour = start.hour,
            initialMinute = start.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { step = 0 },
            title = { Text("Select time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    pickedDateMillis?.let {
                        onTextChange(pickedText(fromPickerMillis(it), timeState.hour, timeState.minute))
                    }
                    step = 0
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text("Cancel") } }
        )
    }
}
