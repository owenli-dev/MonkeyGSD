package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Independent system tests derived from issue #26's user story and acceptance criteria.
 * Searches and task changes go through the real MainActivity UI, ViewModel and Room.
 * The DAO only seeds fixtures; fresh database connections verify persisted results.
 * Run on a disposable emulator: setup/cleanup clear its task database.
 * Date-filter scenarios use the device's calendar date; avoid running across midnight.
 */
@RunWith(AndroidJUnit4::class)
class SearchTasksAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    private val searchField = hasText("Search tasks") and hasSetTextAction()

    private fun millis(day: LocalDate, hour: Int = 12) =
        day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun task(
        description: String,
        day: LocalDate = today,
        hour: Int = 12,
        category: String = "School",
        finished: Boolean = false
    ) = Task(
        description = description,
        category = category,
        startDate = millis(today.minusDays(7), 9) + 123,
        dueDate = millis(day, hour) + 456,
        isFinished = finished
    )

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNode(searchField).assertIsDisplayed()
        if (tasks.isNotEmpty()) {
            // Wait for the stored list, rather than the ViewModel's initial empty value.
            waitForText(tasks.minBy { it.dueDate }.description)
        }
    }

    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    private fun search(query: String) {
        // No IME submit action: the acceptance criterion requires live results.
        compose.onNode(searchField).performTextReplacement(query)
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForNoText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun showRow(description: String) {
        // The category chips scroll horizontally too; target the task list specifically.
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText(description, substring = false))
        compose.onNodeWithText(description).assertIsDisplayed()
    }

    private fun button(label: String, inDialog: Boolean = false): SemanticsMatcher =
        hasText(label, substring = false) and hasClickAction() and
            if (inDialog) hasAnyAncestor(isDialog()) else !hasAnyAncestor(isDialog())

    private fun change(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    }

    private fun addThroughForm(description: String, day: LocalDate) {
        compose.onNode(button("Add task")).performClick()
        change("Description", description)
        compose.pickCategory("School")
        change("Start date", today.minusDays(1).atTime(9, 0).format(inputFormat))
        change("Due date", day.atTime(18, 0).format(inputFormat))
        compose.onNode(button("Add", inDialog = true)).performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test fun labelledSearchMatchesPartialAndWholeDescriptionsIgnoringCase() {
        launchWith(task("Buy groceries", hour = 9), task("Prepare CHE102 review", hour = 10))

        search("cHe102")
        compose.onNodeWithText("Prepare CHE102 review").assertIsDisplayed()
        compose.onNodeWithText("Buy groceries").assertDoesNotExist()

        search("PREPARE CHE102 REVIEW")
        compose.onNodeWithText("Prepare CHE102 review").assertIsDisplayed()
        compose.onNodeWithText("Buy groceries").assertDoesNotExist()
    }

    @Test fun replacingSearchTextUpdatesResultsWithoutSubmitting() {
        launchWith(task("Math exercise", hour = 9), task("Physics lab", hour = 10))
        search("math")
        compose.onNodeWithText("Math exercise").assertIsDisplayed()
        compose.onNodeWithText("Physics lab").assertDoesNotExist()

        search("physics")
        compose.onNodeWithText("Physics lab").assertIsDisplayed()
        compose.onNodeWithText("Math exercise").assertDoesNotExist()

        search("nothing matches")
        compose.onNodeWithText("No tasks match \"nothing matches\"").assertIsDisplayed()
        search("math")
        compose.onNodeWithText("Math exercise").assertIsDisplayed()
    }

    @Test fun clearingAndEmptySearchRestoreAllTasksIncludingFinishedOnes() {
        launchWith(task("Read chapter", hour = 9), task("Read rubric", hour = 10, finished = true))
        search("chapter")
        compose.onNodeWithText("Read rubric").assertDoesNotExist()
        compose.onNode(button("Clear")).performClick()
        showRow("Read chapter")
        showRow("Read rubric")
        compose.onNode(button("Clear")).assertDoesNotExist()

        search("rubric")
        compose.onNodeWithText("Read chapter").assertDoesNotExist()
        search("")
        showRow("Read chapter")
        showRow("Read rubric")
    }

    @Test fun surroundingSpacesAreIgnoredAndWhitespaceOnlyActsAsEmptySearch() {
        launchWith(task("Physics lab", hour = 9), task("Buy groceries", hour = 10))
        search("  PHYSICS  ")
        compose.onNodeWithText("Physics lab").assertIsDisplayed()
        compose.onNodeWithText("Buy groceries").assertDoesNotExist()

        search("   ")
        showRow("Physics lab")
        showRow("Buy groceries")
    }

    @Test fun categoryTextDoesNotCountAsADescriptionMatch() {
        launchWith(task("Buy milk", hour = 9, category = "Physics"), task("Physics lab", hour = 10))
        search("physics")
        compose.onNodeWithText("Physics lab").assertIsDisplayed()
        compose.onNodeWithText("Buy milk").assertDoesNotExist()
    }

    @Test fun punctuationIsMatchedLiterallyRatherThanAsWildcardsOrAnExpression() {
        launchWith(task("Read 500 draft v2", hour = 9), task("Read 50%_draft's [v2]", hour = 10))
        val before = storedTasks()
        for (query in listOf("%", "_", "'", "[v2]")) {
            search(query)
            compose.onNodeWithText("Read 50%_draft's [v2]").assertIsDisplayed()
            compose.onNodeWithText("Read 500 draft v2").assertDoesNotExist()
        }
        assertEquals(before, storedTasks())
    }

    @Test fun noMatchesShowsTheQueryAndClearingRecoversTheList() {
        launchWith(task("Submit essay"))
        search("missing task")
        compose.onNodeWithText("No tasks match \"missing task\"").assertIsDisplayed()
        compose.onNodeWithText("Submit essay").assertDoesNotExist()
        compose.onNode(button("Clear")).performClick()
        compose.onNodeWithText("Submit essay").assertIsDisplayed()
        compose.onNodeWithText("No tasks match \"missing task\"").assertDoesNotExist()
    }

    @Test fun searchingAnEmptyDatabaseKeepsAClearEmptyStateAndCanBeCleared() {
        launchWith()
        search("missing task")
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
        compose.onNode(button("Clear")).performClick()
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
        assertTrue(storedTasks().isEmpty())
    }

    @Test fun searchIntersectsTodayTomorrowAndTheirUnion() {
        launchWith(
            task("Errand today", hour = 8),
            task("Math today", hour = 9),
            task("Math tomorrow", today.plusDays(1), 9),
            task("Math later", today.plusDays(2), 9)
        )
        search("math")
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Math today").assertIsDisplayed()
        compose.onNodeWithText("Errand today").assertDoesNotExist()
        compose.onNodeWithText("Math tomorrow").assertDoesNotExist()
        compose.onNodeWithText("Math later").assertDoesNotExist()

        compose.onNodeWithText("Tomorrow").performClick()
        showRow("Math today")
        showRow("Math tomorrow")
        compose.onNodeWithText("Math later").assertDoesNotExist()

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Math tomorrow").assertIsDisplayed()
        compose.onNodeWithText("Math today").assertDoesNotExist()
        compose.onNodeWithText("Math later").assertDoesNotExist()
    }

    @Test fun clearingSearchPreservesTheDateFilterAndExcludesFinishedTasks() {
        launchWith(
            task("Lab unfinished", hour = 9),
            task("Lab completed", hour = 10, finished = true),
            task("Lab tomorrow", today.plusDays(1))
        )
        compose.onNodeWithText("Today").performClick()
        search("no match")
        compose.onNodeWithText("No tasks match \"no match\"").assertIsDisplayed()
        compose.onNode(button("Clear")).performClick()

        compose.onNodeWithText("Today").assertIsSelected()
        compose.onNodeWithText("Lab unfinished").assertIsDisplayed()
        compose.onNodeWithText("Lab completed").assertDoesNotExist()
        compose.onNodeWithText("Lab tomorrow").assertDoesNotExist()
        compose.onNodeWithText("Today").performClick()
        showRow("Lab completed")
        showRow("Lab tomorrow")
    }

    @Test fun editingADescriptionImmediatelyRemovesItFromTheActiveSearch() {
        launchWith(task("Groceries", hour = 8), task("Draft essay", hour = 9))
        val before = storedTasks()
        search("essay")
        compose.onNode(button("Edit")).performClick()
        change("Description", "Prepare presentation")
        compose.onNode(button("Save", inDialog = true)).performClick()
        waitForText("No tasks match \"essay\"")
        compose.onNodeWithText("Draft essay").assertDoesNotExist()
        compose.onNode(searchField).assertTextContains("essay")

        search("presentation")
        compose.onNodeWithText("Prepare presentation").assertIsDisplayed()
        assertEquals(
            before.map { if (it.description == "Draft essay") it.copy(description = "Prepare presentation") else it },
            storedTasks()
        )
    }

    @Test fun editingDueDateRefreshesTheIntersectionWithTheActiveSearch() {
        launchWith(task("Lab report"))
        search("lab")
        compose.onNodeWithText("Today").performClick()
        compose.onNode(button("Edit")).performClick()
        change("Due date", today.plusDays(1).atTime(12, 0).format(inputFormat))
        compose.onNode(button("Save", inDialog = true)).performClick()
        waitForText("No tasks match \"lab\"")
        compose.onNodeWithText("Lab report").assertDoesNotExist()

        compose.onNodeWithText("Tomorrow").performClick()
        waitForText("Lab report")
        compose.onNodeWithText("Lab report").assertIsDisplayed()
        compose.onNode(searchField).assertTextContains("lab")
    }

    @Test fun deletingOneDuplicateMatchKeepsTheOtherAndPersistsAfterReopening() {
        launchWith(
            task("Groceries", hour = 8),
            task("Study", hour = 9, category = "Health"),
            task("Study", hour = 10, category = "Work")
        )
        val before = storedTasks()
        search("study")
        compose.onAllNodes(button("Delete"))[0].performClick()
        compose.onNode(button("Delete", inDialog = true)).performClick()
        compose.waitUntil(10_000) { storedTasks().size == 2 }
        waitForNoText("Category: Health")
        compose.onNodeWithText("Study").assertIsDisplayed()
        compose.onNodeWithText("Category: Work").assertIsDisplayed()
        assertEquals(before.filter { it.category != "Health" }, storedTasks())

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Groceries")
        search("study")
        compose.onNodeWithText("Study").assertIsDisplayed()
        compose.onNodeWithText("Category: Health").assertDoesNotExist()
        assertEquals(before.filter { it.category != "Health" }, storedTasks())
    }

    @Test fun addingTasksThroughTheFormUpdatesSearchWithoutClearingIt() {
        launchWith(task("Groceries"))
        search("lab")
        addThroughForm("Lab report", today.plusDays(1))
        waitForText("Lab report")
        compose.onNodeWithText("Lab report").assertIsDisplayed()
        compose.onNodeWithText("Groceries").assertDoesNotExist()

        addThroughForm("Exercise", today.plusDays(2))
        compose.waitUntil(10_000) { storedTasks().size == 3 }
        compose.onNode(searchField).assertTextContains("lab")
        compose.onNodeWithText("Lab report").assertIsDisplayed()
        compose.onNodeWithText("Exercise").assertDoesNotExist()
    }

    @Test fun searchAndDateSelectionSurviveActivityRecreation() {
        launchWith(task("Groceries", hour = 8), task("Lab report", today.plusDays(1)))
        search("lab")
        compose.onNodeWithText("Tomorrow").performClick()
        scenario!!.recreate()
        waitForText("Lab report")

        compose.onNode(searchField).assertTextContains("lab")
        compose.onNodeWithText("Tomorrow").assertIsSelected()
        compose.onNodeWithText("Lab report").assertIsDisplayed()
        compose.onNodeWithText("Groceries").assertDoesNotExist()
    }

    @Test fun searchesDoNotChangeSavedDataOrTheGlobalNextCard() {
        launchWith(
            task("Overdue groceries", today.minusDays(1)),
            task("Project report", today.plusDays(1)),
            task("Finished reading", today, finished = true)
        )
        val before = storedTasks()
        for (query in listOf("project", "finished", "no match", "")) {
            search(query)
            compose.onNodeWithText("Next up: Overdue groceries").assertIsDisplayed()
            assertEquals(before, storedTasks())
        }
        search("project")
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("No tasks match \"project\"").assertIsDisplayed()
        compose.onNodeWithText("Next up: Overdue groceries").assertIsDisplayed()

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Overdue groceries")
        assertEquals(before, storedTasks())
        compose.onNodeWithText("Next up: Overdue groceries").assertIsDisplayed()
    }
}
