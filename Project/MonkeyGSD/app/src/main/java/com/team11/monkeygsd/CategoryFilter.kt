package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/**
 * Category filtering: keeps tasks whose category is one of [selected].
 * No selection keeps every task. Several selected categories are unioned
 * (a task in any of them is kept). A task is matched by its displayed category
 * (see [displayCategory]), so older free-text values like "Physics" count as
 * "Other", exactly as they are shown on the card. Preserves the incoming order
 * and never changes stored tasks, so it combines with the other filters.
 */
fun filterTasksByCategory(tasks: List<Task>, selected: Collection<String>): List<Task> {
    if (selected.isEmpty()) return tasks
    return tasks.filter { displayCategory(it.category) in selected }
}
