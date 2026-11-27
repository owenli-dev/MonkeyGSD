package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskCountsTest {
    private fun task(id: Int, finished: Boolean) = Task(
        id = id, description = "Task $id", category = "School",
        startDate = 0L, dueDate = 1_000L * id, isFinished = finished
    )

    @Test
    fun noTasksGivesZeroCompletedAndZeroOutstanding() {
        assertEquals(TaskCounts(completed = 0, outstanding = 0), taskCounts(emptyList()))
    }

    @Test
    fun unfinishedTasksAreOutstanding() {
        assertEquals(TaskCounts(0, 3), taskCounts(listOf(task(1, false), task(2, false), task(3, false))))
    }

    @Test
    fun finishedTasksAreCompleted() {
        assertEquals(TaskCounts(2, 0), taskCounts(listOf(task(1, true), task(2, true))))
    }

    @Test
    fun mixedListIsSplitIntoBothCounts() {
        val tasks = listOf(task(1, true), task(2, false), task(3, false), task(4, true), task(5, false))
        assertEquals(TaskCounts(completed = 2, outstanding = 3), taskCounts(tasks))
    }

    @Test
    fun countsAlwaysAddUpToTheNumberOfTasks() {
        val tasks = (1..10).map { task(it, it % 3 == 0) }
        val counts = taskCounts(tasks)
        assertEquals(tasks.size, counts.completed + counts.outstanding)
    }

    @Test
    fun finishingATaskMovesItFromOutstandingToCompleted() {
        val before = listOf(task(1, false), task(2, false))
        val after = listOf(task(1, true), task(2, false))
        assertEquals(TaskCounts(0, 2), taskCounts(before))
        assertEquals(TaskCounts(1, 1), taskCounts(after))
    }

    @Test
    fun countingDoesNotChangeTheList() {
        val tasks = listOf(task(1, true), task(2, false))
        val copy = tasks.toList()
        taskCounts(tasks)
        assertEquals(copy, tasks)
    }
}
