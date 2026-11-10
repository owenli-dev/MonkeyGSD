package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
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
 * User-acceptance tests for the issue "Have a persistent all-tasks view" (FR1).
 *
 * Written from the user stories:
 *
 *   1. As a student, I want to use a to-do tracker on my Android phone, so that
 *      I can conveniently organise my life from the device I use most.
 *
 *   2. As a to-do list user, I want to see all the tasks I have, whether finished
 *      or not, so that I can have a big picture of what I've already done and what
 *      I've yet to do.
 *
 *   3. As a to-do list user, I want to see the same tasks as when I last left the
 *      app or turned off my phone, so that I can use this app as a persistent
 *      reminder of what I have to do.
 *
 * These tests drive the real MainActivity against the real app database, which is
 * cleared before and after each test. Running them wipes tasks on the test device.
 */
@RunWith(AndroidJUnit4::class)
class AllTasksAcceptanceTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    private val dueFormat = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a")

    @Before
    fun clearTasksBefore() = db.clearAllTables()

    @After
    fun tearDown() {
        closeApp()
        db.clearAllTables()
    }

    // ---- helpers -------------------------------------------------------------

    private fun launchApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun closeApp() {
        scenario?.close()
        scenario = null
    }

    private fun waitForText(text: String, timeoutMillis: Long = 5_000) =
        compose.waitUntil(timeoutMillis) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private fun millis(dateTime: LocalDateTime) =
        dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun seed(vararg tasks: Task) = runBlocking {
        tasks.forEach { db.taskDao().insert(it) }
    }

    // Inserts tasks "Sample task 1..count" straight into the database.
    // Task n has category "School" if n is even, else "Personal," and
    // is finished if n is a multiple of 3.
    private fun seedSampleTasks(count: Int) {
        val now = System.currentTimeMillis()
        seed(*Array(count) { i ->
            val n = i + 1
            Task(
                description = "Sample task $n",
                category = if (n % 2 == 0) "School" else "Personal",
                startDate = now,
                dueDate = now + n * 24L * 60 * 60 * 1000,
                isFinished = n % 3 == 0
            )
        })
    }

    // ---- Story 1: the to-do tracker runs on Android --------------------------

    @Test
    fun appLaunchesOnAndroidAndOpensTheAllTasksView() {
        launchApp()

        compose.onNodeWithText("All tasks").assertIsDisplayed()
        assertEquals("com.team11.monkeygsd", context.packageName)
    }

    @Test
    fun userWithNoTasksIsToldThereAreNone() {
        launchApp()

        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
    }

    // ---- Story 2: see all tasks, finished or not -----------------------------

    @Test
    fun allTasksViewShowsFinishedAndUnfinishedTasksWithTheirDetails() {
        val essayDue = LocalDateTime.of(2026, 11, 20, 23, 59)
        val groceriesDue = LocalDateTime.of(2026, 11, 13, 14, 20)
        seed(
            Task(
                description = "Write SE 101 essay",
                category = "School",
                startDate = millis(essayDue.minusDays(7)),
                dueDate = millis(essayDue),
                isFinished = false
            ),
            Task(
                description = "Buy groceries",
                category = "Personal",
                startDate = millis(groceriesDue.minusDays(1)),
                dueDate = millis(groceriesDue),
                isFinished = true
            )
        )

        launchApp()
        waitForText("Write SE 101 essay")

        compose.onNodeWithText("Write SE 101 essay").assertIsDisplayed()
        compose.onNodeWithText("Category: School").assertIsDisplayed()
        compose.onNodeWithText("Due: ${essayDue.format(dueFormat)}").assertIsDisplayed()
        compose.onNodeWithText("Status: Unfinished").assertIsDisplayed()

        compose.onNodeWithText("Buy groceries").assertIsDisplayed()
        compose.onNodeWithText("Category: Personal").assertIsDisplayed()
        compose.onNodeWithText("Due: ${groceriesDue.format(dueFormat)}").assertIsDisplayed()
        compose.onNodeWithText("Status: Finished").assertIsDisplayed()
    }

    @Test
    fun allOfOneHundredTasksAreReachableAndTheListAppearsWithinTwoSeconds() {
        val base = LocalDateTime.of(2026, 12, 1, 9, 0)
        seed(*Array(100) { i ->
            Task(
                description = "Task %03d".format(i + 1),
                category = "School",
                startDate = millis(base),
                dueDate = millis(base.plusHours(i.toLong())),
                isFinished = i % 2 == 0
            )
        })

        // QR4: a list of 100 tasks is visible within two seconds of opening.
        launchApp()
        waitForText("Task 001", timeoutMillis = 2_000)

        // The last task can be reached by scrolling, so none are hidden.
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Task 100"))
        compose.onNodeWithText("Task 100").assertIsDisplayed()
    }

    // ---- Story 3: same tasks when the user comes back ------------------------

    @Test
    fun tasksAreStillShownAfterClosingAndReopeningTheApp() {
        seedSampleTasks(3)
        launchApp()
        waitForText("Sample task 3")

        closeApp()
        launchApp()
        waitForText("Sample task 1")

        compose.onNodeWithText("Sample task 1").assertIsDisplayed()
        compose.onNodeWithText("Sample task 2").assertIsDisplayed()
        compose.onNodeWithText("Sample task 3").assertIsDisplayed()
        compose.onAllNodesWithText("Sample task", substring = true).assertCountEquals(3)

        // Sample task 3 is seeded finished; its status must survive the restart too.
        compose.onAllNodesWithText("Status: Finished").assertCountEquals(1)
        compose.onAllNodesWithText("Status: Unfinished").assertCountEquals(2)
    }

    @Test
    fun tasksAreWrittenToDeviceStorage() {
        seedSampleTasks(2)

        // A separate connection to the app's database file sees the tasks,
        // so they are on disk rather than only in memory.
        val freshConnection =
            Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        val stored = try {
            runBlocking { freshConnection.taskDao().getAll().first() }
        } finally {
            freshConnection.close()
        }

        assertEquals(
            listOf("Sample task 1", "Sample task 2"),
            stored.map { it.description }.sorted()
        )
    }

    @Test
    fun tasksAreStillShownAfterTheScreenIsRecreated() {
        seed(
            Task(
                description = "Read chapter 4",
                category = "School",
                startDate = 0L,
                dueDate = millis(LocalDateTime.of(2026, 11, 15, 10, 0))
            )
        )
        launchApp()
        waitForText("Read chapter 4")

        // Simulates a configuration change such as rotating the phone.
        scenario!!.recreate()
        waitForText("Read chapter 4")

        compose.onNodeWithText("Read chapter 4").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("No tasks yet").fetchSemanticsNodes().isEmpty())
    }
}
