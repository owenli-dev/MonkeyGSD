package com.team11.monkeygsd

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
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
import java.time.LocalDate
import java.time.ZoneId

/**
 * Issue #28 (UI redesign): independent system tests written from the MR's stated
 * changes. The redesign must keep every existing operation available while adding
 * the header, the highlighted Next up card, the clearer task card layout, the
 * bottom Add task action, guided empty states, a light/dark theme that follows
 * the system, and controls that stay reachable at 150% text size (charter QR2).
 *
 * Tasks are seeded through the DAO; every action goes through the real UI.
 * Run on a disposable emulator: setup/cleanup clear the task database, and the
 * large-text and dark-mode tests temporarily change (then restore) system settings.
 */
@RunWith(AndroidJUnit4::class)
class UiRedesignAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    // System settings changed by individual tests; restored in cleanUp().
    private var originalFontScale: String? = null
    private var originalNightMode: String? = null

    // "Add task", "Edit" and "Delete" also appear inside dialogs, so each matcher
    // says whether it means the main screen or the dialog.
    private val addTaskButton =
        hasText("Add task", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val rowEdit = hasText("Edit", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val rowDelete = hasText("Delete", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val confirmDelete = hasText("Delete", substring = false) and hasClickAction() and hasAnyAncestor(isDialog())
    private val searchField = hasText("Search tasks") and hasSetTextAction()
    // At normal text size the task list is the only scrollable container.
    private val taskList = hasScrollAction() and !hasAnyAncestor(isDialog())

    private fun millis(day: LocalDate, hour: Int = 12) =
        day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun task(
        description: String,
        daysFromToday: Long = 3,
        category: String = "School",
        finished: Boolean = false
    ) = Task(
        description = description,
        category = category,
        startDate = millis(today.minusDays(1), 9),
        dueDate = millis(today.plusDays(daysFromToday)),
        isFinished = finished
    )

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
        originalFontScale?.let { shell("settings put system font_scale $it") }
        originalNightMode?.let { shell("cmd uimode night $it") }
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes().decodeToString().trim() }
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("All tasks").fetchSemanticsNodes().isNotEmpty()
        }
        if (tasks.isNotEmpty()) waitForText(tasks.minBy { it.dueDate }.description)
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(text, substring = false)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun storedTasks(): List<Task> {
        val connection = Room.databaseBuilder(context, AppDatabase::class.java, "monkeygsd.db").build()
        return try {
            runBlocking { connection.taskDao().getAll().first() }
        } finally {
            connection.close()
        }
    }

    // ---------- Header and Next up card ----------

    @Test
    fun headerShowsTheAppNameAndScreenTitle() {
        launchWith()

        compose.onNodeWithText("MONKEYGSD").assertIsDisplayed()
        compose.onNodeWithText("All tasks").assertIsDisplayed()
    }

    @Test
    fun nextUpCardIsLabelledAndHighlightsTheNextUnfinishedTask() {
        launchWith(
            task("Already done", daysFromToday = 1, finished = true),
            task("Write lab report", daysFromToday = 2),
            task("Read chapter 5", daysFromToday = 4)
        )

        val inCard = hasAnyAncestor(hasTestTag(NEXT_TASK_CARD_TAG))
        compose.onNode(hasText("ONE THING AT A TIME") and inCard).assertIsDisplayed()
        compose.onNode(hasText("Next up: Write lab report") and inCard).assertIsDisplayed()
    }

    // ---------- Task cards ----------

    @Test
    fun taskCardShowsDescriptionDeadlineCategoryAndStatus() {
        val seeded = task("Write lab report", category = "School")
        launchWith(seeded)

        compose.onNode(hasText("Write lab report", substring = false)).assertIsDisplayed()
        compose.onNodeWithText("Due: ${formatDate(seeded.dueDate)}").assertIsDisplayed()
        compose.onNodeWithText("Category: School").assertIsDisplayed()
        compose.onNodeWithText("Status: Unfinished").assertIsDisplayed()
    }

    @Test
    fun finishedTaskStillShowsItsWrittenStatus() {
        launchWith(task("Submitted essay", finished = true))

        compose.onNodeWithText("Status: Finished").assertIsDisplayed()
    }

    @Test
    fun editStillWorksFromTheRestyledCard() {
        launchWith(task("Write lab report"))

        compose.onNode(rowEdit).performClick()
        compose.onNodeWithText("Edit task").assertIsDisplayed()
        compose.onNode(hasText("Description") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performTextReplacement("Write final lab report")
        compose.onNode(hasText("Save", substring = false) and hasAnyAncestor(isDialog())).performClick()

        waitForText("Write final lab report")
        compose.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf("Write final lab report"), storedTasks().map { it.description })
    }

    @Test
    fun deleteStillWorksFromTheRestyledCard() {
        launchWith(task("Write lab report"))

        compose.onNode(rowDelete).performClick()
        compose.onNode(confirmDelete).performClick()

        waitForText("No tasks yet")
        assertTrue(storedTasks().isEmpty())
    }

    // ---------- Bottom Add task action ----------

    @Test
    fun bottomAddTaskButtonOpensTheAddDialog() {
        launchWith()

        compose.onNode(addTaskButton).assertIsDisplayed().performClick()

        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNode(hasText("Description") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .assertIsDisplayed()
        compose.onNode(hasText("Cancel", substring = false) and hasAnyAncestor(isDialog())).performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun bottomAddTaskButtonDoesNotCoverTheLastTasksControls() {
        val tasks = (1..10).map { task("Task %02d".format(it), daysFromToday = it.toLong()) }
        launchWith(*tasks.toTypedArray())

        // Scroll right to the end of the list, so the last task is fully on screen.
        compose.onNode(taskList).performScrollToIndex(tasks.lastIndex)
        compose.waitForIdle()

        // boundsInRoot is clipped to what is visible, so ignore rows that are
        // off screen (zero height); the lowest visible Delete belongs to Task 10.
        val deletes = compose.onAllNodes(rowDelete).fetchSemanticsNodes()
        val lastIndex = deletes.indices
            .filter { deletes[it].boundsInRoot.height > 0f }
            .maxBy { deletes[it].boundsInRoot.bottom }
        val lastDelete = deletes[lastIndex].boundsInRoot
        val addButton = compose.onNode(addTaskButton).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Last task's Delete (bottom ${lastDelete.bottom}) must sit above " +
                "the Add task button (top ${addButton.top})",
            lastDelete.bottom <= addButton.top
        )

        // And it is actually usable: tapping it and confirming deletes Task 10 only.
        compose.onAllNodes(rowDelete)[lastIndex].performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(confirmDelete).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("\"Task 10\"", substring = true) and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(confirmDelete).performClick()
        compose.waitUntil(5_000) { storedTasks().none { it.description == "Task 10" } }
        assertEquals(9, storedTasks().size)
    }

    // ---------- Search, filters and empty states ----------

    @Test
    fun searchAndDayFiltersRemainAvailable() {
        launchWith(task("Write lab report"))

        compose.onNode(searchField).assertIsDisplayed()
        val todayChip = compose.onNode(hasText("Today", substring = false) and hasClickAction())
        val tomorrowChip = compose.onNode(hasText("Tomorrow", substring = false) and hasClickAction())
        todayChip.assertIsDisplayed().assertIsNotSelected()
        tomorrowChip.assertIsDisplayed().assertIsNotSelected()

        todayChip.performClick()
        todayChip.assertIsSelected()
        tomorrowChip.performClick()
        tomorrowChip.assertIsSelected()
    }

    @Test
    fun emptyListGuidesTheUserToAddATask() {
        launchWith()

        compose.onNodeWithText("Start with one task").assertIsDisplayed()
        compose.onNodeWithText("No tasks yet").assertIsDisplayed()
        compose.onNodeWithText("Add a task or adjust your filters to get started.").assertIsDisplayed()
    }

    @Test
    fun searchWithNoMatchesSuggestsAnotherSearch() {
        launchWith(task("Write lab report"))

        compose.onNode(searchField).performTextReplacement("zzz")

        waitForText("Try another search")
        compose.onNodeWithText("No tasks match \"zzz\"").assertIsDisplayed()
    }

    @Test
    fun emptyTodayFilterExplainsWhyTheListIsEmpty() {
        launchWith(task("Due later this week", daysFromToday = 5))

        compose.onNode(hasText("Today", substring = false) and hasClickAction()).performClick()

        waitForText("No unfinished tasks due today")
        compose.onNodeWithText("No unfinished tasks due today").assertIsDisplayed()
    }

    // ---------- 150% text size (charter QR2) ----------

    @Test
    fun at150PercentTextEveryControlStaysReachable() {
        originalFontScale = shell("settings get system font_scale").ifBlank { "1.0" }
            .let { if (it == "null") "1.0" else it }
        shell("settings put system font_scale 1.5")

        launchWith(task("Write lab report", daysFromToday = 1), task("Read chapter 5", daysFromToday = 2))

        compose.onNode(addTaskButton).assertIsDisplayed()
        compose.onNode(searchField).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Today", substring = false) and hasClickAction())
            .performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Tomorrow", substring = false) and hasClickAction())
            .performScrollTo().assertIsDisplayed()
        // The decorative card label is dropped at large text to save space.
        compose.onNodeWithText("ONE THING AT A TIME").assertDoesNotExist()
        // Task rows and their actions are still on screen below the header.
        assertTrue(
            "At least one task's Edit button is shown at 150% text",
            compose.onAllNodes(rowEdit).fetchSemanticsNodes().isNotEmpty()
        )
    }

    // ---------- Light / dark theme follows the system ----------

    private fun headerPixel(): Color {
        val image = compose.onRoot().captureToImage().toPixelMap()
        return image[image.width / 2, 2]
    }

    private fun launchInNightMode(mode: String) {
        originalNightMode = shell("cmd uimode night").substringAfter("Night mode:").trim().ifBlank { "no" }
        shell("cmd uimode night $mode")
        launchWith(task("Write lab report"))
        compose.waitForIdle()
    }

    @Test
    fun lightAppearanceUsesTheNotebookBackground() {
        launchInNightMode("no")

        assertEquals(Color(0xFFF4F6F2), headerPixel())
        compose.onNodeWithText("All tasks").assertIsDisplayed()
    }

    @Test
    fun darkAppearanceUsesTheDarkNotebookBackgroundAndKeepsContent() {
        launchInNightMode("yes")

        assertEquals(Color(0xFF141D18), headerPixel())
        compose.onNodeWithText("All tasks").assertIsDisplayed()
        compose.onNode(hasText("Write lab report", substring = false)).assertIsDisplayed()
        compose.onNode(addTaskButton).assertIsDisplayed()
    }
}
