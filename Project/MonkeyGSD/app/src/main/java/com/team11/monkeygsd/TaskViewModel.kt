package com.team11.monkeygsd

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.getInstance(app).taskDao()

    val tasks: StateFlow<List<Task>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTask(
        description: String,
        category: String,
        startDate: Long,
        dueDate: Long,
        isFinished: Boolean = false
    ) {
        // Duplicate descriptions are allowed on purpose:
        // tasks are identified by their auto-generated id,
        // so no uniqueness check is done here.
        viewModelScope.launch {
            dao.insert(
                Task(
                    description = description,
                    category = category,
                    startDate = startDate,
                    dueDate = dueDate,
                    isFinished = isFinished
                )
            )
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch { dao.update(task) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch { dao.delete(task) }
    }
}
