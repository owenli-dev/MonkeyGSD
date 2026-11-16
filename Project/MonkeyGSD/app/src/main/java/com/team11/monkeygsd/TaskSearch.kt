package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/**
 * Search: keeps tasks whose description contains [query], ignoring letter case
 * and surrounding spaces. A blank query keeps every task. Preserves the incoming
 * order and never changes the stored tasks, so it can be applied after the
 * Today/Tomorrow filters (results then satisfy both).
 */
fun searchTasks(tasks: List<Task>, query: String): List<Task> {
    val needle = query.trim()
    if (needle.isEmpty()) return tasks
    return tasks.filter { it.description.contains(needle, ignoreCase = true) }
}
