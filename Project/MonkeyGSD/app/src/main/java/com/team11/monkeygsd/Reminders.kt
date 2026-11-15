package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/** How long before a task's due date its reminder fires. */
const val REMINDER_LEAD_MILLIS = 60L * 60L * 1000L

/**
 * The single rule for whether and when a task gets a reminder. Returns the
 * epoch millis at which to notify (due date minus [REMINDER_LEAD_MILLIS]), or
 * null when no reminder should exist: the task is finished, or that time is
 * not strictly after [now]. Returning null for past times is what prevents a
 * backlog of notifications for overdue tasks (or for tasks due in under an
 * hour, whose reminder moment has already gone by).
 */
fun reminderTimeFor(task: Task, now: Long): Long? {
    if (task.isFinished) return null
    val reminderTime = task.dueDate - REMINDER_LEAD_MILLIS
    return if (reminderTime > now) reminderTime else null
}
