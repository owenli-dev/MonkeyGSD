package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId

/** Implementation smoke check for the edit UI -> ViewModel -> Room path.
 * Clears the app's task table: use a disposable test emulator only.
 */
@RunWith(AndroidJUnit4::class)
class UpdateTaskIntegrationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun clearTasks() = db.clearAllTables()

    @After
    fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun millis(date: LocalDateTime) = date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun enter(label: String, value: String) = compose.onNodeWithText(label)
        .performScrollTo().performTextReplacement(value)

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun editingOneDuplicateUpdatesOnlyItsIdAndPersistsAfterReopening() {
        val base = Task(
            description = "Study", category = "School",
            startDate = millis(LocalDateTime.of(2030, 1, 18, 9, 0)),
            dueDate = millis(LocalDateTime.of(2030, 1, 20, 17, 0))
        )
        val before = runBlocking {
            db.taskDao().insert(base)
            db.taskDao().insert(base.copy(category = "Personal", dueDate = base.dueDate + 86_400_000L))
            db.taskDao().getAll().first()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val editButton = hasText("Edit", substring = false) and hasClickAction()
        compose.waitUntil(5_000) {
            compose.onAllNodes(editButton).fetchSemanticsNodes().size == 2
        }

        // Both descriptions are identical: the chosen row must be identified by its ID.
        compose.onAllNodes(editButton)[1].performClick()
        val start = LocalDateTime.of(2030, 1, 17, 10, 30)
        val due = LocalDateTime.of(2030, 1, 19, 23, 59)
        enter("Description", "Revised study plan")
        compose.pickCategory("Work")
        enter("Start date", "2030-01-17 10:30")
        enter("Due date", "2030-01-19 23:59")
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        waitForText("Revised study plan")
        compose.onNodeWithText("Category: Work").assertIsDisplayed()
        compose.onNodeWithText("Status: Finished").assertIsDisplayed()

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Revised study plan")
        compose.onNodeWithText("Study", substring = false).assertIsDisplayed()

        val updated = before[1].copy(
            description = "Revised study plan", category = "Work", startDate = millis(start),
            dueDate = millis(due), isFinished = true
        )
        val fresh = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        try {
            val persisted = runBlocking { fresh.taskDao().getAll().first() }
            // The earlier new deadline also puts the edited task first in the list.
            assertEquals(listOf(updated, before[0]), persisted)
        } finally {
            fresh.close()
        }
    }
}
