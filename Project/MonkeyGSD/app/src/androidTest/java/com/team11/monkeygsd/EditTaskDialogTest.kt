package com.team11.monkeygsd

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Implementation-level dialog checks; the independent tester supplies issue #15 acceptance tests. */
@RunWith(AndroidJUnit4::class)
class EditTaskDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
    private val original = Task(
        id = 42, description = "Prepare demo", category = "School",
        startDate = millis(LocalDateTime.of(2030, 1, 20, 9, 15, 23, 123_000_000)),
        dueDate = millis(LocalDateTime.of(2030, 1, 21, 17, 2, 45, 456_000_000)),
        isFinished = false
    )
    private var saved: Task? = null
    private var dismissed = false

    private fun millis(date: LocalDateTime) = date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun show(task: Task = original) {
        compose.setContent {
            EditTaskDialog(task, onDismiss = { dismissed = true }, onSave = { saved = it })
        }
    }

    private fun enter(label: String, text: String) = compose.onNodeWithText(label)
        .performScrollTo().performTextReplacement(text)

    private fun save() = compose.onNodeWithText("Save").performClick()

    @Test
    fun formStartsWithTheSelectedTasksDetails() {
        show()

        compose.onNodeWithText("Edit task").assertIsDisplayed()
        compose.onNodeWithText("Description").assertTextContains(original.description)
        compose.onNodeWithText("Category").assertTextContains(original.category)
        compose.onNodeWithText("Start date").assertTextContains("2030-01-20 09:15")
        compose.onNodeWithText("Due date").assertTextContains("2030-01-21 17:02")
        compose.onNode(isToggleable()).performScrollTo().assertIsOff()
        assertNull(saved)
    }

    @Test
    fun saveReturnsAllEditedFieldsWithTheOriginalId() {
        show()
        val start = LocalDateTime.of(2030, 1, 21, 10, 30)
        val due = LocalDateTime.of(2030, 1, 28, 23, 59)
        enter("Description", "Updated demo")
        compose.pickCategory("Work")
        enter("Start date", start.format(inputFormat))
        enter("Due date", due.format(inputFormat))
        compose.onNode(isToggleable()).performScrollTo().performClick()
        save()

        assertEquals(original.copy(
            description = "Updated demo", category = "Work", startDate = millis(start),
            dueDate = millis(due), isFinished = true
        ), saved)
        assertTrue(dismissed)
    }

    @Test
    fun savingUnchangedDatesPreservesSecondsAndMilliseconds() {
        show()
        enter("Description", "Renamed demo")
        save()

        assertEquals(original.copy(description = "Renamed demo"), saved)
    }

    @Test
    fun finishedTaskCanBeReopenedWithoutChangingOtherFields() {
        show(original.copy(isFinished = true))
        compose.onNode(isToggleable()).performScrollTo().assertIsOn().performClick()
        save()

        assertEquals(original, saved)
    }

    @Test
    fun cancellingDiscardsTheDraftWithoutCallingSave() {
        show()
        enter("Description", "Do not save")
        compose.onNodeWithText("Cancel").performClick()

        assertNull(saved)
        assertTrue(dismissed)
    }

    @Test
    fun blankDescriptionIsRejectedAndCanBeCorrected() {
        show()
        enter("Description", "   ")
        save()

        compose.onNodeWithText("Description is required").performScrollTo().assertIsDisplayed()
        assertNull(saved)
        assertFalse(dismissed)

        enter("Description", "Corrected demo")
        save()
        assertEquals(original.copy(description = "Corrected demo"), saved)
    }

    @Test
    fun invalidStartDateDoesNotSubmitTheDraft() {
        show()
        enter("Start date", "not a date")
        save()

        compose.onNodeWithText("Start date")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        assertNull(saved)
        assertFalse(dismissed)
    }

    @Test
    fun nonexistentDueDateDoesNotSubmitTheDraft() {
        show()
        enter("Due date", "2030-02-29 17:02")
        save()

        compose.onNodeWithText("Due date")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        assertNull(saved)
        assertFalse(dismissed)
    }

    @Test
    fun draftSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            EditTaskDialog(original, onDismiss = { dismissed = true }, onSave = { saved = it })
        }
        enter("Description", "Draft after rotation")
        compose.pickCategory("Personal")
        enter("Due date", "2030-01-28 23:59")
        compose.onNode(isToggleable()).performScrollTo().performClick()

        restoration.emulateSavedInstanceStateRestore()
        save()

        assertEquals(original.copy(
            description = "Draft after rotation", category = "Personal",
            dueDate = millis(LocalDateTime.of(2030, 1, 28, 23, 59)), isFinished = true
        ), saved)
    }
}
