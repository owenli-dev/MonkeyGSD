package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task

/** Largest hours value accepted in the reminder form.
 * Keeps the total minutes far from Int overflow. */
const val MAX_REMINDER_HOURS = 9999

/**
 * The single rule for whether and when a task gets a reminder. Returns the
 * epoch millis at which to notify (due date minus the task's
 * `reminderDeltaMinutes`), or null when no reminder should exist: the task is
 * finished, or that time is not strictly after [now]. Returning null for past
 * times is what prevents a backlog of notifications for overdue tasks (or for
 * tasks whose reminder moment has already gone by, e.g. due in 30 minutes
 * with a 1 hour lead time).
 */
fun reminderTimeFor(task: Task, now: Long): Long? {
    if (task.isFinished) return null
    val reminderTime = task.dueDate - task.reminderDeltaMinutes.toLong() * 60_000L
    return if (reminderTime > now) reminderTime else null
}

/**
 * Converts the reminder form's hours and minutes text into total minutes, or
 * null if the input is invalid. A blank field counts as 0. Each field may only
 * contain digits; hours must be at most [MAX_REMINDER_HOURS], minutes must be
 * 0..59, and the total must be at least 1 minute.
 */
fun parseReminderDelta(hoursText: String, minutesText: String): Int? {
    val hours = parseDigits(hoursText) ?: return null
    val minutes = parseDigits(minutesText) ?: return null

    if (hours > MAX_REMINDER_HOURS || minutes > 59) return null

    val total = hours * 60 + minutes
    return if (total >= 1) total else null
}

/** Parses a non-negative whole number made only of ASCII digits;
 * blank is 0, anything else is null. */
private fun parseDigits(text: String): Int? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0

    // Rejects signs ("-5", "+5") and non-ASCII digits
    // that toIntOrNull alone would accept.
    if (!trimmed.all { it in '0'..'9' }) return null

    // Null on overflow (e.g. a very long run of digits).
    return trimmed.toIntOrNull()
}
