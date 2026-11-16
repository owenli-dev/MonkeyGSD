package com.team11.monkeygsd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.team11.monkeygsd.data.Task
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a")

internal fun formatDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormat)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllTasksScreen(vm: TaskViewModel = viewModel()) {
    val tasks by vm.tasks.collectAsState()
    var showToday by rememberSaveable { mutableStateOf(false) }
    var showTomorrow by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val calendar = rememberCalendarDay()
    val visibleTasks = searchTasks(
        filterTasksByDay(tasks, showToday, showTomorrow, calendar.today, calendar.zone),
        searchQuery
    )
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingTaskId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Id of the task waiting for delete confirmation (null = no dialog).
    var pendingDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("All tasks") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAddDialog = true }) {
                Text("Add task")
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NextTaskCard(
                next = nextTask(tasks),
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search tasks") },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        TextButton(onClick = { searchQuery = "" }) { Text("Clear") }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp)
                    .testTag(SEARCH_FIELD_TAG)
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showToday,
                    onClick = { showToday = !showToday },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = showTomorrow,
                    onClick = { showTomorrow = !showTomorrow },
                    label = { Text("Tomorrow") }
                )
            }
            if (visibleTasks.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(when {
                        searchQuery.isNotBlank() && tasks.isNotEmpty() ->
                            "No tasks match \"${searchQuery.trim()}\""
                        showToday && showTomorrow -> "No unfinished tasks due today or tomorrow"
                        showToday -> "No unfinished tasks due today"
                        showTomorrow -> "No unfinished tasks due tomorrow"
                        else -> "No tasks yet"
                    })
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleTasks, key = { it.id }) { task ->
                        TaskRow(
                            task,
                            onEdit = { editingTaskId = task.id },
                            onDelete = { pendingDeleteId = task.id }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onAdd = vm::addTask
        )
    }

    tasks.firstOrNull { it.id == editingTaskId }?.let { task ->
        EditTaskDialog(
            task = task,
            onDismiss = { editingTaskId = null },
            onSave = vm::updateTask
        )
    }

    tasks.firstOrNull { it.id == pendingDeleteId }?.let { task ->
        DeleteTaskDialog(
            task = task,
            onConfirm = {
                vm.deleteTask(task)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}

/**
 * FR5/FR6: pinned above the list. Shows the next unfinished task, or says that
 * none remain. Its texts are prefixed ("Next up: ", "Due ") so they never match
 * the exact description or "Due: " texts of the task rows below it.
 */
@Composable
private fun NextTaskCard(next: Task?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth().testTag(NEXT_TASK_CARD_TAG),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(12.dp)) {
            if (next == null) {
                Text(
                    "No unfinished tasks. You're all caught up!",
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text("Next up: ${next.description}", style = MaterialTheme.typography.titleMedium)
                Text("Due ${formatDate(next.dueDate)}")
            }
        }
    }
}

const val NEXT_TASK_CARD_TAG = "nextTaskCard"
const val SEARCH_FIELD_TAG = "taskSearchField"

@Composable
fun DeleteTaskDialog(task: Task, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete task?") },
        text = { Text("\"${task.description}\" will be permanently deleted. This cannot be undone.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TaskRow(task: Task, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = task.description,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (task.isFinished) TextDecoration.LineThrough else null
            )
            Text("Category: ${task.category}")
            Text("Due: ${formatDate(task.dueDate)}")
            Text(if (task.isFinished) "Status: Finished" else "Status: Unfinished")
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
