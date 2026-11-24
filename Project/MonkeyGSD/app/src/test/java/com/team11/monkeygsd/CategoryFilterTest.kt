package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for filterTasksByCategory(). */
class CategoryFilterTest {
    private fun task(id: Int, category: String) = Task(
        id = id, description = "Task $id", category = category,
        startDate = 0L, dueDate = id * 1_000L
    )

    private val school = task(1, "School")
    private val work = task(2, "Work")
    private val health = task(3, "Health")
    private val other = task(4, "Other")
    private val all = listOf(school, work, health, other)

    @Test
    fun noSelectionKeepsEveryTask() {
        assertEquals(all, filterTasksByCategory(all, emptyList()))
    }

    @Test
    fun oneCategoryKeepsOnlyItsTasks() {
        assertEquals(listOf(work), filterTasksByCategory(all, listOf("Work")))
    }

    @Test
    fun severalCategoriesKeepTasksInAnyOfThem() {
        assertEquals(listOf(school, health), filterTasksByCategory(all, listOf("Health", "School")))
    }

    @Test
    fun categoryWithNoTasksGivesAnEmptyList() {
        assertTrue(filterTasksByCategory(all, listOf("Personal")).isEmpty())
    }

    @Test
    fun olderFreeTextCategoryCountsAsOther() {
        val legacy = task(5, "Physics")
        assertEquals(listOf(other, legacy), filterTasksByCategory(all + legacy, listOf("Other")))
    }

    @Test
    fun differentlyCapitalisedOlderCategoryMatchesItsListedCategory() {
        val legacy = task(6, " school ")
        assertEquals(listOf(school, legacy), filterTasksByCategory(all + legacy, listOf("School")))
    }

    @Test
    fun matchesKeepTheirOriginalOrder() {
        val tasks = listOf(health, school, task(7, "Health"))
        assertEquals(listOf(health, tasks[2]), filterTasksByCategory(tasks, listOf("Health")))
    }

    @Test
    fun filteringDoesNotChangeTheInputList() {
        val tasks = all.toList()
        filterTasksByCategory(tasks, listOf("Work"))
        assertEquals(all, tasks)
    }

    @Test
    fun selectingEveryCategoryKeepsEveryTask() {
        assertEquals(all, filterTasksByCategory(all, TASK_CATEGORIES))
    }

    // ---- categoryFilterLabel (dropdown button text) ----

    @Test
    fun noSelectionLabelSaysCategory() {
        assertEquals("Category", categoryFilterLabel(emptyList()))
    }

    @Test
    fun oneSelectionLabelShowsItsName() {
        assertEquals("Health", categoryFilterLabel(listOf("Health")))
    }

    @Test
    fun severalSelectionsLabelShowsHowMany() {
        assertEquals("2 categories", categoryFilterLabel(listOf("Health", "School")))
    }

    // ---- hasActiveFilters (decides whether "Clear filters" is shown) ----

    @Test
    fun nothingSelectedMeansNoActiveFilters() {
        assertEquals(false, hasActiveFilters(false, false, "", emptyList()))
    }

    @Test
    fun blankSearchAloneIsNotAnActiveFilter() {
        assertEquals(false, hasActiveFilters(false, false, "   ", emptyList()))
    }

    @Test
    fun eachFilterOnItsOwnCountsAsActive() {
        assertEquals(true, hasActiveFilters(true, false, "", emptyList()))
        assertEquals(true, hasActiveFilters(false, true, "", emptyList()))
        assertEquals(true, hasActiveFilters(false, false, "lab", emptyList()))
        assertEquals(true, hasActiveFilters(false, false, "", listOf("School")))
    }
}
