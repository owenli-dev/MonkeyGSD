package com.team11.monkeygsd

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Implementation-level checks for the category picker in the add and edit dialogs. */
@RunWith(AndroidJUnit4::class)
class CategoryPickerFormTest {
    @get:Rule
    val compose = createComposeRule()

    private val base = Task(
        id = 3, description = "Read chapter 4", category = "School",
        startDate = 1_000L, dueDate = 2_000L
    )
    private var saved: Task? = null
    private var addedCategory: String? = null

    private fun showEdit(task: Task) = compose.setContent {
        EditTaskDialog(task, onDismiss = {}, onSave = { saved = it })
    }

    private fun showAdd() = compose.setContent {
        AddTaskDialog(onDismiss = {}, onAdd = { _, category, _, _, _, _ -> addedCategory = category })
    }

    private fun enter(label: String, text: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(text)

    @Test
    fun menuListsExactlyTheFixedCategories() {
        showEdit(base)
        compose.onNodeWithTag(CATEGORY_FIELD_TAG).performScrollTo().performClick()

        TASK_CATEGORIES.forEach {
            compose.onNodeWithTag(categoryOptionTag(it)).assertIsDisplayed()
        }
    }

    @Test
    fun addFormStartsAtOtherAndSavesIt() {
        showAdd()
        compose.onNodeWithText("Category").assertTextContains("Other")
        enter("Description", "Buy notebook")
        enter("Due date", "2030-01-21 17:02")
        compose.onNodeWithText("Add").performClick()

        assertEquals("Other", addedCategory)
    }

    @Test
    fun pickedCategoryIsPassedOnWhenAdding() {
        showAdd()
        enter("Description", "Doctor appointment")
        enter("Due date", "2030-01-21 17:02")
        compose.pickCategory("Health")
        compose.onNodeWithText("Category").assertTextContains("Health")
        compose.onNodeWithText("Add").performClick()

        assertEquals("Health", addedCategory)
    }

    @Test
    fun editShowsTheTasksCategory() {
        showEdit(base.copy(category = "Work"))
        compose.onNodeWithText("Category").assertTextContains("Work")
    }

    @Test
    fun editShowsDifferentlyCapitalisedCategoryWithTheListSpelling() {
        showEdit(base.copy(category = "school"))
        compose.onNodeWithText("Category").assertTextContains("School")
    }

    @Test
    fun editShowsUnknownFreeTextCategoryAsOther() {
        showEdit(base.copy(category = "Physics"))
        compose.onNodeWithText("Category").assertTextContains("Other")
    }

    @Test
    fun savingWithoutTouchingTheCategoryKeepsTheOriginalStoredText() {
        showEdit(base.copy(category = "Physics"))
        compose.onNodeWithText("Save").performClick()

        assertEquals("Physics", saved?.category)
    }

    @Test
    fun pickingACategoryInEditReplacesTheOldValue() {
        showEdit(base.copy(category = "Physics"))
        compose.pickCategory("Personal")
        compose.onNodeWithText("Save").performClick()

        assertEquals(base.copy(category = "Personal"), saved)
    }
}
