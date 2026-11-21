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

    private val minute = 60 * 1000L

    // Defaults to the 1 hour lead time the original tests assume.
    private fun task(
        dueDate: Long,
        isFinished: Boolean = false,
        reminderDeltaMinutes: Int = 60
    ) = Task(
        id = 1,
        description = "Task",
        category = "School",
        startDate = 0L,
        dueDate = dueDate,
        isFinished = isFinished,
        reminderDeltaMinutes = reminderDeltaMinutes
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

    @Test
    fun twoHourDeltaRemindsTwoHoursBeforeDeadline() {
        val due = now + 5 * hour
        assertEquals(due - 2 * hour, reminderTimeFor(task(due, reminderDeltaMinutes = 120), now))
    }

    @Test
    fun oneMinuteDeltaRemindsOneMinuteBeforeDeadline() {
        val due = now + 5 * hour
        assertEquals(due - minute, reminderTimeFor(task(due, reminderDeltaMinutes = 1), now))
    }

    @Test
    fun shortDeltaKeepsAReminderForATaskDueInUnderAnHour() {
        // With the default 1 hour delta this task would have no reminder.
        val due = now + 30 * minute
        assertEquals(due - 5 * minute, reminderTimeFor(task(due, reminderDeltaMinutes = 5), now))
    }

    @Test
    fun deltaEqualToTimeUntilDueHasNoReminder() {
        assertNull(reminderTimeFor(task(now + 90 * minute, reminderDeltaMinutes = 90), now))
    }

    @Test
    fun deltaLargerThanTimeUntilDueHasNoReminder() {
        assertNull(reminderTimeFor(task(now + hour, reminderDeltaMinutes = 120), now))
    }

    @Test
    fun customDeltaReminderOneMillisecondInTheFutureIsStillScheduled() {
        val due = now + 30 * minute + 1
        assertEquals(now + 1, reminderTimeFor(task(due, reminderDeltaMinutes = 30), now))
    }

    @Test
    fun finishedTaskHasNoReminderWithACustomDelta() {
        val finished = task(now + 5 * hour, isFinished = true, reminderDeltaMinutes = 30)
        assertNull(reminderTimeFor(finished, now))
    }

    @Test
    fun changingTheDeltaChangesTheReminderTime() {
        val due = now + 5 * hour
        val original = task(due)
        assertEquals(due - hour, reminderTimeFor(original, now))
        assertEquals(due - 15 * minute, reminderTimeFor(original.copy(reminderDeltaMinutes = 15), now))
    }

    @Test
    fun largestFormDeltaDoesNotOverflow() {
        // 9999 hours 59 minutes is over Int.MAX_VALUE in milliseconds,
        // so this fails if the conversion is done in Int arithmetic.
        val delta = MAX_REMINDER_HOURS * 60 + 59
        val due = now + delta * minute + minute
        assertEquals(now + minute, reminderTimeFor(task(due, reminderDeltaMinutes = delta), now))
    }
}
