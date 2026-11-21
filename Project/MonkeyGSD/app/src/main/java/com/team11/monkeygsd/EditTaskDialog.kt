package com.team11.monkeygsd

import androidx.compose.runtime.Composable
import com.team11.monkeygsd.data.Task

@Composable
fun EditTaskDialog(task: Task, onDismiss: () -> Unit, onSave: (Task) -> Unit) {
    TaskFormDialog(
        title = "Edit task",
        confirmLabel = "Save",
        initialTask = task,
        onDismiss = onDismiss,
        onSubmit = {
            description, category,
            startDate, dueDate, isFinished,
            reminderDeltaMinutes ->
            onSave(task.copy(
                description = description,
                category = category,
                startDate = startDate,
                dueDate = dueDate,
                isFinished = isFinished,
                reminderDeltaMinutes = reminderDeltaMinutes
            ))
        }
    )
}
