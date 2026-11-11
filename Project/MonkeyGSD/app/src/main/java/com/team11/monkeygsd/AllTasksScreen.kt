package com.team11.monkeygsd

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.team11.monkeygsd.data.Task
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormat = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a")

private fun formatDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormat)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllTasksScreen(vm: TaskViewModel = viewModel()) {
    val tasks by vm.tasks.collectAsState()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("All tasks") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAddDialog = true }) {
                Text("Add task")
            }
        }
    ) { padding ->
        if (tasks.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text("No tasks yet") }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tasks, key = { it.id }) { TaskRow(it) }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onAdd = vm::addTask
        )
    }
}

@Composable
private fun TaskRow(task: Task) {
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
        }
    }
}