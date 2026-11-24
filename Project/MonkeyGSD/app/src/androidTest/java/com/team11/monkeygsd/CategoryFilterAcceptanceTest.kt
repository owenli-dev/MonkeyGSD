package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Independent issue #33 system tests through MainActivity, ViewModel and Room.
 * DAO access only seeds fixtures and checks persistence through a fresh connection.
 * Run on a disposable emulator: setup/cleanup clear its task database.
 * Calendar fixtures use the device's date; avoid running across local midnight.
 */
@RunWith(AndroidJUnit4::class)
class CategoryFilterAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    // Literal acceptance expectations, independent of the production category/filter helpers.
    private val categories = listOf("School", "Work", "Personal", "Health", "Other")
    private val searchField = hasText("Search tasks") and hasSetTextAction()
    private val list = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
    private val selectable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")

    private fun task(name: String, category: String = "School", days: Long = 0,
                     hour: Int = 12, finished: Boolean = false) = Task(
        description = name, category = category,
        startDate = today.minusDays(7).atTime(9, 0).atZone(zone).toInstant().toEpochMilli() + 123,
        dueDate = today.plusDays(days).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli() + 456,
        isFinished = finished, reminderDeltaMinutes = 37
    )
    @Before fun resetDatabase() { db.clearAllTables() }
    @After fun cleanUp() { scenario?.close(); db.clearAllTables() }
    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNode(searchField).assertIsDisplayed()
        val next = tasks.filterNot { it.isFinished }.minByOrNull { it.dueDate }
        waitForText(next?.let { "Next up: ${it.description}" }
            ?: "No unfinished tasks. You're all caught up!")
    }
    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try { runBlocking { connection.taskDao().getAll().first() } }
        finally { connection.close() }
    }
    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
    private fun chip(label: String) = compose.onNode(hasText(label, substring = false) and selectable)
    private fun categoryButton() = compose.onNodeWithTag("categoryFilters")
    private fun categoryOption(category: String) =
        compose.onNodeWithTag("categoryFilterOption:$category")
    private fun assertCategoryLabel(label: String) {
        categoryButton().assertTextContains("$label ▼")
    }
    private fun choose(category: String) {
        categoryButton().performClick()
        categoryOption(category).performClick()
        // The menu deliberately stays open for multi-selection. Dismiss before using the list.
        pressBack()
    }
    private fun day(label: String) { chip(label).performClick() }
    private fun search(query: String) { compose.onNode(searchField).performTextReplacement(query) }
    private fun clearFilters() { compose.onNodeWithText("Clear filters").performClick() }
    private fun showRow(name: String) {
        compose.onNode(list).performScrollToNode(hasText(name, substring = false))
        compose.onNodeWithText(name).assertIsDisplayed()
    }
    private fun absent(name: String) { compose.onNodeWithText(name, substring = false).assertDoesNotExist() }
    private fun button(label: String, inDialog: Boolean = false) =
        hasText(label, substring = false) and hasClickAction() and
            if (inDialog) hasAnyAncestor(isDialog()) else !hasAnyAncestor(isDialog())

    @Test fun dropdownOffersEveryCategoryWithNoInitialSelection() {
        launchWith(task("Read notes"))
        assertCategoryLabel("Category")
        categoryButton().performClick()
        categories.forEach { categoryOption(it).assertIsDisplayed() }
        compose.onAllNodes(hasAnyAncestor(isPopup()) and hasClickAction()).assertCountEquals(5)
        pressBack()
        absent("Clear filters")
        showRow("Read notes")
    }
    @Test fun menuStaysOpenForMultipleChoicesAndSummaryTracksSelections() {
        launchWith(task("Personal task", "Personal", hour = 8),
            task("School task", hour = 9), task("Work task", "Work", hour = 10))
        categoryButton().performClick()
        categoryOption("School").performClick()
        categoryOption("Work").assertIsDisplayed().performClick()
        categoryOption("Other").assertIsDisplayed()
        pressBack()
        assertCategoryLabel("2 categories")
        showRow("School task"); showRow("Work task"); absent("Personal task")
        choose("School")
        assertCategoryLabel("Work")
        showRow("Work task"); absent("School task")
        choose("Work")
        assertCategoryLabel("Category")
        absent("Clear filters")
        showRow("Personal task")
    }
    @Test fun dismissingTheMenuWithoutPickingDoesNotFilterOrChangeStorage() {
        launchWith(task("School task", hour = 8), task("Work task", "Work", hour = 10))
        val before = storedTasks()
        categoryButton().performClick()
        categoryOption("Other").assertIsDisplayed()
        pressBack()
        assertCategoryLabel("Category")
        absent("Clear filters")
        showRow("School task"); showRow("Work task")
        assertEquals(before, storedTasks())
    }
    @Test fun selectingAndTogglingOffOneCategoryFiltersAndRestoresTheList() {
        launchWith(task("School notes", hour = 9), task("Work meeting", "Work", hour = 10))
        choose("Work")
        assertCategoryLabel("Work")
        showRow("Work meeting")
        absent("School notes")
        choose("Work")
        assertCategoryLabel("Category")
        absent("Clear filters")
        showRow("School notes"); showRow("Work meeting")
    }
    @Test fun multipleCategoriesUseAnyMatchAndDeselectIndependently() {
        launchWith(task("Personal call", "Personal", hour = 8),
            task("School notes", hour = 9), task("Work meeting", "Work", hour = 10))
        choose("School"); choose("Work")
        assertCategoryLabel("2 categories")
        showRow("School notes"); showRow("Work meeting"); absent("Personal call")
        choose("School")
        assertCategoryLabel("Work")
        showRow("Work meeting"); absent("School notes"); absent("Personal call")
    }
    @Test fun categoryOnlyFilteringKeepsFinishedAndUnfinishedTasks() {
        launchWith(task("Finished notes", finished = true, hour = 9), task("Read notes", hour = 10))
        choose("School")
        showRow("Finished notes"); showRow("Read notes")
    }
    @Test fun legacyCategoriesMatchTheirDisplayWithoutRewritingStorage() {
        launchWith(task("Old school task", " school ", hour = 9),
            task("Old physics task", "Physics", hour = 10), task("Blank category task", "", hour = 11))
        val before = storedTasks()
        choose("Other")
        showRow("Old physics task"); showRow("Blank category task"); absent("Old school task")
        choose("Other"); choose("School")
        showRow("Old school task"); absent("Old physics task"); absent("Blank category task")
        assertEquals(before, storedTasks())
    }
    @Test fun categoryTodayAndSearchMustAllMatch() {
        launchWith(task("Report at work", "Work", hour = 8),
            task("Report finished", hour = 9, finished = true),
            task("Report tomorrow", days = 1, hour = 10), task("Report today", hour = 11))
        choose("School"); day("Today"); search("rEpOrT")
        showRow("Report today")
        absent("Report at work"); absent("Report finished"); absent("Report tomorrow")
    }
    @Test fun tomorrowAndCategoryExcludeTodayAndOtherCategories() {
        launchWith(task("School today", hour = 8), task("Work tomorrow", "Work", days = 1, hour = 9),
            task("School tomorrow", days = 1, hour = 10))
        day("Tomorrow"); choose("School")
        showRow("School tomorrow"); absent("School today"); absent("Work tomorrow")
    }
    @Test fun bothDaysAndMultipleCategoriesUseUnionWithinEachFilter() {
        launchWith(task("Personal today", "Personal", hour = 8), task("School later", days = 2, hour = 9),
            task("School today", hour = 10), task("Work tomorrow", "Work", days = 1, hour = 11))
        choose("School"); choose("Work"); day("Today"); day("Tomorrow"); search(" ")
        showRow("School today"); showRow("Work tomorrow")
        absent("Personal today"); absent("School later")
    }
    @Test fun clearingSearchAloneLeavesTheCategoryFilterActive() {
        launchWith(task("Work report", "Work", hour = 8), task("School report", hour = 9),
            task("School notes", hour = 10))
        choose("School"); search("report")
        showRow("School report"); absent("Work report"); absent("School notes")
        compose.onNode(button("Clear")).performClick()
        assertCategoryLabel("School")
        showRow("School report"); showRow("School notes"); absent("Work report")
    }
    @Test fun emptyCategoryExplainsTheStateAndKeepsGlobalNextUp() {
        launchWith(task("School next", hour = 8), task("Work later", "Work", hour = 10))
        choose("Health")
        compose.onNodeWithText("No tasks in the selected categories").assertIsDisplayed()
        compose.onNodeWithText("Next up: School next").assertIsDisplayed()
        absent("School next"); absent("Work later")
        clearFilters(); showRow("School next")
    }
    @Test fun emptyCombinedFiltersAndNoMatchSearchHaveClearMessages() {
        launchWith(task("School tomorrow", days = 1))
        choose("School"); day("Today")
        compose.onNodeWithText("No unfinished tasks match the selected filters").assertIsDisplayed()
        search("missing")
        compose.onNodeWithText("No tasks match \"missing\"").assertIsDisplayed()
        compose.onNodeWithText("Next up: School tomorrow").assertIsDisplayed()
    }
    @Test fun anEmptyDatabaseRemainsUsableWhenCategoriesAreSelected() {
        launchWith()
        choose("Other")
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
        compose.onNodeWithText("No unfinished tasks. You're all caught up!").assertIsDisplayed()
        clearFilters()
        assertCategoryLabel("Category")
        absent("Clear filters")
        assertEquals(emptyList<Task>(), storedTasks())
    }
    @Test fun clearFiltersResetsBothDaysSearchAndAllCategoriesTogether() {
        launchWith(task("Personal unrelated", "Personal", hour = 8),
            task("School report", hour = 9), task("Work tomorrow", "Work", days = 1))
        choose("School"); choose("Work"); day("Today"); day("Tomorrow"); search("report")
        showRow("School report")
        clearFilters()
        chip("Today").assertIsNotSelected(); chip("Tomorrow").assertIsNotSelected()
        assertCategoryLabel("Category")
        // All three rows are checked: a stale query would still hide two of them.
        showRow("Personal unrelated"); showRow("School report"); showRow("Work tomorrow")
        absent("Clear filters")
    }
    @Test fun filtersSurviveActivityRecreationWithoutChangingSavedTasks() {
        launchWith(task("Work report", "Work", hour = 8), task("School report", hour = 9),
            task("School report tomorrow", days = 1))
        val before = storedTasks()
        choose("School"); day("Today"); search("report")
        scenario!!.recreate()
        waitForText("School report")
        assertCategoryLabel("School"); chip("Today").assertIsSelected()
        compose.onNode(searchField).assertTextContains("report")
        showRow("School report"); absent("Work report"); absent("School report tomorrow")
        assertEquals(before, storedTasks())
    }
    @Test fun filteringAndReopeningPreserveEveryStoredTaskField() {
        launchWith(task("Legacy task", "Physics", hour = 8),
            task("School task", hour = 9, finished = true), task("Work task", "Work", days = 1))
        val before = storedTasks()
        choose("Other"); day("Tomorrow"); search("not found"); clearFilters()
        assertEquals(before, storedTasks())
        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Next up: Legacy task")
        showRow("Legacy task"); showRow("School task"); showRow("Work task")
        assertEquals(before, storedTasks())
    }
    private fun pickCategoryInForm(category: String) {
        compose.onNode(hasContentDescription("Choose category") and hasClickAction())
            .performScrollTo().performClick()
        compose.onNode(hasText(category) and hasClickAction() and !selectable).performClick()
    }
    private fun addTask(name: String, category: String) {
        compose.onNode(button("Add task")).performClick()
        compose.onNodeWithText("Description").performScrollTo().performTextReplacement(name)
        pickCategoryInForm(category)
        compose.onNodeWithText("Due date").performScrollTo()
            .performTextReplacement(today.plusDays(2).atTime(18, 0).format(inputFormat))
        compose.onNode(button("Add", inDialog = true)).performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.waitUntil(10_000) { storedTasks().any { it.description == name } }
    }
    @Test fun addedTasksEnterTheFilteredListOnlyWhenTheirCategoryMatches() {
        launchWith()
        choose("School")
        addTask("Work meeting", "Work")
        absent("Work meeting")
        compose.onNodeWithText("No tasks in the selected categories").assertIsDisplayed()
        addTask("School homework", "School")
        showRow("School homework"); absent("Work meeting")
        assertCategoryLabel("School")
        assertEquals(setOf("Work meeting", "School homework"), storedTasks().map { it.description }.toSet())
    }
    @Test fun editingACategoryMovesTheTaskOutOfTheActiveFilter() {
        launchWith(task("Change this task", hour = 8), task("Keep this task", hour = 10))
        choose("School")
        compose.onAllNodes(button("Edit"))[0].performClick()
        pickCategoryInForm("Work")
        compose.onNode(button("Save", inDialog = true)).performClick()
        compose.waitUntil(10_000) { storedTasks().first().category == "Work" }
        showRow("Keep this task"); absent("Change this task")
        clearFilters(); showRow("Change this task")
        assertEquals("Work", storedTasks().single { it.description == "Change this task" }.category)
    }
    @Test fun deletingAFilteredDuplicateKeepsTheHiddenTaskAfterReopening() {
        launchWith(task("Same description", "Work", hour = 8), task("Same description", "School", hour = 10))
        val before = storedTasks()
        choose("School")
        compose.onAllNodesWithText("Same description").assertCountEquals(1)
        compose.onNode(button("Delete")).performClick()
        compose.onNode(button("Delete", inDialog = true)).performClick()
        compose.waitUntil(10_000) { storedTasks().size == 1 }
        compose.onNodeWithText("No tasks in the selected categories").assertIsDisplayed()
        assertEquals(before.filter { it.category == "Work" }, storedTasks())
        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Next up: Same description")
        showRow("Same description")
        compose.onNodeWithText("Category: Work").assertIsDisplayed()
        assertEquals(before.filter { it.category == "Work" }, storedTasks())
    }
}
