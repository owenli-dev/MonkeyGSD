package com.team11.monkeygsd

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.DEFAULT_REMINDER_MINUTES
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.getInstance(app).taskDao()
    private val reminders = ReminderScheduler(app)

    val tasks: StateFlow<List<Task>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTask(
        description: String,
        category: String,
        startDate: Long,
        dueDate: Long,
        isFinished: Boolean = false,
        reminderDeltaMinutes: Int = DEFAULT_REMINDER_MINUTES
    ) {
        // Duplicate descriptions are allowed on purpose:
        // tasks are identified by their auto-generated id,
        // so no uniqueness check is done here.
        viewModelScope.launch {
            val task = Task(
                description = description,
                category = category,
                startDate = startDate,
                dueDate = dueDate,
                isFinished = isFinished,
                reminderDeltaMinutes = reminderDeltaMinutes
            )
            val id = dao.insert(task)
            reminders.sync(task.copy(id = id.toInt()))
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            // Only touch the reminder if the task still exists (update returns rows changed).
            if (dao.update(task) > 0)
                reminders.sync(task)
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            dao.delete(task)
            reminders.cancel(task.id)
        }
    }
}
