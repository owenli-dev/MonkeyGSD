package com.team11.monkeygsd

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.team11.monkeygsd.data.AppDatabase
import com.team11.monkeygsd.data.Task
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Issue #38: independent system tests for the completed/outstanding mini-dashboard.
 * Tasks are seeded through the DAO; every change goes through the real UI, and the
 * dashboard must always count all saved tasks, whatever filters are active.
 * Run on a disposable emulator: setup/cleanup clear the task database.
 */
@RunWith(AndroidJUnit4::class)
class DashboardAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    private var originalFontScale: String? = null

    private fun inDialog(label: String) =
        hasText(label, substring = false) and hasClickAction() and hasAnyAncestor(isDialog())
    private fun onScreen(label: String) =
        hasText(label, substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())

    private fun millis(day: LocalDate, hour: Int) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun task(description: String, finished: Boolean = false, daysFromToday: Long = 3, category: String = "School") =
        Task(
            description = description, category = category,
            startDate = millis(today.minusDays(1), 9),
            dueDate = millis(today.plusDays(daysFromToday), 17),
            isFinished = finished
        )

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
        originalFontScale?.let { shell("settings put system font_scale $it") }
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes().decodeToString().trim() }
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(onScreen("Add task")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Waits until the dashboard shows exactly these numbers, then checks both texts. */
    private fun assertCounts(completed: Int, outstanding: Int) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("$completed completed", substring = false))
                .fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasText("$outstanding outstanding", substring = false))
                    .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(DASHBOARD_COMPLETED_TAG).assertTextEquals("$completed completed")
        compose.onNodeWithTag(DASHBOARD_OUTSTANDING_TAG).assertTextEquals("$outstanding outstanding")
    }

    @Test
    fun emptyListShowsZeroAndZero() {
        launchWith()

        compose.onNodeWithTag(DASHBOARD_TAG).assertIsDisplayed()
        assertCounts(completed = 0, outstanding = 0)
    }

    @Test
    fun countsMatchTheSavedTasks() {
        launchWith(
            task("Essay", finished = true),
            task("Lab report", finished = true),
            task("Read chapter 5"),
            task("Gym session"),
            task("Buy notebook")
        )

        assertCounts(completed = 2, outstanding = 3)
    }

    @Test
    fun addingATaskThroughTheFormIncreasesOutstanding() {
        launchWith(task("Essay", finished = true))
        assertCounts(1, 0)

        compose.onNode(onScreen("Add task")).performClick()
        compose.onNode(hasText("Description") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performTextReplacement("New task")
        compose.onNode(hasText("Due date") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performTextReplacement(today.plusDays(2).atTime(18, 0).format(inputFormat))
        compose.onNode(inDialog("Add")).performClick()

        assertCounts(completed = 1, outstanding = 1)
    }

    @Test
    fun finishingATaskInEditMovesItToCompleted() {
        launchWith(task("Read chapter 5"))
        assertCounts(0, 1)

        compose.onNode(onScreen("Edit")).performClick()
        compose.onNode(isToggleable() and hasAnyAncestor(isDialog())).performScrollTo().performClick()
        compose.onNode(inDialog("Save")).performClick()

        assertCounts(completed = 1, outstanding = 0)
    }

    @Test
    fun reopeningAFinishedTaskMovesItBackToOutstanding() {
        launchWith(task("Essay", finished = true))
        assertCounts(1, 0)

        compose.onNode(onScreen("Edit")).performClick()
        compose.onNode(isToggleable() and hasAnyAncestor(isDialog())).performScrollTo().performClick()
        compose.onNode(inDialog("Save")).performClick()

        assertCounts(completed = 0, outstanding = 1)
    }

    @Test
    fun deletingATaskLowersTheRightCount() {
        launchWith(task("Essay", finished = true), task("Read chapter 5", daysFromToday = 5))
        assertCounts(1, 1)

        // Rows are in due-date order, so the first Delete belongs to "Essay" (finished).
        compose.onAllNodes(onScreen("Delete"))[0].performClick()
        compose.onNode(inDialog("Delete")).performClick()

        assertCounts(completed = 0, outstanding = 1)
    }

    @Test
    fun filtersAndSearchDoNotChangeTheCounts() {
        launchWith(
            task("Essay", finished = true, daysFromToday = 0),
            task("Read chapter 5", daysFromToday = 4, category = "School"),
            task("Gym session", daysFromToday = 1, category = "Health")
        )
        assertCounts(1, 2)

        compose.onNode(onScreen("Today")).performClick()
        assertCounts(1, 2)

        compose.onNode(hasText("Search tasks") and hasSetTextAction()).performTextReplacement("zzz")
        assertCounts(1, 2)

        compose.onNodeWithTag(CATEGORY_FILTERS_TAG).performClick()
        compose.onNodeWithTag(categoryFilterOptionTag("Health")).performClick()
        assertCounts(1, 2)
    }

    @Test
    fun countsAreTheSameAfterReopeningTheApp() {
        launchWith(task("Essay", finished = true), task("Read chapter 5"), task("Gym session"))
        assertCounts(1, 2)

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)

        assertCounts(completed = 1, outstanding = 2)
    }

    @Test
    fun dashboardStaysVisibleAt150PercentText() {
        originalFontScale = shell("settings get system font_scale").let {
            if (it.isBlank() || it == "null") "1.0" else it
        }
        shell("settings put system font_scale 1.5")

        launchWith(task("Essay", finished = true), task("Read chapter 5"))

        compose.onNodeWithTag(DASHBOARD_COMPLETED_TAG).assertIsDisplayed()
        compose.onNodeWithTag(DASHBOARD_OUTSTANDING_TAG).assertIsDisplayed()
        assertCounts(completed = 1, outstanding = 1)
    }
}
