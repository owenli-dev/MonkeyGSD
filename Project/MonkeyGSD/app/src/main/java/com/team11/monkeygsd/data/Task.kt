package com.team11.monkeygsd.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Default reminder lead time (minutes before the due date). */
const val DEFAULT_REMINDER_MINUTES = 60

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val description: String,
    val category: String,
    val startDate: Long,   // epoch millis
    val dueDate: Long,     // epoch millis
    val isFinished: Boolean = false,

    // How many minutes before dueDate the reminder fires (always >= 1).
    val reminderDeltaMinutes: Int = DEFAULT_REMINDER_MINUTES
)
