package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for `reminderTimeFor`, which returns a reminder
 * some set time before an unfinished task's deadline. */
class ReminderTimeTest {
    private val hour = 60 * 60 * 1000L

    // The exact base does not matter, only the offsets,
    // so set now to Unix Epoch for convenience.
    private val now = 0L;

    private fun task(dueDate: Long, isFinished: Boolean = false) = Task(
        id = 1,
        description = "Task",
        category = "School",
        startDate = 0L,
        dueDate = dueDate,
        isFinished = isFinished
    )

    @Test
    fun unfinishedTaskDueMoreThanAnHourAwayRemindsOneHourBeforeDeadline() {
        val due = now + 5 * hour
        assertEquals(due - hour, reminderTimeFor(task(due), now))
    }

    @Test
    fun reminderTimeOneMillisecondInTheFutureIsStillScheduled() {
        val due = now + hour + 1
        assertEquals(now + 1, reminderTimeFor(task(due), now))
    }

    @Test
    fun reminderTimeExactlyNowIsNotScheduled() {
        assertNull(reminderTimeFor(task(now + hour), now))
    }

    @Test
    fun taskDueInUnderAnHourHasNoReminder() {
        assertNull(reminderTimeFor(task(now + 30 * 60_000L), now))
    }

    @Test
    fun overdueTaskHasNoReminder() {
        assertNull(reminderTimeFor(task(now - 2 * hour), now))
    }

    @Test
    fun taskDueRightNowHasNoReminder() {
        assertNull(reminderTimeFor(task(now), now))
    }

    @Test
    fun finishedTaskHasNoReminderEvenIfDueFarInTheFuture() {
        assertNull(reminderTimeFor(task(now + 5 * hour, isFinished = true), now))
    }

    @Test
    fun reopeningAFinishedTaskRestoresItsReminder() {
        val due = now + 5 * hour
        val finished = task(due, isFinished = true)
        assertNull(reminderTimeFor(finished, now))
        assertEquals(due - hour, reminderTimeFor(finished.copy(isFinished = false), now))
    }

    @Test
    fun changingTheDeadlineChangesTheReminderTime() {
        val original = task(now + 5 * hour)
        val moved = original.copy(dueDate = now + 8 * hour)
        assertEquals(now + 7 * hour, reminderTimeFor(moved, now))
    }

    @Test
    fun movingTheDeadlineInsideTheLastHourRemovesTheReminder() {
        val original = task(now + 5 * hour)
        val moved = original.copy(dueDate = now + hour / 2)
        assertNull(reminderTimeFor(moved, now))
    }
}
