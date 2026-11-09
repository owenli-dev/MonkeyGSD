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

    // TEMPORARY: lets us create data to prove persistence.
    // The real add form belongs to the FR2 issue.
    fun addSampleTask() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val n = tasks.value.size + 1
            dao.insert(
                Task(
                    description = "Sample task $n",
                    category = if (n % 2 == 0) "School" else "Personal",
                    startDate = now,
                    dueDate = now + n * 24L * 60 * 60 * 1000,
                    isFinished = n % 3 == 0   // some finished, some not
                )
            )
        }
    }
}