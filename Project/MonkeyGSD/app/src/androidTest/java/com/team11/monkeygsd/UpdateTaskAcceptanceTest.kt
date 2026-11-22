package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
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

/**
 * Independent acceptance tests for issue #15.
 * Changes are made through the real app and verified against its Room database.
 * Run on a disposable emulator: each test clears the application's task data.
 */
@RunWith(AndroidJUnit4::class)
class UpdateTaskAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val editButton = hasText("Edit", substring = false) and
        hasClickAction() and !hasAnyAncestor(isDialog())

    private fun millis(day: Int, hour: Int = 9, minute: Int = 0, second: Int = 0) =
        LocalDateTime.of(2030, 1, day, hour, minute, second)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun task(description: String, day: Int, category: String = "School") = Task(
        description = description,
        category = category,
        startDate = millis(1),
        dueDate = millis(day, 17)
    )

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForRows(tasks.size)
    }

    private fun waitForRows(count: Int) = compose.waitUntil(10_000) {
        compose.onAllNodes(editButton).fetchSemanticsNodes().size == count
    }

    private fun openEdit(index: Int = 0) {
        compose.onAllNodes(editButton)[index].performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText("Edit task").assertIsDisplayed()
    }

    private fun change(label: String, value: String) {
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    }

    private fun save() {
        compose.onNodeWithText("Save").performClick()
    }

    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(
            context, AppDatabase::class.java, "monkeygsd.db"
        ).build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    private fun waitForDescription(description: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(description, substring = false))
            .fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun editingOpensWithTheSelectedTaskValues() {
        launchWith(task("Prepare presentation", 12, "Work"))
        openEdit()

        compose.onNodeWithText("Description").assertTextContains("Prepare presentation")
        compose.onNodeWithText("Category").assertTextContains("Work")
        compose.onNodeWithText("Start date").assertTextContains("2030-01-01 09:00")
        compose.onNodeWithText("Due date").assertTextContains("2030-01-12 17:00")
        assertEquals(1, storedTasks().size)
    }

    @Test fun savingChangesTheExistingTaskInsteadOfCreatingAnother() {
        launchWith(task("Draft report", 12))
        val original = storedTasks().single()
        openEdit()
        change("Description", "Submit final report")
        compose.pickCategory("Work")
        change("Due date", "2030-01-20 18:30")
        save()
        waitForDescription("Submit final report")

        assertEquals(
            original.copy(
                description = "Submit final report",
                category = "Work",
                dueDate = millis(20, 18, 30)
            ), storedTasks().single()
        )
    }

    @Test fun cancellingDiscardsEveryUnsavedChange() {
        launchWith(task("Original task", 12))
        val before = storedTasks()
        openEdit()
        change("Description", "Unsaved changes")
        compose.pickCategory("Personal")
        change("Due date", "2030-01-25 10:00")
        compose.onNodeWithText("Cancel").performClick()

        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Original task").assertIsDisplayed()
        assertEquals(before, storedTasks())
    }

    @Test fun duplicateDescriptionsDoNotCauseTheWrongTaskToChange() {
        launchWith(task("Study", 10, "School"), task("Study", 11, "Personal"))
        val before = storedTasks()
        openEdit(1)
        change("Description", "Study for final")
        save()
        waitForDescription("Study for final")

        val after = storedTasks()
        assertEquals(2, after.size)
        assertEquals(before[0], after.single { it.id == before[0].id })
        assertEquals(
            before[1].copy(description = "Study for final"),
            after.single { it.id == before[1].id }
        )
    }

    @Test fun blankDescriptionCannotBeSaved() {
        launchWith(task("Keep this task", 12))
        val before = storedTasks()
        openEdit()
        change("Description", "   ")
        save()

        compose.onNodeWithText("Description is required").assertIsDisplayed()
        compose.onNode(isDialog()).assertIsDisplayed()
        assertEquals(before, storedTasks())
    }

    @Test fun invalidDueDateCannotBeSaved() {
        launchWith(task("Keep the deadline", 12))
        val before = storedTasks()
        openEdit()
        change("Due date", "2030-02-30 17:00")
        save()

        compose.onNode(isDialog()).assertIsDisplayed()
        assertEquals(before, storedTasks())
    }

    @Test fun editingOnlyDescriptionPreservesTimestampPrecision() {
        val original = task("Precise deadline", 12).copy(
            startDate = millis(1, 9, 0, 23) + 123,
            dueDate = millis(12, 17, 0, 45) + 456
        )
        launchWith(original)
        val before = storedTasks().single()
        openEdit()
        change("Description", "Renamed deadline")
        save()
        waitForDescription("Renamed deadline")

        assertEquals(before.copy(description = "Renamed deadline"), storedTasks().single())
    }

    @Test fun savedChangesSurviveReopeningTheApplication() {
        launchWith(task("Before restart", 12))
        openEdit()
        change("Description", "After restart")
        save()
        waitForDescription("After restart")
        val saved = storedTasks()

        scenario!!.close()
        scenario = null
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForRows(1)

        compose.onNodeWithText("After restart").assertIsDisplayed()
        assertEquals(saved, storedTasks())
    }
}
