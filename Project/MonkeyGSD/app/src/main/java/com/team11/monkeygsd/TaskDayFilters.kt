package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * FR8/FR9: independent day filters, unioned when both are selected.
 * Neither selected means all tasks, including finished ones. A selected day
 * includes only unfinished tasks due on that device-local calendar date.
 * Preserve the incoming due-date order and never change the stored tasks.
 */
fun filterTasksByDay(
    tasks: List<Task>,
    showToday: Boolean,
    showTomorrow: Boolean,
    today: LocalDate,
    zone: ZoneId
): List<Task> {
    if (!showToday && !showTomorrow) return tasks
    val tomorrow = today.plusDays(1)
    return tasks.filter { task ->
        if (task.isFinished) false else {
            val dueDay = Instant.ofEpochMilli(task.dueDate).atZone(zone).toLocalDate()
            (showToday && dueDay == today) || (showTomorrow && dueDay == tomorrow)
        }
    }
}
