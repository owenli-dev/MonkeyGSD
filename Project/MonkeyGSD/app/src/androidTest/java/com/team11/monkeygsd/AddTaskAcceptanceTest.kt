package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Issue #14 / FR2: a user can add a task with description, category, start/due
 * dates and finished status. All additions go through the real dialog,
 * MainActivity, TaskViewModel and on-device Room database; no task is seeded.
 * Duplicate descriptions are intentionally allowed by the issue discussion.
 *
 * Run only on a disposable test device: setup/cleanup clear the app's tasks.
 */
@RunWith(AndroidJUnit4::class)
class AddTaskAcceptanceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    private val displayFormat = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a")

    private data class Entry(
        val description: String = "Prepare SE 101 demo",
        val category: String = "School",
        val start: LocalDateTime = LocalDateTime.of(2030, 1, 20, 9, 15),
        val due: LocalDateTime = LocalDateTime.of(2030, 1, 21, 17, 2),
        val finished: Boolean = false
    )

    @Before
    fun startWithNoTasks() {
        db.clearAllTables()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
    }

    @After
    fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun openDialog() {
        compose.onNodeWithText("Add task").performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
    }

    private fun enter(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    }

    private fun fill(entry: Entry) {
        enter("Description", entry.description)
        compose.pickCategory(entry.category)
        enter("Start date", entry.start.format(inputFormat))
        enter("Due date", entry.due.format(inputFormat))
        if (entry.finished) {
            compose.onNode(isToggleable()).performScrollTo().performClick().assertIsOn()
        }
    }

    private fun submit() = compose.onNodeWithText("Add", substring = false).performClick()

    private fun waitForTask(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(description).fetchSemanticsNodes().isNotEmpty()
    }

    private fun addThroughUi(entry: Entry) {
        openDialog()
        fill(entry)
        submit()
        compose.onNode(isDialog()).assertDoesNotExist()
        waitForTask(entry.description)
    }

    // An independent connection verifies the UI saved to disk. Expected values
    // are calculated without calling the production parseDateTime function.
    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    private fun assertStored(entry: Entry, actual: Task) {
        assertTrue("A saved task has its own generated ID", actual.id > 0)
        assertEquals(
            Task(
                id = actual.id,
                description = entry.description,
                category = entry.category,
                startDate = entry.start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                dueDate = entry.due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                isFinished = entry.finished
            ),
            actual
        )
    }

    private fun assertShown(entry: Entry) {
        compose.onNodeWithText(entry.description).assertIsDisplayed()
        compose.onNodeWithText("Category: ${entry.category}").assertIsDisplayed()
        compose.onNodeWithText("Due: ${entry.due.format(displayFormat)}").assertIsDisplayed()
        compose.onNodeWithText(if (entry.finished) "Status: Finished" else "Status: Unfinished")
            .assertIsDisplayed()
    }

    private fun assertRejected() {
        compose.onNode(isDialog()).assertIsDisplayed()
        assertTrue("Rejected input must not create a task", storedTasks().isEmpty())
    }

    private fun assertDateError(label: String) = compose.onNodeWithText(label)
        .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))

    @Test
    fun addButtonOpensAllRequiredFieldsWithUnfinishedDefault() {
        openDialog()

        listOf("Description", "Category", "Start date", "Due date", "Finished").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        compose.onNode(isToggleable()).assertIsOff()
        compose.onNodeWithText("Description is required").assertDoesNotExist()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        assertTrue(storedTasks().isEmpty())
    }

    @Test
    fun addingUnfinishedTaskShowsAndStoresEveryEnteredField() {
        val entry = Entry()
        addThroughUi(entry)

        assertShown(entry)
        assertStored(entry, storedTasks().single())
    }

    @Test
    fun addingFinishedTaskShowsAndStoresEveryEnteredField() {
        val entry = Entry(description = "Completed reading", category = "Personal", finished = true)
        addThroughUi(entry)

        assertShown(entry)
        assertStored(entry, storedTasks().single())
    }

    @Test
    fun emptyDescriptionIsRejectedWithAnExplanation() {
        openDialog()
        fill(Entry(description = ""))
        submit()

        compose.onNodeWithText("Description is required").performScrollTo().assertIsDisplayed()
        assertRejected()
    }

    @Test
    fun whitespaceOnlyDescriptionIsRejectedWithAnExplanation() {
        openDialog()
        fill(Entry(description = "   "))
        submit()

        compose.onNodeWithText("Description is required").performScrollTo().assertIsDisplayed()
        assertRejected()
    }

    @Test
    fun blankStartDateIsRejectedWithoutSaving() {
        openDialog()
        fill(Entry())
        enter("Start date", "")
        submit()

        assertDateError("Start date")
        assertRejected()
    }

    @Test
    fun invalidStartDateCanBeCorrectedAndThenSaved() {
        val entry = Entry()
        openDialog()
        fill(entry)
        enter("Start date", "not a date")
        submit()

        assertDateError("Start date")
        assertRejected()

        enter("Start date", entry.start.format(inputFormat))
        submit()
        waitForTask(entry.description)
        assertShown(entry)
        assertStored(entry, storedTasks().single())
    }

    @Test
    fun blankDueDateIsRejectedWithoutSaving() {
        openDialog()
        fill(Entry())
        enter("Due date", "")
        submit()

        assertDateError("Due date")
        assertRejected()
    }

    @Test
    fun nonexistentDueDateCanBeCorrectedAndThenSaved() {
        val entry = Entry()
        openDialog()
        fill(entry)
        enter("Due date", "2030-02-29 17:02")
        submit()

        assertDateError("Due date")
        assertRejected()

        enter("Due date", entry.due.format(inputFormat))
        submit()
        waitForTask(entry.description)
        assertShown(entry)
        assertStored(entry, storedTasks().single())
    }

    @Test
    fun cancellingACompletedFormLeavesExistingTasksUnchanged() {
        val existing = Entry()
        addThroughUi(existing)
        val before = storedTasks()
        openDialog()
        fill(Entry(description = "Do not save this task", finished = true))
        compose.onNodeWithText("Cancel").performClick()

        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Do not save this task").assertDoesNotExist()
        assertShown(existing)
        assertEquals(before, storedTasks())
    }

    @Test
    fun duplicateDescriptionsAreSavedAsDistinctTasksWithTheirOwnDetails() {
        val first = Entry(description = "Study", category = "School")
        val second = Entry(
            description = "Study", category = "Personal",
            due = LocalDateTime.of(2030, 1, 22, 18, 30), finished = true
        )
        addThroughUi(first)
        addThroughUi(second)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Study").fetchSemanticsNodes().size == 2
        }

        compose.onAllNodesWithText("Study").assertCountEquals(2)
        compose.onNodeWithText("Status: Unfinished").assertIsDisplayed()
        compose.onNodeWithText("Status: Finished").assertIsDisplayed()
        val saved = storedTasks()
        assertEquals(2, saved.size)
        assertEquals(2, saved.map { it.id }.toSet().size)
        assertStored(first, saved.single { it.category == first.category })
        assertStored(second, saved.single { it.category == second.category })
    }

    @Test
    fun uiAddedTasksKeepAllFieldsAfterActivityAndDatabaseReopening() {
        val unfinished = Entry()
        val finished = Entry(
            description = "Buy groceries", category = "Personal",
            due = LocalDateTime.of(2030, 1, 22, 18, 30), finished = true
        )
        addThroughUi(unfinished)
        addThroughUi(finished)
        val before = storedTasks()

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForTask(unfinished.description)

        assertShown(unfinished)
        assertShown(finished)
        val reopened = storedTasks()
        assertEquals(before, reopened)
        assertEquals(2, reopened.size)
        assertStored(unfinished, reopened.single { it.description == unfinished.description })
        assertStored(finished, reopened.single { it.description == finished.description })
    }
}
