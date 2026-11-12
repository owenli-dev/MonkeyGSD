package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for nextTask() (issue #17, FR5 and FR6). */
class NextTaskTest {
    private val hour = 60 * 60 * 1000L
    private val day = 24 * hour

    // Jan 21 2030 00:00 UTC; the exact base does not matter, only the order.
    private val jan21 = 1_895_011_200_000L

    private fun task(id: Int, dueDate: Long, isFinished: Boolean = false) = Task(
        id = id,
        description = "Task $id",
        category = "School",
        startDate = 0L,
        dueDate = dueDate,
        isFinished = isFinished
    )

    @Test
    fun noTasksMeansNoNextTask() {
        assertNull(nextTask(emptyList()))
    }

    @Test
    fun allFinishedMeansNoNextTask() {
        val tasks = listOf(
            task(1, jan21, isFinished = true),
            task(2, jan21 + day, isFinished = true)
        )
        assertNull(nextTask(tasks))
    }

    @Test
    fun singleUnfinishedTaskIsNext() {
        val only = task(1, jan21)
        assertEquals(only, nextTask(listOf(only)))
    }

    @Test
    fun earliestDueDateWinsRegardlessOfListOrder() {
        val later = task(1, jan21 + 2 * day)
        val earliest = task(2, jan21)
        val middle = task(3, jan21 + day)
        assertEquals(earliest, nextTask(listOf(later, earliest, middle)))
    }

    @Test
    fun timeOfDayDecidesBetweenTasksOnTheSameDay() {
        val midnight = task(1, jan21 + day - 60_000L)   // 11:59 PM
        val fourPm = task(2, jan21 + 16 * hour)          // 4:00 PM
        assertEquals(fourPm, nextTask(listOf(midnight, fourPm)))
    }

    @Test
    fun finishedTasksAreSkippedEvenIfDueEarlier() {
        val finishedEarly = task(1, jan21, isFinished = true)
        val unfinishedLater = task(2, jan21 + day)
        assertEquals(unfinishedLater, nextTask(listOf(finishedEarly, unfinishedLater)))
    }

    @Test
    fun overdueUnfinishedTaskIsStillNext() {
        val overdue = task(1, 0L)   // due in 1970
        val future = task(2, jan21)
        assertEquals(overdue, nextTask(listOf(future, overdue)))
    }

    @Test
    fun sameDueTimeIsBrokenByLowestId() {
        val second = task(7, jan21)
        val first = task(3, jan21)
        assertEquals(first, nextTask(listOf(second, first)))
    }
}
