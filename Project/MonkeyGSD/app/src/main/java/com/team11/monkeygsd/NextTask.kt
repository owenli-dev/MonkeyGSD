package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/**
 * FR5: returns the unfinished task with the earliest due date and time, or null
 * when no unfinished tasks remain (FR6). Due dates are epoch millis, so the time
 * of day is part of the comparison. Tasks due at exactly the same moment are
 * broken by lowest id, so the result never depends on list order.
 */
fun nextTask(tasks: List<Task>): Task? =
    tasks.filter { !it.isFinished }
        .minWithOrNull(compareBy<Task>({ it.dueDate }, { it.id }))
