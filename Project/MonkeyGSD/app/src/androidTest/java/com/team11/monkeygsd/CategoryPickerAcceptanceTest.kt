package com.team11.monkeygsd

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Issue #32: independent system tests for the fixed category picker.
 * Everything goes through the real MainActivity, ViewModel and Room database;
 * the DAO only seeds older tasks (including free-text categories saved before
 * the picker existed), and a fresh connection checks what is really stored.
 * Run on a disposable emulator: setup/cleanup clear the task database.
 */
@RunWith(AndroidJUnit4::class)
class CategoryPickerAcceptanceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notificationPermission = GrantNotificationPermissionRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db get() = AppDatabase.getInstance(context)
    private var scenario: ActivityScenario<MainActivity>? = null
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")

    private fun inDialog(label: String) =
        hasText(label, substring = false) and hasClickAction() and hasAnyAncestor(isDialog())
    private val addTaskButton =
        hasText("Add task", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())
    private val rowEdit =
        hasText("Edit", substring = false) and hasClickAction() and !hasAnyAncestor(isDialog())

    private fun millis(day: LocalDate, hour: Int) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun seeded(description: String, category: String) = Task(
        description = description,
        category = category,
        startDate = millis(today.minusDays(1), 9),
        dueDate = millis(today.plusDays(3), 17)
    )

    @Before fun resetDatabase() { db.clearAllTables() }

    @After fun cleanUp() {
        scenario?.close()
        db.clearAllTables()
    }

    private fun launchWith(vararg tasks: Task) {
        runBlocking { tasks.forEach { db.taskDao().insert(it) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(addTaskButton).fetchSemanticsNodes().isNotEmpty()
        }
        tasks.firstOrNull()?.let { waitForText(it.description) }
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

    private fun categoryField() = compose.onNode(hasText("Category") and hasAnyAncestor(isDialog()))

    private fun fillRequired(description: String) {
        compose.onNode(hasText("Description") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performTextReplacement(description)
        compose.onNode(hasText("Due date") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performTextReplacement(today.plusDays(2).atTime(18, 0).format(inputFormat))
    }

    private fun addThroughUi(description: String, category: String?) {
        compose.onNode(addTaskButton).performClick()
        fillRequired(description)
        category?.let { compose.pickCategory(it) }
        compose.onNode(inDialog("Add")).performClick()
        waitForText(description)
    }

    @Test
    fun newTaskFormStartsAtOtherAndSavesOtherIfUntouched() {
        launchWith()

        compose.onNode(addTaskButton).performClick()
        categoryField().assertTextContains("Other")
        addThroughUiFromOpenForm("Buy notebook")

        compose.onNodeWithText("Category: Other").assertIsDisplayed()
        assertEquals(listOf("Other"), storedTasks().map { it.category })
    }

    private fun addThroughUiFromOpenForm(description: String) {
        fillRequired(description)
        compose.onNode(inDialog("Add")).performClick()
        waitForText(description)
    }

    @Test
    fun menuOffersExactlyTheFiveCategoriesInOrder() {
        launchWith()

        compose.onNode(addTaskButton).performClick()
        compose.onNodeWithTag(CATEGORY_FIELD_TAG).performScrollTo().performClick()

        listOf("School", "Work", "Personal", "Health", "Other").forEach {
            compose.onNodeWithTag(categoryOptionTag(it)).assertIsDisplayed()
        }
        val tops = listOf("School", "Work", "Personal", "Health", "Other").map {
            compose.onNodeWithTag(categoryOptionTag(it)).fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals("Categories are listed in the agreed order", tops.sorted(), tops)
    }

    @Test
    fun categoryCannotBeTypedFreely() {
        launchWith()

        compose.onNode(addTaskButton).performClick()
        val field = categoryField().fetchSemanticsNode()
        assertTrue(
            "Category must be chosen from the list, not typed",
            field.config.contains(androidx.compose.ui.semantics.SemanticsProperties.IsEditable).not() ||
                field.config[androidx.compose.ui.semantics.SemanticsProperties.IsEditable].not()
        )
    }

    @Test
    fun pickedCategoryIsShownOnTheCardAndSaved() {
        launchWith()

        addThroughUi("Doctor appointment", "Health")

        compose.onNodeWithText("Category: Health").assertIsDisplayed()
        assertEquals(listOf("Health"), storedTasks().map { it.category })
    }

    @Test
    fun eachCategoryCanBeChosenAndSaved() {
        launchWith()

        // Five tasks don't all fit on screen, so wait on storage rather than the list.
        TASK_CATEGORIES.forEachIndexed { i, category ->
            compose.onNode(addTaskButton).performClick()
            fillRequired("Task for $category")
            compose.pickCategory(category)
            compose.onNode(inDialog("Add")).performClick()
            compose.waitUntil(10_000) { storedTasks().size == i + 1 }
        }

        val stored = storedTasks().associate { it.description to it.category }
        TASK_CATEGORIES.forEach { assertEquals(it, stored["Task for $it"]) }
    }

    @Test
    fun editFormShowsTheTasksCurrentCategory() {
        launchWith(seeded("Team meeting", "Work"))

        compose.onNode(rowEdit).performClick()

        categoryField().assertTextContains("Work")
    }

    @Test
    fun changingTheCategoryInEditUpdatesCardAndStorage() {
        launchWith(seeded("Team meeting", "Work"))

        compose.onNode(rowEdit).performClick()
        compose.pickCategory("Personal")
        compose.onNode(inDialog("Save")).performClick()

        waitForText("Category: Personal")
        compose.onNodeWithText("Category: Work").assertDoesNotExist()
        assertEquals(listOf("Personal"), storedTasks().map { it.category })
    }

    @Test
    fun cancellingTheFormAfterPickingSavesNothing() {
        launchWith(seeded("Team meeting", "Work"))

        compose.onNode(rowEdit).performClick()
        compose.pickCategory("Health")
        compose.onNode(inDialog("Cancel")).performClick()

        compose.onNodeWithText("Category: Work").assertIsDisplayed()
        assertEquals(listOf("Work"), storedTasks().map { it.category })
    }

    @Test
    fun olderLowercaseCategoryIsShownWithTheListSpelling() {
        launchWith(seeded("Old homework", "school"))

        compose.onNodeWithText("Category: School").assertIsDisplayed()
    }

    @Test
    fun olderUnknownCategoryIsShownAsOtherWithoutLosingData() {
        launchWith(seeded("Physics lab", "Physics"))

        compose.onNodeWithText("Category: Other").assertIsDisplayed()
        assertEquals(listOf("Physics"), storedTasks().map { it.category })
    }

    @Test
    fun editingAnOlderTaskWithoutTouchingCategoryKeepsItsStoredText() {
        launchWith(seeded("Physics lab", "Physics"))

        compose.onNode(rowEdit).performClick()
        compose.onNode(hasText("Description") and hasSetTextAction() and hasAnyAncestor(isDialog()))
            .performTextReplacement("Physics lab report")
        compose.onNode(inDialog("Save")).performClick()

        waitForText("Physics lab report")
        assertEquals(listOf("Physics"), storedTasks().map { it.category })
    }

    @Test
    fun pickedCategoryIsStillShownAfterReopeningTheApp() {
        launchWith()
        addThroughUi("Gym session", "Health")

        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("Gym session")

        compose.onNodeWithText("Category: Health").assertIsDisplayed()
        assertEquals(listOf("Health"), storedTasks().map { it.category })
    }
}
