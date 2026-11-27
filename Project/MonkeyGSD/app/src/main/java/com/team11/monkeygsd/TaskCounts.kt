package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/** How many saved tasks are finished and how many are still outstanding. */
data class TaskCounts(val completed: Int, val outstanding: Int)

/**
 * Counts every task in [tasks]: finished ones as completed, the rest as
 * outstanding. The screen passes the full saved list (not the filtered one),
 * so the counts never change with the Today/Tomorrow, category or search filters.
 */
fun taskCounts(tasks: List<Task>): TaskCounts {
    val completed = tasks.count { it.isFinished }
    return TaskCounts(completed = completed, outstanding = tasks.size - completed)
}
