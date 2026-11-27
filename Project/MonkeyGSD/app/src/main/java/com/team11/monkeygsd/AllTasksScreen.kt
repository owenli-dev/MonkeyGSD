package com.team11.monkeygsd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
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
    // Selected category chips (empty = no category filter). A List so it can be saved.
    var selectedCategories by rememberSaveable { mutableStateOf(listOf<String>()) }
    val calendar = rememberCalendarDay()
    val visibleTasks = searchTasks(
        filterTasksByCategory(
            filterTasksByDay(tasks, showToday, showTomorrow, calendar.today, calendar.zone),
            selectedCategories
        ),
        searchQuery
    )
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingTaskId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Id of the task waiting for delete confirmation (null = no dialog).
    var pendingDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    // The dashboard shares the app-name line, so it adds no height and never
                    // pushes the task list down. It counts all saved tasks (not visibleTasks),
                    // like the Next up card, so the filters never change it. FlowRow only
                    // wraps it onto its own line if the text is too large to fit.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("MONKEYGSD", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp)
                        TaskDashboard(counts = taskCounts(tasks))
                    }
                    Text("All tasks", style = MaterialTheme.typography.headlineLarge)
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center) {
                    Button(onClick = { showAddDialog = true },
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Add task")
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 840.dp)
            .background(MaterialTheme.colorScheme.background)) {
            val compactHeight = LocalConfiguration.current.screenHeightDp < 600
            val largeText = LocalDensity.current.fontScale >= 1.3f
            val headerModifier = if (compactHeight || largeText) {
                Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.42f).dp)
                    .verticalScroll(rememberScrollState())
            } else Modifier
            Column(headerModifier) {
                NextTaskCard(
                    next = nextTask(tasks),
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search tasks") },
                    shape = RoundedCornerShape(16.dp),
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
                // The category dropdown shares the Today/Tomorrow line, so adding it
                // doesn't make the header taller or push the task list down.
                // FlowRow only wraps if the line is too narrow (e.g. very large text).
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    FilterChip(
                        shape = RoundedCornerShape(50),
                        selected = showToday,
                        onClick = { showToday = !showToday },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        shape = RoundedCornerShape(50),
                        selected = showTomorrow,
                        onClick = { showTomorrow = !showTomorrow },
                        label = { Text("Tomorrow") }
                    )
                    CategoryFilterDropdown(
                        selected = selectedCategories,
                        onToggle = { category ->
                            selectedCategories =
                                if (category in selectedCategories) selectedCategories - category
                                else selectedCategories + category
                        }
                    )
                }
                // Only offered while something is filtering the list.
                if (hasActiveFilters(showToday, showTomorrow, searchQuery, selectedCategories)) {
                    TextButton(
                        onClick = {
                            showToday = false
                            showTomorrow = false
                            searchQuery = ""
                            selectedCategories = emptyList()
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text("Clear filters")
                    }
                }
            }
            if (visibleTasks.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (searchQuery.isNotBlank()) "Try another search" else "Start with one task", style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(when {
                        searchQuery.isNotBlank() && tasks.isNotEmpty() ->
                            "No tasks match \"${searchQuery.trim()}\""
                        selectedCategories.isNotEmpty() && tasks.isNotEmpty() &&
                            (showToday || showTomorrow) -> "No unfinished tasks match the selected filters"
                        selectedCategories.isNotEmpty() && tasks.isNotEmpty() ->
                            "No tasks in the selected categories"
                        showToday && showTomorrow -> "No unfinished tasks due today or tomorrow"
                        showToday -> "No unfinished tasks due today"
                        showTomorrow -> "No unfinished tasks due tomorrow"
                        else -> "No tasks yet"
                    }, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text("Add a task or adjust your filters to get started.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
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
        Column(Modifier.padding(20.dp)) {
            if (LocalDensity.current.fontScale < 1.3f) {
                Text("ONE THING AT A TIME", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
            }
            if (next == null) {
                Text(
                    "No unfinished tasks. You're all caught up!",
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text("Next up: ${next.description}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Due ${formatDate(next.dueDate)}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

const val NEXT_TASK_CARD_TAG = "nextTaskCard"
const val SEARCH_FIELD_TAG = "taskSearchField"
const val CATEGORY_FILTERS_TAG = "categoryFilters"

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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = task.description,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (task.isFinished) TextDecoration.LineThrough else null
            )
            Spacer(Modifier.height(4.dp))
            Text("Due: ${formatDate(task.dueDate)}", style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Category: ${displayCategory(task.category)}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (task.isFinished) "Status: Finished" else "Status: Unfinished",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Delete")
                }
            }
        }
    }
}
