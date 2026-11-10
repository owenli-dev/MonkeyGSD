package com.team11.monkeygsd.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val description: String,
    val category: String,
    val startDate: Long,   // epoch millis
    val dueDate: Long,     // epoch millis
    val isFinished: Boolean = false
)