package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for searchTasks(). */
class TaskSearchTest {
    private fun task(id: Int, description: String, category: String = "School") = Task(
        id = id,
        description = description,
        category = category,
        startDate = 0L,
        dueDate = id * 1_000L
    )

    private val lab = task(1, "Finish SE 101 lab", "School")
    private val groceries = task(2, "Buy groceries", "Personal")
    private val gym = task(3, "Gym session", "Health")
    private val all = listOf(lab, groceries, gym)

    @Test
    fun emptyQueryReturnsEveryTask() {
        assertEquals(all, searchTasks(all, ""))
    }

    @Test
    fun blankQueryReturnsEveryTask() {
        assertEquals(all, searchTasks(all, "   "))
    }

    @Test
    fun matchesPartOfTheDescription() {
        assertEquals(listOf(groceries), searchTasks(all, "grocer"))
    }

    @Test
    fun matchesTheWholeDescription() {
        assertEquals(listOf(gym), searchTasks(all, "Gym session"))
    }

    @Test
    fun matchingIgnoresLetterCase() {
        assertEquals(listOf(lab), searchTasks(all, "se 101 LAB"))
    }

    @Test
    fun categoryIsNotSearched() {
        assertTrue(searchTasks(all, "Health").isEmpty())
    }

    @Test
    fun surroundingSpacesAreIgnored() {
        assertEquals(listOf(gym), searchTasks(all, "  gym  "))
    }

    @Test
    fun noMatchGivesAnEmptyList() {
        assertTrue(searchTasks(all, "zzz").isEmpty())
    }

    @Test
    fun searchingAnEmptyListGivesAnEmptyList() {
        assertTrue(searchTasks(emptyList(), "lab").isEmpty())
    }

    @Test
    fun matchesKeepTheirOriginalOrder() {
        val studyA = task(4, "Study chapter 1")
        val studyB = task(5, "Study chapter 2")
        val tasks = listOf(studyB, gym, studyA)
        assertEquals(listOf(studyB, studyA), searchTasks(tasks, "study"))
    }

    @Test
    fun searchDoesNotChangeTheInputList() {
        val tasks = all.toList()
        searchTasks(tasks, "lab")
        assertEquals(all, tasks)
    }
}
