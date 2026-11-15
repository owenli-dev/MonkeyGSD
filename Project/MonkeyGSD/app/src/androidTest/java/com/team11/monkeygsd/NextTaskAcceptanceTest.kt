package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Issue #17 (FR5, FR6): the All tasks screen shows the unfinished task with the
 * earliest due date and time, or says that no unfinished tasks remain.
 * Tasks are seeded straight into the Room database and checked through the real
 * MainActivity. Run only on a disposable emulator: setup/cleanup clear all tasks.
 */
@RunWith(AndroidJUnit4::class)
class NextTaskAcceptanceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    private val allCaughtUp = "No unfinished tasks. You're all caught up!"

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

    private fun millis(time: LocalDateTime) =
        time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun task(
        description: String,
        due: LocalDateTime,
        finished: Boolean = false
    ) = Task(
        description = description,
        category = "School",
        startDate = millis(LocalDateTime.of(2019, 1, 1, 9, 0)),
        dueDate = millis(due),
        isFinished = finished
    )

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** Seeds the tasks, opens the app, and waits until every task row is on screen. */
    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        tasks.forEach { waitForText(it.description) }
    }

    private fun assertNextIs(description: String) =
        compose.onNodeWithText("Next up: $description").assertIsDisplayed()

    @Test
    fun noTasksShowsAllCaughtUp() {
        launchWith()
        compose.onNodeWithText(allCaughtUp).assertIsDisplayed()
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
    }

    @Test
    fun onlyFinishedTasksShowsAllCaughtUp() {
        launchWith(
            task("Done A", LocalDateTime.of(2030, 1, 10, 17, 0), finished = true),
            task("Done B", LocalDateTime.of(2030, 1, 11, 17, 0), finished = true)
        )
        // launchWith already waited for the rows, so the list has really loaded.
        compose.onNodeWithText(allCaughtUp).assertIsDisplayed()
    }

    @Test
    fun singleUnfinishedTaskIsNext() {
        launchWith(task("Only task", LocalDateTime.of(2030, 1, 10, 17, 0)))
        assertNextIs("Only task")
    }

    @Test
    fun earliestDueDateIsNextRegardlessOfInsertOrder() {
        launchWith(
            task("Third", LocalDateTime.of(2030, 1, 12, 9, 0)),
            task("First", LocalDateTime.of(2030, 1, 10, 9, 0)),
            task("Second", LocalDateTime.of(2030, 1, 11, 9, 0))
        )
        assertNextIs("First")
    }

    @Test
    fun timeOfDayDecidesBetweenTasksDueTheSameDay() {
        launchWith(
            task("Evening", LocalDateTime.of(2030, 1, 10, 17, 0)),
            task("Morning", LocalDateTime.of(2030, 1, 10, 9, 0))
        )
        assertNextIs("Morning")
    }

    @Test
    fun finishedTaskDueEarlierIsIgnored() {
        launchWith(
            task("Already done", LocalDateTime.of(2030, 1, 10, 9, 0), finished = true),
            task("Still to do", LocalDateTime.of(2030, 1, 11, 9, 0))
        )
        assertNextIs("Still to do")
    }

    @Test
    fun overdueUnfinishedTaskIsStillNext() {
        launchWith(
            task("Overdue", LocalDateTime.of(2020, 1, 10, 9, 0)),
            task("Upcoming", LocalDateTime.of(2030, 1, 10, 9, 0))
        )
        assertNextIs("Overdue")
    }

    @Test
    fun nextTaskShowsItsDueDateAndTime() {
        launchWith(task("Prepare demo", LocalDateTime.of(2030, 1, 10, 17, 0)))
        // Card text is "Due <date>"; the rows use "Due: ", so this only matches the card.
        compose.onNode(hasText("Due Jan 10, 2030 5:00", substring = true)).assertIsDisplayed()
    }

    @Test
    fun deletingTheNextTaskMovesToTheFollowingOne() {
        launchWith(
            task("Alpha", LocalDateTime.of(2030, 1, 10, 9, 0)),
            task("Beta", LocalDateTime.of(2030, 1, 11, 9, 0))
        )
        assertNextIs("Alpha")

        compose.onAllNodes(rowDeleteButton)[0].performClick()
        compose.onNode(confirmDeleteButton).performClick()

        waitForText("Next up: Beta")
        assertNextIs("Beta")
    }

    @Test
    fun deletingTheLastUnfinishedTaskShowsAllCaughtUp() {
        launchWith(task("Alpha", LocalDateTime.of(2030, 1, 10, 9, 0)))

        compose.onAllNodes(rowDeleteButton)[0].performClick()
        compose.onNode(confirmDeleteButton).performClick()

        waitForText(allCaughtUp)
        compose.onNodeWithText(allCaughtUp).assertIsDisplayed()
    }

    @Test
    fun nextTaskIsTheSameAfterReopeningTheApp() {
        launchWith(
            task("Alpha", LocalDateTime.of(2030, 1, 10, 9, 0)),
            task("Beta", LocalDateTime.of(2030, 1, 11, 9, 0))
        )
        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Next up: Alpha")
        assertNextIs("Alpha")
    }
}