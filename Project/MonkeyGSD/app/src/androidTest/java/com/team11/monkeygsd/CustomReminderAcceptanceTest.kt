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
import androidx.work.WorkInfo
import androidx.work.WorkManager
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Independent acceptance tests for issue #31 (customise notifications), written from
 * the issue's acceptance criteria. Every change goes through the real app; results are
 * checked against the Room database and the reminder actually queued in WorkManager.
 * Run on a disposable emulator: each test clears the app's tasks and pending work.
 */
@RunWith(AndroidJUnit4::class)
class CustomReminderAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private val workManager get() = WorkManager.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    private val minute = 60_000L
    private val hour = 60 * minute
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")

    private val rowEditButton =
        hasText("Edit", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val rowDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val confirmDeleteButton =
        hasText("Delete", substring = false) and hasClickAction() and hasAnyAncestor(isDialog())

    @Before fun reset() {
        workManager.cancelAllWork().result.get()
        workManager.pruneWork().result.get()
        db.clearAllTables()
    }

    @After fun cleanUp() {
        scenario?.close()
        workManager.cancelAllWork().result.get()
        db.clearAllTables()
    }

    // ---- helpers ----------------------------------------------------------------

    private fun format(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(inputFormat)

    /** A due date [hoursAhead] from now, rounded down to the minute like the form does. */
    private fun dueIn(hoursAhead: Long): Long =
        (System.currentTimeMillis() + hoursAhead * hour) / minute * minute

    /** Inserts a task and schedules its reminder, the same way the app does when adding. */
    private fun seed(description: String, due: Long, deltaMinutes: Int): Task {
        val task = Task(
            description = description,
            category = "School",
            startDate = System.currentTimeMillis(),
            dueDate = due,
            reminderDeltaMinutes = deltaMinutes
        )
        val id = runBlocking { db.taskDao().insert(task) }.toInt()
        return task.copy(id = id).also { ReminderScheduler(context).sync(it) }
    }

    private fun launch(expectedRows: Int = 0) {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(rowEditButton).fetchSemanticsNodes().size == expectedRows
        }
    }

    private fun reopenApp(expectedRows: Int) {
        scenario?.close()
        launch(expectedRows)
    }

    private fun enter(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)

    private fun addThroughUi(description: String, due: Long, hours: String? = null, minutes: String? = null) {
        compose.onNodeWithText("Add task").performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
        enter("Description", description)
        enter("Due date", format(due))
        hours?.let { enter("Hours", it) }
        minutes?.let { enter("Minutes", it) }
        compose.onNodeWithText("Add", substring = false).performClick()
    }

    private fun openEdit(index: Int = 0) {
        compose.onAllNodes(rowEditButton)[index].performClick()
        compose.onNodeWithText("Edit task").assertIsDisplayed()
    }

    /** Reads through a separate connection so we see what is really stored on disk. */
    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    private fun pending(taskId: Int): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork("reminder-$taskId").get()
            .filter { it.state == WorkInfo.State.ENQUEUED }

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(10_000) { condition() }

    private fun assertSingleReminderAt(taskId: Int, expected: Long) {
        val queued = pending(taskId)
        assertEquals("Expected exactly one pending reminder", 1, queued.size)
        val actual = queued.single().nextScheduleTimeMillis
        assertTrue("Expected reminder at ~$expected but was $actual", abs(actual - expected) < 5_000)
    }

    // ---- AC: choose a reminder time when adding ---------------------------------

    @Test
    fun addingWithACustomReminderSchedulesItThatLongBeforeTheDueDate() {
        launch()
        addThroughUi("Lab report", dueIn(5), hours = "2", minutes = "30")

        waitFor { storedTasks().size == 1 }
        val stored = storedTasks().single()
        assertEquals(150, stored.reminderDeltaMinutes)
        waitFor { pending(stored.id).isNotEmpty() }
        assertSingleReminderAt(stored.id, stored.dueDate - 150 * minute)
    }

    // ---- AC: the default matches the old behaviour (1 hour) ---------------------

    @Test
    fun addingWithoutChangingTheReminderSchedulesItOneHourBefore() {
        launch()
        addThroughUi("Quiz prep", dueIn(5))

        waitFor { storedTasks().size == 1 }
        val stored = storedTasks().single()
        assertEquals(60, stored.reminderDeltaMinutes)
        waitFor { pending(stored.id).isNotEmpty() }
        assertSingleReminderAt(stored.id, stored.dueDate - hour)
    }

    // ---- AC: changing the option reschedules the reminder -----------------------

    @Test
    fun changingTheReminderInEditReschedulesItInsteadOfAddingASecondOne() {
        val task = seed("Essay", dueIn(6), deltaMinutes = 60)
        launch(expectedRows = 1)

        openEdit()
        enter("Hours", "3")
        enter("Minutes", "15")
        compose.onNodeWithText("Save").performClick()

        waitFor { storedTasks().single().reminderDeltaMinutes == 195 }
        waitFor {
            pending(task.id).singleOrNull()
                ?.let { abs(it.nextScheduleTimeMillis - (task.dueDate - 195 * minute)) < 5_000 } == true
        }
        assertSingleReminderAt(task.id, task.dueDate - 195 * minute)
    }

    @Test
    fun changingTheReminderToMoreThanTheTimeLeftRemovesThePendingReminder() {
        val task = seed("Due soon", dueIn(2), deltaMinutes = 60)
        launch(expectedRows = 1)
        assertEquals(1, pending(task.id).size)

        openEdit()
        enter("Hours", "3")
        enter("Minutes", "0")
        compose.onNodeWithText("Save").performClick()

        waitFor { storedTasks().single().reminderDeltaMinutes == 180 }
        waitFor { pending(task.id).isEmpty() }
    }

    @Test
    fun cancellingTheEditKeepsTheOldReminderAndItsSchedule() {
        val task = seed("Keep me", dueIn(6), deltaMinutes = 90)
        launch(expectedRows = 1)

        openEdit()
        enter("Hours", "5")
        enter("Minutes", "0")
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(90, storedTasks().single().reminderDeltaMinutes)
        assertSingleReminderAt(task.id, task.dueDate - 90 * minute)
    }

    // ---- AC: deleting the task cancels the reminder -----------------------------

    @Test
    fun deletingATaskCancelsItsCustomReminder() {
        val task = seed("Delete me", dueIn(6), deltaMinutes = 30)
        launch(expectedRows = 1)
        assertEquals(1, pending(task.id).size)

        compose.onAllNodes(rowDeleteButton)[0].performClick()
        compose.onNode(confirmDeleteButton).performClick()

        waitFor { storedTasks().isEmpty() }
        waitFor { pending(task.id).isEmpty() }
    }

    @Test
    fun deletingOneTaskLeavesTheOtherTasksReminderAlone() {
        val keep = seed("Keep", dueIn(6), deltaMinutes = 45)
        val remove = seed("Remove", dueIn(7), deltaMinutes = 120)
        launch(expectedRows = 2)

        val removeIndex = storedTasks().indexOfFirst { it.id == remove.id }
        compose.onAllNodes(rowDeleteButton)[removeIndex].performClick()
        compose.onNode(confirmDeleteButton).performClick()

        waitFor { pending(remove.id).isEmpty() }
        assertSingleReminderAt(keep.id, keep.dueDate - 45 * minute)
    }

    // ---- AC: the chosen option is saved and shown after reopening the app ------

    @Test
    fun chosenReminderIsStillShownAfterReopeningTheApp() {
        launch()
        addThroughUi("Project demo", dueIn(30), hours = "26", minutes = "5")
        waitFor { storedTasks().size == 1 }

        reopenApp(expectedRows = 1)
        openEdit()

        compose.onNodeWithText("Hours").assertTextContains("26")
        compose.onNodeWithText("Minutes").assertTextContains("5")
        assertEquals(26 * 60 + 5, storedTasks().single().reminderDeltaMinutes)
    }
}
