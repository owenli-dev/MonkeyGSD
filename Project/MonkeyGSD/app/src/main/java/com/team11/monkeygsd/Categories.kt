package com.team11.monkeygsd

/**
 * The fixed set of categories a task can have. The category is still stored as
 * plain text in the database, so tasks saved before this list existed keep their
 * original value; [displayCategory] decides how such a value is shown.
 */
val TASK_CATEGORIES = listOf("School", "Work", "Personal", "Health", "Other")

/** Category for new tasks, and the one unknown stored values are shown as. */
const val DEFAULT_CATEGORY = "Other"

/**
 * Maps a stored category to one of [TASK_CATEGORIES]: a case-insensitive match
 * (ignoring surrounding spaces) is shown with the list's spelling, so "school" and
 * "School " both become "School"; anything else, including blank, is [DEFAULT_CATEGORY].
 */
fun displayCategory(stored: String): String =
    TASK_CATEGORIES.firstOrNull { it.equals(stored.trim(), ignoreCase = true) } ?: DEFAULT_CATEGORY

// Test tags for the category picker, shared with the instrumented tests.
internal const val CATEGORY_FIELD_TAG = "categoryField"
internal fun categoryOptionTag(category: String) = "categoryOption:$category"
