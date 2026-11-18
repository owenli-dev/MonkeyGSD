package com.team11.monkeygsd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.team11.monkeygsd.data.Task
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

// Dates can be typed, or chosen with the calendar button (see DateTimeField).
private const val DATE_HINT = "2030-01-21 17:02"

// STRICT rejects nonexistent dates (e.g. Feb 29 in a non-leap year)
// instead of silently shifting them to the last day of the month.
private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    .withResolverStyle(ResolverStyle.STRICT)

/** Parses [DATE_HINT]-formatted text in the system
 * time zone to epoch millis, or null if invalid. */
internal fun parseDateTime(text: String): Long? = try {
    LocalDateTime.parse(text.trim(), inputFormat)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
} catch (_: DateTimeParseException) {
    null
}

internal fun formatInput(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(inputFormat)

// Keep the original timestamp's seconds/milliseconds when a date is not edited.
// The text form only displays minute precision.
private fun parseFormDate(text: String, original: Long?): Long? =
    if (original != null && text.trim() == formatInput(original)) original else parseDateTime(text)

@Composable
fun AddTaskDialog(
    onDismiss: () -> Unit,
    onAdd: (
        description: String,
        category: String,
        startDate: Long,
        dueDate: Long,
        isFinished: Boolean
    ) -> Unit
) {
    TaskFormDialog(
        title = "Add task",
        confirmLabel = "Add",
        onDismiss = onDismiss,
        onSubmit = onAdd
    )
}

@Composable
internal fun TaskFormDialog(
    title: String,
    confirmLabel: String,
    initialTask: Task? = null,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Long, Long, Boolean) -> Unit
) {
    var description by rememberSaveable(initialTask?.id) {
        mutableStateOf(initialTask?.description.orEmpty())
    }
    var category by rememberSaveable(initialTask?.id) {
        mutableStateOf(initialTask?.category.orEmpty())
    }
    var startText by rememberSaveable(initialTask?.id) {
        mutableStateOf(formatInput(initialTask?.startDate ?: System.currentTimeMillis()))
    }
    var dueText by rememberSaveable(initialTask?.id) {
        mutableStateOf(initialTask?.let { formatInput(it.dueDate) }.orEmpty())
    }
    var isFinished by rememberSaveable(initialTask?.id) {
        mutableStateOf(initialTask?.isFinished ?: false)
    }
    // Errors are only shown after the first attempt to submit.
    var attempted by rememberSaveable(initialTask?.id) { mutableStateOf(false) }

    val start = parseFormDate(startText, initialTask?.startDate)
    val due = parseFormDate(dueText, initialTask?.dueDate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    isError = attempted && description.isBlank(),
                    supportingText = {
                        if (attempted && description.isBlank())
                            Text("Description is required")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                DateTimeField(
                    label = "Start date",
                    text = startText,
                    onTextChange = { startText = it },
                    isError = attempted && start == null,
                    supportingText = dateHelp(attempted && start == null)
                )
                DateTimeField(
                    label = "Due date",
                    text = dueText,
                    onTextChange = { dueText = it },
                    isError = attempted && due == null,
                    supportingText = dateHelp(attempted && due == null)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFinished, onCheckedChange = { isFinished = it })
                    Text("Finished")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                attempted = true
                if (description.isNotBlank() && start != null && due != null) {
                    onSubmit(description, category, start, due, isFinished)
                    onDismiss()
                }
            }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/** Hint under a date field; becomes a clear error message when the value is invalid. */
internal fun dateHelp(invalid: Boolean): String =
    if (invalid) "Not a valid date and time. Use: $DATE_HINT"
    else "Format: $DATE_HINT"
