package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Independent acceptance tests for issue #18 (Today / Tomorrow views, FR8 and FR9),
 * written from the user story rather than the implementation.
 * Each test drives the real app and checks what the user sees.
 * Run on a disposable emulator: each test clears the application's task data.
 * Avoid running right before midnight, since "today" is the device's current date.
 */
@RunWith(AndroidJUnit4::class)
class TodayTomorrowAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val tomorrow = today.plusDays(1)
    private val inputFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private fun rowButton(label: String): SemanticsMatcher =
        hasText(label, substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())

    private fun dialogButton(label: String): SemanticsMatcher =
        hasText(label, substring = false) and hasClickAction() and hasAnyAncestor(isDialog())

    private fun millis(day: LocalDate, hour: Int, minute: Int = 0) =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun task(
        name: String,
        due: Long,
        category: String = "School",
        start: Long = millis(today.minusDays(7), 9),
        finished: Boolean = false
    ) = Task(description = name, category = category, startDate = start, dueDate = due, isFinished = finished)

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(rowButton("Delete")).fetchSemanticsNodes().size == tasks.size
        }
    }

    private fun waitUntilShown(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun storedTasks(): List<Task> = runBlocking { db.taskDao().getAll().first() }

    private fun fill(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    }

    @Test fun todayShowsOnlyTasksDueTodayNotOverdueOrLaterOnes() {
        launchWith(
            task("Overdue essay", millis(today.minusDays(1), 17)),
            task("Lab due today", millis(today, 17)),
            task("Quiz tomorrow", millis(tomorrow, 9)),
            task("Project in two days", millis(today.plusDays(2), 9))
        )

        compose.onNodeWithText("Today").performClick()

        compose.onNodeWithText("Lab due today").assertIsDisplayed()
        compose.onNodeWithText("Overdue essay").assertDoesNotExist()
        compose.onNodeWithText("Quiz tomorrow").assertDoesNotExist()
        compose.onNodeWithText("Project in two days").assertDoesNotExist()
    }

    @Test fun dayBoundariesFollowTheDueDateNotTheStartDate() {
        launchWith(
            task("Due at midnight today", millis(today, 0, 0)),
            task("Due last minute today", millis(today, 23, 59)),
            task("Due midnight tomorrow", millis(tomorrow, 0, 0), start = millis(today, 8)),
            task("Started today due next week", millis(today.plusDays(7), 9), start = millis(today, 8))
        )

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Due at midnight today").assertIsDisplayed()
        compose.onNodeWithText("Due last minute today").assertIsDisplayed()
        compose.onNodeWithText("Due midnight tomorrow").assertDoesNotExist()
        compose.onNodeWithText("Started today due next week").assertDoesNotExist()

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNodeWithText("Due midnight tomorrow").assertIsDisplayed()
        compose.onNodeWithText("Due at midnight today").assertDoesNotExist()
        compose.onNodeWithText("Due last minute today").assertDoesNotExist()
    }

    @Test fun duplicateDescriptionsAreFilteredByTheirOwnDueDates() {
        launchWith(
            task("Study", millis(today, 18), category = "School"),
            task("Study", millis(tomorrow, 18), category = "Work")
        )

        compose.onNodeWithText("Today").performClick()

        assertEquals(1, compose.onAllNodesWithText("Study").fetchSemanticsNodes().size)
        compose.onNodeWithText("Category: School").assertIsDisplayed()
        compose.onNodeWithText("Category: Work").assertDoesNotExist()
    }

    @Test fun filteredTasksStayInDueDateOrder() {
        launchWith(
            task("Evening task", millis(today, 20)),
            task("Morning task", millis(today, 8)),
            task("Tomorrow task", millis(tomorrow, 7))
        )

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()

        fun top(text: String) =
            compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("Morning task") < top("Evening task"))
        assertTrue(top("Evening task") < top("Tomorrow task"))
    }

    @Test fun taskAddedThroughTheFormAppearsUnderTheMatchingFilter() {
        launchWith(task("Existing task", millis(today.plusDays(5), 9)))
        compose.onNodeWithText("Today").performClick()
        waitUntilShown("No unfinished tasks due today")

        compose.onNode(rowButton("Add task")).performClick()
        fill("Description", "Added for today")
        compose.pickCategory("School")
        fill("Due date", today.atTime(18, 0).format(inputFormat))
        compose.onNode(dialogButton("Add")).performClick()
        waitUntilShown("Added for today")
        compose.onNodeWithText("Added for today").assertIsDisplayed()

        compose.onNode(rowButton("Add task")).performClick()
        fill("Description", "Added for tomorrow")
        compose.pickCategory("School")
        fill("Due date", tomorrow.atTime(18, 0).format(inputFormat))
        compose.onNode(dialogButton("Add")).performClick()
        compose.waitUntil(10_000) { storedTasks().size == 3 }
        compose.onNodeWithText("Added for tomorrow").assertDoesNotExist()
    }

    @Test fun editingTheDueDateMovesTheTaskBetweenFilters() {
        launchWith(task("Move me", millis(today, 15)))
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Move me").assertIsDisplayed()

        compose.onAllNodes(rowButton("Edit"))[0].performClick()
        fill("Due date", tomorrow.atTime(15, 0).format(inputFormat))
        compose.onNode(dialogButton("Save")).performClick()
        waitUntilGone("Move me")
        compose.onNodeWithText("No unfinished tasks due today").assertIsDisplayed()

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNodeWithText("Move me").assertIsDisplayed()
    }

    @Test fun deletingATaskWhileFilteredRemovesOnlyThatTask() {
        launchWith(
            task("Delete this one", millis(today, 9)),
            task("Keep this one", millis(today, 18)),
            task("Not today", millis(tomorrow, 9))
        )
        compose.onNodeWithText("Today").performClick()

        compose.onAllNodes(rowButton("Delete"))[0].performClick()
        compose.onNode(dialogButton("Delete")).performClick()
        waitUntilGone("Delete this one")

        compose.onNodeWithText("Keep this one").assertIsDisplayed()
        assertEquals(listOf("Keep this one", "Not today"), storedTasks().map { it.description })
    }
}
