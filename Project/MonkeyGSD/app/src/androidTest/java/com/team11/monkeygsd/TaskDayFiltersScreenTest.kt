package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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

/** Implementer's integration smoke checks. Run only on a disposable emulator. */
@RunWith(AndroidJUnit4::class)
class TaskDayFiltersScreenTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    @Before fun setUp() = db.clearAllTables()

    @After fun tearDown() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun task(name: String, day: LocalDate, finished: Boolean = false) = Task(
        description = name, category = "School", startDate = 0L,
        dueDate = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
        isFinished = finished
    )

    private fun launch(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (tasks.isNotEmpty()) waitFor(tasks.minBy { it.dueDate }.description)
    }

    private fun waitFor(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun eachDayFilterShowsOnlyItsUnfinishedTasks() {
        launch(task("Today task", today), task("Tomorrow task", today.plusDays(1)),
            task("Completed", today, true))
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Today task").assertIsDisplayed()
        compose.onNodeWithText("Tomorrow task").assertDoesNotExist()
        compose.onNodeWithText("Completed").assertDoesNotExist()

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNodeWithText("Tomorrow task").assertIsDisplayed()
        compose.onNodeWithText("Today task").assertDoesNotExist()
        compose.onNodeWithText("Completed").assertDoesNotExist()
    }

    @Test fun combinedFiltersShowTheirUnionAndClearingRestoresAllTasks() {
        launch(task("Today task", today), task("Tomorrow task", today.plusDays(1)),
            task("Completed", today, true))
        val before = runBlocking { db.taskDao().getAll().first() }
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNodeWithText("Today task").assertIsDisplayed()
        compose.onNodeWithText("Tomorrow task").assertIsDisplayed()
        compose.onNodeWithText("Completed").assertDoesNotExist()

        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText("Completed"))
        compose.onNodeWithText("Completed").assertIsDisplayed()
        assertEquals(before, runBlocking { db.taskDao().getAll().first() })
    }

    @Test fun emptyFilteredListKeepsTheGlobalNextCard() {
        launch(task("Future task", today.plusDays(2)))
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("No unfinished tasks due today").assertIsDisplayed()
        compose.onNodeWithText("Next up: Future task").assertIsDisplayed()
        compose.onNodeWithText("Tomorrow").performClick()
        compose.onNodeWithText("No unfinished tasks due today or tomorrow").assertIsDisplayed()
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("No unfinished tasks due tomorrow").assertIsDisplayed()
    }

    @Test fun selectedFiltersSurviveActivityRecreation() {
        launch(task("Today task", today), task("Tomorrow task", today.plusDays(1)))
        compose.onNodeWithText("Tomorrow").performClick()
        scenario!!.recreate()
        waitFor("Tomorrow task")
        compose.onNodeWithText("Tomorrow").assertIsSelected()
        compose.onNodeWithText("Tomorrow task").assertIsDisplayed()
        compose.onNodeWithText("Today task").assertDoesNotExist()
    }

    @Test fun finishingAndReopeningTaskRefreshesTheFilteredList() {
        launch(task("Today task", today))
        compose.onNodeWithText("Today").performClick()
        val saved = runBlocking { db.taskDao().getAll().first().single() }
        runBlocking { db.taskDao().update(saved.copy(isFinished = true)) }
        waitFor("No unfinished tasks due today")
        compose.onNodeWithText("Today task").assertDoesNotExist()

        runBlocking { db.taskDao().update(saved.copy(isFinished = false)) }
        waitFor("Today task")
        compose.onNodeWithText("Today task").assertIsDisplayed()
    }
}
