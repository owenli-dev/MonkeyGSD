package com.team11.monkeygsd

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.content.Context
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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

/**
 * Issue #16: a user can delete a task, after confirming in a dialog.
 * Each test seeds tasks directly into the on-device Room database, so these
 * tests do not depend on the add-task UI. All deletion then goes through the
 * real MainActivity, AllTasksScreen, TaskViewModel and Room database.
 *
 * Tasks are listed in due-date order, so seeded tasks get increasing due dates
 * and the n-th row's "Delete" button belongs to the n-th seeded task.
 *
 * Run only on a disposable test device: setup/cleanup clear the app's tasks.
 */
@RunWith(AndroidJUnit4::class)
class DeleteTaskAcceptanceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    // The task rows and the confirmation dialog both have a "Delete" button,
    // so each matcher says which of the two it means.
    private val rowDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val confirmDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and hasAnyAncestor(isDialog())

    @Before
    fun startWithNoTasks() {
        db.clearAllTables()
    }

    @After
    fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun task(description: String, dueDay: Int, category: String = "School") = Task(
        description = description,
        category = category,
        startDate = millis(LocalDateTime.of(2030, 1, 1, 9, 0)),
        dueDate = millis(LocalDateTime.of(2030, 1, dueDay, 17, 0))
    )

    private fun millis(time: LocalDateTime) =
        time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Saves [tasks] to the database, opens the app and waits until every row is shown. */
    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) {
            compose.onAllNodes(rowDeleteButton).fetchSemanticsNodes().size == tasks.size
        }
    }

    private fun reopenApp() {
        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun tapDeleteOnRow(index: Int) {
        compose.onAllNodes(rowDeleteButton)[index].performClick()
        dialog().assertIsDisplayed()
    }

    private fun dialog(): SemanticsNodeInteraction = compose.onNode(isDialog())

    private fun waitForRowCount(count: Int) = compose.waitUntil(5_000) {
        compose.onAllNodes(rowDeleteButton).fetchSemanticsNodes().size == count
    }

    // An independent connection checks what was really saved on disk.
    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    @Test
    fun deleteButtonAsksForConfirmationNamingTheTask() {
        launchWith(task("Prepare SE 101 demo", dueDay = 10))

        tapDeleteOnRow(0)

        compose.onNodeWithText("Delete task?").assertIsDisplayed()
        compose.onNodeWithText(
            "\"Prepare SE 101 demo\" will be permanently deleted. This cannot be undone."
        ).assertIsDisplayed()
        compose.onNode(confirmDeleteButton).assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        assertEquals("Nothing is deleted before confirming", 1, storedTasks().size)
    }

    @Test
    fun confirmingDeletesTheOnlyTaskAndShowsEmptyList() {
        launchWith(task("Prepare SE 101 demo", dueDay = 10))

        tapDeleteOnRow(0)
        compose.onNode(confirmDeleteButton).performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("No tasks yet").fetchSemanticsNodes().isNotEmpty()
        }
        dialog().assertDoesNotExist()
        compose.onNodeWithText("Prepare SE 101 demo").assertDoesNotExist()
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
        assertTrue(storedTasks().isEmpty())
    }

    @Test
    fun cancellingKeepsTheTaskOnScreenAndInStorage() {
        launchWith(task("Prepare SE 101 demo", dueDay = 10))
        val before = storedTasks()

        tapDeleteOnRow(0)
        compose.onNodeWithText("Cancel").performClick()

        dialog().assertDoesNotExist()
        compose.onNodeWithText("Prepare SE 101 demo").assertIsDisplayed()
        assertEquals(before, storedTasks())
    }

    @Test
    fun dismissingTheDialogWithBackKeepsTheTask() {
        launchWith(task("Prepare SE 101 demo", dueDay = 10))
        val before = storedTasks()

        // Exercise repeated window transitions without Espresso's root picker,
        // which can select the unfocused activity behind the Compose dialog.
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        repeat(10) {
            tapDeleteOnRow(0)
            assertTrue("Android accepted the Back action", automation.performGlobalAction(GLOBAL_ACTION_BACK))
            compose.waitUntil(5_000) {
                compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
            }

            dialog().assertDoesNotExist()
            compose.onNodeWithText("Prepare SE 101 demo").assertIsDisplayed()
            assertEquals(before, storedTasks())
        }
    }

    @Test
    fun deletingOneOfSeveralTasksLeavesTheOthersUnchanged() {
        launchWith(
            task("Read chapter 4", dueDay = 10),
            task("Prepare SE 101 demo", dueDay = 11),
            task("Buy groceries", dueDay = 12, category = "Personal")
        )
        val before = storedTasks()

        tapDeleteOnRow(1)
        compose.onNodeWithText("\"Prepare SE 101 demo\"", substring = true).assertIsDisplayed()
        compose.onNode(confirmDeleteButton).performClick()
        waitForRowCount(2)

        compose.onNodeWithText("Prepare SE 101 demo").assertDoesNotExist()
        compose.onNodeWithText("Read chapter 4").assertIsDisplayed()
        compose.onNodeWithText("Buy groceries").assertIsDisplayed()
        assertEquals(before.filter { it.description != "Prepare SE 101 demo" }, storedTasks())
    }

    @Test
    fun deletingOneOfTwoDuplicateDescriptionsRemovesOnlyThatTask() {
        launchWith(
            task("Study", dueDay = 10, category = "School"),
            task("Study", dueDay = 11, category = "Personal")
        )
        val before = storedTasks()

        tapDeleteOnRow(0)
        compose.onNode(confirmDeleteButton).performClick()
        waitForRowCount(1)

        compose.onAllNodesWithText("Study").assertCountEquals(1)
        compose.onNodeWithText("Category: Personal").assertIsDisplayed()
        compose.onNodeWithText("Category: School").assertDoesNotExist()
        assertEquals(listOf(before.single { it.category == "Personal" }), storedTasks())
    }

    @Test
    fun deletedTaskStaysGoneAfterReopeningTheApp() {
        launchWith(
            task("Read chapter 4", dueDay = 10),
            task("Prepare SE 101 demo", dueDay = 11)
        )

        tapDeleteOnRow(0)
        compose.onNode(confirmDeleteButton).performClick()
        waitForRowCount(1)
        reopenApp()
        waitForRowCount(1)

        compose.onNodeWithText("Read chapter 4").assertDoesNotExist()
        compose.onNodeWithText("Prepare SE 101 demo").assertIsDisplayed()
        assertEquals(listOf("Prepare SE 101 demo"), storedTasks().map { it.description })
    }
}
